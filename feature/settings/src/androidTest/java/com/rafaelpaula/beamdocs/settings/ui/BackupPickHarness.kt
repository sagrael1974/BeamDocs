package com.rafaelpaula.beamdocs.settings.ui

import android.app.Activity
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.LocalActivityResultRegistryOwner
import androidx.activity.compose.setContent
import androidx.activity.result.ActivityResultRegistry
import androidx.activity.result.ActivityResultRegistryOwner
import androidx.activity.result.contract.ActivityResultContract
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.core.app.ActivityOptionsCompat
import androidx.test.platform.app.InstrumentationRegistry
import com.rafaelpaula.beamdocs.backup.domain.BackupResult
import com.rafaelpaula.beamdocs.backup.domain.EncryptedBackupResult
import com.rafaelpaula.beamdocs.backup.domain.EncryptedRestoreResult
import com.rafaelpaula.beamdocs.backup.domain.EnqueueAutoBackupCatchUpUseCase
import com.rafaelpaula.beamdocs.backup.domain.WipeablePassword
import com.rafaelpaula.beamdocs.core.platform.backup.BackupFolderGrant
import com.rafaelpaula.beamdocs.core.platform.backup.BackupRepository
import com.rafaelpaula.beamdocs.core.platform.signatures.SavedSignatureRepository
import com.rafaelpaula.beamdocs.core.privacy.OperationalUri
import com.rafaelpaula.beamdocs.core.settings.BackupSettings
import com.rafaelpaula.beamdocs.core.settings.SettingsRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flowOf
import java.lang.reflect.Method
import kotlin.coroutines.Continuation
import kotlin.coroutines.intrinsics.COROUTINE_SUSPENDED
import java.lang.reflect.Proxy

/**
 * The real [BackupSettingsRoute] and [BackupSettingsViewModel] on fake repositories, with an
 * [ActivityResultRegistry] the test controls: a launch records its request code and opens
 * nothing, and the test dispatches the picker's result itself.
 *
 * The harness lives outside the activity, so the ViewModel, the fakes and the registry survive a
 * real activity recreation the way the activity's own ViewModel store and registry would; the
 * route itself is composed again on the new activity and restores its saved state.
 *
 * The fakes answer only the calls these flows make; any other call fails loudly.
 */
internal class BackupPickHarness(
    folderName: String = SYNTHETIC_FOLDER_NAME,
    private val folderUri: Uri = SYNTHETIC_FOLDER_URI,
) {
    /** Every call the fakes received, by name, in order. */
    val calls: MutableList<String> = mutableListOf()

    /** The `releasePreviousPermission` argument of every folder save. */
    val releaseFlags: MutableList<Boolean> = mutableListOf()

    /** When true, the next folder saves fail like a DataStore write failure. */
    var failSaves: Boolean = false

    /** Request codes of every picker launch, across registries. */
    val launches: MutableList<Int> = mutableListOf()

    /** When set, a launch throws this, the way the platform throws when no app can pick. */
    var launchFailure: (() -> Throwable)? = null

    var registry = ControlledResultRegistry(launches) { launchFailure }
        private set

    /** The registry state the activity would save in onSaveInstanceState, before a recreation. */
    fun saveRegistryState(): Bundle = onMain {
        launchKeys += registry.keysByLaunch
        Bundle().also(registry::onSaveInstanceState)
    }

    /**
     * The request code the launcher that made launch [launchRequestCode] is registered under now.
     * The picker's launcher registers again when its screen recomposes and then gets a new request
     * code, so a result sent to the old code no longer reaches it; the key it is saved under stays.
     */
    fun currentRequestCodeOfLauncher(launchRequestCode: Int): Int = onMain {
        val key = checkNotNull(registry.keysByLaunch[launchRequestCode] ?: launchKeys[launchRequestCode]) {
            "no launch with this request code"
        }
        val registered = registry.registeredRequestCodes()
        checkNotNull(registered[key]) { "the launcher is not registered" }
    }

    private val launchKeys: MutableMap<Int, String> = mutableMapOf()

    /** The new activity's registry, restored from [saved] before anything registers on it. */
    fun restoreRegistryState(saved: Bundle) {
        registry = onMain {
            ControlledResultRegistry(launches) { launchFailure }.also { it.onRestoreInstanceState(saved) }
        }
    }

    private val settings = MutableStateFlow(BackupSettings())

    private val settingsRepository: SettingsRepository = fake { method, args ->
        when (method.name) {
            "getBackupSettingsFlow" -> settings
            "saveBackupFolder" -> {
                calls += "saveBackupFolder"
                releaseFlags += args[3] as Boolean
                if (failSaves) throw IllegalStateException("synthetic save failure")
                Unit
            }
            "setAutoBackupEnabled" -> {
                calls += "setAutoBackupEnabled:${args[0]}"
                Unit
            }
            "updateBackupOutcome" -> {
                calls += "updateBackupOutcome"
                Unit
            }
            "updateEncryptedBackupOutcome" -> {
                calls += "updateEncryptedBackupOutcome"
                Unit
            }
            "updateBackupFolderAccessState" -> {
                calls += "updateBackupFolderAccessState"
                Unit
            }
            else -> unsupported(method)
        }
    }

    private val backupRepository: BackupRepository = fake { method, args ->
        when (method.name) {
            "persistBackupFolderAccess" -> {
                calls += "persistBackupFolderAccess"
                BackupFolderGrant.Granted(
                    treeUri = args[0] as OperationalUri,
                    persistedFlags = PERSISTED_FLAGS,
                    folderDisplayName = folderName
                )
            }
            "validateBackupFolderAccess" -> true
            "runManualBackup" -> {
                calls += "runManualBackup"
                BackupResult(1, 0, 0, null)
            }
            "createEncryptedBackup" -> {
                calls += "createEncryptedBackup"
                // The implementation owns the password and closes it; this fake does so at once.
                (args[1] as WipeablePassword).close()
                @Suppress("UNCHECKED_CAST")
                pendingCreate = args.last() as Continuation<Any?>
                COROUTINE_SUSPENDED
            }
            "previewAutoRestore" -> {
                calls += "previewAutoRestore"
                emptyList<Any>()
            }
            "restoreEncryptedBackup" -> {
                calls += "restoreEncryptedBackup"
                restoreSources += args[0] as OperationalUri
                // The implementation owns the password and closes it; this fake does so at once.
                (args[1] as WipeablePassword).close()
                @Suppress("UNCHECKED_CAST")
                pendingRestore = args.last() as Continuation<Any?>
                COROUTINE_SUSPENDED
            }
            else -> unsupported(method)
        }
    }

    /** The source of every restore the fake received, in order (compared by identity). */
    val restoreSources: MutableList<OperationalUri> = mutableListOf()

    /** The restore the fake holds suspended until [answerRestore]. */
    private var pendingRestore: Continuation<Any?>? = null

    val isRestoreWaiting: Boolean get() = onMain { pendingRestore != null }

    /** Ends the suspended restore with [result] on the main thread, where the coordinator runs. */
    fun answerRestore(result: Result<EncryptedRestoreResult>) = onMain {
        val restore = checkNotNull(pendingRestore) { "no restore is waiting" }
        pendingRestore = null
        restore.resumeWith(result)
    }

    /** The file picker's answer for launch [requestCode]: [file], readable. */
    fun dispatchPickedFile(requestCode: Int, file: Uri): Boolean = dispatch(
        requestCode,
        Activity.RESULT_OK,
        Intent().setData(file).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    )

    /** The create the fake holds suspended until [answerCreate]. */
    private var pendingCreate: Continuation<Any?>? = null

    val isCreateWaiting: Boolean get() = onMain { pendingCreate != null }

    /** Ends the suspended create with [result] on the main thread, where the coordinator runs. */
    fun answerCreate(result: Result<EncryptedBackupResult>) = onMain {
        val create = checkNotNull(pendingCreate) { "no create is waiting" }
        pendingCreate = null
        create.resumeWith(result)
    }

    private val savedSignatures: SavedSignatureRepository = fake { method, _ ->
        when (method.name) {
            "getSavedSignatureFlow" -> flowOf(null)
            else -> unsupported(method)
        }
    }

    // Built by reflection so the test needs no compile-time view of the documents domain: the
    // catch-up reads the library once (recorded) and enqueues nothing.
    private val enqueueCatchUp: EnqueueAutoBackupCatchUpUseCase = run {
        val constructor = EnqueueAutoBackupCatchUpUseCase::class.java.constructors.single()
        val documents = fakeOf(constructor.parameterTypes[0]) { method, _ ->
            when (method.name) {
                "getDocuments" -> {
                    calls += "enqueueCatchUp"
                    flowOf(emptyList<Any>())
                }
                else -> unsupported(method)
            }
        }
        val scheduler = fakeOf(constructor.parameterTypes[1]) { method, _ -> unsupported(method) }
        constructor.newInstance(documents, scheduler) as EnqueueAutoBackupCatchUpUseCase
    }

    val viewModel: BackupSettingsViewModel = onMain {
        BackupSettingsViewModel(settingsRepository, backupRepository, enqueueCatchUp, savedSignatures)
    }

    private val registryOwner = object : ActivityResultRegistryOwner {
        override val activityResultRegistry: ActivityResultRegistry get() = registry
    }

    /** Composes the route on [activity]; called again on the new activity after a recreation. */
    fun setContentOn(activity: ComponentActivity) {
        activity.setContent {
            val owner = remember { registryOwner }
            CompositionLocalProvider(LocalActivityResultRegistryOwner provides owner) {
                SettingsTestScene {
                    BackupSettingsRoute(onNavigateBack = {}, viewModel = viewModel)
                }
            }
        }
    }

    /** The picker's answer for the last launch: the synthetic folder, granted. */
    fun pickedResultData(): Intent = Intent()
        .setData(folderUri)
        .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION)

    /** Dispatches a result for [requestCode] on the main thread; returns the registry's answer. */
    fun dispatch(requestCode: Int, resultCode: Int, data: Intent?): Boolean =
        onMain { registry.dispatchResult(requestCode, resultCode, data) }

    fun dispatchPicked(requestCode: Int): Boolean = dispatch(requestCode, Activity.RESULT_OK, pickedResultData())

    fun dispatchCancelled(requestCode: Int): Boolean = dispatch(requestCode, Activity.RESULT_CANCELED, null)

    private fun <T> fake(type: Class<T>, answer: (Method, Array<Any?>) -> Any?): T =
        type.cast(fakeOf(type, answer))

    private inline fun <reified T> fake(noinline answer: (Method, Array<Any?>) -> Any?): T =
        fake(T::class.java, answer)

    private fun fakeOf(type: Class<*>, answer: (Method, Array<Any?>) -> Any?): Any =
        Proxy.newProxyInstance(type.classLoader, arrayOf(type)) { proxy, method, args ->
            when (method.name) {
                "toString" -> "fake ${type.simpleName}"
                "hashCode" -> System.identityHashCode(proxy)
                "equals" -> proxy === args?.get(0)
                else -> answer(method, args ?: emptyArray())
            }
        }

    private fun unsupported(method: Method): Nothing =
        throw UnsupportedOperationException("Not part of this fake: ${method.name}")

    companion object {
        const val SYNTHETIC_FOLDER_NAME = "Synthetic B2 folder"
        val SYNTHETIC_FOLDER_URI: Uri =
            Uri.parse("content://com.android.externalstorage.documents/tree/primary%3ASyntheticB2")
        const val PERSISTED_FLAGS =
            Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION

        fun <T> onMain(block: () -> T): T {
            var result: Result<T>? = null
            InstrumentationRegistry.getInstrumentation().runOnMainSync {
                result = runCatching(block)
            }
            return result!!.getOrThrow()
        }
    }
}

/**
 * A registry whose launches open nothing. [launchFailure], when it answers a failure, is thrown
 * from the launch, the way the platform throws when no app can handle the picker intent. Like the
 * activity's own registry it is saved and restored across a recreation, pending results included.
 */
internal class ControlledResultRegistry(
    private val launches: MutableList<Int>,
    private val launchFailure: () -> (() -> Throwable)?,
) : ActivityResultRegistry() {

    override fun <I, O> onLaunch(
        requestCode: Int,
        contract: ActivityResultContract<I, O>,
        input: I,
        options: ActivityOptionsCompat?
    ) {
        launchFailure()?.let { throw it() }
        launches += requestCode
        keysByLaunch[requestCode] = checkNotNull(registeredRequestCodes().entries.single { it.value == requestCode }.key)
    }

    /** The launcher key of each launch made on this registry. */
    val keysByLaunch: MutableMap<Int, String> = mutableMapOf()

    /** Key to request code of every registered launcher, read from the state the registry saves. */
    fun registeredRequestCodes(): Map<String, Int> {
        val state = Bundle().also(::onSaveInstanceState)
        val codes = checkNotNull(state.getIntegerArrayList("KEY_COMPONENT_ACTIVITY_REGISTERED_RCS"))
        val keys = checkNotNull(state.getStringArrayList("KEY_COMPONENT_ACTIVITY_REGISTERED_KEYS"))
        return keys.zip(codes).toMap()
    }
}
