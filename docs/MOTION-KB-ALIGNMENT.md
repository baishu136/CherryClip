# 动效、主题与流畅度：知识库对齐与迁移记录（v1.2.0 → v1.6.3）

## 2026-11-21 主页面与导航重做

- Cherry Studio Mobile 固定在 `e6d157d2ea60`。根据设计知识库的 `cherry-studio-app/design-language/overview.md` 以及上游 [设计规则](https://github.com/CherryHQ/cherry-studio-app/blob/e6d157d2ea604ef65d38ca14e88ba92de706ad8a/DESIGN.md#L194)、[motion.ts](https://github.com/CherryHQ/cherry-studio-app/blob/e6d157d2ea604ef65d38ca14e88ba92de706ad8a/packages/ui/src/motion.ts) 和根页面对搜索的 `fade_from_bottom` 配置，落实中性页面表面、绿色主操作、固定标题和分组间距。窄屏 Tab 的水平微移与轻微上移是 CherryClip 的 Compose 适配。采用 `250ms` settle 曲线，宽屏本地适配为 `160ms` 原地淡入。
- Mihon 固定在 `4823ba69ca65`。核对知识库项目概览及上游 [主页导航](https://github.com/mihonapp/mihon/blob/4823ba69ca65fa707fb89406f3a4c43c9e0053dd/app/src/main/java/eu/kanade/tachiyomi/ui/home/HomeScreen.kt) 和图标变换、填充的实现。CherryClip 用独立绘制的剪贴板、卡片和齿轮图形演绎同类交互。选中与取消共用连续进度，重选有单独的短反馈。动画尊重 Android 系统开关。
- 主页面在首次显示后分批预热，保留搜索内容、筛选和滚动位置。仅排布、绘制当前页，平移与淡入由渲染层完成。搜索过滤和列表统计走后台线程，搜索更新取消旧工作，避免跟切页争用主线程。
- 上游许可分别为 AGPL-3.0 和 Apache-2.0。本轮依据固定版本的设计与行为独立编写 Compose 代码和图形，未搬入上游代码或图标。下文记录此前迭代。[运行验证](UI-MOTION-VERIFICATION.md)


本轮重构参考在线设计知识库 `baishu136/design-knowledge-base`，核心对齐两个上游参考项目规格：

- **Cherry Studio Mobile**（`CherryHQ/cherry-studio-app`，commit `e6d157d2ea604ef65d38ca14e88ba92de706ad8a`）：Geist 色彩令牌、字体字重梯度、分组清单与分段控制布局、切页与浮窗动效词表。
- **Mihon**（`mihonapp/mihon`，commit `4823ba69ca65fa707fb89406f3a4c43c9e0053dd`）：自适应主页导航栏（底栏 / ≥600dp 侧边栏）、动态矢量图标状态机与按压反馈交互流。

所有新增 Kotlin / Jetpack Compose 代码与 XML `<animated-vector>` 资源均依据规格独立编写，未复制任何上游源代码。

---

## 一、引用的规格与对应落位

| 参考来源与规格 | 取用内容 | 本项目落位 |
| --- | --- | --- |
| `mihon` NavigationBar / NavigationRail + `AnimatedVectorPainter` | 紧凑底栏 vs 600dp 侧边栏自适应；冷启动首帧禁止播放 AVD；重选当前 Tab 触发挥动/脉冲与智能回顶；按压 `120ms` 缩放 `0.92f`、释放 `150ms` 回弹；多选模式退出底栏 | [`CherryNavigationBar.kt`](file:///f:/AGENT/Gemini/剪切板/app/src/main/java/com/cherryclip/app/ui/components/CherryNavigationBar.kt)、6 组 `res/drawable/animated_nav_*_{enter,exit}.xml` |
| `cherry-studio-app` Geist Palette & Radius | Geist 浅色/深色表面色阶、4 档单调边框、分离控件激活绿 `controlActive (#24B242)` 与语义 `--primary`、基于 `8dp` 倍比圆角与 3 字重排版（`Normal`/`Medium`/`SemiBold`） | [`CherryTokens.kt`](file:///f:/AGENT/Gemini/剪切板/app/src/main/java/com/cherryclip/app/ui/theme/CherryTokens.kt)、[`Theme.kt`](file:///f:/AGENT/Gemini/剪切板/app/src/main/java/com/cherryclip/app/ui/theme/Theme.kt) |
| `cherry-studio-app` 切页与转场规范 | 一级平行切页：紧凑屏按方向淡入 `180ms` + 轻幅滑入 `220ms`（14dp）+ 退场快速淡出 `110ms`；宽屏侧栏采用原地短淡切（`150ms`/`90ms`）；浮窗采用 `fade_from_bottom`（`250ms` settle） | [`CherryMotion.kt`](file:///f:/AGENT/Gemini/剪切板/app/src/main/java/com/cherryclip/app/ui/components/CherryMotion.kt) 中的 `CherryPageHost` / `fadeFromBottomTransform`、[`QuickPasteActivity.kt`](file:///f:/AGENT/Gemini/剪切板/app/src/main/java/com/cherryclip/app/QuickPasteActivity.kt) |
| `cherry-studio-app` 分组行、分隔线与分段条 | 圆角白卡分组容器（`CherrySectionGroup`）、按压/激活自动隐藏相邻分割线（`CherrySectionDivider`）、`250ms` `graphicsLayer` 滑动胶囊（`CherrySegmentedTabs`） | [`CherryComponents.kt`](file:///f:/AGENT/Gemini/剪切板/app/src/main/java/com/cherryclip/app/ui/components/CherryComponents.kt)、[`SettingsScreen.kt`](file:///f:/AGENT/Gemini/剪切板/app/src/main/java/com/cherryclip/app/ui/screens/SettingsScreen.kt) |
| `cherry-studio-app.animation.menu-panel` & `component.menu` | 打开 `350ms`（`0.34, 1.25, 0.64, 1`）/ 关闭 `250ms`（`0.22, 1, 0.36, 1`）、`32dp` 起点外壳、`preferredWidth 208`/`maxHeight 480` | [`CherryOptionMenu.kt`](file:///f:/AGENT/Gemini/剪切板/app/src/main/java/com/cherryclip/app/ui/components/CherryOptionMenu.kt) |
| `cherry-studio-app` `motion.spring.settle` | 临界阻尼 `ζ = 1.0` 无过冲列表重排弹簧、`8dp` 提示微移 | [`CherryMotion.kt`](file:///f:/AGENT/Gemini/剪切板/app/src/main/java/com/cherryclip/app/ui/components/CherryMotion.kt)、`HomeScreen` |

---

## 二、滑动与切页流畅度深度优化（v1.2.0 → v1.5.0）

### 1. 主线程零阻塞与异步管线（v1.2.0 + v1.5.0）
- **数据库与仓库离主线程**（[`ClipDatabaseHelper.kt`](file:///f:/AGENT/Gemini/剪切板/app/src/main/java/com/cherryclip/app/data/ClipDatabaseHelper.kt)、[`ClipRepository.kt`](file:///f:/AGENT/Gemini/剪切板/app/src/main/java/com/cherryclip/app/data/ClipRepository.kt)）：启用 SQLite **WAL 模式** 并缓存游标列索引；所有写库、分类、排序与清理 `suspend` 接口内部统一封装 `withContext(Dispatchers.IO)`，彻底避免 UI `rememberCoroutineScope` 在主线程触发磁盘 I/O 或全表重排；新增专用 `clipCount` / `snippetCount` 计数流；点击常用片段仅在含 `{{clipboard}}` 时才按需读取系统剪贴板。
- **图片并发限流与单飞去重**（[`ClipImageCache.kt`](file:///f:/AGENT/Gemini/剪切板/app/src/main/java/com/cherryclip/app/data/ClipImageCache.kt)）：在 1/8 堆上限 LRU 缓存与 2 的幂下采样基础上，增加 `Semaphore(2)` 并发解码限流与 `inFlight` Single-Flight 请求合并，防止快速滑过多张图片卡时并发解码引发 GC 卡顿。

### 2. 列表滑动优化（`LazyColumn` / `ClipCard` / `HomeScreen` / `SnippetsScreen`）
- **零 `@Composable Modifier` 按压反馈**（[`CherryComponents.kt`](file:///f:/AGENT/Gemini/剪切板/app/src/main/java/com/cherryclip/app/ui/components/CherryComponents.kt)）：使用 Compose `IndicationNodeFactory`（`CherryPressIndication` / `CherryPressIndicationNode`）重写 `cherryPressFeedback`；未按压时直接透传绘制、零额外图层与状态收集协程，100% 保留 Skippable 优化。
- **轻量化 `ClipCard` 绘制管线**（[`ClipCard.kt`](file:///f:/AGENT/Gemini/剪切板/app/src/main/java/com/cherryclip/app/ui/components/ClipCard.kt)）：稳定回调签名避免 `LazyColumn` 列表项闭包重建；去除每卡常驻的 2 路 `animateColorAsState` 改由按 `item.id` 键控选态动画 + `drawWithCache` 直接绘制圆角背景与边框；通过 `truncateCardPreview` 截取超长正文/多行文本；图片缩略图占位固定 `150.dp` 高度避免解码完成瞬间的列表高度跳跃。
- **单趟计算与防抖惰性区**（[`HomeScreen.kt`](file:///f:/AGENT/Gemini/剪切板/app/src/main/java/com/cherryclip/app/ui/screens/HomeScreen.kt)；注：原 `SnippetsScreen` 已于 `v1.6.0` 下线）：`buildHomeClipSnapshot` 以 O(N) 单遍遍历替代多次全表过滤；搜索接入 70ms 短防抖；标签与分类栏改用 `LazyRow`；大于 10 条时的回顶先瞬移至索引 10 再动画滑顶。

### 3. 切页优化（`MainActivity` / `CherryMotion` / `CherryNavigationBar` / `SettingsScreen` / `QuickPasteActivity`）
- **Route 级状态隔离**（[`MainActivity.kt`](file:///f:/AGENT/Gemini/剪切板/app/src/main/java/com/cherryclip/app/MainActivity.kt)）：拆出 `HomeRoute`、`SnippetsRoute` 与 `SettingsRoute`，各自独立订阅对应数据流，彻底消除首页计数/复制次数更新引起的全应用跨页重组。
- **系统动画监听与稳定切页容器**（[`Theme.kt`](file:///f:/AGENT/Gemini/剪切板/app/src/main/java/com/cherryclip/app/ui/theme/Theme.kt)、[`CherryMotion.kt`](file:///f:/AGENT/Gemini/剪切板/app/src/main/java/com/cherryclip/app/ui/components/CherryMotion.kt)）：`CherryClipTheme` 缓存不可变配色并注册 `ANIMATOR_DURATION_SCALE` `ContentObserver` 注入 `LocalAnimatorsEnabled`；`CherryPageHost` 移除切页起止时的条件子节点增删，并缩短退出页淡出窗口（`110ms` / 宽屏 `90ms`）以减半双页重叠 Overdraw。
- **导航栏 Draw 阶段插值**（[`CherryNavigationBar.kt`](file:///f:/AGENT/Gemini/剪切板/app/src/main/java/com/cherryclip/app/ui/components/CherryNavigationBar.kt)）：将 6 路并发动画合并为 `pressProgress` 与 `selectionProgress` 2 路标量进度，图标在 `Canvas` 中着色、文字通过 `BasicText` `ColorProducer` 在 Draw 阶段插值，切页期间导航文字零重新测量。
- **按需延迟装配与零重组浮窗**（[`SettingsScreen.kt`](file:///f:/AGENT/Gemini/剪切板/app/src/main/java/com/cherryclip/app/ui/screens/SettingsScreen.kt)、[`QuickPasteActivity.kt`](file:///f:/AGENT/Gemini/剪切板/app/src/main/java/com/cherryclip/app/QuickPasteActivity.kt)）：`SettingsScreen` 重构为 `LazyColumn` 按组懒构建；`CherrySegmentedTabs` 滑动白胶囊改用 `graphicsLayer { translationX }`；`QuickPasteActivity` 遮罩透明度移入 `drawBehind`，开关浮窗不再触发整树全屏重组。

---

## 三、许可证边界

- **Cherry Studio Mobile**（`CherryHQ/cherry-studio-app`）：**AGPL-3.0**。本仓库仅依据行为规范与静态令牌数值独立编写 Kotlin / Compose 代码，未包含或抄录上游源文件。
- **Mihon**（`mihonapp/mihon`）：**Apache-2.0**。导航交互流程与动画矢量思路依据规范独立实现，`animated_nav_*.xml` 图标资源为全新编写。
- **OmniDownloader**（`baishu136/OmniDownloader`）：**MIT**，开屏与锚定下拉菜单适配声明见 [`docs/third-party/OmniDownloader-LICENSE.txt`](third-party/OmniDownloader-LICENSE.txt)。

---

## 四、v1.6.0–v1.6.3 UI 重构、拖拽排序与手势隔离演进

- **两标签自适应导航**：自 `v1.6.0` 起下线「常用片段」独立页面及其导航/快捷入口（`MainTab` 收敛为 `HISTORY`、`SETTINGS`），数据库仍保留旧 `snippets` 表与备份兼容字段。
- **拖拽排序与零重组管线**（[`HomeScreen.kt`](file:///f:/AGENT/Gemini/剪切板/app/src/main/java/com/cherryclip/app/ui/screens/HomeScreen.kt)、[`ClipCard.kt`](file:///f:/AGENT/Gemini/剪切板/app/src/main/java/com/cherryclip/app/ui/components/ClipCard.kt)、[`ClipDatabaseHelper.kt`](file:///f:/AGENT/Gemini/剪切板/app/src/main/java/com/cherryclip/app/data/ClipDatabaseHelper.kt)）：
  - `ClipCard` 拖动把手采用 `awaitEachGesture` + `2.dp` 阈值独占竖向手势流并消费按下与移动事件，防止与卡片 `.combinedClickable` 及 `LazyColumn` 滚动发生事件竞争；拖拽期间通过 `FloatState` + `graphicsLayer { translationY }` 读取偏移实现零 `ClipCard` 重组，并保持 `animateItem` / `zIndex` 修饰符链表结构恒定。
  - 拖拽释放通过 `applyReorderedClipIds` 按置顶/普通分区写入 SQLite `sort_order`（`DB_VERSION = 2`），并在 `ClipRepository` 中持久化剪贴板文本 SHA-256 摘要与 `ClipDescription.timestamp`（以及 FileProvider 自家来源校验），杜绝冷启动或焦点恢复时重排顺位被重置或已剪切条目回流。

---

## 五、已验证范围与未测说明

详见 [`docs/UI-MOTION-VERIFICATION.md`](UI-MOTION-VERIFICATION.md)。当前版本（`v1.6.3`，`versionCode = 11`）已完成全量 26 项 JVM 单元测试、Lint 零错误检查，以及 Android 15 / API 35 模拟器下的 UI 布局、拖拽排序与冷重启持久化、剪切与防回流、深浅色与 `2400x1600` 宽屏 `NavigationRail`、`QuickPasteActivity` 及 SQLite WAL 模式验证；因本地 AVD 受限于 `-gpu guest` 软件渲染，未采信并对外宣称真实硬件 GPU 帧率指标，亦未在物理真机及 Android 8.0–11 真机兼容开屏动画上实测。
