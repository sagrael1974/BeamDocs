package com.rafaelpaula.beamdocs.documents.domain.intelligence

data class OcrTextLayout(
    val blocks: List<OcrTextBlock>,
    val plainText: String
) {
    val isEmpty: Boolean = plainText.isBlank()
}

data class OcrTextBlock(
    val blockIndex: Int,
    val lines: List<OcrTextLayoutLine>,
    val startOffset: Int,
    val endOffset: Int
)

data class OcrTextLayoutLine(
    val text: String,
    val sourceLineIndex: Int?,
    val startOffset: Int,
    val endOffset: Int
)

data class OcrTextEntitySpan(
    val type: OcrTextEntityType,
    val startOffset: Int,
    val endOffset: Int,
    val scope: OcrTextEntityScope = OcrTextEntityScope.GLOBAL
)

enum class OcrTextEntityType {
    IBAN,
    BANK_ACCOUNT,
    AMOUNT,
    DATE,
    EMAIL,
    PHONE,
    URL,
    REFERENCE
}

enum class OcrTextEntityScope {
    GLOBAL,
    COUNTRY_SPECIFIC
}
