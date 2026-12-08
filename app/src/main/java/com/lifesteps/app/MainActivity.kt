package com.lifesteps.app

import android.os.Bundle
import android.net.Uri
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

@Composable
private fun LifeStepsApp() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val entries = remember { mutableStateListOf<TimelineItem>() }

    val photoPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.PickMultipleVisualMedia(AppDefaults.MAX_SELECTED_ITEMS),
    ) { uris ->
        scope.launch {
            val parsed = withContext(Dispatchers.IO) {
                uris.map { uri -> MediaMetadataReader.read(context, uri, "Media") }
            }
            entries.addAll(parsed)
            entries.sortByDescending { it.timestamp ?: 0L }
        }
    }

    val documentPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenMultipleDocuments(),
    ) { uris ->
        scope.launch {
            val parsed = withContext(Dispatchers.IO) {
                uris.map { uri -> MediaMetadataReader.read(context, uri, "Document") }
            }
            entries.addAll(parsed)
            entries.sortByDescending { it.timestamp ?: 0L }
        }
    }

    val reportExporter = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument(AppDefaults.REPORT_MIME_TYPE),
    ) { uri: Uri? ->
        if (uri != null) {
            scope.launch(Dispatchers.IO) {
                runCatching {
                    context.contentResolver.openOutputStream(uri)?.bufferedWriter()?.use { writer ->
                        writer.write(ReportBuilder.build(entries.toList()))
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
                        photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageAndVideo))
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
                Text(
                    "已整理 ${entries.size} 项 · 仅在本次运行中保存",
                    style = MaterialTheme.typography.labelLarge,
                )
                if (entries.isEmpty()) {
                    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)) {
                        Text(
                            "选择一些照片或文件开始。LifeSteps 不会扫描未授权内容，也不会读取微信私有聊天记录。",
                            modifier = Modifier.padding(16.dp),
                        )
                    }
                } else {
                    LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(entries, key = { it.uri.toString() }) { item -> TimelineCard(item) }
                    }
                }
            }
        }
    }
}

@Composable
private fun TimelineCard(item: TimelineItem) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text(item.name, style = MaterialTheme.typography.titleMedium)
            Text(
                item.timestamp?.let { DateFormat.getDateTimeInstance().format(Date(it)) }
                    ?: "日期未知",
            )
            item.location?.let { location ->
                Text("可用位置：$location", style = MaterialTheme.typography.bodySmall)
            }
            Text(item.kind, style = MaterialTheme.typography.labelSmall)
        }
    }
}
