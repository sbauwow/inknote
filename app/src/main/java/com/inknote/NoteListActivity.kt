package com.inknote

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.os.Environment
import android.text.Editable
import android.text.TextWatcher
import android.view.View
import android.widget.Button
import android.widget.EditText
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView

class NoteListActivity : AppCompatActivity() {

    private lateinit var noteList: RecyclerView
    private lateinit var emptyText: TextView
    private lateinit var searchBox: EditText
    private lateinit var adapter: NoteAdapter

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_note_list)

        noteList = findViewById(R.id.noteList)
        emptyText = findViewById(R.id.emptyText)
        searchBox = findViewById(R.id.searchBox)

        adapter = NoteAdapter { note ->
            val intent = Intent(this, EditorActivity::class.java)
            intent.putExtra("file_path", note.file.absolutePath)
            startActivity(intent)
        }

        noteList.layoutManager = LinearLayoutManager(this)
        noteList.adapter = adapter

        findViewById<Button>(R.id.btnNew).setOnClickListener {
            startActivity(Intent(this, EditorActivity::class.java))
        }

        findViewById<Button>(R.id.btnDaily).setOnClickListener {
            val file = NoteStore.dailyNote()
            val intent = Intent(this, EditorActivity::class.java)
            intent.putExtra("file_path", file.absolutePath)
            startActivity(intent)
        }

        findViewById<Button>(R.id.btnPlanner).setOnClickListener {
            startActivity(Intent(this, PlannerActivity::class.java))
        }

        findViewById<Button>(R.id.btnTags).setOnClickListener {
            startActivity(Intent(this, TagsActivity::class.java))
        }

        findViewById<Button>(R.id.btnChat).setOnClickListener {
            startActivity(Intent(this, ChatActivity::class.java))
        }

        findViewById<Button>(R.id.btnSettings).setOnClickListener {
            startActivity(Intent(this, SettingsActivity::class.java))
        }

        searchBox.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {}
            override fun afterTextChanged(s: Editable?) {
                refreshList(s?.toString() ?: "")
            }
        })

        requestStoragePermission()
    }

    override fun onResume() {
        super.onResume()
        refreshList(searchBox.text.toString())
    }

    private fun refreshList(query: String = "") {
        val notes = if (query.isBlank()) NoteStore.listNotes() else NoteStore.search(query)
        adapter.submitList(notes)
        emptyText.visibility = if (notes.isEmpty()) View.VISIBLE else View.GONE
        noteList.visibility = if (notes.isEmpty()) View.GONE else View.VISIBLE
    }

    private fun requestStoragePermission() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            if (!Environment.isExternalStorageManager()) {
                val intent = Intent(android.provider.Settings.ACTION_MANAGE_ALL_FILES_ACCESS_PERMISSION)
                startActivity(intent)
            }
        } else {
            if (ContextCompat.checkSelfPermission(this, Manifest.permission.WRITE_EXTERNAL_STORAGE)
                != PackageManager.PERMISSION_GRANTED) {
                ActivityCompat.requestPermissions(this,
                    arrayOf(Manifest.permission.WRITE_EXTERNAL_STORAGE), 1)
            }
        }
    }
}
