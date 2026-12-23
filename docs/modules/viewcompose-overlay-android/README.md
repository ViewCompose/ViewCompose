---
schema_version: 2
document_id: module.viewcompose-overlay-android
doc_type: module
owner:
  kind: module
  id: viewcompose-overlay-android
version_lane: released
capability_ids:
  - overlay.android-transport
artifact_ids:
  - viewcompose-overlay-android
sample_ids:
  - module.overlay-android-dependency
coordinate: com.viewcompose:viewcompose-overlay-android:0.1.0-alpha05
minimal_usage_sample_id: module.overlay-android-dependency
---

# Neutral Android Overlay Integration

`viewcompose-overlay-android` is the Material-free Android transport for ViewCompose overlays. It
maps UI Foundation requests to Android `Dialog`, `PopupWindow`, and `Toast`, owns nested overlay
render containers and root/session cleanup, and exposes narrow presenter slots for behavior that a
design system must own.

The artifact does not depend on Material Components, AppCompat, `viewcompose-material3`, or
`viewcompose-oneui7`. It is the default overlay runtime of `viewcompose-android` and
`viewcompose-navigation-android`.

## Artifact and stability

{/* compiled-region source="samples/tutorials/src/main/java/com/viewcompose/samples/tutorials/TutorialDependencySnippets.kt" region="overlay-android-dependency" sample_id="module.overlay-android-dependency" build_target=":samples:tutorials:compileDebugKotlin" */}
```kotlin
dependencies {
    implementation("com.viewcompose:viewcompose-overlay-android:0.1.0-alpha05")
}
```

- Stability: **Alpha**. Version `0.1.0-alpha04` intentionally reactivates this coordinate after
  `0.1.0-alpha03` with breaking, neutral transport semantics.
- Platform: Android library, `minSdk 24`, `compileSdk 36`, and Java 11 bytecode.
- API dependencies: UI Contract and UI Foundation because their container and overlay contracts
  appear in public APIs.
- The current checkout also exposes Host Android through `api` because
  `AndroidOverlayHostFactoryProvider` implements its public provider interface. With the
  earlier runtime-only metadata, direct provider callers must also declare a matching Host
  Android dependency. No named design-system dependency is permitted.

Applications normally receive this artifact transitively from `viewcompose-android`. Depend on it
directly only for a custom low-level host or custom design-system adapter.

API quality: `AndroidOverlayHost` and its factory provider are Q3 root-integration APIs;
`asOverlayRenderContainerHandle` is a Q2 low-level container adapter. Their canonical KDoc and
compiled samples define lifetime, threading, ownership, and fallback contracts.

## Root-scoped host

`AndroidOverlayHost(rootView)` owns one root-scoped transport:

- Android `Dialog` for declarative dialog windows;
- `PopupWindow` plus anchor observation and overflow positioning for popups;
- Android `Toast` plus approximate queue completion;
- explicit unsupported presenters for Snackbar and modal bottom sheet; and
- optional presenter parameters that a named design integration can supply.

The host never discovers a design system and never substitutes Material widgets. Missing Snackbar
or modal-sheet presenters complete or retain their request using the documented unsupported path.
`integrationAttribution` reports transport, presenter, conformance, and fallback for every overlay
type; custom presenters are marked unverified until their owning design adapter publishes a more
specific attribution snapshot.

`PopupWindow` is a transport and positioning boundary, not a visual surface. Its platform elevation
remains zero so popup content such as `DropdownMenu` owns the declared shape and elevation exactly
once. Generic `Popup` content that declares no elevation therefore receives no implicit rectangular
window shadow.

When popup content contains native elevated descendants, the transport reserves transparent visual
outsets from the highest effective elevation and disables ancestor clipping inside that window.
Anchor alignment, overflow calculation, and offsets continue to use the semantic content rectangle;
the larger platform window exists only to contain the content-owned shadow. A press in the
transparent outset is treated as an outside press when outside dismissal is enabled.

Create one host per attached render root. Commit and clear calls are main-thread work. Clearing a
session dismisses only that session's surfaces, removes listeners, and disposes nested render
sessions before their platform windows are released.

## Nested render containers

`asOverlayRenderContainerHandle()` adapts an overlay-owned Android `ViewGroup` for a nested
ViewCompose render session without exposing Android types to UI Foundation. The overlay owner must
dispose the nested session before permanently detaching the container.

Dialog and popup content retain the composition-local snapshot captured at declaration. A delayed
surface therefore keeps its token producer, recipe set, and design-system attribution instead of
reading a later process-global identity.

## Low-level discovery

`AndroidOverlayHostDefaults.androidOrNoOp(rootView)` remains available in Host Android for custom
hosts. Java `ServiceLoader` may discover exactly one provider from this artifact. Zero providers
returns the UI Foundation no-op host with a diagnostic; multiple providers fail deterministically.

Normal Activity, Fragment, and navigation roots do not use discovery to select design behavior.
They construct this neutral transport explicitly. A named integration such as Material 3 also
constructs its adapter explicitly.

## Omitted windows in the current checkout

Both `commit` and `clear` attempt every type-specific delegate before propagating the first
error with later distinct failures suppressed. Omission ends handle ownership once. A failed
update remains eligible for retry. See `omitOverlayRequestsSample`.

On 2026-12-22, `OverlayWindowTest` ran on a Xiaomi MI 6 with Android 9 (API 28), using the
Debug instrumentation APK and the platform dialog and popup presenters. After both windows
attached, dialog dismissal completed and the test decorator threw. Before root disposal,
`4ee8fa92` detached 1/2 window roots and `7026fcdb` detached 2/2 in three consecutive runs
(+50 percentage points, **improved**). The integrated `9d1c513a` build passed again. Each
surface released once despite a repeated commit and close. Retain the device test for other
API levels. A platform that refuses dismissal itself is outside this test.

## Related documentation

- [Overlay architecture decision](../../architecture/decisions/0006-root-scoped-overlay-backend-selection.md)
- [Overlay guide](../../guides/overlays.md)
- [UI Foundation module](../viewcompose-ui-foundation/README.md)
- [Material 3 overlay adapter](../viewcompose-overlay-material3-android/README.md)
- [One UI 7 overlay adapter](../viewcompose-overlay-oneui7-android/README.md)

The generated reference is available in the
[`viewcompose-overlay-android` API tree](https://docs.viewcompose.com/api/viewcompose-overlay-android/current/).

## Compatibility notes

Versions through `0.1.0-alpha03` mixed generic Android transport and Material presentation under
this coordinate. The five-layer migration temporarily retired it in favor of
`viewcompose-overlay-material3-android`. Version `0.1.0-alpha04` restores the coordinate as the
single neutral Android transport without a forwarding facade. Material Snackbar and bottom-sheet
behavior now requires the explicit Material adapter or `viewcompose-material3-android` aggregate.

## Current-checkout cleanup contract

Unreleased cleanup attempts every owned handle or delegate even when an earlier dismissal throws.
Ownership is removed before terminal callbacks; the first failure is rethrown after cleanup and
later failures are suppressed. Repeated clear does not retry failed terminal callbacks, and another
session remains owned. Transient presenter failure releases its active queue slot; native window
teardown is attempted even if nested-session disposal fails. This contract does not promise that a
failing external platform API successfully releases its resource.

The audit's two-surface failure probe released only the first surface and retained the second.
The candidate attempts both and retains neither (1 to 2 attempts; 1 to 0 retained entries):
**improved**. Four foundation cleanup regressions pass within the 854-test standalone JVM run.
`CompositeOverlayCleanupTest` and the Android presenter suites own integration validation. Window
visibility and platform failure behavior still need device acceptance; the next action is to retain
these regressions and exercise native dismissal with a failing child session.

Final Gradle integration validation passes 1 owning-module test(s) with zero failures or skips.
The neutral run targets `CompositeOverlayCleanupTest`; design-system runs include their existing
presenter and host-attribution suites. This adds integration evidence to the foundation failure
probe without claiming that every external platform failure or device window path is covered.

The extended 2026-09-07 Gradle run passes all nine neutral Overlay Android tests with zero failures,
errors, or skips. The earlier single composite-cleanup regression remains included; the eight
additional existing cases broaden integration coverage. This supports improved regression coverage
without establishing device-window behavior or a performance change.
