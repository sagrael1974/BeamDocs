package com.rafaelpaula.beamdocs.backup.data

/**
 * The `.bdbak` archives preserved under `src/test/resources/bdbak-preserved` (D4 / DQ2). Each file
 * was written once by the encrypted export code of the commit named here and is never rewritten;
 * the README beside the files records how. The app's device test reads the same files as assets.
 */
internal enum class PreservedBdbakArchive(
    val fileName: String,
    val writtenBy: String,
    val formatVersion: Int,
    val archiveSha256: String
) {
    V1("v1-ea70f2df.bdbak", "ea70f2df", 1, "32a88aab42e4178184bd4e79a2c552e0fd29dd61a9e5dba50044479fc5543edf"),
    V2_EARLY("v2-early-3f0a2f85.bdbak", "3f0a2f85", 2, "e1bc65b696ed5ec7411780156e5925ad521494e2475f31c448a3b83ecbdfb36b"),
    V2_LATE("v2-late-5254bac8.bdbak", "5254bac8", 2, "158cc671dbc798b12103c05378dab0ec794692309c0ebe4048316f8b98e52182"),
    V3("v3-bab47e8a.bdbak", "bab47e8a", 3, "b5872571b735134a044f1d3237f824ed3ef4e7c86f61d5c5ad98cfacd191d5ed"),
    V3_FULL("v3-full-6f7bd934.bdbak", "6f7bd934", 3, "7fb4e0fa49d1df232abe54fd24efd7dfc0ca4108efe72b0b45528f483fcaaea4"),
    V4("v4-5bc5e9ba.bdbak", "5bc5e9ba", 4, "54740dfe3fbabed31ad6b369376d1b8ae99ddec7f23b34796c2e25d9a904d59c"),
    V4_LEARNING("v4-d2a1f5e7.bdbak", "d2a1f5e7", 4, "d988fdc2cd587c0fb72389b25c014470d30e4f0548f8c26f4f050274007d81c0"),
    V4_EDITED("v4-f05345d6.bdbak", "f05345d6", 4, "200be9146c2991f506b64da5209c2c5ff4c1d33b1c0fc39bd56f9b3f38171611");

    fun bytes(): ByteArray =
        requireNotNull(PreservedBdbakArchive::class.java.getResourceAsStream("/$DIRECTORY/$fileName")) {
            "missing preserved archive $fileName"
        }.use { it.readBytes() }

    companion object {
        const val DIRECTORY = "bdbak-preserved"

        /** Synthetic test password of every preserved archive; no real backup uses it. */
        const val PASSWORD = "d4-synthetic-fixture-password"

        const val V1_PDF_SHA256 = "56e8f96061fd48f782127a45ebac3a176b1b277e5e713929568df1fa93da2b6f"
        const val V2_EARLY_PDF_SHA256 = "6f05bcbefa33df71c4e70fc70bd1c96cda1541c144ac5ec59b562222c2c42895"
        const val V2_LATE_INVOICE_PDF_SHA256 = "2e429586b268c9ec565b96f2919f541c61f281cb2239453cb489105f205260c5"
        const val V2_LATE_RECEIPT_PDF_SHA256 = "ff06f02c72f2d480c03cfeb991d7d3d9b57dfc5188479d0f2b5cc7bb76cc3525"
        const val V3_SOURCE_PDF_SHA256 = "1f0a4a9ab133586a2b669d79e5df512458988386fcf00d52ccd7e628af631bd2"
        const val V3_CURRENT_PDF_SHA256 = "c3a59398a8e2cf68c9934acf21f2c5d030e8a17534b573ede8e998096d6a8066"
        const val V3_SIGNATURE_PNG_SHA256 = "08ced2188e8d3228c1911aeb0b9a4acd72647e5376c79bb7dc73618cb382d75c"
        const val V3_FULL_FAVOURITE_PDF_SHA256 = "6a40d6c900e381b0cdd08b93a51c7fc7e1cc700e89306e0ce94573e68f3f5a66"
        const val V3_FULL_PLAIN_PDF_SHA256 = "854afa1f08b8db09c6b5f99e5a1393fac83be4a4e6c7b7825b075681a3b4152b"
        const val V3_FULL_SOURCE_PDF_SHA256 = "337e76fab33d10f4ce57b8a87233b36d84d3094f0720640c720c814de41277a6"
        const val V3_FULL_CURRENT_PDF_SHA256 = "95f9904e6fe117430613da89e6ec92ef3a4fa5940c4bbaaaf7eaedc082472ef7"
        const val V3_FULL_SIGNATURE_PNG_SHA256 = "489cc523cfb7d3e4aa59e025afea871a5131b07c5aeacc99a7e114b421bf7d24"
        const val V4_MANUAL_PDF_SHA256 = "6a40d6c900e381b0cdd08b93a51c7fc7e1cc700e89306e0ce94573e68f3f5a66"
        const val V4_PLAIN_PDF_SHA256 = "854afa1f08b8db09c6b5f99e5a1393fac83be4a4e6c7b7825b075681a3b4152b"
    }
}
