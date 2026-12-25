// Lists every library slot ships, for licenses.txt: ./gradlew -I tools/libraries.init.gradle.kts slotDeps --no-configuration-cache
gradle.projectsEvaluated {
    fun Project.list(config: String) = tasks.register("slotDeps") {
        val names = configurations.named(config).flatMap { it.incoming.resolutionResult.rootComponent }.map { root ->
            val seen = sortedSetOf<String>()
            fun walk(c: org.gradle.api.artifacts.result.ResolvedComponentResult) {
                (c.id as? org.gradle.api.artifacts.component.ModuleComponentIdentifier)?.let { if (!seen.add("${it.group}:${it.module}:${it.version}")) return }
                c.dependencies.forEach { d -> (d as? org.gradle.api.artifacts.result.ResolvedDependencyResult)?.selected?.let(::walk) }
            }
            walk(root); seen.joinToString("\n")
        }
        val out = File(gradle.rootProject.rootDir, "build/libraries-${this@list.name}.txt")
        inputs.property("names", names)
        doLast { out.writeText(names.get()) }
    }
    val r = gradle.rootProject
    r.project(":desktopApp").list("runtimeClasspath")
    r.project(":androidApp").list("releaseRuntimeClasspath")
    r.project(":webApp").list("wasmJsRuntimeClasspath")
}
