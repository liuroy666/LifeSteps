package com.lifesteps.app

import java.text.DateFormat
import java.util.Date

object ReportBuilder {
    fun build(items: List<TimelineItem>, generatedAt: Date = Date()): String = buildString {
        appendLine("# LifeSteps 年度回顾")
        appendLine()
        appendLine("生成时间：${DateFormat.getDateTimeInstance().format(generatedAt)}")
        appendLine("整理项目数：${items.size}")
        appendLine()
        appendLine(
            "> 本报告由用户选择的本地文件生成。时间和位置仅为元数据线索，不能代表完整活动轨迹。",
        )
        appendLine()

        items.sortedByDescending { it.timestamp ?: 0L }.forEach { item ->
            val date = item.timestamp
                ?.let { DateFormat.getDateTimeInstance().format(Date(it)) }
                ?: "日期未知"

            appendLine("## $date")
            appendLine("- 来源：${item.kind} · ${item.name}")
            item.location?.let { appendLine("- 照片位置元数据：$it") }
            appendLine()
        }
    }
}
