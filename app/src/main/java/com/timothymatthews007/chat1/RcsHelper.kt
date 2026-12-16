package com.timothymatthews007.chat1

import android.content.Context
import android.telecom.RcsConversation
import android.telecom.RcsConversationMessage
import android.telecom.RcsManager
import android.telecom.RcsMessageSendRequest
import android.util.Log
import java.util.concurrent.Executor

/**
 * Wraps the Android RcsManager (API 33+) so the rest of the app
 * doesn't have to deal with the platform API directly.
 *
 * Falls back gracefully when the device / carrier has no RCS support.
 */
object RcsHelper {

    private const val TAG = "RcsHelper"
    private val executor = Executor()

    fun isRcsSupported(context: Context): Boolean {
        return try {
            val manager = RcsManager.getInstance(context)
            val caps = manager.getSupportedCapabilities()
            Log.d(TAG, "RCS supported = ${caps.isRcsCapable}")
            caps.isRcsCapable
        } catch (e: Exception) {
            Log.w(TAG, "RcsManager not available", e)
            false
        }
    }

    /**
     * Fetch the RCS conversation for a phone number, if one exists.
     * Returns null when the address has no RCS conversation yet.
     */
    fun getConversation(context: Context, address: String): RcsConversation? {
        return try {
            val manager = RcsManager.getInstance(context)
            manager.getRcsConversations()
                .find { it.getAddress() == address }
        } catch (e: Exception) {
            Log.w(TAG, "getConversation failed", e)
            null
        }
    }

    /**
     * Send a text message through RCS.  Returns the platform
     * PendingResult so the caller can chain .get() / .whenComplete().
     */
    fun sendMessage(
        context: Context,
        address: String,
        body: String
    ): android.telecom.PendingResult<String>? {
        return try {
            val conversation = getConversation(context, address)
                ?: return null  // caller falls back to SMS

            val request = RcsMessageSendRequest.Builder()
                .setMessageBody(body)
                .build()

            conversation.sendMessage(request)
        } catch (e: Exception) {
            Log.e(TAG, "sendMessage failed, will fall back to SMS", e)
            null
        }
    }

    /**
     * Convert platform RcsConversationMessage objects into our
     * app-level [Message] model for the UI.
     */
    fun mapMessages(context: Context, address: String): List<Message> {
        val conversation = getConversation(context, address) ?: return emptyList()
        return try {
            conversation.getConversationMessages().map { msg ->
                Message(
                    id        = msg.getMessageId(),
                    body      = msg.getMessageBody() ?: "",
                    timestamp = msg.getTimestamp(),
                    isFromMe  = msg.getSenderNumber() == null,
                    deliveryState = when (msg.getDeliveryState()) {
                        RcsConversationMessage.DELIVERY_STATE_READ     -> "READ"
                        RcsConversationMessage.DELIVERY_STATE_DELIVERED -> "DELIVERED"
                        else -> "SENT"
                    }
                )
            }
        } catch (e: Exception) {
            Log.w(TAG, "mapMessages failed", e)
            emptyList()
        }
    }

    fun sendReadReceipt(context: Context, address: String) {
        try {
            getConversation(context, address)?.sendReadReceipt()
        } catch (e: Exception) {
            Log.w(TAG, "sendReadReceipt failed", e)
        }
    }

    fun sendTypingIndicator(context: Context, address: String, active: Boolean) {
        try {
            if (active) {
                getConversation(context, address)?.sendTypingIndicator()
            }
        } catch (e: Exception) {
            Log.w(TAG, "sendTypingIndicator failed", e)
        }
    }
}
