package com.saura.madhav

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID

data class ChatSession(
    val id: String = UUID.randomUUID().toString(),
    var title: String = "New Chat",
    var updatedAt: Long = System.currentTimeMillis(),
    var folder: String = "Recent",
    val messages: MutableList<ChatInteraction> = mutableListOf()
) {
    fun toJson(): JSONObject {
        val json = JSONObject()
        json.put("id", id)
        json.put("title", title)
        json.put("updatedAt", updatedAt)
        json.put("folder", folder)
        val arr = JSONArray()
        messages.forEach { msg ->
            val msgJson = JSONObject()
            msgJson.put("id", msg.id)
            msgJson.put("query", msg.query)
            msg.response?.let { res ->
                val resJson = JSONObject()
                resJson.put("spokenText", res.spokenText)
                resJson.put("displayText", res.displayText)
                resJson.put("grammarTip", res.grammarTip ?: "")
                resJson.put("isMath", res.isMath)
                resJson.put("isSong", res.isSong)
                res.songTitle?.let { resJson.put("songTitle", it) }
                res.movieName?.let { resJson.put("movieName", it) }
                if (res.sources.isNotEmpty()) {
                    val sourcesArr = JSONArray()
                    res.sources.forEach { s ->
                        sourcesArr.put(
                            JSONObject().apply {
                                put("title", s.title)
                                put("snippet", s.snippet)
                                put("url", s.url)
                                put("sourceName", s.sourceName)
                                s.publishedDate?.let { put("publishedDate", it) }
                            }
                        )
                    }
                    resJson.put("sources", sourcesArr)
                }
                msgJson.put("response", resJson)
            }
            arr.put(msgJson)
        }
        json.put("messages", arr)
        return json
    }

    companion object {
        fun fromJson(json: JSONObject): ChatSession {
            val id = json.optString("id", UUID.randomUUID().toString())
            val title = json.optString("title", "New Chat")
            val updatedAt = json.optLong("updatedAt", System.currentTimeMillis())
            val folder = json.optString("folder", "Recent")
            val arr = json.optJSONArray("messages") ?: JSONArray()
            val list = mutableListOf<ChatInteraction>()
            for (i in 0 until arr.length()) {
                val item = arr.optJSONObject(i) ?: continue
                val msgId = item.optLong("id", System.currentTimeMillis())
                val query = item.optString("query", "")
                val resObj = item.optJSONObject("response")
                val response = if (resObj != null) {
                    val sourcesArr = resObj.optJSONArray("sources")
                    val sourcesList = mutableListOf<WebSearchResult>()
                    if (sourcesArr != null) {
                        for (sIdx in 0 until sourcesArr.length()) {
                            val sObj = sourcesArr.optJSONObject(sIdx) ?: continue
                            val sUrl = sObj.optString("url", "")
                            val sTitle = sObj.optString("title", "")
                            if (sUrl.isNotBlank() && sTitle.isNotBlank()) {
                                sourcesList.add(
                                    WebSearchResult(
                                        title = sTitle,
                                        snippet = sObj.optString("snippet", ""),
                                        url = sUrl,
                                        sourceName = sObj.optString("sourceName", "Web"),
                                        publishedDate = sObj.optString("publishedDate", "").takeIf { it.isNotBlank() }
                                    )
                                )
                            }
                        }
                    }
                    MadhavResponse(
                        spokenText = resObj.optString("spokenText", ""),
                        displayText = resObj.optString("displayText", ""),
                        grammarTip = resObj.optString("grammarTip").takeIf { !it.isNullOrBlank() },
                        isMath = resObj.optBoolean("isMath", false),
                        isSong = resObj.optBoolean("isSong", false),
                        songTitle = resObj.optString("songTitle").takeIf { !it.isNullOrBlank() },
                        movieName = resObj.optString("movieName").takeIf { !it.isNullOrBlank() },
                        sources = sourcesList
                    )
                } else null
                list.add(ChatInteraction(msgId, query, response))
            }
            return ChatSession(id, title, updatedAt, folder, list)
        }
    }
}

object ChatStorage {
    private const val PREFS_NAME = "madhav_chat_storage"
    private const val KEY_LAST_ACTIVE_ID = "last_active_session_id"
    private const val KEY_FOLDERS = "custom_folders"
    private const val CHATS_DIR_NAME = "madhav_chats"

    private fun getChatsDir(context: Context): File {
        val dir = File(context.filesDir, CHATS_DIR_NAME)
        if (!dir.exists()) dir.mkdirs()
        return dir
    }

    fun getAllSessions(context: Context): List<ChatSession> {
        val dir = getChatsDir(context)
        val files = dir.listFiles { file -> file.extension == "json" } ?: return emptyList()
        val sessions = mutableListOf<ChatSession>()
        for (file in files) {
            try {
                val content = file.readText()
                val json = JSONObject(content)
                sessions.add(ChatSession.fromJson(json))
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }
        return sessions.sortedByDescending { it.updatedAt }
    }

    fun loadSession(context: Context, id: String): ChatSession? {
        val file = File(getChatsDir(context), "$id.json")
        if (!file.exists()) return null
        return try {
            val content = file.readText()
            ChatSession.fromJson(JSONObject(content))
        } catch (e: Exception) {
            e.printStackTrace()
            null
        }
    }

    fun saveSession(context: Context, session: ChatSession) {
        try {
            session.updatedAt = System.currentTimeMillis()
            val file = File(getChatsDir(context), "${session.id}.json")
            file.writeText(session.toJson().toString())
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    fun deleteSession(context: Context, id: String) {
        try {
            val file = File(getChatsDir(context), "$id.json")
            if (file.exists()) file.delete()
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    fun getLastActiveSessionId(context: Context): String? {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        return prefs.getString(KEY_LAST_ACTIVE_ID, null)
    }

    fun setLastActiveSessionId(context: Context, id: String) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit().putString(KEY_LAST_ACTIVE_ID, id).apply()
    }

    fun createNewSession(context: Context, initialTitle: String = "New Chat", folder: String = "Recent"): ChatSession {
        val session = ChatSession(
            id = UUID.randomUUID().toString(),
            title = initialTitle,
            updatedAt = System.currentTimeMillis(),
            folder = folder
        )
        saveSession(context, session)
        setLastActiveSessionId(context, session.id)
        return session
    }

    fun getFolders(context: Context): List<String> {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val defaultFolders = setOf("Recent", "Favorites", "Studies", "Work")
        val saved = prefs.getStringSet(KEY_FOLDERS, defaultFolders) ?: defaultFolders
        val list = mutableListOf("All")
        if (saved.contains("Recent")) list.add("Recent")
        if (saved.contains("Favorites")) list.add("Favorites")
        saved.filter { it != "Recent" && it != "Favorites" }.sorted().forEach { list.add(it) }
        return list
    }

    fun addFolder(context: Context, folderName: String) {
        val cleanName = folderName.trim()
        if (cleanName.isBlank()) return
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val current = prefs.getStringSet(KEY_FOLDERS, setOf("Recent", "Favorites", "Studies", "Work"))?.toMutableSet() ?: mutableSetOf()
        current.add(cleanName)
        prefs.edit().putStringSet(KEY_FOLDERS, current).apply()
    }

    fun updateSessionFolder(context: Context, sessionId: String, folderName: String) {
        val session = loadSession(context, sessionId) ?: return
        session.folder = folderName
        saveSession(context, session)
    }

    fun updateSessionTitle(context: Context, sessionId: String, newTitle: String) {
        val session = loadSession(context, sessionId) ?: return
        session.title = newTitle.trim()
        saveSession(context, session)
    }

    private const val KEY_AUTO_DELETE_48H = "auto_delete_48h"

    fun isAutoDelete48hEnabled(context: Context): Boolean {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        return prefs.getBoolean(KEY_AUTO_DELETE_48H, true)
    }

    fun setAutoDelete48hEnabled(context: Context, enabled: Boolean) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit().putBoolean(KEY_AUTO_DELETE_48H, enabled).apply()
    }

    fun cleanOldSessions(context: Context) {
        if (!isAutoDelete48hEnabled(context)) return
        val cutoff = System.currentTimeMillis() - (48 * 60 * 60 * 1000L)
        val sessions = getAllSessions(context)
        for (session in sessions) {
            if (session.folder != "Favorites" && session.updatedAt < cutoff) {
                deleteSession(context, session.id)
            }
        }
    }

    fun formatTimestamp(epochMs: Long): String {
        val now = System.currentTimeMillis()
        val diff = now - epochMs
        return when {
            diff < 24 * 60 * 60 * 1000 -> {
                val sdf = SimpleDateFormat("h:mm a", Locale.getDefault())
                sdf.format(Date(epochMs))
            }
            diff < 48 * 60 * 60 * 1000 -> "Yesterday"
            else -> {
                val sdf = SimpleDateFormat("MMM d", Locale.getDefault())
                sdf.format(Date(epochMs))
            }
        }
    }
}
