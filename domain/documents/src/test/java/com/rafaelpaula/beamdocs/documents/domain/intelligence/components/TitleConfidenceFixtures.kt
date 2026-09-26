package com.rafaelpaula.beamdocs.documents.domain.intelligence.components

import com.rafaelpaula.beamdocs.documents.domain.naming.SemanticConfidenceBand
import com.rafaelpaula.beamdocs.documents.domain.naming.SemanticConfidenceScore

/** Field confidences above the naming thresholds, for tests that start from given entities. */
internal val CONFIDENT_TITLE = SemanticConfidenceScore(value = 0.85f, band = SemanticConfidenceBand.HIGH)

internal val CONFIDENT_ISSUER = SemanticConfidenceScore(value = 0.8f, band = SemanticConfidenceBand.HIGH)
