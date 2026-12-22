package com.viewcompose.ui.foundation.samples

import com.viewcompose.ui.node.RenderContainerHandle
import com.viewcompose.ui.foundation.RenderSession
import com.viewcompose.ui.foundation.SideEffect

/** Ends a session from a committed callback, then safely repeats disposal after dispatch. */
fun terminalSessionSample(container: RenderContainerHandle) {
    lateinit var session: RenderSession
    session = RenderSession(container, content = {
        SideEffect { session.dispose() }
    })
    session.render()
    session.dispose()
}
