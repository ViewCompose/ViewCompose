package com.viewcompose.ui.foundation

/*
 * 测试职责：覆盖 widget-core runtime 中的 Render Session Failure 行为，防止 DSL、状态或主题契约在后续重构中回退。
 * Test responsibility: covers Render Session Failure behavior in widget-core runtime and guards DSL, state, or theme contracts against regressions.
 */

import android.content.Context
import android.widget.FrameLayout
import com.viewcompose.runtime.State
import com.viewcompose.runtime.Snapshot
import com.viewcompose.runtime.mutableStateOf
import com.viewcompose.ui.environment.UiEnvironmentValues
import com.viewcompose.ui.focus.FocusDirection
import com.viewcompose.ui.focus.FocusManager
import com.viewcompose.ui.node.PlatformRenderContainerHandle
import com.viewcompose.ui.node.RenderContainerHandle
import com.viewcompose.ui.node.LazyListItem
import com.viewcompose.ui.node.VNode
import com.viewcompose.ui.node.NodeType
import com.viewcompose.ui.node.asLazyItemTable
import com.viewcompose.ui.node.policy.LazyContentPadding
import com.viewcompose.ui.node.spec.LazyColumnNodeProps
import com.viewcompose.ui.node.spec.HorizontalPagerNodeProps
import com.viewcompose.ui.node.spec.TabRowNodeProps
import com.viewcompose.ui.node.spec.VerticalPagerNodeProps
import com.viewcompose.ui.node.spec.AndroidViewOperation
import com.viewcompose.ui.node.spec.AndroidViewOperationException
import com.viewcompose.ui.tooling.UiSourceCallSite
import com.viewcompose.ui.tooling.UiNodeTooling
import com.viewcompose.ui.unit.UiDp
import java.lang.ref.WeakReference
import kotlin.coroutines.EmptyCoroutineContext
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.BeforeClass
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [28])
class RenderSessionFailureTest {
    private lateinit var session: RenderSession

    private val context: Context
        get() = RuntimeEnvironment.getApplication()

    @Before
    fun setUp() {
        engine.renderBlock = { previous, _ ->
            CoreRenderFrame(mountedNodes = previous)
        }
        engine.detachBlock = { _, _ -> null }
        engine.patchBlock = { _, _ -> CoreObservedPropertyFrame() }
        engine.disposeFailures = emptyList()
        engine.renderDiagnosticLevels.clear()
        NoOpRenderSessionDiagnostics.inspectionTooling = null
        NoOpRenderSessionDiagnostics.errors.clear()
        NoOpRenderSessionDiagnostics.monotonicReads = 0
    }

    @Test
    fun `observed text patches exact targets without recomposing declaration`() {
        val value = mutableStateOf(0)
        var declarations = 0
        var structuralFrames = 0
        val patchBatches = mutableListOf<List<CoreObservedPropertyPatch>>()
        engine.renderBlock = { _, nodes ->
            structuralFrames += 1
            observedFrame(nodes)
        }
        engine.patchBlock = { _, patches ->
            patchBatches += patches
            observedPropertyFrame()
        }
        session = createSession(failures = mutableListOf()) {
            declarations += 1
            Text(observedValue { value.value.toString() })
        }

        session.render()
        value.value = 1
        checkNotNull(latestRuntime).drainPending()

        assertEquals(1, declarations)
        assertEquals(1, structuralFrames)
        assertEquals(1, patchBatches.size)
        assertEquals("1", patchBatches.single().single().next.requireText())
        assertSame(
            patchBatches.single().single().next,
            patchBatches.single().single().target.node,
        )

        session.render()

        assertEquals(2, declarations)
        assertEquals(2, structuralFrames)
    }

    @Test
    fun `diagnostics publish authoritative lifecycle and tree frame in session order`() {
        val events = mutableListOf<RenderDiagnosticEvent>()
        engine.renderBlock = { previous, _ ->
            CoreRenderFrame(
                mountedNodes = previous,
                renderStats = RenderStats(inserts = 1),
                renderResult = RenderTreeResult(
                    structure = RenderStructureStats(vnodeCount = 1),
                ),
            )
        }
        lateinit var subject: RenderSession
        subject = RenderSession(
            container = childContainer(),
            content = { Text("diagnostic") },
            diagnostics = RenderDiagnostics(
                collection = RenderDiagnosticCollection(
                    frameLevel = RenderFrameDiagnosticLevel.Tree,
                ),
                sink = { event ->
                    if (event is RenderFrameCompleted) {
                        assertEquals(subject.lastFrameReport, event.report)
                    }
                    events += event
                },
            ),
        )
        session = subject

        subject.render()
        subject.setRenderingActive(false)
        subject.dispose()

        assertEquals(
            listOf(
                RenderSessionStarted::class,
                RenderFrameCompleted::class,
                RenderSessionActivityChanged::class,
                RenderSessionEnded::class,
            ),
            events.map { event -> event::class },
        )
        val contexts = events.map(RenderDiagnosticEvent::context)
        assertEquals(listOf(1L, 2L, 3L, 4L), contexts.map { it.eventSequence })
        assertEquals(1, contexts.map { it.sessionId }.distinct().size)
        assertTrue(contexts.all { it.parentSessionId == null && it.role == RenderSessionRole.Host })
        val frame = events[1] as RenderFrameCompleted
        assertEquals(1, frame.stats?.inserts)
        assertEquals(1, frame.tree?.structure?.vnodeCount)
        assertEquals(frame.report.frameId, frame.context.frameId)
    }

    @Test
    fun `diagnostic levels request only selected renderer detail`() {
        val completed = mutableListOf<RenderFrameCompleted>()
        RenderFrameDiagnosticLevel.entries.forEach { level ->
            session = RenderSession(
                container = childContainer(),
                content = { Text(level.name) },
                diagnostics = RenderDiagnostics(
                    collection = RenderDiagnosticCollection(
                        lifecycle = false,
                        failures = false,
                        frameLevel = level,
                    ),
                    sink = { event ->
                        if (event is RenderFrameCompleted) completed += event
                    },
                ),
            )
            engine.renderBlock = { previous, _ ->
                CoreRenderFrame(
                    mountedNodes = previous,
                    renderStats = RenderStats(reuses = 2),
                    renderResult = RenderTreeResult(
                        structure = RenderStructureStats(vnodeCount = 3),
                    ),
                )
            }
            session.render()
            session.dispose()
        }

        assertEquals(RenderFrameDiagnosticLevel.entries, engine.renderDiagnosticLevels)
        assertNull(completed[0].stats)
        assertNull(completed[0].tree)
        assertEquals(2, completed[1].stats?.reuses)
        assertNull(completed[1].tree)
        assertEquals(2, completed[2].stats?.reuses)
        assertEquals(3, completed[2].tree?.structure?.vnodeCount)
    }

    @Test
    fun `inactive diagnostics performs no platform clock reads`() {
        session = RenderSession(
            container = childContainer(),
            content = { Text("No diagnostics") },
        )

        session.render()
        session.dispose()

        assertEquals(0, NoOpRenderSessionDiagnostics.monotonicReads)
    }

    @Test
    fun `every frozen session role is emitted without aliasing`() {
        val observedRoles = mutableListOf<RenderSessionRole>()

        RenderSessionRole.entries.forEach { role ->
            val candidate = RenderSession(
                container = childContainer(),
                content = { Text(role.name) },
                role = role,
                diagnostics = RenderDiagnostics(
                    collection = RenderDiagnosticCollection(
                        lifecycle = true,
                        failures = false,
                        frameLevel = RenderFrameDiagnosticLevel.None,
                    ),
                    sink = { event ->
                        if (event is RenderSessionStarted) {
                            observedRoles += event.context.role
                        }
                    },
                ),
            )
            candidate.render()
            candidate.dispose()
        }

        assertEquals(RenderSessionRole.entries, observedRoles)
    }

    @Test
    fun `captured parent correlates child while explicit diagnostics starts a new root`() {
        val events = mutableListOf<RenderDiagnosticEvent>()
        val diagnostics = RenderDiagnostics(
            collection = RenderDiagnosticCollection(frameLevel = RenderFrameDiagnosticLevel.None),
            sink = events::add,
        )
        var parentSnapshot: UiLocalSnapshot? = null
        session = RenderSession(
            container = childContainer(),
            content = {
                parentSnapshot = captureUiLocalSnapshot()
                Text("host")
            },
            diagnostics = diagnostics,
        )
        session.render()
        val hostStarted = events.filterIsInstance<RenderSessionStarted>().single()

        val child = RenderSession(
            container = childContainer(),
            content = { Text("child") },
            role = RenderSessionRole.LazyItem,
            parentLocalSnapshot = checkNotNull(parentSnapshot),
        )
        child.render()
        child.dispose()
        val childStarted = events.filterIsInstance<RenderSessionStarted>()
            .single { event -> event.context.role == RenderSessionRole.LazyItem }
        assertEquals(hostStarted.context.sessionId, childStarted.context.parentSessionId)

        val explicitChild = RenderSession(
            container = childContainer(),
            content = { Text("explicit") },
            role = RenderSessionRole.OverlaySurface,
            diagnostics = diagnostics,
            parentLocalSnapshot = checkNotNull(parentSnapshot),
        )
        explicitChild.render()
        explicitChild.dispose()
        val explicitStarted = events.filterIsInstance<RenderSessionStarted>()
            .single { event -> event.context.role == RenderSessionRole.OverlaySurface }
        assertNull(explicitStarted.context.parentSessionId)
    }

    @Test
    fun `sink reentry fails fast and disables only that session sink`() {
        var sinkCalls = 0
        lateinit var subject: RenderSession
        subject = RenderSession(
            container = childContainer(),
            content = { Text("sink") },
            diagnostics = RenderDiagnostics(
                collection = RenderDiagnosticCollection(frameLevel = RenderFrameDiagnosticLevel.None),
                sink = {
                    sinkCalls += 1
                    subject.render()
                },
            ),
        )
        session = subject

        subject.render()
        subject.dispose()

        assertEquals(1, sinkCalls)
        assertEquals(RenderFailurePhase.DiagnosticsSink, subject.lastRenderFailure?.phase)
        assertEquals(RenderFrameStatus.Committed, subject.lastFrameReport?.status)
        assertTrue(subject.lastFrameReport?.failures.orEmpty().isEmpty())
    }

    @Test
    fun `failed preparation emits minimal terminal diagnostic sequence`() {
        val events = mutableListOf<RenderDiagnosticEvent>()
        engine.renderBlock = { _, _ -> error("prepare failed") }
        session = RenderSession(
            container = childContainer(),
            content = { Text("candidate") },
            role = RenderSessionRole.PagerPage,
            diagnostics = RenderDiagnostics(
                collection = RenderDiagnosticCollection(frameLevel = RenderFrameDiagnosticLevel.Tree),
                sink = events::add,
            ),
        )

        session.prepareForActivation()

        assertEquals(
            listOf(
                RenderSessionStarted::class,
                RenderFailureObserved::class,
                RenderFrameCompleted::class,
                RenderSessionEnded::class,
            ),
            events.map { event -> event::class },
        )
        val frame = events[2] as RenderFrameCompleted
        assertEquals(RenderFrameStatus.RolledBack, frame.report.status)
        assertNull(frame.stats)
        assertNull(frame.tree)
        assertTrue(events.all { event -> event.context.role == RenderSessionRole.PagerPage })
    }

    @Test
    fun `observed properties coalesce and structural invalidation wins the frame`() {
        val first = mutableStateOf(0)
        val second = mutableStateOf(0)
        val structural = mutableStateOf(false)
        var declarations = 0
        var structuralFrames = 0
        val patchSizes = mutableListOf<Int>()
        engine.renderBlock = { _, nodes ->
            structuralFrames += 1
            observedFrame(nodes)
        }
        engine.patchBlock = { _, patches ->
            patchSizes += patches.size
            observedPropertyFrame()
        }
        session = createSession(failures = mutableListOf()) {
            declarations += 1
            if (structural.value) {
                Text("structure")
            }
            Text(observedValue { first.value.toString() }, key = "first")
            Text(observedValue { second.value.toString() }, key = "second")
        }
        session.render()
        val runtime = checkNotNull(latestRuntime)
        val requestsBeforeBatch = runtime.requestCount

        Snapshot.withMutableSnapshot {
            first.value = 1
            second.value = 2
        }
        assertEquals(requestsBeforeBatch + 1, runtime.requestCount)
        runtime.drainPending()

        assertEquals(listOf(2), patchSizes)
        assertEquals(1, declarations)

        Snapshot.withMutableSnapshot {
            first.value = 3
            structural.value = true
        }
        checkNotNull(latestRuntime).drainPending()

        assertEquals(listOf(2), patchSizes)
        assertEquals(2, declarations)
        assertEquals(2, structuralFrames)
    }

    @Test
    fun `observed lazy snapshot patches exact list without recomposing declaration`() {
        val firstSnapshot = listOf(
            ObservedLazyRow(id = 1, revision = 0),
            ObservedLazyRow(id = 2, revision = 0),
        ).toLazyItemsSnapshot()
        val secondSnapshot = listOf(
            ObservedLazyRow(id = 2, revision = 1),
            ObservedLazyRow(id = 1, revision = 0),
        ).toLazyItemsSnapshot()
        val snapshot = mutableStateOf(firstSnapshot)
        var declarations = 0
        var selectorCalls = 0
        val patchedKeys = mutableListOf<List<Any>>()
        engine.renderBlock = { _, nodes -> observedFrame(nodes) }
        engine.patchBlock = { _, patches ->
            val props = patches.single().next.spec as LazyColumnNodeProps
            patchedKeys += props.items.map { item -> item.key }
            observedPropertyFrame()
        }
        session = createSession(failures = mutableListOf()) {
            declarations += 1
            LazyColumn(
                items = observedValue { snapshot.value },
                key = { row ->
                    selectorCalls += 1
                    row.id
                },
                contentRevision = ObservedLazyRow::revision,
            ) { itemKey, row ->
                Text(row.map { "row=${it.id} key=$itemKey" })
            }
        }

        session.render()
        snapshot.value = secondSnapshot
        checkNotNull(latestRuntime).drainPending()
        snapshot.value = firstSnapshot
        checkNotNull(latestRuntime).drainPending()

        assertEquals(1, declarations)
        assertEquals(4, selectorCalls)
        assertEquals(listOf(listOf(2, 1), listOf(1, 2)), patchedKeys)
    }

    @Test
    fun `failed observed lazy patch does not publish its snapshot reuse candidate`() {
        val firstSnapshot = listOf(
            ObservedLazyRow(id = 1, revision = 0),
            ObservedLazyRow(id = 2, revision = 0),
        ).toLazyItemsSnapshot()
        val secondSnapshot = listOf(
            ObservedLazyRow(id = 2, revision = 1),
            ObservedLazyRow(id = 1, revision = 0),
        ).toLazyItemsSnapshot()
        val snapshot = mutableStateOf(firstSnapshot)
        var selectorCalls = 0
        var failNextPatch = true
        var patchCalls = 0
        engine.renderBlock = { _, nodes -> observedFrame(nodes) }
        engine.patchBlock = { _, _ ->
            patchCalls += 1
            if (failNextPatch) {
                failNextPatch = false
                error("lazy property patch failed")
            }
            observedPropertyFrame()
        }
        session = createSession(failures = mutableListOf()) {
            LazyColumn(
                items = observedValue { snapshot.value },
                key = { row ->
                    selectorCalls += 1
                    row.id
                },
                contentRevision = ObservedLazyRow::revision,
            ) { itemKey, row ->
                Text(row.map { "row=${it.id} key=$itemKey" })
            }
        }

        session.render()
        snapshot.value = secondSnapshot
        checkNotNull(latestRuntime).drainPending()
        snapshot.value = firstSnapshot
        checkNotNull(latestRuntime).drainPending()
        snapshot.value = secondSnapshot
        checkNotNull(latestRuntime).drainPending()

        assertEquals(6, selectorCalls)
        assertEquals(2, patchCalls)
        assertEquals(RenderFrameStatus.Committed, session.lastFrameReport?.status)
    }

    @Test
    fun `state shared by observed property and boundary still commits structural frame`() {
        val revision = mutableStateOf(0)
        val renderedValues = mutableListOf<List<String>>()
        val patchSizes = mutableListOf<Int>()
        var boundaryDeclarations = 0
        engine.renderBlock = { _, nodes ->
            renderedValues += nodes.map { node -> node.requireText() }
            observedFrame(nodes)
        }
        engine.patchBlock = { _, patches ->
            patchSizes += patches.size
            observedPropertyFrame()
        }
        session = createSession(failures = mutableListOf()) {
            Text(observedValue { "state=${revision.value}" })
            RecomposeBoundary(key = "structure") {
                boundaryDeclarations += 1
                Text("structure=${revision.value}")
            }
        }

        session.render()
        revision.value = 1
        checkNotNull(latestRuntime).drainPending()

        assertEquals(2, boundaryDeclarations)
        assertEquals(
            listOf(
                listOf("state=0", "structure=0"),
                listOf("state=1", "structure=1"),
            ),
            renderedValues,
        )
        assertTrue(patchSizes.isEmpty())
    }

    @Test
    fun `failed observed property batch keeps previous dependencies and target`() {
        val value = mutableStateOf(0)
        val failures = mutableListOf<RenderFailure>()
        var failNextPatch = true
        val committedValues = mutableListOf<String>()
        engine.renderBlock = { _, nodes -> observedFrame(nodes) }
        engine.patchBlock = { _, patches ->
            if (failNextPatch) {
                failNextPatch = false
                error("property patch failed")
            }
            committedValues += patches.single().next.requireText()
            observedPropertyFrame()
        }
        session = createSession(failures = failures) {
            Text(observedValue { value.value.toString() })
        }
        session.render()

        value.value = 1
        checkNotNull(latestRuntime).drainPending()

        assertEquals(RenderFrameStatus.RolledBack, session.lastFrameReport?.status)
        assertEquals(RenderFailurePhase.ObservedPropertyRender, failures.single().phase)

        value.value = 2
        checkNotNull(latestRuntime).drainPending()

        assertEquals(listOf("2"), committedValues)
        assertEquals(RenderFrameStatus.Committed, session.lastFrameReport?.status)
    }

    @Test
    fun `equal observed value commits replacement dependencies without native patch`() {
        val selectSecond = mutableStateOf(false)
        val first = mutableStateOf("same")
        val second = mutableStateOf("same")
        val patchedValues = mutableListOf<String>()
        engine.renderBlock = { _, nodes -> observedFrame(nodes) }
        engine.patchBlock = { _, patches ->
            patchedValues += patches.single().next.requireText()
            observedPropertyFrame()
        }
        session = createSession(failures = mutableListOf()) {
            Text(observedValue {
                if (selectSecond.value) second.value else first.value
            })
        }
        session.render()

        selectSecond.value = true
        checkNotNull(latestRuntime).drainPending()

        assertTrue(patchedValues.isEmpty())
        first.value = "ignored"
        assertFalse(checkNotNull(latestRuntime).hasPending())
        second.value = "next"
        assertTrue(checkNotNull(latestRuntime).hasPending())
        checkNotNull(latestRuntime).drainPending()
        assertEquals(listOf("next"), patchedValues)
    }

    @Test
    fun `removing observed node disposes its state dependencies`() {
        val visible = mutableStateOf(true)
        val value = mutableStateOf("before")
        engine.renderBlock = { _, nodes -> observedFrame(nodes) }
        engine.patchBlock = { _, _ -> observedPropertyFrame() }
        session = createSession(failures = mutableListOf()) {
            if (visible.value) {
                Text(observedValue { value.value })
            }
        }
        session.render()

        visible.value = false
        checkNotNull(latestRuntime).drainPending()
        value.value = "after"

        assertFalse(checkNotNull(latestRuntime).hasPending())
    }

    @Test
    fun `prepared observed property invalidation rebuilds before activation`() {
        val value = mutableStateOf("first")
        val renderedValues = mutableListOf<String>()
        engine.renderBlock = { _, nodes ->
            renderedValues += nodes.single().requireText()
            observedFrame(nodes)
        }
        engine.patchBlock = { _, _ -> error("prepared activation must use a structural frame") }
        session = createSession(failures = mutableListOf()) {
            Text(observedValue { value.value })
        }

        session.prepareForActivation()
        value.value = "second"
        session.activatePrepared()

        assertEquals(listOf("first", "second"), renderedValues)
        assertEquals(RenderFrameStatus.Committed, session.lastFrameReport?.status)
    }

    @Test
    fun `environment change replaces observed target before later property patch`() {
        val value = mutableStateOf("first")
        var environment = UiEnvironmentValues(resourceRevision = 1L)
        var declarations = 0
        var structuralFrames = 0
        val patches = mutableListOf<CoreObservedPropertyPatch>()
        engine.renderBlock = { _, nodes ->
            structuralFrames += 1
            observedFrame(nodes)
        }
        engine.patchBlock = { _, batch ->
            patches += batch.single()
            observedPropertyFrame()
        }
        session = createSession(failures = mutableListOf()) {
            declarations += 1
            UiEnvironment(environment) {
                Text(observedValue { value.value })
            }
        }

        session.render()
        environment = UiEnvironmentValues(resourceRevision = 2L)
        session.render()
        value.value = "second"
        checkNotNull(latestRuntime).drainPending()

        assertEquals(2, declarations)
        assertEquals(2, structuralFrames)
        assertEquals(2L, patches.single().previous.environment.resourceRevision)
        assertEquals(2L, patches.single().next.environment.resourceRevision)
        assertEquals("second", patches.single().next.requireText())
    }

    @After
    fun tearDown() {
        if (::session.isInitialized) {
            session.dispose()
        }
    }

    @Test
    fun `terminal activation skips later work and drains a prepared composition`() {
        val events = mutableListOf<String>()
        session = createSession(failures = mutableListOf()) {
            DisposableEffect(Unit) { onDispose { events += "stop" } }
            SideEffect { session.dispose() }
            SideEffect { events += "late" }
        }
        session.prepareForActivation()
        session.activatePrepared()
        session.dispose()
        assertEquals(listOf("stop"), events)
    }

    @Test
    fun `terminal property commit prevents later native work`() {
        val value = mutableStateOf("before")
        val events = mutableListOf<String>()
        engine.renderBlock = { _, nodes -> observedFrame(nodes) }
        engine.patchBlock = { _, _ ->
            CoreObservedPropertyFrame(
                commitEffects = listOf("first", "second").map { key ->
                    CoreRenderCommitEffect(RenderFailureOperation.AndroidViewCommit, key) {
                        events += key
                        session.dispose()
                    }
                },
            )
        }
        session = createSession(failures = mutableListOf()) {
            Text(observedValue { value.value })
        }
        session.render()
        value.value = "after"
        checkNotNull(latestRuntime).drainPending()
        assertEquals(listOf("first"), events)
    }

    @Test
    fun `prepared frame defers all commit work until activation`() {
        val failures = mutableListOf<RenderFailure>()
        val events = mutableListOf<String>()
        var nativeRenderCount = 0
        val overlayHost = object : OverlayHost {
            override fun commit(
                sessionId: OverlaySessionId,
                requests: List<OverlayRequest>,
            ) {
                events += "overlay"
            }

            override fun clear(sessionId: OverlaySessionId) = Unit
        }
        engine.renderBlock = { previous, _ ->
            nativeRenderCount += 1
            CoreRenderFrame(
                mountedNodes = previous,
                commitEffects = listOf(
                    CoreRenderCommitEffect(
                        operation = RenderFailureOperation.AndroidViewCommit,
                        nodeKey = "native",
                        commit = { events += "native" },
                    ),
                ),
            )
        }
        session = createSession(
            failures = failures,
            overlayHost = overlayHost,
            content = {
                DisposableEffect("prepared") {
                    events += "remember"
                    onDispose { events += "dispose" }
                }
                SideEffect { events += "side" }
            },
        )

        session.prepareForActivation()

        assertEquals(1, nativeRenderCount)
        assertTrue(events.isEmpty())
        assertEquals(null, session.lastFrameReport)

        session.activatePrepared()

        assertEquals(1, nativeRenderCount)
        assertEquals(listOf("remember", "side", "native", "overlay"), events)
        assertEquals(RenderFrameStatus.Committed, session.lastFrameReport?.status)
        assertTrue(failures.isEmpty())
    }

    @Test
    fun `item saveable ownership closes before effects dispose and native reset`() {
        val events = mutableListOf<String>()
        val holder = SaveableStateHolder.create(createSaveableStateRegistry())
        holder.retainKeys(setOf("item"))
        engine.detachBlock = { _, _ ->
            events += "reset"
            object : CoreReusableRenderTree {}
        }
        val itemSession = WidgetLazyListItemSession(
            container = childContainer(),
            localSnapshot = LocalContext.snapshot(),
            saveableStateHolder = holder,
            saveableStateKey = "item",
            content = {
                val value = rememberSaveable(
                    saver = Saver<String, String>(
                        save = { saved -> events += "save"; saved },
                        restore = { restored -> restored },
                    ),
                ) { "value" }
                check(value == "value")
                DisposableEffect(Unit) {
                    onDispose { events += "effect-dispose" }
                }
                Text(value)
            },
        )

        itemSession.render()
        val presentation = itemSession.disposeForReuse()

        assertEquals(listOf("save", "effect-dispose", "reset"), events)
        presentation?.release()
    }

    @Test
    fun `cross key item reuse replaces effects and restores each saveable owner`() {
        val events = mutableListOf<String>()
        val renderedValues = mutableListOf<String>()
        val holder = SaveableStateHolder.create(createSaveableStateRegistry())
        holder.retainKeys(setOf("A", "B"))
        fun content(owner: String): UiTreeBuilder.() -> Unit = {
            val value = rememberSaveable(
                saver = Saver<String, String>(
                    save = { saved -> events += "save:$owner"; saved },
                    restore = { restored -> restored },
                ),
            ) { "state:$owner" }
            renderedValues += "$owner=$value"
            DisposableEffect(Unit) {
                events += "start:$owner"
                onDispose { events += "dispose:$owner" }
            }
            Text(value)
        }
        val itemSession = WidgetLazyListItemSession(
            container = childContainer(),
            localSnapshot = LocalContext.snapshot(),
            saveableStateHolder = holder,
            saveableStateKey = "A",
            content = content("A"),
        )

        assertTrue(
            "errors=${NoOpRenderSessionDiagnostics.errors} events=$events values=$renderedValues",
            itemSession.render(),
        )
        itemSession.updateContent(
            saveableStateKey = "B",
            localSnapshot = LocalContext.snapshot(),
            content = DirectWidgetLazyItemContent,
            contentPayload = content("B"),
        )
        assertTrue(
            "errors=${NoOpRenderSessionDiagnostics.errors} events=$events values=$renderedValues",
            itemSession.render(),
        )
        itemSession.updateContent(
            saveableStateKey = "A",
            localSnapshot = LocalContext.snapshot(),
            content = DirectWidgetLazyItemContent,
            contentPayload = content("A"),
        )
        assertTrue(itemSession.render())

        assertEquals(
            listOf("A=state:A", "B=state:B", "A=state:A"),
            renderedValues,
        )
        assertEquals(
            listOf(
                "start:A",
                "save:A",
                "dispose:A",
                "start:B",
                "save:B",
                "dispose:B",
                "start:A",
            ),
            events,
        )
        itemSession.dispose()
    }

    @Test
    fun `prepared frame defers saveable provider registration until activation`() {
        val failures = mutableListOf<RenderFailure>()
        val registry = createSaveableStateRegistry()
        session = createSession(failures = failures) {
            ProvideSaveableStateRegistry(registry) {
                val preparedValue: String = rememberSaveable(
                    key = "prepared-field",
                    saver = Saver(
                        save = { value -> value },
                        restore = { value -> value },
                    ),
                ) {
                    "prepared-value"
                }
                check(preparedValue.isNotEmpty())
            }
        }

        session.prepareForActivation()
        val competingEntry = registry.registerProvider("user:prepared-field") {
            "competing-value"
        }
        competingEntry.unregister()

        session.activatePrepared()

        assertEquals("prepared-value", registry.performSave()["user:prepared-field"])
        assertTrue(failures.isEmpty())
    }

    @Test
    fun `state invalidation before activation discards stale prepared effects`() {
        val failures = mutableListOf<RenderFailure>()
        val events = mutableListOf<String>()
        val value = mutableStateOf("first")
        var nativeRenderCount = 0
        engine.renderBlock = { previous, _ ->
            nativeRenderCount += 1
            CoreRenderFrame(
                mountedNodes = previous,
                commitEffects = listOf(
                    CoreRenderCommitEffect(
                        operation = RenderFailureOperation.AndroidViewCommit,
                        nodeKey = "native",
                        commit = { events += "native:${value.value}" },
                    ),
                ),
            )
        }
        session = createSession(
            failures = failures,
            content = {
                val current = value.value
                DisposableEffect(current) {
                    events += "remember:$current"
                    onDispose { events += "dispose:$current" }
                }
                SideEffect { events += "side:$current" }
            },
        )

        session.prepareForActivation()
        value.value = "second"
        session.activatePrepared()

        assertEquals(2, nativeRenderCount)
        assertEquals(
            listOf("remember:second", "side:second", "native:second"),
            events,
        )
        assertTrue(events.none { event -> "first" in event })
        assertTrue(failures.isEmpty())
    }

    @Test
    fun `disposing prepared frame never activates candidate work`() {
        val failures = mutableListOf<RenderFailure>()
        val events = mutableListOf<String>()
        engine.renderBlock = { previous, _ ->
            CoreRenderFrame(
                mountedNodes = previous,
                commitEffects = listOf(
                    CoreRenderCommitEffect(
                        operation = RenderFailureOperation.AndroidViewCommit,
                        nodeKey = "native",
                        commit = { events += "native" },
                    ),
                ),
            )
        }
        session = createSession(
            failures = failures,
            content = {
                DisposableEffect("prepared") {
                    events += "remember"
                    onDispose { events += "dispose" }
                }
                SideEffect { events += "side" }
            },
        )

        session.prepareForActivation()
        session.dispose()

        assertTrue(events.isEmpty())
        assertEquals(null, session.lastFrameReport)
        assertTrue(failures.isEmpty())
    }

    @Test
    fun `composition failure reports rollback and a later frame can commit`() {
        val failures = mutableListOf<RenderFailure>()
        var failComposition = true
        session = createSession(
            failures = failures,
            content = {
                if (failComposition) {
                    error("composition failed")
                }
            },
        )

        session.render()

        val failedReport = session.lastFrameReport
        assertEquals(RenderFrameStatus.RolledBack, failedReport?.status)
        assertEquals(RenderFailurePhase.CompositionPrepare, failures.single().phase)
        assertEquals(RenderFailureRecovery.PreviousFrameRestored, failures.single().recovery)

        failComposition = false
        session.render()

        assertEquals(RenderFrameStatus.Committed, session.lastFrameReport?.status)
        assertTrue(session.lastFrameReport?.failures.orEmpty().isEmpty())
    }

    @Test
    fun `lazy item session reports rollback without accepting the semantic revision`() {
        var failComposition = true
        val itemSession = WidgetLazyListItemSession(
            container = childContainer(),
            localSnapshot = LocalContext.snapshot(),
            saveableStateHolder = null,
            saveableStateKey = "item",
            content = {
                if (failComposition) error("composition failed")
                Text("item")
            },
        )

        assertEquals(false, itemSession.render())
        failComposition = false
        assertEquals(true, itemSession.render())

        itemSession.dispose()
    }

    @Test
    fun `observed lazy item payload patches properties without structural rerender`() {
        var structuralFrames = 0
        var propertyFrames = 0
        engine.renderBlock = { _, nodes ->
            structuralFrames += 1
            observedFrame(nodes)
        }
        engine.patchBlock = { _, patches ->
            propertyFrames += 1
            assertEquals("revision=1", patches.single().next.requireText())
            observedPropertyFrame()
        }
        val content = ObservedTypedWidgetLazyItemContent<ObservedLazyRow> { _, row ->
            Text(row.map { value -> "revision=${value.revision}" })
        }
        val itemSession = WidgetLazyListItemSession(
            container = childContainer(),
            localSnapshot = LocalContext.snapshot(),
            saveableStateHolder = null,
            saveableStateKey = 1,
            content = content,
            contentPayload = ObservedLazyRow(id = 1, revision = 0),
        )

        assertTrue(itemSession.render())
        itemSession.updateContent(
            saveableStateKey = 1,
            localSnapshot = LocalContext.snapshot(),
            content = content,
            contentPayload = ObservedLazyRow(id = 1, revision = 1),
        )
        assertTrue(itemSession.render())

        assertEquals(1, structuralFrames)
        assertEquals(1, propertyFrames)
        itemSession.dispose()
    }

    @Test
    fun `observed lazy column retains item content identity across snapshot replays`() {
        val firstSnapshot = listOf(
            ObservedLazyRow(id = 1, revision = 0),
            ObservedLazyRow(id = 2, revision = 0),
        ).toLazyItemsSnapshot()
        val secondSnapshot = listOf(
            ObservedLazyRow(id = 2, revision = 0),
            ObservedLazyRow(id = 1, revision = 1),
        ).toLazyItemsSnapshot()
        val snapshot = mutableStateOf(firstSnapshot)
        lateinit var initialItem: LazyListItem
        lateinit var updatedItem: LazyListItem
        engine.renderBlock = { _, nodes ->
            initialItem = (nodes.single().spec as LazyColumnNodeProps).items
                .first { item -> item.key == 1 }
            observedFrame(nodes)
        }
        engine.patchBlock = { _, patches ->
            updatedItem = (patches.single().next.spec as LazyColumnNodeProps).items
                .first { item -> item.key == 1 }
            observedPropertyFrame()
        }
        session = createSession(failures = mutableListOf()) {
            LazyColumn(
                items = observedValue { snapshot.value },
                key = ObservedLazyRow::id,
                contentRevision = ObservedLazyRow::revision,
            ) { _, row ->
                Text(row.map { value -> "revision=${value.revision}" })
            }
        }

        session.render()
        snapshot.value = secondSnapshot
        checkNotNull(latestRuntime).drainPending()

        var structuralFrames = 0
        var propertyFrames = 0
        engine.renderBlock = { _, nodes ->
            structuralFrames += 1
            observedFrame(nodes)
        }
        engine.patchBlock = { _, patches ->
            propertyFrames += 1
            assertEquals("revision=1", patches.single().next.requireText())
            observedPropertyFrame()
        }
        val itemSession = initialItem.createSession(childContainer())
        assertTrue(itemSession.render())
        updatedItem.updateSession(itemSession)
        assertTrue(itemSession.render())

        assertEquals(1, structuralFrames)
        assertEquals(1, propertyFrames)
        itemSession.dispose()
    }

    @Test
    fun `delayed item session preserves an explicitly provided nullable local`() {
        val nullable = uiLocalOf<String?>(debugName = "DelayedNullableLocal") { "default" }
        lateinit var captured: LocalSnapshot
        var observed: String? = "unset"
        LocalContext.provide(nullable.holder, null) {
            captured = LocalContext.snapshot()
        }
        val itemSession = WidgetLazyListItemSession(
            container = childContainer(),
            localSnapshot = captured,
            saveableStateHolder = null,
            saveableStateKey = "nullable-item",
            content = {
                observed = UiLocals.current(nullable)
                Text(observed.orEmpty())
            },
        )

        assertTrue(itemSession.render())
        assertNull(observed)
        itemSession.dispose()
    }

    @Test
    fun `delayed item rejects empty content before native render`() {
        var nativeRenderCount = 0
        engine.renderBlock = { previous, _ ->
            nativeRenderCount += 1
            CoreRenderFrame(mountedNodes = previous)
        }
        val itemSession = WidgetLazyListItemSession(
            container = childContainer(),
            localSnapshot = LocalContext.snapshot(),
            saveableStateHolder = null,
            saveableStateKey = "empty-item",
            content = {},
        )

        assertFalse(itemSession.render())
        assertEquals(0, nativeRenderCount)
        assertTrue(
            NoOpRenderSessionDiagnostics.errors.single().second?.message.orEmpty()
                .contains("must emit exactly one root node, but emitted 0"),
        )

        itemSession.dispose()
    }

    @Test
    fun `delayed item rejects sibling roots and can retry with one explicit root`() {
        var nativeRenderCount = 0
        engine.renderBlock = { previous, _ ->
            nativeRenderCount += 1
            CoreRenderFrame(mountedNodes = previous)
        }
        val itemSession = WidgetLazyListItemSession(
            container = childContainer(),
            localSnapshot = LocalContext.snapshot(),
            saveableStateHolder = null,
            saveableStateKey = "multiple-roots-item",
            content = {
                Text("first")
                Text("second")
            },
        )

        assertFalse(itemSession.render())
        assertEquals(0, nativeRenderCount)
        assertTrue(
            NoOpRenderSessionDiagnostics.errors.single().second?.message.orEmpty()
                .contains("must emit exactly one root node, but emitted 2"),
        )

        itemSession.updateContent(
            localSnapshot = LocalContext.snapshot(),
            content = {
                Column {
                    Text("first")
                    Text("second")
                }
            },
        )
        assertTrue(itemSession.render())
        assertEquals(1, nativeRenderCount)

        itemSession.dispose()
    }

    @Test
    fun `view tree rollback does not publish remember updated state candidate`() {
        val failures = mutableListOf<RenderFailure>()
        var input = "committed"
        lateinit var holder: State<String>
        session = createSession(
            failures = failures,
            content = {
                holder = rememberUpdatedState(input)
            },
        )

        session.render()
        assertEquals("committed", holder.value)

        input = "aborted"
        engine.renderBlock = { _, _ ->
            error("native render failed")
        }
        session.render()

        assertEquals(RenderFrameStatus.RolledBack, session.lastFrameReport?.status)
        assertEquals("committed", holder.value)

        input = "published"
        engine.renderBlock = { previous, _ ->
            CoreRenderFrame(mountedNodes = previous)
        }
        session.render()

        assertEquals(RenderFrameStatus.Committed, session.lastFrameReport?.status)
        assertEquals("published", holder.value)
    }

    @Test
    fun `effect lifecycle precedes side effect and native commit`() {
        val failures = mutableListOf<RenderFailure>()
        val events = mutableListOf<String>()
        var effectKey = 1
        val overlayHost = object : OverlayHost {
            override fun commit(
                sessionId: OverlaySessionId,
                requests: List<OverlayRequest>,
            ) {
                events += "overlay"
            }

            override fun clear(sessionId: OverlaySessionId) = Unit
        }
        engine.renderBlock = { previous, _ ->
            CoreRenderFrame(
                mountedNodes = previous,
                commitEffects = listOf(
                    CoreRenderCommitEffect(
                        operation = RenderFailureOperation.AndroidViewCommit,
                        nodeKey = "native",
                        commit = { events += "native" },
                    ),
                ),
            )
        }
        session = createSession(
            failures = failures,
            overlayHost = overlayHost,
            content = {
                val current = effectKey
                DisposableEffect(current) {
                    events += "start:$current"
                    onDispose {
                        events += "dispose:$current"
                    }
                }
                SideEffect {
                    events += "side:$current"
                }
            },
        )

        session.render()
        effectKey = 2
        session.render()

        assertEquals(
            listOf(
                "start:1",
                "side:1",
                "native",
                "overlay",
                "dispose:1",
                "start:2",
                "side:2",
                "native",
                "overlay",
            ),
            events,
        )
        assertTrue(failures.isEmpty())
    }

    @Test
    fun `source tooling follows a successfully rendered session lifecycle`() {
        val events = mutableListOf<String>()
        var capturedDiagnostics: RenderSessionDiagnosticInspection? = null
        NoOpRenderSessionDiagnostics.inspectionTooling = object : RenderSessionInspectionTooling {
            override fun inspectionPolicy(
                container: RenderContainerHandle,
                context: RenderDiagnosticContext,
            ): RenderSessionInspectionPolicy =
                RenderSessionInspectionPolicy.TrackSessionAndCaptureSources

            override fun register(
                container: RenderContainerHandle,
                context: RenderDiagnosticContext,
                sourceCandidates: List<List<UiSourceCallSite>>,
                nodeInspection: RenderSessionNodeInspection,
                diagnosticInspection: RenderSessionDiagnosticInspection,
                timingInspection: RenderSessionTimingInspection,
            ): RenderSessionInspectionRegistration {
                assertTrue(sourceCandidates.isNotEmpty())
                assertTrue(sourceCandidates.all(List<UiSourceCallSite>::isNotEmpty))
                assertFalse(nodeInspection.snapshot().ended)
                capturedDiagnostics = diagnosticInspection
                events += "registered"
                return object : RenderSessionInspectionRegistration {
                    override fun setRenderingActive(active: Boolean) {
                        events += "active=$active"
                    }

                    override fun dispose() {
                        events += "disposed"
                    }
                }
            }
        }
        session = createSession(failures = mutableListOf()) {
            Text("Source page")
        }

        session.render()
        val rendered = checkNotNull(capturedDiagnostics).snapshot()
        assertEquals(RenderFrameStatus.Committed, rendered.latestFrame?.status)
        assertEquals(rendered.committedFrameId, rendered.latestFrame?.frameId)
        assertFalse(rendered.ended)
        session.setRenderingActive(false)
        session.dispose()

        assertEquals(listOf("registered", "active=false", "disposed"), events)
        assertTrue(checkNotNull(capturedDiagnostics).snapshot().ended)
    }

    @Test
    fun `diagnostic inspection cannot strongly retain its render session`() {
        val fields = DefaultRenderSessionDiagnosticInspection::class.java.declaredFields

        assertTrue(fields.any { field -> WeakReference::class.java.isAssignableFrom(field.type) })
        assertFalse(fields.any { field -> RenderSession::class.java.isAssignableFrom(field.type) })
    }

    @Test
    fun `diagnostic inspection bounds failures and omits application details`() {
        lateinit var capturedDiagnostics: RenderSessionDiagnosticInspection
        NoOpRenderSessionDiagnostics.inspectionTooling = object : RenderSessionInspectionTooling {
            override fun inspectionPolicy(
                container: RenderContainerHandle,
                context: RenderDiagnosticContext,
            ): RenderSessionInspectionPolicy = RenderSessionInspectionPolicy.TrackSession

            override fun register(
                container: RenderContainerHandle,
                context: RenderDiagnosticContext,
                sourceCandidates: List<List<UiSourceCallSite>>,
                nodeInspection: RenderSessionNodeInspection,
                diagnosticInspection: RenderSessionDiagnosticInspection,
                timingInspection: RenderSessionTimingInspection,
            ): RenderSessionInspectionRegistration? {
                capturedDiagnostics = diagnosticInspection
                return null
            }
        }
        engine.renderBlock = { previous, _ ->
            CoreRenderFrame(
                mountedNodes = previous,
                commitFailures = List(20) { index ->
                    CoreRenderCommitFailure(
                        operation = RenderFailureOperation.AndroidViewUpdate,
                        nodeKey = "private-key-$index",
                        cause = IllegalStateException("private-message-$index"),
                    )
                },
            )
        }
        session = createSession(failures = mutableListOf())

        session.render()

        val snapshot = capturedDiagnostics.snapshot()
        val frame = checkNotNull(snapshot.latestFrame)
        assertEquals(RenderFrameStatus.Committed, frame.status)
        assertEquals(16, frame.failures.size)
        assertEquals(4, frame.droppedFailures)
        assertEquals(
            IllegalStateException::class.java.name,
            checkNotNull(snapshot.latestFailure).exceptionType,
        )
        assertEquals(RenderFailureOperation.AndroidViewUpdate, snapshot.latestFailure?.operation)
        assertFalse(snapshot.toString().contains("private-key"))
        assertFalse(snapshot.toString().contains("private-message"))
    }

    @Test
    fun `inspection tooling tracks a session without source capture or repeated registration`() {
        var policyCalls = 0
        var registrationCalls = 0
        NoOpRenderSessionDiagnostics.inspectionTooling = object : RenderSessionInspectionTooling {
            override fun inspectionPolicy(
                container: RenderContainerHandle,
                context: RenderDiagnosticContext,
            ): RenderSessionInspectionPolicy {
                policyCalls += 1
                return RenderSessionInspectionPolicy.TrackSession
            }

            override fun register(
                container: RenderContainerHandle,
                context: RenderDiagnosticContext,
                sourceCandidates: List<List<UiSourceCallSite>>,
                nodeInspection: RenderSessionNodeInspection,
                diagnosticInspection: RenderSessionDiagnosticInspection,
                timingInspection: RenderSessionTimingInspection,
            ): RenderSessionInspectionRegistration? {
                registrationCalls += 1
                assertTrue(sourceCandidates.isEmpty())
                assertFalse(nodeInspection.snapshot().ended)
                return null
            }
        }
        session = createSession(failures = mutableListOf()) {
            Text("Inspection-only page")
        }

        session.render()
        session.render()
        session.dispose()

        assertEquals(1, policyCalls)
        assertEquals(1, registrationCalls)
    }

    @Test
    fun `armed inspection registers and captures before the initial frame without nested render`() {
        lateinit var capture: RenderNodeTimingCapture
        var registrationCalls = 0
        NoOpRenderSessionDiagnostics.inspectionTooling = object : RenderSessionInspectionTooling {
            override fun inspectionPolicy(
                container: RenderContainerHandle,
                context: RenderDiagnosticContext,
            ): RenderSessionInspectionPolicy =
                RenderSessionInspectionPolicy.TrackSessionBeforeFirstFrame

            override fun register(
                container: RenderContainerHandle,
                context: RenderDiagnosticContext,
                sourceCandidates: List<List<UiSourceCallSite>>,
                nodeInspection: RenderSessionNodeInspection,
                diagnosticInspection: RenderSessionDiagnosticInspection,
                timingInspection: RenderSessionTimingInspection,
            ): RenderSessionInspectionRegistration? {
                registrationCalls += 1
                assertTrue(sourceCandidates.isEmpty())
                assertTrue(engine.renderDiagnosticLevels.isEmpty())
                val start = timingInspection.startCapture(
                    RenderNodeTimingCaptureRequest(maxFrames = 1),
                )
                assertEquals(RenderNodeTimingStartStatus.Started, start.status)
                capture = checkNotNull(start.capture)
                return null
            }
        }
        session = createSession(failures = mutableListOf()) {
            Text("Cold timed node")
        }

        session.render()

        val result = capture.snapshot()
        assertEquals(1, registrationCalls)
        assertEquals(1, engine.renderDiagnosticLevels.size)
        assertEquals(1, result.completedFrames)
        assertEquals(RenderNodeTimingEndReason.FrameLimit, result.endReason)
        assertTrue(result.records.any { record ->
            record.phase == RenderNodeTimingPhase.Composition
        })
        assertTrue(result.records.any { record ->
            record.phase == RenderNodeTimingPhase.Reconciliation
        })
        assertTrue(result.records.any { record ->
            record.phase == RenderNodeTimingPhase.Binding
        })
    }

    @Test
    fun `timing inspection captures one correlated composition and renderer frame on request`() {
        var capturedTimingInspection: RenderSessionTimingInspection? = null
        val value = mutableStateOf(0)
        NoOpRenderSessionDiagnostics.inspectionTooling = object : RenderSessionInspectionTooling {
            override fun inspectionPolicy(
                container: RenderContainerHandle,
                context: RenderDiagnosticContext,
            ): RenderSessionInspectionPolicy = RenderSessionInspectionPolicy.TrackSession

            override fun register(
                container: RenderContainerHandle,
                context: RenderDiagnosticContext,
                sourceCandidates: List<List<UiSourceCallSite>>,
                nodeInspection: RenderSessionNodeInspection,
                diagnosticInspection: RenderSessionDiagnosticInspection,
                timingInspection: RenderSessionTimingInspection,
            ): RenderSessionInspectionRegistration? {
                assertTrue(sourceCandidates.isEmpty())
                capturedTimingInspection = timingInspection
                return null
            }
        }
        session = createSession(failures = mutableListOf()) {
            Text("Timed node ${value.value}")
        }
        session.render()

        val start = checkNotNull(capturedTimingInspection).startCapture(
            RenderNodeTimingCaptureRequest(maxFrames = 2),
        )
        assertEquals(RenderNodeTimingStartStatus.Started, start.status)
        value.value = 1
        checkNotNull(latestRuntime).drainPending()
        val result = checkNotNull(start.capture).snapshot()

        assertTrue(result.complete)
        assertEquals(RenderNodeTimingEndReason.FrameLimit, result.endReason)
        assertEquals(2, result.completedFrames)
        assertTrue(result.records.any { record ->
            record.phase == RenderNodeTimingPhase.Composition
        })
        assertTrue(result.records.any { record ->
            record.phase == RenderNodeTimingPhase.Reconciliation
        })
        assertTrue(result.records.any { record ->
            record.phase == RenderNodeTimingPhase.Binding
        })
        val compositionTokens = result.records
            .filter { record -> record.phase == RenderNodeTimingPhase.Composition }
            .map(RenderNodeTimingRecord::nodeToken)
            .toSet()
        val rendererTokens = result.records
            .filter { record -> record.phase != RenderNodeTimingPhase.Composition }
            .map(RenderNodeTimingRecord::nodeToken)
            .toSet()
        assertTrue(
            "Expected correlated timing tokens; composition=$compositionTokens renderer=$rendererTokens " +
                "records=${result.records}",
            compositionTokens.intersect(rendererTokens).isNotEmpty(),
        )
    }

    @Test
    fun `disposed session rejects explicit render and activation changes`() {
        session = createSession(failures = mutableListOf())
        session.render()
        session.dispose()

        val renderFailure = runCatching(session::render).exceptionOrNull()
        val activationFailure = runCatching {
            session.setRenderingActive(false)
        }.exceptionOrNull()

        assertTrue(renderFailure is IllegalStateException)
        assertTrue(renderFailure?.message.orEmpty().contains("disposed"))
        assertTrue(activationFailure is IllegalStateException)
        assertTrue(activationFailure?.message.orEmpty().contains("disposed"))
        session.dispose()
    }

    @Test
    fun `android view render failure carries operation and node key`() {
        val failures = mutableListOf<RenderFailure>()
        val cause = IllegalStateException("update failed")
        engine.renderBlock = { _, _ ->
            throw AndroidViewOperationException(
                operation = AndroidViewOperation.Update,
                nodeKey = "map",
                cause = cause,
            )
        }
        session = createSession(failures = failures)

        session.render()

        val failure = failures.single()
        assertEquals(RenderFailurePhase.ViewTreeRender, failure.phase)
        assertEquals(RenderFailureOperation.AndroidViewUpdate, failure.operation)
        assertEquals("map", failure.nodeKey)
        assertSame(cause, failure.cause.cause)
        assertEquals(RenderFrameStatus.RolledBack, session.lastFrameReport?.status)
    }

    @Test
    fun `committed frame reports side effect and native commit failures independently`() {
        val failures = mutableListOf<RenderFailure>()
        val events = mutableListOf<String>()
        engine.renderBlock = { previous, _ ->
            CoreRenderFrame(
                mountedNodes = previous,
                commitEffects = listOf(
                    CoreRenderCommitEffect(
                        operation = RenderFailureOperation.AndroidViewCommit,
                        nodeKey = "player",
                        commit = {
                            events += "native"
                            error("native commit failed")
                        },
                    ),
                ),
                commitFailures = listOf(
                    CoreRenderCommitFailure(
                        operation = RenderFailureOperation.AndroidViewRelease,
                        nodeKey = "old-player",
                        cause = IllegalStateException("release failed"),
                    ),
                ),
            )
        }
        session = createSession(
            failures = failures,
            content = {
                SideEffect {
                    events += "side-effect"
                    error("side effect failed")
                }
            },
        )

        session.render()

        assertEquals(listOf("side-effect", "native"), events)
        assertEquals(RenderFrameStatus.Committed, session.lastFrameReport?.status)
        assertEquals(
            listOf(
                RenderFailurePhase.ViewTreeCommit,
                RenderFailurePhase.CompositionSideEffect,
                RenderFailurePhase.NativeViewCommit,
            ),
            failures.map(RenderFailure::phase),
        )
        assertEquals("old-player", failures[0].nodeKey)
        assertEquals("player", failures[2].nodeKey)
        assertEquals(
            failures,
            session.lastFrameReport?.failures,
        )
    }

    @Test
    fun `dispose failures are observable and disposal continues`() {
        val failures = mutableListOf<RenderFailure>()
        engine.disposeFailures = listOf(
            CoreRenderCommitFailure(
                operation = RenderFailureOperation.AndroidViewRelease,
                nodeKey = "camera",
                cause = IllegalStateException("release failed"),
            ),
        )
        session = createSession(failures = failures)
        session.render()

        session.dispose()

        val failure = failures.single()
        assertEquals(RenderFailurePhase.SessionDispose, failure.phase)
        assertEquals(RenderFailureRecovery.SessionDisposed, failure.recovery)
        assertEquals(RenderFailureOperation.AndroidViewRelease, failure.operation)
        assertEquals("camera", failure.nodeKey)
    }

    @Test
    fun `render result includes recomposition reasons and named local values`() {
        val results = mutableListOf<RenderTreeResult>()
        val local = uiLocalOf(
            debugName = "BusinessToken",
            debugValueFormatter = { value: String -> value },
        ) { "default" }
        engine.renderBlock = { previous, _ ->
            CoreRenderFrame(
                mountedNodes = previous,
                renderResult = RenderTreeResult(),
            )
        }
        session = RenderSession(
            container = object : PlatformRenderContainerHandle {
                override val container: Any = FrameLayout(context)
            },
            content = {
                ProvideLocal(local, "scoped") {
                    RecomposeBoundary(key = "diagnostic") {}
                }
            },
            diagnostics = RenderDiagnostics(
                collection = RenderDiagnosticCollection(
                    lifecycle = false,
                    failures = false,
                    frameLevel = RenderFrameDiagnosticLevel.Tree,
                ),
                sink = { event ->
                    if (event is RenderFrameCompleted) {
                        event.tree?.let(results::add)
                    }
                },
            ),
        )

        session.render()

        val composition = results.single().composition
        assertTrue(composition.recomposedScopeCount > 0)
        assertTrue(
            composition.scopes.any { scope ->
                scope.locals.any { localValue ->
                    localValue.name == "BusinessToken" && localValue.value == "scoped"
                }
            },
        )
    }

    @Test
    fun `lazy child render sessions isolate equal saveable keys during commit`() {
        val registry = createSaveableStateRegistry()
        var rootNodes = emptyList<VNode>()
        engine.renderBlock = { previous, nodes ->
            if (nodes.singleOrNull()?.spec is LazyColumnNodeProps) {
                rootNodes = nodes
            }
            CoreRenderFrame(mountedNodes = previous)
        }
        NoOpRenderSessionDiagnostics.errors.clear()
        session = createSession(failures = mutableListOf()) {
            ProvideSaveableStateRegistry(registry) {
                LazyColumn {
                    listOf("first", "second").forEach { itemKey ->
                        item(
                            key = itemKey,
                            contentRevision = StaticContentRevision,
                        ) {
                            rememberTextFieldState(initialText = "$itemKey-auto")
                            val explicitState = rememberSaveable(key = "shared-field") {
                                mutableStateOf("$itemKey-explicit")
                            }
                            Text(explicitState.value)
                        }
                    }
                }
            }
        }

        session.render()
        val items = (rootNodes.single().spec as LazyColumnNodeProps).items
        val childSessions = items.map { item ->
            item.createSession(
                object : PlatformRenderContainerHandle {
                    override val container: Any = FrameLayout(context)
                },
            )
        }
        childSessions.forEach { it.render() }

        assertTrue(
            NoOpRenderSessionDiagnostics.errors.toString(),
            NoOpRenderSessionDiagnostics.errors.none { (_, cause) ->
                cause?.message.orEmpty().contains("already registered")
            },
        )
        val savedText = registry.performSave().toString()
        assertTrue(savedText, savedText.contains("first-auto"))
        assertTrue(savedText, savedText.contains("second-auto"))
        assertTrue(savedText, savedText.contains("first-explicit"))
        assertTrue(savedText, savedText.contains("second-explicit"))
        childSessions.forEach { it.dispose() }
    }

    @Test
    fun `compact lazy item factory renders the typed payload in an isolated child session`() {
        var rootNodes = emptyList<VNode>()
        val renderedPayloads = mutableListOf<Int>()
        engine.renderBlock = { previous, nodes ->
            if (nodes.singleOrNull()?.spec is LazyColumnNodeProps) {
                rootNodes = nodes
            }
            CoreRenderFrame(mountedNodes = previous)
        }
        session = createSession(failures = mutableListOf()) {
            val factory = lazyItemContentFactory<Int>(retainedKeys = setOf("row-42")) { payload ->
                renderedPayloads += payload
                Text("Row $payload")
            }
            emit(
                type = NodeType.LazyColumn,
                spec = LazyColumnNodeProps(
                    contentPadding = LazyContentPadding.None,
                    spacing = UiDp.Zero,
                    items = listOf(
                        factory.createItem(
                            key = "row-42",
                            contentRevision = "v1",
                            contentType = "row",
                            payload = 42,
                        ),
                    ).asLazyItemTable(),
                ),
            )
        }

        session.render()
        val item = (rootNodes.single().spec as LazyColumnNodeProps).items.single()
        val childSession = item.createSession(childContainer())

        assertEquals("row-42", item.key)
        assertEquals("v1", item.contentRevision)
        assertEquals("row", item.contentType)
        assertTrue(childSession.render())
        assertEquals(listOf(42), renderedPayloads)

        childSession.dispose()
    }

    @Test
    fun `snapshot fast hit keeps item content state independently observable`() {
        val snapshot = listOf("item").toLazyItemsSnapshot()
        val itemState = mutableStateOf("first")
        var selectorCalls = 0
        var itemDeclarations = 0
        var latestItems = emptyList<com.viewcompose.ui.node.LazyListItem>()
        val renderedItemTexts = mutableListOf<String>()
        engine.renderBlock = { _, nodes ->
            val node = nodes.singleOrNull()
            when (node?.spec) {
                is LazyColumnNodeProps -> {
                    latestItems = (node.spec as LazyColumnNodeProps).items.toList()
                }

                is com.viewcompose.ui.node.spec.TextNodeProps -> {
                    renderedItemTexts += node.requireText()
                }
            }
            CoreRenderFrame(mountedNodes = nodes)
        }
        session = createSession(failures = mutableListOf()) {
            LazyColumn(
                items = snapshot,
                key = { item ->
                    selectorCalls += 1
                    item
                },
            ) { item ->
                itemDeclarations += 1
                Text("$item:${itemState.value}")
            }
        }

        session.render()
        val firstItems = latestItems
        session.render()
        assertSame(firstItems, latestItems)
        val childSession = latestItems.single().createSession(childContainer())
        childSession.render()
        val childRuntime = checkNotNull(latestRuntime)
        itemState.value = "second"
        childRuntime.drainPending()

        assertEquals(1, selectorCalls)
        assertEquals(2, itemDeclarations)
        assertEquals(listOf("item:first", "item:second"), renderedItemTexts)
        childSession.dispose()
    }

    @Test
    fun `pager child sessions and eager keyed tabs isolate saveable state`() {
        val registry = createSaveableStateRegistry()
        var rootNodes = emptyList<VNode>()
        engine.renderBlock = { previous, nodes ->
            if (nodes.size == 3) {
                rootNodes = nodes
            }
            CoreRenderFrame(mountedNodes = previous)
        }
        session = createSession(failures = mutableListOf()) {
            ProvideSaveableStateRegistry(registry) {
                HorizontalPager(currentPage = 0, onPageChanged = {}) {
                    Page(key = "first", contentRevision = StaticContentRevision) {
                        saveableChildContent("horizontal-0")
                    }
                    Page(key = "second", contentRevision = StaticContentRevision) {
                        saveableChildContent("horizontal-1")
                    }
                }
                VerticalPager(currentPage = 0, onPageChanged = {}) {
                    Page(key = "first", contentRevision = StaticContentRevision) {
                        saveableChildContent("vertical-0")
                    }
                    Page(key = "second", contentRevision = StaticContentRevision) {
                        saveableChildContent("vertical-1")
                    }
                }
                TabRow(selectedIndex = 0, onTabSelected = {}) {
                    Tab(key = "first", contentRevision = StaticContentRevision) {
                        saveableChildContent("tab-0")
                    }
                    Tab(key = "second", contentRevision = StaticContentRevision) {
                        saveableChildContent("tab-1")
                    }
                }
            }
        }

        session.render()
        val childItems = buildList {
            addAll((rootNodes[0].spec as HorizontalPagerNodeProps).pages)
            addAll((rootNodes[1].spec as VerticalPagerNodeProps).pages)
        }
        val childSessions = childItems.map { item ->
            item.createSession(childContainer())
        }
        childSessions.forEach { it.render() }

        assertTrue(
            NoOpRenderSessionDiagnostics.errors.toString(),
            NoOpRenderSessionDiagnostics.errors.none { (_, cause) ->
                cause?.message.orEmpty().contains("already registered")
            },
        )
        val savedText = registry.performSave().toString()
        listOf(
            "horizontal-0",
            "horizontal-1",
            "vertical-0",
            "vertical-1",
            "tab-0",
            "tab-1",
        ).forEach { value ->
            assertTrue(savedText, savedText.contains(value))
        }
        childSessions.forEach { it.dispose() }
    }

    @Test
    fun `overlay surface sessions isolate equal saveable keys`() {
        val registry = createSaveableStateRegistry()
        val capturedRequests = mutableListOf<OverlayRequest>()
        session = createSession(
            failures = mutableListOf(),
            overlayHost = object : OverlayHost {
                override fun commit(
                    sessionId: OverlaySessionId,
                    requests: List<OverlayRequest>,
                ) {
                    capturedRequests.clear()
                    capturedRequests.addAll(requests)
                }

                override fun clear(sessionId: OverlaySessionId) = Unit
            },
        ) {
            ProvideSaveableStateRegistry(registry) {
                Dialog(visible = true, requestKey = "first") {
                    saveableChildContent("dialog-first")
                }
                Dialog(visible = true, requestKey = "second") {
                    saveableChildContent("dialog-second")
                }
            }
        }

        session.render()
        val surfaceSessions = capturedRequests.toList().map { request ->
            val content = request.contentToken as DialogOverlayContent
            createOverlaySurfaceSession(
                container = childContainer(),
                content = content.surface,
            )
        }

        assertTrue(
            NoOpRenderSessionDiagnostics.errors.none { (_, cause) ->
                cause?.message.orEmpty().contains("already registered")
            },
        )
        val savedText = registry.performSave().toString()
        assertTrue(savedText, savedText.contains("dialog-first"))
        assertTrue(savedText, savedText.contains("dialog-second"))
        surfaceSessions.forEach(OverlaySurfaceSession::dispose)
    }

    private fun UiTreeBuilder.saveableChildContent(value: String) {
        rememberTextFieldState(initialText = "$value-auto")
        val explicitState = rememberSaveable(key = "shared-field") {
            mutableStateOf("$value-explicit")
        }
        Text(explicitState.value)
    }

    private fun childContainer(): PlatformRenderContainerHandle {
        return object : PlatformRenderContainerHandle {
            override val container: Any = FrameLayout(context)
        }
    }

    private fun createSession(
        failures: MutableList<RenderFailure>,
        overlayHost: OverlayHost = OverlayHostDefaults.noOp,
        content: UiTreeBuilder.() -> Unit = {},
    ): RenderSession {
        return RenderSession(
            container = object : PlatformRenderContainerHandle {
                override val container: Any = FrameLayout(context)
            },
            content = content,
            overlayHost = overlayHost,
            diagnostics = RenderDiagnostics(
                collection = RenderDiagnosticCollection(
                    lifecycle = false,
                    frameLevel = RenderFrameDiagnosticLevel.None,
                ),
                sink = { event ->
                    if (event is RenderFailureObserved) {
                        failures += event.failure
                    }
                },
            ),
        )
    }

    private fun observedFrame(nodes: List<VNode>): CoreRenderFrame {
        val targets = LinkedHashMap<Long, CoreObservedPropertyTarget>()
        fun visit(node: VNode) {
            node.observedPropertyId?.let { id ->
                targets[id] = CoreObservedPropertyTarget(handle = node, node = node)
            }
            node.children.forEach(::visit)
        }
        nodes.forEach(::visit)
        return CoreRenderFrame(
            mountedNodes = nodes,
            observedPropertyTargets = targets,
        )
    }

    private fun observedPropertyFrame(): CoreObservedPropertyFrame = CoreObservedPropertyFrame()

    private fun VNode.requireText(): String {
        return (spec as com.viewcompose.ui.node.spec.TextNodeProps).document.text
    }

    private data class ObservedLazyRow(
        val id: Int,
        val revision: Int,
    )

    private companion object {
        lateinit var engine: FakeRenderEngine
        var latestRuntime: ImmediateRuntime? = null

        @JvmStatic
        @BeforeClass
        fun installPlatform() {
            engine = FakeRenderEngine()
            installRenderSessionPlatform(
                renderEngine = engine,
                coroutineContext = EmptyCoroutineContext,
                runtimeFactory = RenderSessionRuntimeFactory { onRenderNow, onDisposeNow ->
                    ImmediateRuntime(
                        onRenderNow = onRenderNow,
                        onDisposeNow = onDisposeNow,
                    ).also { runtime -> latestRuntime = runtime }
                },
                focusManagerFactory = { NoOpFocusManager },
                diagnostics = NoOpRenderSessionDiagnostics,
            )
        }
    }

    private class FakeRenderEngine : CoreRenderEngine {
        var renderBlock: (List<Any>, List<VNode>) -> CoreRenderFrame = { previous, _ ->
            CoreRenderFrame(mountedNodes = previous)
        }
        var disposeFailures: List<CoreRenderCommitFailure> = emptyList()
        var patchBlock: (List<Any>, List<CoreObservedPropertyPatch>) -> CoreObservedPropertyFrame =
            { _, _ -> CoreObservedPropertyFrame() }
        val renderDiagnosticLevels = mutableListOf<RenderFrameDiagnosticLevel>()
        var detachBlock: (
            RenderContainerHandle,
            List<Any>,
        ) -> CoreReusableRenderTree? = { _, _ -> null }

        override fun renderInto(
            container: RenderContainerHandle,
            previousMountedNodes: List<Any>,
            nodes: List<VNode>,
            diagnosticLevel: RenderFrameDiagnosticLevel,
        ): CoreRenderFrame {
            renderDiagnosticLevels += diagnosticLevel
            return renderBlock(previousMountedNodes, nodes)
        }

        override fun renderIntoWithTiming(
            container: RenderContainerHandle,
            previousMountedNodes: List<Any>,
            nodes: List<VNode>,
            diagnosticLevel: RenderFrameDiagnosticLevel,
            timingCollector: CoreRenderTimingCollector,
        ): CoreRenderFrame {
            renderDiagnosticLevels += diagnosticLevel
            nodes.forEach { node ->
                val subject = CoreRenderTimingSubject(
                    nodeIdentity = UiNodeTooling.timingIdentityOf(node),
                    nodeType = node.type,
                    depth = 0,
                    synthetic = false,
                )
                timingCollector.beginInterval(
                    subject,
                    CoreRenderTimingPhase.Reconciliation,
                )?.close()
                timingCollector.beginInterval(
                    subject,
                    CoreRenderTimingPhase.Binding,
                )?.close()
            }
            return renderBlock(previousMountedNodes, nodes)
        }

        override fun patchObservedProperties(
            container: RenderContainerHandle,
            mountedNodes: List<Any>,
            patches: List<CoreObservedPropertyPatch>,
            diagnosticLevel: RenderFrameDiagnosticLevel,
        ): CoreObservedPropertyFrame = patchBlock(mountedNodes, patches)

        override fun patchObservedPropertiesWithTiming(
            container: RenderContainerHandle,
            mountedNodes: List<Any>,
            patches: List<CoreObservedPropertyPatch>,
            diagnosticLevel: RenderFrameDiagnosticLevel,
            timingCollector: CoreRenderTimingCollector,
        ): CoreObservedPropertyFrame {
            patches.forEach { patch ->
                val node = patch.next
                timingCollector.beginInterval(
                    CoreRenderTimingSubject(
                        nodeIdentity = UiNodeTooling.timingIdentityOf(node),
                        nodeType = node.type,
                        depth = 0,
                        synthetic = false,
                    ),
                    CoreRenderTimingPhase.Binding,
                )?.close()
            }
            return patchBlock(mountedNodes, patches)
        }

        override fun disposeMounted(
            container: RenderContainerHandle,
            mountedNodes: List<Any>,
        ): List<CoreRenderCommitFailure> = disposeFailures

        override fun detachMountedForReuse(
            container: RenderContainerHandle,
            mountedNodes: List<Any>,
        ): CoreReusableRenderTree? = detachBlock(container, mountedNodes)
    }

    private object NoOpFocusManager : FocusManager {
        override fun clearFocus(force: Boolean) = Unit

        override fun moveFocus(direction: FocusDirection): Boolean = false
    }

    private object NoOpRenderSessionDiagnostics : RenderSessionPlatformDiagnostics {
        override var inspectionTooling: RenderSessionInspectionTooling? = null
        val errors = mutableListOf<Pair<String, Throwable?>>()
        var monotonicReads: Int = 0

        override fun monotonicTimeNanos(): Long {
            monotonicReads += 1
            return monotonicReads.toLong()
        }

        override fun debug(tag: String, message: String) = Unit

        override fun warning(tag: String, message: String) = Unit

        override fun error(tag: String, message: String, cause: Throwable) {
            errors += message to cause
        }

        override fun <T> trace(name: String, block: () -> T): T = block()
    }

    private class ImmediateRuntime(
        private val onRenderNow: () -> Unit,
        private val onDisposeNow: () -> Unit,
    ) : RenderSessionRuntime {
        private var disposed = false
        private var pending = false
        var requestCount: Int = 0
            private set

        override fun requestRender() {
            if (!disposed) {
                requestCount += 1
                pending = true
            }
        }

        override fun render() {
            if (!disposed) onRenderNow()
        }

        override fun dispose() {
            if (disposed) return
            disposed = true
            onDisposeNow()
        }

        fun drainPending() {
            if (disposed || !pending) return
            pending = false
            onRenderNow()
        }

        fun hasPending(): Boolean = pending
    }
}
