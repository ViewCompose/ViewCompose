package com.viewcompose.renderer.samples

import android.view.ViewGroup
import android.widget.EditText
import androidx.core.view.ContentInfoCompat
import androidx.core.view.ViewCompat
import com.viewcompose.renderer.view.tree.ViewTreeRenderer
import com.viewcompose.ui.node.VNode

/** Rebinds an editor and a custom View whose adapter exposes virtual accessibility children. */
fun androidEditorAndRoleSample(
    parent: ViewGroup,
    initial: List<VNode>,
    roleAndHintsChanged: List<VNode>,
    content: ContentInfoCompat,
): ContentInfoCompat? {
    val first = ViewTreeRenderer.renderInto(parent, emptyList(), initial)
    var mounted = first.mountedNodes
    try {
        first.commitEffects.forEach { it.commit() }
        val provider = requireNotNull(mounted[1].view.accessibilityNodeProvider)
        val next = ViewTreeRenderer.renderInto(parent, mounted, roleAndHintsChanged)
        mounted = next.mountedNodes
        next.commitEffects.forEach { it.commit() }
        check(mounted[1].view.accessibilityNodeProvider === provider)
        val editor = mounted.first().view as EditText
        return ViewCompat.performReceiveContent(editor, content)
    } finally {
        ViewTreeRenderer.disposeMounted(parent, mounted)
    }
}
