package com.timothymatthews007.chat1

import android.os.Parcelable
import kotlinx.parcelize.Parcelize

@Parcelize
data class Message(
    val id: String,
    val body: String,
    val timestamp: Long,
    val isFromMe: Boolean,
    val deliveryState: String = "SENT"   // SENT / DELIVERED / READ
) : Parcelable
