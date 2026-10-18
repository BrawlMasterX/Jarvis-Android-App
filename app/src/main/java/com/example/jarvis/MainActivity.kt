package com.example.jarvis

import android.content.Intent
import android.os.Bundle
import android.view.View
import android.view.inputmethod.EditorInfo
import android.widget.*
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.ActionBarDrawerToggle
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.drawerlayout.widget.DrawerLayout
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.google.android.material.navigation.NavigationView
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

class MainActivity : AppCompatActivity() {

    private lateinit var modelManager: ModelManager
    private lateinit var sessionManager: SessionManager
    
    private lateinit var drawerLayout: DrawerLayout
    private lateinit var sessionRecyclerView: RecyclerView
    private lateinit var sessionAdapter: SessionAdapter
    
    private lateinit var chatRecyclerView: RecyclerView
    private lateinit var chatAdapter: ChatAdapter
    private lateinit var chatEditText: EditText
    private lateinit var modelStatusText: TextView
    private lateinit var loadingOverlay: View
    private lateinit var sendButton: ImageButton
    private lateinit var menuButton: ImageButton
    private lateinit var drawerNewChatButton: Button
    private lateinit var newChatButton: ImageButton
    
    private var activeSession: ChatSession? = null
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
        
        // Initialize Managers
        modelManager = ModelManager(this)
        sessionManager = SessionManager(this)

        // Initialize Views
        drawerLayout = findViewById(R.id.drawerLayout)
        sessionRecyclerView = findViewById(R.id.sessionRecyclerView)
        chatRecyclerView = findViewById(R.id.chatRecyclerView)
        chatEditText = findViewById(R.id.chatEditText)
        modelStatusText = findViewById(R.id.modelStatusText)
        loadingOverlay = findViewById(R.id.loadingOverlay)
        sendButton = findViewById(R.id.sendButton)
        menuButton = findViewById(R.id.menuButton)
        drawerNewChatButton = findViewById(R.id.drawerNewChatButton)
        newChatButton = findViewById(R.id.newChatButton)

        val mainView = findViewById<View>(R.id.main) ?: drawerLayout
        ViewCompat.setOnApplyWindowInsetsListener(mainView) { v, insets ->
            val systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            val ime = insets.getInsets(WindowInsetsCompat.Type.ime())
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, maxOf(systemBars.bottom, ime.bottom))
            insets
        }

        // Setup Drawer & Sidebar
        setupDrawer()

        // Model selection
        modelStatusText.setOnClickListener {
            val intent = Intent(this, ModelLibraryActivity::class.java)
            modelSelectionLauncher.launch(intent)
        }

        newChatButton.setOnClickListener {
            createNewChat()
            drawerLayout.closeDrawers()
        }


        // Setup Chat RecyclerView
        chatAdapter = ChatAdapter(chatHistory)
        chatRecyclerView.layoutManager = LinearLayoutManager(this).apply {
            stackFromEnd = true
        }
        chatRecyclerView.adapter = chatAdapter

        // Observe loading state
        lifecycleScope.launch {
            modelManager.isLoading.collectLatest { isLoading ->
                loadingOverlay.visibility = if (isLoading) View.VISIBLE else View.GONE
            }
        }

        updateModelStatus()
        loadInitialSession()

        sendButton.setOnClickListener {
            sendMessage()
        }

        chatEditText.setOnEditorActionListener { _, actionId, _ ->
            if (actionId == EditorInfo.IME_ACTION_SEND || actionId == EditorInfo.IME_ACTION_DONE) {
                sendMessage()
                true
            } else false
        }
    }

    private fun setupDrawer() {
        val toggle = ActionBarDrawerToggle(
            this,
            drawerLayout,
            R.string.app_name,
            R.string.app_name
        )
        drawerLayout.addDrawerListener(toggle)
        toggle.syncState()

        menuButton.setOnClickListener {
            if (drawerLayout.isDrawerOpen(androidx.core.view.GravityCompat.START)) {
                drawerLayout.closeDrawer(androidx.core.view.GravityCompat.START)
            } else {
                drawerLayout.openDrawer(androidx.core.view.GravityCompat.START)
            }
        }

        drawerLayout.addDrawerListener(object : DrawerLayout.DrawerListener {
            override fun onDrawerSlide(drawerView: View, slideOffset: Float) {}
            override fun onDrawerStateChanged(state: Int) {
                if (drawerLayout.isDrawerOpen(androidx.core.view.GravityCompat.START)) {
                    val imm = getSystemService(android.content.Context.INPUT_METHOD_SERVICE) as android.view.inputmethod.InputMethodManager
                    imm.hideSoftInputFromWindow(window.decorView.windowToken, 0)
                }
            }
            override fun onDrawerOpened(drawerView: View) {}
            override fun onDrawerClosed(drawerView: View) {}
        })

        drawerNewChatButton.setOnClickListener {
            createNewChat()
            drawerLayout.closeDrawers()
        }


        // Setup Session List in Sidebar
        sessionAdapter = SessionAdapter(
            sessionManager.getSessions(),
            onSessionClick = { session ->
                loadSession(session)
                drawerLayout.closeDrawers()
            },
            onDeleteClick = { session ->
                showDeleteConfirmationDialog(session)
            }
        )
        sessionRecyclerView.layoutManager = LinearLayoutManager(this)
        sessionRecyclerView.adapter = sessionAdapter
        refreshSessionList()
    }

    private fun showDeleteConfirmationDialog(session: ChatSession) {
        androidx.appcompat.app.AlertDialog.Builder(this)
            .setTitle("Chat löschen")
            .setMessage("Möchtest du diesen Chat wirklich löschen? Diese Aktion kann nicht rückgängig gemacht werden.")
            .setPositiveButton("Löschen") { _, _ ->
                sessionManager.deleteSession(session.id)
                refreshSessionList()
                if (activeSession?.id == session.id) {
                    createNewChat()
                }
            }
            .setNegativeButton("Abbrechen", null)
            .show()
    }

    private fun refreshSessionList() {
        sessionAdapter.updateSessions(sessionManager.getSessions())
    }

    private fun loadInitialSession() {
        createNewChat()
    }

    private fun createNewChat() {
        activeSession = ChatSession(title = "Neuer Chat")
        chatHistory.clear()
        chatAdapter.notifyDataSetChanged()
        chatEditText.text.clear()
    }

    private fun loadSession(session: ChatSession) {
        activeSession = session
        chatHistory.clear()
        chatHistory.addAll(session.messages)
        chatAdapter.notifyDataSetChanged()
        if (chatHistory.isNotEmpty()) {
            chatRecyclerView.scrollToPosition(chatHistory.size - 1)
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

        val session = activeSession ?: return

        // User Message
        val userMsg = ChatMessage(text = text, isUser = true, senderName = "Du")
        chatHistory.add(userMsg)
        session.messages.add(userMsg)
        chatAdapter.notifyItemInserted(chatHistory.size - 1)
        chatRecyclerView.scrollToPosition(chatHistory.size - 1)

        chatEditText.text.clear()

        // Auto-title logic: if it's the first message
        if (session.title == "Neuer Chat" || session.title == "Chat") {
            session.title = text.take(25) + (if (text.length > 25) "..." else "")
        }
        session.lastUpdated = System.currentTimeMillis()
        sessionManager.updateSession(session)
        refreshSessionList()

        val activeModelName = modelManager.getLocalModelName() ?: "Simulations-KI"

        // Initial AI Message entry for streaming
        val aiMessageIndex = chatHistory.size
        val aiMessage = ChatMessage(text = "", isUser = false, senderName = "KI ($activeModelName)")
        chatHistory.add(aiMessage)
        session.messages.add(aiMessage)
        chatAdapter.notifyItemInserted(aiMessageIndex)
        chatRecyclerView.scrollToPosition(aiMessageIndex)

        // Stream response token by token live into UI
        lifecycleScope.launch {
            try {
                modelManager.chatStream(chatHistory).collect { token ->
                    aiMessage.text += token
                    chatAdapter.notifyItemChanged(aiMessageIndex)
                    chatRecyclerView.scrollToPosition(aiMessageIndex)
                }
                // Save session after stream completes
                session.lastUpdated = System.currentTimeMillis()
                sessionManager.updateSession(session)
                refreshSessionList()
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
