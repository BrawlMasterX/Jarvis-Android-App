package com.example.jarvis

import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.EditText
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import kotlinx.coroutines.launch

class FileBasedAIActivity : AppCompatActivity() {
    
    private lateinit var modelManager: ModelManager
    private lateinit var chatRecyclerView: RecyclerView
    private lateinit var chatAdapter: ChatAdapter
    private lateinit var chatEditText: EditText
    private lateinit var modelStatusText: TextView
    private val chatHistory = mutableListOf<ChatMessage>()
    
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_file_based_ai)
        
        modelManager = ModelManager(this)
        chatRecyclerView = findViewById(R.id.chatRecyclerView)
        chatEditText = findViewById(R.id.chatEditText)
        modelStatusText = findViewById(R.id.modelStatusText)
        
        val selectModelButton = findViewById<Button>(R.id.selectModelButton)
        val clearChatButton = findViewById<Button>(R.id.clearChatButton)
        val sendButton = findViewById<Button>(R.id.sendButton)
        
        // Setup RecyclerView
        chatAdapter = ChatAdapter(chatHistory)
        chatRecyclerView.layoutManager = LinearLayoutManager(this)
        chatRecyclerView.adapter = chatAdapter
        
        // Restore model status display
        updateModelStatus()
        
        // File selection result
        val fileSelector = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
            if (result.resultCode == RESULT_OK && result.data != null) {
                val uri = result.data?.data
                uri?.let {
                    if (modelManager.validateModelFile(it)) {
                        lifecycleScope.launch {
                            val success = modelManager.saveModelUri(it)
                            if (success) {
                                updateModelStatus()
                                Toast.makeText(this@FileBasedAIActivity, "Modell erfolgreich geladen!", Toast.LENGTH_SHORT).show()
                            } else {
                                Toast.makeText(this@FileBasedAIActivity, "Modellname bereits vergeben!", Toast.LENGTH_LONG).show()
                            }
                        }
                    } else {
                        Toast.makeText(this, "Ungültiges Modellformat! Bitte eine .gguf Datei wählen.", Toast.LENGTH_LONG).show()
                    }
                }
            }
        }
        
        selectModelButton.setOnClickListener {
            val intent = Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
                type = "*/*"
                addCategory(Intent.CATEGORY_OPENABLE)
            }
            fileSelector.launch(intent)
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
