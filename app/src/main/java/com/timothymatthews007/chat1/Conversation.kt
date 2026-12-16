package com.timothymatthews007.chat1

import android.os.Parcelable
import kotlinx.parcelize.Parcelize

@Parcelize
data class Conversation(
    val address: String,
    val name: String?,
    val lastMessage: String,
    val lastTimestamp: Long,
    val isRcs: Boolean
) : Parcelable
