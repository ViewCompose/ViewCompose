package com.viewcompose.quality

import java.io.File
import org.gradle.testkit.runner.GradleRunner
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class ConfiguredArchitectureTest {
    @get:Rule
    val temporaryFolder = TemporaryFolder()

    @Test
    fun `literal variable and enabled conditional edges fail but disabled and test-only cycles do not`() {
        val fixture = fixture()
        val source = fixture.resolve("viewcompose-a/build.gradle.kts")
        val target = "val target = \":viewcompose-engine\"\n"
        val dependency = "dependencies { implementation(project(target)) }"
        val diagnostic = "forbidden dependency 'viewcompose-engine'"
        source.writeText("dependencies { implementation(project(\":viewcompose-engine\")) }")
        verify(fixture, diagnostic)
        source.writeText(target + dependency)
        verify(fixture, diagnostic)
        source.writeText(target + "if (providers.gradleProperty(\"enable\").isPresent) { $dependency }")
        verify(fixture, diagnostic, "-Penable=true")
        verify(fixture)
        source.writeText(
            target + """
                val shared by configurations.creating
                configurations.implementation { extendsFrom(shared) }
                dependencies { add(shared.name, project(target)) }
            """.trimIndent(),
        )
        assertTrue("via shared" in verify(fixture, diagnostic))
        source.writeText(target + "dependencies { testImplementation(project(target)) }")
        verify(fixture)
        source.writeText("dependencies { api(project(\":viewcompose-b\")) }")
        fixture.resolve("viewcompose-b/build.gradle.kts").writeText(
            "dependencies { testImplementation(project(\":viewcompose-a\")) }",
        )
        verify(fixture)
    }

    @Test
    fun `same layer cycle is caught without compiling either module`() {
        val fixture = fixture()
        fixture.resolve("viewcompose-a/build.gradle.kts").writeText(
            "dependencies { api(project(\":viewcompose-b\")) }",
        )
        fixture.resolve("viewcompose-b/build.gradle.kts").writeText(
            "dependencies { runtimeOnly(project(\":viewcompose-a\")) }",
        )
        val result = verify(fixture, "production dependency cycle")
        assertTrue(result, "viewcompose-a:api -> viewcompose-b" in result)
        assertTrue(result, "viewcompose-b:runtimeOnly -> viewcompose-a" in result)
    }

    @Test
    fun `cycle diagnostics include self edges and exclude unrelated callers`() {
        val cycles = productionCycles(
            listOf(
                ProjectEdge("caller", "api", "leaf"),
                ProjectEdge("leaf", "implementation", "leaf"),
                ProjectEdge("a", "api", "b"),
                ProjectEdge("b", "api", "a"),
            ),
        )
        assertTrue(cycles.toString(), cycles.size == 2 && cycles.none { "caller" in it })
        assertTrue(cycles.toString(), cycles.any { "leaf:implementation -> leaf" in it })
    }

    private fun fixture(): File = temporaryFolder.newFolder().apply {
        val modules = listOf("viewcompose-a", "viewcompose-b", "viewcompose-engine")
        modules.forEach { module ->
            resolve(module).mkdir()
            resolve("$module/build.gradle.kts").writeText("")
        }
        resolve("settings.gradle.kts").writeText(
            modules.joinToString("\n") { "include(\":$it\")" },
        )
        resolve("build.gradle.kts").writeText(
            """
            plugins { id("com.viewcompose.quality.root") }
            subprojects { apply(plugin = "java-library") }
            viewComposeQuality {
                settingsFile.set(layout.projectDirectory.file("settings.gradle.kts"))
                moduleBuildFiles.from(subprojects.map { it.buildFile })
                modulePackageRoots.set(subprojects.associate { it.name to "com.example" })
                runtimeModuleLayers.set(mapOf(
                    "viewcompose-a" to "kernel", "viewcompose-b" to "kernel",
                    "viewcompose-engine" to "engine",
                ))
                allowedDependencyLayers.set(mapOf("kernel" to "kernel", "engine" to "engine,kernel"))
                toolingModules.set(emptySet())
            }
            """.trimIndent(),
        )
    }

    private fun verify(fixture: File, violation: String? = null, vararg flags: String): String {
        val runner = GradleRunner.create().withProjectDir(fixture)
            .withPluginClasspath()
            .withArguments("verifyModuleDependencyBoundaries", "--offline", "--max-workers=1", *flags)
        if (violation == null) return runner.build().output
        val output = runner.buildAndFail().output
        assertTrue(output, violation in output)
        return output
    }
}
