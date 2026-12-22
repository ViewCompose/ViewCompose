package com.viewcompose.renderer.samples

import android.view.ViewGroup
import com.viewcompose.renderer.view.tree.MountedNode
import com.viewcompose.renderer.view.tree.ViewTreeRenderer
import com.viewcompose.ui.node.VNode

/** A direct owner retains the returned roots even if its optional observer fails. */
fun reconcileObserverSample(
    host: ViewGroup,
    nodes: List<VNode>,
    reportCount: (Int) -> Unit,
) {
    var mounted = emptyList<MountedNode>()
    try {
        val frame = ViewTreeRenderer.renderInto(
            host, mounted, nodes,
            onReconcile = { reportCount(it.mountedNodes.size) },
        )
        mounted = frame.mountedNodes
        frame.commitFailures.forEach { println(it.cause.javaClass.simpleName) }
        frame.commitEffects.forEach { it.commit() }
    } finally {
        ViewTreeRenderer.disposeMounted(host, mounted)
    }
}
