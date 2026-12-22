package com.viewcompose.quality

import org.gradle.api.Project
import org.gradle.kotlin.dsl.register

/** Registers the stable repository lifecycle entry points without owning their gate bodies. */
internal fun Project.registerLifecycleQualityTasks(extension: ViewComposeQualityExtension) {
    registerAffectedVerificationTask(extension)
    tasks.register("qaQuick") {
        group = "verification"
        description = "Run compile + unit-test quality gate for all core modules."
        dependsOn("verifyModulePackageRoots")
        dependsOn("verifyAndroidModuleNamespaces")
        dependsOn("verifyModuleDependencyBoundaries")
        dependsOn("verifyDevelopmentToolingIsolation")
        dependsOn("verifyDemoReleaseToolingApk")
        dependsOn("testBenchmarkComparisonTool")
        dependsOn("testPagingMacrobenchmarkSummaryTool")
        dependsOn("testDeviceDiagnosticsRequestMeasurementTool")
        dependsOn("verifyDemoAutomationSelectors")
        dependsOn("verifyDemoLocalizationResources")
        dependsOn("verifyDemoLocalizedVisibleCopy")
        dependsOn("verifyDesignSystemIsolation")
        dependsOn("verifyUiFoundationPlatformBoundary")
        dependsOn("verifyAiToolingContracts")
        dependsOn("verifyAiKnowledgeBundle")
        dependsOn("verifyAiReleasedKnowledgePack")
        dependsOn("verifyAiStaticTooling")
        dependsOn("verifyAiProjectAnalysis")
        dependsOn("verifyAiRetrieval")
        dependsOn("verifyAiMcp")
        dependsOn("verifyAiLayoutDiagnosis")
        dependsOn("verifyAiConsumerWorkflows")
        dependsOn("verifyAiAgentClients")
        dependsOn("verifyAiDistribution")
        dependsOn("verifyAiToolingRelease")
        dependsOn("verifyAiDesignIr")
        dependsOn("verifyAiXmlProjectContext")
        dependsOn("verifyAiXmlLayoutDependencies")
        dependsOn("verifyAiXmlMigration")
        dependsOn("verifyAiGeneratedPreview")
        dependsOn("verifyAiScreenshotPreprocessing")
        dependsOn("verifyAiScreenshotInference")
        dependsOn("verifyAiScreenshotResolution")
        dependsOn("verifyAiScreenshotGeneration")
        dependsOn("verifyAiScreenshotRender")
        dependsOn("verifyAiScreenshotComparison")
        dependsOn("verifyAiScreenshotPixelComparison")
        dependsOn("verifyAiScreenshotRepair")
        dependsOn("verifyAiScreenshotRepairCandidate")
        dependsOn("verifyAiScreenshotRepairProposer")
        dependsOn("verifyAiScreenshotRepairAuthorization")
        dependsOn("verifyAiScreenshotRepairHostGrant")
        dependsOn("verifyAiScreenshotRepairExecutionOutcome")
        dependsOn("verifyAiScreenshotRepairAppliedResultHandoff")
        dependsOn("verifyDocumentationStructure")
        dependsOn("verifyDslApiContracts")
        dependsOn("verifyMigrationPairedSamples")
        dependsOn("verifyTutorialSamples")
        dependsOn("verifyViewComposePublishingConfiguration")
        dependsOn("verifyViewComposeReleaseIntent")
        dependsOn("publishViewComposeToLocalRepository")
        dependsOn(
            providers.provider {
                listOf(
                    gradle.includedBuild("viewcompose-quality-build").task(":test"),
                    gradle.includedBuild("viewcompose-publishing-build").task(":test"),
                )
            },
        )
        dependsOn("verifyRuntimePurity")
        dependsOn("verifyNavigationCorePurity")
        dependsOn("verifyGestureCorePurity")
        dependsOn("verifyGraphicsCorePurity")
        dependsOn("verifyPreviewCorePurity")
        dependsOn("verifyPreviewRunnerBoundary")
        dependsOn("verifyPreviewGradlePluginBoundary")
        dependsOn("verifyPreviewWorkerHostBoundary")
        // Variant tasks are registered by the subprojects after the root plugin is applied.
        dependsOn(providers.provider { rootProject.completeArtifactVerificationTasks(extension) })
        dependsOn(
            ":samples:counter:assembleDebug",
            ":samples:counter:compileDebugAndroidTestKotlin",
            ":samples:tutorials:assembleDebug",
            ":samples:tutorials:compileDebugAndroidTestKotlin",
            ":app:compileDebugKotlin",
            ":viewcompose-benchmark:compileBenchmarkKotlin",
            ":integration-tests:paging-presenter:test",
            ":app:testDebugUnitTest",
        )
    }

    // The tutorial applications deliberately use Maven coordinates instead of project
    // dependencies. Preserve resolution ordering so a hard-cut artifact rename is verified before
    // the first Central publication, even though the publishing plugin is applied after this one.
    tasks.matching { task -> task.name == "publishViewComposeToLocalRepository" }.configureEach {
        val publishTask = this
        subprojects
            .filter { subproject -> subproject.path in mavenSampleProjectPaths }
            .forEach { sampleProject ->
                sampleProject.tasks.configureEach {
                    mustRunAfter(publishTask)
                }
            }
    }

    tasks.register("qaFull") {
        group = "verification"
        description = "Run qaQuick plus connected UI tests on a preflight-verified device/emulator."
        dependsOn(
            "qaQuick",
            ":app:connectedDebugAndroidTest",
            ":samples:counter:connectedDebugAndroidTest",
            ":samples:tutorials:connectedDebugAndroidTest",
        )
    }

    tasks.register("qaRelease") {
        group = "verification"
        description = "Assemble the optimized release and non-debuggable benchmark artifacts."
        dependsOn(
            ":app:assembleRelease",
            ":app:assembleBenchmark",
            ":viewcompose-benchmark:assembleBenchmark",
        )
    }

    tasks.register("benchmarkRelease") {
        group = "verification"
        description = "Run release macrobenchmarks on a connected device or emulator."
        dependsOn(":viewcompose-benchmark:connectedBenchmarkAndroidTest")
    }

    tasks.register("benchmarkCompare") {
        group = "verification"
        description = "Run release macrobenchmarks and generate the engine comparison report."
        dependsOn(
            "benchmarkRelease",
            "benchmarkComparisonReport",
        )
    }

    tasks.register("qaPreview") {
        group = "verification"
        description = "Run static-runner tests and preview snapshot verification."
        dependsOn("publishViewComposeToLocalRepository")
        dependsOn(
            ":samples:counter:prepareAiPreviewLane",
            ":samples:counter:verifyCounterPreview",
            ":viewcompose-preview-core:test",
            ":viewcompose-preview-runner:testDebugUnitTest",
            ":viewcompose-preview:verifyPaparazziDebug",
        )
    }
}

internal fun Project.completeArtifactVerificationTasks(
    extension: ViewComposeQualityExtension,
): Set<String> = AffectedVerificationPlanner.artifactVerificationTasks(
    artifacts = PullRequestArtifactGraph.registeredArtifacts(extension.moduleCatalogFile.get().asFile),
    projectTasks = rootProject.allprojects.associate { it.path to it.tasks.names },
)

private val mavenSampleProjectPaths = setOf(
    ":samples:counter",
    ":samples:tutorials",
)
