pluginManagement {
    repositories {
        google()
        mavenCentral()
        gradlePluginPortal()
    }
}

dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    versionCatalogs {
        create("libs") {
            from(files("../../gradle/libs.versions.toml"))
            // Only the isolated negative control overrides the producer's compiler version.
            providers.gradleProperty("smokeKotlinVersion").orNull?.let { version("kotlin", it) }
        }
    }
    repositories {
        maven {
            name = "viewComposeLocal"
            url = uri("../../build/maven-repository")
        }
        google()
        mavenCentral()
    }
}

rootProject.name = "viewcompose-publishing-smoke"
include(":feature-consumer")
include(":core-consumer")
include(":host-consumer")
include(":material-host-consumer")
include(":oneui-overlay-consumer")
include(":engine-consumer")
include(":worker-consumer")
include(":overlay-consumer")
