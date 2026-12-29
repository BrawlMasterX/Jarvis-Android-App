package com.example.jarviz

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Security
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.jarviz.ui.theme.JarvizTheme
import dagger.hilt.android.AndroidEntryPoint

/**
 * Einstieg "Tools": zwei Navigationskarten (Sicherheit / Tasker), die jeweils
 * in die passende Untereinstellungen-Activity navigieren.
 */
@AndroidEntryPoint
class ToolSettingsActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            JarvizTheme {
                ToolSettingsScreen(
                    onBack = { finish() },
                    onSecurityClick = {
                        startActivity(Intent(this, SecuritySettingsActivity::class.java))
                    },
                    onTaskerClick = {
                        startActivity(Intent(this, TaskerSettingsActivity::class.java))
                    }
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ToolSettingsScreen(
    onBack: () -> Unit = {},
    onSecurityClick: () -> Unit = {},
    onTaskerClick: () -> Unit = {}
) {
    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        "Tools",
                        style = MaterialTheme.typography.titleLarge.copy(
                            fontWeight = FontWeight.Bold
                        )
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Zurück")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface,
                    titleContentColor = MaterialTheme.colorScheme.primary
                )
            )
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                SettingsNavigationEntry(
                    icon = Icons.Default.Security,
                    title = "Sicherheit",
                    subtitle = "Sicherheitsstufen: Was die KI ohne Rückfrage nutzen darf",
                    onClick = onSecurityClick
                )
            }

            item {
                SettingsNavigationEntry(
                    icon = Icons.Default.Bolt,
                    title = "Tasker",
                    subtitle = "Eigene Intent-Tools anlegen, bearbeiten und verwalten",
                    onClick = onTaskerClick
                )
            }
        }
    }
}