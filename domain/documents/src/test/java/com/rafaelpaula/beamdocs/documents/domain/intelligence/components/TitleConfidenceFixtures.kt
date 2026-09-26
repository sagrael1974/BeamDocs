package com.rafaelpaula.beamdocs.documents.domain.intelligence.components

import com.rafaelpaula.beamdocs.documents.domain.naming.SemanticConfidenceBand
import com.rafaelpaula.beamdocs.documents.domain.naming.SemanticConfidenceScore

/** A ranked title above the admission threshold, for tests that start from given entities. */
internal val CONFIDENT_TITLE = SemanticConfidenceScore(value = 0.85f, band = SemanticConfidenceBand.HIGH)
