package com.inknote

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView

class NoteAdapter(
    private val onClick: (NoteMeta) -> Unit
) : ListAdapter<NoteMeta, NoteAdapter.VH>(NoteDiff) {

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): VH {
        val view = LayoutInflater.from(parent.context).inflate(R.layout.item_note, parent, false)
        return VH(view)
    }

    override fun onBindViewHolder(holder: VH, position: Int) {
        val note = getItem(position)
        holder.title.text = note.title
        holder.preview.text = note.preview
        holder.date.text = NoteStore.formatDate(note.modified)
        holder.itemView.setOnClickListener { onClick(note) }
    }

    class VH(view: View) : RecyclerView.ViewHolder(view) {
        val title: TextView = view.findViewById(R.id.noteTitle)
        val preview: TextView = view.findViewById(R.id.notePreview)
        val date: TextView = view.findViewById(R.id.noteDate)
    }

    object NoteDiff : DiffUtil.ItemCallback<NoteMeta>() {
        override fun areItemsTheSame(a: NoteMeta, b: NoteMeta) = a.file.absolutePath == b.file.absolutePath
        override fun areContentsTheSame(a: NoteMeta, b: NoteMeta) = a == b
    }
}
