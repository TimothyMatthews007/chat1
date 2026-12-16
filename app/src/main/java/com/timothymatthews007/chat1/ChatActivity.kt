package com.timothymatthews007.chat1

import android.content.Context
import android.os.Bundle
import android.telecom.RcsManager
import android.telecom.RcsManagerCapabilities
import android.telephony.SmsManager
import android.text.Editable
import android.text.TextWatcher
import android.util.Log
import android.view.inputmethod.InputMethodManager
import androidx.appcompat.app.AppCompatActivity
import androidx.recyclerview.widget.LinearLayoutManager
import com.timothymatthews007.chat1.databinding.ActivityChatBinding
import java.util.function.Consumer

class ChatActivity : AppCompatActivity() {

    private lateinit var binding: ActivityChatBinding
    private lateinit var messageAdapter: MessageAdapter
    private lateinit var address: String
    private var name: String? = null
    private var rcsAvailable: Boolean = false
    private var unsubscribe: (() -> Unit)? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityChatBinding.inflate(layoutInflater)
        setContentView(binding.root)

        address = intent.getStringExtra(EXTRA_ADDRESS) ?: ""
        name = intent.getStringExtra(EXTRA_NAME)
        rcsAvailable = RcsHelper.isRcsSupported(this)

        supportActionBar?.title = name ?: address
        if (rcsAvailable) {
            binding.tvRcsBadge.visibility = android.view.View.VISIBLE
        }

        // ── RecyclerView ──
        messageAdapter = MessageAdapter(address)
        val lm = LinearLayoutManager(this).apply {
            stackFromEnd = true
        }
        binding.recyclerMessages.layoutManager = lm
        binding.recyclerMessages.adapter = messageAdapter

        // ── Typing indicator → RCS ──
        binding.etMessage.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, st: Int, c: Int, a: Int) {}
            override fun onTextChanged(s: CharSequence?, st: Int, b: Int, c: Int) {
                if (rcsAvailable && s?.isNotEmpty() == true) {
                    RcsHelper.sendTypingIndicator(this@ChatActivity, address, true)
                }
            }
            override fun afterTextChanged(s: Editable?) {
                if (rcsAvailable && s.isNullOrEmpty()) {
                    RcsHelper.sendTypingIndicator(this@ChatActivity, address, false)
                }
            }
        })

        // ── Send button ──
        binding.btnSend.setOnClickListener { sendCurrentMessage() }

        // ── Load existing messages ──
        loadMessages()
    }

    private fun sendCurrentMessage() {
        val body = binding.etMessage.text.toString().trim()
        if (body.isEmpty()) return

        binding.etMessage.setText("")
        hideKeyboard()

        // Try RCS first, fall back to SMS
        val pending = RcsHelper.sendMessage(this, address, body)
        if (pending != null) {
            pending.whenComplete { messageId, throwable ->
                runOnUiThread {
                    if (throwable == null) {
                        val msg = Message(
                            id = messageId,
                            body = body,
                            timestamp = System.currentTimeMillis(),
                            isFromMe = true,
                            deliveryState = "SENT"
                        )
                        messageAdapter.append(msg)
                        scrollToBottom()
                    } else {
                        Log.w(TAG, "RCS send failed, falling back to SMS", throwable)
                        sendSmsFallback(body)
                    }
                }
            }
        } else {
            sendSmsFallback(body)
        }
    }

    private fun sendSmsFallback(body: String) {
        try {
            val sms = SmsManager.getDefault()
            sms.sendTextMessage(address, null, body, null, null)
        } catch (e: Exception) {
            Log.e(TAG, "SMS send failed", e)
        }
        val msg = Message(
            id = "sms_${System.currentTimeMillis()}",
            body = body,
            timestamp = System.currentTimeMillis(),
            isFromMe = true,
            deliveryState = "SENT"
        )
        messageAdapter.append(msg)
        scrollToBottom()
    }

    private fun loadMessages() {
        val msgs = RcsHelper.mapMessages(this, address)
        if (msgs.isNotEmpty()) {
            messageAdapter.submit(msgs)
            scrollToBottom()
            if (rcsAvailable) {
                RcsHelper.sendReadReceipt(this, address)
            }
        }
    }

    private fun scrollToBottom() {
        val count = messageAdapter.itemCount
        if (count > 0) {
            binding.recyclerMessages.scrollToPosition(count - 1)
        }
    }

    // ── Live event subscription ──
    override fun onResume() {
        super.onResume()
        unsubscribe = AppEventBus.subscribe(Consumer { event ->
            runOnUiThread {
                when (event) {
                    is AppEventBus.Event.NewMessage -> {
                        if (event.address == address) {
                            val msg = Message(
                                id = event.id,
                                body = event.body,
                                timestamp = System.currentTimeMillis(),
                                isFromMe = false
                            )
                            messageAdapter.append(msg)
                            scrollToBottom()
                        }
                    }
                    is AppEventBus.Event.DeliveryStateChanged -> {
                        if (event.address == address) {
                            val state = when (event.state) {
                                android.telecom.RcsConversationMessage.DELIVERY_STATE_READ     -> "READ"
                                android.telecom.RcsConversationMessage.DELIVERY_STATE_DELIVERED -> "DELIVERED"
                                else -> "SENT"
                            }
                            messageAdapter.updateDelivery(event.messageId, state)
                        }
                    }
                    is AppEventBus.Event.TypingChanged -> {
                        if (event.address == address) {
                            binding.tvTyping.visibility =
                                if (event.isTyping) android.view.View.VISIBLE
                                else android.view.View.GONE
                            binding.tvTyping.text = "typing…"
                        }
                    }
                    is AppEventBus.Event.ConversationUpdated -> { /* handled in Main */ }
                }
            }
        })
    }

    override fun onPause() {
        super.onPause()
        unsubscribe?.invoke()
        unsubscribe = null
    }

    private fun hideKeyboard() {
        val imm = getSystemService(Context.INPUT_METHOD_SERVICE) as InputMethodManager
        imm.hideSoftInputFromWindow(binding.etMessage.windowToken, 0)
    }

    companion object {
        const val EXTRA_ADDRESS = "extra_address"
        const val EXTRA_NAME = "extra_name"
        const val EXTRA_RCS = "extra_rcs"
        private const val TAG = "ChatActivity"
    }
}
