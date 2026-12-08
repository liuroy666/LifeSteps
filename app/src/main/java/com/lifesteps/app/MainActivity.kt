package com.lifesteps.app

import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.exifinterface.media.ExifInterface
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.DateFormat
import java.util.Date

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { LifeStepsApp() }
    }
}

private data class TimelineItem(
    val uri: Uri,
    val name: String,
    val timestamp: Long?,
    val location: String?,
    val kind: String,
)

@Composable
private fun LifeStepsApp() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val entries = remember { mutableStateListOf<TimelineItem>() }
    varStatusNote(entries)

    val photoPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.PickMultipleVisualMedia(maxItems = 100),
    ) { uris ->
        scope.launch {
            val parsed = withContext(Dispatchers.IO) { uris.mapNotNull { readItem(context, it, "Media") } }
            entries.addAll(parsed)
            entries.sortByDescending { it.timestamp ?: 0L }
        }
    }

    val documentPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenMultipleDocuments(),
    ) { uris ->
        scope.launch {
            val parsed = withContext(Dispatchers.IO) { uris.mapNotNull { readItem(context, it, "Document") } }
            entries.addAll(parsed)
            entries.sortByDescending { it.timestamp ?: 0L }
        }
    }

    val reportExporter = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("text/markdown"),
    ) { uri ->
        if (uri != null) {
            scope.launch(Dispatchers.IO) {
                runCatching {
                    context.contentResolver.openOutputStream(uri)?.bufferedWriter()?.use {
                        it.write(buildReport(entries.toList()))
                    }
                }
            }
        }
    }

    MaterialTheme {
        Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
            Column(
                modifier = Modifier.fillMaxSize().padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text("LifeSteps", style = MaterialTheme.typography.headlineMedium)
                Text(
                    "本地整理你授权选择的照片、视频和文件，生成可核查的活动时间线。原文件不会被修改。",
                    style = MaterialTheme.typography.bodyMedium,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(onClick = {
                        photoPicker.launch(ActivityResultContracts.PickVisualMedia.Request.Builder()
                            .setMediaType(ActivityResultContracts.PickVisualMedia.ImageAndVideo).build())
                    }) { Text("选择照片/视频") }
                    OutlinedButton(onClick = { documentPicker.launch(arrayOf("*/*")) }) {
                        Text("选择文件")
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = { reportExporter.launch("LifeSteps-年度回顾.md") },
                        enabled = entries.isNotEmpty(),
                    ) { Text("导出报告") }
                    OutlinedButton(onClick = { entries.clear() }, enabled = entries.isNotEmpty()) {
                        Text("清除本机索引")
                    }
                }
                Text("已整理 ${entries.size} 项 · 仅在本次运行中保存", style = MaterialTheme.typography.labelLarge)
                if (entries.isEmpty()) {
                    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)) {
                        Text(
                            "选择一些照片或文件开始。LifeSteps 不会扫描未授权内容，也不会读取微信私有聊天记录。",
                            modifier = Modifier.padding(16.dp),
                        )
                    }
                } else {
                    LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(entries, key = { it.uri.toString() }) { item ->
                            TimelineCard(item)
                        }
                    }
                }
            }
        }
    }
}

// Keeps an empty state hook so future iterations can surface scan/export errors in the UI.
@Composable
private fun varStatusNote(entries: List<TimelineItem>) = Unit

@Composable
private fun TimelineCard(item: TimelineItem) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(item.name, style = MaterialTheme.typography.titleMedium)
            Text(item.timestamp?.let { DateFormat.getDateTimeInstance().format(Date(it)) } ?: "日期未知")
            item.location?.let { Text("可用位置：$it", style = MaterialTheme.typography.bodySmall) }
            Text(item.kind, style = MaterialTheme.typography.labelSmall)
        }
    }
}

private fun readItem(context: android.content.Context, uri: Uri, kind: String): TimelineItem? {
    val resolver = context.contentResolver
    val cursor = resolver.query(uri, arrayOf(android.provider.OpenableColumns.DISPLAY_NAME), null, null, null)
    val name = cursor?.use { if (it.moveToFirst()) it.getString(0) else null } ?: uri.lastPathSegment ?: "未命名文件"
    var timestamp: Long? = null
    var location: String? = null

    if (kind == "Media") {
        runCatching {
            resolver.openInputStream(uri)?.use { stream ->
                val exif = ExifInterface(stream)
                timestamp = exif.getAttribute(ExifInterface.TAG_DATETIME_ORIGINAL)
                    ?.let { parseExifDate(it) }
                    ?: exif.getAttribute(ExifInterface.TAG_DATETIME)?.let { parseExifDate(it) }
                val coordinates = FloatArray(2)
                if (exif.getLatLong(coordinates)) {
                    location = "%.3f, %.3f（约略坐标）".format(coordinates[0], coordinates[1])
                }
            }
        }
    }
    if (timestamp == null) {
        timestamp = runCatching {
            resolver.query(uri, arrayOf(android.provider.DocumentsContract.Document.COLUMN_LAST_MODIFIED), null, null, null)
                ?.use { if (it.moveToFirst()) it.getLong(0).takeIf { value -> value > 0 } else null }
        }.getOrNull()
    }
    return TimelineItem(uri, name, timestamp, location, kind)
}

private fun parseExifDate(value: String): Long? = runCatching {
    java.text.SimpleDateFormat("yyyy:MM:dd HH:mm:ss", java.util.Locale.US).parse(value)?.time
}.getOrNull()

private fun buildReport(items: List<TimelineItem>): String = buildString {
    appendLine("# LifeSteps 年度回顾")
    appendLine()
    appendLine("生成时间：${DateFormat.getDateTimeInstance().format(Date())}")
    appendLine("整理项目数：${items.size}")
    appendLine()
    appendLine("> 本报告由用户选择的本地文件生成。时间和位置仅为元数据线索，不代表完整活动轨迹。")
    appendLine()
    items.sortedBy { it.timestamp ?: Long.MAX_VALUE }.forEach { item ->
        val date = item.timestamp?.let { DateFormat.getDateTimeInstance().format(Date(it)) } ?: "日期未知"
        appendLine("## $date")
        appendLine("- 来源：${item.kind} · ${item.name}")
        item.location?.let { appendLine("- 照片位置元数据：$it") }
        appendLine()
    }
}
