package com.example.data

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

const val MAX_PDF_BYTES = 15L * 1024L * 1024L

sealed interface PdfReadResult {
    data class Success(val pdf: SelectedPdf) : PdfReadResult
    data class Error(val reason: PdfReadError) : PdfReadResult
}

enum class PdfReadError {
    TOO_LARGE,
    EMPTY,
    UNREADABLE,
}

object PdfReader {
    suspend fun readFromUri(context: Context, uri: Uri): PdfReadResult =
        withContext(Dispatchers.IO) {
            try {
                val resolver = context.contentResolver
                var displayName = "Document.pdf"
                var reportedSize = -1L

                resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE), null, null, null)
                    ?.use { cursor ->
                        if (cursor.moveToFirst()) {
                            val nameIdx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                            if (nameIdx >= 0) {
                                cursor.getString(nameIdx)?.takeIf { it.isNotBlank() }?.let {
                                    displayName = it
                                }
                            }
                            val sizeIdx = cursor.getColumnIndex(OpenableColumns.SIZE)
                            if (sizeIdx >= 0 && !cursor.isNull(sizeIdx)) {
                                reportedSize = cursor.getLong(sizeIdx)
                            }
                        }
                    }

                if (reportedSize > MAX_PDF_BYTES) {
                    return@withContext PdfReadResult.Error(PdfReadError.TOO_LARGE)
                }

                val bytes = resolver.openInputStream(uri)?.use { input ->
                    val buffer = ArrayList<ByteArray>()
                    var totalRead = 0L
                    val chunk = ByteArray(16 * 1024)
                    while (true) {
                        val read = input.read(chunk)
                        if (read == -1) break
                        totalRead += read
                        if (totalRead > MAX_PDF_BYTES) {
                            return@withContext PdfReadResult.Error(PdfReadError.TOO_LARGE)
                        }
                        buffer.add(chunk.copyOf(read))
                    }
                    val combined = ByteArray(totalRead.toInt())
                    var offset = 0
                    for (part in buffer) {
                        part.copyInto(combined, offset)
                        offset += part.size
                    }
                    combined
                } ?: return@withContext PdfReadResult.Error(PdfReadError.UNREADABLE)

                if (bytes.isEmpty()) {
                    return@withContext PdfReadResult.Error(PdfReadError.EMPTY)
                }

                PdfReadResult.Success(
                    SelectedPdf(
                        name = displayName,
                        sizeBytes = bytes.size.toLong(),
                        bytes = bytes,
                    )
                )
            } catch (_: Exception) {
                PdfReadResult.Error(PdfReadError.UNREADABLE)
            }
        }
}
