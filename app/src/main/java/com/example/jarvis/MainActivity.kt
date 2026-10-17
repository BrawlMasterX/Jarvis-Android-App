package com.example.jarvis

import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import android.view.View
import android.widget.*
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import java.io.File

class MainActivity : AppCompatActivity() {

    private lateinit var modelManager: ModelManager
    private lateinit var chatRecyclerView: RecyclerView
    private lateinit var chatAdapter: ChatAdapter
    private lateinit var chatEditText: EditText
    private lateinit var modelStatusText: TextView
    private lateinit var loadingOverlay: View
    private val chatHistory = mutableListOf<ChatMessage>()

    private val modelSelectionLauncher = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        if (result.resultCode == RESULT_OK && result.data != null) {
            val modelPath = result.data?.getStringExtra("SELECTED_MODEL_PATH")
            if (modelPath != null) {
                modelManager.switchModel(modelPath)
                updateModelStatus()
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContentView(R.layout.activity_main)
        
        val mainView = findViewById<View>(R.id.main)
        ViewCompat.setOnApplyWindowInsetsListener(mainView) { v, insets ->
            val systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom)
            insets
        }

        modelManager = ModelManager(this)
        chatRecyclerView = findViewById(R.id.chatRecyclerView)
        chatEditText = findViewById(R.id.chatEditText)
        modelStatusText = findViewById(R.id.modelStatusText)
        loadingOverlay = findViewById(R.id.loadingOverlay)
        
        val selectModelButton = findViewById<Button>(R.id.selectModelButton)
        val clearChatButton = findViewById<Button>(R.id.clearChatButton)
        val sendButton = findViewById<Button>(R.id.sendButton)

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

        selectModelButton.setOnClickListener {
            val intent = Intent(this, ModelLibraryActivity::class.java)
            modelSelectionLauncher.launch(intent)
        }

        clearChatButton.setOnClickListener {
            chatHistory.clear()
            chatAdapter.notifyDataSetChanged()
            chatRecyclerView.scrollToPosition(0)
        }

        sendButton.setOnClickListener {
            sendMessage()
        }
    }

    override fun onResume() {
        super.onResume()
        updateModelStatus()
    }

    private fun updateModelStatus() {
        val modelName = modelManager.getLocalModelName()
        if (modelName != null) {
            modelStatusText.text = "🤖 Aktives Modell: $modelName"
            modelStatusText.setTextColor(Color.parseColor("#1B5E20")) // Dark green
        } else {
            modelStatusText.text = "ℹ️ Kein Modell gewählt (Simulations-Modus)"
            modelStatusText.setTextColor(Color.parseColor("#E65100")) // Orange
        }
    }

    private fun sendMessage() {
        val text = chatEditText.text.toString().trim()
        if (text.isEmpty()) return

        // User Message
        chatHistory.add(ChatMessage(text = text, isUser = true, senderName = "Du"))
        chatAdapter.notifyItemInserted(chatHistory.size - 1)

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
                if (aiMessage.text.isEmpty()) {
                    aiMessage.text = "Fehler: ${e.message}"
                } else {
                    aiMessage.text += "\n[Fehler: ${e.message}]"
                }
                chatAdapter.notifyItemChanged(aiMessageIndex)
            }
        }
    }
}
