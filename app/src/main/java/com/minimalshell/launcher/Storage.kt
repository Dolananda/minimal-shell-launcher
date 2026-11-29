package com.minimalshell.launcher

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

data class TaskItem(val id: Long, val text: String, val done: Boolean = false)
data class NoteItem(val id: Long, val text: String)

class Storage(context: Context) {
    private val prefs = context.getSharedPreferences("minimalshell_prefs", Context.MODE_PRIVATE)

    var themeId: String
        get() = prefs.getString("theme_id", Themes.PHOSPHOR_CRT.id) ?: Themes.PHOSPHOR_CRT.id
        set(value) = prefs.edit().putString("theme_id", value).apply()

    var fontOverride: String
        get() = prefs.getString("font_override", FontOverrides.THEME) ?: FontOverrides.THEME
        set(value) = prefs.edit().putString("font_override", value).apply()

    var iconStyle: String
        get() {
            val raw = prefs.getString("icon_style", IconStyles.THEME) ?: IconStyles.THEME
            return if (raw in setOf(IconStyles.THEME, IconStyles.PIXEL, IconStyles.DOT_MATRIX, IconStyles.LINE)) {
                raw
            } else {
                IconStyles.THEME
            }
        }
        set(value) = prefs.edit().putString("icon_style", value).apply()

    var clock24h: Boolean
        get() = prefs.getBoolean("clock_24h", true)
        set(value) = prefs.edit().putBoolean("clock_24h", value).apply()

    var homeGridColumns: Int
        get() = prefs.getInt("home_grid_columns", 4).coerceIn(3, 4)
        set(value) = prefs.edit().putInt("home_grid_columns", value.coerceIn(3, 4)).apply()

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

    fun getCustomIcons(): MutableMap<String, String> {
        val raw = prefs.getString("custom_icons", "{}") ?: "{}"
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

    fun setCustomIcon(packageName: String, iconId: String?) {
        val map = getCustomIcons()
        if (iconId.isNullOrBlank()) {
            map.remove(packageName)
        } else {
            map[packageName] = iconId
        }
        val obj = JSONObject()
        map.forEach { (k, v) -> obj.put(k, v) }
        prefs.edit().putString("custom_icons", obj.toString()).apply()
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

    fun getCachedApps(): List<AppEntry> {
        val raw = prefs.getString("cached_apps_json", "[]") ?: "[]"
        val out = mutableListOf<AppEntry>()
        runCatching {
            val arr = JSONArray(raw)
            for (i in 0 until arr.length()) {
                val obj = arr.getJSONObject(i)
                out.add(
                    AppEntry(
                        label = obj.getString("l"),
                        originalLabel = obj.optString("o", obj.getString("l")),
                        packageName = obj.getString("p"),
                        activityName = obj.getString("a")
                    )
                )
            }
        }
        return out
    }

    fun saveCachedApps(apps: List<AppEntry>) {
        val arr = JSONArray()
        apps.forEach {
            arr.put(JSONObject().apply {
                put("l", it.label)
                put("o", it.originalLabel)
                put("p", it.packageName)
                put("a", it.activityName)
            })
        }
        prefs.edit().putString("cached_apps_json", arr.toString()).apply()
    }

    fun dateKey(timeMillis: Long = System.currentTimeMillis()): String =
        SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date(timeMillis))

    fun incrementUnlocks() {
        val cal = Calendar.getInstance()
        val dk = dateKey(cal.timeInMillis)
        val hour = cal.get(Calendar.HOUR_OF_DAY).coerceIn(0, 23)
        incrementHourly("hourly_unlocks_$dk", hour)
        val totalKey = "stat_unlocks_$dk"
        prefs.edit().putInt(totalKey, prefs.getInt(totalKey, 0) + 1).apply()
    }

    fun incrementLaunches() {
        val key = "stat_launches_${dateKey()}"
        prefs.edit().putInt(key, prefs.getInt(key, 0) + 1).apply()
    }

    fun incrementPausedAvoided() {
        val dk = dateKey()
        val key = "stat_avoided_$dk"
        prefs.edit().putInt(key, prefs.getInt(key, 0) + 1).apply()
    }

    fun getUnlocksForDate(dk: String): Int = prefs.getInt("stat_unlocks_$dk", 0)
    fun getAvoidedForDate(dk: String): Int = prefs.getInt("stat_avoided_$dk", 0)

    fun getHourlyUnlocks(dk: String): IntArray {
        val out = IntArray(24)
        val raw = prefs.getString("hourly_unlocks_$dk", null) ?: return out
        val parts = raw.split(",")
        for (i in 0 until minOf(24, parts.size)) {
            out[i] = parts[i].toIntOrNull() ?: 0
        }
        return out
    }

    private fun incrementHourly(key: String, hour: Int) {
        val arr = IntArray(24)
        val raw = prefs.getString(key, null)
        if (raw != null) {
            val parts = raw.split(",")
            for (i in 0 until minOf(24, parts.size)) {
                arr[i] = parts[i].toIntOrNull() ?: 0
            }
        }
        arr[hour]++
        prefs.edit().putString(key, arr.joinToString(",")).apply()
    }

    fun exportBackupJson(): String {
        val root = JSONObject().apply {
            put("version", 2)
            put("theme_id", themeId)
            put("font_override", fontOverride)
            put("icon_style", iconStyle)
            put("clock_24h", clock24h)
            put("home_grid_columns", homeGridColumns)
            put("friction_enabled", frictionEnabled)
            put("direct_call_enabled", directCallEnabled)
            put("auto_launch_enabled", autoLaunchEnabled)
            put("pinned_packages", JSONArray(prefs.getString("pinned_packages", "[]") ?: "[]"))
            put("hidden_packages", JSONArray(prefs.getString("hidden_packages", "[]") ?: "[]"))
            put("muted_hub_packages", JSONArray(prefs.getString("muted_hub_packages", "[]") ?: "[]"))
            put("custom_labels", JSONObject(prefs.getString("custom_labels", "{}") ?: "{}"))
            put("custom_icons", JSONObject(prefs.getString("custom_icons", "{}") ?: "{}"))
            put("tasks_json", JSONArray(prefs.getString("tasks_json", "[]") ?: "[]"))
            put("notes_json", JSONArray(prefs.getString("notes_json", "[]") ?: "[]"))
        }
        return root.toString(2)
    }

    fun importBackupJson(raw: String): Boolean = runCatching {
        val obj = JSONObject(raw)
        val editor = prefs.edit()
        if (obj.has("theme_id")) editor.putString("theme_id", obj.getString("theme_id"))
        if (obj.has("font_override")) editor.putString("font_override", obj.getString("font_override"))
        if (obj.has("icon_style")) editor.putString("icon_style", obj.getString("icon_style"))
        if (obj.has("clock_24h")) editor.putBoolean("clock_24h", obj.getBoolean("clock_24h"))
        if (obj.has("home_grid_columns")) editor.putInt("home_grid_columns", obj.getInt("home_grid_columns"))
        if (obj.has("friction_enabled")) editor.putBoolean("friction_enabled", obj.getBoolean("friction_enabled"))
        if (obj.has("direct_call_enabled")) editor.putBoolean("direct_call_enabled", obj.getBoolean("direct_call_enabled"))
        if (obj.has("auto_launch_enabled")) editor.putBoolean("auto_launch_enabled", obj.getBoolean("auto_launch_enabled"))
        if (obj.has("pinned_packages")) editor.putString("pinned_packages", obj.getJSONArray("pinned_packages").toString())
        if (obj.has("hidden_packages")) editor.putString("hidden_packages", obj.getJSONArray("hidden_packages").toString())
        if (obj.has("muted_hub_packages")) editor.putString("muted_hub_packages", obj.getJSONArray("muted_hub_packages").toString())
        if (obj.has("custom_labels")) editor.putString("custom_labels", obj.getJSONObject("custom_labels").toString())
        if (obj.has("custom_icons")) editor.putString("custom_icons", obj.getJSONObject("custom_icons").toString())
        if (obj.has("tasks_json")) editor.putString("tasks_json", obj.getJSONArray("tasks_json").toString())
        if (obj.has("notes_json")) editor.putString("notes_json", obj.getJSONArray("notes_json").toString())
        editor.putBoolean("seeded_defaults", true)
        editor.apply()
        true
    }.getOrDefault(false)
}
