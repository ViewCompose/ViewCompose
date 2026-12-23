plugins {
    alias(libs.plugins.android.library)
    alias(libs.plugins.kotlin.android)
}

android {
    namespace = "com.viewcompose.renderer"
    compileSdk = 36

    sourceSets["test"].java.srcDir("src/test/samples")

    defaultConfig {
        minSdk = 24
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }

    kotlinOptions {
        jvmTarget = "11"
    }

    testOptions {
        unitTests.isIncludeAndroidResources = true
    }
}

// The guard reads sibling sources too. Their edits must invalidate an otherwise cached test.
val guardRoots = providers.provider {
    listOf(
        "viewcompose-renderer-android",
        "viewcompose-ui-foundation",
        "viewcompose-overlay-material3-android",
        "viewcompose-runtime",
    ).associateWith { module ->
        val owner = rootProject.project(":$module")
        owner.extensions.getByType<org.jetbrains.kotlin.gradle.dsl.KotlinProjectExtension>()
            .sourceSets.getByName("main").kotlin.srcDirs
            .map { it.relativeTo(rootDir).invariantSeparatorsPath }
            .sorted()
    }
}

tasks.withType<Test>().configureEach {
    inputs.property("propsGuardRoots", guardRoots)
    inputs.files(guardRoots.map { roots ->
        roots.values.flatten().map { root ->
            rootProject.fileTree(root) { include("**/*.kt", "**/*.java") }
        }
    }).withPathSensitivity(PathSensitivity.RELATIVE)
    jvmArgumentProviders.add(CommandLineArgumentProvider {
        guardRoots.get().map { (module, roots) ->
            "-Dviewcompose.props.$module=${roots.joinToString(File.pathSeparator)}"
        }
    })
}

dependencies {
    implementation(project(":viewcompose-animation-core"))
    implementation(project(":viewcompose-runtime"))
    implementation(project(":viewcompose-text-core"))
    api(project(":viewcompose-ui-contract"))
    implementation(project(":viewcompose-graphics-core"))
    implementation(project(":viewcompose-gesture-core"))
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.appcompat)
    implementation(libs.androidx.recyclerview)
    implementation(libs.androidx.constraintlayout)
    implementation(libs.androidx.swiperefreshlayout)
    testImplementation(libs.junit)
    testImplementation(libs.robolectric)
}
