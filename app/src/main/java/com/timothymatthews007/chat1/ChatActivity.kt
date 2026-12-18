package com.timothymatthews007.chat1

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.telephony.SmsManager
import android.text.Editable
import android.text.TextWatcher
import android.util.Log
import android.view.View
import android.view.inputmethod.InputMethodManager
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.recyclerview.widget.LinearLayoutManager
import com.timothymatthews007.chat1.databinding.ActivityChatBinding
import java.util.function.Consumer

class ChatActivity : AppCompatActivity() {

    private lateinit var binding: ActivityChatBinding
    private lateinit var messageAdapter: MessageAdapter
    private lateinit var address: String
    private var name: String? = null
    private var rcsAvailable: Boolean = false
    private var pendingSmsBody: String? = null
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
            binding.tvRcsBadge.visibility = View.VISIBLE
        }

        // ── RecyclerView ──
        messageAdapter = MessageAdapter(address)
        val lm = LinearLayoutManager(this).apply { stackFromEnd = true }
        binding.recyclerMessages.layoutManager = lm
        binding.recyclerMessages.adapter = messageAdapter

        // ── Typing indicator (disabled for SMS-only fallback) ──
        binding.etMessage.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, st: Int, c: Int, a: Int) {}
            override fun onTextChanged(s: CharSequence?, st: Int, b: Int, c: Int) {}
            override fun afterTextChanged(s: Editable?) {}
        })

        // ── Send button ──
        binding.btnSend.setOnClickListener { sendCurrentMessage() }

        // ── Load existing messages ──
        loadMessages()
    }

    private fun sendCurrentMessage() {
        val body = binding.etMessage.text.toString().trim()
        if (body.isEmpty() || address.isBlank()) return

        binding.etMessage.setText("")
        hideKeyboard()

        if (!hasSmsPermission()) {
            pendingSmsBody = body
            requestPermissions(arrayOf(Manifest.permission.SEND_SMS), REQUEST_SEND_SMS)
            return
        }

        dispatchSms(body)
    }

    private fun dispatchSms(body: String) {
        val sentViaHelper = RcsHelper.sendSms(this, address, body)
        if (!sentViaHelper) {
            try {
                val smsManager: SmsManager = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    getSystemService(SmsManager::class.java)
                } else {
                    @Suppress("DEPRECATION")
                    SmsManager.getDefault()
                }
                val parts = smsManager.divideMessage(body)
                if (parts.size > 1) {
                    smsManager.sendMultipartTextMessage(address, null, parts, null, null)
                } else {
                    smsManager.sendTextMessage(address, null, body, null, null)
                }
            } catch (e: Exception) {
                Log.e(TAG, "SMS send failed", e)
            }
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

    private fun hasSmsPermission(): Boolean {
        return ContextCompat.checkSelfPermission(
            this,
            Manifest.permission.SEND_SMS
        ) == PackageManager.PERMISSION_GRANTED
    }

    override fun onRequestPermissionsResult(
        requestCode: Int,
        permissions: Array<out String>,
        grantResults: IntArray
    ) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode == REQUEST_SEND_SMS) {
            val body = pendingSmsBody
            pendingSmsBody = null
            if (grantResults.isNotEmpty() && grantResults[0] == PackageManager.PERMISSION_GRANTED && !body.isNullOrBlank()) {
                dispatchSms(body)
            }
        }
    }

    private fun loadMessages() {
        // Replace with your local SMS/Room loader if you want history populated on open.
        scrollToBottom()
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
                                2 -> "READ"
                                1 -> "DELIVERED"
                                else -> "SENT"
                            }
                            messageAdapter.updateDelivery(event.messageId, state)
                        }
                    }
                    is AppEventBus.Event.TypingChanged -> {
                        if (event.address == address) {
                            binding.tvTyping.visibility = if (event.isTyping) View.VISIBLE else View.GONE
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
        private const val REQUEST_SEND_SMS = 1001
        private const val TAG = "ChatActivity"
    }
}
