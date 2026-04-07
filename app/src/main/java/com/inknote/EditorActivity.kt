package com.inknote

import android.Manifest
import android.app.AlertDialog
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Typeface
import android.os.Bundle
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.RecognitionListener
import android.text.SpannableStringBuilder
import android.text.Spanned
import android.text.style.ClickableSpan
import android.text.style.StyleSpan
import android.text.style.UnderlineSpan
import android.text.method.LinkMovementMethod
import android.view.View
import android.widget.Button
import android.widget.EditText
import android.widget.Toast
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import io.noties.markwon.Markwon
import java.io.File

class EditorActivity : AppCompatActivity() {

    private lateinit var titleInput: EditText
    private lateinit var bodyInput: EditText
    private lateinit var previewText: TextView
    private lateinit var previewScroll: ScrollView
    private lateinit var linksScroll: ScrollView
    private lateinit var backlinksSection: LinearLayout
    private lateinit var backlinksContainer: LinearLayout
    private lateinit var outgoingContainer: LinearLayout
    private lateinit var backlinkContainer: LinearLayout
    private lateinit var markwon: Markwon
    private lateinit var btnPreview: Button
    private lateinit var btnLinks: Button

    private lateinit var btnMic: Button
    private var speechRecognizer: SpeechRecognizer? = null
    private var isListening = false

    private var existingFile: File? = null
    private enum class Mode { EDIT, PREVIEW, LINKS }
    private var mode = Mode.EDIT

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_editor)

        titleInput = findViewById(R.id.titleInput)
        bodyInput = findViewById(R.id.bodyInput)
        previewText = findViewById(R.id.previewText)
        previewScroll = findViewById(R.id.previewScroll)
        linksScroll = findViewById(R.id.linksScroll)
        backlinksSection = findViewById(R.id.backlinksSection)
        backlinksContainer = findViewById(R.id.backlinksContainer)
        outgoingContainer = findViewById(R.id.outgoingContainer)
        backlinkContainer = findViewById(R.id.backlinkContainer)
        markwon = Markwon.create(this)
        btnPreview = findViewById(R.id.btnPreview)
        btnLinks = findViewById(R.id.btnLinks)

        previewText.movementMethod = LinkMovementMethod.getInstance()

        // Load existing note
        intent.getStringExtra("file_path")?.let { path ->
            existingFile = File(path)
            val (title, body) = NoteStore.readNote(existingFile!!)
            titleInput.setText(title)
            bodyInput.setText(body)
        }

        findViewById<Button>(R.id.btnBack).setOnClickListener {
            save()
            finish()
        }

        btnPreview.setOnClickListener {
            if (mode == Mode.PREVIEW) setMode(Mode.EDIT) else setMode(Mode.PREVIEW)
        }

        btnLinks.setOnClickListener {
            if (mode == Mode.LINKS) setMode(Mode.EDIT) else setMode(Mode.LINKS)
        }

        findViewById<Button>(R.id.btnDelete).setOnClickListener {
            if (existingFile != null) {
                AlertDialog.Builder(this)
                    .setTitle("Delete note?")
                    .setMessage("This cannot be undone.")
                    .setPositiveButton("Delete") { _, _ ->
                        NoteStore.deleteNote(existingFile!!)
                        finish()
                    }
                    .setNegativeButton("Cancel", null)
                    .show()
            } else {
                finish()
            }
        }

        setupToolbar()
        setupVoice()
    }

    override fun onDestroy() {
        super.onDestroy()
        speechRecognizer?.destroy()
    }

    override fun onPause() {
        super.onPause()
        save()
    }

    private fun setMode(newMode: Mode) {
        mode = newMode
        bodyInput.visibility = if (mode == Mode.EDIT) View.VISIBLE else View.GONE
        previewScroll.visibility = if (mode == Mode.PREVIEW) View.VISIBLE else View.GONE
        linksScroll.visibility = if (mode == Mode.LINKS) View.VISIBLE else View.GONE
        btnPreview.text = if (mode == Mode.PREVIEW) "Edit" else "Preview"

        when (mode) {
            Mode.PREVIEW -> renderPreview()
            Mode.LINKS -> renderLinks()
            Mode.EDIT -> {}
        }
    }

    private fun renderPreview() {
        val content = bodyInput.text.toString()
        // Render markdown, then overlay clickable wikilinks
        val rendered = renderWithWikilinks(content)
        previewText.text = rendered

        // Show backlinks in preview
        val title = titleInput.text.toString().trim()
        if (title.isNotEmpty()) {
            val backlinks = NoteStore.getBacklinks(title)
            if (backlinks.isNotEmpty()) {
                backlinksSection.visibility = View.VISIBLE
                backlinksContainer.removeAllViews()
                backlinks.forEach { note ->
                    addLinkRow(backlinksContainer, note.title, note.file)
                }
            } else {
                backlinksSection.visibility = View.GONE
            }
        }
    }

    private fun renderLinks() {
        val content = bodyInput.text.toString()
        val title = titleInput.text.toString().trim()

        // Outgoing wikilinks
        outgoingContainer.removeAllViews()
        val outgoing = NoteStore.extractWikilinks(content)
        if (outgoing.isEmpty()) {
            addTextRow(outgoingContainer, "No outgoing links")
        } else {
            outgoing.forEach { target ->
                val file = NoteStore.resolveWikilink(target)
                if (file != null) {
                    addLinkRow(outgoingContainer, target, file)
                } else {
                    addCreateRow(outgoingContainer, target)
                }
            }
        }

        // Backlinks
        backlinkContainer.removeAllViews()
        if (title.isNotEmpty()) {
            val backlinks = NoteStore.getBacklinks(title)
            if (backlinks.isEmpty()) {
                addTextRow(backlinkContainer, "No backlinks")
            } else {
                backlinks.forEach { note ->
                    addLinkRow(backlinkContainer, note.title, note.file)
                }
            }
        } else {
            addTextRow(backlinkContainer, "Save note first to see backlinks")
        }
    }

    private fun renderWithWikilinks(content: String): SpannableStringBuilder {
        // First render markdown
        val markdown = markwon.toMarkdown(content)
        val ssb = SpannableStringBuilder(markdown)

        // Find [[wikilinks]] in the rendered text and make them clickable
        val pattern = Regex("""\[\[([^\]]+)]]""")
        val text = ssb.toString()
        val matches = pattern.findAll(text).toList().reversed() // reverse to not mess up indices

        for (match in matches) {
            val target = match.groupValues[1]
            val start = match.range.first
            val end = match.range.last + 1

            ssb.replace(start, end, target)

            val clickSpan = object : ClickableSpan() {
                override fun onClick(widget: View) {
                    save()
                    val file = NoteStore.resolveWikilink(target)
                    val intent = Intent(this@EditorActivity, EditorActivity::class.java)
                    if (file != null) {
                        intent.putExtra("file_path", file.absolutePath)
                    } else {
                        // Create the note and navigate to it
                        val newFile = NoteStore.createFromWikilink(target)
                        intent.putExtra("file_path", newFile.absolutePath)
                    }
                    startActivity(intent)
                }
            }

            ssb.setSpan(clickSpan, start, start + target.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
            ssb.setSpan(StyleSpan(Typeface.BOLD), start, start + target.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
            ssb.setSpan(UnderlineSpan(), start, start + target.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
        }

        return ssb
    }

    private fun addLinkRow(container: LinearLayout, title: String, file: File) {
        val tv = TextView(this).apply {
            text = "→ $title"
            textSize = 14f
            setTextColor(resources.getColor(R.color.eink_fg, null))
            setPadding(0, 8, 0, 8)
            setTypeface(null, Typeface.BOLD)
            setOnClickListener {
                save()
                val intent = Intent(this@EditorActivity, EditorActivity::class.java)
                intent.putExtra("file_path", file.absolutePath)
                startActivity(intent)
            }
        }
        container.addView(tv)
    }

    private fun addCreateRow(container: LinearLayout, target: String) {
        val tv = TextView(this).apply {
            text = "+ $target (create)"
            textSize = 14f
            setTextColor(resources.getColor(R.color.eink_secondary, null))
            setPadding(0, 8, 0, 8)
            setOnClickListener {
                save()
                val newFile = NoteStore.createFromWikilink(target)
                val intent = Intent(this@EditorActivity, EditorActivity::class.java)
                intent.putExtra("file_path", newFile.absolutePath)
                startActivity(intent)
            }
        }
        container.addView(tv)
    }

    private fun addTextRow(container: LinearLayout, text: String) {
        val tv = TextView(this).apply {
            this.text = text
            textSize = 13f
            setTextColor(resources.getColor(R.color.eink_secondary, null))
            setPadding(0, 8, 0, 8)
        }
        container.addView(tv)
    }

    private fun save() {
        val title = titleInput.text.toString().trim()
        val body = bodyInput.text.toString()
        if (title.isEmpty() && body.isEmpty()) return
        existingFile = NoteStore.saveNote(title, body, existingFile)
    }

    private fun setupVoice() {
        btnMic = findViewById(R.id.btnMic)

        if (!SpeechRecognizer.isRecognitionAvailable(this)) {
            btnMic.isEnabled = false
            btnMic.text = "N/A"
            return
        }

        btnMic.setOnClickListener {
            if (isListening) {
                stopListening()
            } else {
                startListening()
            }
        }
    }

    private fun startListening() {
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO)
            != PackageManager.PERMISSION_GRANTED) {
            ActivityCompat.requestPermissions(this, arrayOf(Manifest.permission.RECORD_AUDIO), 100)
            return
        }

        // Ensure we're in edit mode
        if (mode != Mode.EDIT) setMode(Mode.EDIT)

        speechRecognizer?.destroy()
        speechRecognizer = SpeechRecognizer.createSpeechRecognizer(this)

        speechRecognizer?.setRecognitionListener(object : RecognitionListener {
            override fun onReadyForSpeech(params: Bundle?) {
                isListening = true
                btnMic.text = "STOP"
                btnMic.backgroundTintList = resources.getColorStateList(R.color.eink_secondary, null)
            }

            override fun onResults(results: Bundle?) {
                val matches = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                if (!matches.isNullOrEmpty()) {
                    val text = matches[0]
                    val cursor = bodyInput.selectionStart
                    val prefix = if (cursor > 0 && bodyInput.text[cursor - 1] != '\n' && bodyInput.text[cursor - 1] != ' ') " " else ""
                    bodyInput.text.insert(cursor, "$prefix$text")
                }
                resetMicButton()
            }

            override fun onPartialResults(partialResults: Bundle?) {
                val matches = partialResults?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                // Could show partial results, but keeping it simple
            }

            override fun onError(error: Int) {
                val msg = when (error) {
                    SpeechRecognizer.ERROR_NO_MATCH -> "No speech detected"
                    SpeechRecognizer.ERROR_AUDIO -> "Audio error"
                    SpeechRecognizer.ERROR_NETWORK -> "Network error — check connection"
                    SpeechRecognizer.ERROR_NETWORK_TIMEOUT -> "Network timeout"
                    else -> "Error ($error)"
                }
                Toast.makeText(this@EditorActivity, msg, Toast.LENGTH_SHORT).show()
                resetMicButton()
            }

            override fun onBeginningOfSpeech() {}
            override fun onEndOfSpeech() {}
            override fun onBufferReceived(buffer: ByteArray?) {}
            override fun onRmsChanged(rmsdB: Float) {}
            override fun onEvent(eventType: Int, params: Bundle?) {}
        })

        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
            putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)
        }

        speechRecognizer?.startListening(intent)
    }

    private fun stopListening() {
        speechRecognizer?.stopListening()
        resetMicButton()
    }

    private fun resetMicButton() {
        isListening = false
        btnMic.text = "MIC"
        btnMic.backgroundTintList = resources.getColorStateList(R.color.eink_fg, null)
    }

    override fun onRequestPermissionsResult(requestCode: Int, permissions: Array<out String>, grantResults: IntArray) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode == 100 && grantResults.isNotEmpty() && grantResults[0] == PackageManager.PERMISSION_GRANTED) {
            startListening()
        }
    }

    private fun setupToolbar() {
        findViewById<Button>(R.id.btnH1).setOnClickListener { insertPrefix("# ") }
        findViewById<Button>(R.id.btnH2).setOnClickListener { insertPrefix("## ") }
        findViewById<Button>(R.id.btnBold).setOnClickListener { wrapSelection("**") }
        findViewById<Button>(R.id.btnItalic).setOnClickListener { wrapSelection("*") }
        findViewById<Button>(R.id.btnCode).setOnClickListener { wrapSelection("`") }
        findViewById<Button>(R.id.btnBullet).setOnClickListener { insertPrefix("- ") }
        findViewById<Button>(R.id.btnCheck).setOnClickListener { insertPrefix("- [ ] ") }
        findViewById<Button>(R.id.btnWikilink).setOnClickListener { wrapSelection("[[", "]]") }
        findViewById<Button>(R.id.btnTag).setOnClickListener { insertAtCursor("#") }
        findViewById<Button>(R.id.btnLink).setOnClickListener { insertAtCursor("[text](url)") }
    }

    private fun insertPrefix(prefix: String) {
        val start = bodyInput.selectionStart
        val text = bodyInput.text
        val lineStart = text.lastIndexOf('\n', start - 1) + 1
        text.insert(lineStart, prefix)
    }

    private fun wrapSelection(wrapper: String) {
        wrapSelection(wrapper, wrapper)
    }

    private fun wrapSelection(open: String, close: String) {
        val start = bodyInput.selectionStart
        val end = bodyInput.selectionEnd
        val text = bodyInput.text
        if (start == end) {
            text.insert(start, "$open$close")
            bodyInput.setSelection(start + open.length)
        } else {
            text.insert(end, close)
            text.insert(start, open)
            bodyInput.setSelection(start + open.length, end + open.length)
        }
    }

    private fun insertAtCursor(str: String) {
        val start = bodyInput.selectionStart
        bodyInput.text.insert(start, str)
    }
}
