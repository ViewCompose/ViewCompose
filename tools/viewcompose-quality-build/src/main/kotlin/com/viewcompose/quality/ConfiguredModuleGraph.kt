package com.viewcompose.quality

import org.gradle.api.Project
import org.gradle.api.artifacts.ProjectDependency
import org.gradle.api.tasks.Input

internal data class ProjectEdge(
    @get:Input val source: String,
    @get:Input val configuration: String,
    @get:Input val target: String,
)

private val productionBuckets = setOf(
    "api", "implementation", "compileOnly", "compileOnlyApi", "runtimeOnly",
    "compileClasspath", "runtimeClasspath",
)

private val testBucket = Regex("""(?:^test|Test)(?=[A-Z])""")

private fun String.isProductionBucket(): Boolean =
    !testBucket.containsMatchIn(this) && productionBuckets.any { suffix ->
        this == suffix || endsWith(suffix.replaceFirstChar(Char::uppercaseChar))
    }

// Follow inheritance so a custom bucket feeding a variant cannot hide a project dependency.
// Inspect declarations only. Resolving the classpath here would require a compilable graph.
internal fun Project.productionProjectEdges(): List<ProjectEdge> = configurations.names
    .filter { it.isProductionBucket() }
    .flatMap { configurations.getByName(it).hierarchy }
    .distinctBy { it.name }
    .sortedBy { it.name }
    .flatMap { configuration ->
        configuration.dependencies.withType(ProjectDependency::class.java)
            .map { dependency -> ProjectEdge(name, configuration.name, dependency.path.removePrefix(":")) }
            .sortedBy { it.target }
    }

internal fun productionCycles(edges: List<ProjectEdge>): List<String> {
    val outgoing = edges.groupBy { it.source }
    val incoming = edges.groupBy { it.target }
    fun reachable(start: String, next: (String) -> List<String>): Set<String> {
        val visited = mutableSetOf<String>()
        val pending = ArrayDeque(listOf(start))
        while (pending.isNotEmpty()) {
            val module = pending.removeFirst()
            if (visited.add(module)) pending.addAll(next(module))
        }
        return visited
    }

    // A strongly connected component is exactly the intersection of both reachability sets.
    val remaining = outgoing.keys.toSortedSet()
    val violations = mutableListOf<String>()
    while (remaining.isNotEmpty()) {
        val start = remaining.first()
        val forward = reachable(start) { outgoing[it].orEmpty().map(ProjectEdge::target) }
        val reverse = reachable(start) { incoming[it].orEmpty().map(ProjectEdge::source) }
        val component = forward intersect reverse
        remaining.removeAll(component)
        val links = component.flatMap { outgoing[it].orEmpty() }
            .filter { it.target in component }
            .map { "${it.source}:${it.configuration} -> ${it.target}" }
            .sorted()
        if (links.isNotEmpty()) violations += "production dependency cycle: ${links.joinToString()}"
    }
    return violations
}
