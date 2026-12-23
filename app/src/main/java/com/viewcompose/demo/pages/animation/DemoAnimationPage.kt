package com.viewcompose

import com.viewcompose.demo.automation.demoAutomationTarget
import com.viewcompose.demo.contract.DemoAutomationRole
import com.viewcompose.demo.contract.DemoScenarioId
import com.viewcompose.demo.contract.DemoScenarioSpec
import com.viewcompose.demo.registry.DemoScenarioIds
import com.viewcompose.preview.tooling.ViewComposePreview
import com.viewcompose.animation.AnimatedVisibility
import com.viewcompose.animation.AnimatedContent
import com.viewcompose.animation.ContentSlideDirection
import com.viewcompose.animation.ContentTransform
import com.viewcompose.animation.Crossfade
import com.viewcompose.animation.MutableTransitionState
import com.viewcompose.animation.SeekableTransitionState
import com.viewcompose.animation.SizeTransform
import com.viewcompose.animation.SlideDirection
import com.viewcompose.animation.animateColorAsState
import com.viewcompose.animation.animateContentSize
import com.viewcompose.animation.animateBounds
import com.viewcompose.animation.animateFloat
import com.viewcompose.animation.animateFloatAsState
import com.viewcompose.animation.animateIntAsState
import com.viewcompose.animation.animateDpAsState
import com.viewcompose.animation.animateValueAsState
import com.viewcompose.animation.core.AnimationConverter
import com.viewcompose.animation.core.AnimationConverters
import com.viewcompose.animation.core.AnimationEndReason
import com.viewcompose.animation.core.AnimationVelocity
import com.viewcompose.animation.core.EasingDefaults
import com.viewcompose.animation.core.RepeatMode
import com.viewcompose.animation.expandHorizontally
import com.viewcompose.animation.expandIn
import com.viewcompose.animation.expandVertically
import com.viewcompose.animation.fadeIn
import com.viewcompose.animation.fadeOut
import com.viewcompose.animation.core.infiniteRepeatable
import com.viewcompose.animation.core.exponentialDecay
import com.viewcompose.animation.core.keyframe
import com.viewcompose.animation.core.keyframes
import com.viewcompose.animation.rememberInfiniteTransition
import com.viewcompose.animation.rememberAnimatable
import com.viewcompose.animation.rememberTransition
import com.viewcompose.animation.scaleIn
import com.viewcompose.animation.scaleOut
import com.viewcompose.animation.slideInHorizontally
import com.viewcompose.animation.slideInVertically
import com.viewcompose.animation.slideOutHorizontally
import com.viewcompose.animation.slideOutVertically
import com.viewcompose.animation.core.repeatable
import com.viewcompose.animation.shrinkHorizontally
import com.viewcompose.animation.shrinkOut
import com.viewcompose.animation.shrinkVertically
import com.viewcompose.animation.core.snap
import com.viewcompose.animation.core.spring
import com.viewcompose.animation.core.tween
import com.viewcompose.animation.updateTransition
import com.viewcompose.host.android.resources.stringResource
import com.viewcompose.ui.modifier.Modifier
import com.viewcompose.ui.modifier.TransformOrigin
import com.viewcompose.ui.modifier.fillMaxSize
import com.viewcompose.ui.modifier.fillMaxWidth
import com.viewcompose.ui.modifier.graphicsLayer
import com.viewcompose.ui.modifier.height
import com.viewcompose.ui.modifier.width
import com.viewcompose.ui.modifier.margin
import com.viewcompose.ui.modifier.padding
import com.viewcompose.ui.modifier.testTag
import com.viewcompose.ui.node.policy.CollectionMotionPolicy
import com.viewcompose.runtime.mutableStateOf
import com.viewcompose.ui.foundation.Button
import com.viewcompose.ui.foundation.ButtonVariant
import com.viewcompose.ui.foundation.Box
import com.viewcompose.ui.foundation.Column
import com.viewcompose.ui.foundation.LaunchedEffect
import com.viewcompose.ui.foundation.LocalAnimationCoroutineContext
import com.viewcompose.ui.foundation.LazyColumn
import com.viewcompose.ui.foundation.Row
import com.viewcompose.ui.foundation.Surface
import com.viewcompose.ui.foundation.SurfaceVariant
import com.viewcompose.ui.foundation.Text
import com.viewcompose.ui.foundation.TextDefaults
import com.viewcompose.ui.foundation.Theme
import com.viewcompose.ui.foundation.UiTextStyle
import com.viewcompose.ui.foundation.UiTreeBuilder
import com.viewcompose.ui.layout.BoxAlignment
import com.viewcompose.ui.unit.dp
import com.viewcompose.ui.foundation.remember
import com.viewcompose.ui.unit.sp
import kotlinx.coroutines.withContext

internal const val EXTRA_ANIMATION_BOUNDS_ANIMATED = "animation_bounds_animated"

@ViewComposePreview(name = "Animation · Core", group = "Demo/Pages")
internal fun UiTreeBuilder.PreviewAnimationCore() {
    AnimationPage(AnimationFixture.Core)
}

@ViewComposePreview(name = "Animation · Content", group = "Demo/Pages")
internal fun UiTreeBuilder.PreviewAnimationContent() {
    AnimationPage(AnimationFixture.Content)
}

@ViewComposePreview(name = "Animation · List motion", group = "Demo/Pages")
internal fun UiTreeBuilder.PreviewAnimationListMotion() {
    AnimationPage(AnimationFixture.ListMotion)
}

@ViewComposePreview(name = "Animation · Specs", group = "Demo/Pages")
internal fun UiTreeBuilder.PreviewAnimationSpecs() {
    AnimationPage(AnimationFixture.Specs)
}

@ViewComposePreview(name = "Animation · Content size", group = "Demo/Pages")
internal fun UiTreeBuilder.PreviewAnimationContentSize() {
    AnimationPage(AnimationFixture.ContentSize)
}

@ViewComposePreview(name = "Animation · Transition", group = "Demo/Pages")
internal fun UiTreeBuilder.PreviewAnimationTransition() {
    AnimationPage(AnimationFixture.Transition)
}

@ViewComposePreview(name = "Animation · Bounds", group = "Demo/Pages")
internal fun UiTreeBuilder.PreviewAnimationBounds() {
    AnimationPage(AnimationFixture.Bounds)
}

@ViewComposePreview(name = "Animation · Infinite", group = "Demo/Pages")
internal fun UiTreeBuilder.PreviewAnimationInfinite() {
    AnimationPage(AnimationFixture.Infinite)
}

internal enum class AnimationFixture(
    val scenarioId: DemoScenarioId,
    val sectionKey: String,
) {
    Core(DemoScenarioIds.AnimationCore, "core"),
    Content(DemoScenarioIds.AnimationContent, "transition"),
    ListMotion(DemoScenarioIds.AnimationListMotion, "list"),
    Specs(DemoScenarioIds.AnimationSpecs, "specs"),
    ContentSize(DemoScenarioIds.AnimationContentSize, "content_size"),
    Transition(DemoScenarioIds.AnimationTransition, "transition_matrix"),
    Bounds(DemoScenarioIds.AnimationBounds, "bounds"),
    Infinite(DemoScenarioIds.AnimationInfinite, "infinite_animatable"),
    ;

    companion object {
        fun from(scenarioId: DemoScenarioId): AnimationFixture =
            entries.singleOrNull { fixture -> fixture.scenarioId == scenarioId }
                ?: error("Unsupported animation scenario: $scenarioId")
    }
}

internal fun UiTreeBuilder.AnimationPage(
    fixture: AnimationFixture,
    scenario: DemoScenarioSpec? = null,
    boundsAnimated: Boolean = true,
) {
    if (fixture == AnimationFixture.ContentSize) {
        AnimationContentSizePage(scenario)
        return
    }
    if (fixture == AnimationFixture.Bounds) {
        AnimationBoundsPage(scenario, animated = boundsAnimated)
        return
    }
    val visibleState = if (fixture == AnimationFixture.Core) remember { mutableStateOf(true) } else null
    val taskCompletedState = if (fixture == AnimationFixture.Core) remember { mutableStateOf(false) } else null
    val pulseState = if (fixture == AnimationFixture.Core) remember { mutableStateOf(false) } else null
    val contentState = if (fixture == AnimationFixture.Content) remember { mutableStateOf(false) } else null
    val crossfadeState = if (fixture == AnimationFixture.Content) remember { mutableStateOf(false) } else null
    val listItemsState = if (fixture == AnimationFixture.ListMotion) {
        remember { mutableStateOf(initialAnimationListItems()) }
    } else {
        null
    }
    val listSeedState = if (fixture == AnimationFixture.ListMotion) remember { mutableStateOf(0) } else null
    val specKindState = if (fixture == AnimationFixture.Specs) {
        remember { mutableStateOf(AnimationSpecKind.Tween) }
    } else {
        null
    }
    val specTargetState = if (fixture == AnimationFixture.Specs) remember { mutableStateOf(false) } else null
    val easingLinearState = if (fixture == AnimationFixture.Specs) remember { mutableStateOf(false) } else null
    val repeatModeReverseState = if (fixture == AnimationFixture.Specs) remember { mutableStateOf(false) } else null
    val vectorTargetState = if (fixture == AnimationFixture.Specs) remember { mutableStateOf(false) } else null
    val seekableTransitionState = if (fixture == AnimationFixture.Transition) {
        remember { SeekableTransitionState(false) }
    } else {
        null
    }
    val seekableCommandState = if (fixture == AnimationFixture.Transition) {
        remember { mutableStateOf<SeekableDemoCommand>(SeekableDemoCommand.None) }
    } else {
        null
    }
    val seekableCommandNonceState = if (fixture == AnimationFixture.Transition) {
        remember { mutableStateOf(0) }
    } else {
        null
    }
    val mutableVisibilityState = if (fixture == AnimationFixture.Transition) {
        remember { MutableTransitionState(false) }
    } else {
        null
    }
    val rowAxisVisibleState = if (fixture == AnimationFixture.Transition) remember { mutableStateOf(false) } else null
    val columnAxisVisibleState = if (fixture == AnimationFixture.Transition) remember { mutableStateOf(false) } else null
    val infinitePulseState = if (fixture == AnimationFixture.Infinite) remember { mutableStateOf(false) } else null
    val infiniteReverseState = if (fixture == AnimationFixture.Infinite) remember { mutableStateOf(false) } else null
    val animatableCommandState = if (fixture == AnimationFixture.Infinite) {
        remember { mutableStateOf(AnimatableCommand.None) }
    } else {
        null
    }
    val animatableCommandNonceState = if (fixture == AnimationFixture.Infinite) {
        remember { mutableStateOf(0) }
    } else {
        null
    }
    val animatableResultState = if (fixture == AnimationFixture.Infinite) {
        remember { mutableStateOf<AnimationEndReason?>(null) }
    } else {
        null
    }
    val animatable = if (fixture == AnimationFixture.Infinite) {
        rememberAnimatable(initialValue = 0f, converter = AnimationConverters.Float)
    } else {
        null
    }
    val animationCoroutineContext = if (fixture == AnimationFixture.Infinite) {
        LocalAnimationCoroutineContext.current
    } else {
        null
    }
    if (animatable != null) {
        remember(animatable) {
            animatable.updateBounds(lowerBound = 0f, upperBound = 1f)
        }
    }

    if (
        animatableCommandState != null &&
        animatableCommandNonceState != null &&
        animatable != null &&
        animatableResultState != null &&
        animationCoroutineContext != null
    ) {
        LaunchedEffect(
            animatableCommandState.value,
            animatableCommandNonceState.value,
            animationCoroutineContext,
        ) {
            val command = animatableCommandState.value
            withContext(animationCoroutineContext) {
                when (command) {
                    AnimatableCommand.None -> Unit

                    AnimatableCommand.Stop -> {
                        animatable.stop()
                        animatableResultState.value = null
                    }

                    AnimatableCommand.AnimateToHigh -> {
                        animatableResultState.value = animatable.animateTo(
                            targetValue = 1f,
                            animationSpec = spring(dampingRatio = 1f, stiffness = 180f),
                        ).endReason
                    }

                    AnimatableCommand.AnimateToLow -> {
                        animatableResultState.value = animatable.animateTo(
                            targetValue = 0f,
                            animationSpec = spring(dampingRatio = 1f, stiffness = 220f),
                        ).endReason
                    }

                    AnimatableCommand.DecayPositive -> {
                        animatableResultState.value = animatable.animateDecay(
                            initialVelocity = AnimationVelocity(4.8f),
                            animationSpec = exponentialDecay(frictionMultiplier = 0.8f),
                        ).endReason
                    }

                    AnimatableCommand.DecayNegative -> {
                        animatableResultState.value = animatable.animateDecay(
                            initialVelocity = AnimationVelocity(-4.8f),
                            animationSpec = exponentialDecay(frictionMultiplier = 0.8f),
                        ).endReason
                    }

                    AnimatableCommand.SnapToHigh -> {
                        animatable.snapTo(1f)
                        animatableResultState.value = null
                    }

                    AnimatableCommand.SnapToLow -> {
                        animatable.snapTo(0f)
                        animatableResultState.value = null
                    }
                }
            }
        }
    }

    LazyColumn(
        items = listOf(fixture.sectionKey),
        key = { it },
        modifier = Modifier.fillMaxSize(),
    ) { section ->
        when (section) {
            "core" -> {
                val visibleState = checkNotNull(visibleState)
                val taskCompletedState = checkNotNull(taskCompletedState)
                val pulseState = checkNotNull(pulseState)
                ScenarioSection(
                kind = ScenarioKind.Core,
                title = stringResource(R.string.demo_animation_core_title),
                subtitle = stringResource(R.string.demo_animation_core_summary),
            ) {
                val scale = animateFloatAsState(
                    targetValue = if (pulseState.value) 1.08f else 0.92f,
                    animationSpec = spring(),
                )
                Text(
                    text = stringResource(
                        R.string.demo_animation_core_state,
                        visibleState.value,
                        pulseState.value,
                        taskCompletedState.value,
                    ),
                    modifier = Modifier.animationScenarioTarget(scenario, DemoAutomationRole.State),
                )
                Row(
                    spacing = 8.dp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .margin(bottom = 8.dp),
                ) {
                    Button(
                        text = stringResource(
                            if (visibleState.value) {
                                R.string.demo_animation_core_hide
                            } else {
                                R.string.demo_animation_core_show
                            },
                        ),
                        onClick = { visibleState.value = !visibleState.value },
                        modifier = Modifier
                            .weight(1f)
                            .testTag(DemoAnimationTestTags.ANIMATION_VISIBILITY_TOGGLE)
                            .animationScenarioTarget(scenario, DemoAutomationRole.PrimaryAction),
                    )
                    Button(
                        text = stringResource(
                            if (pulseState.value) {
                                R.string.demo_animation_core_scale_low
                            } else {
                                R.string.demo_animation_core_scale_high
                            },
                        ),
                        variant = ButtonVariant.Outlined,
                        onClick = { pulseState.value = !pulseState.value },
                        modifier = Modifier
                            .weight(1f)
                            .animationScenarioTarget(scenario, DemoAutomationRole.SecondaryAction),
                    )
                }
                Button(
                    text = stringResource(R.string.demo_animation_reset),
                    onClick = {
                        visibleState.value = true
                        pulseState.value = false
                        taskCompletedState.value = false
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .margin(bottom = 8.dp)
                        .animationScenarioTarget(scenario, DemoAutomationRole.Reset),
                )
                AnimatedVisibility(
                    visible = visibleState.value,
                    enter = fadeIn(
                        animationSpec = tween(520),
                        initialAlpha = 0.12f,
                    ) + slideInHorizontally(
                        from = SlideDirection.Start,
                        animationSpec = tween(620),
                        distanceFraction = 0.42f,
                    ) + scaleIn(
                        animationSpec = tween(620),
                        initialScale = 0.72f,
                        transformOrigin = TransformOrigin(0f, 1f),
                    ) + expandVertically(
                        animationSpec = tween(620),
                        initialScale = 0.12f,
                        alignment = BoxAlignment.BottomStart,
                    ),
                    exit = fadeOut(
                        animationSpec = tween(460),
                        targetAlpha = 0.08f,
                    ) + slideOutHorizontally(
                        towards = SlideDirection.End,
                        animationSpec = tween(560),
                        distanceFraction = 0.52f,
                    ) + scaleOut(
                        animationSpec = tween(560),
                        targetScale = 0.68f,
                        transformOrigin = TransformOrigin(1f, 0f),
                    ) + shrinkVertically(
                        animationSpec = tween(560),
                        targetScale = 0.08f,
                        alignment = BoxAlignment.TopEnd,
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag(DemoAnimationTestTags.ANIMATION_VISIBILITY_TARGET)
                        .animationScenarioTarget(scenario, DemoAutomationRole.Target),
                ) {
                    Surface(
                        variant = SurfaceVariant.Variant,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(128.dp)
                            .graphicsLayer(
                                scaleX = scale.value,
                                scaleY = scale.value,
                            )
                            .padding(12.dp),
                    ) {
                        Text(text = stringResource(R.string.demo_animation_core_surface))
                    }
                    AnimatedEnterExit(
                        enter = fadeIn(
                            animationSpec = tween(360),
                            initialAlpha = 0.05f,
                        ) + slideInVertically(
                            from = SlideDirection.Down,
                            animationSpec = tween(760),
                            distanceFraction = 1.35f,
                        ) + scaleIn(
                            animationSpec = tween(760),
                            initialScale = 0.55f,
                            transformOrigin = TransformOrigin(0.5f, 1f),
                        ),
                        exit = fadeOut(
                            animationSpec = tween(360),
                            targetAlpha = 0.05f,
                        ) + slideOutVertically(
                            towards = SlideDirection.Up,
                            animationSpec = tween(760),
                            distanceFraction = 1.2f,
                        ) + scaleOut(
                            animationSpec = tween(760),
                            targetScale = 0.55f,
                            transformOrigin = TransformOrigin(0.5f, 0f),
                        ),
                        modifier = Modifier
                            .margin(left = 140.dp, top = 66.dp)
                            .testTag(DemoAnimationTestTags.ANIMATION_VISIBILITY_CHILD),
                    ) {
                        Surface(
                            variant = SurfaceVariant.Default,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        ) {
                            Text(text = stringResource(R.string.demo_animation_core_child))
                        }
                    }
                }
                Text(
                    text = stringResource(R.string.demo_animation_core_footer),
                    color = TextDefaults.secondaryColor(),
                    modifier = Modifier
                        .margin(top = 6.dp)
                        .testTag(DemoAnimationTestTags.ANIMATION_VISIBILITY_FOOTER),
                )
                LazyColumn(
                    items = listOf(
                        DemoAnimationTask(
                            id = 1L,
                            title = stringResource(R.string.demo_animation_task_title),
                            completed = taskCompletedState.value,
                        ),
                    ),
                    key = DemoAnimationTask::id,
                    contentType = { "task" },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(300.dp),
                ) { task ->
                    Surface(
                        variant = SurfaceVariant.Variant,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(
                            spacing = 8.dp,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp),
                        ) {
                            Text(
                                text = task.title,
                                style = TextDefaults.titleMediumStyle(),
                            )
                            AnimatedVisibility(
                                visible = task.completed,
                                modifier = Modifier.testTag(DemoAnimationTestTags.ANIMATION_TASK_STATUS),
                            ) {
                                Text(text = stringResource(R.string.demo_animation_task_completed))
                            }
                            Button(
                                text = if (task.completed) {
                                    stringResource(R.string.demo_animation_task_reopen, task.title)
                                } else {
                                    stringResource(R.string.demo_animation_task_complete, task.title)
                                },
                                onClick = {
                                    taskCompletedState.value = !taskCompletedState.value
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag(DemoAnimationTestTags.ANIMATION_TASK_TOGGLE),
                            )
                            Row(
                                spacing = 8.dp,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag(DemoAnimationTestTags.ANIMATION_TASK_ACTIONS),
                            ) {
                                Button(
                                    text = stringResource(R.string.demo_animation_task_details, task.title),
                                    variant = ButtonVariant.Outlined,
                                    onClick = {},
                                    modifier = Modifier.weight(1f),
                                )
                                Button(
                                    text = stringResource(R.string.demo_animation_task_delete, task.title),
                                    variant = ButtonVariant.Outlined,
                                    onClick = {},
                                    modifier = Modifier.weight(1f),
                                )
                            }
                        }
                    }
                }
                }
            }

            "transition" -> {
                val contentState = checkNotNull(contentState)
                val crossfadeState = checkNotNull(crossfadeState)
                ScenarioSection(
                kind = ScenarioKind.Visual,
                title = stringResource(R.string.demo_animation_content_title),
                subtitle = stringResource(R.string.demo_animation_content_summary),
            ) {
                Text(
                    text = stringResource(
                        R.string.demo_animation_content_state,
                        contentState.value,
                        crossfadeState.value,
                    ),
                    modifier = Modifier.animationScenarioTarget(scenario, DemoAutomationRole.State),
                )
                Row(
                    spacing = 8.dp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .margin(bottom = 8.dp),
                ) {
                    Button(
                        text = stringResource(
                            if (contentState.value) {
                                R.string.demo_animation_content_to_primary
                            } else {
                                R.string.demo_animation_content_to_alternative
                            },
                        ),
                        onClick = { contentState.value = !contentState.value },
                        modifier = Modifier
                            .weight(1f)
                            .testTag(DemoAnimationTestTags.ANIMATION_CONTENT_TOGGLE)
                            .animationScenarioTarget(scenario, DemoAutomationRole.PrimaryAction),
                    )
                    Button(
                        text = stringResource(
                            if (crossfadeState.value) {
                                R.string.demo_animation_crossfade_to_primary
                            } else {
                                R.string.demo_animation_crossfade_to_alternative
                            },
                        ),
                        variant = ButtonVariant.Outlined,
                        onClick = { crossfadeState.value = !crossfadeState.value },
                        modifier = Modifier
                            .weight(1f)
                            .testTag(DemoAnimationTestTags.ANIMATION_CROSSFADE_TOGGLE)
                            .animationScenarioTarget(scenario, DemoAutomationRole.SecondaryAction),
                    )
                }
                Button(
                    text = stringResource(R.string.demo_animation_reset),
                    onClick = {
                        contentState.value = false
                        crossfadeState.value = false
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .margin(bottom = 8.dp)
                        .animationScenarioTarget(scenario, DemoAutomationRole.Reset),
                )
                AnimatedContent(
                    targetState = contentState.value,
                    contentKey = { it },
                    transitionSpec = {
                        val forward = targetState && !initialState
                        val incomingEdge = if (forward) {
                            ContentSlideDirection.End
                        } else {
                            ContentSlideDirection.Start
                        }
                        val outgoingEdge = if (forward) {
                            ContentSlideDirection.Start
                        } else {
                            ContentSlideDirection.End
                        }
                        ContentTransform(
                            targetContentEnter = fadeIn(
                                animationSpec = tween(180),
                                initialAlpha = 0.18f,
                            ) + slideIntoContainer(
                                from = incomingEdge,
                                animationSpec = tween(280),
                                distanceFraction = 0.42f,
                            ) + scaleIn(
                                initialScale = 0.94f,
                                transformOrigin = TransformOrigin(0.5f, 0f),
                                animationSpec = tween(280),
                            ),
                            initialContentExit = fadeOut(
                                animationSpec = tween(160),
                                targetAlpha = 0.1f,
                            ) + slideOutOfContainer(
                                towards = outgoingEdge,
                                animationSpec = tween(240),
                                distanceFraction = 0.24f,
                            ),
                            sizeTransform = SizeTransform(
                                animationSpec = tween(300),
                                clip = true,
                            ),
                        )
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .margin(bottom = 10.dp)
                        .animationScenarioTarget(scenario, DemoAutomationRole.Target),
                ) { alt ->
                    Surface(
                        variant = if (alt) SurfaceVariant.Default else SurfaceVariant.Variant,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(if (alt) 132.dp else 84.dp)
                            .padding(12.dp),
                    ) {
                        Row(modifier = Modifier.fillMaxSize()) {
                            Text(
                                text = stringResource(
                                    if (alt) {
                                        R.string.demo_animation_content_alternative
                                    } else {
                                        R.string.demo_animation_content_primary
                                    },
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag(DemoAnimationTestTags.ANIMATION_CONTENT_LABEL),
                            )
                            Button(
                                text = stringResource(
                                    if (alt) {
                                        R.string.demo_animation_content_alternative_action
                                    } else {
                                        R.string.demo_animation_content_primary_action
                                    },
                                ),
                                variant = ButtonVariant.Outlined,
                                onClick = {},
                                modifier = Modifier.testTag(
                                    if (alt) {
                                        DemoAnimationTestTags.ANIMATION_CONTENT_ALTERNATIVE_ITEM_ACTION
                                    } else {
                                        DemoAnimationTestTags.ANIMATION_CONTENT_PRIMARY_ITEM_ACTION
                                    },
                                ),
                            )
                        }
                    }
                }
                Crossfade(
                    targetState = crossfadeState.value,
                    animationSpec = tween(300),
                    modifier = Modifier.fillMaxWidth(),
                ) { alt ->
                    Surface(
                        variant = SurfaceVariant.Variant,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                    ) {
                        Text(
                            text = stringResource(
                                if (alt) {
                                    R.string.demo_animation_crossfade_alternative
                                } else {
                                    R.string.demo_animation_crossfade_primary
                                },
                            ),
                            modifier = Modifier.testTag(DemoAnimationTestTags.ANIMATION_CROSSFADE_LABEL),
                        )
                    }
                }
                }
            }

            "list" -> {
                val listItemsState = checkNotNull(listItemsState)
                val listSeedState = checkNotNull(listSeedState)
                ScenarioSection(
                kind = ScenarioKind.Stress,
                title = stringResource(R.string.demo_animation_list_title),
                subtitle = stringResource(R.string.demo_animation_list_summary),
            ) {
                Text(
                    text = stringResource(
                        R.string.demo_animation_list_state,
                        listSeedState.value,
                        animationListItemLabel(listItemsState.value.firstOrNull()),
                        listItemsState.value.size,
                    ),
                    modifier = Modifier.animationScenarioTarget(scenario, DemoAutomationRole.State),
                )
                Row(
                    spacing = 8.dp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .margin(bottom = 8.dp),
                ) {
                    Button(
                        text = stringResource(R.string.demo_animation_list_insert),
                        onClick = {
                            val nextSeed = listSeedState.value + 1
                            listSeedState.value = nextSeed
                            listItemsState.value = listOf(AnimationListItem.New(nextSeed)) + listItemsState.value
                        },
                        modifier = Modifier
                            .weight(1f)
                            .testTag(DemoAnimationTestTags.ANIMATION_LIST_ADD)
                            .animationScenarioTarget(scenario, DemoAutomationRole.PrimaryAction),
                    )
                    Button(
                        text = stringResource(R.string.demo_animation_list_rotate),
                        variant = ButtonVariant.Outlined,
                        onClick = {
                            val current = listItemsState.value
                            if (current.size > 1) {
                                listItemsState.value = current.drop(1) + current.first()
                            }
                        },
                        modifier = Modifier
                            .weight(1f)
                            .testTag(DemoAnimationTestTags.ANIMATION_LIST_REORDER)
                            .animationScenarioTarget(scenario, DemoAutomationRole.SecondaryAction),
                    )
                }
                Button(
                    text = stringResource(R.string.demo_animation_reset),
                    onClick = {
                        listSeedState.value = 0
                        listItemsState.value = initialAnimationListItems()
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .margin(bottom = 8.dp)
                        .animationScenarioTarget(scenario, DemoAutomationRole.Reset),
                )
                LazyColumn(
                    items = listItemsState.value,
                    key = AnimationListItem::stableKey,
                    spacing = 8.dp,
                    motionPolicy = CollectionMotionPolicy(
                        animateInsert = true,
                        animateRemove = true,
                        animateMove = true,
                        animateChange = true,
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(220.dp)
                        .animationScenarioTarget(scenario, DemoAutomationRole.Target),
                ) { item ->
                    Surface(
                        variant = SurfaceVariant.Variant,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(10.dp),
                    ) {
                        Text(
                            text = animationListItemLabel(item),
                            style = UiTextStyle(fontSizeSp = 14.sp),
                            modifier = if (item == listItemsState.value.firstOrNull()) {
                                Modifier.testTag(DemoAnimationTestTags.ANIMATION_LIST_FIRST)
                            } else {
                                Modifier
                            },
                        )
                    }
                }
                Text(
                    text = stringResource(
                        R.string.demo_animation_list_first,
                        animationListItemLabel(listItemsState.value.firstOrNull()),
                    ),
                    color = TextDefaults.secondaryColor(),
                    modifier = Modifier.margin(top = 8.dp),
                )
                }
            }

            "specs" -> {
                val specKindState = checkNotNull(specKindState)
                val specTargetState = checkNotNull(specTargetState)
                val easingLinearState = checkNotNull(easingLinearState)
                val repeatModeReverseState = checkNotNull(repeatModeReverseState)
                val vectorTargetState = checkNotNull(vectorTargetState)
                ScenarioSection(
                kind = ScenarioKind.Core,
                title = stringResource(R.string.demo_animation_specs_title),
                subtitle = stringResource(R.string.demo_animation_specs_summary),
            ) {
                val easing = if (easingLinearState.value) EasingDefaults.Linear else EasingDefaults.FastOutSlowIn
                val repeatMode = if (repeatModeReverseState.value) RepeatMode.Reverse else RepeatMode.Restart
                val typedSpec = when (specKindState.value) {
                    AnimationSpecKind.Tween -> tween(
                        durationMillis = 420,
                        easing = easing,
                    )

                    AnimationSpecKind.Spring -> spring(
                        dampingRatio = 0.78f,
                        stiffness = 260f,
                    )

                    AnimationSpecKind.Keyframes -> keyframes(
                        durationMillis = 460,
                        keyframe(0, 0f),
                        keyframe(150, 0.24f),
                        keyframe(320, 0.76f),
                        keyframe(460, 1f),
                    )

                    AnimationSpecKind.Snap -> snap()

                    AnimationSpecKind.Repeatable -> repeatable(
                        iterations = 2,
                        animation = tween(
                            durationMillis = 200,
                            easing = easing,
                        ),
                        repeatMode = repeatMode,
                    )
                }
                val typedTarget = specTargetState.value
                val floatValueState = animateFloatAsState(
                    targetValue = if (typedTarget) 1f else 0f,
                    animationSpec = typedSpec,
                )
                val intValueState = animateIntAsState(
                    targetValue = if (typedTarget) 96 else 18,
                    animationSpec = typedSpec,
                )
                val colorValueState = animateColorAsState(
                    targetValue = if (typedTarget) 0xFF1B5E20.toInt() else 0xFFBF360C.toInt(),
                    animationSpec = typedSpec,
                )
                val dpValueState = animateDpAsState(
                    targetValue = if (typedTarget) 24.dp else 8.dp,
                    animationSpec = typedSpec,
                )
                val vectorValueState = animateValueAsState(
                    targetValue = if (vectorTargetState.value) {
                        DemoVector2(x = 1f, y = 28f)
                    } else {
                        DemoVector2(x = 0f, y = 8f)
                    },
                    converter = DemoVector2Converter,
                    animationSpec = tween(
                        durationMillis = 360,
                        easing = easing,
                    ),
                )
                Text(
                    text = stringResource(
                        R.string.demo_animation_specs_state,
                        specKindState.value.name,
                        specTargetState.value,
                        easingLinearState.value,
                        repeatModeReverseState.value,
                        vectorTargetState.value,
                    ),
                    modifier = Modifier.animationScenarioTarget(scenario, DemoAutomationRole.State),
                )
                Column(
                    spacing = 8.dp,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        spacing = 8.dp,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Button(
                            text = stringResource(
                                R.string.demo_animation_specs_kind,
                                stringResource(specKindState.value.labelResource),
                            ),
                            onClick = {
                                specKindState.value = nextAnimationSpecKind(specKindState.value)
                            },
                            modifier = Modifier
                                .weight(1f)
                                .testTag(DemoAnimationTestTags.ANIMATION_SPEC_KIND_TOGGLE)
                                .animationScenarioTarget(
                                    scenario,
                                    DemoAutomationRole.SecondaryAction,
                                ),
                        )
                        Button(
                            text = stringResource(
                                if (specTargetState.value) {
                                    R.string.demo_animation_specs_target_end
                                } else {
                                    R.string.demo_animation_specs_target_start
                                },
                            ),
                            variant = ButtonVariant.Outlined,
                            onClick = { specTargetState.value = !specTargetState.value },
                            modifier = Modifier
                                .weight(1f)
                                .testTag(DemoAnimationTestTags.ANIMATION_SPEC_TARGET_TOGGLE)
                                .animationScenarioTarget(
                                    scenario,
                                    DemoAutomationRole.PrimaryAction,
                                ),
                        )
                    }
                    Row(
                        spacing = 8.dp,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Button(
                            text = stringResource(
                                if (easingLinearState.value) {
                                    R.string.demo_animation_specs_easing_linear
                                } else {
                                    R.string.demo_animation_specs_easing_fast_out_slow_in
                                },
                            ),
                            variant = ButtonVariant.Outlined,
                            onClick = { easingLinearState.value = !easingLinearState.value },
                            modifier = Modifier
                                .weight(1f)
                                .testTag(DemoAnimationTestTags.ANIMATION_SPEC_EASING_TOGGLE),
                        )
                        Button(
                            text = stringResource(
                                if (repeatModeReverseState.value) {
                                    R.string.demo_animation_specs_repeat_reverse
                                } else {
                                    R.string.demo_animation_specs_repeat_restart
                                },
                            ),
                            variant = ButtonVariant.Outlined,
                            onClick = { repeatModeReverseState.value = !repeatModeReverseState.value },
                            modifier = Modifier
                                .weight(1f)
                                .testTag(DemoAnimationTestTags.ANIMATION_SPEC_REPEAT_MODE_TOGGLE),
                        )
                    }
                    Button(
                        text = stringResource(R.string.demo_animation_reset),
                        onClick = {
                            specKindState.value = AnimationSpecKind.Tween
                            specTargetState.value = false
                            easingLinearState.value = false
                            repeatModeReverseState.value = false
                            vectorTargetState.value = false
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .animationScenarioTarget(scenario, DemoAutomationRole.Reset),
                    )
                    Surface(
                        variant = SurfaceVariant.Variant,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp)
                            .animationScenarioTarget(scenario, DemoAutomationRole.Target),
                    ) {
                        Column(
                            spacing = 4.dp,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text(
                                text = stringResource(
                                    R.string.demo_animation_specs_float,
                                    floatValueState.value.format2(),
                                ),
                                modifier = Modifier.testTag(DemoAnimationTestTags.ANIMATION_SPEC_FLOAT_VALUE),
                            )
                            Text(
                                text = stringResource(
                                    R.string.demo_animation_specs_int,
                                    intValueState.value,
                                ),
                                modifier = Modifier.testTag(DemoAnimationTestTags.ANIMATION_SPEC_INT_VALUE),
                            )
                            Text(
                                text = stringResource(
                                    R.string.demo_animation_specs_dp,
                                    dpValueState.value.toString(),
                                ),
                                modifier = Modifier.testTag(DemoAnimationTestTags.ANIMATION_SPEC_DP_VALUE),
                            )
                            Text(
                                text = stringResource(
                                    R.string.demo_animation_specs_color,
                                    colorValueState.value.toUInt().toString(16).uppercase(),
                                ),
                                color = colorValueState.value,
                                modifier = Modifier.testTag(DemoAnimationTestTags.ANIMATION_SPEC_COLOR_VALUE),
                            )
                        }
                    }
                    Row(
                        spacing = 8.dp,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Button(
                            text = stringResource(
                                if (vectorTargetState.value) {
                                    R.string.demo_animation_specs_vector_reset
                                } else {
                                    R.string.demo_animation_specs_vector_target
                                },
                            ),
                            onClick = { vectorTargetState.value = !vectorTargetState.value },
                            modifier = Modifier
                                .weight(1f)
                                .testTag(DemoAnimationTestTags.ANIMATION_SPEC_VECTOR_TOGGLE),
                        )
                        Text(
                            text = stringResource(
                                R.string.demo_animation_specs_vector_value,
                                vectorValueState.value.x.format2(),
                                vectorValueState.value.y.format2(),
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .testTag(DemoAnimationTestTags.ANIMATION_SPEC_VECTOR_VALUE),
                        )
                    }
                }
                }
            }

            "transition_matrix" -> {
                val seekableTransitionState = checkNotNull(seekableTransitionState)
                val seekableCommandState = checkNotNull(seekableCommandState)
                val seekableCommandNonceState = checkNotNull(seekableCommandNonceState)
                val mutableVisibilityState = checkNotNull(mutableVisibilityState)
                val rowAxisVisibleState = checkNotNull(rowAxisVisibleState)
                val columnAxisVisibleState = checkNotNull(columnAxisVisibleState)
                ScenarioSection(
                kind = ScenarioKind.Visual,
                title = stringResource(R.string.demo_animation_transition_title),
                subtitle = stringResource(R.string.demo_animation_transition_summary),
            ) {
                val transition = rememberTransition(
                    transitionState = seekableTransitionState,
                    label = DEMO_SEEKABLE_TRANSITION_LABEL,
                )
                val transitionPositionState = transition.animateValue(
                    converter = DemoVector2Converter,
                    transitionSpec = {
                        if (isTransitioningTo(false, true)) {
                            tween(720, easing = EasingDefaults.FastOutSlowIn)
                        } else {
                            tween(520, easing = EasingDefaults.LinearOutSlowIn)
                        }
                    },
                    targetValueByState = { toggled ->
                        if (toggled) DemoVector2(92f, 30f) else DemoVector2(0f, 0f)
                    },
                )
                val transitionAlphaState = transition.animateFloat(
                    transitionSpec = { tween(180) },
                ) { toggled ->
                    if (toggled) 1f else 0.35f
                }
                val transitionIntState = transition.animateInt(
                    transitionSpec = {
                        if (isTransitioningTo(false, true)) tween(420) else tween(260)
                    },
                ) { toggled ->
                    if (toggled) 9 else 2
                }
                val transitionDpState = transition.animateDp(
                    transitionSpec = { tween(600) },
                ) { toggled ->
                    if (toggled) 14.dp else 4.dp
                }
                val transitionColorState = transition.animateColor(
                    transitionSpec = { tween(720) },
                ) { toggled ->
                    if (toggled) 0xFF2E7D32.toInt() else 0xFFAD1457.toInt()
                }
                LaunchedEffect(
                    seekableCommandState.value,
                    seekableCommandNonceState.value,
                    seekableTransitionState,
                ) {
                    when (val command = seekableCommandState.value) {
                        SeekableDemoCommand.None -> Unit
                        is SeekableDemoCommand.Seek -> seekableTransitionState.seekTo(
                            fraction = command.fraction,
                            targetState = command.target,
                        )
                        is SeekableDemoCommand.Animate -> {
                            seekableTransitionState.animateTo(command.target)
                        }
                        is SeekableDemoCommand.Snap -> seekableTransitionState.snapTo(command.target)
                    }
                }
                val transitionMode = when {
                    seekableTransitionState.isAnimating -> {
                        stringResource(R.string.demo_animation_transition_mode_animating)
                    }
                    seekableTransitionState.isSeeking -> {
                        stringResource(R.string.demo_animation_transition_mode_seeking)
                    }
                    else -> stringResource(R.string.demo_animation_transition_mode_idle)
                }
                Text(
                    text = stringResource(
                        R.string.demo_animation_transition_state,
                        seekableTransitionState.currentState,
                        seekableTransitionState.targetState,
                        seekableTransitionState.fraction.format2(),
                        transitionMode,
                        "${transition.segment.initialState} → ${transition.segment.targetState}",
                    ),
                    modifier = Modifier
                        .testTag(DemoAnimationTestTags.ANIMATION_TRANSITION_SEEK_STATUS)
                        .animationScenarioTarget(scenario, DemoAutomationRole.State),
                )
                Row(
                    spacing = 8.dp,
                    modifier = Modifier.fillMaxWidth().margin(bottom = 8.dp),
                ) {
                    Button(
                        text = stringResource(
                            if (seekableTransitionState.fraction < 0.55f) {
                                R.string.demo_animation_transition_seek_late
                            } else {
                                R.string.demo_animation_transition_seek_early
                            },
                        ),
                        onClick = {
                            val target = if (seekableTransitionState.isSeeking) {
                                seekableTransitionState.targetState
                            } else {
                                !seekableTransitionState.currentState
                            }
                            val fraction = if (seekableTransitionState.fraction < 0.55f) {
                                0.70f
                            } else {
                                0.35f
                            }
                            seekableCommandState.value = SeekableDemoCommand.Seek(fraction, target)
                            seekableCommandNonceState.value += 1
                        },
                        modifier = Modifier
                            .weight(1f)
                            .testTag(DemoAnimationTestTags.ANIMATION_TRANSITION_TOGGLE)
                            .animationScenarioTarget(scenario, DemoAutomationRole.PrimaryAction),
                    )
                    Button(
                        text = stringResource(R.string.demo_animation_transition_animate),
                        variant = ButtonVariant.Outlined,
                        onClick = {
                            val target = if (seekableTransitionState.isSeeking) {
                                seekableTransitionState.targetState
                            } else {
                                !seekableTransitionState.currentState
                            }
                            seekableCommandState.value = SeekableDemoCommand.Animate(target)
                            seekableCommandNonceState.value += 1
                        },
                        modifier = Modifier
                            .weight(1f)
                            .animationScenarioTarget(scenario, DemoAutomationRole.SecondaryAction),
                    )
                }
                Surface(
                    variant = SurfaceVariant.Variant,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp)
                        .animationScenarioTarget(scenario, DemoAutomationRole.Target),
                ) {
                    Column(
                        spacing = 4.dp,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Surface(
                            variant = SurfaceVariant.Default,
                            modifier = Modifier
                                .graphicsLayer(
                                    translationX = transitionPositionState.value.x,
                                    translationY = transitionPositionState.value.y,
                                    alpha = transitionAlphaState.value,
                                )
                                .padding(horizontal = 12.dp, vertical = 8.dp)
                                .testTag(DemoAnimationTestTags.ANIMATION_TRANSITION_POSITION),
                        ) {
                            Text(
                                text = stringResource(
                                    R.string.demo_animation_transition_position,
                                    transitionPositionState.value.x.format2(),
                                    transitionPositionState.value.y.format2(),
                                ),
                            )
                        }
                        Text(
                            text = stringResource(
                                R.string.demo_animation_transition_alpha,
                                transitionAlphaState.value.format2(),
                            ),
                            modifier = Modifier.testTag(DemoAnimationTestTags.ANIMATION_TRANSITION_ALPHA),
                        )
                        Text(
                            text = stringResource(
                                R.string.demo_animation_transition_int,
                                transitionIntState.value,
                            ),
                            modifier = Modifier.testTag(DemoAnimationTestTags.ANIMATION_TRANSITION_INT),
                        )
                        Text(
                            text = stringResource(
                                R.string.demo_animation_transition_dp,
                                transitionDpState.value.toString(),
                            ),
                            modifier = Modifier.testTag(DemoAnimationTestTags.ANIMATION_TRANSITION_DP),
                        )
                        Text(
                            text = stringResource(
                                R.string.demo_animation_transition_color,
                                transitionColorState.value.toUInt().toString(16).uppercase(),
                            ),
                            color = transitionColorState.value,
                            modifier = Modifier.testTag(DemoAnimationTestTags.ANIMATION_TRANSITION_COLOR),
                        )
                    }
                }
                Button(
                    text = stringResource(R.string.demo_animation_reset),
                    onClick = {
                        seekableCommandState.value = SeekableDemoCommand.Snap(false)
                        seekableCommandNonceState.value += 1
                        mutableVisibilityState.targetState = false
                        rowAxisVisibleState.value = false
                        columnAxisVisibleState.value = false
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .margin(top = 10.dp)
                        .animationScenarioTarget(scenario, DemoAutomationRole.Reset),
                )
                Button(
                    text = stringResource(
                        if (mutableVisibilityState.targetState) {
                            R.string.demo_animation_visibility_target_false
                        } else {
                            R.string.demo_animation_visibility_target_true
                        },
                    ),
                    onClick = {
                        mutableVisibilityState.targetState = !mutableVisibilityState.targetState
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .margin(top = 10.dp, bottom = 8.dp)
                        .testTag(DemoAnimationTestTags.ANIMATION_VISIBILITY_STATE_TOGGLE),
                )
                Text(
                    text = stringResource(
                        R.string.demo_animation_visibility_status,
                        mutableVisibilityState.currentState,
                        mutableVisibilityState.targetState,
                        mutableVisibilityState.isIdle,
                    ),
                    modifier = Modifier
                        .margin(bottom = 8.dp)
                        .testTag(DemoAnimationTestTags.ANIMATION_VISIBILITY_STATE_STATUS),
                )
                AnimatedVisibility(
                    visibleState = mutableVisibilityState,
                    enter = fadeIn(tween(220)) + expandIn(tween(260)),
                    exit = shrinkOut(tween(220)) + fadeOut(tween(180)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag(DemoAnimationTestTags.ANIMATION_VISIBILITY_STATE_TARGET),
                ) {
                    Surface(
                        variant = SurfaceVariant.Variant,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(10.dp),
                    ) {
                        Text(text = stringResource(R.string.demo_animation_visibility_content))
                    }
                }
                Row(
                    spacing = 8.dp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .margin(top = 10.dp),
                ) {
                    Button(
                        text = stringResource(
                            if (rowAxisVisibleState.value) {
                                R.string.demo_animation_row_hide
                            } else {
                                R.string.demo_animation_row_show
                            },
                        ),
                        variant = ButtonVariant.Outlined,
                        onClick = { rowAxisVisibleState.value = !rowAxisVisibleState.value },
                        modifier = Modifier
                            .weight(1f)
                            .testTag(DemoAnimationTestTags.ANIMATION_ROW_AXIS_TOGGLE),
                    )
                    AnimatedVisibility(
                        visible = rowAxisVisibleState.value,
                        enter = fadeIn(tween(180)) + expandHorizontally(tween(260)),
                        exit = shrinkHorizontally(tween(240)) + fadeOut(tween(160)),
                        modifier = Modifier
                            .weight(1f)
                            .testTag(DemoAnimationTestTags.ANIMATION_ROW_AXIS_TARGET),
                    ) {
                        Surface(
                            variant = SurfaceVariant.Variant,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(8.dp),
                        ) {
                            Text(text = stringResource(R.string.demo_animation_row_content))
                        }
                    }
                }
                Column(
                    spacing = 8.dp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .margin(top = 10.dp),
                ) {
                    Button(
                        text = stringResource(
                            if (columnAxisVisibleState.value) {
                                R.string.demo_animation_column_hide
                            } else {
                                R.string.demo_animation_column_show
                            },
                        ),
                        variant = ButtonVariant.Outlined,
                        onClick = { columnAxisVisibleState.value = !columnAxisVisibleState.value },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag(DemoAnimationTestTags.ANIMATION_COLUMN_AXIS_TOGGLE),
                    )
                    AnimatedVisibility(
                        visible = columnAxisVisibleState.value,
                        enter = fadeIn(tween(180)) + expandVertically(tween(260)),
                        exit = shrinkVertically(tween(240)) + fadeOut(tween(160)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag(DemoAnimationTestTags.ANIMATION_COLUMN_AXIS_TARGET),
                    ) {
                        Surface(
                            variant = SurfaceVariant.Variant,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(8.dp),
                        ) {
                            Text(text = stringResource(R.string.demo_animation_column_content))
                        }
                    }
                }
                }
            }

            "infinite_animatable" -> {
                val infinitePulseState = checkNotNull(infinitePulseState)
                val infiniteReverseState = checkNotNull(infiniteReverseState)
                val animatableCommandState = checkNotNull(animatableCommandState)
                val animatableCommandNonceState = checkNotNull(animatableCommandNonceState)
                val animatableResultState = checkNotNull(animatableResultState)
                val animatable = checkNotNull(animatable)
                ScenarioSection(
                kind = ScenarioKind.Stress,
                title = stringResource(R.string.demo_animation_infinite_title),
                subtitle = stringResource(R.string.demo_animation_infinite_summary),
            ) {
                val infiniteTransition = rememberInfiniteTransition(label = DEMO_INFINITE_TRANSITION_LABEL)
                val infiniteScaleState = infiniteTransition.animateFloat(
                    initialValue = if (infinitePulseState.value) 0.86f else 1f,
                    targetValue = if (infinitePulseState.value) 1.14f else 1f,
                    animationSpec = infiniteRepeatable(
                        animation = tween(
                            durationMillis = 520,
                            easing = EasingDefaults.LinearOutSlowIn,
                        ),
                        repeatMode = if (infiniteReverseState.value) {
                            RepeatMode.Reverse
                        } else {
                            RepeatMode.Restart
                        },
                    ),
                )
                Text(
                    text = stringResource(
                        R.string.demo_animation_infinite_state,
                        infinitePulseState.value,
                        infiniteReverseState.value,
                    ),
                    modifier = Modifier.animationScenarioTarget(scenario, DemoAutomationRole.State),
                )
                Row(
                    spacing = 8.dp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .margin(bottom = 8.dp),
                ) {
                    Button(
                        text = stringResource(
                            if (infinitePulseState.value) {
                                R.string.demo_animation_infinite_disable
                            } else {
                                R.string.demo_animation_infinite_enable
                            },
                        ),
                        onClick = { infinitePulseState.value = !infinitePulseState.value },
                        modifier = Modifier
                            .weight(1f)
                            .testTag(DemoAnimationTestTags.ANIMATION_INFINITE_RUN_TOGGLE)
                            .animationScenarioTarget(scenario, DemoAutomationRole.PrimaryAction),
                    )
                    Button(
                        text = stringResource(
                            if (infiniteReverseState.value) {
                                R.string.demo_animation_infinite_repeat_reverse
                            } else {
                                R.string.demo_animation_infinite_repeat_restart
                            },
                        ),
                        variant = ButtonVariant.Outlined,
                        onClick = { infiniteReverseState.value = !infiniteReverseState.value },
                        modifier = Modifier
                            .weight(1f)
                            .testTag(DemoAnimationTestTags.ANIMATION_INFINITE_REPEAT_MODE),
                    )
                }
                Button(
                    text = stringResource(R.string.demo_animation_reset),
                    onClick = {
                        infinitePulseState.value = false
                        infiniteReverseState.value = false
                        animatableCommandState.value = AnimatableCommand.SnapToLow
                        animatableCommandNonceState.value += 1
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .margin(bottom = 8.dp)
                        .animationScenarioTarget(scenario, DemoAutomationRole.Reset),
                )
                Surface(
                    variant = SurfaceVariant.Variant,
                    modifier = Modifier
                        .fillMaxWidth()
                        .graphicsLayer(
                            scaleX = infiniteScaleState.value,
                            scaleY = infiniteScaleState.value,
                        )
                        .padding(12.dp)
                        .animationScenarioTarget(scenario, DemoAutomationRole.Target),
                ) {
                    Text(
                        text = stringResource(
                            R.string.demo_animation_infinite_scale,
                            infiniteScaleState.value.format2(),
                        ),
                        modifier = Modifier.testTag(DemoAnimationTestTags.ANIMATION_INFINITE_VALUE),
                    )
                }
                Text(
                    text = stringResource(R.string.demo_animation_animatable_panel),
                    style = UiTextStyle(fontSizeSp = 15.sp),
                    modifier = Modifier.margin(top = 10.dp, bottom = 6.dp),
                )
                Row(
                    spacing = 8.dp,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Button(
                        text = stringResource(R.string.demo_animation_animatable_to_high),
                        onClick = {
                            animatableCommandState.value = AnimatableCommand.AnimateToHigh
                            animatableCommandNonceState.value = animatableCommandNonceState.value + 1
                        },
                        modifier = Modifier
                            .weight(1f)
                            .testTag(DemoAnimationTestTags.ANIMATION_ANIMATABLE_TO_HIGH),
                    )
                    Button(
                        text = stringResource(R.string.demo_animation_animatable_to_low),
                        variant = ButtonVariant.Outlined,
                        onClick = {
                            animatableCommandState.value = AnimatableCommand.AnimateToLow
                            animatableCommandNonceState.value = animatableCommandNonceState.value + 1
                        },
                        modifier = Modifier
                            .weight(1f)
                            .testTag(DemoAnimationTestTags.ANIMATION_ANIMATABLE_TO_LOW),
                    )
                }
                Row(
                    spacing = 8.dp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .margin(top = 8.dp),
                ) {
                    Button(
                        text = stringResource(R.string.demo_animation_animatable_decay_positive),
                        variant = ButtonVariant.Outlined,
                        onClick = {
                            animatableCommandState.value = AnimatableCommand.DecayPositive
                            animatableCommandNonceState.value += 1
                        },
                        modifier = Modifier
                            .weight(1f)
                            .testTag(DemoAnimationTestTags.ANIMATION_ANIMATABLE_DECAY_POSITIVE),
                    )
                    Button(
                        text = stringResource(R.string.demo_animation_animatable_decay_negative),
                        variant = ButtonVariant.Outlined,
                        onClick = {
                            animatableCommandState.value = AnimatableCommand.DecayNegative
                            animatableCommandNonceState.value += 1
                        },
                        modifier = Modifier
                            .weight(1f)
                            .testTag(DemoAnimationTestTags.ANIMATION_ANIMATABLE_DECAY_NEGATIVE),
                    )
                }
                Row(
                    spacing = 8.dp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .margin(top = 8.dp),
                ) {
                    Button(
                        text = stringResource(R.string.demo_animation_animatable_snap_high),
                        variant = ButtonVariant.Outlined,
                        onClick = {
                            animatableCommandState.value = AnimatableCommand.SnapToHigh
                            animatableCommandNonceState.value = animatableCommandNonceState.value + 1
                        },
                        modifier = Modifier
                            .weight(1f)
                            .testTag(DemoAnimationTestTags.ANIMATION_ANIMATABLE_SNAP_HIGH)
                            .animationScenarioTarget(scenario, DemoAutomationRole.SecondaryAction),
                    )
                    Button(
                        text = stringResource(R.string.demo_animation_animatable_snap_low),
                        variant = ButtonVariant.Outlined,
                        onClick = {
                            animatableCommandState.value = AnimatableCommand.SnapToLow
                            animatableCommandNonceState.value = animatableCommandNonceState.value + 1
                        },
                        modifier = Modifier
                            .weight(1f)
                            .testTag(DemoAnimationTestTags.ANIMATION_ANIMATABLE_SNAP_LOW),
                    )
                }
                Button(
                    text = stringResource(R.string.demo_animation_animatable_stop),
                    variant = ButtonVariant.Outlined,
                    onClick = {
                        animatableCommandState.value = AnimatableCommand.Stop
                        animatableCommandNonceState.value = animatableCommandNonceState.value + 1
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .margin(top = 8.dp)
                        .testTag(DemoAnimationTestTags.ANIMATION_ANIMATABLE_STOP),
                )
                Surface(
                    variant = SurfaceVariant.Variant,
                    modifier = Modifier
                        .fillMaxWidth()
                        .margin(top = 8.dp)
                        .padding(10.dp),
                ) {
                    Text(
                        text = stringResource(
                            R.string.demo_animation_animatable_state,
                            animatable.asState.value.format2(),
                            animatable.velocity.valuePerSecond.format2(),
                            animatable.isRunning,
                            when (animatableResultState.value) {
                                AnimationEndReason.Finished -> stringResource(
                                    R.string.demo_animation_animatable_result_finished,
                                )
                                AnimationEndReason.BoundReached -> stringResource(
                                    R.string.demo_animation_animatable_result_bound,
                                )
                                AnimationEndReason.DurationLimitReached -> stringResource(
                                    R.string.demo_animation_animatable_result_guard,
                                )
                                null -> stringResource(R.string.demo_animation_animatable_result_none)
                            },
                        ),
                        modifier = Modifier.testTag(DemoAnimationTestTags.ANIMATION_ANIMATABLE_VALUE),
                    )
                }
                }
            }

            else -> error("Unsupported animation section: $section")
        }
    }
}

private fun UiTreeBuilder.AnimationContentSizePage(scenario: DemoScenarioSpec?) {
    val expandedState = remember { mutableStateOf(false) }
    val wide = isShortWideWindow()
    val controls: UiTreeBuilder.() -> Unit = {
        Text(
            text = stringResource(
                scenario?.titleRes ?: R.string.demo_scenario_animation_content_size_title,
            ),
            style = Theme.typography.titleLarge,
        )
        Text(
            text = stringResource(
                scenario?.summaryRes ?: R.string.demo_scenario_animation_content_size_summary,
            ),
            color = TextDefaults.secondaryColor(),
        )
        Text(
            text = stringResource(
                if (expandedState.value) {
                    R.string.demo_animation_content_size_state_expanded
                } else {
                    R.string.demo_animation_content_size_state_collapsed
                },
            ),
            modifier = Modifier.animationScenarioTarget(scenario, DemoAutomationRole.State),
        )
        Row(spacing = 8.dp, modifier = Modifier.fillMaxWidth()) {
            Button(
                text = stringResource(R.string.demo_animation_specs_size_expand),
                enabled = !expandedState.value,
                onClick = { expandedState.value = true },
                modifier = Modifier
                    .weight(1f)
                    .testTag(DemoAnimationTestTags.ANIMATION_SPEC_SIZE_TOGGLE)
                    .animationScenarioTarget(scenario, DemoAutomationRole.PrimaryAction),
            )
            Button(
                text = stringResource(R.string.demo_animation_specs_size_collapse),
                enabled = expandedState.value,
                variant = ButtonVariant.Outlined,
                onClick = { expandedState.value = false },
                modifier = Modifier
                    .weight(1f)
                    .animationScenarioTarget(scenario, DemoAutomationRole.SecondaryAction),
            )
        }
        Button(
            text = stringResource(R.string.demo_animation_reset),
            variant = ButtonVariant.Outlined,
            onClick = { expandedState.value = false },
            modifier = Modifier
                .fillMaxWidth()
                .animationScenarioTarget(scenario, DemoAutomationRole.Reset),
        )
    }
    val stage: UiTreeBuilder.(Modifier) -> Unit = { modifier ->
        Surface(
            variant = SurfaceVariant.Variant,
            modifier = modifier
                .animateContentSize(animationSpec = spring())
                .padding(10.dp)
                .animationScenarioTarget(scenario, DemoAutomationRole.Target),
        ) {
            Column(
                spacing = 6.dp,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(text = stringResource(R.string.demo_animation_specs_size_title))
                if (expandedState.value) {
                    Text(
                        text = stringResource(R.string.demo_animation_specs_size_content_a),
                        modifier = Modifier.testTag(DemoAnimationTestTags.ANIMATION_SPEC_SIZE_PROBE),
                    )
                    Text(text = stringResource(R.string.demo_animation_specs_size_content_b))
                    Text(text = stringResource(R.string.demo_animation_specs_size_content_c))
                }
            }
        }
    }
    val page = Modifier.fillMaxSize().padding(12.dp)
    if (wide) {
        Row(spacing = 12.dp, modifier = page) {
            Column(spacing = 6.dp, modifier = Modifier.weight(1f), content = controls)
            stage(Modifier.weight(1f))
        }
    } else {
        Column(spacing = 12.dp, modifier = page) {
            controls()
            stage(Modifier.fillMaxWidth())
        }
    }
}

private fun UiTreeBuilder.AnimationBoundsPage(
    scenario: DemoScenarioSpec?,
    animated: Boolean,
) {
    val endState = remember { mutableStateOf(false) }
    val targetTapCount = remember { mutableStateOf(0) }
    val animationSpec = if (animated) {
        tween(durationMillis = 900, easing = EasingDefaults.Linear)
    } else {
        snap()
    }
    Column(
        spacing = 10.dp,
        modifier = Modifier
            .fillMaxSize()
            .padding(12.dp),
    ) {
        Text(
            text = stringResource(scenario?.titleRes ?: R.string.demo_scenario_animation_bounds_title),
            style = Theme.typography.titleLarge,
        )
        Text(
            text = stringResource(scenario?.summaryRes ?: R.string.demo_scenario_animation_bounds_summary),
            color = TextDefaults.secondaryColor(),
        )
        Text(
            text = stringResource(
                if (endState.value) {
                    R.string.demo_animation_bounds_state_end
                } else {
                    R.string.demo_animation_bounds_state_start
                },
                targetTapCount.value,
            ),
            modifier = Modifier.animationScenarioTarget(scenario, DemoAutomationRole.State),
        )
        Row(spacing = 8.dp, modifier = Modifier.fillMaxWidth()) {
            Button(
                text = stringResource(R.string.demo_animation_bounds_to_end),
                enabled = !endState.value,
                onClick = { endState.value = true },
                modifier = Modifier
                    .weight(1f)
                    .animationScenarioTarget(scenario, DemoAutomationRole.PrimaryAction),
            )
            Button(
                text = stringResource(R.string.demo_animation_bounds_to_start),
                enabled = endState.value,
                variant = ButtonVariant.Outlined,
                onClick = { endState.value = false },
                modifier = Modifier
                    .weight(1f)
                    .animationScenarioTarget(scenario, DemoAutomationRole.SecondaryAction),
            )
        }
        Surface(
            variant = SurfaceVariant.Variant,
            modifier = Modifier
                .fillMaxWidth()
                .padding(10.dp),
        ) {
            Box(modifier = Modifier.fillMaxWidth().height(180.dp)) {
                Surface(
                    modifier = Modifier
                        .width(124.dp)
                        .height(42.dp)
                        .align(if (endState.value) BoxAlignment.TopEnd else BoxAlignment.TopStart)
                        .animateBounds(animationSpec)
                        .padding(horizontal = 10.dp, vertical = 8.dp),
                ) {
                    Text(text = stringResource(R.string.demo_animation_bounds_position_marker))
                }
                Surface(
                    modifier = Modifier
                        .width(if (endState.value) 216.dp else 132.dp)
                        .height(if (endState.value) 52.dp else 42.dp)
                        .align(BoxAlignment.CenterStart)
                        .animateBounds(animationSpec)
                        .padding(horizontal = 10.dp, vertical = 8.dp)
                        .animationScenarioTarget(scenario, DemoAutomationRole.SecondaryTarget),
                ) {
                    Text(text = stringResource(R.string.demo_animation_bounds_size_marker))
                }
                Button(
                    text = stringResource(R.string.demo_animation_bounds_tappable),
                    onClick = { targetTapCount.value += 1 },
                    modifier = Modifier
                        .width(if (endState.value) 204.dp else 152.dp)
                        .height(if (endState.value) 58.dp else 48.dp)
                        .align(if (endState.value) BoxAlignment.BottomEnd else BoxAlignment.BottomStart)
                        .animateBounds(animationSpec)
                        .testTag(DemoAnimationTestTags.ANIMATION_BOUNDS_TARGET)
                        .animationScenarioTarget(scenario, DemoAutomationRole.Target),
                )
            }
        }
        Button(
            text = stringResource(R.string.demo_animation_reset),
            variant = ButtonVariant.Outlined,
            onClick = {
                endState.value = false
                targetTapCount.value = 0
            },
            modifier = Modifier
                .fillMaxWidth()
                .animationScenarioTarget(scenario, DemoAutomationRole.Reset),
        )
    }
}

private sealed class AnimationListItem(
    val stableKey: String,
) {
    data object A : AnimationListItem("a")

    data object B : AnimationListItem("b")

    data object C : AnimationListItem("c")

    data class New(
        val seed: Int,
    ) : AnimationListItem("new-$seed")
}

private fun initialAnimationListItems(): List<AnimationListItem> = listOf(
    AnimationListItem.A,
    AnimationListItem.B,
    AnimationListItem.C,
)

private fun UiTreeBuilder.animationListItemLabel(item: AnimationListItem?): String = when (item) {
    AnimationListItem.A -> stringResource(R.string.demo_animation_list_item_a)
    AnimationListItem.B -> stringResource(R.string.demo_animation_list_item_b)
    AnimationListItem.C -> stringResource(R.string.demo_animation_list_item_c)
    is AnimationListItem.New -> stringResource(R.string.demo_animation_list_item_new, item.seed)
    null -> ""
}

private enum class AnimationSpecKind(
    val labelResource: Int,
) {
    Tween(R.string.demo_animation_specs_kind_tween),
    Spring(R.string.demo_animation_specs_kind_spring),
    Keyframes(R.string.demo_animation_specs_kind_keyframes),
    Snap(R.string.demo_animation_specs_kind_snap),
    Repeatable(R.string.demo_animation_specs_kind_repeatable),
    ;
}

private enum class AnimatableCommand {
    None,
    AnimateToHigh,
    AnimateToLow,
    DecayPositive,
    DecayNegative,
    SnapToHigh,
    SnapToLow,
    Stop,
}

private sealed interface SeekableDemoCommand {
    data object None : SeekableDemoCommand

    data class Seek(
        val fraction: Float,
        val target: Boolean,
    ) : SeekableDemoCommand

    data class Animate(
        val target: Boolean,
    ) : SeekableDemoCommand

    data class Snap(
        val target: Boolean,
    ) : SeekableDemoCommand
}

private data class DemoVector2(
    val x: Float,
    val y: Float,
)

private data class DemoAnimationTask(
    val id: Long,
    val title: String,
    val completed: Boolean,
)

private object DemoVector2Converter : AnimationConverter<DemoVector2, DemoVector2> {
    override val vectorSize: Int = 2
    override val zeroVelocity: DemoVector2 = DemoVector2(0f, 0f)
    override val visibilityThreshold: DemoVector2 = DemoVector2(0.01f, 0.01f)

    override fun convertToVector(value: DemoVector2, destination: FloatArray) {
        destination[0] = value.x
        destination[1] = value.y
    }

    override fun convertFromVector(vector: FloatArray): DemoVector2 {
        return DemoVector2(
            x = vector[0],
            y = vector[1],
        )
    }

    override fun convertVelocityToVector(velocity: DemoVector2, destination: FloatArray) {
        convertToVector(velocity, destination)
    }

    override fun convertVelocityFromVector(vector: FloatArray): DemoVector2 = convertFromVector(vector)
}

private fun Float.format2(): String {
    return String.format("%.2f", this)
}

private fun nextAnimationSpecKind(kind: AnimationSpecKind): AnimationSpecKind {
    return when (kind) {
        AnimationSpecKind.Tween -> AnimationSpecKind.Spring
        AnimationSpecKind.Spring -> AnimationSpecKind.Keyframes
        AnimationSpecKind.Keyframes -> AnimationSpecKind.Snap
        AnimationSpecKind.Snap -> AnimationSpecKind.Repeatable
        AnimationSpecKind.Repeatable -> AnimationSpecKind.Tween
    }
}

private fun Modifier.animationScenarioTarget(
    scenario: DemoScenarioSpec?,
    role: DemoAutomationRole,
): Modifier {
    val target = scenario?.automation?.get(role) ?: return this
    return demoAutomationTarget(target)
}

private const val DEMO_SEEKABLE_TRANSITION_LABEL = "demo_seekable_transition"
private const val DEMO_INFINITE_TRANSITION_LABEL = "demo_infinite"
