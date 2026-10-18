package com.example.jarvis

import android.content.Intent
import android.os.Bundle
import android.view.View
import android.view.inputmethod.EditorInfo
import android.widget.*
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

class MainActivity : AppCompatActivity() {

    private lateinit var modelManager: ModelManager
    private lateinit var chatRecyclerView: RecyclerView
    private lateinit var chatAdapter: ChatAdapter
    private lateinit var chatEditText: EditText
    private lateinit var modelStatusText: TextView
    private lateinit var loadingOverlay: View
    private lateinit var sendButton: ImageButton
    private val chatHistory = mutableListOf<ChatMessage>()

    private val modelSelectionLauncher = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        if (result.resultCode == RESULT_OK && result.data != null) {
            val modelPath = result.data?.getStringExtra("SELECTED_MODEL_PATH")
            val selectSimulation = result.data?.getBooleanExtra("SELECT_SIMULATION", false) ?: false
            
            if (selectSimulation) {
                modelManager.switchToSimulation()
            } else if (modelPath != null) {
                modelManager.switchModel(modelPath)
            }
            updateModelStatus()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContentView(R.layout.activity_main)
        
        val mainView = findViewById<View>(R.id.main)
        ViewCompat.setOnApplyWindowInsetsListener(mainView) { v, insets ->
            val systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            val ime = insets.getInsets(WindowInsetsCompat.Type.ime())
            
            v.setPadding(
                systemBars.left,
                systemBars.top,
                systemBars.right,
                maxOf(systemBars.bottom, ime.bottom)
            )
            insets
        }

        modelManager = ModelManager(this)
        chatRecyclerView = findViewById(R.id.chatRecyclerView)
        chatEditText = findViewById(R.id.chatEditText)
        modelStatusText = findViewById(R.id.modelStatusText)
        loadingOverlay = findViewById(R.id.loadingOverlay)
        
        val clearChatButton = findViewById<Button>(R.id.clearChatButton)
        sendButton = findViewById<ImageButton>(R.id.sendButton)

        // Model selection via status text click
        modelStatusText.setOnClickListener {
            val intent = Intent(this, ModelLibraryActivity::class.java)
            modelSelectionLauncher.launch(intent)
        }

        // Setup RecyclerView
        chatAdapter = ChatAdapter(chatHistory)
        chatRecyclerView.layoutManager = LinearLayoutManager(this)
        chatRecyclerView.adapter = chatAdapter

        // Observe loading state
        lifecycleScope.launch {
            modelManager.isLoading.collectLatest { isLoading ->
                loadingOverlay.visibility = if (isLoading) View.VISIBLE else View.GONE
            }
        }

        // Restore model status display
        updateModelStatus()

        clearChatButton.setOnClickListener {
            chatHistory.clear()
            chatAdapter.notifyDataSetChanged()
            chatRecyclerView.scrollToPosition(0)
        }

        sendButton.setOnClickListener {
            sendMessage()
        }

        // Handle Enter key for sending message
        chatEditText.setOnEditorActionListener { _, actionId, _ ->
            if (actionId == EditorInfo.IME_ACTION_SEND ||
                actionId == EditorInfo.IME_ACTION_DONE) {
                sendMessage()
                true
            } else {
                false
            }
        }
    }

    override fun onResume() {
        super.onResume()
        updateModelStatus()
    }

    private fun updateModelStatus() {
        val modelName = modelManager.getLocalModelName()
        val statusColor = ContextCompat.getColor(this, R.color.jarvis_primary)
        
        if (modelName != null) {
            modelStatusText.text = getString(R.string.model_status_active, modelName)
            modelStatusText.setTextColor(statusColor)
        } else {
            modelStatusText.text = getString(R.string.model_status_none)
            modelStatusText.setTextColor(statusColor)
        }
    }

    private fun sendMessage() {
        val text = chatEditText.text.toString().trim()
        if (text.isEmpty()) return

        // User Message
        chatHistory.add(ChatMessage(text = text, isUser = true, senderName = "Du"))
        chatAdapter.notifyItemInserted(chatHistory.size - 1)
        chatRecyclerView.scrollToPosition(chatHistory.size - 1)

        chatEditText.text.clear()

        val activeModelName = modelManager.getLocalModelName() ?: "Simulations-KI"

        // Initial AI Message entry for streaming
        val aiMessageIndex = chatHistory.size
        val aiMessage = ChatMessage(text = "", isUser = false, senderName = "KI ($activeModelName)")
        chatHistory.add(aiMessage)
        chatAdapter.notifyItemInserted(aiMessageIndex)
        chatRecyclerView.scrollToPosition(aiMessageIndex)

        // Stream response token by token live into UI
        lifecycleScope.launch {
            try {
                modelManager.chatStream(text).collect { token ->
                    aiMessage.text += token
                    chatAdapter.notifyItemChanged(aiMessageIndex)
                    chatRecyclerView.scrollToPosition(aiMessageIndex)
                }
            } catch (e: Exception) {
                val errorText = getString(R.string.error_message, e.message ?: "Unknown error")
                if (aiMessage.text.isEmpty()) {
                    aiMessage.text = errorText
                } else {
                    aiMessage.text += "\n[$errorText]"
                }
                chatAdapter.notifyItemChanged(aiMessageIndex)
            }
        }
    }

    override fun onKeyUp(keyCode: Int, event: android.view.KeyEvent?): Boolean {
        if (keyCode == android.view.KeyEvent.KEYCODE_ENTER && event?.action == android.view.KeyEvent.ACTION_DOWN) {
            sendMessage()
            return true
        }
        return super.onKeyUp(keyCode, event)
    }
}
