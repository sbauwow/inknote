package com.inknote

import android.os.Bundle
import android.widget.Button
import android.widget.EditText
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity

class SettingsActivity : AppCompatActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_settings)

        val apiKeyInput: EditText = findViewById(R.id.apiKeyInput)
        val btnSaveKey: Button = findViewById(R.id.btnSaveKey)
        val statsText: TextView = findViewById(R.id.statsText)
        val pathText: TextView = findViewById(R.id.pathText)

        findViewById<Button>(R.id.btnBack).setOnClickListener { finish() }

        // Load existing key (masked)
        val existingKey = LlmClient.getApiKey(this)
        if (existingKey.isNotBlank()) {
            apiKeyInput.hint = "${existingKey.take(10)}...${existingKey.takeLast(4)}"
        }

        btnSaveKey.setOnClickListener {
            val key = apiKeyInput.text.toString().trim()
            if (key.isNotBlank()) {
                LlmClient.setApiKey(this, key)
                Toast.makeText(this, "API key saved", Toast.LENGTH_SHORT).show()
                apiKeyInput.text.clear()
                apiKeyInput.hint = "${key.take(10)}...${key.takeLast(4)}"
            }
        }

        // Stats
        val notes = NoteStore.listNotes()
        val tags = NoteStore.allTags()
        val totalLinks = notes.sumOf { it.linkCount }
        statsText.text = buildString {
            append("Notes: ${notes.size}\n")
            append("Tags: ${tags.size}\n")
            append("Wikilinks: $totalLinks\n")
            append("AI: ${if (LlmClient.hasApiKey(this@SettingsActivity)) "Configured" else "Not configured"}")
        }

        pathText.text = NoteStore.notesDir.absolutePath
    }
}
