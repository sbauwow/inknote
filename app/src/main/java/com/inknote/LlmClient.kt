package com.inknote

import android.content.Context
import androidx.preference.PreferenceManager
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.TimeUnit

object LlmClient {

    private val client = OkHttpClient.Builder()
        .connectTimeout(30, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .build()

    private const val PREFS_KEY = "anthropic_api_key"

    fun getApiKey(context: Context): String {
        return PreferenceManager.getDefaultSharedPreferences(context)
            .getString(PREFS_KEY, "") ?: ""
    }

    fun setApiKey(context: Context, key: String) {
        PreferenceManager.getDefaultSharedPreferences(context)
            .edit().putString(PREFS_KEY, key).apply()
    }

    fun hasApiKey(context: Context): Boolean = getApiKey(context).isNotBlank()

    /**
     * Ask the LLM a question with note context via RAG.
     * Runs synchronously — call from a background thread.
     */
    fun ask(context: Context, question: String, noteContext: String): String {
        val apiKey = getApiKey(context)
        if (apiKey.isBlank()) return "No API key configured. Set it in Settings."

        val systemPrompt = """You are InkNote AI, a helpful assistant embedded in a markdown wiki note-taking app.
You have access to the user's notes as context below. Answer questions using this knowledge.
Be concise and direct. When referencing a note, mention its title.
If you don't know something from the notes, say so honestly.

--- USER'S NOTES ---
$noteContext"""

        val messages = JSONArray().put(
            JSONObject().put("role", "user").put("content", question)
        )

        val body = JSONObject()
            .put("model", "claude-haiku-4-5-20251001")
            .put("max_tokens", 1024)
            .put("system", systemPrompt)
            .put("messages", messages)

        val request = Request.Builder()
            .url("https://api.anthropic.com/v1/messages")
            .addHeader("x-api-key", apiKey)
            .addHeader("anthropic-version", "2023-06-01")
            .addHeader("content-type", "application/json")
            .post(body.toString().toRequestBody("application/json".toMediaType()))
            .build()

        return try {
            val response = client.newCall(request).execute()
            val respBody = response.body?.string() ?: return "Empty response"
            if (!response.isSuccessful) {
                return "API error ${response.code}: $respBody"
            }
            val json = JSONObject(respBody)
            val content = json.getJSONArray("content")
            val sb = StringBuilder()
            for (i in 0 until content.length()) {
                val block = content.getJSONObject(i)
                if (block.getString("type") == "text") {
                    sb.append(block.getString("text"))
                }
            }
            sb.toString()
        } catch (e: Exception) {
            "Error: ${e.message}"
        }
    }
}
