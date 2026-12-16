package com.timothymatthews007.chat1

import android.util.Log
import java.util.concurrent.ConcurrentLinkedQueue
import java.util.function.Consumer

/**
 * Minimal synchronous event bus so the RcsService (a Service)
 * can notify Activity / Fragment observers without a lifecycle
 * dependency.  Swap for LiveData / Flow if you prefer.
 */
object AppEventBus {

    sealed class Event {
        data class NewMessage(val address: String, val body: String, val id: String) : Event()
        data class ConversationUpdated(val address: String) : Event()
        data class DeliveryStateChanged(val address: String, val messageId: String, val state: Int) : Event()
        data class TypingChanged(val address: String, val isTyping: Boolean) : Event()
    }

    private val listeners = ConcurrentLinkedQueue<Consumer<Event>>()

    fun post(event: Event) {
        Log.d("AppEventBus", "post: $event")
        val snapshot = listeners.toList()
        for (l in snapshot) l.accept(event)
    }

    fun subscribe(consumer: Consumer<Event>): () -> Unit {
        listeners.add(consumer)
        return { listeners.remove(consumer) }
    }
}
