package com.minimalshell.launcher

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class TaskItem(val id: Long, val text: String, val done: Boolean = false)
data class NoteItem(val id: Long, val text: String)

class Storage(context: Context) {
    private val prefs = context.getSharedPreferences("minimalshell_prefs", Context.MODE_PRIVATE)

    var themeId: String
        get() = prefs.getString("theme_id", Themes.MINIMAL_DARK.id) ?: Themes.MINIMAL_DARK.id
        set(value) = prefs.edit().putString("theme_id", value).apply()

    var frictionEnabled: Boolean
        get() = prefs.getBoolean("friction_enabled", true)
        set(value) = prefs.edit().putBoolean("friction_enabled", value).apply()

    var directCallEnabled: Boolean
        get() = prefs.getBoolean("direct_call_enabled", true)
        set(value) = prefs.edit().putBoolean("direct_call_enabled", value).apply()

    var autoLaunchEnabled: Boolean
        get() = prefs.getBoolean("auto_launch_enabled", true)
        set(value) = prefs.edit().putBoolean("auto_launch_enabled", value).apply()

    var seededDefaults: Boolean
        get() = prefs.getBoolean("seeded_defaults", false)
        set(value) = prefs.edit().putBoolean("seeded_defaults", value).apply()

    var focusEndTimeMillis: Long
        get() = prefs.getLong("focus_end_time", 0L)
        set(value) = prefs.edit().putLong("focus_end_time", value).apply()

    fun getPinnedPackages(): MutableList<String> {
        val raw = prefs.getString("pinned_packages", "[]") ?: "[]"
        val out = mutableListOf<String>()
        runCatching {
            val arr = JSONArray(raw)
            for (i in 0 until arr.length()) out.add(arr.getString(i))
        }
        return out
    }

    fun savePinnedPackages(packages: List<String>) {
        val arr = JSONArray()
        packages.distinct().forEach { arr.put(it) }
        prefs.edit().putString("pinned_packages", arr.toString()).apply()
    }

    fun getHiddenPackages(): MutableSet<String> {
        val raw = prefs.getString("hidden_packages", "[]") ?: "[]"
        val out = mutableSetOf<String>()
        runCatching {
            val arr = JSONArray(raw)
            for (i in 0 until arr.length()) out.add(arr.getString(i))
        }
        return out
    }

    fun saveHiddenPackages(packages: Set<String>) {
        val arr = JSONArray()
        packages.forEach { arr.put(it) }
        prefs.edit().putString("hidden_packages", arr.toString()).apply()
    }

    fun getMutedHubPackages(): MutableSet<String> {
        val raw = prefs.getString("muted_hub_packages", "[]") ?: "[]"
        val out = mutableSetOf<String>()
        runCatching {
            val arr = JSONArray(raw)
            for (i in 0 until arr.length()) out.add(arr.getString(i))
        }
        return out
    }

    fun saveMutedHubPackages(packages: Set<String>) {
        val arr = JSONArray()
        packages.forEach { arr.put(it) }
        prefs.edit().putString("muted_hub_packages", arr.toString()).apply()
    }

    fun getCustomLabels(): MutableMap<String, String> {
        val raw = prefs.getString("custom_labels", "{}") ?: "{}"
        val out = mutableMapOf<String, String>()
        runCatching {
            val obj = JSONObject(raw)
            val keys = obj.keys()
            while (keys.hasNext()) {
                val k = keys.next()
                out[k] = obj.getString(k)
            }
        }
        return out
    }

    fun setCustomLabel(packageName: String, customLabel: String?) {
        val map = getCustomLabels()
        if (customLabel.isNullOrBlank()) {
            map.remove(packageName)
        } else {
            map[packageName] = customLabel.trim()
        }
        val obj = JSONObject()
        map.forEach { (k, v) -> obj.put(k, v) }
        prefs.edit().putString("custom_labels", obj.toString()).apply()
    }

    fun getTasks(): MutableList<TaskItem> {
        val raw = prefs.getString("tasks_json", "[]") ?: "[]"
        val out = mutableListOf<TaskItem>()
        runCatching {
            val arr = JSONArray(raw)
            for (i in 0 until arr.length()) {
                val obj = arr.getJSONObject(i)
                out.add(
                    TaskItem(
                        id = obj.getLong("id"),
                        text = obj.getString("text"),
                        done = obj.optBoolean("done", false)
                    )
                )
            }
        }
        return out
    }

    fun saveTasks(tasks: List<TaskItem>) {
        val arr = JSONArray()
        tasks.forEach {
            arr.put(JSONObject().apply {
                put("id", it.id)
                put("text", it.text)
                put("done", it.done)
            })
        }
        prefs.edit().putString("tasks_json", arr.toString()).apply()
    }

    fun addTask(text: String) {
        val list = getTasks()
        list.add(0, TaskItem(System.currentTimeMillis(), text.trim(), false))
        saveTasks(list)
    }

    fun toggleTask(id: Long) {
        val list = getTasks().map { if (it.id == id) it.copy(done = !it.done) else it }
        saveTasks(list)
    }

    fun deleteTask(id: Long) {
        saveTasks(getTasks().filterNot { it.id == id })
    }

    fun getNotes(): MutableList<NoteItem> {
        val raw = prefs.getString("notes_json", "[]") ?: "[]"
        val out = mutableListOf<NoteItem>()
        runCatching {
            val arr = JSONArray(raw)
            for (i in 0 until arr.length()) {
                val obj = arr.getJSONObject(i)
                out.add(NoteItem(obj.getLong("id"), obj.getString("text")))
            }
        }
        return out
    }

    fun saveNotes(notes: List<NoteItem>) {
        val arr = JSONArray()
        notes.forEach {
            arr.put(JSONObject().apply {
                put("id", it.id)
                put("text", it.text)
            })
        }
        prefs.edit().putString("notes_json", arr.toString()).apply()
    }

    fun addNote(text: String) {
        val list = getNotes()
        list.add(0, NoteItem(System.currentTimeMillis(), text.trim()))
        saveNotes(list)
    }

    fun deleteNote(id: Long) {
        saveNotes(getNotes().filterNot { it.id == id })
    }

    private fun todayKey(): String = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())

    fun incrementUnlocks() = incrementStat("unlocks")
    fun incrementLaunches() = incrementStat("launches")
    fun incrementPausedAvoided() = incrementStat("avoided")

    fun getUnlocksToday(): Int = prefs.getInt("stat_unlocks_${todayKey()}", 0)
    fun getLaunchesToday(): Int = prefs.getInt("stat_launches_${todayKey()}", 0)
    fun getAvoidedToday(): Int = prefs.getInt("stat_avoided_${todayKey()}", 0)

    private fun incrementStat(name: String) {
        val key = "stat_${name}_${todayKey()}"
        prefs.edit().putInt(key, prefs.getInt(key, 0) + 1).apply()
    }
}
