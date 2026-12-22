---
translation_source: modules/viewcompose-ui-foundation/README.md
translation_source_hash: 069d5493642d18398041c4b73922e68a54261d42221f66634e86857e828cf91f
translation_status: current
---

# UI Foundation 模块

`viewcompose-ui-foundation` 是 ViewCompose 面向 Android 的声明式 UI 层。它提供
`UiTreeBuilder` DSL、带主题的组件默认值、Composition Local 与环境传递、组合范围内的 Effect
与可保存状态、Lazy 容器 Scope、浮层声明，以及把声明式树连接到宿主所安装容器、引擎、焦点、
调度、日志与 Trace 契约的渲染器无关 Session 协调器。

开发可复用 ViewCompose 组件、自定义宿主、设计系统适配或浮层后端时，可以直接使用本模块。
Android 应用通常通过中立 `viewcompose-android` 聚合模块或具名
`viewcompose-material3-android` 聚合模块获得它。

本模块不实现 View 协调，不持有 Activity 或 Fragment 生命周期，不呈现平台 Dialog 和
Popup，不执行图片解码，也不提供可选的动画、手势、图形、阴影、导航或 ConstraintLayout
能力。这些职责分别保留在对应的独立模块中。

## 产物与稳定性

{/* compiled-region source="samples/tutorials/src/main/java/com/viewcompose/samples/tutorials/TutorialDependencySnippets.kt" region="ui-foundation-module-dependency" sample_id="module.ui-foundation-dependency" build_target=":samples:tutorials:compileDebugKotlin" */}
```kotlin
dependencies {
    implementation("com.viewcompose:viewcompose-ui-foundation:0.1.0-alpha02")
}
```

- 稳定性：**Alpha**。Alpha 版本之间可能发生源码和二进制不兼容变更。
- 平台：Android Library，`minSdk 24`、`compileSdk 36`，Java 11 字节码。
- Runtime、Text Core 和 UI Contract 会被传递暴露，因为它们的 State、编辑、Modifier、单位、
  Node 与环境类型构成公开 Widget API。
- Kotlin Coroutines 会被传递暴露，因为 `CoroutineScope` 出现在组合 Effect API 中。
- 生产产物不依赖 AndroidX 或 Material Components。公开根包固定为
  `com.viewcompose.ui.foundation`，不保留已退役的 `com.viewcompose.widget.core`。
- ViewCompose 以 Android View 为目标，因此可以保留 Android-only 声明值；但原生 `ViewGroup`
  访问、Context 环境提取、焦点适配、日志和 Trace 属于 Android Engine。
- 本版本构建基线：Kotlin 2.2.10 与 Android Gradle Plugin 9.1.1。

## 最小组件示例

{/* compiled-region source="viewcompose-ui-foundation/src/test/samples/com/viewcompose/ui/foundation/samples/WidgetCoreSamples.kt" region="ui-foundation-profile-summary" sample_id="module.ui-foundation-profile-summary" build_target=":viewcompose-ui-foundation:compileDebugUnitTestKotlin" */}
```kotlin
fun UiTreeBuilder.ProfileSummary(name: String, role: String) {
    UiTheme {
        Column(spacing = 8.dp) {
            Text(name, style = TextDefaults.titleMediumStyle())
            Text(role, color = TextDefaults.secondaryColor())
        }
    }
}
```

`UiTreeBuilder` 记录不可变 VNode。`UiTheme` 提供完整 Token 快照，每个发射的节点都会捕获
当前主题、密度、语言、布局方向，以及后续渲染器或子 Render Session 所需的其他 Local。

## 环境与 Local 作用域

使用 `UiEnvironment` 提供一份完整的平台中立环境快照，使用 `ProvideLocal` 或 `ProvideLocals`
提供应用拥有的作用域值。声明内容时同步读取 Local；Effect 回调应捕获已解析值，而不是稍后再读取
Provider Stack。

{/* compiled-region source="viewcompose-ui-foundation/src/test/samples/com/viewcompose/ui/foundation/samples/WidgetCoreSamples.kt" region="ui-foundation-environment" sample_id="module.ui-foundation-environment" build_target=":viewcompose-ui-foundation:compileDebugUnitTestKotlin" */}
```kotlin
UiEnvironment {
    ProvideLocal(AccountRole, "admin") {
        Text(UiLocals.current(AccountRole))
    }
}
```

## 主要 API

- [`UiTreeBuilder`](https://docs.viewcompose.com/api/viewcompose-ui-foundation/0.1.0-alpha01/viewcompose-ui-foundation/com.viewcompose.ui.foundation/-ui-tree-builder/)
  及其组件函数构建声明式节点树，不会创建 Android View。其 Q3 底层 `emit` 边界把子内容闭包
  身份作为重组输入；编译样例 `emittedContentClosureSample` 展示直接构建自定义节点的方式。
  Q3 `emitScoped` 是面向模块化 Container 的对应边界：它执行一个全新且专用的
  `UiTreeBuilder` 子类型，在 Scoped Content 完成后冻结 NodeSpec，并在同一个 Composition
  Group 中发射已收集的 Child。外部 Container 模块借此提供类型安全 DSL Receiver，而不需要
  Thread-local Collector 或发射后仍可变的 Payload；编译样例
  `scopedContainerEmissionSample` 定义 Factory、Input、State Observation 与生命周期契约。
- [`Theme` 与 `UiTheme`](https://docs.viewcompose.com/api/viewcompose-ui-foundation/0.1.0-alpha01/viewcompose-ui-foundation/com.viewcompose.ui.foundation/-theme/)
  暴露不可变的颜色、排版、形状、尺寸、交互与浮层 Token，但不选择具体设计系统。排版支持
  完整的 Display、Headline、Title、Body 与 Label 分级；形状支持 Extra Small、Small、Medium、
  Large、Extra Large 与 Full 角色。`UiInteractionTokens` 提供通用按下、聚焦和悬停透明度，
  具体值由设计系统适配器提供。
- `UiTokenProvenance` 是附着在 `UiThemeMetadata` 上的 Q2 非视觉来源快照。若
  `colors.primary` 这类精确路径没有独立记录，就继承所在家族来源，因此诊断可以区分框架默认、
  Android 主题或动态映射、具名静态 Token 与应用 Override，而不改变视觉解析。
- `UiDesignSystemAttribution`、`UiComponentAttribution` 与 `UiIntegrationAttribution` 是有界 Q2
  证据快照，不是 Recipe Registry。具名系统通过 Q3 `DesignSystemAttributionProvider` 提供 Recipe
  身份、中立 Backend、集成 Transport/Presenter、Conformance、能力路径和 Fallback；立即内容与已捕获的延迟内容都可从
  `DesignSystemDiagnostics.current` 读取同一个 Local。
- `UiButtonSizing` 把有效最小触控高度与可见 Surface 高度分开。中性主题和现有自定义主题中，
  每个可见高度默认等于对应的有效高度，因此维持原有渲染；设计系统适配器可以选择更小且居中
  的 Surface，而不缩小 View 或无障碍边界。
- `UiSwitchSizing` 是 Q2、设计系统中立的组合 Switch 可见几何契约，负责 Track、Thumb、Track
  内缩与 Label 间距。它有意不拥有有效触控目标；编译样例 `switchSizingTokenSample` 展示如何在
  独立的 `minimumInteractiveHeight` 策略中放置紧凑可见 Track。
- `BasicSurface` 是 Q3 设计系统中立基础组件。其 Q2 `BasicSurfaceStyle` 接受已经解析的纯色或
  渐变 Brush、逻辑 Shape、Border、裁剪、Elevation、精确 Shadow 与可选的渲染器中立交互指示，
  并把最小有效边界与可选的居中可见高度分开。设计系统在发射前选择这些值，Android Renderer
  只接收中立 NodeSpec 与 Modifier 快照。编译样例 `basicSurfaceSample` 展示了该契约。
- `BasicButton` 是建立在 `BasicSurface`、Row、Text 与 Icon 上的 Q3 动作组合。其 Q2
  `BasicButtonStyle` 只包含已经解析的几何、排版、内容与交互值。它不会发射原生 Button 节点，
  现有 `Button` API 则继续保留该兼容路径。编译样例 `basicButtonSample` 展示连续圆角动作。
- 高层组件使用 Q2 稀疏强类型外观值，例如 `ButtonOverrides`、`TextFieldOverrides`，以及相互独立的
  Checkbox、Switch、RadioButton 和 Slider 模型。Q3 `ProvideXxxOverrides` 作用域逐字段合并嵌套值，
  实例 Patch 的优先级高于合并后的作用域。行为、状态、回调、身份与生命周期仍是显式参数。
  编译样例 `componentOverridesSample` 展示嵌套与实例优先级。
- `BasicTextField` 是 Q3 编辑原语，其 Q2 `BasicTextFieldStyle` 包含全部已解析视觉输入，并且不读取
  Theme 或组件 Local。高层 `TextField` 在构造完整 Style 前解析语义默认值和稀疏 Overrides；具名
  设计系统则从自己的私有 Recipe 构造该 Style。`TextFieldInputProfile` 组合键盘与 Autofill
  用途，`TextFieldLinePolicy` 强制单行或已验证的多行行为；Password、Email、Number 和 TextArea
  不再各自形成平行 Wrapper API。
- `UiControlSizing.minimumInteractiveHeight` 是 Checkbox、RadioButton、Switch 与 Slider 使用的
  设计系统无关有效高度策略。它的中性默认值是零，因此保留原生固有测量。设计系统可以提供
  正的最小值；组件会在调用方 Modifier 之前应用它，所以应用显式指定的精确高度仍具有最终权限。
- Checkbox、RadioButton、Switch 与 Slider 的启用态选中或激活默认颜色从
  `Theme.colors.primary` 解析。Slider 还从 `Theme.colors.secondaryContainer` 解析非激活轨道。
  AppCompat `controlActivated` 继续作为通用状态 Token 提供，但不会覆盖这些组件语义角色。
- Button 与 IconButton Defaults 会把自身启用态语义内容角色与 `UiInteractionTokens` 组合，
  发出已解析的按下、聚焦和悬停颜色。调用方通过组件强类型 Overrides 中的 `stateLayerColors`
  槽位替换完整集合；已经移除的直接 `rippleColor` 与 `stateLayerColors` 参数不会形成第二条优先级路径。
- Chip、FAB、Extended FAB、可点击 Surface、Card、ListItem 和 DropdownMenuItem 复用同一
  内容角色解析，并通过有序 Modifier 安装 `UiInteractionIndication.StateLayer`。Box 与 Row
  保持纯布局原语。SegmentedControl 和 NavigationBar 因原生后端拥有多个内部目标而保留独立的
  已选与未选集合；静态或禁用组合控件不安装指示。
- [`UiEnvironment`](https://docs.viewcompose.com/api/viewcompose-ui-foundation/0.1.0-alpha01/viewcompose-ui-foundation/com.viewcompose.ui.foundation/-environment/)
  与各类 Local Provider 为密度、语言、布局方向、内容颜色、文本样式、图片加载、焦点、帧时钟
  和宿主能力划定作用域。`UiLocals.current` 是 Q2 作用域查询：Binding 缺失时计算默认值；
  可空 Local 显式提供的 `null` 会在嵌套、批量 Provider、Snapshot 与延迟 Child Session 中始终
  保持 `null`。每个 Provider 边界只安装一份不可变内部 Snapshot；同一 Scope 内重复捕获会复用
  该对象身份，`ProvideLocals` 会一次性原子安装完整批次。公开 `UiLocalSnapshot` Wrapper 仍保持
  不透明，并且每次独立分配。
- `Image`、`Icon`、[`ProvideImageLoader`](https://docs.viewcompose.com/api/viewcompose-ui-foundation/current/com.viewcompose.ui.foundation/-provide-image-loader.html)
  与 `UiImageRequestOptions` 暴露图片语义，但不选择 Coil、Glide 或其他解码器。子树可以安装
  一个 `UiImageLoader`，也可以不安装，让资源图片继续渲染。
- [`remember`、`produceState` 与 Effect](https://docs.viewcompose.com/api/viewcompose-ui-foundation/0.1.0-alpha01/viewcompose-ui-foundation/com.viewcompose.ui.foundation/)
  把平台无关组合 Runtime 与结构化协程和已提交副作用连接起来。`DisposableEffect` 与
  `LaunchedEffect` 必须提供 Key，Disposable Setup 必须以 `onDispose` 结束。无 Key 的
  `SideEffect` 在每次成功调用后运行，带 Key 重载只在首次提交和结构 Key 变化时发布。
- `CompositionEffectContext` 是 Q3 底层 Bridge，供实现额外同步或 Coroutine Effect Primitive
  的可选集成模块使用。它会标记 Callback，让任何 Local 读取直接失败，避免消费默认值或无关
  Provider；它不会捕获或恢复 Provider Stack，普通应用代码应使用标准 Effect API。
- [`rememberSaveable` 与 `SaveableStateRegistry`](https://docs.viewcompose.com/api/viewcompose-ui-foundation/0.1.0-alpha01/viewcompose-ui-foundation/com.viewcompose.ui.foundation/-saveable-state-registry/)
  通过事务式恢复让状态跨组合释放和宿主重建继续存活。
- `LazyColumn`、`LazyRow`、`LazyVerticalGrid`、Pager Page 与 Tab 使用显式 Q3 Revision 契约。单条
  `item`、`stickyHeader`、`Page` 或 `Tab` 必须在 `key` 后立即提供非空 `contentRevision`，再排列
  可选物理复用和布局参数。`null` 不是静态哨兵；只有 Declaration 不含任何会变化的普通非 State
  输入时，才能使用 `StaticContentRevision`。批量 Overload 有意保留可空
  `contentRevision: (T) -> Any? = { it }` Selector，但仅适用于 Equality 覆盖 Item Content 所读取
  全部普通输入的不可变值模型。其他 Item Content 输入必须在 Active Session 内作为可观察 State
  读取，或进入显式 Revision。Pager Page 还声明 `contentType`。每个独立组合的 Lazy Item、Sticky
  Header 或 Pager Page 必须只发射一个根节点，因为其原生 Holder 只拥有一个测量和放置边界。零个或
  多个根节点会在原生渲染前回滚候选；Sibling 应显式包装在 `Column`、`Row` 或 `Box` 中，有意为空的
  Entry 使用 `Spacer`。`TabRow` 使用 Eager Keyed Child，而非 Lazy Item Session。编译样例
  `delayedContentSingleRootSample` 展示该延迟根节点契约。
- 每个普通 Typed `List` Declaration（包括 Scoped `items` 与 Typed `ScrollableScope` Wrapper）都会
  在父 Composition 的每一轮执行中求值顺序、成员与 Item Selector；随后只有 Key、Content
  Revision、框架 Environment、Content Type、Kind 与 Span 都相等时，才能复用已提交的逻辑 Item
  与 Session Binding。顶层及 `ScrollableScope` 的均质容器还接受由 `toLazyItemsSnapshot()` 创建的
  `LazyItemsSnapshot`：Factory 会浅拷贝有序 Item 引用并分配不透明 Identity。每个消费容器保留当前
  和上一个成功提交的 Snapshot/Environment Pair；精确命中时会以常量时间返回完整有序逻辑 Item
  List，不执行 Selector 或 Key 扫描。新 Identity 或变化的 Environment 会 Cache Miss 并重新执行
  Selector。顺序、成员、Item 数据、Selector Capture 或普通 Item Content Capture 变化时必须替换
  Snapshot；Scoped Builder 不接受该快路类型。只有 Item Content 在 Active Session 中执行时读取的
  State 会独立观察；Selector 读取的 State 或其他变化输入要求替换 Snapshot。Selector 失败或 Key
  重复不会发布已求值 Snapshot，Retry 会重新执行全部 Selector。调用方不能用聚合 Token 绕过普通
  `List` 校验。
- Foundation 会把每个已接受 Lazy Declaration 发布为 Q3 `LazyItemTable`。普通有限 DSL 保持原有
  源码形态，并随已接受的求值 Snapshot 缓存 Table 与 Key Index，因此精确复用命中不会重建这两个
  结构。可选集成与其他紧凑 Source 可使用 Q3 `lazyItemContentFactory`：它捕获当前 Local 与
  Saveable State Holder，按需创建类型安全的延迟 `LazyListItem` Snapshot，公开仅用于 Table 相等
  决策的进程内不透明 `environmentRevision` Token，并只在父组合 Commit 后
  应用调用方提供的保留逻辑 Key 集合。Factory 只在当前 Declaration Revision 内有效；位置
  Placeholder 不应作为 Saveable Owner 保留。编译样例 `compactLazyItemTableSample` 发出一百万个
  逻辑位置，但不会为每个位置分配 Model 或 Key Map Entry。
- `ScrollableColumn` 与 `ScrollableRow` 接受 Q3 `ScrollState` 和 `userScrollEnabled`，不需要
  卸载 Eager Child。`HorizontalPager` 与 `VerticalPager` 接受 Q3 `PagerState`；只有不同页面停稳后
  才触发变化回调。真实垂直滚动所有者中的焦点编辑器会自动使用原生矩形传播，即使直接用户滚动
  已禁用仍然有效。页面内容可能被 IME 遮挡时，Pager Page 必须声明自己的垂直滚动所有者。
  编译样例 `eagerScrollStateSample` 与 `focusVisibilityOwnershipSample` 分别展示状态控制和所有权。
- `LazyVerticalGrid` 接受 `GridCells.Fixed` 或 `GridCells.Adaptive`，网格 Item 使用
  `GridItemSpan.Single`、`Fixed` 或 `FullLine`。自适应尺寸变化只改变原生列数，不改变逻辑 Item
  身份。编译样例 `adaptiveGridSample` 覆盖整行内容。
- Slider 步长与 Start/Change/Finish 回调、下拉刷新 Enabled 状态，以及 NavigationBar 与
  SegmentedControl 的显式稳定 Item Key，都属于普通产品行为而非 Android 逃生能力。编译样例
  `sliderInteractionSample`、`pullToRefreshEnablementSample` 与
  `stableSelectionItemIdentitySample` 定义其公开用法。非空选择控件要求选中索引位于范围内，
  空控件使用 `-1`；重复 Key 与负数 Navigation Badge 会直接失败。
- [`RenderSession`](https://docs.viewcompose.com/api/viewcompose-ui-foundation/0.1.0-alpha01/viewcompose-ui-foundation/com.viewcompose.ui.foundation/-render-session/)
  为一个不透明 `RenderContainerHandle` 协调组合、渲染器协调、原生提交 Effect、浮层、诊断、
  失败恢复与释放。标准应用使用 `renderInto` 返回的 Host Android Session，不直接构造该协调器。
- Q3 `observedValue`、`ObservedValue`、`observedNodeSpec` 和 Observed
  `UiTreeBuilder.emit` Overload 用来声明属性 Reader，其 State 依赖不会让外层 Composition 失效。
  `Text(ObservedValue<String>)` 是第一项 Typed Integration。Session 从同一 Snapshot 读取全部
  Dirty Declaration，再提交一次精确 Target Renderer Transaction；Type、Key、Modifier、Child
  与 Environment 仍属于结构。ViewCompose 没有编译器生成的变更标记，因此每个变化的普通捕获值
  都必须显式进入 `inputs`。
- Q3 Observed `LazyColumn` Overload 接受 `ObservedValue<LazyItemsSnapshot<T>>`。它无需重组父层
  即可 Patch 精确挂载列表，只在 Native Commit 后发布已求值 Item Table，并向 Item Content 提供
  稳定 Key 与 `ObservedValue<T>`。Payload Property 应通过 `ObservedValue.map` 派生；Item 结构只能
  依赖 Key 与稳定 Capture。失败时，之前的依赖、Table、逻辑 Owner 与 Saveable State 都保持可重试。
  编译样例 `observedLazyItemsSnapshotSample` 展示该路径。

{/* compiled-region source="viewcompose-ui-foundation/src/test/samples/com/viewcompose/ui/foundation/samples/WidgetCoreSamples.kt" region="ui-foundation-module-observed-value-map" sample_id="module.ui-foundation-observed-map" build_target=":viewcompose-ui-foundation:compileDebugUnitTestKotlin" */}
```kotlin
val rows = mutableStateOf(
    listOf(RevisionSampleRow(id = 7L, version = 3, label = "Ready"))
        .toLazyItemsSnapshot(),
)
val list = buildVNodeTree {
    LazyColumn(
        items = observedValue { rows.value },
        key = RevisionSampleRow::id,
        contentRevision = RevisionSampleRow::version,
    ) { _, row ->
        Text(row.map(transform = RevisionSampleRow::label))
    }
}.single()

check((list.spec as LazyColumnNodeProps).items.single().key == 7L)
```

- Q3 `CoreObservedPropertyTarget`、`CoreObservedPropertyPatch`、`CoreObservedPropertyFrame` 与
  `CoreRenderEngine.patchObservedProperties` 组成 Renderer-neutral Host SPI。Engine 必须校验并
  回滚完整 Batch，或者拒绝该能力；不存在整树静默回退。
- `RenderSessionInspectionTooling`、`RenderSessionInspectionPolicy` 与
  `RenderSessionInspectionRegistration` 组成 Q3 可选平台契约。Policy 将 Lifecycle/Node Tracking
  与有界的首次 Frame Source Capture 分离，使高频 Lazy Item Session 不执行 Source Stack 工作也能
  按请求检查。一个显式 Armed 请求可以选择 `TrackSessionBeforeFirstFrame`；Registration 会在首帧前
  收到空 Source 列表，并把单帧 Timing Capture 附着到正在进入的首帧，而不请求嵌套 Render。编译
  样例 `renderSessionInspectionToolingSample` 同时展示两条路径。
- `RenderSessionDiagnosticInspection` 是为同一个 Logical Session 注册的 Q3、仅按请求工作的安全摘要
  Handle。其 Q2 Snapshot 会公开 Activity、结束状态、最近已提交帧、最近已完成尝试与有界类型化失败
  摘要，但不会保留或返回原始异常、Message、Cause、Stack、应用 Key、Node Content 或 Native Object。
- `RenderSessionTimingInspection`、`RenderNodeTimingCaptureRequest` 与
  `RenderNodeTimingCaptureResult` 组成 Q3、仅按请求激活的有限计时控制，并与同一 Logical Session
  一起注册。一次 Capture 最多在八个已完成 Frame Attempt 或两秒单调时间内记录实际执行的组合、
  Reconciliation 与 Direct Binding。结果公开 Inclusive/Self 或 Direct Duration、时钟读取、空计时
  对开销、上限、Drop、Truncation、Unsupported Domain 与结束原因。
- 浮层规格与 Host 定义平台无关的 Dialog、Popup、Bottom Sheet、Snackbar 和 Toast 标识、定位、
  排队、更新与关闭契约。

完整生成参考位于
[`viewcompose-ui-foundation` API 树](https://docs.viewcompose.com/api/viewcompose-ui-foundation/current/)。
由于当前版本仍为 Alpha，文档站不会提供稳定的 `latest` 别名。

## 组件外观 API 硬切

Alpha API 不再同时保留颜色专用路径和低频外观直接参数：

| 旧调用 | 替代方案 |
| --- | --- |
| `ButtonColorOverride` 与 `ProvideButtonColors` | `ButtonOverrides` 与 `ProvideButtonOverrides` |
| `TextFieldColorOverride` 与 `ProvideTextFieldColors` | `TextFieldOverrides` 与 `ProvideTextFieldOverrides` |
| 共用的 `InputControlColorOverride` | 相互独立的 Checkbox、Switch、RadioButton 与 Slider Overrides |
| `ProgressIndicatorColorOverride` | 相互独立的 Linear 与 Circular Progress Overrides |
| Button、输入控件、Progress、TabRow 或 NavigationBar 的直接外观参数 | 对应组件的 `overrides` 参数 |
| FAB、AppBar 或 Badge 的直接外观参数 | 相互独立的普通/扩展 FAB、顶部/底部 AppBar 或 Badge `overrides` |
| AlertDialog 视觉常量 | `AlertDialogOverrides` 或 `ProvideAlertDialogOverrides` |
| Modal Bottom Sheet 的容器/内容/Scrim/系统栏外观 | 请求提交前解析为 `ModalBottomSheetAppearance` 的 `ModalBottomSheetOverrides` |
| `BasicTextField` 的多个独立外观参数 | 一份完整的 `BasicTextFieldStyle` |
| `PasswordField`、`EmailField`、`NumberField` 或 `TextArea` | `TextField(inputProfile = ..., linePolicy = ...)` |
| `TextButton` | `Button(variant = ButtonVariant.Text)` |
| `ElevatedCard` 或 `OutlinedCard` | `Card(variant = CardVariant.Elevated/Outlined)` |

嵌套 Provider 现在逐字段合并，不再整体替换外层 Patch；实例值具有最高优先级。除非字段名声明
了具体状态，否则组件族字段不区分 Variant；只有一个 Variant 需要变化时，应把它放在实例上。
如果需要在更宽的 Provider 下恢复语义值，调用方应显式传入该已解析值。

TopAppBar 分别提供导航/操作内容角色，BottomAppBar 提供 Row 内容角色；嵌套 IconButton 会继承
该角色，除非其实例 Overrides 替换它。普通/扩展 FAB 与顶部/底部 AppBar 继续使用独立类型，避免
无关几何被静默忽略。Scaffold 与原始 Dialog 不提供外观 Overrides：两者分别保留页面 Surface
或 Overlay 生命周期的直接输入，以及调用方自有内容。

ModalBottomSheet 是 Overlay 特例。Foundation 会把容器/内容色、Shape、Scrim 透明度与“精确颜色/
平台默认值”导航栏策略解析为不可变 `ModalBottomSheetAppearance`。Overlay Spec 会比较这份快照，
因此同 Key 请求可更新 Presenter，而不会替换逻辑身份或捕获的 Saveable State。

## 状态、渲染与生命周期规则

`UiEnvironment` 现在会传递 `resourceRevision`，构建内容时可通过
`Environment.resourceRevision` 读取当前不可变值。Local 快照会为 Lazy Item、Pager、Overlay 与
Navigation Destination 保留该值。Android 资源解析与观察仍由 UI Foundation 之外的
`viewcompose-host-android` 负责，任何具名设计系统都不拥有这个中立 Local。

Local Binding 是否存在与值是否可空相互独立。只有当前 Snapshot 中完全没有该 Local 的条目时
才会执行默认值；显式提供的 `null` 不会回退到默认值。

- `UiTreeBuilder` 是临时记录器。内容块返回后，不要持有它或再次调用捕获的 Builder；应持有状态
  与稳定 Key。
- ViewCompose 没有编译器转换，无法推断所有普通 Kotlin 捕获值。因此，新安装的发射内容闭包
  即使节点规格值相等也会重建该 Group；只有完全相同且被保留的闭包才能复用未失效的子结果。
  这项规则优先保证捕获值与子 Session 回调正确，不采用不安全的值相等子树跳过。
- 集合 Item Snapshot 而非 Callback 对象身份划分逻辑子提交。Key 与 Content/Environment Revision
  相等时不执行 Child Composition 或原生 Patch。变化的非 State 捕获值必须进入
  `contentRevision`。单条 Declaration 必须在 `key` 后立即提供非空参数；`null` 不是静态捷径，
  `StaticContentRevision` 承诺不存在这类输入变化。省略的批量 Selector 仍可空，并用不可变 Item
  值表达同一承诺。
- 一个 Typed 或强 Snapshot Declaration 只创建一个 Item Session Strategy，并把每个源 Model 直接
  保存为 Item 的不透明 Payload；框架不会为每一行分配 Factory/Updater Binding 或捕获 Item 的
  Content Closure。只有创建 Active 或 Prepared Session 的 Holder 才会安装选中 Payload，后续
  Revision Update 直接替换 Payload，不在 Bind 时分配 Wrapper。
- Eager Scroll 与 Pager State 只在原生容器挂载期间连接。替换 State 会断开旧 Owner，释放后
  Renderer 边界会拒绝后续命令，相等 Snapshot 不会使 Observer 失效。Eager 横向偏移和 Pager
  索引在 RTL 中仍使用逻辑顺序。
- NavigationBar 与 SegmentedControl Key 独立于翻译后的 Label 标识逻辑 Item。Disabled Item
  仍保留在顺序与无障碍结构中，但不会发送选择 Callback。重复 Key、越界选中索引与负数
  Navigation Badge 在构树时直接失败。
- Lazy Item 与 Pager 子 Revision 只会在 `activate` 或 `render` 报告已 Commit 帧时推进。组合或
  原生树 Rollback 会保留逻辑 Session 并重试同一语义 Revision；帧 Commit 后的失败仍可观察，
  但不会撤销该帧。
- `remember` 与 Effect 需要活跃组合。位置标识跟随结构调用路径。稳定的普通 `key` Group 会在
  Sibling 之间移动完整逻辑 Scope；重复有效 Key 会在状态串用前失败。Lazy 容器仍使用独立的
  Item Session Key 契约。
- 候选 Effect 变化属于事务。组合或原生 Tree Render 失败不会启动候选工作，会保留已提交的
  Subscription 与 Job，并丢弃 `rememberUpdatedState` 候选发布。原生提交成功后，Committed
  Value 发布及全部退出生命周期回调先于进入回调，然后才执行 `SideEffect`、原生
  `AndroidView.onCommit`、Overlay 与诊断工作。
- `DisposableEffect` 的 Setup 与 Cleanup 都是同步的。Setup 抛出时不拥有 Cleanup，并保持 Pending，
  在后续成功的 Composition Commit 中重试，因此 Setup 必须可安全重试。成功 Setup 只激活一次；
  Cleanup 抛出后不会再次调用。Runtime 仍会尝试其他独立生命周期回调。
- `LaunchedEffect` 继承 Render Session Coroutine Context，并要求显式重启身份。
  `rememberCoroutineScope` 用于事件回调并持有普通子 Job。传入包含 Job 的 Context 会返回失败
  Scope，而不会把工作从组合所有权中分离。
- Effect 回调应在声明时解析并捕获 `Theme`、Environment、Lifecycle 与 Host Capability。
  Provider Stack 不会在回调周围被隐式恢复；内置 Effect Scope 会用具名 Local Diagnostic
  拒绝 Local 读取，即使回调线程上存在另一个 Provider 也不会误读。Debug Render Session 会在
  同步 Callback 超过 16 ms 时发出警告。
- `rememberSaveable` 只在组合提交后注册 Provider。Provider 注册失败时会让恢复 Claim 继续出现在
  `performSave` 中，并在后续 Commit 重试注册。Abort 或被放弃的候选会释放未提交 Claim，让后续
  Owner 仍可恢复该值。
- 延迟子组合不会共享 Host Registry 的扁平 Provider Key 命名空间。Lazy、Pager 与 Overlay 按
  逻辑 Key Remember 分层子 Registry，在回收期间保留状态，并在 Keyed Reorder 时恢复且不串状态。
  Tab Child 使用父组合的 Keyed Saveable Namespace。并发视觉副本不拥有持久化权，不能覆盖逻辑
  子项的持久化状态。
- 从未激活的 Lazy 子 Session 可以为 RecyclerView Prefetch 保留 Prepared Composition 与已经构建
  的原生树。它与正常帧使用同一 Transaction，因此 Remember 激活、用户 Effect、原生 Commit
  Callback、Overlay 和诊断都会推迟到 Attach。State 失效会在 Activate 前放弃过期候选；Active
  缓存 Session 会保持生命周期直到 Recycle，不把 Viewport Detach 当作 Stop。
- Recycle 会在兼容 Mounted Tree 进入有界 Renderer 缓存前结束逻辑 Key Session。只有可 Reset
  原生树能跨 Key；淘汰会确定性 Release 原生资源。RecyclerView Pool 只保留空 Holder 外壳。
- `UiTheme` 只接收平台无关 Token。Android 资源观察属于 `viewcompose-host-android`；Material
  等具名设计系统只负责把 Host 产生的资源版本映射到自己的 Token 刷新策略。
- 现有三类排版构造仍保持简洁：省略的 Headline 角色从 Title 派生，省略的 Display 角色从
  Headline 派生。现有三级形状构造也继续有效：省略的 Extra Small/Extra Large 分别从
  Small/Large 派生，Full 默认是相对边界的胶囊形。这些只是兼容回退，不是 Material 数值；
  Material 应用会从 `viewcompose-material3` 获得具体比例。
- 每个 `RenderSession` 独占一个容器、其挂载节点、组合、协程 Scope 与 Session 范围浮层。应随
  宿主生命周期调用 `dispose`。Dispose 幂等；之后由调用方发起的 `render` 或
  `setRenderingActive` 会快速失败，已排队的内部失效和帧回调则安全忽略且不会发布工作。
- 源码工具默认关闭。已安装的 Adapter 会在首次构建树之前接受检查，接收成功构建产生的有界源码
  候选，只在原生树建立后注册，由 `setRenderingActive` 更新，并随 Session 释放。候选调用链允许
  平台在导航前移除共享 Scaffold 调用方。工具失败只属于诊断，不能成为应用渲染依赖。
- 组合准备和树渲染失败会保留上一帧。渲染器建立新原生树之后发生的失败，会按已提交帧失败
  报告，无法回滚该原生树。
- 浮层请求是声明式的，按 Render Session ID 与 Request Key 划分作用域。后续提交省略已有请求
  就会关闭它。平台呈现需要 `viewcompose-overlay-android`、
  `viewcompose-overlay-material3-android` 这类具名 Adapter，或自定义 `OverlayHost`。
- Lazy 容器 Key 必须稳定且唯一。`contentType` 只能分组结构兼容的原生树，
  `mountedTreeCacheSize` 限制每个容器保留的 Reset 物理呈现。Prefetch 与 Motion Policy 仍只是
  Renderer Hint，不能作为业务状态。
- 图片组件会把 source 身份和请求 options 保存在 `NodeSpec` 中。发射节点时读取 loader，因此
  更换 provider 是明确的渲染输入。渲染器会在启动新工作前替换旧工作，并在节点或 Session 离开
  挂载树时释放旧工作。因此 Resource 也能复用已安装 loader 的解码和变换能力；空 source 会
  选择 node fallback，而不会启动 loader。

构建 VNode 树时，线程由活跃组合上下文封闭。标准 Android Host 会在主线程串行化渲染、状态
回调、Effect 与平台操作。自定义 Host 必须保持相同的顺序与所有权保证。

## 关联渲染诊断

`RenderDiagnostics` 是 Lifecycle、Failure 与 Frame Event 的 Q3 根配置。
`RenderSessionTraceId`、`RenderSessionRole` 与 `RenderDiagnosticContext` 是 Q2 关联值；
Collection Level 是 Q2。六种类型化 Role 共用一条私有 Local Snapshot Parent 链；物理 View
复用不会转移逻辑身份。`None`、`Stats` 与 `Tree` 分别收集零 Renderer 明细、计数和有界详细快照。

事件具有权威性，按 Session 同步串行投递；重入立即失败，Sink 抛错会被禁用且不改变恢复结果。
Alpha 硬切把 Frame 数据迁移到 `RenderFrameCompleted`，把 Failure 迁移到
`RenderFailureObserved`。参见[诊断指南](../../tooling/diagnostics.md)与
[ADR-0021](../../architecture/decisions/0021-correlated-render-diagnostics-ownership.md)。

## 当前源码中的帧内关闭

会话允许在所有者线程的更新、生命周期、副作用、原生提交或浮层回调中调用 `dispose()`。
请求一经发出，会话就不再接受渲染。尚未提交的预备组合会被放弃。若分发已开始，后续激活会停止，
最外层帧退出时释放渲染器实际返回的视图树。预备列表项不能将未完成的树交给复用缓存。
某项释放抛错时，独立的清理操作仍会继续。参见 `terminalSessionSample` 和
[副作用顺序](../../architecture/effects.md)。

在 Robolectric API 28 上，分别在更新、副作用和第一个原生提交中关闭会话，`4e6a565c` 残留的
注册数依次是 2、2、1。`4ee8fa92` 的三项均为 0，总数从 5 降至 0，下降 100%，结论为
**改善**（`improved`）。普通对照的 50/50 轮始终成对清理。预备激活、属性更新两项回归也通过。
调整调度器后需复查这些边界。本结果没有测量堆内存滞留或异步 SDK 工作。

## 当前源码中复用的组件

即使键保持不变，`NavigationBar` 也会根据节点密度计算指示器、内边距和角标尺寸，
并按字体缩放计算角标文字。`SegmentedControl` 在验证前复制有序选项，
`BasicTextField` 和 `TextField` 复制自动填充提示集合。复制时间随元素数量线性增长。
请保持键稳定，声明期间不要修改集合。之后的修改在下次声明时生效。

同一组导航、分段选项和提示检查在 `d2c72bd0` 上分别通过 2/4、2/5、1/3，
在 `79a170e2` 上分别通过 4/4、5/5、3/3。合计由 5/12 提升至 12/12，
增加 58.33 个百分点，结论为改善（`improved`）。测试覆盖输入快照和原生视图复用，
尚未验证系统配置分发和自动填充服务选择。后续需在 API 26 及以上版本配合系统缩放和已启用的服务复测。

## 相关文档

- [当前架构与模块边界](https://docs.viewcompose.com/zh-CN/architecture/overview)
- [状态与快照架构](https://docs.viewcompose.com/zh-CN/architecture/state-snapshots)
- [事务式 Effect 与结构化工作](https://docs.viewcompose.com/zh-CN/architecture/effects)
- [节点规格与渲染器注册](https://docs.viewcompose.com/zh-CN/architecture/node-spec)
- [Lazy 集合运行时架构](../../architecture/lazy-collections.md)
- [选择并控制 Lazy 集合](../../guides/lazy-collections.md)
- [主题运行时架构](../../architecture/theming.md)
- [局部主题 Override](../../guides/theming-local-overrides.md)
- [控制焦点与硬件按键](../../guides/focus-and-input.md)
- [图片加载指南](https://docs.viewcompose.com/zh-CN/guides/image-loading)
- [源码文档与 API 注释规范](https://docs.viewcompose.com/zh-CN/project/api-documentation-quality)

## 兼容性说明

`0.1.0-alpha01` 建立重命名后的 UI Foundation 坐标、`com.viewcompose.ui.foundation` 根包和
设计系统无关主题边界，并继续承载公共 Widget、Local、可保存状态、浮层与 Render Session
契约，但不提供遗留包别名。
不要把自动 Saveable Key、Session 标识、VNode 实现名称、回调实例、工具元数据或诊断结构
持久化为长期外部数据。即使应用组件源码仍能编译，契约变化也可能要求自定义渲染器与 Host
同步升级。

子组合 Saveable 所有权是
[ADR-0010](https://docs.viewcompose.com/zh-CN/architecture/decisions/0010-hierarchical-saveable-state-ownership)
定义的硬修正。缺陷扁平 Registry 命名空间写入的历史子项值无法安全识别逻辑 Owner，因此不做
迁移；根组合显式 Saved Key 与 Android Host Bundle 格式保持不变。每个延迟 Container Holder
会占用父结构 Scope 的一个自动 Saveable Slot，因此调用方不能把生成的自动 Key 当作持久兼容面。

Effect Runtime 的硬切要求 `DisposableEffect` 与 `LaunchedEffect` 至少提供一个 Key。
Disposable Setup 现在只能通过 `DisposableEffectScope.onDispose` 返回 Cleanup；迁移旧的
Lambda-return Cleanup 时，应让 `onDispose { ... }` 成为 Setup Block 的最后一个表达式。带 Key
的 `SideEffect` 是 ViewCompose 新增的只在变化时发布形式。Effect 生命周期、Rollback、Coroutine
Ownership 与 `rememberUpdatedState` 发布现在遵循
[事务式 Effect 与结构化工作](../../architecture/effects.md)中的事务契约。

原生控件契约硬切把 `LazyVerticalGrid(spanCount = ..., span = Int)` 替换为
`cells = GridCells...` 与 `span = GridItemSpan...`。它同时替换旧 Pager State 形状，为 Eager
Scroll Container 新增 `state` 和 `userScrollEnabled`，为 Slider 新增 Step 与交互边界 Callback，
为下拉刷新新增 `enabled`，并要求稳定的 Navigation 与 Segmented Item Key。这些变更只保留一个
权威来源；Alpha 版本线不保留并行的 Deprecated 签名。

紧凑 Lazy Table 变更保留全部 Foundation `LazyColumn`、`LazyRow` 与 `LazyVerticalGrid` 调用方式，
但改变它们发布的 NodeSpec 值。Q3 `lazyItemContentFactory` 是面向集成作者的新增 API，不替代普通
有限列表 DSL。它的 `retainedKeys` 是已提交状态保留契约：省略已移除 Key 可以及时释放 Saveable
State；保留 Placeholder Identity 则会错误地让未加载位置取得逻辑状态所有权。

`RenderSessionPlatformDiagnostics.inspectionTooling`、`RenderSessionInspectionTooling`、
`RenderSessionInspectionPolicy` 与 `RenderSessionInspectionRegistration` 是 Q3 工具 API。Alpha
版本线硬切掉旧的 Source-only Port：每个 Logical Session 只能被忽略、无 Source Capture 跟踪，
在首帧前跟踪，或携带有界首次成功 Frame Source Capture 跟踪。普通 Registration 在成功 Native
Frame 后最多尝试一次，即使候选列表为空。Pre-frame Policy 只供一次显式 Armed 请求使用：它在首帧
前立即注册、接收空候选列表，并把有限 Timing 附着到正在进入的帧，而不触发嵌套结构 Render。
Registration 接收 Runtime Event 使用的同一个 `RenderDiagnosticContext`。现有平台诊断使用默认空
Adapter，行为不变。主动启用的自定义平台必须让注册状态受所属 Render Session 约束，在平台渲染
线程同步消费候选调用链列表。注册还会收到 Q3 `RenderSessionNodeInspection`。其 Q2
`RenderNodeToken`、节点类型、Entry 与 Snapshot 都是进程内请求数据，不是应用 Identity。
`snapshot()` 最多访问 2,048 个当前 Mounted Node，保留 512 个、深度不超过 64；输出只包含隐私安全的
Type/Source Metadata 与弱 Platform Target，并明确报告 Unsupported、Ended、Dropped 和 Truncated。
新快照、节点替换、跨 Owner 复用、Session 结束或进程重建都会让旧 Token 失效。穷举 Policy 的
调用方必须按[迁移 Pre-frame Render Session Inspection](../../migration/render-session-pre-frame-inspection.md)
处理新增枚举项。

Registration 现在还会收到 Q3 `RenderSessionDiagnosticInspection` 与
`RenderSessionTimingInspection`。这是对注册签名的有意 Alpha 硬切：自定义 Tooling 实现必须接收
这两个仅按请求工作的 Control，不能再通过另一个 Callback 或 Adapter 发现它们。Diagnostic Handle
弱持有 Session，只在 Render Thread 读取已经保留的最近 Frame/Failure 状态，每帧最多保留 16 条安全
Failure，并在 Owner 释放后返回 Ended Snapshot。Timing 请求可以选择 Composition、Reconciliation
与 Binding 的非空子集，但不得超过八个已完成 Frame
Attempt 或两秒；每个 Session 同时只有一个 Capture，Dispose 会结束它，所有调用都留在所属 Render
Thread。未激活的 Session 执行零次逐节点时钟读取，也不保留计时记录。

`CoreRenderEngine.renderIntoWithTiming`、`patchObservedPropertiesWithTiming` 与 Q3
`CoreRenderTimingCollector` 是 Renderer-neutral 同步桥。默认实现会明确报 Unsupported，因此自定义
Renderer 不能静默返回残缺数据。Composition 与 Reconciliation 聚合 Inclusive 加 Self Duration，
Binding 表示 Direct Work。共享 Capture 每帧最多计时 64 个节点，总计 512 条 Aggregate、深度 32；
最多保留 128 个不同字符串，每个 256 字符。Measure/Layout/Draw、GPU、RenderThread、
SurfaceFlinger、解码、网络、数据库和外部 SDK Timing 均是明确的 Unsupported Domain。

`CoreRenderEngine.inspectMountedNodes` 是 Q3 自定义 Renderer Hook。默认实现返回 Unsupported；自定义
实现必须维持 Parent-before-child 顺序、排除应用 Key 与内容，并只返回弱 Platform Target。其余注册
仍必须保持被动：可以弱引用容器，但不能安装持续的滚动、全局布局、
绘制、触摸、Frame 或重组观察器。实时检查必须由
[ADR-0009](../../architecture/decisions/0009-development-tooling-isolation.md)定义的显式工具请求触发。

完整 `UiTypography` 与 `UiShapes` 值契约属于 Alpha 版本线的源码和二进制变更。它们仍是不可变、
不包含生命周期或所有权协议的 Q2 值；直接构造保留源码默认值，但穷举解构、反射以及预编译调用方
必须针对对应版本重新构建。

`UiButtonSizing` 同样是 Q2 不可变值契约。新增的可见高度字段提供源码默认值，但对预编译的
直接构造调用和穷举解构属于二进制变更。`Button` 会把两类高度都解析进 `ButtonNodeProps`；
自定义渲染器必须遵守该契约，或明确说明其可见边界与有效边界仍保持一致。

`UiSwitchSizing` 是加入 `UiControlSizing` 的 Q2 不可变值契约，并提供源码默认值。它会改变
预编译直接构造调用与穷举解构的二进制兼容性。设计 Recipe 消费解析后的几何值；中立 Android
Renderer 不会因此获得 One UI 或其他具名设计系统分支。

`UiControlSizing.minimumInteractiveHeight` 是另一个 Q2 不可变值字段。它提供源码默认值，但对
预编译直接构造调用与穷举解构具有相同的二进制兼容影响。Checkbox、RadioButton、Switch 与
Slider 是 Q3 组件 API：它们先加入解析后的最小目标，再应用调用方 Modifier，从而保留显式的
精确布局决策。

Slider 新增的 `inactiveTrackColor` 参数属于 Q3 组件 API 变更。它提供主题化源码默认值并解析到
Q2 `SliderNodeProps` 快照中；预编译调用方与自定义渲染器必须随对应 Alpha 版本重新构建。

`UiInteractionTokens` 是 Q2 不可变主题值；将它加入 `UiThemeTokens` 后，预编译构造调用和穷举
解构会发生二进制变化。Button 与 IconButton 状态层 Override 槽位属于 Q3 组件 API 变更。源码
调用方会获得语义化多状态默认值。旧 `rippleColor` 兼容路径以及无人消费的
`UiColors.ripple`/`UiStateColors.controlHighlight` 主题槽位均已移除。自定义交互 Surface 使用
`Modifier.interactionIndication`；主题生产者通过 `UiInteractionTokens` 配置状态层策略。
预编译默认参数调用点必须随本次 Alpha 版本重新构建。

`BasicSurfaceStyle` 是 Q2 已解析值契约，`BasicSurface` 是 Q3 组件 API。`BasicSurface` 会在
已解析样式与行为之后追加调用方 Modifier：调用方 Surface Modifier 替换默认可见 Surface，
调用方 Elevation 优先，调用方 Shadow 绘制在样式 Shadow 之后。`Surface` 现通过该基础组件
解析原有默认值，保持公共源码 API，同时把 `NodeType.Surface` 的具体规格改为
`SurfaceNodeProps`。

`BasicButtonStyle` 是 Q2 已解析值契约，`BasicButton` 是 Q3 组合 API。它属于增量能力，不会改变
现有 `Button` 签名或原生 Renderer 行为。内部对比夹具现已使用该生产基础组件，证明两套独立
动作 Recipe，同时不向 UI Foundation 加入设计系统词汇。

`UiTokenProvenance`、`UiDesignSystemAttribution` 与 `UiComponentAttribution` 是 Q2 不可变
诊断契约，`DesignSystemAttributionProvider` 是 Q3 Provider API。`UiThemeMetadata` 新增的
Provenance 具有源码默认值，但改变二进制 Constructor、Copy 与 Component Surface，因此预编译
直接调用方必须重建。这些契约只保存稳定身份与已解析证据，不授权在 UI Foundation 或 Renderer
中加入 Recipe、Factory 或具名设计系统分支。

## 当前检出版本的清理协议

未发布实现会尝试清理每个拥有的句柄或委托，即使此前的关闭操作抛出异常。终态回调前先移除所有权，
完成全部尝试后抛出首个异常，其余异常放入 suppressed。重复清理不重试失败的终态回调，其他会话仍保持所有权。
瞬时反馈 Presenter 失败会释放活动队列槽；子会话释放失败时仍尝试关闭原生窗口。
该协议不保证一个失败的外部平台 API 已成功释放资源。

审查中的双浮层失败探针只尝试了第一个浮层，并遗留第二个。候选版本尝试两个且不保留任何条目
（尝试数 1→2，遗留数 1→0），结论为改进。四项 Foundation 清理回归在 854 项独立 JVM 测试中通过。
`CompositeOverlayCleanupTest` 和 Android Presenter 测试负责集成验证。窗口可见性和平台失败行为仍需真机验收；
后续保留这些回归，并验证子会话异常时的原生关闭行为。

## 当前检出版本的资源传递

`UiEnvironment` 在捕获的局部值和 `Environment.values` 中保留 `resourceCacheScope`，因此发出的
节点与延迟执行的列表、分页子会话保持同一个挂载资源所有者。即使本地修订号相同，更换作用域也会改变
子会话的环境身份。作用域是不透明字符串，不持有 Context。`EnvironmentTest` 和
`LazyContentLocalPropagationTest` 验证节点输出与延迟子会话失效；完整 Foundation Gradle 套件通过
403 项测试，失败和跳过均为零，作用域覆盖得到改进。该证据验证传递和生命周期逻辑；共享图片 Loader
请求测试负责缓存身份验收，资源外观和性能仍需真机验收。
