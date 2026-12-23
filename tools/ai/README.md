# ViewCompose AI tooling contracts

This directory owns provider-neutral, process-isolated development-tooling contracts. It is not a
runtime module and must never be added to an application artifact's dependency graph.

The implementation order is fixed by
[`docs/project/plans/ai-verifiable-development-tooling.md`](../../docs/project/plans/ai-verifiable-development-tooling.md):

1. `contracts/` freezes independently versioned schemas.
2. `evaluation/` freezes denominators, expected outcomes, and metric thresholds before a tool is
   implemented.
3. `scripts/verify-phase0.mjs` rejects drift, duplicate IDs, unsafe fixture paths, incomplete metric
   coverage, and incompatible schema declarations.
4. `knowledge/` owns reviewed provider-neutral rules, while `scripts/knowledge-generator.mjs`
   combines those rules with Governance V2, canonical source declarations, and compiled samples.
5. `generated/current-source/` contains the exact versioned Phase 1 bundle. Later validator, CLI,
   MCP, Design IR conversion, and visual adapters may consume it only through the frozen contracts.
6. `scripts/static-validator.mjs` derives its symbol index from that generated bundle and emits the
   frozen result envelope; `scripts/project-analyzer.mjs` owns bounded read-only inventory without
   executing an inspected project's Gradle build.
7. `scripts/compiler-adapter.mjs` compiles accepted source in the fixed
   `:tools:ai-compiler-harness` lane and labels a result `compiled` only after bounded class output
   passes content-addressed integrity checks.
8. `scripts/preview-adapter.mjs` discovers and renders only allowlisted compiled targets through the
   canonical Preview protocol, then labels a result `rendered` only after PNG and render-tree
   containment, structure, size, and fingerprint checks pass.
9. `scripts/ai-tool.mjs` is the internal stdin/stdout CLI over the same provider-neutral static,
   compile, render, and project-analysis core. It validates the frozen envelope and exact Knowledge
   Bundle identity before dispatch and is the transport-parity reference for Phase 3.
10. `scripts/knowledge-retriever.mjs` integrity-checks the complete immutable bundle before exposing
    exact API, component, and sample lookup or deterministic ranked component search. Its input
    schemas are shared catalog data for every transport.
11. `scripts/mcp-server.mjs` exposes that same catalog and dispatcher over local newline-delimited
    stdio. It supports modern MCP `2026-07-28` per-request metadata plus the exact `2025-11-25`
    compatibility handshake, with no network listener or session-derived modern state.

Run the Phase 0 gate with:

```bash
npm --prefix tools/ai run verify
```

The root `qaQuick` lifecycle also runs `verifyAiToolingContracts`. No command in this directory may
execute an inspected project's build scripts, load a model provider, read credentials, or write
outside a tool-owned output directory.

Generate and freshness-check the Phase 1 bundle with:

```bash
npm --prefix tools/ai run generate:knowledge
npm --prefix tools/ai run verify:knowledge
```

The compact generated discovery surface is also copied to `website/static/llms.txt`. Commit
canonical inputs or generator changes first, then generate from that immutable revision and commit
the outputs; never edit generated files manually.

Run the current Phase 2 static and project-security corpus with:

```bash
npm --prefix tools/ai run verify:phase2-static
./gradlew verifyAiStaticTooling
```

The generated bundle keeps governed capability symbols in `symbols.jsonl` and a complete catalog
of public top-level framework imports in `public-imports.jsonl`. Governed signatures link their
ViewCompose support types to exact qualified names and artifact ownership, so `get_api_reference`
can resolve types such as `ImageSource`, `UiTextStyle`, and `SemanticsRole` without source-tree
inspection. The static validator rejects every exact `com.viewcompose` import absent from the
catalog; a member extension such as `Modifier.weight` is therefore not mistaken for an importable
top-level function. Static success is evidence level `static`, never `compiled`.

Run the pinned Phase 2 compiler corpus with JDK 21:

```bash
./gradlew :tools:ai-compiler-harness:prepareAiCompilerLane
npm --prefix tools/ai run verify:phase2-compile
```

The preparation task resolves only the harness's fixed classpath. The compiler request itself runs
Gradle offline with a fixed task, Android 36/JVM 11 lane, one GiB heap, two workers, and no daemon,
build cache, or configuration cache. Requests may select only generated stable IDs and the fixed
`viewcompose-ui-foundation`, `viewcompose-material3`, and `viewcompose-material3-android` artifact
allowlist; they cannot supply a dependency coordinate, Gradle
task, project path, output path, or build script. Content-addressed inputs are immutable, cached
class output is re-fingerprinted before reuse, and timeouts, cancellation, output limits, compiler
diagnostics, and cache poisoning use stable result codes. Android resource fixtures and additional
artifact lanes remain unsupported in this slice.

Prepare the repository Preview lane and run the Phase 2 render corpus with:

```bash
./gradlew qaPreview
npm --prefix tools/ai run verify:phase2-render
```

`qaPreview` resolves the fixed counter target's Android runtime, worker-host, and variant-specific
runner classpaths before the separate verifier enters offline Gradle. The
generated-Preview distribution gate applies the same preparation boundary to
`:tools:ai-preview-harness`; neither offline tool invocation may fill a missing dependency cache.

The first render lane supports the compiled `samples.counter.CounterPreview` target, its declared
light/dark variants, and the catalog's fixed viewport, density, font scale, locale, and layout
direction. Requests cannot select a project, Gradle task, source path, worker class, dependency, or
output path. Discovery and render use fixed offline Gradle plans on JDK 21. The adapter validates
protocol identity, descriptor/variant identity, source containment, response correlation, exact
artifact filenames, symbolic-link absence, PNG chunk structure and dimensions, render-tree JSON,
hard byte limits, and a combined output fingerprint. Cached artifacts receive the same checks as a
new render; poisoned cache entries fail closed.

Project analysis accepts one absolute root, rejects path escape and all requested build execution,
never follows symbolic links, excludes generated/tool-owned trees and sensitive path families
before they consume traversal budgets, admits only Kotlin/Java, exact Gradle build/settings,
`libs.versions.toml`, and Android layout XML files, and enforces
fixed hard caps above request-level file, byte, depth, timeout, and output limits. Output truncation
does not return the oversized inventory. Without executing Gradle, the current analyzer derives
exact ViewCompose coordinates and current-bundle version disposition, governed imports, owning
artifacts and capabilities, Android SDK declarations, Preview sources, and Android XML or Jetpack
Compose migration candidates. Release `0.5.0` preserves that inventory and the legacy diagnostic
projection while adding the versioned `data.analysis` payload defined by
`contracts/project-analysis.schema.json`: active exact profile, bounded scan coverage, applicable
rule descriptors, immutable per-rule quality, typed findings, suppression audit, and explicit
unsupported syntax.

The first catalog enables only five deterministic high-confidence rules: unknown reserved-namespace
imports, unknown ViewCompose artifacts, missing exact owning-artifact declarations, literal
current-profile version differences, and exact unaliased `Image` calls without an explicit
`contentDescription` decision. Each rule has 25 positive and 50 eligible negative labeled
opportunities; the checked-in snapshot records 125/125 true positives, 0/250 false positives,
0/125 false negatives, and 25/25 explicit unsupported opportunities. Aliases, star imports,
wrappers, dynamic coordinates, malformed calls, and semantic inference do not become negative
evidence. Only the Image rule supports the reason-required next-construct directive
`viewcompose-ai:suppress-next`; suppressed findings remain auditable and are omitted from the legacy
projection. The analyzer does not claim transitive resolution, lifecycle/control flow, performance,
deprecation, migration fidelity, or source mutation.

Run the independent quality gate with:

```bash
npm --prefix tools/ai run verify:project-analysis
./gradlew verifyAiProjectAnalysis
```

Invoke the Phase 2 internal CLI by writing exactly one frozen request envelope to stdin:

```bash
npm --silent --prefix tools/ai run tool -- --pretty < request.json
```

It currently dispatches `get_api_reference`, `get_component_reference`, `search_component`,
`get_sample`, `validate_code` (`static` or `compile`), `render_preview`, `diagnose_layout`, and
`analyze_project`, plus `convert_xml_to_viewcompose` (`generate`, `compile`, or `render`). The
same envelope also exposes `convert_figma_to_viewcompose` (`inspect`, `generate`, or `verify`). The
request must name the exact `framework.versionLane` and
`framework.identity` from `generated/current-source/manifest.json`; input, output, and timeout
limits are mandatory and are propagated to the underlying adapter. Stdout contains only one JSON
result. Operational errors use stderr and exit code 2. The CLI accepts no project-selected command,
Gradle task, classpath, dependency coordinate, output directory, network endpoint, or credential.

Run the frozen deterministic retrieval corpus directly or through the root quality gate:

```bash
npm --prefix tools/ai run verify:phase3-retrieval
./gradlew verifyAiRetrieval
```

Every retrieval request selects `versionLane: "current-source"`; released lanes are not guessed.
`get_api_reference` requires one exact symbol, capability, or artifact identifier.
`get_component_reference` resolves overload parameters and defaults, artifact/capability versions,
applicable reviewed rules, and the declared sample; ambiguous receiver families require an exact
`symbolId` or receiver. `get_sample` preserves the distinction between compiled source and an
explicitly non-executable evidence outline. `search_component` supports bounded artifact, artifact
version, capability, and kind filters and uses a stable lexical score with deterministic tie breaks.
No retrieval result reads canonical source files outside the integrity-checked bundle.

Run the deterministic layout-diagnosis corpus directly or through the root quality gate:

```bash
npm --prefix tools/ai run verify:phase3-layout
./gradlew verifyAiLayoutDiagnosis
```

`diagnose_layout` accepts the same allowlisted target and bounded configuration as
`render_preview`; it never accepts a caller-selected render-tree path. After rendering, it reopens
only the derived content-addressed tree and rechecks every path segment, byte count, and SHA-256.
The tool maps Preview protocol v1 facts for zero size, clipping, text ellipsis, and text-content
clipping to stable source-aware codes. It also preserves bounded renderer warnings, returns at most
100 findings, and fails closed on an unknown diagnostic kind or changed evidence. A clean result
means only that this renderer reported no structured layout diagnostic or warning; it is not a
pixel, accessibility, overlap, or design-intent claim.

Run the bounded XML migration gates with:

```bash
npm --prefix tools/ai run verify:phase4-design-ir
JAVA_HOME=<jdk-21-home> npm --prefix tools/ai run verify:phase4-project-context
JAVA_HOME=<jdk-21-home> npm --prefix tools/ai run verify:phase4-layout-dependencies
JAVA_HOME=<jdk-21-home> npm --prefix tools/ai run verify:phase4-xml
JAVA_HOME=<jdk-21-home> npm --prefix tools/ai run verify:phase4-generated-preview
./gradlew verifyAiDesignIr verifyAiXmlProjectContext verifyAiXmlLayoutDependencies \
  verifyAiXmlMigration verifyAiGeneratedPreview
```

`convert_xml_to_viewcompose` accepts only the compatible frozen Android XML layout v1 and v2
subsets documented by `evaluation/fixtures/xml/subset-contract.json` and
`evaluation/fixtures/xml/subset-v2-contract.json`. Its arguments select exactly one input form:

- Source form supplies `source`, optional logical `path`, and `mode`; `render` also requires
  `previewBindings`.
- Project form supplies an absolute `projectRoot`, project-relative `layoutPath`, ordered
  `resourceRoots`, optional ordered `sourceRoots`, and `mode`; `render` also requires
  `previewBindings`.

Project form implements only the additional subset frozen by
`evaluation/fixtures/xml/project-context-contract.json`. It resolves default `string` and `dimen`
definitions plus explicit style-parent chains from the named roots and returns a bounded lexical
Kotlin/Java call-site inventory. It never chooses a build variant, runs inspected-project Gradle
logic, follows symbolic links, or claims call-site completeness. Qualified resources are inventory
evidence only. Formatted and empty strings, standard boolean string metadata, bare or `@style/`
parent names, dotted framework style parents, the standard tools namespace, and unrelated bounded
values declarations do not block analysis. Themes, aliases, resource conflicts, unsupported facts
on a referenced style, and unsafe or missing defaults fail closed. The returned `projectContext`
and migration report use project-relative paths and fingerprints and contain no raw application
source.

Project form also resolves the explicit-root layout graph frozen by
`evaluation/fixtures/xml/layout-dependency-contract.json`. Unqualified `@layout/name` includes use
the first declared default `layout/` root. Ordinary included roots remain nodes, while an included
`merge` root contributes its ordered children at the include position. Qualified Android, app, and
tools attributes on an ordinary include override the included root with source provenance; width
and height must be overridden together. Every graph edge and IR node retains its original
project-relative file and line. Source-only includes, standalone merge roots, missing layouts,
cycles, merge-root overrides, unsafe include attributes, symbolic links, and dependency ceilings
fail closed; the tool never performs AGP variant or resource merging.

Layout v2 adds `FrameLayout` as ordered-overlay `Box`, `ImageView` as `Image`,
`android:visibility`, non-negative integer-dp margins, preview-only `tools:` facts, and exact
LinearLayout cross-axis gravity. Ambiguous physical/relative margin combinations and gravity that
also changes main-axis arrangement remain unsupported. Drawable references become caller-owned `ImageSource` parameters; the tool
does not invent an `R` class or resource ID. Image descriptions must be a non-empty literal, a
string resource, or explicit `@null` decoration. Omission returns
`VC-AI-XML-ACCESSIBILITY-REQUIRED` and no Kotlin. `fitCenter`, `centerCrop`, `fitXY`, and
`centerInside` map to the corresponding ViewCompose image scales. Other image attributes and scale
types remain unsupported.

`generate` parses the selected source into typed Design IR and returns deterministic ViewCompose
Kotlin plus resource/state bindings and a mandatory call-site review checklist. It never invokes
Gradle. `compile` performs the same steps and then enters the fixed hermetic compiler; callers must
select this deeper mode explicitly. `render` accepts only Kotlin emitted by that same conversion,
requires one explicit ordered value for every generator-reported parameter, creates a deterministic
zero-argument Preview wrapper, and uses only `:tools:ai-preview-harness`. The request, generated
Kotlin, wrapper, framework bundle, configuration, compiler lane, and render lane are
content-addressed. The harness is offline and cannot select or execute the inspected project's
build, task, dependencies, resources, scripts, or output paths.

The generated migration report requires the standard Activity/Fragment `setUiContent` host or a
low-level `renderInto` integration wrapped in `AndroidResourceEnvironment(container.context)`, with
the returned `RenderSession` disposed by the host lifecycle. Its call-site review also requires
an explicit `capability-probe`, `subtree`, or `whole-screen` intent before editing. Whole-screen
intent must account for root chrome, scrolling, overlays, native SDK boundaries, state, navigation,
animation, application-level lifecycle callbacks that query or mutate the root, and included
layouts; unsupported conversion cannot silently narrow it. Delivery uses a
migrated/native-boundary/retained/blocked/unverified coverage ledger, and a hidden legacy copy keeps
whole-screen completeness at `not-proven`. UI-local transient state uses `remember` and
`mutableStateOf`; ViewModel-owned business state under the standard host uses ViewCompose
`viewModel()` and `collectAsStateWithLifecycle()` without a second writable state holder.
For an explicitly embedded boundary, the review requires caller-owned dynamic state to retain one
session, store the latest immutable snapshot, render each accepted update on the Android main
thread, preserve native siblings and side effects outside the selected container, stop updates
before teardown, and test initial, later, and completion or navigation states. Generated Preview
v1 supports exact `String` values, fresh `TextFieldState` values with explicit
initial text, and exact embedded PNG bytes for `ImageSource`. An embedded image provides canonical
base64, decoded byte count, SHA-256, and dimensions; the adapter validates bounded PNG chunks and
CRC values, then stages one immutable tool-owned `R.drawable` resource by full hash. It accepts no
asset path, URL, URI, project resource ID, XML/vector drawable, alternate media type, or network
load. Missing, extra, duplicate, reordered, source-mismatched, type-mismatched, or asset-invalid
bindings fail before Gradle. A successful render returns the request, generated-source, wrapper,
asset, PNG, render-tree, render-output, and layout-comparison fingerprints at `compared` evidence
after every required comparison check passes. Custom Views, Data Binding, unknown
attributes/elements/namespaces, unsupported values, `DOCTYPE`/entities, malformed XML, duplicate
IDs, and limit violations return localized diagnostics and no Kotlin.
String resources remain explicit caller `String` bindings, drawable resources remain caller
`ImageSource` bindings, and `TextFieldState` remains caller-owned; the tool does not invent
listeners or rewrite ViewBinding/application call sites.

Generated layout comparison v1 accepts only the exact Design IR and content-addressed render tree
produced inside the same conversion request. It reopens and hashes the render tree, requires unique
normalized node keys, and checks observable structure and semantics plus zero-tolerance integer
geometry for declared dp, match-parent, padding, containment, and column order in the single frozen
Preview configuration. It permits only the current one-child `TextField` wrapper. A mismatch
returns reason-coded findings and retains only `rendered` evidence. Placeholder rendering,
state/event behavior, traversal, style, typography, pixels, touch targets, and other device
configurations remain explicit non-claims.

Offline Figma import v1 is implemented as the public `convert_figma_to_viewcompose` tool. It
accepts only strict, self-contained `viewcompose-figma-export/1` JSON from a caller-controlled or
separately reviewed offline adapter. The package includes no Figma login, access token, REST client,
plugin runner, `.fig` parser, URL fetch, provider adapter, or source-write authority. The importer
rejects duplicate JSON keys, active or credential-shaped data, URLs, unsafe paths, changed asset
bytes, invalid media signatures, undeclared references, cycles, detached nodes, and bounded-size
violations before generation.

`inspect` emits Design IR v2 with exact document/revision identity, privacy declarations,
component/variant/token/style/font lineage, resource identities, a decision ledger covering every
declared fact, explicit unsupported records, and no embedded asset bytes. `generate` requires one
root and no error-level unsupported decision, then lowers the accepted non-wrapping
Row/Column/Box, generic-system-font Text, solid-color, and explicitly accessible redistributable PNG
subset into deterministic virtual Kotlin and resource files. `verify` reuses the packaged Maven
compiler and generated Preview profile, then compares structure, semantics, geometry, and assets.
Style remains incomplete, and pixel/perceptual categories remain not applicable because no trusted
Figma reference render is accepted. A compared result therefore cannot be described as visual or
pixel parity.

The unpublished `0.8.0` candidate adds an official-design-context branch to the distributed
`viewcompose-import-figma` Skill without changing that converter contract. When the coding client
has separately obtained official Figma reference code, a screenshot, and temporary asset links,
the Skill requires it to freeze the screenshot and complete asset set locally with hashes and
redistribution decisions before the links expire. Truncated asset lists are completed through
smaller explicit selections or reported as missing; quota failure stops the path.

That attended path now selects its dependency lane before implementation. Ordinary consumer work
uses exact compatible published Artifact versions; an explicit checkout evaluation binds both the
AI tools and a Gradle composite build to the same checkout. A uniquely identified same-revision
local snapshot is the fallback when composite substitution is unsuitable. Because Artifacts are
independently versioned, no umbrella version establishes which dependency is latest.
For Android assets, original SVG bytes remain evidence and compatible vectors are converted
mechanically with the Android SDK only after feature classification. Flat solid single- or
multi-color path artwork stays VectorDrawable. Filters, blur, artwork shadows/glow, masks,
gradients, patterns/textures, embedded raster images, blend modes, unoutlined text, and unsupported
strokes select raster output even when a converter exits successfully. Ordinary component shadows
remain Android shape/elevation. Complex UI artwork with alpha prefers lossless WebP, exact PNG or
9-patch requirements use PNG, and photographic/textured content may use lossy WebP only with an
explicit quality threshold. Every raster uses a density-qualified directory and sufficient pixels
(`xxhdpi` requires at least 3x intrinsic dimensions); 1x files in unqualified `drawable/` are
rejected.

The official response remains untrusted reference evidence and is never passed to
`convert_figma_to_viewcompose` or parsed as a deterministic design tree. With an accepted privacy
decision, the Skill routes the frozen PNG through `prepare_screenshot`, provider-neutral external
inference validation and typed resolution, then screenshot generation. Exact downloaded assets
enter the consumer only through an explicit attended edit followed by the real project build and a
named device flow. This path is labeled **reference-assisted, attended adaptation** and does not add
a credentialed connector, provider adapter, direct Figma conversion, deterministic reconstruction,
or visual-parity claim.

Official Figma PNGs commonly pair a valid `sRGB` chunk with the redundant 4-byte
`gAMA=45455` marker. The `0.8.0` preprocessor accepts only that exact pair, validates its placement,
CRC, uniqueness, and value, and strips the ancillary declarations from canonical output without
changing pixels. Standalone, conflicting, malformed, duplicated, or misplaced gamma declarations
remain unsupported or invalid.

Screenshot preprocessing v1 is implemented as the public `prepare_screenshot` tool. It accepts only one
embedded, canonical-base64 PNG with declared byte count, SHA-256, dimensions, density, font scale,
locale, layout direction, color space, alpha mode, orientation, system-bar insets, and source-pixel
crop. It accepts no path, URL, URI, credential, network transfer, or provider execution. A completed
privacy review is mandatory; provider transfer and persistence are false, logs are metadata-only,
and sensitive content is removed only through explicit caller rectangles in cropped-output pixel
coordinates. The deterministic output strips ancillary PNG metadata, keeps 8-bit straight-alpha
sRGB RGBA. Outputs above 4,096 decoded bytes use Paeth filter type 4 and the repository-owned
`fixed-huffman-distance-one-v1` DEFLATE encoder so native zlib versions cannot change large-image
identity; smaller fixtures retain the frozen filter-0/zlib-level-9 encoding. Every result carries
exact content and canonical-result
fingerprints. The adapter reproduces the checked-in crop-and-redaction golden, decodes PNG filter
types 0 through 4, and fails closed on changed identity/CRC, unsupported PNG format, invalid bounds,
external references, provider transfer, limits, and cancellation. It does not infer UI, call a
model, or convert the image to Design IR.

Screenshot-to-Design-IR inference v1 keeps generation provider-neutral and exposes no model or
provider adapter. The public `validate_screenshot_inference` tool is an offline import boundary for
an externally produced raw result. It accepts the original `prepare_screenshot` request, a compact
inference declaration, and the raw result; the adapter reruns deterministic preprocessing and
reconstructs the exact inference request, so callers do not duplicate the preprocessed PNG in the
tool input. It then checks every schema, fingerprint, lineage link, approved-input identity,
node/evidence region, confidence-specific question, forbidden default, unsupported semantic, and
authorization record before importing Design IR. A caller path, URL, URI, credential, changed
preprocessing identity, invented behavior or expression, or unreviewed provider transfer fails
closed. Unknown text, state, resources, behavior, and accessibility remain placeholder bindings,
blocked unsupported semantics, and explicit questions; code generation stays disabled while any
blocking question exists. Provider-produced results additionally require an immutable provider and
model identity plus an explicit consent receipt bound to the exact preprocessed input and approved
purpose. The validator selects or executes no provider, opens no network connection, and persists
neither the screenshot nor the raw inference result.

Screenshot inference resolution v1 is implemented as the public `resolve_screenshot_inference`
tool. It accepts one unchanged `validated-screenshot-inference` import and typed human answers bound
to its exact validation identity, question ID, node, pixel region, required action, reviewer, and
review receipt. Content decisions may set only literal, input-profile, or caller-owned state values;
behavior decisions name caller callback bindings without callback source. Accessibility review
records role, label source, traversal position, and decorative status for every node, and the
adapter persists all of those decisions in Design IR. Expressions, guessed resources, unknown or
moved questions, changed lineage, incomplete coverage, incompatible component fields/events, and
partial accessibility review fail closed. The resolved golden has no remaining questions,
unsupported semantics, or placeholder bindings, so it becomes eligible for a future
screenshot-specific generator. That eligibility is not a compilation, render, or visual-parity
claim. The adapter calls no provider, opens no network connection, and executes no answer content.

Screenshot Kotlin generation v1 is implemented as the public `generate_screenshot_viewcompose`
tool. It accepts only a
resolved screenshot inference result whose exact result and Design IR fingerprints match the
request and whose mechanical code-generation gate is true. The frozen mapping turns caller-owned
text state into `TextFieldState`, keyboard actions into
`(TextFieldImeAction) -> Boolean`, focus changes into `(Boolean) -> Unit`, and button clicks into
`() -> Unit`; it never accepts callback source, expressions, or guessed resources. Component roles
and visible labels use the real `Button`, `TextField`, and `Text` behavior. Because ViewCompose has
no public traversal-index modifier, the report preserves every reviewed accessibility decision and
requires the resolved ascending traversal to equal generated hierarchy order instead of inventing
an API. The exact wireframe Kotlin golden compiles in the pinned JDK 21/Kotlin UI Foundation lane.
`generate` mode returns deterministic static source and its complete mapping report; `compile` mode
passes only that source and the fixed artifact/capability selection to the hermetic compiler.
`render` mode requires the exact explicit Preview bindings and enters the fixed packaged
released-artifact Layoutlib harness. `compare` mode performs that same render and then reopens only
its verified render tree, maps the exact resolved Design IR, and upgrades evidence to `compared`
only when every supported check passes. `compare-pixels` additionally requires one canonical screenshot
preprocessing request/result pair and runs only after the semantic and structural comparison
passes.

The screenshot generated-Preview implementation identifies `sourceKind: "screenshot"`, uses the dedicated
`GeneratedScreenshotPreview` target and `AI/Screenshot` group, and requires the exact state/event
parameter order reported by the screenshot generator. `TextFieldState` receives only explicit
initial text; `() -> Unit` and `(Boolean) -> Unit` receive fixed no-op callbacks; and
`(TextFieldImeAction) -> Boolean` receives one explicit Boolean return. No binding accepts lambda
source or project code. Missing, reordered, source-mismatched, type-mismatched, or source-bearing
callbacks fail before the fixed Preview harness can run. Successful rendering returns exact
generated-source, wrapper, PNG, render-tree, and aggregate output fingerprints at `rendered`
evidence. Screenshot layout comparison v1 exposes that next evidence boundary: the accepted
resolved Design IR and render tree must match all 27 supported
identity, structure, semantic, and containment/order checks before evidence may become `compared`.
Changed text or structure returns category-specific diagnostics and keeps the accepted render
fingerprint rather than producing an aggregate score. The comparator deliberately excludes the
text-field placeholder, source screenshot regions, exact
source geometry, pixels, style, typography, accessibility traversal, state mutation, and event
behavior because the current evidence cannot compare them.

Screenshot pixel comparison is implemented as the public `compare-pixels` mode. Its eligibility
gate requires a reproducible canonical screenshot reference with no redactions, a full viewport
crop, exact dimensions and device configuration, and a passing semantic/structural comparison from
the same render. It reopens the contained rendered PNG, verifies its byte identity, strictly decodes
both images as bounded non-interlaced 8-bit RGBA, and reports exact pixel ratio, mismatched pixels,
RGBA mean absolute error, RGBA root mean square error, and maximum channel delta separately. The
same zero-tolerance pass emits a separate content-addressed localization result with the global
mismatch bounds, deepest-containing Design IR node ownership, stable depth/ID tie-breaking, and
an explicit count for pixels outside every mapped node. Bounds use left/top inclusive and
right/bottom exclusive viewport coordinates. Localization does not infer a source patch or repair
value from a pixel position. The
checked-in 16×24 inference wireframe is intentionally ineligible because it does not share the
1079×2339 render viewport or density and contains a redaction. No aggregate or perceptual
score is produced.

Attended screenshot source repair is exposed as the fifteenth public tool,
`prepare_screenshot_repair`, plus the separate `viewcompose-repair` executable. The MCP tool can
evaluate the six-gate baseline/candidate evidence, reproduce one single-property rollback proposal,
and prepare one inert content-addressed request. It never writes project source. The executable
shows the complete bounded diff and requires the controlling terminal to type the exact request
suffix before applying one generated Kotlin literal `text` or `hint` span. It stores owner-only
recovery bytes outside the project, uses no-follow beneath-root directory-handle replacement,
persists hash-chained journals and immutable receipts, and reruns static, compile, Preview,
semantic/geometry, and eligible pixel evidence against the committed bytes. Validation failure
does not roll back automatically. `recover` reconciles an interrupted transaction, while explicit
`rollback` has a second terminal confirmation and refuses later user edits. No MCP call, `--yes`,
stdin value, environment variable, token, or reusable grant can authorize a source write.

Bounded screenshot repair has a provider-offline internal orchestrator but is not yet a public tool
mode. It allows at most five reason-coded attempts over typed Design IR patches and evaluates
candidates in fixed `safety` → `compilation` → `render` → `semantics` → `structure` →
`exact-pixels` order. A
candidate cannot be accepted if it regresses a previously passed gate, repeats a candidate or change
fingerprint, or fails to strictly improve the first failing gate. Pixel evidence cannot override an
earlier failure, thresholds and references cannot be relaxed automatically, and exhaustion returns
a structured incomplete result instead of claiming convergence. Arbitrary Kotlin/project edits,
provider calls, network access, perceptual scoring, and accessibility completeness are outside this
contract.

The orchestrator accepts only bounded `replace-field`, `replace-modifier-argument`,
`replace-node-kind`, or `reorder-children` operations. It rejects executable Design IR values,
duplicate operation targets, oversized candidates, invalid or repeated fingerprints, and candidate
evidence that runs a later gate after an earlier failure. The internal patch applier binds each patch
to an exact resolved screenshot Design IR fingerprint, requires existing nodes/fields/modifier
arguments or an exact child permutation, rejects no-op operations, and revalidates the complete
candidate before publishing its canonical fingerprint. The internal candidate evaluator rebinds the
patched IR to a content-addressed generation request, runs the hermetic released-artifact compiler
and Preview as separate gates, categorizes semantic versus structural checks from the accepted render,
and enters exact pixels only after both categories pass. Each accepted candidate is also retained
inside one evaluator session as a bounded, immutable, content-addressed evidence record containing
the exact Design IR, candidate evaluation, gate diagnostic codes, structured layout/pixel
comparisons, and bounded pixel localization. The record excludes generated Kotlin and PNG bytes,
and callers receive clones rather than mutable session state. The internal proposal boundary now
accepts only two complete content-addressed records from the same base resolution and exact pixel
reference. No MCP/CLI caller can activate repair yet.

Screenshot repair proposal v1 implements one deliberately narrow mode: roll one changed
`properties` field back to the exact typed value retained by an integrity-verified, strictly better
baseline candidate. The proposer verifies the evidence and every nested Design IR, layout, pixel,
localization, gate, lineage, and exact-reference binding before inspecting differences. The current
candidate must pass safety, compilation, render, semantics, and structure; fail exact pixels on the
same denominator; localize at least one mismatched pixel to the changed node; and differ from the
baseline in exactly that one non-expression field. Localization never supplies a value. Novel
mismatches, multiple field changes, unlocalized changes, modifier/structure/behavior changes, and
caller-supplied targets return no eligible proposal. The real `Hello` regression produces the
baseline `Welcome` patch, which then passes the typed applier and all six released-artifact gates with
zero mismatched pixels. This remains an internal verifier capability; no CLI/MCP repair mode is
activated.

Screenshot repair authorization v1 is implemented as an internal validator before the proposer can
enter an execution workflow. It requires two separate purpose-bound attestations: an identified
reviewer accepts one exact baseline evidence fingerprint at one immutable Git commit after visual
and semantic review, and an identified approver binds one exact proposal, current evidence, and
change fingerprint to a single application with unattended execution disabled. The same record
also binds the canonical pixel-reference identity and denies credentials, provider calls, network
access, and non-metadata logs. The validator re-runs the bounded proposer over the complete baseline
and current evidence, requires the supplied proposal to reproduce exactly, validates both
attestations and their content addresses, and returns a separate validation result whose policy fixes
`executionAuthorized` to `false`. Review receipt values are opaque content addresses; v1 does not
authenticate a person or receipt, decide whether the baseline is trustworthy, provide revocation,
or execute the patch. Those remain host responsibilities.

Screenshot repair host grant v1 implements the internal trust callback without activating repair
execution. A grant request binds the exact validated authorization, evidence, proposal, change,
pixel reference, candidate Design IR, and immutable baseline source revision. The adapter accepts
only a direct host handle registered in process; its callback is retained privately, so serializing
the handle loses all authority. Files, stdin, CLI or MCP arguments, and network payloads cannot
inject a decision. The adapter validates the decision schema, content address, trust domain,
reviewer and receipt identities, active revocation records, unique host proof receipts, atomic
single-use reservation, and complete repair lineage before returning a grant. A file-backed test
host proves concurrent and cross-instance replay denial through one exclusive durable reservation.
The checked-in grant remains synthetic, credentials remain out of band, and there is no production
host integration, patch executor, public repair mode, or unattended execution.

Screenshot repair execution outcome v1 now has an internal attended executor without public
activation. The host-grant adapter marks only its direct returned object with a private process-local
capability; serialization loses that authority, and consumption is atomic and single use. The
executor accepts exactly that grant, its bound input Design IR, and the exact authorized typed patch,
then applies only an in-memory Design IR change. It sends a fingerprint-only draft to a separately
registered trusted-host terminal callback and exposes an applied outcome only after the returned
receipt passes schema, integrity, lineage, reservation, trust-domain, and effect checks.

Every `applied`, `failed`, `cancelled`, or `indeterminate` outcome consumes attempt one of one and
forbids reuse or retry. Only `applied` with a `committed` effect exposes the result Design IR and
typed-patch output fingerprints; failure and cancellation expose no output. The trusted host may
downgrade an uncertain effect to `indeterminate`. If the callback fails or returns an invalid
receipt, the adapter returns a schema-checked non-authorizing recording failure with unknown effect,
no output, and no retry. Persistent source writes, raw Design IR transport to the host, caller-
supplied outcomes, public mode, credentials, providers, and tool network access remain forbidden.
A production durable terminal store, atomic effect/receipt persistence, authentication, recovery,
and CLI/MCP repair activation remain future host responsibilities.

The package also includes a local file-backed terminal reference store for the internal callback.
It requires an explicit private `0700` directory, writes a complete `0600` temporary record, calls
`fsync`, and publishes it without overwrite through one atomic hard link. Repeating the same draft
returns the exact existing outcome; a conflicting draft for the reservation fails closed and never
replaces it. A new store instance can reconcile the outcome read-only by reservation receipt, with
schema, fingerprint, file type, permissions, trust-domain, and receipt binding revalidated and no
patch re-execution. This reference store provides deterministic local durability, not reviewer or
receipt authentication, multi-host consensus, arbitrary-filesystem portability, or a production
recovery service.

Applied-result handoff v1 is implemented internally without public activation. It retains only the
exact process-local Design IR produced by a successful attended patch when the original trusted
host also supplies direct read-only reconciliation. Before delivery it reopens and exactly
revalidates the durable terminal record, then returns one immutable content-addressed receipt beside
the same frozen Design IR object. Successful delivery clears the retained result reference and is
single use under concurrency. Serialized outcomes or host handles, non-applied states, receipt or
result drift, non-durable hosts, duplicate delivery, result persistence, application source writes,
and public CLI/MCP repair remain rejected.

Run the local MCP server and its protocol/parity gate with:

```bash
npm --silent --prefix tools/ai run mcp
npm --prefix tools/ai run verify:phase3-mcp
npm --prefix tools/ai run verify:phase5-screenshot
npm --prefix tools/ai run verify:phase5-screenshot-inference
npm --prefix tools/ai run verify:phase5-screenshot-resolution
npm --prefix tools/ai run verify:phase5-screenshot-generation
npm --prefix tools/ai run verify:phase5-screenshot-render
npm --prefix tools/ai run verify:phase5-screenshot-comparison
npm --prefix tools/ai run verify:phase5-screenshot-pixel-comparison
npm --prefix tools/ai run verify:phase5-screenshot-repair
npm --prefix tools/ai run verify:phase5-screenshot-repair-candidate
npm --prefix tools/ai run verify:phase5-screenshot-repair-proposer
npm --prefix tools/ai run verify:phase5-screenshot-repair-authorization
npm --prefix tools/ai run verify:phase5-screenshot-repair-host-grant
npm --prefix tools/ai run verify:phase5-screenshot-repair-execution-outcome
npm --prefix tools/ai run verify:phase5-screenshot-repair-applied-result-handoff
./gradlew verifyAiMcp
./gradlew verifyAiScreenshotPreprocessing
./gradlew verifyAiScreenshotInference
./gradlew verifyAiScreenshotResolution
./gradlew verifyAiScreenshotGeneration
./gradlew verifyAiScreenshotRender
./gradlew verifyAiScreenshotComparison
./gradlew verifyAiScreenshotPixelComparison
./gradlew verifyAiScreenshotRepair
./gradlew verifyAiScreenshotRepairCandidate
./gradlew verifyAiScreenshotRepairProposer
./gradlew verifyAiScreenshotRepairAuthorization
./gradlew verifyAiScreenshotRepairHostGrant
./gradlew verifyAiScreenshotRepairExecutionOutcome
./gradlew verifyAiScreenshotRepairAppliedResultHandoff
```

The preferred protocol follows the
[MCP `2026-07-28` specification](https://modelcontextprotocol.io/specification/2026-07-28): clients
may call `server/discover` and every request must carry `io.modelcontextprotocol/protocolVersion` and
`io.modelcontextprotocol/clientCapabilities` in `params._meta`. For clients that have not yet
migrated, the same process accepts only the frozen `2025-11-25` `initialize`/`initialized`
lifecycle; it never silently downgrades either era. `tools/list` returns fifteen tools in stable
order: the four retrieval tools, `validate_code`, `render_preview`, `diagnose_layout`, and
`analyze_project`, followed by `convert_xml_to_viewcompose`, `convert_figma_to_viewcompose`,
`prepare_screenshot`, and `validate_screenshot_inference`, then `resolve_screenshot_inference` and
`generate_screenshot_viewcompose` and `prepare_screenshot_repair`.

Every `tools/call` creates the same immutable request envelope used by the CLI. MCP returns that
provider-neutral result unchanged as `structuredContent` and as serialized text for compatibility.
Tool argument failures remain actionable tool errors, while malformed requests and unknown tools
remain JSON-RPC errors. Progress is emitted only for a caller-provided token. Cancellation aborts
the underlying bounded execution and suppresses every later response or progress message. The
stdio boundary accepts at most 4 MiB per message and four concurrent calls, writes only MCP JSON to
stdout, uses content-free stderr diagnostics, and opens no socket. The source-tree commands above
remain the contributor entrypoints; the versioned local distribution below is the consumer
boundary.

## Consumer Agent workflows

Eight client-neutral consumer skills live below `skills/`:

- `viewcompose-api-reference` retrieves exact APIs and compiled samples without writing files.
- `viewcompose-create-screen` retrieves before implementation and requires compile-backed delivery.
- `viewcompose-convert-xml` prefers explicit project evidence when a layout lives in the scoped
  project, preserves standalone pasted-source migration, requires compile-backed integration, and
  uses generated render mode only with exact explicit bindings.
- `viewcompose-import-figma` audits one offline export before deterministic generation and reports
  each compile, Preview, comparison, and unsupported-evidence boundary independently.
- `viewcompose-review` keeps review read-only unless the caller also asks for a fix.
- `viewcompose-repair-screenshot` separates MCP evidence preparation from attended transactional
  source apply, recovery, and explicit rollback.
- `viewcompose-debug-layout` uses only allowlisted Preview and structured layout evidence.
- `viewcompose-validate` requires hermetic compilation and renders only covered allowlisted targets.

Each folder is independently installable and contains only `SKILL.md`; the repository does not add
provider-specific metadata or root aliases. `skills/manifest.json` freezes required and conditional
tools, evidence bounds, mutation policy, exact version selection, and the repeated-diagnostic stop
condition. These skills orchestrate the existing deterministic tools; they do not contain a second
API reference, execute a project-selected build, add conversion claims, or grant project writes
beyond the user's request.

Run the workflow contract gate with:

```bash
npm --prefix tools/ai run verify:phase3-workflows
./gradlew verifyAiConsumerWorkflows
```

The gate checks the frozen eight-workflow denominator, known tool names, evidence ordering, stable
skill paths and frontmatter, safety boundaries, path containment, provider neutrality, and a 16 KiB
entrypoint limit.

## Common AI agent onboarding

The current repository source packages an unpublished `0.8.0` candidate. Public consumers must
continue using the immutable `0.7.0` selector until `0.8.0` is published and independently
reproduced; contributor validation may use only the locally built `0.8.0` archive.

The package exposes one client-neutral lifecycle command for Codex, Claude Code, and Cursor. The
primary consumer path is one exact-version transactional operation run from the physical project
root:

```bash
npx --yes @viewcompose/ai-tooling@0.7.0 init --client <codex|claude-code|cursor>
```

`init` merges only the `viewcompose` MCP entry into `.codex/config.toml`, `.mcp.json`, or
`.cursor/mcp.json` and copies the eight exact canonical `SKILL.md` files. Codex and Cursor use
`.agents/skills`; Claude Code uses `.claude/skills`. All configuration and Skill surfaces are
preflighted before writes; atomic configuration replacement and Skill rollback prevent a partial
install. Existing unrelated JSON/TOML content is preserved. Exact reinitialization is idempotent,
while invalid JSON, conflicting MCP definitions or Skill bytes, relative roots, symbolic-link
boundaries, unknown clients, and implicit home-directory selection fail closed. The npx package is
copied transactionally into a content-addressed user cache before configuration; generated MCP
paths never depend on npm's ephemeral extraction directory. An explicit physical
`--project-root` remains available for automation.

Inspect the installed state and its honest capability boundary with:

```bash
npx --yes @viewcompose/ai-tooling@0.7.0 doctor --client <codex|claude-code|cursor>
```

The default result is `project-bound-ready` when the exact configuration and Skills are present,
JDK 17 or 21 is available, Android SDK platform 36 is installed, and the exact project root is
trusted when Codex is selected. Parent-directory trust does not satisfy that Codex check. The
package diagnoses trust from the user configuration but never grants it. Knowledge/generation and
compilation/Preview/layout readiness are reported separately, and `init` includes this diagnosis in
its own result. `VIEWCOMPOSE_PROJECT_ROOT` is always bound to the physical consumer root; an
optional `VIEWCOMPOSE_SOURCE_ROOT` remains only for contributor compatibility. The installed
package does not infer either root from parent directories.

`uninstall` removes only an exact package-owned MCP definition and exact canonical Skill bytes. It
preserves unrelated configuration and fails closed after user edits. `config` and `install-skills`
remain lower-level compatibility commands; they are not the public quick-start path. None of these
commands authenticates or launches a proprietary client or opens a network connection.

Run the dedicated gate with:

```bash
npm --prefix tools/ai run verify:phase3-agent-clients
npm --prefix tools/ai run verify:bootstrap-adoption
./gradlew verifyAiAgentClients
```

## Release distribution

Build the dependency-free npm tarball and its deterministic sidecars with:

```bash
npm --prefix tools/ai run package:distribution
```

The unpublished `0.8.0` candidate includes bounded process-tree completion after integration with
the latest main branch, superseding the audit's initial local `0.7.1` candidate. Its package,
bootstrap, adoption, and release contracts retain the upstream `0.8.0` identity. Public installation
instructions continue to name `0.7.0` until the separate release workflow publishes and verifies
the new package.

The command writes an ignored `tools/ai/build/distribution/` directory containing the `.tgz`, an
exact per-file `manifest.json`, and `SHA256SUMS`. The package contains the fifteen-tool CLI/MCP core,
the `viewcompose-agent` onboarding command, `viewcompose-repair`, eight consumer skills, the immutable Knowledge Bundle, the
consumer execution contract, a content-addressed Gradle harness and wrapper, an SPDX 2.3 package
record, the MIT license, and a reviewed empty runtime-dependency license inventory. The license
inventory records the distributed Gradle Wrapper as an Apache-2.0 development tool. The package
contains no `node_modules`, Android SDK, JDK, provider adapter, network listener, or model.

Verify reproducibility, inventory, offline lifecycle, installed CLI compilation, and both supported
MCP protocol versions with:

```bash
JAVA_HOME=<jdk-21-home> npm --prefix tools/ai run verify:phase3-distribution
./gradlew verifyAiDistribution
./gradlew verifyAiToolingRelease
```

The public consumer launches the exact npm version, which remains provenance-bound to the matching
immutable GitHub Release:

```bash
npx --yes @viewcompose/ai-tooling@0.7.0 init --client <codex|claude-code|cursor>
```

Install and uninstall one exact local artifact in an isolated prefix without contacting a registry:

```bash
npm install --global --prefix <install-prefix> --offline --ignore-scripts \
  tools/ai/build/distribution/viewcompose-ai-tooling-0.8.0.tgz
<install-prefix>/bin/viewcompose-mcp
npm uninstall --global --prefix <install-prefix> --offline --ignore-scripts \
  @viewcompose/ai-tooling
```

All knowledge, static, analysis, XML, Figma, and screenshot-generation modes need no ViewCompose source
checkout. Compile-mode `validate_code` and the compile/render/compare modes owned by XML and
Figma/screenshot generation use the packaged Gradle 9.3.1 harness, exact released ViewCompose Maven
coordinates, AGP 9.1.1, Kotlin 2.2.10, Android 36, and JVM target 11. JDK 17 or 21 and SDK platform 36
are host prerequisites. The first request may resolve the pinned Gradle distribution and Maven
dependencies within one fixed five-minute execution window; subsequent requests use the
integrity-checked OS user cache. That execution-cache root is stable across compatible tooling
upgrades, while each entry remains content-addressed by its Knowledge, Harness, source, and lane
identity. The consumer root is read-only and its wrapper, settings, plugins, tasks, and build
scripts are never executed. Direct
`render_preview` and `diagnose_layout` still require a separately allowlisted fixed target; generated
XML, Figma, and screenshot results expose their own Preview and layout-diagnosis evidence. The package never
searches arbitrary parent directories or silently upgrades static evidence.

In this checkout, a generated Preview can run first on a new machine. It creates the missing
execution directories inside the operating system's user cache without requiring a previous
compile request. Each tool-owned directory is checked before staging. A symbolic link or
different bytes at an immutable input still stop the request before rendering.

Release `0.2.0` packaged only `current-source` knowledge and remains historical evidence; never
infer released-project compatibility for it. Release `0.3.0` introduced explicit released
framework profiles. Release `0.4.0` introduced the durable npm bootstrap, but its three named
binaries left npm without a default executable for the documented shorthand. Release `0.4.1`
retains the exact framework profile and adds the package-name `ai-tooling` alias for the existing
transactional Agent entry point. Release `0.5.0` retains that onboarding contract and adds the
versioned high-confidence project-analysis payload, rule catalog, quality snapshot, unsupported
coverage, and installed-package verification.
Release `0.6.0` retains that analyzer and adds the strict offline Figma import, Design IR v2,
deterministic Kotlin/PNG generation, bounded Preview/layout verification, and seventh consumer
Skill. It does not add a Figma credentialed connector or visual-parity claim.
Release `0.7.0` retains those contracts and adds attended, transactional screenshot repair for one
generated literal property. Its MCP surface remains source-read-only; only the separate terminal
command can apply or explicitly roll back exact content-addressed bytes.
The unpublished `0.8.0` candidate retains that boundary and adds the field-trial fixes for qualified
ordinary-root include overrides, preview-only `tools:` attributes, non-negative dp margins, exact
LinearLayout cross-axis gravity, unrelated resource-value parsing, and the embedded-host environment
checklist. It also rejects transient Node runtime persistence, aligns MCP server identity, applies a
source/config analysis allowlist, compiles the Material 3 onboarding path, and carries reproducible
device-regression checks in the three existing-screen Skills. It is not a public capability until
the protected release and reproduction gates pass.

`framework-project-profile.mjs` is the dependency-free read-only detector for that boundary. It
accepts exact Gradle coordinate literals, used default version-catalog libraries/bundles, and
dependency lock records; distinguishes a dependency-free project from imports with missing
identity; and returns `resolved`, `empty`, `unresolved`, or `conflict` without executing consumer
Gradle.

The package generates a consumer-selectable `released` Knowledge Pack from immutable
per-Artifact publication history. Its content-addressed framework profile records 38 published
coordinates; 30 own machine-readable API knowledge. `viewcompose-agent init` detects the consumer
Artifact subset before any project write, selects only an exact released profile, and stores
`VIEWCOMPOSE_FRAMEWORK_PROFILE` in the MCP entry. Knowledge retrieval, static validation, project
analysis, generated Kotlin compilation, and generated Preview requests then load that same bundle.
An empty project selects the index's newest stable profile; unresolved, conflicting, and unsupported
dependencies fail before configuration or Skill bytes change. Source-bound contributor profiles
select `current-source` explicitly. `viewcompose-agent upgrade` detects the project before Release
selection, skips incompatible newer versions, verifies the immutable Release inventory, supported
contract majors, Manifest, `SHA256SUMS`, archive size, and SHA-256, installs to a content-addressed
side-by-side directory, and migrates exact managed configuration plus unchanged Skill bytes with a
recoverable journal. An injected interruption rolls back the old integration, while an unsupported
project or user-edited surface fails before replacement.

AI package changes also enter `.github/workflows/ai-tooling-adoption.yml`, whose Linux, macOS, and
Windows jobs verify all three clients from fresh paths containing spaces and non-ASCII characters,
including npx cache deletion, durable MCP handshake, idempotence, and uninstall.
The packed adoption command passes the archive directly to npm as the package spec, matching the
public `npx @viewcompose/ai-tooling@<version> ...` executable-inference path; it does not name
`viewcompose-agent` explicitly. This makes the default-bin contract part of every platform gate.
Tags matching
`ai-tooling-v*` enter `.github/workflows/ai-tooling-release.yml`. The workflow validates
the tag against the frozen release contract, repeats the complete distribution gate from a clean
checkout, refuses an existing Release, creates GitHub build-provenance attestations for the exact
tarball, manifest, and checksum list, and then publishes those three assets. It never publishes a
mutable `latest` selector. The package layout follows npm's tarball installation contract, and its
SBOM uses the
[SPDX 2.3 specification](https://spdx.github.io/spdx-spec/v2.3/).

npm required an existing package identity before Trusted Publishing could be configured. The
one-time bridge therefore derived the complete `0.4.0-bootstrap.0` prerelease from the frozen stable
tarball, reproduced its transformed tree and archive, completed an MCP handshake, and published it
from protected default-branch
[run `33461590751`](https://github.com/ViewCompose/ViewCompose/actions/runs/33461590751). npm
accepted the package and signed provenance, but the workflow's immediate post-publish lookup landed
inside npm's approximately five-minute scan window and returned `E404`; the run was not repeated.
The registry also assigned `latest` to the first package version despite `--tag bootstrap`, and
authenticated npm 11.8.0 and 12.0.2 removal attempts both returned `400 Bad Request`. Stable
`0.4.0` replaced the interim `latest`; corrective `0.4.1` replaces it again, after which the
`bootstrap` tag is removed while both earlier versions remain immutable history.

The one-time workflow and transformer are no longer part of the repository. npm trust relationship
`37e878fb-a68c-4633-ad92-d98fdbafeb4a` binds `@viewcompose/ai-tooling` exactly to
`ViewCompose/ViewCompose`, `ai-tooling-release.yml`, environment `ai-tooling-release`, with direct
publish permission. The scope-restricted token was revoked and the GitHub
`NPM_BOOTSTRAP_TOKEN` environment secret was deleted before the stable tag. All subsequent npm
publication is owned only by `.github/workflows/ai-tooling-release.yml` through GitHub OIDC.

Stable-tag acceptance also covers existing macOS caches whose filesystem spelling differs only by
case from the current `ViewCompose` cache name. Durable materialization emits the canonical path
only after every lexical and canonical prefix resolves to the same filesystem object and neither is
a symbolic link. The focused client suite passed 14/14 cases, including the real case-only APFS
fixture and a cache-symlink denial, and the installed-distribution gate passed 3/3 client
`init`/`doctor`/`uninstall` lifecycles. Active project and package roots still use the stricter exact
canonical-path rule.

### Release-gate acceptance evidence

On 2026-08-30, the first cold `prepareAiPreviewLane` run changed from 0/1 successful executions
(missing producer JAR) to 1/1 after declaring the exact transformed classpath inputs: 184 tasks,
170 executed, 14 up-to-date, and 23 seconds. That is a `+100` percentage-point normalized cold-start
change and is **improved**. The subsequent complete release gate passed 186 tasks (3 executed and
183 up-to-date) in 3 minutes 28 seconds. It reproduced 2/2 packages, completed 1/1 isolated offline
install/uninstall lifecycle, verified 3/3 installed Agent profiles and 18/18 Skill copies, exercised
2/2 MCP protocol versions, and retained compile, Preview, layout, screenshot, and XML evidence.

The first result measures a local macOS cold producer graph; the complete gate reused those newly
built Android artifacts, so neither number predicts a hosted Linux runner's uncached duration.
Conclusion: **improved** cold release readiness with no material runtime behavior change. Next
action: require the tag-triggered Linux workflow and verify the published Release attestations.

On 2026-08-31, Node 25.6.0 reproduced the first released profile twice with 38 published Artifact
identities, 30 knowledge-owning Artifacts, 70 capabilities, 531 symbols, 187 samples, and 10 rules.
The profile ID is
`895ed1e52e5a9735f87e6d996e77ea43ca34cc2e496854408c40772419129064`; its Knowledge Bundle
fingerprint is
`9ee4560b30f2d26378314d5b8c8acf20343662f5a8c1d5bfc0442944c4d09660`. The installed-distribution
gate then passed 2/2 reproducible builds, 3/3 exact version-bound Agent profiles, 18/18 Skill copies,
2/2 MCP protocol versions, and the existing compile, generated Preview, XML, layout, screenshot,
and exact-pixel denominators. Relative to the unbound `current-source` package, this is **improved**
framework-compatibility evidence with **no material Android runtime behavior change**. The pack uses
one release anchor only after proving that every included Artifact's `src/main` Git tree is identical
to its own recorded release revision; it does not yet cover every historical version vector or
custom dependency-resolution scheme. Checksummed matching-Release discovery and side-by-side
transactional upgrade are now implemented by `viewcompose-agent upgrade`:
candidate discovery selects by exact project profile before tooling SemVer, installation is
content-addressed, and the MCP/Skill migration is recoverable. Historical profile coverage remains
explicit rather than inferred; a project with no matching released profile receives a successful
no-op and retains its current integration.

On 2026-08-31, the completed version-bound upgrade slice passed 304/304 Node tests, 12/12 focused
upgrade/client cases, 2/2 reproducible Packages, 3/3 installed Agent profiles, 18/18 exact Skill
copies, 2/2 MCP protocol versions, 3/3 Release assets, and every retained compile, generated Preview,
layout, screenshot, and exact-pixel denominator. The JDK 21 root gate completed 194 tasks in 1 minute
58 seconds (172 executed, 22 up-to-date). This is **improved** compatible-upgrade and release
evidence with **no material Android runtime behavior change**. The first transition to an empty
stable execution cache exceeded the earlier 120- and 180-second limits before a later complete gate
passed; the fixed five-minute bound is accepted for first-use downloads, but clean-host latency and
published GitHub attestations remain external tag-workflow evidence.

## Version lanes

- `current-source` identifies one exact repository revision and is never a synonym for latest.
- `released` identifies exact ViewCompose artifact versions and coordinates.
- The knowledge-bundle, tool-envelope, Design IR, and evaluation schemas use independent integer
  majors. A consumer rejects an unsupported newer major; it never guesses or silently downgrades.

## Evidence levels

The accepted evidence order is `knowledge`, `static`, `compiled`, `rendered`, and `compared`. Each
level includes the evidence from earlier levels. A shallower result cannot claim a deeper status.

## Adding a fixture

1. Put bounded input below `evaluation/fixtures/` or reference an existing canonical compiled
   sample with a repository-relative path.
2. Add one stable case ID to `evaluation/corpus.json`.
3. Attach every metric that uses the case as part of its denominator.
4. State the exact expected outcome and evidence level.
5. Run the Phase 0 gate. Unsupported behavior is an expected result, not an omitted fixture.


The current-checkout process termination contract and interpreted 45-test regression evidence are
owned by [the AI tooling manual](../../docs/ai/README.md#current-checkout-process-bounds).
Timeout/cancellation/output overflow owns a POSIX process group and a two-second forced-completion
grace period; persistent inherited pipes cannot keep the promise pending. Windows task-tree cleanup
is best effort and still needs platform execution evidence.
