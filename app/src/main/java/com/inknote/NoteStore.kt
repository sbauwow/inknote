package com.inknote

import android.os.Environment
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class NoteMeta(
    val file: File,
    val title: String,
    val preview: String,
    val modified: Long,
    val tags: List<String> = emptyList(),
    val linkCount: Int = 0
)

object NoteStore {

    private val WIKILINK_RE = Regex("""\[\[([^\]]+)]]""")
    private val TAG_RE = Regex("""(?:^|\s)#([a-zA-Z][a-zA-Z0-9_/-]*)""")

    val notesDir: File by lazy {
        File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOCUMENTS), "InkNote").also {
            it.mkdirs()
        }
    }

    fun listNotes(): List<NoteMeta> {
        val files = notesDir.listFiles { f -> f.extension == "md" } ?: emptyArray()
        return files.map { f -> buildMeta(f) }.sortedByDescending { it.modified }
    }

    fun search(query: String): List<NoteMeta> {
        if (query.isBlank()) return listNotes()
        val q = query.lowercase()
        return listNotes().filter { note ->
            note.title.lowercase().contains(q) ||
            note.file.readText().lowercase().contains(q)
        }
    }

    fun findByTag(tag: String): List<NoteMeta> {
        return listNotes().filter { it.tags.contains(tag) }
    }

    fun allTags(): Map<String, Int> {
        val counts = mutableMapOf<String, Int>()
        listNotes().forEach { note ->
            note.tags.forEach { tag ->
                counts[tag] = (counts[tag] ?: 0) + 1
            }
        }
        return counts.toSortedMap()
    }

    fun readNote(file: File): Pair<String, String> {
        val content = file.readText()
        val title = file.nameWithoutExtension
        return Pair(title, content)
    }

    fun saveNote(title: String, body: String, existingFile: File? = null): File {
        if (existingFile != null && existingFile.nameWithoutExtension != title) {
            existingFile.delete()
        }
        val safeTitle = sanitizeFilename(title.ifBlank { "Untitled" })
        val file = File(notesDir, "$safeTitle.md")
        file.writeText(body)
        return file
    }

    fun deleteNote(file: File) {
        file.delete()
    }

    /** Find all notes that contain a [[wikilink]] to the given title. */
    fun getBacklinks(title: String): List<NoteMeta> {
        val target = title.lowercase()
        val files = notesDir.listFiles { f -> f.extension == "md" } ?: emptyArray()
        return files.filter { f ->
            f.nameWithoutExtension.lowercase() != target &&
            WIKILINK_RE.findAll(f.readText()).any { it.groupValues[1].lowercase() == target }
        }.map { buildMeta(it) }.sortedByDescending { it.modified }
    }

    /** Extract all [[wikilink]] targets from content. */
    fun extractWikilinks(content: String): List<String> {
        return WIKILINK_RE.findAll(content).map { it.groupValues[1] }.distinct().toList()
    }

    /** Extract all #tags from content. */
    fun extractTags(content: String): List<String> {
        return TAG_RE.findAll(content).map { it.groupValues[1] }.distinct().toList()
    }

    /** Resolve a wikilink target to a file, or null if it doesn't exist. */
    fun resolveWikilink(target: String): File? {
        val file = File(notesDir, "${sanitizeFilename(target)}.md")
        return if (file.exists()) file else null
    }

    /** Create a new note from a wikilink target. */
    fun createFromWikilink(target: String): File {
        return saveNote(target, "# $target\n\n")
    }

    /** Create today's daily note. */
    fun dailyNote(): File {
        val fmt = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault())
        val today = fmt.format(Date())
        val file = File(notesDir, "$today.md")
        if (!file.exists()) {
            val dayFmt = SimpleDateFormat("EEEE, MMMM d, yyyy", Locale.getDefault())
            file.writeText("# ${dayFmt.format(Date())}\n\n")
        }
        return file
    }

    /** Gather context from notes for LLM queries — returns relevant note contents. */
    fun gatherContext(query: String, maxNotes: Int = 5): String {
        val q = query.lowercase()
        val scored = listNotes().map { note ->
            val content = note.file.readText()
            val lower = content.lowercase()
            val titleMatch = if (note.title.lowercase().contains(q)) 10 else 0
            val words = q.split(" ")
            val wordHits = words.count { lower.contains(it) }
            Pair(note, titleMatch + wordHits)
        }.filter { it.second > 0 }.sortedByDescending { it.second }.take(maxNotes)

        if (scored.isEmpty()) {
            // Fallback: most recent notes
            return listNotes().take(maxNotes).joinToString("\n\n---\n\n") { note ->
                "## ${note.title}\n${note.file.readText().take(500)}"
            }
        }

        return scored.joinToString("\n\n---\n\n") { (note, _) ->
            "## ${note.title}\n${note.file.readText().take(1000)}"
        }
    }

    private fun buildMeta(f: File): NoteMeta {
        val content = f.readText()
        return NoteMeta(
            file = f,
            title = extractTitle(f.nameWithoutExtension, content),
            preview = extractPreview(content),
            modified = f.lastModified(),
            tags = extractTags(content),
            linkCount = WIKILINK_RE.findAll(content).count()
        )
    }

    private fun extractTitle(filename: String, content: String): String {
        val heading = content.lineSequence().firstOrNull { it.startsWith("# ") }
        return heading?.removePrefix("# ")?.trim() ?: filename
    }

    private fun extractPreview(content: String): String {
        return content.lineSequence()
            .filter { it.isNotBlank() && !it.startsWith("#") }
            .firstOrNull()
            ?.take(120)
            ?: ""
    }

    private fun sanitizeFilename(name: String): String {
        return name.replace(Regex("[/\\\\:*?\"<>|]"), "_").take(100)
    }

    fun formatDate(timestamp: Long): String {
        val fmt = SimpleDateFormat("MMM d, yyyy  HH:mm", Locale.getDefault())
        return fmt.format(Date(timestamp))
    }
}
