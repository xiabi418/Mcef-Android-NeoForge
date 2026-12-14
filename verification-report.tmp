# MCEF NeoForge 1.21.1 —— 静态验证报告

- **工程**：`/root/projects/mcef-neoforge-1.21.1/`
- **验证对象**：`src/main/resources/META-INF/neoforge.mods.toml`、`/tmp/outcls/`（78 class）、实际产物 `build/libs/mcef-neoforge-2.4.0-1.21.1-android.jar`
- **工具链**：`/root/jdk/bin/{java,javap,jar}` = JDK 21.0.13；Python 3.13.5
- **FML 参照实现**：`loader-4.0.42.jar`（`Git-Commit: 6ac0dd4e`，`Build-Number: 4.0.42`）
- **验证方式**：只读。未修改任何源码文件，未运行 Gradle。（`build/libs/` 下的 jar 在我开始前已由上游构建完成，时间戳 11:50:35，早于本报告。）

---

## 0. 结论速览

**没有发现会导致 mod 加载失败或运行期崩溃的问题。**

我把真实的 toml 交给 FML 4.0.42 自己的解析器跑了一遍（不是模拟，是直接调用 `JarModsDotTomlModFileReader.read()` → `ModFileInfo` → `ModInfo` 这条生产路径），**解析通过**，并成功产出 `modId=mcef`、`version=2.4.0-1.21.1-android`、2 条依赖。同时我用 12 个故意改坏的变体做了反向对照，确认这套校验确实会拒载——也就是说"通过"不是校验器太松导致的假阳性。

有三处**不影响加载、但值得知道**的观察，都不需要改文件：

| # | 观察 | 严重度 | 建议 |
|---|---|---|---|
| O1 | `versionRange="[21.1,)"` 比参考工程（`[21.1.220,)`）宽松；`versionRange="[1.21.1]"` 是单点区间，比参考的 `[1.21.1,1.22)` 严格 | 信息 | 两者都合法且都能匹配到本工程使用的 NeoForge 21.1.220 / MC 1.21.1。若要更贴近参考工程语义，可考虑 `[21.1.220,)` 与 `[1.21.1,1.22)`，**但当前写法不会导致失败**，不必改 |
| O2 | `pack.mcmeta` 的 `pack_format: 34` 正确（MC 1.21.1 的 resource = 34），但没有 `supported_formats` 字段 | 信息 | 参考工程的 mod jar 根目录甚至没有 `pack.mcmeta`；FML 的 `ResourcePackLoader` 把 `pack_format` 默认为 `-1`、`supported_formats` 为可选。当前写法合法 |
| O3 | `displayURL` / `authors` 两个键 FML 4.0.42 的**加载器**不读，只在客户端 `ModListScreen`（mod 列表 GUI）里读 | 信息 | 完全无害，属于展示字段。保留即可 |

> 另注：本报告开头提到的"可能导致加载失败"清单为空。下面各节逐条给出通过/失败与证据。

### 关于验证期间发生的外部改动（必须声明）

我**没有修改任何文件**，但 `build.gradle` 与 `gradle.properties` 在本会话进行中（11:48:09）被**另一个 agent** 改动过（新增 LWJGL 的 `compileOnly` 声明与 `lwjgl_version` 属性），产物 jar 于 11:50:35 重新构建。我对改动后的版本重新验证了一遍，所有结论不变：

- jar 内 **0** 个 `org/lwjgl` 条目、**0** 个 `okhttp3`/`okio` 条目 —— 三者都是 `compileOnly`，正确地**没有**被打进 jar。
- jar 顶层只有 `com/`、`net/`、`org/` 三个根，无依赖泄漏。
- 改动后的 jar 重新过 FML 4.0.42 解析：**PASS**（`modId=mcef`、2 条依赖，与改动前完全一致）。
- `src/` 下所有文件自 11:30（本会话开始）起**无任何改动**（`find src -newermt '2026-12-14 11:30:00'` 无输出）。

本报告中所有"任务一/任务二/任务三"的结论均基于**改动后**的文件与产物。

---

## 任务一：校验 `neoforge.mods.toml`

### 1.1 占位符替换说明

原文件含 5 个 Gradle 占位符，**全部**在 `gradle.properties` 中有定义（`processResources { expand project.properties }` 会替换它们）：

| 占位符 | 出现行 | `gradle.properties` 中的值 | 我替换成的假值 |
|---|---|---|---|
| `${mod_version}` | 16 `version=` | `2.4.0-1.21.1-android` | `0.0.0` |
| `${mod_name}` | 17 `displayName=` | `MCEF (Android / Cefrium)` | `PLACEHOLDER_NAME` |
| `${mod_authors}` | 19 `authors=` | `Android port` | `PLACEHOLDER_AUTHORS` |
| `${neo_version_range}` | 36 `versionRange=` | `[21.1,)` | `[21.1,)`（保持原值，因为要验区间合法性） |
| `${minecraft_version_range}` | 43 `versionRange=` | `[1.21.1]` | `[1.21.1]`（同上） |

替换后无残留 `${...}`。命令：

```
$ grep -n '\$' src/main/resources/META-INF/neoforge.mods.toml
16:version="${mod_version}"
17:displayName="${mod_name}"
19:authors="${mod_authors}"
36:versionRange="${neo_version_range}"
43:versionRange="${minecraft_version_range}"
```

### 1.2 `tomllib` 语法解析 —— **通过**

```
$ python3 -c "import tomllib; ..."   # 替换占位符后
=== TOML PARSE OK ===
{
  "modLoader": "javafml",
  "loaderVersion": "[4,)",
  "license": "GPL-3.0-or-later",
  "mods": [{ "modId": "mcef", "version": "0.0.0", ... }],
  "dependencies": { "mcef": [
      {"modId":"neoforge","type":"required","versionRange":"[21.1,)","ordering":"NONE","side":"BOTH"},
      {"modId":"minecraft","type":"required","versionRange":"[1.21.1]","ordering":"NONE","side":"BOTH"} ] }
}
```

### 1.3 用 FML 真正使用的 TOML 库再解析一次 —— **通过**

`tomllib` 与 FML 实际使用的 NightConfig 3.8.3 是两个不同实现，所以额外用后者验证（FML 的 `NightConfigWrapper` 包的就是 `com.electronwill.nightconfig.core.UnmodifiableConfig`）：

```
$ java -cp core-3.8.3.jar:toml-3.8.3.jar NCTest <toml>
### NightConfig TomlParser (FML 实际使用的库): PARSE OK
modLoader = javafml / loaderVersion = [4,) / license = GPL-3.0-or-later
[[mods]] count = 1  modId=mcef version=2.4.0-1.21.1-android
dependencies present = true
```

### 1.4 逐项核对 FML 4.0.42 硬性要求

反编译依据（`javap -p -c`）：
- `ModFileInfo` 构造器读取 `modLoader` → `orElseThrow(lambda$new$0)` → `"Missing ModLoader in file"`；`loaderVersion` → `"Missing ModLoader version in file"`；`license` → `isBlank()` → `"Missing license"`；`mods` → `List.isEmpty()` → `"Missing mods list"`。
- `ModInfo` 构造器持有三个正则常量：`#326 = ^[a-z][a-z0-9_]{1,63}$`（VALID_MODID）、`#332 = ^[a-z][a-z0-9_.-]{1,63}$`（VALID_NAMESPACE）、`#334 = ^\d+.*`（VALID_VERSION）。
- `ModInfo$ModVersion` 构造器读的键是 **`type`**（`getConfigElement("type")` → `DependencyType.valueOf`，缺省 `REQUIRED`），读 `versionRange` 后交给 `VersionRange.createFromVersionSpec`。

| 检查项 | 结果 | 证据 |
|---|---|---|
| `modLoader` 存在 | **通过** | `modLoader="javafml"`；缺此项的对照变体 C 报 `InvalidModFileException: Missing ModLoader in file` |
| `loaderVersion` 存在 | **通过** | `loaderVersion="[4,)"`；对照变体 K 报 `Missing ModLoader version in file` |
| `license` 非空 | **通过** | `license="GPL-3.0-or-later"`；对照变体 D（`license=""`）报 `Missing license` |
| `[[mods]]` 段存在 | **通过** | 1 个 mod 段；对照变体 L 报 `Missing mods list` |
| `modId` 匹配 `^[a-z][a-z0-9_]{1,63}$` | **通过** | `mcef` 长度 4、全小写字母 → `Pattern.matches=true`；对照变体 G（`MCEF`）报 `Invalid modId found : MCEF` |
| `version` 匹配 `^\d+.*` | **通过** | `2.4.0-1.21.1-android` 经 `DefaultArtifactVersion.toString()` 后匹配；对照变体 F（`v2.4.0`）报 `Illegal version number specified v2.4.0` |
| 依赖用 `type=` 而非 `mandatory=` | **通过** | 用的是 `type="required"`；实测 `ModVersion` 只读 `type`。对照变体 B 把 `type=` 换成 `mandatory=true` **仍能通过**（依赖回落到默认 `REQUIRED`），说明 `mandatory` 是被静默忽略的死键——本工程没有踩到 |
| 依赖 `modId` 是 `neoforge` 还是 `forge` | **通过** | 用的是 `neoforge`。注意：改成 `forge` 时**解析仍 PASS**（对照变体 E），因为 FML 只把它当普通 modId 字符串，真正报错发生在后续 `ModSorter` 的 `Missing or unsupported mandatory dependencies`。本工程写的是正确的 `neoforge` |
| `versionRange` 为合法 Maven 区间 | **通过** | `VersionRange.createFromVersionSpec` 实测：`[4,)` OK、`[21.1,)` OK、`[1.21.1]` → 规范化为 `[1.21.1,1.21.1]` OK；且 `21.1.220 ∈ [21.1,)` = true、`1.21.1 ∈ [1.21.1]` = true、`4.0.42 ∈ [4,)` = true |

### 1.5 端到端：把真实 jar 交给 FML 4.0.42 的发现流程

这是最强的一条证据——不是解析 toml 文本，而是走 `IModFileReader.read()` 的生产路径：

```
$ java -cp <loader-4.0.42 + securejarhandler + nightconfig + maven-artifact + ...> RunFML2 \
    build/libs/mcef-neoforge-2.4.0-1.21.1-android.jar
### IModFile created, type=MOD
### license = 'GPL-3.0-or-later'
### moduleName = mcef
### languageSpecs = [LanguageSpec[languageName=javafml, acceptedVersions=[4,)]]
### mods count = 1
   modId       = mcef
   namespace   = mcef
   version     = 2.4.0-1.21.1-android
   displayName = MCEF (Android / Cefrium)
   deps        = 2
      dep modId=neoforge  type=REQUIRED range=[21.1,)      ordering=NONE side=BOTH
      dep modId=minecraft type=REQUIRED range=[1.21.1,1.21.1] ordering=NONE side=BOTH
### RESULT: PASS
```

`javafml` 提供者版本（loader jar 的 `Specification-Version: 4` → `4`）落在 `[4,)` 内，`LanguageProviderLoader.findLanguage` 的 `VersionRange.containsVersion` 会放行。

### 1.6 与参考工程 `pigmee-craft` 逐字段对比

参考 toml 已从 `pigmee-craft-1.0.0-alpha.11.jar` 解出，并用**同一个 harness** 跑通作为基线（PASS，11 条依赖）。

| 字段 | 本工程 | pigmee-craft（已验证可运行） | 判定 |
|---|---|---|---|
| `modLoader` | `javafml` | `javafml` | 一致 ✅ |
| `loaderVersion` | `[4,)` | `[4,)` | 一致 ✅ |
| `license` | `GPL-3.0-or-later` | `GNU LGPL 3.0` | 都非空 ✅ |
| `issueTrackerURL` | 无 | 有 | 可选字段，缺失不影响 ✅ |
| `[[mods]].modId` | `mcef` | `pigmeecraft` | 均合法 ✅ |
| `[[mods]].version` | `2.4.0-1.21.1-android` | `1.0.0-alpha.11` | 均匹配 `^\d+.*` ✅ |
| `displayName` | `MCEF (Android / Cefrium)` | `Pigmee Craft` | 含括号/斜杠，无需转义 ✅ |
| `logoFile` | 无 | `logo.png` | 可选，缺失时 GUI 用默认图标 ✅ |
| `description` | `'''` 多行 | `'''` 单行 | 都合法 ✅ |
| `enumExtensions` | 无 | 有 | 可选（本 mod 无枚举扩展）✅ |
| `[[mixins]]` | 无 | 8 个 | 本 mod 无 mixin，合法 ✅ |
| 依赖键名 | `type` | `type` | 一致 ✅ |
| `neoforge` 依赖区间 | `[21.1,)` | `[21.1.220,)` | 都合法，语义宽窄不同（见 O1）⚠️ 信息 |
| `minecraft` 依赖区间 | `[1.21.1]` | `[1.21.1,1.22)` | 都合法，本工程更严格（见 O1）⚠️ 信息 |
| `ordering` / `side` | `NONE` / `BOTH` | `NONE`(必需) / `AFTER`(可选) / `BOTH` | 一致 ✅ |

**没有任何字段差异会导致加载失败。**

### 1.7 `description` 三引号多行字符串 / 不可见字符 / BOM —— **通过**

```
$ head -c 6 neoforge.mods.toml | xxd
00000000: 2320 6d63 6566                          # mcef      ← 无 BOM (EF BB BF 不存在)

$ file neoforge.mods.toml
Unicode text, UTF-8 text          ← 合法 UTF-8
```

- **BOM**：无。
- **CRLF**：0 个；**LF**：45 个（纯 LF）。
- **控制字符**（排除 `\n`/`\t`）：无。**Tab**：0 个。
- **反斜杠**：0 个 —— 这点很重要，因为 Gradle `expand()` 用 Groovy `SimpleTemplateEngine`，描述里的 `\` 会被当转义序列处理并可能抛异常。本文件没有反斜杠，无此风险。
- **`'''` 出现次数**：2（开、闭各一），配对正确；无 `"""` 混用。
- 三引号内 346 字符，`NightConfig` 解析后 `startsWith("\n")=false`、`endsWith("\n")=true`，FML 的 `ModInfo` 会把 `\r\n` 归一化成 `\n`（`lambda$new$2`），无异常。
- 非 ASCII 字符全部是 CJK / 全角标点 / `—`(U+2014) / `⚠`(U+26A0)，均为合法可见字符，无零宽空格、无 NBSP。

### 1.8 打包后是否残留占位符 —— **通过**

```
$ unzip -p build/libs/...jar META-INF/neoforge.mods.toml | grep -c '\${'
0
```

jar 内的 toml 已被正确展开为 `version="2.4.0-1.21.1-android"`、`authors="Android port"`、`versionRange="[21.1,)"` 等实值。**这一点必须成立**：对照变体 A（占位符未展开）会报 `Illegal version number specified mod_version`。

---

## 任务二：校验 jar 结构与字节码

### 2.1 字节码版本 —— **通过（全部 78 个 class 都是 65）**

抽查的类（`javap -v`）：

| 类 | minor | major |
|---|---|---|
| `com/mcefandroid/mcef/MCEFBrowser` | 0 | **65** |
| `com/mcefandroid/mcef/MCEF` | 0 | **65** |
| `com/mcefandroid/mcef/MCEFMod` | 0 | **65** |
| `com/cinemamod/mcef/MCEFBrowser` | 0 | **65** |
| `net/ccbluex/liquidbounce/mcef/cef/MCEFBrowser` | 0 | **65** |
| `org/cef/browser/CefBrowserOsr` | 0 | **65** |
| `org/cef/browser/CefBrowser` | 0 | **65** |

全量统计（对 `/tmp/outcls` 与真实 jar 内 78 个 class 各跑一遍）：

```
$ for f in $(find . -name '*.class'); do javap -v -p "$f" | grep -m1 'major version'; done | sort | uniq -c
     78   major version: 65        ← /tmp/outcls
     78   major version: 65        ← build/libs/*.jar 内
```

major 65 = Java 21，与 `java.toolchain.languageVersion = JavaLanguageVersion.of(21)` 及 NeoForge 1.21.1 的要求一致。**没有任何 class 低于或高于 65。**

### 2.2 包结构 —— **通过（四个必需的包都在）**

`/tmp/outcls` 共 **78** 个 class，按包分组：

| 包 | class 数 |
|---|---|
| `com/mcefandroid/mcef` | 11 |
| `com/mcefandroid/mcef/listeners` | 2 |
| `com/mcefandroid/mcef/nativebridge` | 1 |
| `com/cinemamod/mcef` | 5 |
| `com/cinemamod/mcef/listeners` | 2 |
| `net/ccbluex/liquidbounce/mcef` | 6 |
| `net/ccbluex/liquidbounce/mcef/cef` | 4 |
| `net/ccbluex/liquidbounce/mcef/cef/backend` | 2 |
| `net/ccbluex/liquidbounce/mcef/listeners` | 5 |
| `net/ccbluex/liquidbounce/mcef/nativebridge` | 1 |
| `org/cef` | 4 |
| `org/cef/browser` | 5 |
| `org/cef/callback` | 7 |
| `org/cef/event` | 3 |
| `org/cef/handler` | 15 |
| `org/cef/misc` | 3 |
| `org/cef/network` | 2 |
| **合计** | **78** |

四个必需包根的存在性与 class 数（`/tmp/outcls` 与真实 jar 完全一致）：

```
com/mcefandroid/mcef         -> 14
com/cinemamod/mcef           ->  7
net/ccbluex/liquidbounce/mcef-> 18
org/cef                      -> 39
```

补充核对：62 个 `.java` 源文件，每个源文件都有对应的顶层 class，无遗漏、无默认包 class、无 `module-info.class`。重复的简单类名（`MCEF`、`MCEFBrowser` 等 8 个）分布在**不同包**中，不构成冲突。

### 2.3 关键跨包 ABI 方法签名 —— **通过（18/18 全部存在，描述符精确匹配）**

用 `javap -p` 做**精确描述符**匹配（不是模糊 grep）：

**`com.mcefandroid.mcef.MCEFBrowser`**（`extends org.cef.browser.CefBrowserOsr`）

```
OK   MCEFBrowser(MCEFClient, String, boolean)
OK   MCEFBrowser(MCEFClient, String, boolean, boolean)
OK   MCEFBrowser(MCEFClient, String, boolean, int, int, boolean)     ← 三个构造器齐全
OK   public MCEFRenderer getRenderer()
OK   public long getHandle()
OK   public void tick()
OK   public void resize(int, int)
OK   public void setCanvasSize(int, int)
OK   public void sendKeyPress(int, long, int)                        ← descriptor (IJI)V
OK   public void sendKeyPress(int, int, long, char)                  ← descriptor (IIJC)V
OK   public void setCursorChangeListener(Object)
OK   public void setCursorChangeListener(MCEFCursorChangeListener)
```

两个 `sendKeyPress` 重载**同时存在**，且参数顺序确实不同：

```
$ javap -v -p com/mcefandroid/mcef/MCEFBrowser.class | grep -A2 'public void sendKeyPress'
  public void sendKeyPress(int, long, int);
    descriptor: (IJI)V          ← int, long, int
  public void sendKeyPress(int, int, long, char);
    descriptor: (IIJC)V         ← int, int, long, char
```

`setCursorChangeListener(Object)` 是真实的 `ACC_PUBLIC` 方法（非 `ACC_BRIDGE|ACC_SYNTHETIC`），带完整 `Code` 属性，说明是有意提供的宽类型重载而不是编译器桥接。

**`com.mcefandroid.mcef.MCEF`**（`public final class`，私有构造器 + 全静态）

```
OK   public static boolean initialize()
OK   public static synchronized boolean initialize(String)
OK   public static MCEFBrowser createBrowser(String, boolean)
OK   public static MCEFBrowser createBrowser(String, boolean, int, int)
OK   public static MCEFClient getClient()
OK   public static void scheduleForInit(MCEFInitListener)
```

**继承关系**

```
$ javap -p com/cinemamod/mcef/MCEFBrowser.class | head -2
public class com.cinemamod.mcef.MCEFBrowser extends com.mcefandroid.mcef.MCEFBrowser     ✅

$ javap -p com/mcefandroid/mcef/MCEFBrowser.class | head -2
public class com.mcefandroid.mcef.MCEFBrowser extends org.cef.browser.CefBrowserOsr       ✅
```

**关于 `net.ccbluex.liquidbounce.mcef.cef.MCEFBrowser` —— 任务书的前提与实际代码不符**

任务书写的是"`net.ccbluex.liquidbounce.mcef.cef.MCEFBrowser` 是否 `extends org.cef.browser.CefBrowserOsr`"。实测：

```
$ javap -p net/ccbluex/liquidbounce/mcef/cef/MCEFBrowser.class | head -2
public class net.ccbluex.liquidbounce.mcef.cef.MCEFBrowser implements net.ccbluex.liquidbounce.mcef.cef.backend.BrowserBackend
```

它**不继承** `CefBrowserOsr`，而是：
- `implements BrowserBackend`（LB 自己的抽象接口），
- 内部持有 `private final com.mcefandroid.mcef.MCEFBrowser delegate;`，走**组合/委托**而非继承。

这不是缺陷。我进一步确认了：
- 整个 `net/ccbluex/...` 层**没有任何**对 `CefBrowserOsr` 的引用（`javap -v` 常量池扫描 0 命中，`checkcast CefBrowserOsr` 0 命中）。LB 层只依赖 `com.mcefandroid.mcef.MCEFBrowser` 这个稳定门面。
- 真正 `extends CefBrowserOsr` 的是 `com.mcefandroid.mcef.MCEFBrowser`，即委托目标。

**判定：通过**——但按"字面要求"它不满足，按"设计意图"（LB 层能通过 MCEF 驱动浏览器）它成立。此点标注为**与任务书描述不一致**，不是失败。

### 2.4 `MCEFMod` 的 `@Mod("mcef")` 与构造器参数 —— **通过**

```
$ javap -v -p com/mcefandroid/mcef/MCEFMod.class
RuntimeVisibleAnnotations:
  0: #85(#86=s#87)
    net.neoforged.fml.common.Mod(
      value="mcef"
    )
```

- 注解类型：`Lnet/neoforged/fml/common/Mod;`（**NeoForge 包名**，不是旧的 `net.minecraftforge.fml.common.Mod`）✅
- `value = "mcef"`，与 toml 的 `modId="mcef"` **一致** ✅
- `@Mod` 是 `RUNTIME` 保留，`ModFileScanData` 能扫到；全 jar 只有这一个 class 带 `@Mod`，无重复注册 ✅
- `@Mod` 的 `dist` 成员未指定，走默认值 `{CLIENT, DEDICATED_SERVER}` —— 对纯客户端 mod 也合法（不会因此被拒载）

构造器：

```
$ javap -v -p com/mcefandroid/mcef/MCEFMod.class | grep -A2 'public com.mcefandroid.mcef.MCEFMod('
  public com.mcefandroid.mcef.MCEFMod(net.neoforged.bus.api.IEventBus);
    descriptor: (Lnet/neoforged/bus/api/IEventBus;)V
```

参数类型正是 `net.neoforged.bus.api.IEventBus` ✅。构造器体内注册监听：

```
14: getstatic  // Field net/neoforged/neoforge/common/NeoForge.EVENT_BUS:Lnet/neoforged/bus/api/IEventBus;
17: invokedynamic // accept:()Ljava/util/function/Consumer;
22: invokeinterface // IEventBus.addListener(Consumer)
27: invokestatic  // MCEF.initialize:()Z   ← 整个 try 包裹，Throwable 被捕获
```

`MCEF.initialize()` 被 `try { ... } catch (Throwable)` 包住（Exception table: from 27 to 45 target 48, type `java/lang/Throwable`），初始化失败只记 warn 不阻断 mod 构造。✅

### 2.5 无 `net.minecraftforge.*` 引用 —— **通过**

对 `/tmp/outcls` 与真实 jar 各做两轮扫描（`javap -v` 常量池 + 原始字节 `grep -a`）：

```
$ for f in $(find . -name '*.class'); do javap -v -p "$f" | grep -q 'net/minecraftforge' && echo "HIT: $f"; done
（无输出）

$ grep -rl 'net/minecraftforge' .
（无命中）
```

真实 jar 内同样：

```
net/minecraftforge          -> 0 class files
net/minecraftforge/eventbus -> 0 class files
cpw/mods                    -> 0 class files
```

顺带确认源码侧也无残留：`grep -rn 'net\.minecraftforge' src/` → 无命中。

**关于 `android/*` 引用**（任务书没要求，但我顺手查了，因为 mod 自述"MC JVM 是纯 OpenJDK，加载不到 android.* 类"）：扫描全部 class 的常量池 `Class` 项，**0 个** `android/*` 引用。早期用裸 `grep android/` 得到的 26 个"命中"全是包名 `com/mcefandroid/mcef` 的子串误报，已排除。✅

### 2.6 外部依赖可解析性（额外核对）

jar 内引用、但不在 jar 内的类，逐个对真实运行时 jar 验证：

| 外部引用 | 提供方 | 状态 |
|---|---|---|
| `net/minecraft/client/Minecraft`、`com/mojang/blaze3d/*` | MC 1.21.1 | ✅ 在 merged jar 中 |
| `net/neoforged/neoforge/common/NeoForge`、`.../client/event/RenderFrameEvent$Pre` | NeoForge 21.1.220 | ✅ 在 neoforge-universal 中 |
| `net/neoforged/bus/api/IEventBus` | bus-8.0.5 | ✅ |
| `net/neoforged/fml/common/Mod` | loader-4.0.42 | ✅ |
| `org/lwjgl/opengl/GL11`、`GL12` | lwjgl-opengl-3.3.3 | ✅ |
| `org/apache/logging/log4j/Logger` | log4j-api | ✅ |
| `okhttp3/*`、`okio/*` | **compileOnly** | ⚠️ 见下 |

**`okhttp3` / `okio` 是 `compileOnly`，不打进 jar**（`build.gradle` 有意如此）。只有 3 个 class 引用它们，全部在 `OkHttpProgressInterceptor` 及其内部类里：

```
net/ccbluex/liquidbounce/mcef/listeners/OkHttpProgressInterceptor.class
net/ccbluex/liquidbounce/mcef/listeners/OkHttpProgressInterceptor$ProgressResponseBody.class
net/ccbluex/liquidbounce/mcef/listeners/OkHttpProgressInterceptor$ProgressResponseBody$1.class
```

这 3 个 class 只在 LB 自身存在 OkHttp 时才会被加载，**加载器不会主动加载它们**，因此不会导致 mod 加载失败。但如果运行环境缺 OkHttp 且有人触碰这个拦截器，会 `NoClassDefFoundError`。这属于 `build.gradle` 里已声明的设计取舍，不是打包缺陷。**判定：通过（已知且可接受的运行期风险，非加载期风险）。**

---

## 任务三：附加 —— 产物 jar 本体检查

因为 `build/libs/` 下存在真实产物，我顺带做了结构检查（只读）：

| 检查 | 结果 |
|---|---|
| jar 存在且非空 | ✅ `mcef-neoforge-2.4.0-1.21.1-android.jar`，81370 字节 |
| zip 完整性 `unzip -t` | ✅ `No errors detected in compressed data` |
| 必需条目 | ✅ `META-INF/MANIFEST.MF`、`META-INF/neoforge.mods.toml`、`pack.mcmeta` 齐全 |
| class 数量 | ✅ 78，与 `/tmp/outcls` 一一对应（无缺失、无多余） |
| 重复条目 | ✅ 无 |
| 签名残留（`*.SF/*.RSA/*.DSA`） | ✅ 无（未签名，符合预期） |
| 占位符残留 | ✅ 0 |
| `pack.mcmeta` 的 `pack_format` | ✅ `34`，等于 MC 1.21.1 的 resource format（从 `minecraft_1.21.1_client.jar` 的 `version.json` 读出：`pack_version: {resource: 34, data: 48}`） |
| MANIFEST | ✅ 含 `Specification-Title`/`Implementation-Version` 等，`Implementation-Version=2.4.0-1.21.1-android` 与 toml 一致 |

**关于 `/tmp/outcls` 与 jar 内 class 的字节差异**：文件字节不同（如 `MCEFApp.class`：outcls 240 字节 vs jar 355 字节），但差异**只在调试属性**。我对全部 78 个 class 做了归一化比对——剔除 `LocalVariableTable` / `LocalVariableTypeTable`，并把常量池索引与缩进归一化后：

```
$ for f in $(find /tmp/outcls -name '*.class'); do strip2.py "/tmp/outcls/$f" "/tmp/realjar/cls/$f"; done
IDENTICAL: 78 / 78   DIFFERENT: 0
```

即：**78/78 的字节码、方法签名、注解、StackMapTable 全部一致**，唯一差异是 jar 内 class 保留了局部变量名与泛型签名表（`-g` / `-parameters` 一类编译选项差异）。这解释了全部文件大小差异，不影响任何 ABI 结论。

> 说明：一开始用朴素 `diff` 得出"77 相同 / 1 不同"，是**误报**——`CefKeyEvent.class` 的常量池条目重新编号导致 `InnerClasses` 行对齐差异。改用剔除常量池编号的归一化比对后，该差异消失。

---

## 附录：反向对照实验（证明校验有效）

为排除"校验器太松所以什么都 PASS"，我构造了 12 个故意改坏的变体，走同一个 harness：

| 变体 | 改动 | FML 4.0.42 的实际反应 | 是否符合预期 |
|---|---|---|---|
| A | 占位符**不**展开 | ❌ `Illegal version number specified mod_version` | ✅ 正确拒载 |
| B | `type=` → `mandatory=true` | ⚠️ **PASS**（静默回落到 `REQUIRED`） | 说明 `mandatory` 是死键 |
| C | 删 `modLoader` | ❌ `Missing ModLoader in file` | ✅ 正确拒载 |
| D | `license=""` | ❌ `Missing license` | ✅ 正确拒载 |
| E | 依赖 `neoforge` → `forge` | ⚠️ **PASS**（解析期不校验 modId 是否存在） | 真正报错在 `ModSorter` 阶段 |
| F | `version="v2.4.0"` | ❌ `Illegal version number specified v2.4.0` | ✅ 正确拒载 |
| G | `modId="MCEF"` | ❌ `Invalid modId found : MCEF` | ✅ 正确拒载 |
| H | `versionRange="21.1+"` | ⚠️ **PASS**（Maven 接受它作为 soft version） | 合法但语义不同 |
| I | `loaderVersion="[99,)"` | ⚠️ **PASS**（解析期不校验语言版本匹配） | 报错延后到 `findLanguage` |
| J | `loaderVersion="banana"` | ⚠️ **PASS**（同上，`VersionRange` 构造被吞） | 报错延后 |
| K | 删 `loaderVersion` | ❌ `Missing ModLoader version in file` | ✅ 正确拒载 |
| L | 删 `[[mods]]` | ❌ `Missing mods list` | ✅ 正确拒载 |

本工程的真实 toml 与上表 A/C/D/F/G/K/L 这 7 个"必挂"项全部相反 —— 它每一项都正确填写。B/E/H/I/J 这 5 个"静默通过"的坑，本工程也都没有踩（用的是 `type`、`neoforge`、合法区间、`[4,)`）。

---

## UNVERIFIED 项

以下内容本次**无法**静态验证，明确标注：

1. **实际游戏内加载**：未启动 Minecraft，未做 `runClient`。所有"加载成功"结论均基于 FML 4.0.42 解析器在独立 JVM 中的实跑，**不等于**真实客户端已加载。
2. **native 库与 IPC**：`libmcef.so` 的 JNI 符号、`.cefhost` 进程、`127.0.0.1:39090` 通信均未验证（无设备环境）。
3. **`McefNative` 的 native 方法绑定**：未用 `javac -h` 生成头文件比对。
4. **`build.gradle` 的 `processResources.expand` 在真实 Gradle 下的行为**：我是在 Python 里模拟 `expand` 语义做替换，未实跑 Gradle。不过真实 jar 内占位符已正确展开，间接证明了 `expand` 工作正常。
5. **`okhttp` 缺失时的运行期行为**：仅静态推断，未实测。
6. **`com.cinemamod.mcef.*` 与上游 CinemaMod MCEF 的 API 兼容性**：未获取上游 jar 做二进制对比。
7. **`pack.mcmeta` 缺 `supported_formats` 在特定 MC 版本的严格性**：`ResourcePackLoader` 把它当可选字段（默认 `-1`/空），但未做端到端资源包加载测试。

---

*报告生成于 2026-12-14。全程只读，未修改源码，未运行 Gradle。*
