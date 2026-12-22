---
translation_source: architecture/render-failures.md
translation_source_hash: 7cf1264ccb303e6848f4ea3bb4f88cc3619c128640151b350814c8cb4873da37
translation_status: current
schema_version: 2
document_id: architecture.render-failures
doc_type: architecture
owner:
  kind: project
  id: diagnostics
version_lane: released
capability_ids:
  - diagnostics.correlated-events
  - diagnostics.failure-aggregation
  - host.android-view
artifact_ids:
  - viewcompose-ui-foundation
  - viewcompose-diagnostics
  - viewcompose-host-android
sample_ids:
  - tooling.diagnostics-event-stream
  - architecture.android-view-side-effects
invariants:
  - 只有在恢复状态和权威帧结果确定后，才为每个故障建立归因。
  - 可安全重放的原生 View 工作保留在树事务内，外部副作用只在提交后执行。
evidence:
  - Render Session 故障测试、Android View 回滚测试、诊断聚合测试与已编译事件样例。
---

# 渲染失败与 Android 互操作副作用

`RenderSession` 让渲染失败保持可观测，同时不会把可恢复的帧失败变成进程崩溃。根 Host 接受一套
关联的 `RenderDiagnostics` Sink：

{/* compiled-region source="viewcompose-ui-foundation/src/test/samples/com/viewcompose/ui/foundation/samples/RenderSessionToolingSamples.kt" region="diagnostics-correlated-events" sample_id="tooling.diagnostics-event-stream" build_target=":viewcompose-ui-foundation:compileDebugUnitTestKotlin" */}
```kotlin
fun renderDiagnosticsEventSample(): RenderDiagnostics {
    return RenderDiagnostics(
        collection = RenderDiagnosticCollection(
            lifecycle = true,
            failures = true,
            frameLevel = RenderFrameDiagnosticLevel.Stats,
        ),
        sink = { event ->
            when (event) {
                is RenderFrameCompleted -> println(event.stats)
                is RenderFailureObserved -> println(event.failure.phase)
                is RenderSessionStarted,
                is RenderSessionActivityChanged,
                is RenderSessionEnded,
                -> println(event.context)
            }
        },
    )
}
```

宿主 `RenderSession` 还提供 `lastRenderFailure` 和 `lastFrameReport`。帧报告为 `Committed`
或 `RolledBack`，包含该帧观察到的所有同步失败。组合协程的异步失败单独报告，不会重写已经
完成的帧报告。

## 恢复保证

- `CompositionPrepare` 和 `ViewTreeRender` 失败会中止候选组合并报告
  `PreviousFrameRestored`。渲染器尽力恢复此前 VNode 绑定、已挂载子节点、布局参数和 View
  顺序，并释放本轮新插入节点。
- `ObservedPropertyPrepare` 报告 `FrameUnchanged`：任何原生修改发生前都会放弃候选值和依赖
  Guard。`ObservedPropertyRender` 报告 `PreviousFrameRestored`：Renderer 会先校验完整的精确
  Target Batch，任一 Patch 失败时把此前所有 Target 重新绑定到已提交 VNode。
  `ObservedPropertyCommit` 报告 `FrameCommitted`，因为原生属性此时已经成为权威结果；依赖提交
  失败保持可观测，不会静默退化成整树渲染。
- commit、副作用、overlay 和原生 commit 失败报告 `FrameCommitted`。这些失败发生在
  新 View 树已经成为权威结果之后；一个失败不会阻止其余操作执行。Remembered
  激活抛错后保持 Pending，并由后续成功的 Composition Commit 重试；成功的兄弟不会重复激活，
  而成功前移除会 Abandon 该 Pending 值。
- 组合协程失败报告 `FrameUnchanged`。
- dispose 失败报告 `SessionDisposed`，其余节点和宿主仍继续清理。
- Diagnostics Sink 抛错时，本 Session 会保存 `DiagnosticsSink` Failure 并禁用该 Sink；它不会
  改写权威 Frame Report，也不会递归发布 Failure Event。

`RenderFailureOperation` 和 `nodeKey` 可以识别 `AndroidView` 的 factory、update、reset、
commit 与 release 失败，无需解析异常消息。

### Android 所有权变化时的恢复

当前源码在添加或移除根装饰宿主时会保留原所有者，直到替换绑定成功。若恢复过程本身抛错，
原操作仍是首要故障。可检查附加异常以确定哪些布局或清理操作被拒绝。之前提交的挂载列表仍然有效，
但任意原生设置方法仍可能拒绝重放。

结构提交后，直接调用渲染器的观察者即使抛错，结果仍会交付。观察者异常是返回的 `commitFailures`
的最后一项。所有者仍保留根节点并执行一次提交任务。浮层协调也会在传播错误前尝试每个独立的处理器。
会话收到终止请求后，会阻止新任务激活，让待完成的清理继续执行。

在 Robolectric API 28 环境中，覆盖这些场景及其对照的同一组 21 个用例从 `4e6a565c` 的 13/21
提升到 `9d1c513a` 的 21/21，增加 38.1 个百分点，结论为 **改善**（`improved`）。保留故障用例及
正常对照。[Android 浮层模块](../modules/viewcompose-overlay-android/README.md) 另有真机窗口验证。
两组测试都不能证明性能或通用 SDK 恢复能力。

## 可选的有界生产聚合

需要统计重复故障的应用，可以把可选 `viewcompose-diagnostics` 产物中的
`BoundedRenderFailureAggregator` 安装为仅故障根 Sink。默认指纹只保留 Phase、Recovery、
可选 Android View Operation、直接异常二进制类型，以及最多三个仅含类名和方法名的
`com.viewcompose.*` 栈帧。它不会保留消息、Cause 链、应用栈帧、文件与行号、`nodeKey` 或原始
`Throwable`。

聚合器默认在 15 分钟单调时间窗口中保留 64 个不同指纹；有效硬范围分别为 `1..128` 和 1 分钟至
24 小时。容量已满时淘汰最久未更新的指纹，并同时报告丢失观察数和被淘汰条目数。窗口只会在记录或
Snapshot 时过期，不存在定时器、存储、传输、厂商 SDK 或进程全局 Sink。Snapshot 是由应用持有的
不可变值。应在同步 Sink 投递之外导出，避免网络或持久化阻塞 Render Session。

精确的脱敏、同步、重置和计数器契约见
[诊断模块手册](https://docs.viewcompose.com/zh-CN/modules/viewcompose-diagnostics)。

## AndroidView 副作用边界

`AndroidView` 有两类刻意区分的更新路径：

{/* non-executable sample_id="architecture.android-view-side-effects" reason="This architecture excerpt uses application-specific player and analytics placeholders to distinguish replay-safe and commit-only effects." visible_explanation="This is an architecture boundary sketch; replace the player and analytics placeholders with application-owned implementations." */}
```kotlin
AndroidView(
    key = playerId,
    factory = { context -> PlayerView(context) },
    update = { view ->
        // Replay-safe View configuration only.
        view.isEnabled = enabled
    },
    onReset = { view ->
        // Replay-safe cleanup before the View is rebound.
        view.player = null
    },
    onCommit = { view ->
        // Non-replayable external action. Runs only after a successful tree transaction.
        analytics.recordPlayerAttached(playerId)
    },
    onRelease = { view ->
        // One-shot resource release after any permanent abandonment.
        view.player = null
    },
)
```

规则如下：

1. `factory`、`update`、`onReset` 和 `Modifier.nativeView` 属于渲染事务。后续绑定失败并
   恢复旧节点时，`update` 可能再次执行；这些回调必须幂等，且只能修改所提供的 View。
2. 网络写入、分析打点、数据库写入、服务调用等不可重放外部副作用放入 `onCommit`。只有
   完整递归 View 树事务提交后才发布这些回调；回滚候选永远不会发布或执行它们。
3. `onRelease` 用于资源清理，不是通用 commit effect。已创建节点永久放弃时至多执行一次，
   包括候选回滚、成功移除、复用缓存最终淘汰或 Session Dispose。
4. 原生平台状态无法通用克隆。回滚保证覆盖框架拥有的树结构和旧 View 配置重放，不覆盖第三方
   View 内部隐藏的任意状态。
