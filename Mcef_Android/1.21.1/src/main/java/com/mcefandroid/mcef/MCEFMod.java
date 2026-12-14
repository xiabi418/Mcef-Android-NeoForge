/*
 * MCEF-Android (NeoForge 1.21.1)
 * Copyright (C) 2026 Rain_Clay and contributors
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 * GNU General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with this program.  If not, see <https://www.gnu.org/licenses/>.
 *
 * PROVENANCE: independent implementation, not a derivative work of
 * CinemaMod MCEF (LGPL-2.1). Names are kept identical only to satisfy
 * WebDisplays bytecode references; no upstream source, comments or
 * implementation logic is included. See README "与上游的关系".
 */

package com.mcefandroid.mcef;

import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.client.event.RenderFrameEvent;
import net.neoforged.neoforge.common.NeoForge;

import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

/**
 * NeoForge 1.21.1 的 mod 入口类。
 *
 * <p><b>为什么必须有这个类</b>：NeoForge 不只看 {@code neoforge.mods.toml}，它还要在 jar 里
 * 找到带 {@link Mod} 注解的类，否则直接 FATAL：
 * {@code constructed 0 mods: [], but had 1 mods specified: [mcef]}。</p>
 *
 * <h3>与 Forge 1.20.1 版的差异</h3>
 *
 * <p>Forge 用 {@code TickEvent.RenderTickEvent}（带 {@code Phase} 枚举）表达逐帧回调；
 * <b>NeoForge 21.1 里没有这个类</b>，替代者是
 * {@link RenderFrameEvent.Pre}。两者语义一致：都是每帧一次、在
 * {@code GameRenderer#render} 之前。</p>
 *
 * <p><b>切勿换成 {@code ClientTickEvent}</b>：那是每 tick（20/s）一次，
 * 会让 {@link MCEFRenderer#beginMinecraftFrame()} 的帧号增速掉到 1/20，
 * {@link MCEFRenderer#getTextureID()} 的按帧去重门就会把大部分帧误判成
 * 「同一帧」而丢弃，表现为网页卡在 ~1 fps。</p>
 *
 * <h3>帧驱动：本类只做一件事</h3>
 *
 * <p>整个 mod 在渲染事件里唯一的动作，就是在 {@code RenderFrameEvent.Pre}
 * 递增一个纯 Java 帧序号（{@link MCEFRenderer#beginMinecraftFrame()}）。
 * <b>不做 JNI、不取帧、不做 GL</b>。</p>
 *
 * <p>纹理真正的上传时机是 {@code MCEFRenderer.getTextureID()} ——
 * WebDisplays 调它之后会立刻采样这张纹理，那一刻 GL 状态才是对的。
 * 在帧最开头上传会让 MobileGlues 在 {@code glTexImage2D} 段错误。</p>
 *
 * <p>帧序号的作用是限流：{@code getTextureID()} 每个 MC 帧只放行一次 pump，
 * 否则 WebDisplays 每个屏幕面、每个渲染 pass 都会触发一次
 * {@code getFrameInfo}（实测过 62258 次/帧）。</p>
 */
@Mod("mcef")
public class MCEFMod {

    private static final Logger LOGGER = LogManager.getLogger("MCEF");

    /**
     * 构造器注入 mod bus。
     *
     * <p>NeoForge 的 {@code FMLModContainer} 只接受<b>唯一一个</b>构造器，且参数只能是
     * {@code IEventBus} / {@code ModContainer} / {@code FMLModContainer} / {@code Dist}
     * 这四种类型（内部用 {@code Map.of} 建表）。多写一个构造器会直接抛异常。</p>
     *
     * <p>本 mod 没有 DeferredRegister 一类的注册需求，{@code modBus} 只是拿来表示
     * 入口签名正确；真正订阅的是 game bus（{@link NeoForge#EVENT_BUS}）。</p>
     */
    public MCEFMod(IEventBus modBus) {
        LOGGER.info("MCEF (Android/Cefrium) mod loaded [NeoForge 1.21.1]");
        NeoForge.EVENT_BUS.addListener(MCEFMod::onRenderFrame);

        // 在 mod 加载阶段就把桥初始化掉，而不是等第一次 createBrowser。
        //
        // 为什么必须提前：WebDisplays 在 SharedProxy.init() 里调
        // MCEF.scheduleForInit(...)，那时桥还没好，listener 被排进
        // PENDING_INIT 队列等 initialize() 成功后触发。而 initialize()
        // 原先只在 createBrowser 前被调 —— 玩家还没放屏幕就永远不触发，
        // 于是 WD 的 onCefInit() 不执行，它的 minePadRenderer /
        // laserPointerRenderer 一直是 null。
        //
        // 后果不是"少个功能"而是**直接崩**：WD 的 onRenderPlayerHand
        // 拿到 null 就 renderer.render(...)，手持 MinePad 或激光笔时
        // NPE（ClientProxy.java:704）。
        //
        // 失败不抛：桥那侧可能还没就绪（引擎插件的 host 进程尚未起来），
        // MCEFBrowser 构造函数里还有一次兜底。
        try {
            final boolean ok = MCEF.initialize();
            LOGGER.info("MCEF bridge initialize at mod load -> {}", ok);
        } catch (Throwable t) {
            LOGGER.warn("MCEF bridge initialize at mod load failed, will retry on first browser", t);
        }
    }

    /**
     * 每帧一次（对应 Forge 的 {@code RenderTickEvent.Phase.START}）。
     *
     * <p>只递增帧号，别的什么都不做。</p>
     *
     * <p><b>为什么用 {@code addListener} 而不是 {@code @SubscribeEvent}</b>：
     * {@code @Mod} 类本身不会被自动注册到 game bus（{@code @EventBusSubscriber}
     * 或显式 {@code register} 才会）。既然已经在构造器里拿到了
     * {@code NeoForge.EVENT_BUS}，直接用方法引用注册最直白，也避免
     * 「注解写了却没生效」这种静默失败。</p>
     */
    private static void onRenderFrame(RenderFrameEvent.Pre event) {
        MCEFRenderer.beginMinecraftFrame();
    }
}
