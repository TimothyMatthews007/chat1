package com.timothymatthews007.chat1

import android.telecom.RcsConversation
import android.telecom.RcsConversationMessage
import android.telecom.RcsService
import android.util.Log

/**
 * The platform calls into this service for RCS events.
 * The manifest declares it with the
 *   android.telecom.action.RCS_SERVICE
 * intent-filter so the framework knows we support RCS.
 */
class RcsManagerService : RcsService() {

    override fun onConversationUpdated(conversation: RcsConversation) {
        Log.d(TAG, "Conversation updated: ${conversation.getAddress()}")
        // Broadcast / notify UI that a conversation changed
        AppEventBus.post(Event.ConversationUpdated(conversation.getAddress()))
    }

    override fun onNewMessage(conversation: RcsConversation, message: RcsConversationMessage) {
        Log.d(TAG, "New message from ${conversation.getAddress()}: ${message.getMessageBody()}")
        AppEventBus.post(Event.NewMessage(
            address = conversation.getAddress(),
            body    = message.getMessageBody() ?: "",
            id      = message.getMessageId()
        ))
    }

    override fun onDeliveryStateChanged(conversation: RcsConversation, message: RcsConversationMessage) {
        Log.d(TAG, "Delivery state: ${message.getDeliveryState()}")
        AppEventBus.post(Event.DeliveryStateChanged(
            address = conversation.getAddress(),
            messageId = message.getMessageId(),
            state = message.getDeliveryState()
        ))
    }

    override fun onTypingStateChanged(conversation: RcsConversation, isTyping: Boolean) {
        Log.d(TAG, "Typing state: $isTyping from ${conversation.getAddress()}")
        AppEventBus.post(Event.TypingChanged(
            address = conversation.getAddress(),
            isTyping = isTyping
        ))
    }

    companion object {
        private const val TAG = "RcsManagerService"
    }
}
