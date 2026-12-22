package com.viewcompose.host.android.samples

import android.view.ViewGroup
import com.viewcompose.host.android.RenderSession
import com.viewcompose.host.android.renderInto
import com.viewcompose.ui.foundation.SideEffect

/** Ends a session from a committed callback, then safely repeats disposal after dispatch. */
fun terminalHostSample(container: ViewGroup) {
    var close = false
    lateinit var session: RenderSession
    session = renderInto(container) {
        SideEffect { if (close) session.dispose() }
    }
    close = true
    session.render()
    session.dispose()
}
