package com.timothymatthews007.chat1

import android.content.Intent
import android.os.Bundle
import android.text.InputType
import android.util.Log
import android.widget.EditText
import android.widget.LinearLayout
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.recyclerview.widget.LinearLayoutManager
import com.timothymatthews007.chat1.databinding.ActivityMainBinding
import java.util.function.Consumer

class MainActivity : AppCompatActivity() {

    private lateinit var binding: ActivityMainBinding
    private lateinit var adapter: ConversationAdapter
    private var unsubscribe: (() -> Unit)? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)

        adapter = ConversationAdapter { conv ->
            val i = Intent(this, ChatActivity::class.java)
            i.putExtra(ChatActivity.EXTRA_ADDRESS, conv.address)
            i.putExtra(ChatActivity.EXTRA_NAME, conv.name)
            i.putExtra(ChatActivity.EXTRA_RCS, conv.isRcs)
            startActivity(i)
        }
        binding.recyclerConversations.layoutManager = LinearLayoutManager(this)
        binding.recyclerConversations.adapter = adapter

        binding.fabNewChat.setOnClickListener {
            showNewConversationDialog()
        }
    }

    private fun showNewConversationDialog() {
        val density = resources.displayMetrics.density
        val padH = (20 * density).toInt()
        val padV = (12 * density).toInt()

        val container = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(padH, padV, padH, 0)
        }

        val etAddress = EditText(this).apply {
            hint = "Phone number"
            inputType = InputType.TYPE_CLASS_PHONE
        }
        val etName = EditText(this).apply {
            hint = "Contact name (optional)"
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_CAP_WORDS
        }

        container.addView(etAddress)
        container.addView(etName)

        AlertDialog.Builder(this)
            .setTitle(R.string.new_chat)
            .setView(container)
            .setPositiveButton("Start") { _, _ ->
                val address = etAddress.text.toString().trim()
                if (address.isNotEmpty()) {
                    val name = etName.text.toString().trim().ifEmpty { null }
                    val intent = Intent(this, ChatActivity::class.java).apply {
                        putExtra(ChatActivity.EXTRA_ADDRESS, address)
                        putExtra(ChatActivity.EXTRA_NAME, name)
                        putExtra(ChatActivity.EXTRA_RCS, RcsHelper.isRcsSupported(this@MainActivity))
                    }
                    startActivity(intent)
                }
            }
            .setNegativeButton(android.R.string.cancel, null)
            .show()
    }

    override fun onResume() {
        super.onResume()
        loadConversations()

        // Subscribe to service events so the list updates live
        unsubscribe = AppEventBus.subscribe(Consumer { event ->
            if (event is AppEventBus.Event.ConversationUpdated || event is AppEventBus.Event.NewMessage) {
                runOnUiThread { loadConversations() }
            }
        })
    }

    override fun onPause() {
        super.onPause()
        unsubscribe?.invoke()
        unsubscribe = null
    }

    private fun loadConversations() {
        val isRcs = RcsHelper.isRcsSupported(this)
        Log.d("MainActivity", "RCS supported: $isRcs")

        // In a full app you'd query the system's conversation store
        // or keep a local room database. For this skeleton we
        // seed a single demo conversation so the UI is visible.
        val demo = listOf(
            Conversation(
                address = "+15551234567",
                name = "Timothy",
                lastMessage = "Hey! RCS working?",
                lastTimestamp = System.currentTimeMillis(),
                isRcs = isRcs
            )
        )
        adapter.submit(demo)
    }
}
