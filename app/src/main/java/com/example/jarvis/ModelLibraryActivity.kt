package com.example.jarvis

import android.content.Intent
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.lifecycle.lifecycleScope
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject
import com.example.jarvis.ui.theme.JarvisTheme
import kotlinx.coroutines.launch
import java.io.File

@AndroidEntryPoint
class ModelLibraryActivity : ComponentActivity() {

    @Inject
    lateinit var modelManager: ModelManager
    private val modelPathsState = mutableStateListOf<String>()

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
        refreshList()

        setContent {
            JarvisTheme {
                ModelLibraryScreen(
                    modelPaths = modelPathsState,
                    onAddClick = {
                        val intent = Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
                            type = "*/*"
                            addCategory(Intent.CATEGORY_OPENABLE)
                        }
                        fileSelector.launch(intent)
                    },
                    onDeleteModel = { path ->
                        modelManager.removeModel(path)
                        refreshList()
                        Toast.makeText(this@ModelLibraryActivity, "Gelöscht", Toast.LENGTH_SHORT).show()
                    },
                    onSelectModel = { path ->
                        val resultIntent = Intent().apply {
                            if (path == null) {
                                putExtra("SELECT_SIMULATION", true)
                            } else {
                                putExtra("SELECTED_MODEL_PATH", path)
                            }
                        }
                        setResult(RESULT_OK, resultIntent)
                        finish()
                    }
                )
            }
        }
    }

    private fun refreshList() {
        modelPathsState.clear()
        modelPathsState.addAll(modelManager.getSavedModelPaths())
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ModelLibraryScreen(
    modelPaths: List<String>,
    onAddClick: () -> Unit,
    onDeleteModel: (String) -> Unit,
    onSelectModel: (String?) -> Unit
) {
    var showDeleteDialog by remember { mutableStateOf<String?>(null) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Model Library") }
            )
        },
        floatingActionButton = {
            FloatingActionButton(onClick = onAddClick) {
                Icon(Icons.Default.Add, contentDescription = "Add Model")
            }
        }
    ) { innerPadding ->
        Box(modifier = Modifier.padding(innerPadding)) {
            LazyColumn(modifier = Modifier.fillMaxSize()) {
                // Simulation Item
                item {
                    ListItem(
                        headlineContent = { Text("Simulation (Prototyp)") },
                        modifier = Modifier.clickable { onSelectModel(null) }
                    )
                }

                // Model Items
                itemsIndexed(modelPaths) { _, path ->
                    val fileName = File(path).name.substringBeforeLast(".")
                    ListItem(
                        headlineContent = { Text(fileName) },
                        trailingContent = {
                            IconButton(onClick = { showDeleteDialog = path }) {
                                Icon(
                                    Icons.Default.Delete,
                                    contentDescription = "Delete",
                                    tint = MaterialTheme.colorScheme.error
                                )
                            }
                        },
                        modifier = Modifier.clickable { onSelectModel(path) }
                    )
                }
            }

            if (showDeleteDialog != null) {
                AlertDialog(
                    onDismissRequest = { showDeleteDialog = null },
                    title = { Text("Modell löschen") },
                    text = { Text("Möchtest du das Modell wirklich unwiderruflich löschen?") },
                    confirmButton = {
                        TextButton(onClick = {
                            showDeleteDialog?.let { onDeleteModel(it) }
                            showDeleteDialog = null
                        }) {
                            Text("Löschen")
                        }
                    },
                    dismissButton = {
                        TextButton(onClick = { showDeleteDialog = null }) {
                            Text("Abbrechen")
                        }
                    }
                )
            }
        }
    }
}

// 3. Die Vorschau mit Dummy-Daten für Android Studio
@Preview(showBackground = true, showSystemUi = true)
@Composable
fun ModelLibraryScreenPreview() {
    JarvisTheme {
        ModelLibraryScreen(
            modelPaths = listOf("/path/to/llama-3-8b.gguf", "/path/to/mistral-7b.gguf"),
            onAddClick = {},
            onDeleteModel = {},
            onSelectModel = {}
        )
    }
}