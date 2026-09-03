package com.rafaelpaula.beamdocs.architecture

import java.io.File

/**
 * The production Kotlin of every included module, parsed once.
 *
 * Several gates need the same corpus, and PSI parsing the whole repository is the expensive part of
 * running them. JUnit builds a fresh test instance per method, so the parse is cached here rather
 * than in any one test class, and a second gate costs a filter instead of a second walk.
 */
internal object ProductionSourceCorpus {

    val rootDir: File = generateSequence(
        File(checkNotNull(System.getProperty("user.dir"))).absoluteFile
    ) { directory -> directory.parentFile }
        .filterNotNull()
        .first { directory -> directory.resolve("settings.gradle.kts").isFile }

    val models: List<KotlinSourceModel> by lazy {
        files().map { file ->
            KotlinSourceAnalyzer.analyze(
                sourceKey = file.relativeTo(rootDir).invariantSeparatorsPath,
                source = file.readText(),
            )
        }
    }

    /** `main` and `release`: the source sets that ship. Test sources are deliberately absent. */
    fun files(): List<File> = includedModules().flatMap { module ->
        listOf("main", "release")
            .map { sourceSet -> moduleDir(module).resolve("src/$sourceSet") }
            .filter { it.isDirectory }
            .flatMap { sourceDir ->
                sourceDir.walkTopDown().filter { it.isFile && it.extension == "kt" }.toList()
            }
    }

    private fun includedModules(): List<String> =
        INCLUDE_PATTERN.findAll(rootDir.resolve("settings.gradle.kts").readText())
            .map { it.groupValues[1] }
            .filterNot { it.startsWith(":test-utils:") }
            .toList()

    private fun moduleDir(module: String): File =
        rootDir.resolve(module.removePrefix(":").replace(':', '/'))

    private val INCLUDE_PATTERN = Regex("""include\("(:[^"]+)"\)""")
}
