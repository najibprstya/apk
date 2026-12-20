package com.example.data

import android.content.Context
import android.content.SharedPreferences
import androidx.core.content.edit
import org.json.JSONArray
import org.json.JSONObject

object ChatPrefsRepository {
    private const val PREF_NAME = "museng_muse_chat_v1"
    private const val MAX_MESSAGES_PER_SLOT = 60

    private fun prefs(context: Context): SharedPreferences =
        context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)

    fun loadAll(context: Context): Map<Int, List<ChatMessage>> {
        val sp = prefs(context)
        val result = mutableMapOf<Int, List<ChatMessage>>()
        for (slotId in 1..SlotPrefsRepository.TOTAL_SLOTS) {
            val raw = sp.getString("chat_$slotId", null) ?: continue
            val list = parseJson(raw, slotId)
            if (list.isNotEmpty()) {
                result[slotId] = list
            }
        }
        return result
    }

    fun saveMessages(context: Context, slotId: Int, messages: List<ChatMessage>) {
        val trimmed = messages.filter { !it.isError }.takeLast(MAX_MESSAGES_PER_SLOT)
        val arr = JSONArray()
        trimmed.forEach { msg ->
            arr.put(
                JSONObject().apply {
                    put("id", msg.id)
                    put("isFromUser", msg.isFromUser)
                    put("text", msg.text)
                    put("timestampText", msg.timestampText)
                    put("timestampMs", msg.timestampMs)
                },
            )
        }
        prefs(context).edit { putString("chat_$slotId", arr.toString()) }
    }

    fun clearMessages(context: Context, slotId: Int) {
        prefs(context).edit { remove("chat_$slotId") }
    }

    private fun parseJson(raw: String, slotId: Int): List<ChatMessage> {
        return try {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    val text = obj.optString("text", "")
                    if (text.isBlank()) continue
                    add(
                        ChatMessage(
                            id = obj.optString("id", "${slotId}_$i"),
                            slotId = slotId,
                            isFromUser = obj.optBoolean("isFromUser", false),
                            text = text,
                            timestampText = obj.optString("timestampText", "--.--"),
                            timestampMs = obj.optLong("timestampMs", 0L),
                        ),
                    )
                }
            }
        } catch (_: Exception) {
            emptyList()
        }
    }
}
