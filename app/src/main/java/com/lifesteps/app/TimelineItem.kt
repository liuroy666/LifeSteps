package com.lifesteps.app

import android.net.Uri

data class TimelineItem(
    val uri: Uri,
    val name: String,
    val timestamp: Long?,
    val location: String?,
    val kind: String,
)
