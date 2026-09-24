package com.rafaelpaula.beamdocs.core.file

/**
 * [BeamDocsFileProvider] under a second component name, so the test manifest can run it in a
 * process of its own. Adds nothing: the query path is final in the parent.
 */
class ColdProcessBeamDocsFileProvider : BeamDocsFileProvider()
