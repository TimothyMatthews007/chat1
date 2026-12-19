package com.timothymatthews007.chat1

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Bundle
import android.provider.ContactsContract
import android.text.InputType
import android.util.Log
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.recyclerview.widget.LinearLayoutManager
import com.timothymatthews007.chat1.databinding.ActivityMainBinding
import java.util.function.Consumer

class MainActivity : AppCompatActivity() {

    private lateinit var binding: ActivityMainBinding
    private lateinit var adapter: ConversationAdapter
    private var unsubscribe: (() -> Unit)? = null

    private var dialogAddressField: EditText? = null
    private var dialogNameField: EditText? = null

    private val requestReadContactsLauncher =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
            if (granted) {
                launchContactPicker()
            }
        }

    private val pickContactLauncher =
        registerForActivityResult(ActivityResultContracts.PickContact()) { contactUri: Uri? ->
            contactUri ?: return@registerForActivityResult
            populateContactFromUri(contactUri)
        }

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
        val btnPickContact = Button(this).apply {
            text = "Pick from Contacts"
            setOnClickListener {
                requestOrPickContact()
            }
        }

        dialogAddressField = etAddress
        dialogNameField = etName

        container.addView(btnPickContact)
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
            .setOnDismissListener {
                dialogAddressField = null
                dialogNameField = null
            }
            .show()
    }

    private fun requestOrPickContact() {
        val hasPermission = ContextCompat.checkSelfPermission(
            this,
            Manifest.permission.READ_CONTACTS
        ) == PackageManager.PERMISSION_GRANTED

        if (hasPermission) {
            launchContactPicker()
        } else {
            requestReadContactsLauncher.launch(Manifest.permission.READ_CONTACTS)
        }
    }

    private fun launchContactPicker() {
        pickContactLauncher.launch(null)
    }

    private fun populateContactFromUri(contactUri: Uri) {
        val idProjection = arrayOf(
            ContactsContract.Contacts._ID,
            ContactsContract.Contacts.DISPLAY_NAME,
            ContactsContract.Contacts.HAS_PHONE_NUMBER
        )

        contentResolver.query(contactUri, idProjection, null, null, null)?.use { cursor ->
            if (!cursor.moveToFirst()) return

            val idIndex = cursor.getColumnIndex(ContactsContract.Contacts._ID)
            val nameIndex = cursor.getColumnIndex(ContactsContract.Contacts.DISPLAY_NAME)
            val hasPhoneIndex = cursor.getColumnIndex(ContactsContract.Contacts.HAS_PHONE_NUMBER)

            val contactId = if (idIndex >= 0) cursor.getString(idIndex) else null
            val displayName = if (nameIndex >= 0) cursor.getString(nameIndex) else null
            val hasPhone = if (hasPhoneIndex >= 0) cursor.getInt(hasPhoneIndex) > 0 else false

            if (!displayName.isNullOrBlank()) {
                dialogNameField?.setText(displayName)
            }

            if (contactId != null && hasPhone) {
                contentResolver.query(
                    ContactsContract.CommonDataKinds.Phone.CONTENT_URI,
                    arrayOf(ContactsContract.CommonDataKinds.Phone.NUMBER),
                    "${ContactsContract.CommonDataKinds.Phone.CONTACT_ID} = ?",
                    arrayOf(contactId),
                    null
                )?.use { phoneCursor ->
                    if (phoneCursor.moveToFirst()) {
                        val numIndex = phoneCursor.getColumnIndex(ContactsContract.CommonDataKinds.Phone.NUMBER)
                        val number = if (numIndex >= 0) phoneCursor.getString(numIndex) else null
                        if (!number.isNullOrBlank()) {
                            dialogAddressField?.setText(number.trim())
                        }
                    }
                }
            }
        }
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
