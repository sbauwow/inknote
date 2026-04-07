package com.inknote

import android.os.Bundle
import android.view.inputmethod.EditorInfo
import android.widget.Button
import android.widget.EditText
import android.widget.ScrollView
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import io.noties.markwon.Markwon

class ChatActivity : AppCompatActivity() {

    private lateinit var chatHistory: TextView
    private lateinit var chatScroll: ScrollView
    private lateinit var chatInput: EditText
    private lateinit var btnSend: Button
    private lateinit var markwon: Markwon

    private val history = StringBuilder()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_chat)

        chatHistory = findViewById(R.id.chatHistory)
        chatScroll = findViewById(R.id.chatScroll)
        chatInput = findViewById(R.id.chatInput)
        btnSend = findViewById(R.id.btnSend)
        markwon = Markwon.create(this)

        findViewById<Button>(R.id.btnBack).setOnClickListener { finish() }
        findViewById<Button>(R.id.btnClear).setOnClickListener {
            history.clear()
            chatHistory.text = ""
        }

        btnSend.setOnClickListener { sendMessage() }
        chatInput.setOnEditorActionListener { _, actionId, _ ->
            if (actionId == EditorInfo.IME_ACTION_SEND) { sendMessage(); true } else false
        }

        if (!LlmClient.hasApiKey(this)) {
            appendToHistory("**Setup required:** Go to Settings and add your Anthropic API key.\n\n")
        } else {
            appendToHistory("*Ask anything about your notes. I'll search your wiki for context.*\n\n")
        }
    }

    private fun sendMessage() {
        val question = chatInput.text.toString().trim()
        if (question.isEmpty()) return

        chatInput.text.clear()
        appendToHistory("**You:** $question\n\n")
        btnSend.isEnabled = false
        btnSend.text = "..."

        Thread {
            val noteContext = NoteStore.gatherContext(question)
            val answer = LlmClient.ask(this, question, noteContext)
            runOnUiThread {
                appendToHistory("**InkNote:** $answer\n\n---\n\n")
                btnSend.isEnabled = true
                btnSend.text = "Ask"
            }
        }.start()
    }

    private fun appendToHistory(text: String) {
        history.append(text)
        markwon.setMarkdown(chatHistory, history.toString())
        chatScroll.post { chatScroll.fullScroll(ScrollView.FOCUS_DOWN) }
    }
}
