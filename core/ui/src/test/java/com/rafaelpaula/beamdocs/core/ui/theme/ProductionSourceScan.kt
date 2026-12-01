package com.rafaelpaula.beamdocs.core.ui.theme

import java.io.File

/**
 * The repository scan shared by the theme's source guards (`RedesignBAdoptionGuardTest`,
 * `StatusBarColorGuardTest`). The shipped source sets of every module are inputs of this test task
 * (the repository-scanning convention in `core/ui/build.gradle.kts`), so a change in an untouched
 * module reruns the guards.
 */
internal val SOURCE_EXTENSIONS = setOf("kt", "java")

private val SOURCE_SETS = listOf("main", "debug", "release")
private val IGNORED_DIRECTORIES = setOf(".git", ".gradle", ".idea", ".kotlin", ".claude", "build", "build-logic", "tmp", "node_modules")

/** Every file with one of [extensions] (`.kt` and `.java` by default) of the `main`, `debug` and `release` source sets of every module. */
internal fun productionSourceFiles(root: File, extensions: Set<String> = SOURCE_EXTENSIONS): List<File> =
    root.walkTopDown()
        .onEnter { directory -> directory == root || directory.name !in IGNORED_DIRECTORIES || isInsideSourceTree(directory, root) }
        .filter { it.isDirectory && it.name == "src" && File(it.parentFile, "build.gradle.kts").isFile }
        .flatMap { src -> SOURCE_SETS.map { File(src, it) }.filter { it.isDirectory }.asSequence() }
        .flatMap { sourceSet -> sourceSet.walkTopDown().filter { it.isFile && it.extension in extensions } }
        .toList()

/** A package folder named like an ignored output folder (`build`, `tmp`) inside `src` is still scanned. */
private fun isInsideSourceTree(directory: File, root: File): Boolean =
    "src" in directory.relativeTo(root).invariantSeparatorsPath.split('/')

internal fun findProjectRoot(): File {
    var current: File? = File(requireNotNull(System.getProperty("user.dir"))).absoluteFile
    while (current != null) {
        if (File(current, "settings.gradle.kts").exists()) return current
        current = current.parentFile
    }
    error("Unable to locate BeamDocs project root")
}
