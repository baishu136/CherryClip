# 界面与动效验证报告（v1.6.3）

## 2026-11-22 v1.6.3 UI 重构、拖拽排序与剪切回归验证（`versionCode = 11`）

### 一、构建、单元测试与静态检查

执行 `.\gradlew.bat testDebugUnitTest assembleDebug lintDebug --console=plain`：

- **结果**：`BUILD SUCCESSFUL`（退出码 0）。
- **JVM 单元测试（26/26 通过，0 失败、0 跳过、0 错误）**：
  - `ContentClassifierTest`：5 项通过
  - `TextTransformersTest`：4 项通过
  - `OptionMenuPlacementTest`：4 项通过
  - `ClipImageCacheTest`：3 项通过
  - `CherryMotionAndTokensTest`：3 项通过（验证 2 个主导航 Tab 枚举与令牌）
  - `PerformanceHelpersTest`：6 项通过（新增分区重排 `applyReorderedClipIds`、计数文案 `formatClipCountLabel` 与跨进程剪贴板摘要+时间戳跳重 `shouldSkipAutoCapturedClipboard` 用例）
  - `QrCodeGeneratorTest`：1 项通过
- **Lint 检查**：`0 errors, 42 warnings, 1 hint`（无 Fatal / Error 阻断项）。
- **安装包产物**：根目录 [`CherryClip-debug.apk`](file:///f:/AGENT/Gemini/剪切板/CherryClip-debug.apk) 与 `app/build/outputs/apk/debug/app-debug.apk` 一致：
  - 文件大小：`19,582,874` 字节
  - SHA-256：`2B6F1753ED43326D8B6419B75CDFB88AFEE650F78A47979B302B5498D4821685`

### 二、Android 15 / API 35 模拟器实测（`Myune_Android15_API35`，`-gpu guest`）

实测脚本核验已安装 `versionCode=11 / versionName=1.6.3`，核心结果及截图（`build/ui-qa/`）如下：

1. **顶栏与 2 标签导航重构**（`v163-home-light.png`、`v163-settings-light.png`）：首页顶栏仅保留品牌、标题、数量徽标与单一绿色「新建记录」`+` 按钮（同步按钮已移除）；底部导航栏与设置页、快捷浮窗均已移除「常用片段」入口，`设置`页右上标签显示 `v1.6.3`。
2. **卡片结构重构与右对齐**（`v163-home-light.png`、`v163-home-dark.png`）：卡片顶部动作栏左起为 `编辑` / `删除` / `复制` / `剪切`、右起为 `置顶` / `拖动排序`；底部左侧为类型/锁标/时间、右侧严格靠右显示字符数。
3. **拖拽排序与冷重启持久化**（`v163-after-drag.png`）：通过 `拖动排序` 把手将第二项下拖换位（`Card1 Y=1343, Card2 Y=1736` → `Card2 Y=1032, Card1 Y=1654`），执行 `am force-stop` 冷重启后顺位仍保持（`Card2 Y=1274, Card1 Y=1896`），未因聚焦重抓剪贴板而回弹。
4. **编辑弹窗与剪切不回流验证**（`v163-edit-sheet.png`、`v163-after-cut.png`）：点击 `编辑` 打开详情与工具箱 Sheet（已移除 `存为常用片段` 按钮）；点击 `剪切` 弹出系统剪贴板浮窗并使计数从 `5 → 4`，随后 `am force-stop` 冷重启后计数仍为 `4`，已剪切条目未回流。
5. **深色模式、`QuickPasteActivity` 与宽屏侧栏**（`v163-home-dark.png`、`v163-quickpaste-dark.png`、`v163-wide-rail.png`）：深色主题下文字与边界对比度清晰；`QuickPasteActivity` 无常用片段切换项；`wm size 2400x1600` 下左侧正确切换为 2 Tab `NavigationRail`；`logcat` 过滤 `AndroidRuntime:E` / `FATAL:E` 为空。

---

## 2026-11-21 主页面动效复测（v1.5.0）

- 验证命令为 `.\gradlew.bat testDebugUnitTest assembleDebug lintDebug --console=plain`。23 项单元测试通过，Lint 0 错误。
- 在 Android 15 / API 35 的 `Myune_Android15_API35` 只读运行实例上覆盖三个标签、快速连点、系统返回、重新点选回顶、切页后恢复滚动和搜索状态、搜索清除、长按多选、深浅色、宽屏侧栏和系统动画比例动态切到 0。附加验证覆盖 360dp 屏宽与 200% 字体下的导航标签、新建片段入口、快捷设置磁贴打开浮窗及片段切换。
- 性能对照使用同一模拟器、1080 × 2400、420 dpi、SwiftShader、同一份本地数据（36 条合成记录及 4 条内置样例）。每版先热身，再测两轮，每轮按剪贴板、片段、设置循环切换共 18 次，点击间隔约 300 ms。记录 `dumpsys gfxinfo ... framestats`；总帧 P95 来自系统汇总，主线程 P95 使用每轮最近 120 个有效帧的 `SyncQueued - HandleInputStart`。

配对复测以新版开始，随后在同一设备和数据上换回旧版再测。时间单位为毫秒。

| 安装包 | 主线程 P95，两轮 | 整帧 P95，两轮 | 系统标记的卡顿帧比例，两轮 |
| --- | ---: | ---: | ---: |
| 修改前 APK | 88.07 / 49.59 | 150 / 101 | 41.99% / 24.91% |
| 本次交付 APK | 15.32 / 9.04 | 105 / 57 | 61.11% / 39.51% |

更早的旧包测试，主线程 P95 为 38.65 / 34.91，整帧 P95 为 77 / 65。新版第一次冷装后的整帧 P95 一度达到 2550 / 200，GPU 计数多次命中 4950 ms 超时桶。配对复测的主线程耗时降低，但模拟器卡顿帧比例没有改善。这些结果不能用于判断真机帧率。

截图位于 `build/ui-qa/motion-preview.png`，原始帧数据位于 `build/motion-emulator/`。根目录的 `CherryClip-debug.apk` 与 Gradle 构建产物的 SHA-256 均为 `7E68B7B3FDD69D0DDF27B5E9C6879820FCC66DEBFCC222D7AA3FB974DBF6AF17`，APK v2 签名已验证。

## 2026-11-17 历史验证

验证日期：2026-11-17。覆盖范围：`v1.2.0` → `v1.5.0`（`versionCode = 7`，滑动与切页流畅度重点优化）。

## 一、构建、单元测试与静态检查

在代码与测试完成定稿后执行：

```bash
.\gradlew.bat testDebugUnitTest assembleDebug lintDebug --console=plain
```

- **结果**：`BUILD SUCCESSFUL`（退出码 0）。
- **JVM 单元测试（23/23 通过，0 失败、0 跳过）**：
  - `ContentClassifierTest`：5 项通过
  - `TextTransformersTest`：4 项通过
  - `OptionMenuPlacementTest`：4 项通过
  - `ClipImageCacheTest`：3 项通过
  - `CherryMotionAndTokensTest`：3 项通过
  - `PerformanceHelpersTest`：3 项通过（验证单遍 O(N) 快照计数去重与超长卡片文本预览裁剪）
  - `QrCodeGeneratorTest`：1 项通过
- **Lint 检查**：`0 errors, 33 warnings`（主要为依赖版本及非阻断代码风格提示）。
- **安装包产物**：根目录 [`CherryClip-debug.apk`](file:///f:/AGENT/Gemini/剪切板/CherryClip-debug.apk) 与 `app/build/outputs/apk/debug/app-debug.apk` 一致：
  - 文件大小：`19,658,832` 字节
  - SHA-256：`93EC7EBB3A928AAD746FF4C3BFA9B32B301B583DAFFB56E62565C50E2764817C`

## 二、Android 15 / API 35 模拟器实测（`Myune_Android15_API35`，`-gpu guest`）

通过 `adb` 安装 `versionCode=7 / versionName=1.5.0` 构建包，注入至多 30 条混合剪贴记录（含长段落测试文本、长 JSON、代码块、多个颜色 HEX、网址、验证码与联系方式）后完成以下实测（截图保存在 `build/ui-qa/`）：

1. **快速 Fling 滑动与回顶**（`v150-home-scrolled.png`、`v150-home-top.png`）：连续快速上下滑动 30 条混合/超长内容卡片无异常卡死或排版溢出，`drawWithCache` 圆角边框与暗色内嵌对比度清晰；再次点击底部「剪贴板」导航项触发 `>10` 条先跳转后平滑回顶。
2. **长按多选与单选/取消态切换**（`v150-selected.png`）：长按卡片立即显现单选圆环与底部多选操作栏，选中高亮与 `1.5.dp` 边框动画正常。
3. **三大视图切页与 `SettingsScreen` `LazyColumn` 滚动**（`v150-snippets-light.png`、`v150-settings-light.png`、`v150-settings-scrolled.png`、`v150-home-dark.png`）：紧凑屏平行切页、`LazyRow` 标签/分类条、`v1.5.0` 设置页按组懒加载列表滚动、明暗主题切换与底部按钮正常。
4. **快捷浮窗与响应性**（`v150-quickpaste-dark.png`、`v150-quickpaste-snippets.png`）：`QuickPasteActivity` 经 `drawBehind` 绘制遮罩入场、切至「常用片段」与返回无双重暗幕或闪烁。
5. **宽屏适应与减弱动态实时监听**（`v150-wide-rail.png`）：临时 `2400x1600` 尺寸正确展示左侧 `CherryNavigationRail`；不重启应用实时切换 `animator_duration_scale = 0 -> 1` 验证 `ContentObserver` 工作正常并已恢复系统设置与清空测试数据。
6. **WAL 日志与运行日志**：通过 `run-as com.cherryclip.app ls -la databases/` 核实生成 `cherry_clip.db-wal` 与 `cherry_clip.db-shm` 文件；全过程过滤 `AndroidRuntime:E` / `FATAL:E` 输出为空（0 崩溃）。

## 三、未覆盖与边界说明

- **未在真实物理硬件设备上测试**，且未在 Android 8.0–11 真机上单独复测旧版兼容开屏退出动画。
- **硬件帧率限制说明**：本机 AVD 仅可在 `-gpu guest`（SwiftShader `llvmpipe` 软件光栅化）下运行，`dumpsys gfxinfo` 中 `50th gpu percentile` 为软件模拟渲染数值（`4950ms` 超时桶，UI 阶段中位约 `105–125ms`），不代表真机硬件 GPU 帧率，因此流畅度改进依据架构消除主线程 I/O、消除过渡整树/文本重排与零重组按压机制确认。
