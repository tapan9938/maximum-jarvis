package com.jarvis.maximum

import android.content.Context
import org.json.JSONArray

class JarvisMemory(context: Context) {
    private val prefs = context.getSharedPreferences("jarvis_memory", Context.MODE_PRIVATE)

    fun remember(fact: String): Boolean {
        val clean = fact.trim()
        if (clean.isBlank()) return false

        val memories = JSONArray(prefs.getString("memories", "[]"))
        for (i in 0 until memories.length()) {
            if (memories.optString(i).equals(clean, ignoreCase = true)) return true
        }

        memories.put(clean)
        prefs.edit().putString("memories", memories.toString()).apply()
        return true
    }

    fun recall(): String {
        val memories = JSONArray(prefs.getString("memories", "[]"))
        if (memories.length() == 0) return "ମୋ ପାଖରେ ଏପର୍ଯ୍ୟନ୍ତ କୌଣସି memory save ହୋଇନାହିଁ।"

        val result = StringBuilder("ମୋର saved memories:\n")
        for (i in 0 until memories.length()) {
            result.append("${i + 1}. ${memories.optString(i)}\n")
        }
        return result.toString()
    }

    fun contextForAi(): String {
        val memories = JSONArray(prefs.getString("memories", "[]"))
        if (memories.length() == 0) return ""

        val result = StringBuilder()
        for (i in 0 until memories.length()) {
            result.append("- ${memories.optString(i)}\n")
        }
        return result.toString()
    }
}
