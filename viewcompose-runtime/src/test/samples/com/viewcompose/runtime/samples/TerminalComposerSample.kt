package com.viewcompose.runtime.samples

import com.viewcompose.runtime.composition.ComposerLite

/** Ends an owning integration from a callback without re-entering the composer. */
fun terminalComposerSample() {
    val composer = ComposerLite()
    try {
        composer.composeRoot {
            composer.sideEffect { composer.requestDisposal() }
            composer.sideEffect { error("This activation was cancelled") }
        }
        composer.commitSideEffects()
    } finally {
        composer.dispose()
    }
}
