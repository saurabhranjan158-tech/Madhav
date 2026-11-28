package com.saura.madhav

import android.content.Context
import android.content.SharedPreferences
import org.json.JSONArray
import org.json.JSONObject
import java.util.Locale

data class MemoryItem(
    val id: Long = System.currentTimeMillis(),
    val originalText: String,
    val cleanedFact: String,
    val trigger: String? = null,
    val response: String? = null,
    val timestamp: Long = System.currentTimeMillis()
)

object MadhavMemory {
    private const val PREFS_NAME = "madhav_memory_prefs"
    private const val KEY_MEMORIES = "memories_json"

    private fun getPrefs(context: Context): SharedPreferences {
        return context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    }

    @Synchronized
    fun getAllMemories(context: Context): List<MemoryItem> {
        val jsonStr = getPrefs(context).getString(KEY_MEMORIES, null) ?: return emptyList()
        val list = mutableListOf<MemoryItem>()
        try {
            val arr = JSONArray(jsonStr)
            for (i in 0 until arr.length()) {
                val obj = arr.getJSONObject(i)
                list.add(
                    MemoryItem(
                        id = obj.optLong("id", System.currentTimeMillis()),
                        originalText = obj.optString("originalText", ""),
                        cleanedFact = obj.optString("cleanedFact", ""),
                        trigger = obj.optString("trigger", "").takeIf { it.isNotBlank() },
                        response = obj.optString("response", "").takeIf { it.isNotBlank() },
                        timestamp = obj.optLong("timestamp", System.currentTimeMillis())
                    )
                )
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }
        return list
    }

    @Synchronized
    private fun saveMemories(context: Context, list: List<MemoryItem>) {
        try {
            val arr = JSONArray()
            for (item in list) {
                val obj = JSONObject().apply {
                    put("id", item.id)
                    put("originalText", item.originalText)
                    put("cleanedFact", item.cleanedFact)
                    put("trigger", item.trigger ?: "")
                    put("response", item.response ?: "")
                    put("timestamp", item.timestamp)
                }
                arr.put(obj)
            }
            getPrefs(context).edit().putString(KEY_MEMORIES, arr.toString()).apply()
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    /**
     * Extracts and saves a new memory from user input.
     * Handles complex prompts like:
     * "remember when I ask you who is your daddy Then you have to say Saurabh"
     * "Madhav remember that my birthday is on October 5th"
     */
    @Synchronized
    fun addMemory(context: Context, rawInput: String): MemoryItem {
        var clean = rawInput.trim()

        // Strip conversational starter fillers
        val starterFillers = listOf("hey madhav", "ok madhav", "madhav", "hi madhav", "please", "can you", "could you")
        for (f in starterFillers) {
            if (clean.startsWith(f, ignoreCase = true)) {
                clean = clean.substring(f.length).trim()
                if (clean.startsWith(",") || clean.startsWith(":")) clean = clean.substring(1).trim()
            }
        }

        // Strip memory command prefixes
        val prefixes = listOf(
            "focus on it keep it in your mind that",
            "focus on it keep it in your mind",
            "keep it in your mind that",
            "keep it in your mind",
            "keep in mind that",
            "keep in mind",
            "remember that",
            "remember this:",
            "remember this",
            "remember to",
            "remember",
            "memorize that",
            "memorize"
        )
        for (p in prefixes) {
            val idx = clean.indexOf(p, ignoreCase = true)
            if (idx != -1 && idx <= 5) {
                clean = clean.substring(idx + p.length).trim()
                if (clean.startsWith(":") || clean.startsWith(",") || clean.startsWith("-")) {
                    clean = clean.substring(1).trim()
                }
                break
            }
        }

        // Try extracting Question & Answer or Trigger & Response rules
        val qaRegex1 = Regex(
            """(?i)(?:when|whenever|if)\s+i\s+ask(?:\s+you)?\s+["']?(.+?)["']?\s+(?:then\s+)?(?:you\s+have\s+to\s+say|you\s+must\s+say|say|reply\s+with|reply|answer\s+with|answer)\s+["']?(.+?)["']?$"""
        )
        val qaRegex2 = Regex(
            """(?i)(?:when|whenever|if)\s+i\s+say\s+["']?(.+?)["']?\s+(?:then\s+)?(?:you\s+have\s+to\s+say|you\s+must\s+say|say|reply\s+with|reply|answer\s+with|answer)\s+["']?(.+?)["']?$"""
        )
        val qaRegex3 = Regex(
            """(?i)(.+?)\s+(?:then\s+)?(?:you\s+have\s+to\s+say|say|reply\s+with|reply)\s+["']?(.+?)["']?$"""
        )

        var trigger: String? = null
        var response: String? = null
        var cleanedFact: String

        val match1 = qaRegex1.find(clean)
        val match2 = if (match1 == null) qaRegex2.find(clean) else null
        val match3 = if (match1 == null && match2 == null && clean.contains("say", ignoreCase = true)) qaRegex3.find(clean) else null

        val match = match1 ?: match2 ?: match3
        if (match != null) {
            trigger = match.groupValues[1].trim().removeSuffix("?").trim()
            response = match.groupValues[2].trim()
            cleanedFact = "When asked \"$trigger\", reply: \"$response\""
        } else {
            cleanedFact = clean.replaceFirstChar { if (it.isLowerCase()) it.titlecase(Locale.getDefault()) else it.toString() }
        }

        val item = MemoryItem(
            id = System.currentTimeMillis(),
            originalText = rawInput.trim(),
            cleanedFact = cleanedFact,
            trigger = trigger,
            response = response,
            timestamp = System.currentTimeMillis()
        )

        val existing = getAllMemories(context).toMutableList()
        if (trigger != null) {
            existing.removeAll { it.trigger?.equals(trigger, ignoreCase = true) == true }
        }
        existing.add(0, item)
        saveMemories(context, existing)

        return item
    }

    @Synchronized
    fun deleteMemory(context: Context, id: Long) {
        val existing = getAllMemories(context).toMutableList()
        existing.removeAll { it.id == id }
        saveMemories(context, existing)
    }

    @Synchronized
    fun clearAllMemories(context: Context) {
        saveMemories(context, emptyList())
    }

    /**
     * Checks if a question directly matches a stored trigger in memory.
     * Returns the stored response if found, or null otherwise.
     */
    fun findDirectAnswer(context: Context, rawQuery: String): String? {
        var query = rawQuery.lowercase(Locale.getDefault())
            .replace("?", "")
            .replace("!", "")
            .replace(".", "")
            .replace(",", "")
            .trim()

        val fillers = listOf("hey madhav", "ok madhav", "madhav", "hi madhav", "tell me", "can you tell me", "do you know")
        for (f in fillers) {
            if (query.startsWith(f)) {
                query = query.removePrefix(f).trim()
            }
            if (query.endsWith(f)) {
                query = query.removeSuffix(f).trim()
            }
        }

        val memories = getAllMemories(context)
        for (item in memories) {
            val trig = item.trigger?.lowercase(Locale.getDefault())
                ?.replace("?", "")
                ?.replace("!", "")
                ?.replace(".", "")
                ?.replace(",", "")
                ?.trim()

            if (trig != null && item.response != null) {
                if (query == trig) {
                    return item.response
                }
                if (query.contains(trig) || trig.contains(query)) {
                    return item.response
                }
                val simplifiedQuery = query.removePrefix("who is ").removePrefix("what is ").removePrefix("who's ").removePrefix("whats ").trim()
                val simplifiedTrig = trig.removePrefix("who is ").removePrefix("what is ").removePrefix("who's ").removePrefix("whats ").trim()
                if (simplifiedQuery.isNotBlank() && simplifiedQuery == simplifiedTrig) {
                    return item.response
                }
            }
        }
        return null
    }

    /**
     * Generates a context block for the Gemini system prompt containing all stored memories.
     */
    fun getMemoriesPrompt(context: Context): String {
        val memories = getAllMemories(context)
        if (memories.isEmpty()) return ""

        val sb = StringBuilder()
        sb.append("\n\nLONG-TERM MEMORY & USER-LEARNED INSTRUCTIONS:\n")
        sb.append("You possess a persistent long-term memory system. The user has explicitly taught you the following facts, preferences, and custom response rules:\n")
        memories.forEachIndexed { idx, item ->
            if (item.trigger != null && item.response != null) {
                sb.append("${idx + 1}. When the user asks \"${item.trigger}\" (or similar), you MUST answer: \"${item.response}\"\n")
            } else {
                sb.append("${idx + 1}. Fact: ${item.cleanedFact}\n")
            }
        }
        sb.append("CRITICAL: When the user's question relates to or triggers any of the above learned memories, you MUST honor and prioritize this stored memory over any other default knowledge!\n")
        return sb.toString()
    }
}
