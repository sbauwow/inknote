package com.inknote

import android.content.Intent
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView

class TagsActivity : AppCompatActivity() {

    private var filterTag: String? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_tags)

        filterTag = intent.getStringExtra("filter_tag")
        val tagList: RecyclerView = findViewById(R.id.tagList)
        val emptyText: TextView = findViewById(R.id.emptyText)
        val header: TextView = findViewById(R.id.tagHeader)

        findViewById<Button>(R.id.btnBack).setOnClickListener { finish() }

        tagList.layoutManager = LinearLayoutManager(this)

        if (filterTag != null) {
            // Show notes with this tag
            header.text = "#$filterTag"
            val notes = NoteStore.findByTag(filterTag!!)
            if (notes.isEmpty()) {
                emptyText.text = "No notes with #$filterTag"
                emptyText.visibility = View.VISIBLE
                tagList.visibility = View.GONE
            } else {
                val adapter = NoteAdapter { note ->
                    val intent = Intent(this, EditorActivity::class.java)
                    intent.putExtra("file_path", note.file.absolutePath)
                    startActivity(intent)
                }
                tagList.adapter = adapter
                adapter.submitList(notes)
            }
        } else {
            // Show all tags
            val tags = NoteStore.allTags()
            if (tags.isEmpty()) {
                emptyText.visibility = View.VISIBLE
                tagList.visibility = View.GONE
            } else {
                tagList.adapter = TagAdapter(tags.toList()) { tag ->
                    val intent = Intent(this, TagsActivity::class.java)
                    intent.putExtra("filter_tag", tag)
                    startActivity(intent)
                }
            }
        }
    }
}

class TagAdapter(
    private val tags: List<Pair<String, Int>>,
    private val onClick: (String) -> Unit
) : RecyclerView.Adapter<TagAdapter.VH>() {

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): VH {
        val view = LayoutInflater.from(parent.context).inflate(R.layout.item_tag, parent, false)
        return VH(view)
    }

    override fun onBindViewHolder(holder: VH, position: Int) {
        val (tag, count) = tags[position]
        holder.name.text = "#$tag"
        holder.count.text = "$count note${if (count != 1) "s" else ""}"
        holder.itemView.setOnClickListener { onClick(tag) }
    }

    override fun getItemCount() = tags.size

    class VH(view: View) : RecyclerView.ViewHolder(view) {
        val name: TextView = view.findViewById(R.id.tagName)
        val count: TextView = view.findViewById(R.id.tagCount)
    }
}
