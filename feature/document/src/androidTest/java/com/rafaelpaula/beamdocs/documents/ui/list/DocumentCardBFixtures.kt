package com.rafaelpaula.beamdocs.documents.ui.list

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.net.Uri
import com.rafaelpaula.beamdocs.documents.domain.ocr.OcrStatus
import com.rafaelpaula.beamdocs.documents.ui.reminders.DocumentReminderUiModel
import com.rafaelpaula.beamdocs.documents.ui.reminders.ReminderStatus
import java.io.File
import java.io.FileOutputStream

/**
 * The fixed synthetic documents of the document-card tests (S3-B2b): six titles with generated page
 * images, two of them with a due date, one a favorite. The same six drive the B5 before/after
 * capture, so their content must never change between those two runs.
 */
internal object DocumentCardBFixtures {

    class Entry(val doc: DocumentUiModel, val reminder: DocumentReminderUiModel?)

    /** One generated page image per index, written once per run into the app's cache. */
    fun pageImage(context: Context, index: Int): String {
        val file = File(context.cacheDir, "card-b-page-$index.png")
        if (!file.exists()) {
            val bitmap = Bitmap.createBitmap(400, 520, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(bitmap)
            canvas.drawColor(0xFFFFFFFF.toInt())
            val paint = Paint().apply { color = 0xFF2B3550.toInt() }
            canvas.drawRect(40f, 50f, 40f + 140f + 20 * index, 80f, paint)
            paint.color = 0xFFB7BFD4.toInt()
            var y = 120f
            var k = 0
            while (y < 470f) {
                canvas.drawRect(40f, y, 360f - ((k * 37 + index * 53) % 120), y + 14f, paint)
                y += 34f
                k++
            }
            FileOutputStream(file).use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
        }
        return Uri.fromFile(file).toString()
    }

    fun entries(context: Context, ocr: Map<Long, OcrStatus> = emptyMap()): List<Entry> {
        fun doc(id: Long, title: String, folder: String?, pages: Int, favorite: Boolean, image: Int) = DocumentUiModel(
            id = id,
            fileName = "$title.pdf",
            displayName = title,
            createdAtMillis = BASE_MILLIS - id * 60_000L,
            formattedDate = "8. Dez 2026",
            pageCount = pages,
            thumbnailUri = pageImage(context, image),
            fileUri = "file:///synthetic/$id.pdf",
            formattedSize = "1 MB",
            ocrStatus = ocr[id] ?: OcrStatus.DONE,
            extractedText = null,
            folderName = folder,
            folderId = if (folder == null) null else 7L,
            isFavorite = favorite
        )
        fun reminder(id: Long, title: String, status: ReminderStatus, compact: String) = DocumentReminderUiModel(
            reminderId = "r$id",
            documentId = id,
            title = title,
            documentName = title,
            dueDateIso = "2026-12-20",
            formattedDueDate = compact,
            compactDueDate = compact,
            status = status
        )
        return listOf(
            Entry(doc(1, "Umowa najmu – mieszkanie przy ulicy Przykładowej, aneks nr 2 do umowy", "Mieszkanie", 5, false, 0), null),
            Entry(
                doc(2, "Faktura 11/2026 – prąd", "Rachunki", 2, false, 1),
                reminder(2, "Faktura 11/2026 – prąd", ReminderStatus.UPCOMING, "20.12")
            ),
            Entry(
                doc(3, "Polisa OC – samochód", "Auto", 4, false, 2),
                reminder(3, "Polisa OC – samochód", ReminderStatus.OVERDUE, "02.12")
            ),
            Entry(doc(4, "Zaświadczenie lekarskie", "Zdrowie", 1, true, 3), null),
            Entry(doc(5, "Umowa o pracę – aneks", null, 3, false, 4), null),
            Entry(doc(6, "Akt notarialny", "Dom", 7, false, 5), null)
        )
    }

    /** 2026-12-08 12:00 UTC: every entry of a run falls on one day, so a list has a single heading. */
    const val BASE_MILLIS = 1_796_731_200_000L
}
