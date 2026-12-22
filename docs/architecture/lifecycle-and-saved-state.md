---
schema_version: 2
document_id: architecture.lifecycle-saved-state
doc_type: architecture
owner:
  kind: capability
  id: lifecycle.owner-boundaries
version_lane: released
capability_ids:
  - lifecycle.owner-boundaries
  - lifecycle.flow-collection
  - lifecycle.effects
  - lifecycle.android-view
  - navigation.host
  - viewmodel.owner-boundaries
  - viewmodel.scoped-owners
  - viewmodel.store-resolution
artifact_ids:
  - viewcompose-ui-foundation
  - viewcompose-host-android
  - viewcompose-lifecycle-androidx
  - viewcompose-android
  - viewcompose-navigation-android
  - viewcompose-viewmodel-androidx
sample_ids: []
invariants:
  - Lifecycle and saved-state ownership begins only at a committed host, composition, or native View boundary.
  - Replacement, destruction, and rollback complete old ownership before publishing a new owner.
  - Every logical page or graph owns one capped lifecycle, saved-state registry, and ViewModelStore lifetime.
  - ViewModelStore is the only ViewModel instance cache, and restored business state has one business ViewModel writer.
evidence:
  - Lifecycle module tests, Android host integration tests, compiled module samples, and retained-session tests.
  - viewcompose-viewmodel-androidx/src/test/java/com/viewcompose/viewmodel/ViewModelScopeProviderTest.kt
  - viewcompose-viewmodel-androidx/src/test/java/com/viewcompose/viewmodel/SavedStateViewModelIntegrationTest.kt
  - viewcompose-navigation-android/src/test/java/com/viewcompose/navigation/NavEntryOwnerStoreTest.kt
  - tools/navigation/validate_android_process_death.sh
---

# Lifecycle and Saved State

## 1. Purpose

This document defines the commit and restoration boundaries for host lifecycles, lifecycle-aware
Flow collection, committed Android Views, and `rememberSaveable`.

Core principles:

1. An uncommitted composition must not permanently consume restored values.
2. A host save during composition preparation must not lose values that are currently claimed.
3. Independent child compositions must not share one flat provider-key namespace.
4. A Flow has at most one active collector while the lifecycle changes rapidly.
5. A destroyed host cannot create a new render session or SavedState binding.
6. A renderer-owned View cannot observe or publish an external owner before its transaction commits.
7. A logical page cannot borrow the Activity's full active lifetime merely because its ViewGroup
   remains attached or retained.
8. UI-only saveable state and restored business state cannot have two writable owners.

## 2. Host lifecycle

A `ComponentActivity.setUiContent` session is bound to the Activity lifecycle. A
`Fragment.setUiContent` session is bound to the Fragment view lifecycle and is released when the
view is destroyed. Activity content uses the Activity for both lifecycle and saved state. Fragment
content deliberately uses the Fragment View owner for lifecycle and the Fragment for saved state,
so View work ends at `onDestroyView` while compatible SDK state can survive View recreation.

Activity/Fragment entry and automatic owner installation belong to `viewcompose-android`.
`viewcompose-host-android` owns the low-level session, scheduler, `renderInto`, and Android saved-
state bridge; it must not regain Activity/Fragment convenience APIs. Lifecycle-aware collection
and ViewModel access remain in their named AndroidX integrations.

Boundary rules:

1. Calling `setUiContent` again releases the previous session first.
2. `ON_DESTROY` releases the session, composition effects, coroutines, and platform resources.
3. Calling `setUiContent` on a `DESTROYED` host fails immediately without creating a partially
   bound session.
4. A `LifecycleBoundDisposer` releases immediately when it is bound to an already destroyed owner.

If a frame callback closes its own session, the request immediately blocks later activation.
The outer frame finishes the in-flight operation and releases its final mounted roots before
returning. An owner must wait for that boundary before reusing the container. Repeated close
is harmless. See [effect dispatch](./effects.md) and the
[Android host checks](../modules/viewcompose-host-android/README.md).

## 3. Lifecycle-aware Flow collection

`collectAsStateWithLifecycle` accepts only these active thresholds:

- `CREATED`
- `STARTED`
- `RESUMED`

`INITIALIZED` and `DESTROYED` cannot be active thresholds.

The implementation uses the serial cancel-and-restart semantics of `repeatOnLifecycle`. The
previous collector must finish cancellation and `finally` cleanup before the next collector starts,
preventing concurrent collection during a rapid `STOP -> START` sequence. Disposing the
composition cancels the complete structured collection scope.

## 4. Committed Android View owner coordination

Reusable native-View integrations use the typed Android Host adapter for transaction ownership and
the AndroidX lifecycle integration for owner coordination. Replay-safe View construction and update
run during renderer apply. Lifecycle and saved-state bindings begin only from the post-commit hook;
an abandoned or rolled-back candidate therefore cannot observe an owner, consume restored SDK state,
or publish a provider.

One View has at most one lifecycle binding. Initial attachment catches up to the captured owner's
current state in Android event order. Replacing an owner completes the old View-side downward
sequence and removes its observer before the new commit work and upward catch-up start. A retained
navigation destination supplies its capped destination owner, not the Activity owner, so hidden
content cannot keep media surfaces, map work, or camera capture active merely because its View
remains mounted. Reset, final release, owner destruction, and callback failure perform bounded,
one-shot cleanup.

The lifecycle adapter coordinates View-side events; it does not control application-owned playback,
permissions, credentials, lifecycle state, or SDK object ownership. The Host records the adapter's
lifecycle mode for diagnostics but does not install observers itself.

## 5. rememberSaveable restoration transaction

Restoration has four steps:

1. During composition preparation, claim the restored value with a stable key through
   `claimRestored`.
2. The claimed value participates in restoration but remains included in the `performSave()`
   snapshot.
3. After composition commit, register the provider and then commit the claim.
4. If composition aborts or the new value is abandoned, release the claim so a later retry can
   restore the same value.

Composition exceptions, renderer apply rollback, and interleaved save/render operations therefore
cannot discard a restored value early.

Changing the inputs to `rememberSaveable(inputs...)` still means an intentional reset. The old
holder leaves only during commit, the new holder takes over the provider synchronously, and the
replacement value is what is eventually saved.

## 6. Child-composition ownership

The host registry is the root persistence boundary, not a global key namespace for every nested
`RenderSession`. Framework containers that create delayed child compositions remember a state
holder in their parent composition. The holder provides one child registry per stable lazy-item,
Pager-page, tab, or overlay-surface identity.

Automatic and explicit `rememberSaveable` keys are local to the receiving child registry. Nested
containers create another holder inside that registry, so ownership follows the composition tree:

```text
host owner
└── container holder
    ├── logical item A registry
    │   └── nested container holder
    └── logical item B registry
```

Recycling closes an item registry lease and retains its saved map in the holder; reattaching the
same logical key restores it. A keyed reorder therefore moves the logical state with the key rather
than with the View holder position. A concurrent renderer-created presentation replica may restore
the owner's current snapshot, but it is not a second persistence owner.

The holder itself is saved through the parent registry's normal transaction. A failed parent frame
cannot publish candidate child ownership, and a failed child frame retains the child's previous
providers and restored claims. See
[ADR-0010](./decisions/0010-hierarchical-saveable-state-ownership.md) for the hard-cut rationale and
compatibility boundary.

## 7. ViewModel and logical-page ownership

Activity and Fragment remain root owner sources, but they do not define every logical page's
lifetime. A retained navigation entry or graph composes a page owner from four coordinated
contracts: capped `LifecycleOwner`, `SavedStateRegistryOwner`, `ViewModelStoreOwner`, and default
Factory/`CreationExtras` support. The page lifecycle is derived from both the host lifecycle and
navigation visibility; View attachment alone never promotes hidden content to `RESUMED`.

Navigation projects content panes plus a trailing modal suffix. Covered layers stay visible at
`STARTED`; only the top overlay may reach `RESUMED`. Motion caps all visible participants at
`STARTED` until settlement. Content and overlays expose the same nearest AndroidX
`LocalLifecycleOwner`, so no navigation-specific lifecycle or global current-page API is needed.

Configuration recreation preserves the navigation host-scope identity and leases the same child
stores from `ViewModelScopeProvider`. Permanent pop or graph removal sends the explicit terminal
signal and clears the store exactly once, which in turn delivers AndroidX `ViewModel.onCleared()`.
Temporary composition absence, transition overlap, Pager/lazy reorder, and a destroyed Activity
during configuration change release composition leases without falsely declaring logical removal.

Ordinary retained subtrees use the same provider core. Composition remembers only a provider
binding and a reference-owning lease; it never caches a ViewModel instance. `viewModel()` always
asks AndroidX `ViewModelProvider` to resolve against the selected `ViewModelStore`. Explicit owners
win over the nearest `LocalViewModelStoreOwner`; Activity and Fragment host APIs install the nearest
ViewTree owner, while low-level `renderInto` deliberately installs none.

Restored business state belongs to the business ViewModel. It receives one `SavedStateHandle`
through the owner's default Factory or through `createSavedStateHandle()` inside the initializer
overload, and exposes read-only domain state or operations. UI-only presentation state remains in
`rememberSaveable`. The removed standalone handle helper and holder have no runtime, source, or
compatibility path; their released capability record remains only as the historical identity
required by immutable deletion-impact records.

## 8. Android Bundle boundary

The Android host saves:

- `null`;
- platform values supported by Bundle;
- recursive `List` values;
- `Map` values with String keys.

The host class loader is installed during restoration. An unknown format version is ignored as a
whole; one corrupt entry is isolated and does not prevent the remaining valid entries from being
restored.

Transient system sessions are not SavedState. IME composition, undo history, in-progress gestures,
and animations are not restored.

An SDK View that owns a Bundle payload registers one provider only after its adapter commit. Its
stable provider key is scoped to the nearest saved-state owner and is separate from renderer
reconciliation identity. The SDK integration owns the payload schema and a positive format version;
the framework owns registration order, one-shot restored-value consumption, defensive Bundle
copies, replacement, and cleanup. A format mismatch or corrupt nested SDK payload is treated as
absent without invalidating other providers. Later commits replace only the saver so host saving
always reads the latest committed View.

## 9. Verification

Core regression coverage includes:

1. nullable values, nested collections, and custom Savers;
2. restoration retry after composition abort;
3. host saving while a claim is in flight;
4. collector serialization during rapid lifecycle stop/restart;
5. destroyed owners;
6. sibling and nested child compositions using identical automatic and explicit keys;
7. keyed child recycling, reorder, host recreation, and concurrent presentation replicas;
8. unknown Bundle versions and isolation of one corrupt entry;
9. Android View post-commit lifecycle catch-up, serial owner replacement, and callback failure;
10. retained-destination lifecycle capping, SDK Bundle recreation, format isolation, and provider
    cleanup;
11. retained ViewModel scope reference counting, rollback, recreation, terminal clear, and no
    resurrection;
12. destination/graph owner isolation, default Factory/CreationExtras propagation, `onCleared()`,
    repeated process-style restoration, and real multi-stack process recreation.
13. Lifecycle DSL activation and state reconciliation between declaration and commit, owner
    replacement and aborted replacement, failed or aborted composition inertness, and nested owner
    restoration after declaration failure.

The 2026-08-29 navigation Lifecycle DSL stabilization reran all 43 lifecycle-module JVM and
Robolectric tests with zero failures. The preceding baseline contained 35 tests; the eight new cases
increase the executable contract set by 22.9% and directly cover the races and failure paths in item
13. The result is **improved** contract coverage and **no material change** in runtime behavior: the
existing commit-aware effect and producer implementation already satisfied the accepted contract,
so no production declaration or host-specific Lifecycle API was added. A fresh cross-host
regression also passed 227 of 227 tests: 43 lifecycle, 21 Android aggregate, 151 Navigation Android,
and 12 Preview Runner tests. This evidence is not a device or performance claim; the first changed
Android navigation lifecycle behavior owns that validation.
