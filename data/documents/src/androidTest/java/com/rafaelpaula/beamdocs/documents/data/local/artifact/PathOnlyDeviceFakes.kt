package com.rafaelpaula.beamdocs.documents.data.local.artifact

import com.rafaelpaula.beamdocs.core.file.SecureDocumentStore
import com.rafaelpaula.beamdocs.documents.domain.migration.ArtifactMaterializationScheduler
import java.lang.reflect.Proxy

/**
 * Device tests have no Mockito mock maker (no `mockito-android`), so a store that only resolves
 * storage keys is a proxy: [artifactPaths] answers `artifactPath`, every other call returns the
 * type's empty value and is never what a test asserts on.
 */
internal fun pathOnlyStore(artifactPaths: Map<String, String> = emptyMap()): SecureDocumentStore =
    Proxy.newProxyInstance(
        SecureDocumentStore::class.java.classLoader,
        arrayOf(SecureDocumentStore::class.java)
    ) { _, method, args ->
        when {
            method.name == "artifactPath" -> artifactPaths[args?.firstOrNull() as? String]
            method.returnType == java.lang.Boolean.TYPE -> false
            method.returnType == Integer.TYPE -> 0
            method.returnType == java.lang.Long.TYPE -> 0L
            else -> null
        }
    } as SecureDocumentStore

internal val noMaterialization = object : ArtifactMaterializationScheduler {
    override fun enqueue() = Unit
}
