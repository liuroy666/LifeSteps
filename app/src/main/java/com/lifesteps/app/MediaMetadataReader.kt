package com.lifesteps.app

import android.content.Context
import android.net.Uri
import androidx.exifinterface.media.ExifInterface
import java.text.SimpleDateFormat
import java.util.Locale

object MediaMetadataReader {
    fun read(context: Context, uri: Uri, kind: String): TimelineItem {
        val resolver = context.contentResolver
        val name = resolver.query(
            uri,
            arrayOf(android.provider.OpenableColumns.DISPLAY_NAME),
            null,
            null,
            null,
        )?.use { cursor ->
            if (cursor.moveToFirst()) cursor.getString(0) else null
        } ?: uri.lastPathSegment ?: "未命名文件"

        var timestamp: Long? = null
        var location: String? = null

        if (kind == "Media") {
            runCatching {
                resolver.openInputStream(uri)?.use { stream ->
                    val exif = ExifInterface(stream)
                    timestamp = exif.getAttribute(ExifInterface.TAG_DATETIME_ORIGINAL)
                        ?.let(::parseExifDate)
                        ?: exif.getAttribute(ExifInterface.TAG_DATETIME)?.let(::parseExifDate)

                    val coordinates = FloatArray(2)
                    if (exif.getLatLong(coordinates)) {
                        location = "%.3f, %.3f（约略坐标）".format(
                            Locale.US,
                            coordinates[0],
                            coordinates[1],
                        )
                    }
                }
            }
        }

        if (timestamp == null) {
            timestamp = runCatching {
                resolver.query(
                    uri,
                    arrayOf(android.provider.DocumentsContract.Document.COLUMN_LAST_MODIFIED),
                    null,
                    null,
                    null,
                )?.use { cursor ->
                    if (cursor.moveToFirst()) {
                        cursor.getLong(0).takeIf { it > 0 }
                    } else {
                        null
                    }
                }
            }.getOrNull()
        }

        return TimelineItem(
            uri = uri,
            name = name,
            timestamp = timestamp,
            location = location,
            kind = kind,
        )
    }

    private fun parseExifDate(value: String): Long? = runCatching {
        SimpleDateFormat("yyyy:MM:dd HH:mm:ss", Locale.US).parse(value)?.time
    }.getOrNull()
}
