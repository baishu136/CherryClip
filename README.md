# CherryClip · 樱桃剪贴板

<p align="center"><img src="docs/icon-512.png" width="120" alt="CherryClip"></p>

参照 [CherryHQ/cherry-studio-app](https://github.com/CherryHQ/cherry-studio-app)（Cherry Mobile 切页动效、Geist 色彩令牌、分层圆角与分组列表布局）与 [mihonapp/mihon](https://github.com/mihonapp/mihon)（自适应导航栏、胶囊指示器与矢量动画图标交互）的设计规范，在设计知识库 [baishu136/design-knowledge-base](https://github.com/baishu136/design-knowledge-base) 指导下实现的 Android 剪贴板工具。

- 包名：`com.cherryclip.app`
- 技术栈：Kotlin · Jetpack Compose · Material3 · SQLite（WAL 日志模式 + 增量内存同步）· Gson · ZXing
- 最低版本：Android 8.0（API 26），目标 SDK 35，编译 SDK 36
- 当前版本：`1.6.3`（`versionCode = 11`，主界面与卡片操作重构、移除常用片段页与顶栏同步按钮、支持分区拖拽排序与剪切）
- 应用图标：白色底 + 紫蓝剪贴板堆叠图形，自适应图标（前台为 `res/mipmap-*dpi/ic_launcher_foreground.png`，按 108dp 画布生成，图形主体对角线控制在 72dp 圆形遮罩内）
- 动效与流畅度：参数溯源、设计系统对齐与迁移差异见 [`docs/MOTION-KB-ALIGNMENT.md`](docs/MOTION-KB-ALIGNMENT.md)，验证记录见 [`docs/UI-MOTION-VERIFICATION.md`](docs/UI-MOTION-VERIFICATION.md)

**界面与导航结构**：应用精简为「剪贴板」「设置」两大一级页面，采用统一标题与中性色表面，绿色用于主操作（右上角仅保留单一绿色「新建」按钮，移除同步按钮；移除独立常用片段页及跳转入口）。剪贴板页把搜索、筛选与标签条放在标题下方，每张卡片顶部集成「编辑 / 删除 / 复制 / 剪切」与「置顶 / 拖动」，底部显示「[类型] 锁标/时间 · 文本数」。窄屏使用 2 项底部导航，宽度 ≥ 600dp 时改用侧栏，切页保留状态并支持重选回顶。

---

## 一、构建

```bash
# 环境要求：JDK 17、Android SDK（platform 36 / build-tools 34+）
# 首次构建前，复制 local.properties.example 为 local.properties 并填写 SDK 路径
#   sdk.dir=C\:\\Users\\<你的用户名>\\AppData\\Local\\Android\\Sdk

gradlew.bat assembleDebug          # 输出：app/build/outputs/apk/debug/app-debug.apk
gradlew.bat testDebugUnitTest      # 单元测试（26 个用例）
gradlew.bat lintDebug              # Lint 检查
gradlew.bat installDebug           # 连接设备后直接安装
```

已构建好的安装包：**`CherryClip-debug.apk`**（本目录根下）。

### 开屏、导航与动效

- **开屏与浮窗**（开屏与锚定下拉菜单参考 [OmniDownloader](https://github.com/baishu136/OmniDownloader)）：AndroidX 系统开屏展示剪贴板图标；Android 12+ 使用系统退出动画，旧版以 400ms 淡出与 16dp 上移衔接；重建 Activity 不重复播放。`QuickPasteActivity` 半屏浮窗采用 Cherry Mobile `fade_from_bottom`（`250ms` settle）入场与可中断返回退场，并禁用窗口双重暗幕以保持单一柔和遮罩。
- **自适应导航栏交互**（参考 Mihon `4823ba69`）：应用收拢为「剪贴板」与「设置」2 个顶级页签；剪贴板图标按下扣夹并填充纸面，设置图标旋入并填充齿轮。形变、填充和胶囊跟随当前动画进度，连续点按时可中断，首屏直接显示选中状态。
- **Cherry Mobile 切页与菜单**：窄屏使用 `250ms` settle 曲线，内容沿导航方向微移并轻淡入。宽屏使用 `160ms` 原地淡入。隐藏页面保留布局和状态，切页只绘制当前页。设置分段条、浮窗和锚定菜单沿用各自的动效节奏。
- **流畅度与无障碍**：SQLite 启用 WAL 日志模式并缓存列索引；写操作通过 `writeMutex` + 增量内存发布消除全表重扫；图片缩略图经 `ClipImageCache`（1/8 堆上限 LRU + 2 的幂下采样）异步解码；统一预分配 `CherryShapes` 静态圆角与 `@Immutable` 模型。所有动画遵循系统动画开关（`animator_duration_scale = 0` 时直接跳至终态）。

锚定菜单代码适配自 OmniDownloader，MIT 授权见 [版权声明](docs/third-party/OmniDownloader-LICENSE.txt)。

### 迭代版本历史（核心节点）

- **v1.2.0 (`versionCode = 3`)**：全面对齐 Cherry Mobile Geist OKLCH 设计令牌（分离 `controlActive` 与 4 档单调边框）、引入 `CherryShapes` 静态形状池、`@Immutable` 数据模型、SQLite WAL + 列索引缓存、增量仓库同步与 `ClipImageCache`。
- **v1.3.0 (`versionCode = 4`)**：引入 `animation-graphics` 依赖，新增 6 组矢量动画资源与 Mihon 风格 `CherryAdaptiveNavScaffold`（紧凑底栏 / ≥600dp 侧边栏、首次组合防抖与重选回顶）。
- **v1.4.0 (`versionCode = 5`)**：上线 Cherry Mobile `CherryPageHost` 平行切页、`CherrySectionGroup` / `CherrySegmentedTabs` 分组布局、Edge-to-Edge 全屏适配与 `QuickPasteActivity` `fade_from_bottom` 转场；消除后台协程泄漏并增加 `LazyColumn` `contentType`。
- **v1.4.1 (`versionCode = 6`)**：提升暗色模式下卡片内嵌 `surfaceElevated`（`#252525`）层级，修复深色主题内 `COLOR` / `CODE` 与弹窗内嵌块在 `#1A1A1A` 卡片上的对比度问题并清理冗余导入。
- **v1.5.0 (`versionCode = 7`)**：围绕滑动与切页开展系统性性能优化：
  - **主线程零 I/O 与线程隔离**：`ClipRepository` 全部写库/分类/删除协程切至 `Dispatchers.IO` 并暴露专用计数流 `clipCount`；`ClipImageCache` 增加 `Semaphore(2)` 解码并发限流与 Single-Flight 在途请求合并。
  - **滑动（Scrolling）**：基于 `IndicationNodeFactory`（`Modifier.Node`）重写 `CherryPressIndication` 零 `@Composable` 按压修饰符；`ClipCard` 去除常驻 `animateColorAsState` 改由 `drawWithCache` + 单一按 `item.id` 键控选态动画绘制边框/背景、裁剪超长文本预览（`truncateCardPreview`）、定高 `150.dp` 缩略图占位防跳动；`HomeScreen` 实现单趟 O(N) 统计快照（`buildHomeClipSnapshot`）、70ms 搜索防抖、`LazyRow` 标签条与大于 10 条先跳后滚的智能回顶；`MainActivity` 通过 `HomeRoute`/`SettingsRoute` 隔离订阅避免跨页无效重组。
  - **切页（Page Switching）**：`CherryClipTheme` 缓存顶层配色并监听系统动画开关注入 `LocalAnimatorsEnabled`；`CherryPageHost` 移除过渡期子节点增删重组并缩短退场 Overdraw 窗口（`110ms` / 宽屏 `90ms`）；`CherryNavButton` 合并 6 路动画为 2 路标量进度并在 Draw 阶段通过 `Canvas`/`BasicText` ColorProducer 插值着色（切换期间 0 文本重排）；`SettingsScreen` 由 `Column + verticalScroll` 重构为 `LazyColumn`；`QuickPasteActivity` 遮罩改由 `drawBehind` 绘制、开关浮窗 0 整树重组。
- **v1.6.0 (`versionCode = 8`)**：UI 重构与核心功能迭代：
  - 首页顶栏移除同步按钮仅保留绿色「新建记录」主按钮；全量下线「常用片段」独立页面、导航标签、设置入口、详情页收藏按钮与快捷面板切换（数据库保留 `snippets` 表及 JSON 备份兼容字段以确保旧备份平滑导入）。
  - 重构 `ClipCard` 布局：顶部动作栏左侧放置「编辑 / 删除 / 复制 / 剪切」，右侧放置「置顶 / 拖动」；底部左侧放置「类型 + 锁标 + 时间」，右侧靠边显示「文本数 / 图片大小」。
  - 新增「剪切」（复制后立即移出列表；图片条目经 `ClipboardHelper.copyImageStaged` 暂存 FileProvider 授权缓存区再删除原条目）与分区内自由拖拽排序（`DB_VERSION = 2` 新增 `sort_order` 持久化，拖拽偏移经 `FloatState` + `graphicsLayer` 读取保持零重组）。
- **v1.6.1 (`versionCode = 9`)**：收紧 `ClipCard` 底部左侧容器权重分配，修复链接类卡片右侧文本计数未严格贴右对齐的问题，并更新示例文案。
- **v1.6.2 (`versionCode = 10`)**：在 `ClipRepository` 中通过 SHA-256 摘要与 `ClipDescription.timestamp` 持久化记录最近已处理/写入的系统剪贴板状态，修复冷启动恢复焦点或监听服务重触发时被剪切条目回流或拖拽顺位被重置的问题，并优化拖拽释放后等待 IO 落库的防回弹衔接。
- **v1.6.3 (`versionCode = 11`)**：将拖拽把手改写为基于 `awaitEachGesture` 的独占竖向拖动手势流（`2.dp` 低起手阈值、消费按下与移动事件），彻底消除与父卡片点击/长按多选及列表滚动的竞争，并稳定 `animateItem` / `zIndex` 修饰符结构。

### 关于中文路径 & 单元测试

本工程位于含中文的路径下，因此 `gradle.properties` 中有两处必要配置，**请勿删除**：

| 配置 | 作用 |
|---|---|
| `android.overridePathCheck=true` | 关闭 AGP「路径含非 ASCII 字符」的拦截 |
| `org.gradle.jvmargs` 中**不加** `-Dfile.encoding=UTF-8` | 守护进程会把测试 worker 的 classpath 写入 `@argfile`，Windows JVM 启动器按本地编码（中文系统 GBK）读取它。若守护进程用 UTF-8 写入，中文路径会被读成乱码，JUnit 会报 `ClassNotFoundException`。 |

源码文件编码由 Kotlin / javac 各自的 UTF-8 选项保证，不受影响。

---

## 二、功能一览

### 1. 多渠道采集（适配 Android 10+ 后台剪贴板限制）
| 方式 | 入口 | 说明 |
|---|---|---|
| 切回应用自动同步 | `MainActivity.onWindowFocusChanged` | 回到应用即读取系统剪贴板（文本 / 图片） |
| 快捷设置磁贴 | `ClipboardTileService` + `QuickPasteActivity` | 下拉控制中心添加「CherryClip」，一键呼出半屏浮窗，点选即复制并返回 |
| 选词即存 | `ShareCaptureActivity`（`ACTION_PROCESS_TEXT`） | 任意 App 长按选词 →「存入 CherryClip」 |
| 系统分享 | `ShareCaptureActivity`（`ACTION_SEND`） | 分享文本 / 图片到 CherryClip 永久归档 |
| 常驻通知栏 | `ClipboardMonitorService`（前台服务） | 可选开启，下拉随时同步 / 呼出 |

### 2. 智能识别与富预览
`ContentClassifier` 自动归类并给出专属渲染：

- **链接**：域名 + 「打开」快捷按钮（去 `www.` 归一化）
- **验证码**：抽取 4–8 位数字，渲染「复制验证码 482910」绿色药丸
- **颜色**：`#RGB` / `#RRGGBB` / `#AARRGGBB` / `rgb()/rgba()` → 归一化 HEX + 实时色块
- **代码 / JSON**：等宽字体代码块容器，标注语言（JSON / Kotlin / JS / Python / SQL / Shell …）
- **邮箱 / 电话**：一键发信 / 拨号
- **图片**：缩略图预览，可回写系统剪贴板
- **敏感内容**：命中 API Key、`password:` 模式、银行卡号时打锁标，并可设置自动跳过

### 3. 整理与批量操作
- 点击卡片主体即可快速复制，长按进入多选；支持置顶、自定义 `#标签`、全文 / 标签 / 类型筛选与搜索（类型筛选收在搜索框右侧下拉菜单内，展开后可选全部 / 置顶 / 链接 / 代码 / 验证码 / 颜色 / 图片）
- 卡片顶部直观操作条：左侧依次为 **编辑**（打开详情与文本工具箱）、**删除**、**复制**、**剪切**（复制并立即移出列表，图片先拷贝至临时 FileProvider 目录保障外部可粘贴）；右侧为 **置顶** 与 **拖动排序** 把手
- 多选合并复制：换行 / 空行 / 空格 / 逗号 / 无分隔，可选「仅复制」或「另存为新条」
- 单条详情页：编辑标题、内容、标签；分享；删除；生成二维码

### 4. 智能文本工具箱（`TextTransformers`）
清理空行空格 · **去除链接追踪参数**（`utm_*`、`fbclid`、`gclid`、`spm`、`igshid` 等 20+ 项）· JSON 美化 / 压缩 · Base64 编解码 · URL 编解码 · 大小写 / 首字母大写 · 提取链接 / 邮箱 / 数字

### 5. 分区自由拖拽排序（`DB_VERSION = 2`）
长按或直接抓起卡片右上角 `拖动排序` 把手上下移动即可实时换位（置顶区与普通区互不越界），拖拽过程由 `FloatState` + `graphicsLayer` 驱动且列表靠近上下边缘时自动平滑滚屏，松手即写入 SQLite `sort_order` 持久化。

### 6. 隐私锁与数据管理（`SettingsScreen` / `AppLockScreen`）
- 4–8 位数字 **PIN 应用锁**（SHA-256 存储），主页与快捷浮窗均受保护
- 自动去重、跳过敏感内容、复制触感反馈
- 历史数量上限（100 / 500 / 1000 / 不限；置顶不受限）、按天自动清理、一键清空未置顶
- **JSON 全量备份导出 / 合并恢复**（SAF 文件选择器）

---

## 三、目录结构

```
剪切板/
├── build.gradle.kts                 根构建脚本（AGP 9.1.0 / Compose 插件 2.4.20）
├── settings.gradle.kts
├── gradle.properties                ⚠️ 中文路径相关配置，勿删
├── local.properties                 SDK 路径（不入库，见 .example）
├── gradlew / gradlew.bat / gradle/  Gradle 9.5.0 Wrapper
├── CherryClip-debug.apk             已构建安装包
└── app/
    ├── build.gradle.kts
    └── src/
        ├── main/
        │   ├── AndroidManifest.xml
        │   ├── java/com/cherryclip/app/
        │   │   ├── CherryClipApp.kt               Application + 通知渠道
        │   │   ├── MainActivity.kt                主界面、页面路由、全部 Sheets 编排
        │   │   ├── QuickPasteActivity.kt          磁贴/通知呼出的半屏快捷浮窗
        │   │   ├── ShareCaptureActivity.kt        分享 / 选词 静默入库
        │   │   ├── clipboard/
        │   │   │   ├── ClipboardHelper.kt         读写剪贴板、图片剪切暂存、分享、打开链接/拨号/发信
        │   │   │   ├── ClipboardMonitorService.kt 前台监听服务
        │   │   │   └── ClipboardTileService.kt    快捷设置磁贴
        │   │   ├── data/
        │   │   │   ├── ClipDatabaseHelper.kt      SQLite 表结构（WAL + 列索引缓存 + DB_VERSION=2 sort_order）
        │   │   │   ├── ClipImageCache.kt          图片下采样 + LRU 内存缓存
        │   │   │   └── ClipRepository.kt          仓库层：增量同步、分区重排、剪贴板防重抓、留存与备份
        │   │   ├── model/
        │   │   │   ├── ClipModels.kt              @Immutable 数据模型与枚举
        │   │   │   ├── ContentClassifier.kt       内容智能识别
        │   │   │   ├── TextTransformers.kt        文本变换与模板变量
        │   │   │   └── QrCodeGenerator.kt         ZXing 二维码
        │   │   └── ui/
        │   │       ├── theme/CherryTokens.kt      Geist 设计令牌（色彩、8dp 圆角刻度、CherryShapes）
        │   │       ├── theme/Theme.kt             主题装配（3 字重排印）+ Edge-to-Edge 系统栏
        │   │       ├── components/                自适应 2 Tab 矢量导航栏、切页宿主、分组行/分段条、筛选菜单、剪贴卡、Sheet
        │   │       └── screens/                   主页 / 设置 / PIN 锁屏
        │   └── res/                               图标（自适应）、导航动画矢量、主题、字符串、FileProvider
        └── test/java/com/cherryclip/app/          单元测试（识别 / 变换 / 二维码 / 菜单定位 / 图片缓存 / 动效与令牌 / 性能辅助函数）
```

---

## 四、设计体系对照

| 角色 | 浅色 | 深色 | 参考令牌 |
|---|---|---|---|
| 画布背景 | `#F5F5F5` | `#000000` | `--background` |
| 卡片 / 浮层表面 | `#FFFFFF` | `#1A1A1A` | `--card` / `--popover` |
| 内嵌高一级表面 | `#EBEBEB` | `#252525` | `surfaceElevated` |
| 主文本 | `#171717` | `#EDEDED` | `--foreground` |
| 主操作色 | `#107D32` | `#00CA50` | `--primary` |
| 控件激活绿 | `#24B242` | `#24B242` | `controlActive`（Switch 等状态控件） |
| 品牌红 | `#FF5757` | `#FF5757` | `--brand` |
| 边框（4 档单调） | `0x0D/0x15/0x36/0x70` 黑透 | `0x12/0x17/0x3D/0x8A` 白透 | `borderSubtle` / `border` / `borderStrong` / `borderSelected` |
| 分类标签 | blue / green / amber / red / violet 浅色档 | 深色高对比档 | `--tag-*` |
| 圆角刻度（基准 8dp） | `4.8 / 6.4 / 8 / 11.2 / 14.4 / 17.6 / 20.8 / 24 / 999dp` | 同 | `--radius-*` / `CherryShapes` |

---

## 五、已做验证

| 项目 | 结果 |
|---|---|
| `gradlew.bat testDebugUnitTest` | 26/26 通过（ContentClassifier 5、TextTransformers 4、OptionMenuPlacement 4、ClipImageCache 3、CherryMotionAndTokens 3、PerformanceHelpers 6、QrCodeGenerator 1） |
| `gradlew.bat assembleDebug` | BUILD SUCCESSFUL，产出 `app-debug.apk`（`19,582,874` 字节，已同步至根目录 `CherryClip-debug.apk`，SHA-256：`2B6F1753ED43326D8B6419B75CDFB88AFEE650F78A47979B302B5498D4821685`） |
| `gradlew.bat lintDebug` | BUILD SUCCESSFUL（0 个错误，42 个警告，1 个提示） |
| Android 15 / API 35 模拟器实测（`v1.6.3`） | 完成无同步按钮顶栏、2 项底部导航/宽屏 `NavigationRail`、卡片顶部 6 键操作栏与底部右对齐字数、独占把手拖拽重排及冷重启顺位持久化、点击编辑弹窗、剪切扣减且冷重启不回流、深浅色模式及 `QuickPasteActivity` 全链路实测，logcat 无报错 |

---

## 六、常见问题

**Q：Android 10+ 后台复制的内容抓不到？**
A：系统限制后台读取剪贴板。请用「切回应用自动同步」、控制中心磁贴、选词菜单或系统分享，任一方式都不需要 Root 或无障碍权限。

**Q：通知栏常驻 / 磁贴没反应？**
A：需要授予通知权限（Android 13+ 会弹窗申请）；磁贴需在控制中心编辑页手动添加一次。

**Q：备份能跨机恢复吗？**
A：文本、片段与图片元数据可以；图片原文件不入 JSON，跨机恢复后仅保留记录与尺寸信息。

---

## ☕ 赞助与支持

如果 CherryClip 对您有帮助，欢迎赞助支持作者！您的支持是持续维护与迭代的最大动力。

| 微信支付 (WeChat Pay) | 支付宝 (Alipay) |
| :---: | :---: |
| <img src="docs/images/sponsor_wechat.jpg" width="240" alt="微信支付" /> | <img src="docs/images/sponsor_alipay.jpg" width="240" alt="支付宝" /> |
