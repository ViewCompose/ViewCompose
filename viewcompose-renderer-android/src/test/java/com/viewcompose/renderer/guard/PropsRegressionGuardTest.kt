package com.viewcompose.renderer.guard

import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class PropsRegressionGuardTest {
    @get:Rule
    val temporary = TemporaryFolder()

    private val modules = listOf(
        "viewcompose-renderer-android",
        "viewcompose-ui-foundation",
        "viewcompose-overlay-material3-android",
        "viewcompose-runtime",
    )

    private val forbiddenPatterns = listOf(
        "node.props access" to Regex("""\bnode\s*\.\s*props\b"""),
        "TypedPropKeys reference" to Regex("""\bTypedPropKeys\b"""),
        "PropKeys reference" to Regex("""\bPropKeys\b"""),
        "Props reference" to Regex("""\bProps\b"""),
    )

    @Test
    fun `framework main sources must remain props free`() {
        val roots = modules.associateWith { module ->
            System.getProperty("viewcompose.props.$module")?.split(File.pathSeparator)
                ?: listOf("$module/src/main/java", "$module/src/main/kotlin")
        }
        val violations = scan(File(checkNotNull(System.getProperty("user.dir"))), roots)
        assertTrue(
            "Detected removed Props API references:\n${violations.joinToString("\n")}",
            violations.isEmpty(),
        )
    }

    @Test
    fun `repository and module starts check every configured root`() {
        val root = temporary.newFolder()
        root.resolve("settings.gradle.kts").createNewFile()
        val roots = modules.associateWith { module ->
            val path = "$module/src/main/custom"
            root.resolve(path).mkdirs()
            root.resolve("$path/Allowed.kt").writeText("class TextNodeProps")
            listOf(path)
        }
        val starts = listOf(root, root.resolve("viewcompose-renderer-android"))
        starts.forEach { start -> assertTrue(scan(start, roots).isEmpty()) }
        roots.values.flatten().forEach { path ->
            val seed = root.resolve("$path/Bad.kt")
            seed.writeText("class Props")
            starts.forEach { start ->
                assertEquals(listOf("$path/Bad.kt:1: Props reference"), scan(start, roots))
            }
            seed.delete()
        }

        val empty = root.resolve("viewcompose-runtime/src/main/custom")
        empty.resolve("Allowed.kt").delete()
        assertThrows(IllegalStateException::class.java) { scan(root, roots) }
        empty.delete()
        assertThrows(IllegalStateException::class.java) { scan(starts.last(), roots) }
    }

    private fun scan(start: File, roots: Map<String, List<String>>): List<String> {
        val root = checkNotNull(generateSequence(start.canonicalFile) { it.parentFile }
            .firstOrNull { it.resolve("settings.gradle.kts").isFile }) {
            "Cannot locate repository from $start"
        }
        return modules.flatMap { module ->
            val files = roots.getValue(module).filter(String::isNotBlank)
                .flatMap { path ->
                    root.resolve(path).walkTopDown().onFail { _, error -> throw error }
                        .filter { it.isFile && (it.extension == "kt" || it.extension == "java") }.toList()
                }.distinct()
            check(files.isNotEmpty()) { "No production sources for $module in ${roots[module]}" }
            files.flatMap { file ->
                val path = file.relativeTo(root).invariantSeparatorsPath
                file.readLines().flatMapIndexed { index, line ->
                    forbiddenPatterns.mapNotNull { (name, regex) ->
                        if (regex.containsMatchIn(line)) "$path:${index + 1}: $name" else null
                    }
                }
            }
        }
    }
}
