package com.viewcompose.renderer.view.tree

import java.util.Collections

/** Keeps observer failure reporting outside the structural transaction and off the ordinary path. */
internal fun RenderTreeResult.deliverCommittedTree(
    effects: List<RenderTreeCommitEffect>,
    failures: List<RenderTreeCommitFailure>,
    observer: ((RenderTreeResult) -> Unit)?,
): RenderTreeResult {
    if (observer == null) return copy(commitEffects = effects, commitFailures = failures)

    // The observer and owner can both retain the very same result. Only this handoff may
    // append a failure, and neither reference may dispatch the same native callback twice.
    val reports = failures.toMutableList()
    val committed = copy(
        commitEffects = effects.map { it.copy(commit = SingleDispatch(it.commit)) },
        commitFailures = Collections.unmodifiableList(reports),
    )
    try {
        observer(committed)
    } catch (error: Throwable) {
        reports += RenderTreeCommitFailure(operation = null, nodeKey = null, cause = error)
    }
    return committed
}

private class SingleDispatch(private var pending: (() -> Unit)?) : () -> Unit {
    override fun invoke() {
        val action = pending ?: return
        pending = null
        action()
    }
}
