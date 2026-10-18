package com.example.jarvis

import android.content.Intent
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.ImageView
import android.widget.TextView
import android.widget.Toast
import com.google.android.material.floatingactionbutton.FloatingActionButton
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import kotlinx.coroutines.launch
import java.io.File

class ModelLibraryActivity : AppCompatActivity() {

    private lateinit var modelManager: ModelManager
    private lateinit var recyclerView: RecyclerView
    private lateinit var adapter: ModelLibraryAdapter
    private val modelPaths = mutableListOf<String>()

    enum class Mode { SELECT, MANAGE }
    private var currentMode = Mode.SELECT

    private val fileSelector = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        if (result.resultCode == RESULT_OK && result.data != null) {
            val uri = result.data?.data
            uri?.let {
                if (modelManager.validateModelFile(it)) {
                    lifecycleScope.launch {
                        val success = modelManager.saveModelUri(it)
                        if (success) {
                            refreshList()
                            Toast.makeText(this@ModelLibraryActivity, "Modell geladen!", Toast.LENGTH_SHORT).show()
                        } else {
                            Toast.makeText(this@ModelLibraryActivity, "Modellname bereits vergeben!", Toast.LENGTH_LONG).show()
                        }
                    }
                }
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContentView(R.layout.activity_model_library)

        val mainView = findViewById<View>(R.id.main)
        ViewCompat.setOnApplyWindowInsetsListener(mainView) { v, insets ->
            val systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            v.setPadding(
                systemBars.left,
                systemBars.top,
                systemBars.right,
                systemBars.bottom
            )
            insets
        }

        modelManager = ModelManager(this)
        recyclerView = findViewById(R.id.modelRecyclerView)
        val addButton = findViewById<FloatingActionButton>(R.id.addButton)

        recyclerView.layoutManager = LinearLayoutManager(this)


        addButton.setOnClickListener {
            val intent = Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
                type = "*/*"
                addCategory(Intent.CATEGORY_OPENABLE)
            }
            fileSelector.launch(intent)
        }

        refreshList()
    }

    private fun refreshList() {
        modelPaths.clear()
        modelPaths.addAll(modelManager.getSavedModelPaths())
        adapter = ModelLibraryAdapter(modelPaths) { path ->
            showDeleteConfirmation(path)
        }
        recyclerView.adapter = adapter
    }

    private fun showDeleteConfirmation(path: String) {
        AlertDialog.Builder(this)
            .setTitle("Modell löschen")
            .setMessage("Möchtest du das Modell wirklich unwiderruflich löschen?")
            .setPositiveButton("Löschen") { _, _ ->
                modelManager.removeModel(path)
                refreshList()
                Toast.makeText(this, "Gelöscht", Toast.LENGTH_SHORT).show()
            }
            .setNegativeButton("Abbrechen", null)
            .show()
    }

    inner class ModelLibraryAdapter(
        private val paths: List<String>,
        private val onActionClick: (String) -> Unit
    ) : RecyclerView.Adapter<ModelLibraryAdapter.ViewHolder>() {

        inner class ViewHolder(view: View) : RecyclerView.ViewHolder(view) {
            val nameText: TextView = view.findViewById(R.id.modelNameText)
            val deleteBtn: ImageView = view.findViewById(R.id.deleteButton)
        }

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder {
            val view = LayoutInflater.from(parent.context)
                .inflate(R.layout.item_model_library, parent, false)
            return ViewHolder(view)
        }

        override fun onBindViewHolder(holder: ViewHolder, position: Int) {
            val isSimulation = position == 0
            val path = if (isSimulation) "" else paths[position - 1]
            val file = if (isSimulation) File("") else File(path)
            
            if (isSimulation) {
                holder.nameText.text = "Simulation (Prototyp)"
                holder.deleteBtn.visibility = View.GONE
            } else {
                holder.nameText.text = file.name.substringBeforeLast(".")
                holder.deleteBtn.visibility = View.VISIBLE
                holder.deleteBtn.setOnClickListener { onActionClick(path) }
            }

            holder.itemView.setOnClickListener {
                val resultIntent = Intent().apply {
                    if (isSimulation) {
                        putExtra("SELECT_SIMULATION", true)
                    } else {
                        putExtra("SELECTED_MODEL_PATH", path)
                    }
                }
                setResult(RESULT_OK, resultIntent)
                finish()
            }
        }

        override fun getItemCount() = paths.size + 1

    }
}
