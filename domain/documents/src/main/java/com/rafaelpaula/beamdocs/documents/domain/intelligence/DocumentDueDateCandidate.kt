package com.rafaelpaula.beamdocs.documents.domain.intelligence

data class DocumentDueDateCandidate(
    val dueDate: String,
    val sourceText: String,
    val confidence: Float
)
