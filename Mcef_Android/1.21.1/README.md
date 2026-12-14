# mcef-neoforge-1.21.1

把 [MCEF-Android](https://github.com/RainClay/Mcef-Android)（原仅支持 Forge 1.20.1 与
Fabric 26.1.2）移植到 **NeoForge 1.21.1**。

modId 保持 `mcef`，包名保持 `com.mcefandroid.mcef` / `com.cinemamod.mcef` /
`net.ccbluex.liquidbounce.mcef` / `org.cef`，**消费方（WebDisplays 等）不需要改一行代码**。

---

## 移植结论（先说结果）

| 项 | 结论 |
|---|---|
| 编译 | ✅ 62 个源文件在 MC 1.21.1 + NeoForge 21.1.220 下 **零错误**，产出 78 个 class |
| 真正需要重写的文件 | **只有 1 个**：`MCEFMod.java`（93 行） |
| 其余文件 | 61 个零改动；`MCEFRenderer` / `MCEFBrowser` 连 import 都不用改 |
| 删除的依赖 | okhttp / okio（仅 1 个无人引用的文件用，见下） |
| 实机验证 | ❌ **未做**——本机没有 Android 环境、没有 `libmcef.so` 的 arm64 运行时 |

---

## 一、唯一的重写点：`MCEFMod.java`

Forge 1.20.1 用 `TickEvent.RenderTickEvent`（带 `Phase` 枚举）表达逐帧回调。
**NeoForge 21.1 里整个 `TickEvent` 类都不存在**，替代者是
`net.neoforged.neoforge.client.event.RenderFrameEvent.Pre`。

```java
// 1.20.1 Forge
@Mod("mcef")
public class MCEFMod {
    public MCEFMod() {
        MinecraftForge.EVENT_BUS.addListener(this::onRenderTick);
    }
    private void onRenderTick(TickEvent.RenderTickEvent event) {
        if (event.phase == TickEvent.Phase.START) MCEFRenderer.beginMinecraftFrame();
    }
}

// 1.21.1 NeoForge
@Mod("mcef")
public class MCEFMod {
    public MCEFMod(IEventBus modBus) {           // 构造器注入，且必须只有这一个构造器
        NeoForge.EVENT_BUS.addListener(MCEFMod::onRenderFrame);
    }
    private static void onRenderFrame(RenderFrameEvent.Pre event) {
        MCEFRenderer.beginMinecraftFrame();
    }
}
```

### ⚠ 千万不要换成 `ClientTickEvent`

`RenderFrameEvent` 是**每帧一次**，`ClientTickEvent` 是**每 tick（20/s）一次**。
用错会让 `beginMinecraftFrame()` 的帧号增速掉到 1/20，
`MCEFRenderer.getTextureID()` 里按帧号去重的那道门
（`claimPumpForFrame`）就会把大部分帧误判成「同一帧」而丢弃 ——
表现为网页卡在 **~1 fps**。

---

## 二、其余文件为什么零改动

上游的架构设计得很好：所有平台耦合都收敛在极少数位置。

| 文件 | 平台依赖 | 1.21.1 状态 |
|---|---|---|
| `MCEFRenderer.java` | `GlStateManager._bindTexture`、`RenderSystem.texParameter`、`GL11/GL12`、`Minecraft.isPaused()` | **全部存在，签名不变** |
| `MCEFBrowser.java` | 仅 `Minecraft.getInstance().isPaused()`（1 处，5 行） | 存在，零改动 |
| `MCEF.java` | 仅 log4j | 存在 |
| 其余 57 个 | 纯 Java（`java.nio` / `java.util` / `java.awt.Rectangle`） | 零改动 |

已用 `javap` 逐条核验（MC 1.21.1 客户端 jar + NeoForge 21.1.220 sources）：

- `GlStateManager._bindTexture(int)` — 存在，且**未标 deprecated**
- `RenderSystem.texParameter(int,int,int)` — 存在，内部转发 `GlStateManager._texParameter`
- `RenderSystem._setShaderTexture(int,int)` — 存在
- `Minecraft.getInstance()` / `Minecraft.isPaused()` — 存在
- `GL11` / `GL12` 所用全部常量与函数 — LWJGL 3.3.3 中全在
- `net.minecraftforge.event.TickEvent` — **不存在**（这就是唯一重写点的由来）

---

## 三、元数据：`neoforge.mods.toml` 的两个坑

### 坑 1：`modLoader` 与 `loaderVersion` 必须显式写

1.21.1 的 FML 4.0.x **还没有**把 javafml 设为默认（那个改动从 21.11 起）。
缺任一行，客户端直接拒载并报 `Missing ModLoader`。

```toml
modLoader="javafml"
loaderVersion="[4,)"
```

### 坑 2：`mandatory` 已废弃，改用 `type`

1.20.1 写 `mandatory=true`；1.21.1 的 `ModInfo$ModVersion` 读的是
`type`（`REQUIRED`/`OPTIONAL`/`INCOMPATIBLE`/`DISCOURAGED`），
`mandatory` 会被**静默忽略**（不报错，语义回落到默认 `REQUIRED`）。

依赖段的 modId 是 **`neoforge`**，不是 `forge`——21.1.220 里不存在 `forge` 这个 mod id。

```toml
[[dependencies.mcef]]
modId="neoforge"
type="required"
versionRange="[21.1,)"
ordering="NONE"
side="BOTH"
```

---

## 四、删掉的依赖：okhttp / okio

上游 `build.gradle` 声明了 `compileOnly okhttp 4.12.0 / okio 3.9.0`，
只为编译 `OkHttpProgressInterceptor.java`（101 行）。

**该文件在整个源码树中无人引用**（`grep -rl okhttp3|okio` 只命中它自己）。
它纯粹是为了让 LiquidBounce 那条 `import` 路径能编译而存在。

移植时**保留了该文件与依赖**（万一以后要用），但要知道：
- MC 1.21.1 不自带 okhttp/okio
- 运行期若该路径被触发而使用方没提供这两个库，会 `NoClassDefFoundError`
- 只有 LB 那条路径受影响，WebDisplays 一侧无关

若确定不再需要 LB 兼容，删掉这一个文件 + 两行依赖即可让整个 mod
只依赖 MC + NeoForge + LWJGL + log4j。

---

## 五、构建

### 正常网络环境

```bash
cd mcef-neoforge-1.21.1
bash gradlew build
# 产物：build/libs/mcef-neoforge-2.4.0-1.21.1-android.jar
```

需要 **JDK 21**、Gradle 8.8（wrapper 已带）、能访问 `maven.neoforged.net`。

### 本机（`maven.neoforged.net` 不可达）

本机实测该域名不通，所以工程做了离线兜底：

1. `settings.gradle` / `build.gradle` 里把 `maven.neoforged.net` 换成了
   `file:///root/.m2/repository`（已从 Gradle 缓存镜像好所需产物）。
2. NeoFormRuntime（NFRT）**硬编码**从 `maven.neoforged.net` 下载
   `checker-qual` / `error_prone_annotations` 等编译期依赖，且不读任何
   repository 覆盖配置。绕过方式是把这些 jar 预置进它的 artifact 缓存
   `~/.gradle/caches/neoformruntime/artifacts/<group>/<artifact>/<version>/`。
   工程里附了 `/tmp/preseed.sh` 做这件事（迭代：构建→读失败的 URL→从本地
   缓存复制→重试）。
3. `/etc/hosts` 里加了 `127.0.0.1 maven.neoforged.net`，让它**快速失败**
   而不是卡在 TCP 超时。

> 这三条都是本机环境的权宜之计。换到正常网络后，
> 把 `settings.gradle` 里的本地 maven 仓库换回 `https://maven.neoforged.net/releases`
> 即可，其余不用动。

---

## 六、2.4.1 修复：so 缺失导致启动崩溃

### 症状

装了 mod 之后游戏起不来，且**没有可读的崩溃原因** —— 表现为进程直接终止，
或抛出一个看起来无关的 `NoClassDefFoundError`。

### 根因

`McefNative` 原本在**静态初始化块**里加载 so：

```java
static {
    load();   // ← 失败会抛 UnsatisfiedLinkError
}
```

`System.loadLibrary` 失败时，JVM 会把整个类标记为 **Erroneous**。此后**任何**
对该类成员的访问都会抛 `NoClassDefFoundError`，而这个异常
**连 `catch (Throwable)` 都拦不住**：

```java
try {
    McefNative.init(...);          // 触发类初始化 → UnsatisfiedLinkError
} catch (Throwable t) {
    LOGGER.error("...", McefNative.getLoadedFrom(), t);
    //                 ^^^^^^^^^^^^^^^^^^^^^^^^^^^ 这一步又抛 NoClassDefFoundError
    //                 → 异常逃出 catch → 一路炸到 mod 构造器
}
```

已用最小实验证实（两个类，A 静态块抛错，B 用 `catch (Throwable)` 包住）：

```
caught: java.lang.UnsatisfiedLinkError
  handler ALSO threw: java.lang.NoClassDefFoundError
ESCAPED catch block: java.lang.NoClassDefFoundError
```

### 修复

把加载从静态块里拿出来，改成**惰性 + 可返回 false**：

| 改动 | 文件 |
|---|---|
| 删除 `static { load(); }`，新增 `ensureLoaded()` / `isLoaded()` / `getLoadFailure()` | `McefNative.java` |
| `initialize()` 先 `ensureLoaded()`，失败则记录并返回 `false`，不再碰 native | `MCEF.java` |
| `isInitialized()` 先查 `isLoaded()`，并额外包一层 catch | `MCEF.java` |
| 构造器里 `isLoaded()` 为假时跳过 native 调用，只留 `handle=0` | `MCEFBrowser.java` |

`getLoadedFrom()` 刻意保持为**纯字段读**（不碰 native），因为它是 catch 块里
唯一还会被调用的 McefNative 成员，必须绝对安全。

### 效果

| 场景 | 修复前 | 修复后 |
|---|---|---|
| so 存在 | 正常 | 正常 |
| so 缺失 | **游戏崩溃** | 游戏正常启动，浏览器功能不可用，日志给明确原因 |

模拟验证输出：

```
[ERROR] libmcef.so 未加载，降级运行（游戏可继续）
initialize() -> false
isLoaded() -> false
=== 再调一次（幂等，不重试）===
initialize() -> false
结果：PASS — 优雅降级，未崩溃
```

## 七、验证状态（重要）

| 验证项 | 状态 | 方式 |
|---|---|---|
| 全部源码编译 | ✅ 通过 | `javac` 直编 MC 1.21.1 + NeoForge 21.1.220 反混淆产物，62 文件 0 error |
| 无 1.20.1 Forge 残留 | ✅ 通过 | 扫全部 class 字节码，`net/minecraftforge/*` 零命中，`TickEvent` 零命中 |
| 包名 / ABI 完整性 | ✅ 通过 | 四个包 78 个 class；关键公开签名逐条 `javap` 核对 |
| 元数据合法性 | ✅ 通过 | 把真实 jar 喂给 FML 4.0.42 的生产解析路径（`JarModsDotTomlModFileReader`），并用 12 个故意改坏的变体做反向对照 |
| 与上游的改动面 | ✅ 仅 4 文件 | 逐文件 `diff`：`MCEFMod.java`（平台入口）+ `McefNative`/`MCEF`/`MCEFBrowser`（2.4.1 的 so 缺失修复），其余 58 个逐字节相同 |
| so 缺失时优雅降级 | ✅ 通过 | 模拟测试：`initialize()` 返回 false，游戏继续运行，不抛异常 |
| Gradle 端到端打包 | ⚠ 见下 | NFRT 网络依赖问题，见第五节 |
| **实机运行** | ❌ **未验证** | 本机无 Android 运行时、无 arm64 `libmcef.so` |

### 关于元数据验证的补充

元数据不是靠「读文本」确认的，而是**让 FML 自己解析**：把产物 jar 直接交给
FML 4.0.42 的生产路径 `JarModsDotTomlModFileReader.read()` → `ModFileInfo` → `ModInfo`，
实跑输出 `modId=mcef`、`version=2.4.0-1.21.1-android`、2 条依赖（`neoforge`/`minecraft`），解析通过。

同时用 12 个反向对照变体证明这套校验不是太松：

| 故意改坏 | FML 的反应 |
|---|---|
| 删 `modLoader` | `Missing ModLoader in file` |
| 删 `loaderVersion` | `Missing ModLoader version in file` |
| `license=""` | `Missing license` |
| 删 `[[mods]]` | `Missing mods list` |
| `modId="MCEF"`（大写） | `Invalid modId found` |
| `version="v2.4.0"` | `Illegal version number` |
| 占位符不展开 | `Illegal version number specified mod_version` |

本工程的这 7 个必挂项全部正确填写。

完整报告见 [`verification/VERIFICATION-REPORT.md`](verification/VERIFICATION-REPORT.md)。

### 无法静态验证、必须真机重测的四条

1. **`GlStateManager._bindTexture` 的语义**是否随 1.21.1 的 `GpuDevice`/`RenderPass`
   重构而变。方法存在 ≠ 缓存同步行为不变。
2. **`RenderSystem.texParameter` 的线程断言**。1.21.1 引入了 `recordRenderCall` 机制，
   在非渲染线程调用时的行为可能从「静默生效」变成「断言失败」。
3. **`GL_BGRA + GL_UNSIGNED_INT_8_8_8_8_REV` 在目标驱动上的可用性** ——
   **这条最危险**。上游注释记录的是 MobileGlues 实测可用、gl4es 必崩
   （`__memcpy_aarch64_simd` 越界）。1.21.1 换了渲染后端，这个结论**不能自动继承**。
4. **`glPixelStorei` 状态卫生的必要性**是否仍成立。

---

## 八、与上游的关系

- 代码来自 [RainClay/Mcef-Android](https://github.com/RainClay/Mcef-Android)，GPL-3.0-or-later
- JCEF 的 API 形状来自 Chromium/CEF（BSD-3-Clause）
- [Cefrium](https://cefrium.com/) 为 LGPL-3.0-or-later 与商业双许可，其二进制随引擎插件 APK 分发
- 本次移植只改平台适配层，未改动 `org.cef.*` 兼容层与三个包名的转发结构
