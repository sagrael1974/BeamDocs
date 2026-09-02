package com.rafaelpaula.beamdocs.localization

import java.io.File

/**
 * The repository walk both halves of the string-resource gate read from.
 *
 * Half A (`StringResourceContractTest`) compares a module's default key set
 * against each of its own locales. Half B (`CrossModuleStringOwnershipTest`)
 * compares default key sets across modules. They must see the same modules and
 * parse names the same way, so the walk lives here rather than in either test.
 *
 * Names only, never values: the value regex used by
 * `BackupSettingsCopyContractTest` stops at the first `<`, so it drops
 * multi-line values and any value containing `<xliff:g>`.
 */
internal data class ResourceKey(val resourceType: String, val name: String)

internal class ResourceModule(
    val name: String,
    /** Default keys a locale is expected to translate: `translatable="false"` excluded. */
    val defaultKeys: Set<ResourceKey>,
    /** Every default key including untranslatable ones, for ownership questions. */
    val declaredKeys: Set<ResourceKey>,
    val localized: Map<String, Set<ResourceKey>>,
) {
    fun gapLines(): List<String> = localized.flatMap { (locale, keys) ->
        (defaultKeys - keys).map { key -> line(locale, key) }
    }

    fun orphanLines(): List<String> = localized.flatMap { (locale, keys) ->
        (keys - defaultKeys).map { key -> line(locale, key) }
    }

    private fun line(locale: String, key: ResourceKey): String =
        "$name | $locale | ${key.resourceType} | ${key.name}"
}

internal object ResourceInventory {

    fun modules(): List<ResourceModule> =
        repositoryRoot.walkTopDown()
            .onEnter { directory -> directory.name !in SkippedDirectories }
            .filter { directory ->
                directory.isDirectory &&
                    directory.name == "res" &&
                    directory.invariantPath.contains("/src/main/")
            }
            .mapNotNull { resourceDirectory ->
                val defaults = resourceDirectory.resolve("values").resolve("strings.xml")
                if (!defaults.isFile) return@mapNotNull null
                val localized = resourceDirectory.listFiles()
                    .orEmpty()
                    .filter { directory -> directory.isDirectory && directory.name.startsWith("values-") }
                    .mapNotNull { directory ->
                        val file = directory.resolve("strings.xml")
                        if (file.isFile) directory.name to resourceKeysIn(file) else null
                    }
                    .toMap()
                ResourceModule(
                    name = moduleNameOf(resourceDirectory),
                    defaultKeys = resourceKeysIn(defaults),
                    declaredKeys = resourceKeysIn(defaults, includeUntranslatable = true),
                    localized = localized,
                )
            }
            .sortedBy(ResourceModule::name)
            .toList()

    private fun moduleNameOf(resourceDirectory: File): String =
        resourceDirectory.invariantPath
            .removePrefix(repositoryRoot.invariantPath)
            .trim('/')
            .substringBefore("/src/main/")
            .replace('/', ':')

    private fun resourceKeysIn(file: File, includeUntranslatable: Boolean = false): Set<ResourceKey> =
        ResourceTagRegex.findAll(file.readText())
            .mapNotNull { match ->
                val tag = match.value
                if (!includeUntranslatable && NotTranslatableRegex.containsMatchIn(tag)) {
                    return@mapNotNull null
                }
                val name = NameRegex.find(tag)?.groupValues?.get(1) ?: return@mapNotNull null
                ResourceKey(resourceType = match.groupValues[1], name = name)
            }
            .toSet()

    private val File.invariantPath: String
        get() = path.replace(File.separatorChar, '/')

    private val SkippedDirectories = setOf("build", ".git", ".gradle", ".idea", "worktrees")

    private val ResourceTagRegex = Regex("""<(string|plurals)\b[^>]*>""")
    private val NameRegex = Regex("""\bname="([^"]+)"""")
    private val NotTranslatableRegex = Regex("""\btranslatable\s*=\s*"false"""")

    private val repositoryRoot: File = generateSequence(
        File(checkNotNull(System.getProperty("user.dir"))).absoluteFile
    ) { parent ->
        parent.parentFile
    }.filterNotNull()
        .first { root -> root.resolve("settings.gradle.kts").isFile }
}
