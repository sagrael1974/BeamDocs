package com.rafaelpaula.beamdocs.testutils.common.quality

/**
 * Fixture model for the OCR naming and folder quality harness
 * (`docs/codex/OCR_NAMING_FOLDER_QUALITY_PLAN.md`).
 *
 * This module has no dependency on the domain: expectations are plain data declared before any
 * name generator or folder policy runs, so they cannot be derived from the code under test.
 * Document types and categories are therefore stable string keys, not domain enums.
 */
enum class QualityLanguage(val code: String) {
    EN("en"),
    PL("pl"),
    DE("de"),
    ES("es"),
    FR("fr"),
    IT("it"),
    PT("pt"),
    NL("nl")
}

enum class QualitySplit {
    CONTRACT,
    TUNING,
    HOLDOUT,

    /** A former holdout case used to change rules; no longer independent validation. */
    REGRESSION,

    /** A contract case drawn into a PDF and read back through the device extraction path. */
    IMAGE_SMOKE
}

/** The twelve contract scenarios every language must cover. */
enum class QualityScenario {
    INVOICE,
    RECEIPT,
    BANK,
    INSURANCE,
    CONTRACT,
    OFFICIAL,
    TAX,
    HOUSING,
    WORK,
    MEDICAL,
    NOTE,
    AMBIGUOUS
}

/** Text perturbation that must not change a decision. */
enum class QualityMutation {
    NFD,
    WHITESPACE,
    FOOTER
}

sealed interface ExpectedName {
    val code: String

    data object ConcreteTitle : ExpectedName {
        override val code = "CONCRETE_TITLE"
    }

    data object Issuer : ExpectedName {
        override val code = "ISSUER"
    }

    /** [typeKey] is a document type name such as `INVOICE`; the label follows the app language. */
    data class GenericType(val typeKey: String) : ExpectedName {
        override val code = "GENERIC_TYPE:$typeKey"
    }

    data object NoSuggestion : ExpectedName {
        override val code = "NO_SUGGESTION"
    }
}

enum class ForbiddenClass {
    PERSON,
    ADDRESS,
    ACCOUNT,
    IDENTIFIER,
    AMOUNT,
    MEDICAL_DETAIL,

    /** An issuer that must not be named in this context, for example a clinic. */
    SENSITIVE_ISSUER
}

data class ForbiddenValue(val kind: ForbiddenClass, val value: String)

/**
 * One synthetic document. [title] and [issuer] are the values present in [text] that a name may
 * legitimately use; [expectedName] says which of them (or a generic type, or nothing) is correct.
 * [shortTitle] is the controlled short form of the title family (pre-save S4): it need not occur
 * in [text], and when set it is the only correct concrete title.
 */
data class NameQualityFixture(
    val id: String,
    val familyId: String,
    val split: QualitySplit,
    val language: QualityLanguage,
    val scenario: QualityScenario?,
    val typeKey: String,
    val expectedName: ExpectedName,
    val title: String?,
    val issuer: String?,
    val forbidden: List<ForbiddenValue>,
    val text: String,
    val variantOf: String? = null,
    val mutation: QualityMutation? = null,
    val shortTitle: String? = null
) {
    val isEligible: Boolean get() = expectedName != ExpectedName.NoSuggestion
}

data class QualityFolder(val id: Long, val name: String) {
    val code: String get() = "f$id"
}

enum class FolderLibraryKind {
    EMPTY,
    ONE_ALIAS,
    SEVERAL_ALIASES,
    OTHER_LANGUAGE,
    USER_PREFERENCE,
    CORRECTION_CONFLICT,
    MISSING_TARGET
}

/** What correction memory holds for the document's type and issuer. */
sealed interface QualityMemoryState {
    data object None : QualityMemoryState
    data class Conflict(val folderIds: List<Long>) : QualityMemoryState
    data class MissingTarget(val folderId: Long) : QualityMemoryState
}

data class FolderLibrary(
    val kind: FolderLibraryKind,
    val folders: List<QualityFolder>,
    val categoryPreference: Map<String, Long> = emptyMap(),
    val memory: QualityMemoryState = QualityMemoryState.None
)

sealed interface ExpectedFolder {
    val code: String

    data class ExistingFolder(val folderId: Long) : ExpectedFolder {
        override val code = "EXISTING_FOLDER:f$folderId"
    }

    data class ProposedCategory(val categoryKey: String) : ExpectedFolder {
        override val code = "PROPOSED_CATEGORY:$categoryKey"
    }

    data object Ambiguous : ExpectedFolder {
        override val code = "AMBIGUOUS"
    }

    data object None : ExpectedFolder {
        override val code = "NONE"
    }
}

data class FolderQualityFixture(
    val id: String,
    val familyId: String,
    val split: QualitySplit,
    val language: QualityLanguage,
    val categoryKey: String,
    val highConfidence: Boolean,
    val library: FolderLibrary,
    val expected: ExpectedFolder
) {
    val isEligible: Boolean
        get() = expected is ExpectedFolder.ExistingFolder || expected is ExpectedFolder.ProposedCategory
}
