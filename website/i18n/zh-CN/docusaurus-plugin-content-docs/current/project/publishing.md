---
schema_version: 2
document_id: project.publishing
doc_type: project
owner:
  kind: project
  id: publishing
version_lane: released
capability_ids: []
artifact_ids: []
sample_ids:
  - project.publishing-material-entry
  - project.publishing-feature-entries
  - project.publishing-core-entries
workflow: 定义独立 Maven 产物规划、准备、验证、Central 发布、来源 Tag 与 Android Studio 插件发版操作。
validation:
  - ./gradlew verifyViewComposePublishingConfiguration verifyViewComposeReleaseIntent
  - ./gradlew verifyViewComposePublishedConsumption
  - cd tools/viewcompose-studio-plugin && ./gradlew prepareMarketplaceRelease
lifecycle: 产物身份、发布规划、依赖暴露、签名、远端发布、来源或 Marketplace 操作发生变化时同步更新。
translation_source: project/publishing.md
translation_source_hash: 0a0908fbc806f8adf473ad436d4ccf6f1ab50d06ce024939d1417c0fc3621872
translation_status: current
---

# ViewCompose 发布流程

本文定义 ViewCompose Maven 制品与 Android Studio 插件的本地发布契约。远程 Maven Central 和
JetBrains Marketplace 上传与本地准备刻意分离，使任何不可逆发布前都能检查产物。

## Maven identity 与版本模型

公共 Maven namespace 为：

```text
com.viewcompose
```

每个发布模块在 `gradle/viewcompose-publishing.properties` 独立拥有版本和不可变 API source
revision。相同版本值不组成原子发布列车：改变一项只发布该制品，以及 dependency metadata 必须
指向新版本的制品。

对应 `module.<artifact>.sourceRevision` 是完整 40 位 commit SHA。先在一个提交冻结模块源码，
再在第二个仅元数据提交中同时更新版本和 source revision。该两步规则避免 self-reference hash，
并确保 Dokka 行链接解析到与发布模块完全一致的不可变源码。

Central Portal 验证 `viewcompose.com` 与 `com.viewcompose` 所有权。Maven Central 发布不可变，
首次上传前必须审查 namespace 与 coordinate，之后不能视为临时值。

## Maven 发布标签

每次发布到 Maven Central 都必须有不可变 Git tag。由于模块独立演进，ViewCompose 不使用仓库级
`v<version>` tag 表示 Maven 发布。每个已发布制品使用以下格式单独打 tag：

```text
maven/<artifact-id>/<version>
```

例如：

```text
maven/viewcompose-runtime/0.1.0-alpha02
maven/viewcompose-navigation-core/0.2.0
maven/viewcompose-navigation-android/0.2.0
```

同一个 Central deployment 的多个 tag 可以指向同一个仅元数据 release commit。tag 必须指向该
release commit，而不是冻结源码的 commit，因为前者才是包含已发布 version 和 `sourceRevision`
的精确仓库状态。签名注释必须记录 artifact、version 与冻结 source revision，使两个提交都可审计。

注释必须恰好包含一个 `sourceRevision=<完整小写 40 位 SHA>` token。token 可以像下方示例一样位于
说明句中，也可以单独占一行；规划器接受这两种布局，但会拒绝缺失、格式错误、大写或重复 token。
该语法兼容已经发布的行内注释，同时不会放宽未来 tag 的来源校验。

仅在 Central Portal 把 deployment 标记为 `Published` 后创建并推送 signed annotated tag；完成后
才能开始下一次发布或修改发布元数据：

```bash
git tag -s "maven/viewcompose-runtime/0.1.0-alpha02" \
  <release-metadata-commit> \
  -m "Maven Central: viewcompose-runtime 0.1.0-alpha02; sourceRevision=<frozen-source-commit>"
git push origin "refs/tags/maven/viewcompose-runtime/0.1.0-alpha02"
git ls-remote --exit-code origin \
  "refs/tags/maven/viewcompose-runtime/0.1.0-alpha02"
```

每个制品 tag 都存在于远端并解析到预期 release commit 后，发布流程才算完成。禁止移动、删除或
复用已发布 tag；禁止给 dirty worktree、后续文档提交，或入库元数据与已发布制品不一致的提交打
release tag。Central 发布失败时不得创建最终 release tag。

### 首次 Maven Central 发布记录

首次 Maven Central 发布从提交
`dc07ff6189eeab89644e3f9f792e1d7316240812`（`build: prepare Maven Central publishing`）发布了
所有登记制品的 `0.1.0-alpha01`。当时没有创建 Maven 专用 tag。2026-08-04，根据已合并发布分支
和本地发布时间线重建出 release checkout 后，为每个登记制品补建了带签名的 annotated tag，格式为
`maven/<artifact-id>/0.1.0-alpha01`。每个 tag 都指向该提交，并在注释中记录
`sourceRevision=dc07ff6189eeab89644e3f9f792e1d7316240812` 和 `provenance=retrospective`。

本次修正同时删除了与 Maven 发布无关的 `navigation-demo-20260727`、
`navigation-demo-20260727-r2`、`navigation-demo-20260727-r3` 和 `v0.1.0` 仓库 tag；它们都不代表
Maven Central 发布。仅当独立制品来源证据能定位到唯一 release commit 时，才允许补建历史 release
tag，且注释必须声明该记录由历史重建。禁止把补建 tag 默认为原始发布时创建的 tag。

### 已登记的首次发布

制品必须在首次 Central 发布前登记，但最终 release tag 只能在 Central 显示 `Published` 后创建。
该临时状态记录在 `gradle/viewcompose-publishing.properties` 的 `release.unpublishedModules` 中；只有
这个显式集合内的制品可以暂时没有 Maven release tag。对于这些制品，规划器会从仓库起点扫描
Changeset，要求直接发布声明，保留已经登记的初始版本，并把 source revision 固定为干净的规划提交，
不会重复追加文档历史。

首个 signed tag 推送后，应在下一次仓库改动中把实际发布的制品、版本、source revision 三元组追加到
`gradle/viewcompose-documentation-releases.properties`，并把制品移出
`release.unpublishedModules`。以下状态都会使规划失败：未标记制品缺少 tag、已标记制品已经存在
tag、当前三元组缺少不可变文档记录，或入库版本元数据领先于最新 tag。这样可区分真正的首次发布、
未拉取 tag 和过期发布状态。

### 2026-08-20 协同发布来源修正

2026-08-20 协同发布中首次发布的 12 个制品，均从冻结源码提交
`143b09acf3bfcda81add008b4dcf09d06a09e2dc` 构建。它们的签名 tag 正确指向 release commit
`b8315d326342797b0dee5e2a343ec84d2beaa764`，但 tag 注释错误继承了制品登记时的 source revision，
而不是冻结源码 revision。所有受影响模块在所记录的登记 revision 之后都继续发生过变化；其中三个
采用 AndroidX 新名称的模块，在记录的 revision 上甚至还没有以发布制品名存在。

已发布 tag 不可变，因此不会移动或替换。发布元数据和尚未合并的不可变文档记录改用
`143b09acf3bfcda81add008b4dcf09d06a09e2dc` 作为这些首次发布的权威源码来源。发布准备流程现在会在
保留已登记初始版本的同时，把首次发布的 source revision 更新为干净的规划提交，避免再次把登记基线
误当成发布源码。原有签名注释继续作为该流程缺陷已被修正的历史证据，不再作为权威 API 源码来源。

## 每个 PR 的发布意图

ViewCompose 为每个 PR 保存一份不可变 Changeset，而不维护一份共享可变的“已改模块”清单。发布
制品的生产改动必须新增 `release/changes/<unique>.json` 才算完整。机器可读 schema 位于
`release/changes.schema.json`。

```json
{
  "schemaVersion": 1,
  "summary": "Correct saved-state restoration after process recreation.",
  "changes": [
    { "artifact": "viewcompose-runtime", "impact": "fix" }
  ],
  "ignored": [
    {
      "artifact": "viewcompose-ui-foundation",
      "reason": "Only a test fixture changed; no published source or metadata changed."
    }
  ]
}
```

直接影响只能是 `breaking`、`feature` 或 `fix`。贡献者不得填写 `dependency`；当独立发布的下游
需要指向依赖的新版本时，由规划器自动推导。`ignored` 是对自动识别制品审阅后作出的“不发布”分类，
必须说明具体理由。在 PR 校验和发布规划中，`changes` 与 `ignored` 都能满足制品归属完整性；但只有
`changes` 能提供直接影响等级、进入依赖传播，或满足首次发布所需的直接声明。对于
`build.gradle.kts` 等语义不明确的根构建输入，可以用 `shared` 记录其不影响发布的理由；若确有影响，
则 Changeset 必须声明受影响制品。

自动归属覆盖每个登记制品的 `src/main`、`src/commonMain`、`src/androidMain`、`src/jvmMain`、
`src/release`、影响发布的模块构建文件，以及会进入 API 文档的 `src/test/samples`。普通单元/
instrumentation 测试、Demo、benchmark 和手写文档默认不触发 Maven 发布。根构建文件与 version
catalog 无法只根据路径安全推导影响，因此必须显式声明意图。

Changeset 只允许追加。合并后禁止修改、重命名、删除或复用。即使 PR 使用 squash、rebase 或
fixup，发布单元仍是合并后的 PR，而不是中间 commit。允许保守地多声明一个自动归属未识别的制品，
但不得漏掉已检测制品。

```bash
./gradlew verifyViewComposeReleaseIntent
```

该命令默认相对 `origin/main` 的 merge base 校验。CI 通过
`VIEWCOMPOSE_RELEASE_BASE_REVISION` 传入 PR base SHA，本地特殊比较可使用
`-PviewComposeReleaseBaseRevision=<commit>`。任务已进入 `qaQuick`，也会拒绝修改已有 Changeset。

## 确定性的独立发布规划

规划必须在已拉取完整 tag、工作区干净，且 GPG keyring 信任 ViewCompose 发布公钥的 checkout 上运行：

```bash
git fetch origin main --tags
./gradlew planViewComposeRelease
```

对于每个已发布制品，规划器选择符合 `maven/<artifact-id>/<version>` 的最高语义版本 tag，验证
签名，并读取唯一且严格的 `sourceRevision` token，用于源码和 API 文档来源追溯。tag 指向的不可变
release commit，而不是可变的当前发布元数据，是统一的变更比较与 Changeset 消费边界，因为它就是
发布时使用的精确仓库状态。因此，源码冻结后合入、但已包含在该次发布中的 Changeset 或发布输入，
不会被重复计算为下一次发布。显式首次发布使用干净的规划 revision 和上文的仓库历史规则。
规划器随后：

1. 读取 release tag 目标到 `HEAD` 之间新增的 Changeset 与影响发布的直接路径；
2. 确认每条直接路径都有尚未消费的 `changes` 或 `ignored` 分类；
3. 从发布图中排除 `ignored`，只从该制品的 `changes` 取得最高直接影响等级；
4. 从 Gradle `api`、`implementation`、`compileOnly`、`runtimeOnly` project dependency 推导当前依赖图；
5. 向所有已发布反向依赖传递 `dependency` 发布；
6. 生成确定性的 `build/release-plan.json` 和 `build/release-plan.md`，区分直接变化与依赖传播。

历史 Changeset 可以引用 `release.retiredModules` 中列出的坐标。规划器在计算首次发布基线时会把
这些标识符视为有效的不可变历史，但绝不会为退役坐标创建基线、版本建议或依赖传播发布。同一
标识符不能同时既是退役坐标又是有效发布制品。

规划只推荐版本，不静默决定版本。稳定版本中，`fix` 和 `dependency` 增加 patch，`feature` 增加
minor，`breaking` 在 `1.0` 后增加 major、在 `0.x` 增加 minor。预发布版本无论影响等级都增加
当前数字 channel，例如从 `0.1.0-alpha01` 到 `0.1.0-alpha02`。release owner 必须审阅并确认每个
精确版本。

源码提交审阅并冻结后，只应用已确认计划：

```bash
./gradlew prepareViewComposeRelease \
  -PviewComposeReleaseVersions=viewcompose-runtime=0.1.0-alpha02,viewcompose-ui-contract=0.1.0-alpha02
```

确认的制品集合必须与计划完全一致。已发布制品的版本必须前进；首次发布必须保留已登记的初始版本。
任务把所有选中模块的 `sourceRevision` 固定为干净的规划提交，只更新已发布制品的版本，并只为这些
版本前进的制品向 `gradle/viewcompose-documentation-releases.properties` 追加不可变文档记录。首次发布
按前文规则，在签名 tag 推送后再追加不可变记录。审阅准备好的 diff 后，以仅元数据 release commit
提交。发布选择必须与 `build/release-plan.json` 一致；Central 显示 `Published` 后，再按前文规则
创建每制品签名 tag。

版本化模块手册会把 `docs/` 内的相对 Markdown 目标改写为公开文档路由，包括移除 Docusaurus 数字
前缀，例如把 `0009-development-tooling-isolation.md` 改写为 `development-tooling-isolation/`。
`docs/` 外的相对仓库文件目标（例如编译样例源码）会改写成固定到同一不可变 source revision 的
GitHub `blob` 链接。带 fragment 的跨页面链接使用权威英文站点，因为同一份权威英文历史快照也会在
`zh-CN` 路径提供，不能把英文标题 fragment 解析到翻译后的标题上。生产站点构建仍是所有已生成
发布快照的权威断链门禁。

2026-08-04 的 backfill Changeset 一次性记录了首个 Central 边界之后、此流程建立之前影响发布的
改动。它只是迁移记录，不能作为以后在合并后补写发布意图的先例。

## 有效计划归档门禁

完成实现本身不等于到达 Maven 发布边界。`docs/project/plans/` 下除目录 index 外的每份文档，都
必须且只能包含一个机器可读的 `## Maven release changesets` section：

```md
## Maven release changesets

- `release/changes/example-feature.json`
```

尚未开始影响发布的实现时，计划改用一条 `- None.`。这样只是在未来会涉及相同制品的计划，不会
阻塞更早且无关的发布。新增计划第一份生产 Changeset 的同一 PR 必须替换 `None`，之后继续列出该
计划拥有的每份 Changeset；同一 Changeset 不能属于两份 active plan。

公开上传 Central 前，`verifyArchivedViewComposeReleasePlans` 会解析所有 active plan，读取它们声明的
不可变 Changeset，并根据当前项目依赖图推导直接制品和所有 transitive reverse-dependent release。
如果该集合与 `-PviewComposePublishModules` 相交，任务会拒绝上传并报告必须收口的 active plan。
完成计划移入 `docs/archive/`、更新 active/archive 两个 index、保留最终证据并通过文档校验后，阻塞
才会解除。

该门禁刻意不阻塞 `planViewComposeRelease`、`prepareViewComposeRelease` 或本地 Maven 发布，因为
这些操作仍属于发版验收。根任务 `publishSelectedViewComposeToMavenCentral` 和每个模块级 Central
上传任务都依赖该门禁，所以绕过根便捷任务也不能绕过计划验收。可单独运行：

```bash
./gradlew verifyArchivedViewComposeReleasePlans \
  -PviewComposePublishModules=viewcompose-runtime,viewcompose-navigation-core
```

## 依赖暴露契约

公开依赖遵循 AndroidX 风格的能力契约：应用声明自己实际使用的入口或可选 Feature 产物，这些
产物负责暴露其公开 API 所需的 ViewCompose 类型。因此最小 Android 应用只需要一个 ViewCompose
坐标：

{/* compiled-region source="samples/tutorials/src/main/java/com/viewcompose/samples/tutorials/PublishingDependencyContractSamples.kt" region="project-publishing-material-entry" sample_id="project.publishing-material-entry" build_target=":samples:tutorials:compileDebugKotlin" */}
```kotlin
dependencies {
    implementation("com.viewcompose:viewcompose-material3-android:<version-with-this-contract>")
}
```

`viewcompose-material3-android` 会传递暴露中立 `viewcompose-android` 聚合模块与 Material 3
适配器。中立聚合模块传递暴露 UI Foundation、Android Engine、Lifecycle 与 ViewModel 集成，且
不包含 Material。`viewcompose-host-android` 保留为高级挂载和自定义集成使用的底层 Engine 产物。
业务侧重复声明已传递引入的产物不会产生 Gradle 冲突，但属于冗余；它应表达有意直接使用 API，
而不是弥补错误的发布元数据。

Feature 产物会暴露编译其公开 API 所需的全部 ViewCompose 模块，包括平台无关 Core：

{/* compiled-region source="samples/tutorials/src/main/java/com/viewcompose/samples/tutorials/PublishingDependencyContractSamples.kt" region="project-publishing-feature-entries" sample_id="project.publishing-feature-entries" build_target=":samples:tutorials:compileDebugKotlin" */}
```kotlin
dependencies {
    implementation("com.viewcompose:viewcompose-navigation-android:0.1.0-alpha02")
    implementation("com.viewcompose:viewcompose-animation:0.1.0-alpha05")
    implementation("com.viewcompose:viewcompose-gesture:0.1.0-alpha05")
    implementation("com.viewcompose:viewcompose-graphics:0.1.0-alpha05")
}
```

core 制品也可由 Kotlin/JVM 模块独立使用：

{/* compiled-region source="samples/tutorials/src/main/java/com/viewcompose/samples/tutorials/PublishingDependencyContractSamples.kt" region="project-publishing-core-entries" sample_id="project.publishing-core-entries" build_target=":samples:tutorials:compileDebugKotlin" */}
```kotlin
dependencies {
    implementation("com.viewcompose:viewcompose-navigation-core:0.1.0-alpha03")
    implementation("com.viewcompose:viewcompose-animation-core:0.1.0-alpha05")
    implementation("com.viewcompose:viewcompose-gesture-core:0.1.0-alpha05")
    implementation("com.viewcompose:viewcompose-graphics-core:0.1.0-alpha02")
}
```

所有直接依赖按以下规则分类：

1. 依赖类型出现在 public/protected 签名、Receiver、泛型边界、父类型、Type Alias、已编译公开
   Sample 中，或当前产物被明确设计为该能力的标准入口时，使用 `api`。唯一例外是已明确记录、且
   Consumer 为编写平台入口本就必须声明的 caller-owned 平台集成；模块手册与 Consumer Smoke Test
   必须写明该直接依赖。
2. Consumer 无需在编译类路径解析该依赖，也能编译并使用受支持的公开 API 时，才使用
   `implementation`。
3. ViewCompose 内部依赖与第三方依赖采用同一套判断。生产代码存在 Import 既不是 `api` 的充分
   条件，也不是必要条件；发布契约才是判断依据。
4. 禁止要求用户声明内部坐标来修补缺失的编译依赖边。应修复所属产物的元数据，并增加 Consumer
   回归用例。
5. 新发布模块必须在首发前定义入口角色与精确依赖暴露；禁止静默复制相邻模块的依赖形态。

[`gradle/viewcompose-dependency-contracts.properties`](https://github.com/ViewCompose/ViewCompose/blob/main/gradle/viewcompose-dependency-contracts.properties)
是所有登记产物直接 ViewCompose 依赖的机器可读白名单。`verifyViewComposeDependencyContracts`
会将其与 Gradle 声明对比；本地仓库检查会验证 `api` 生成 Maven compile scope，
`implementation` 生成 runtime scope。发布消费 Smoke Project 随后使用生成仓库编译中立 Host、
具名 Material Host、可选 Feature 与纯 JVM Core 四条路径。这些检查进入发布配置和仓库验证流程；
修改依赖边时，必须
同步更新契约、所属模块手册与 Release Intent。

仓库内 Maven Sample 只有在同一门禁先把当前 Checkout 发布到 `build/maven-repository`，再通过
生成的 POM 编译 Sample 时，才可以提前采用尚未公开的坐标。公开 Release Note 仍必须区分这种
源码已验证状态与 Maven Central 可用状态。Central 发布成功后，还要在不含
`build/maven-repository` 的干净 Checkout 中再次验证安装路径。

Gradle Module Metadata 保留 `api`/`implementation` variant；同时为其他构建工具生成 Maven POM。
每个制品发布 sources JAR 供 IDE 导航，并发布 javadoc JAR 满足仓库要求。

ViewCompose 当前不发布 BOM。各模块独立发版，Release Planner 还可能传播仅依赖更新，因此目前
BOM 会承诺尚未由证据支持的独立版本组合兼容性。现阶段继续显式填写版本。只有混合版本兼容测试
覆盖受支持组合，且发布自动化能够原子更新 Platform 后，才评估 BOM；禁止用人工维护的版本目录
替代这一证据。

Android Host 有意不充当 AndroidX 或 Material 版本目录。应用仍需声明其类继承、主题或可选原生
Interop 直接使用的 Activity/Fragment 与 Material 依赖。这个 caller-owned 例外不能用于隐藏
Host DSL 必需的 ViewCompose 基础模块。

## 本地 Maven 工作流

只验证元数据而不编译：

```bash
./gradlew verifyViewComposePublishingConfiguration
```

发布所有登记模块到 `build/maven-repository`：

```bash
./gradlew cleanViewComposeLocalRepository publishViewComposeToLocalRepository
```

只发布当前独立演进的制品：

```bash
./gradlew publishSelectedViewComposeToLocalRepository \
  -PviewComposePublishModules=viewcompose-navigation-core,viewcompose-navigation-android
```

选择性发布不会删除 repository，因此可以解析已 staged 的独立版本。全模块任务用于 snapshot QA；
公开 stable release 必须显式选择模块，避免重新上传未变化的不可变版本。

```bash
./gradlew verifySelectedViewComposeLocalRepository \
  -PviewComposePublishModules=viewcompose-navigation-core,viewcompose-navigation-android

./gradlew inspectViewComposeLocalRepository

./gradlew verifyViewComposeLocalRepository

./gradlew verifyViewComposePublishedConsumption
```

这些命令分别发布并验证独立集合、检查已有仓库、验证主制品及其源码、文档、依赖、校验和与签名，
用本地 Maven 仓库构建八个隔离的消费示例。JVM 核心和 Worker Host、Android 中立宿主、Material 宿主、
One UI 覆盖层、中立覆盖层、引擎和功能模块均使用生产方版本目录中的 Kotlin 插件。Android 示例沿用
AGP 8.13.2。两个单一制品示例将编译警告视为错误，不引入聚合包、测试类路径或缺失类型的显式依赖。

2026-12-23 在 Kotlin 2.2.10 与 JDK 21 下，使用 `c987ebde` 的本地元数据时，两个新增示例均未通过。
Worker Host 缺少返回类型，中立覆盖层提供方的父接口不可访问。公开 Preview Core 与 Host Android 后，
无警告编译从 0/2 提高到 2/2（提高 100 个百分点，**改善**）。Gradle 模块元数据与单独仅读取 POM 的验证
结果相同，常规解析下八个示例全部组装成功。结果限于本地发布，正式发布前还需复核所选坐标。
历史版本的元数据保持不变。

2026-12-22 将两个插件从 Kotlin 2.0.21 切换到 2.2.10 后，清理后编译的成功数从 0/11 提高到
11/11（提高 100 个百分点，**改善**），六个示例全部组装成功。本地发布后运行以下反例，
旧编译器必须因期望元数据版本 2.0.0 而拒绝 2.2.0。更换编译器时应重复正反两项检查。
这些检查仅覆盖本地制品，无法据此推断消费方的最低支持版本。

```bash
./gradlew -p tools/viewcompose-publishing-smoke -PsmokeKotlinVersion=2.0.21 :core-consumer:compileKotlin --rerun-tasks
```

`qaQuick` 会先把完整的当前制品集合发布到生成的本地仓库，从而在合并前覆盖稳定版签名和
Maven 元数据。计数器预览示例直接依赖公开的 `viewcompose-material3-android` 坐标，
因此 `qaPreview` 也会先执行同一本地发布。
Repository 检查与隔离 Consumer 构建仍是显式的深层门禁；两个 QA 门禁都不会执行 Maven Central
上传。

## 版本 override 与签名

入库版本是真相源。CI dry run 可在不编辑文件时 override 一个模块：

```bash
./gradlew publishViewComposeToLocalRepository \
  -PviewComposeVersion.viewcompose-navigation-android=0.2.0-SNAPSHOT
```

可用 `-PviewComposeGroup=...` 验证 namespace。特殊文档 dry run 可用
`-PviewComposeSourceRevision.<artifact>=<full-commit-sha>` override source；公开发布元数据必须入库，
不得依赖 override。

本地 stable release 使用机器 GPG keyring 与 OS pinentry；公钥必须发布到 Central 支持的 keyserver，
私钥路径和密码不存项目。CI 使用内存 PGP：

```text
VIEWCOMPOSE_SIGNING_KEY
VIEWCOMPOSE_SIGNING_PASSWORD
```

PR CI 不持有可信 release key。每个 `qaQuick` 和 `qaPreview` job 都只在一次性 Runner 内生成一个
短期、无保护的测试 key，用于覆盖本地 stable 制品签名；该 key 及其产物不会上传，也不作为公开
发布信任依据。Maven Central 工作流必须使用上面的内存 release credentials。

stable 必须签名，`-SNAPSHOT` 本地 QA 可不签名，secret 不得入库。

Central Portal uploader 从私有 Gradle properties 读取 token，只放用户级
`~/.gradle/gradle.properties` 或 CI secret：

```text
mavenCentralUsername=<generated token username>
mavenCentralPassword=<generated token password>
```

CI 使用 `ORG_GRADLE_PROJECT_mavenCentralUsername` 与
`ORG_GRADLE_PROJECT_mavenCentralPassword`，绝不提交仓库。

选定模块改为 stable 版本并完成本地检查后，创建人工管理的 Central deployment：

```bash
./gradlew publishSelectedViewComposeToMavenCentral \
  -PviewComposePublishModules=viewcompose-runtime,viewcompose-navigation-core
```

该任务没有全模块默认值，并拒绝 `-SNAPSHOT`。它会清空一个由根工程持有的 staging repository，
把全部选定模块发布到同一 repository，生成
`build/central-release/viewcompose-central-bundle.zip`，再通过官方 Portal Publisher API 以
`publishingType=USER_MANAGED` 上传。任务会输出 Central 返回的 deployment ID，轮询到
`VALIDATED` 或 `FAILED`，并把 ID、状态、bundle 名称和 SHA-256 写入
`build/central-release/viewcompose-central-deployment.json`。验证失败或超时会使 Gradle 构建失败；
如果 Central 已经分配 ID，该记录仍会保留，供 Portal 排查。

到达 `VALIDATED` 不会公开不可变制品。点击 Portal 的 Publish 前，必须审阅记录的 deployment 并从
staging 验证消费。如果任务输出 ID 后失败，应先检查或 drop 该 deployment，再决定是否重试；重试会
创建另一个 deployment。协同生产发版必须使用上述根任务。模块级 Vanniktech Central 任务仅保留为
受门禁保护的底层诊断能力，且可能分别创建 deployment，不属于协同发版路径。

## Android Studio 插件

Marketplace 插件版本由同一 properties 中 `plugin.viewcompose-studio.version` 独立管理，可用
`-PviewComposeStudioPluginVersion=...` override。

准备并验证不上传的安装 ZIP：

```bash
cd tools/viewcompose-studio-plugin
./gradlew prepareMarketplaceRelease
```

首个版本只支持 Android Studio build family `261`，并声明
`com.intellij.modules.androidstudio`，避免 Marketplace 向 IntelliJ IDEA 展示。lower bound 与
`untilBuild = 261.*` 都明确，防止把未测试未来平台误标兼容。`prepareMarketplaceRelease` 验证
本地 Quail 2 Patch 1、当前 Quail 3 和该窗口内最新 Quail 4 Canary；首次下载后复用 Gradle IDE
cache。

产物写入 `build/distributions/`。Marketplace 发布与签名只读取：

```text
JETBRAINS_MARKETPLACE_TOKEN
JETBRAINS_CERTIFICATE_CHAIN
JETBRAINS_PRIVATE_KEY
JETBRAINS_PRIVATE_KEY_PASSWORD
```

也支持 JetBrains 标准别名 `CERTIFICATE_CHAIN`、`PRIVATE_KEY`、`PRIVATE_KEY_PASSWORD`、
`PUBLISH_TOKEN`。本地可把 `chain.crt` 与 `private.pem` 放在私有默认目录
`~/.config/viewcompose/marketplace-signing/`。自定义位置只在用户级 Gradle properties 保存绝对路径：

```text
viewComposeMarketplaceCertificateChainFile=/absolute/private/path/chain.crt
viewComposeMarketplacePrivateKeyFile=/absolute/private/path/private.pem
viewComposeMarketplacePrivateKeyPassword=<private key password, only when encrypted>
```

人工上传前构建、签名并验证作者签名：

```bash
cd tools/viewcompose-studio-plugin
./gradlew prepareSignedMarketplaceRelease
```

Marketplace listing 已获批准。release owner 审阅准备好的 ZIP、签名、兼容性报告和 change notes
后，后续版本可运行 `./gradlew publishPlugin`。
`-PviewComposeMarketplaceChannels=default,eap` 选择 channel，默认 `default`。

## 首次公开发布清单

1. 确认 Central 的 `com.viewcompose` namespace 仍已验证。
2. 在审阅提交冻结选定模块源码。
3. 在仅元数据提交把每个版本和 `sourceRevision` 更新为冻结提交。
4. 运行 `qaQuick`、`verifyCompleteViewComposeApiDocs`、
   `verifyViewComposePublishedConsumption` 和相关 release test。
5. 强制 PGP 签名并检查每个 POM、sources JAR、javadoc JAR 和 checksum。
6. 归档所有关联选定 release Changeset 的 active execution plan，并使用精确发布集合运行
   `verifyArchivedViewComposeReleasePlans`。
7. 上传 Central staging deployment，并从 staging repository 验证消费。
8. Central 显示 `Published` 后，为每个已发布制品创建、推送并远端验证一个 signed
   `maven/<artifact-id>/<version>` tag。
9. 运行 `prepareMarketplaceRelease`，在目标 Android Studio 安装 ZIP 并做 Preview smoke test。
10. 对已批准的插件 listing，审阅签名 ZIP 和兼容性报告后使用 Marketplace token 发布后续版本；
    新 listing 仍需人工初审。
