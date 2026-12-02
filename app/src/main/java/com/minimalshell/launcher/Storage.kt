package com.minimalshell.launcher

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

data class TaskItem(
    val id: Long,
    val text: String,
    val done: Boolean = false,
    val scheduledAt: Long? = null,
    val allDay: Boolean = false
)
data class NoteItem(val id: Long, val text: String)

object IconFrameModes {
    const val FRAMELESS = "frameless"
    const val FRAMED = "framed"

    val ALL = listOf(
        FRAMELESS to "Floating (No Box)",
        FRAMED to "Framed Tile"
    )
}

class Storage(context: Context) {
    private val prefs = context.getSharedPreferences("minimalshell_prefs", Context.MODE_PRIVATE)

    var themeId: String
        get() = prefs.getString("theme_id", Themes.NOTHING_DOT.id) ?: Themes.NOTHING_DOT.id
        set(value) = prefs.edit().putString("theme_id", value).apply()

    var fontOverride: String
        get() {
            val raw = prefs.getString("font_override", FontOverrides.THEME) ?: FontOverrides.THEME
            return when (raw) {
                "sans" -> FontOverrides.OUTFIT
                "serif" -> FontOverrides.PLAYFAIR
                FontOverrides.THEME, FontOverrides.OUTFIT, FontOverrides.SPACE,
                FontOverrides.PLAYFAIR, FontOverrides.MONO, FontOverrides.CONDENSED,
                FontOverrides.PIXEL, FontOverrides.CUSTOM -> raw
                else -> FontOverrides.THEME
            }
        }
        set(value) = prefs.edit().putString("font_override", value).apply()

    var iconStyle: String
        get() {
            val raw = prefs.getString("icon_style", IconStyles.THEME) ?: IconStyles.THEME
            val valid = BuiltInIconStyle.values().map { it.id }.toSet() + IconStyles.THEME
            return when (raw) {
                "pixel" -> BuiltInIconStyle.PIXEL_24.id
                "line" -> BuiltInIconStyle.OUTLINE_TILE.id
                "dot" -> BuiltInIconStyle.MINIMAL_DOTS.id
                in valid -> raw
                else -> IconStyles.THEME
            }
        }
        set(value) = prefs.edit().putString("icon_style", value).apply()

    var iconShape: String
        get() = prefs.getString("icon_shape", IconShapes.THEME) ?: IconShapes.THEME
        set(value) = prefs.edit().putString("icon_shape", value).apply()

    var externalIconFrame: String
        get() = prefs.getString("ext_icon_frame", IconFrameModes.FRAMELESS) ?: IconFrameModes.FRAMELESS
        set(value) = prefs.edit().putString("ext_icon_frame", value).apply()

    var bgOpacity: Int
        get() = prefs.getInt("bg_opacity", 45).coerceIn(0, 100)
        set(value) = prefs.edit().putInt("bg_opacity", value.coerceIn(0, 100)).apply()

    var bgBlur: Int
        get() = prefs.getInt("bg_blur", 0).coerceIn(0, 25)
        set(value) = prefs.edit().putInt("bg_blur", value.coerceIn(0, 25)).apply()

    var bgLiquidGlass: Boolean
        get() = prefs.getBoolean("bg_liquid_glass", false)
        set(value) = prefs.edit().putBoolean("bg_liquid_glass", value).apply()

    var bgContrastMode: String
        get() {
            val raw = prefs.getString("bg_contrast_mode", BgContrastModes.AUTO) ?: BgContrastModes.AUTO
            return when (raw) {
                BgContrastModes.AUTO, BgContrastModes.LIGHT_TEXT, BgContrastModes.DARK_TEXT -> raw
                else -> BgContrastModes.AUTO
            }
        }
        set(value) = prefs.edit().putString("bg_contrast_mode", value).apply()

    var clock24h: Boolean
        get() = prefs.getBoolean("clock_24h", true)
        set(value) = prefs.edit().putBoolean("clock_24h", value).apply()

    var hideStatusBar: Boolean
        get() = prefs.getBoolean("hide_status_bar", false)
        set(value) = prefs.edit().putBoolean("hide_status_bar", value).apply()

    var doubleTapCommandEnabled: Boolean
        get() = prefs.getBoolean("double_tap_command", true)
        set(value) = prefs.edit().putBoolean("double_tap_command", value).apply()

    var homeGridColumns: Int
        get() = prefs.getInt("home_grid_columns", 4).coerceIn(3, 4)
        set(value) = prefs.edit().putInt("home_grid_columns", value.coerceIn(3, 4)).apply()

    var frictionEnabled: Boolean
        get() = prefs.getBoolean("friction_enabled", false)
        set(value) = prefs.edit().putBoolean("friction_enabled", value).apply()

    var directCallEnabled: Boolean
        get() = prefs.getBoolean("direct_call_enabled", false)
        set(value) = prefs.edit().putBoolean("direct_call_enabled", value).apply()

    var autoLaunchEnabled: Boolean
        get() = prefs.getBoolean("auto_launch_enabled", false)
        set(value) = prefs.edit().putBoolean("auto_launch_enabled", value).apply()

    var seededDefaults: Boolean
        get() = prefs.getBoolean("seeded_defaults", false)
        set(value) = prefs.edit().putBoolean("seeded_defaults", value).apply()

    var focusEndTimeMillis: Long
        get() = prefs.getLong("focus_end_time", 0L)
        set(value) = prefs.edit().putLong("focus_end_time", value).apply()

    fun getThemeIconPack(themeId: String): String? {
        val map = getJsonStringMap("theme_icon_packs")
        return map[themeId]?.takeIf { it.isNotBlank() }
    }

    fun setThemeIconPack(themeId: String, packPackage: String?) {
        val map = getJsonStringMap("theme_icon_packs")
        if (packPackage.isNullOrBlank()) map.remove(themeId) else map[themeId] = packPackage
        saveJsonStringMap("theme_icon_packs", map)
    }

    fun getThemeTintExternal(themeId: String): Boolean {
        val map = getJsonStringMap("theme_icon_tints")
        return map[themeId]?.toBooleanStrictOrNull() ?: true
    }

    fun setThemeTintExternal(themeId: String, tint: Boolean) {
        val map = getJsonStringMap("theme_icon_tints")
        map[themeId] = tint.toString()
        saveJsonStringMap("theme_icon_tints", map)
    }

    fun getCustomExternalIcons(): MutableMap<String, String> = getJsonStringMap("custom_ext_icons")

    fun setCustomExternalIcon(packPkg: String, appPkg: String, drawableName: String?) {
        val map = getJsonStringMap("custom_ext_icons")
        val key = "$packPkg|$appPkg"
        if (drawableName.isNullOrBlank()) map.remove(key) else map[key] = drawableName
        saveJsonStringMap("custom_ext_icons", map)
    }

    private fun getJsonStringMap(prefKey: String): MutableMap<String, String> {
        val raw = prefs.getString(prefKey, "{}") ?: "{}"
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

    private fun saveJsonStringMap(prefKey: String, map: Map<String, String>) {
        val obj = JSONObject()
        map.forEach { (k, v) -> obj.put(k, v) }
        prefs.edit().putString(prefKey, obj.toString()).apply()
    }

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

    fun getCustomLabels(): MutableMap<String, String> = getJsonStringMap("custom_labels")

    fun setCustomLabel(packageName: String, customLabel: String?) {
        val map = getCustomLabels()
        if (customLabel.isNullOrBlank()) map.remove(packageName) else map[packageName] = customLabel.trim()
        saveJsonStringMap("custom_labels", map)
    }

    fun getCustomIcons(): MutableMap<String, String> = getJsonStringMap("custom_icons")

    fun setCustomIcon(packageName: String, iconId: String?) {
        val map = getCustomIcons()
        if (iconId.isNullOrBlank()) map.remove(packageName) else map[packageName] = iconId
        saveJsonStringMap("custom_icons", map)
    }

    fun getTasks(): MutableList<TaskItem> {
        val raw = prefs.getString("tasks_json", "[]") ?: "[]"
        val out = mutableListOf<TaskItem>()
        runCatching {
            val arr = JSONArray(raw)
            for (i in 0 until arr.length()) {
                val obj = arr.getJSONObject(i)
                val sched = if (obj.has("scheduledAt") && !obj.isNull("scheduledAt")) {
                    obj.optLong("scheduledAt", 0L).takeIf { it > 0L }
                } else null
                out.add(
                    TaskItem(
                        id = obj.getLong("id"),
                        text = obj.getString("text"),
                        done = obj.optBoolean("done", false),
                        scheduledAt = sched,
                        allDay = obj.optBoolean("allDay", false)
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
                if (it.scheduledAt != null) put("scheduledAt", it.scheduledAt)
                if (it.allDay) put("allDay", true)
            })
        }
        prefs.edit().putString("tasks_json", arr.toString()).apply()
    }

    fun addTask(text: String, scheduledAt: Long? = null, allDay: Boolean = false): TaskItem {
        val list = getTasks()
        val item = TaskItem(
            id = System.currentTimeMillis(),
            text = text.trim(),
            done = false,
            scheduledAt = scheduledAt,
            allDay = allDay
        )
        list.add(0, item)
        saveTasks(list)
        return item
    }

    fun updateTask(id: Long, newText: String, scheduledAt: Long?, allDay: Boolean) {
        val trimmed = newText.trim()
        if (trimmed.isEmpty()) return
        val list = getTasks().map {
            if (it.id == id) it.copy(text = trimmed, scheduledAt = scheduledAt, allDay = allDay) else it
        }
        saveTasks(list)
    }

    fun updateTaskSchedule(id: Long, scheduledAt: Long?, allDay: Boolean) {
        val list = getTasks().map {
            if (it.id == id) it.copy(scheduledAt = scheduledAt, allDay = allDay) else it
        }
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

    fun updateNote(id: Long, newText: String) {
        val trimmed = newText.trim()
        if (trimmed.isEmpty()) return
        val list = getNotes().map {
            if (it.id == id) it.copy(text = trimmed) else it
        }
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
            put("version", 5)
            put("theme_id", themeId)
            put("font_override", fontOverride)
            put("icon_style", iconStyle)
            put("icon_shape", iconShape)
            put("ext_icon_frame", externalIconFrame)
            put("bg_opacity", bgOpacity)
            put("bg_blur", bgBlur)
            put("bg_liquid_glass", bgLiquidGlass)
            put("bg_contrast_mode", bgContrastMode)
            put("clock_24h", clock24h)
            put("hide_status_bar", hideStatusBar)
            put("double_tap_command", doubleTapCommandEnabled)
            put("home_grid_columns", homeGridColumns)
            put("friction_enabled", frictionEnabled)
            put("direct_call_enabled", directCallEnabled)
            put("auto_launch_enabled", autoLaunchEnabled)
            put("theme_icon_packs", JSONObject(prefs.getString("theme_icon_packs", "{}") ?: "{}"))
            put("theme_icon_tints", JSONObject(prefs.getString("theme_icon_tints", "{}") ?: "{}"))
            put("pinned_packages", JSONArray(prefs.getString("pinned_packages", "[]") ?: "[]"))
            put("hidden_packages", JSONArray(prefs.getString("hidden_packages", "[]") ?: "[]"))
            put("muted_hub_packages", JSONArray(prefs.getString("muted_hub_packages", "[]") ?: "[]"))
            put("custom_labels", JSONObject(prefs.getString("custom_labels", "{}") ?: "{}"))
            put("custom_icons", JSONObject(prefs.getString("custom_icons", "{}") ?: "{}"))
            put("custom_ext_icons", JSONObject(prefs.getString("custom_ext_icons", "{}") ?: "{}"))
            put("tasks_json", JSONArray(prefs.getString("tasks_json", "[]") ?: "[]"))
            put("notes_json", JSONArray(prefs.getString("notes_json", "[]") ?: "[]"))
        }
        return root.toString(2)
    }

    fun importBackupJson(raw: String): Boolean = runCatching {
        val obj = JSONObject(raw)
        val knownKeys = listOf(
            "version", "theme_id", "font_override", "icon_style", "icon_shape",
            "bg_opacity", "bg_blur", "bg_liquid_glass", "bg_contrast_mode",
            "pinned_packages", "hidden_packages", "tasks_json", "notes_json"
        )
        if (knownKeys.none { obj.has(it) }) return@runCatching false
        val editor = prefs.edit()
        if (obj.has("theme_id")) editor.putString("theme_id", obj.getString("theme_id"))
        if (obj.has("font_override")) editor.putString("font_override", obj.getString("font_override"))
        if (obj.has("icon_style")) editor.putString("icon_style", obj.getString("icon_style"))
        if (obj.has("icon_shape")) editor.putString("icon_shape", obj.getString("icon_shape"))
        if (obj.has("ext_icon_frame")) editor.putString("ext_icon_frame", obj.getString("ext_icon_frame"))
        if (obj.has("bg_opacity")) editor.putInt("bg_opacity", obj.getInt("bg_opacity").coerceIn(0, 100))
        if (obj.has("bg_blur")) editor.putInt("bg_blur", obj.getInt("bg_blur").coerceIn(0, 25))
        if (obj.has("bg_liquid_glass")) editor.putBoolean("bg_liquid_glass", obj.getBoolean("bg_liquid_glass"))
        if (obj.has("bg_contrast_mode")) editor.putString("bg_contrast_mode", obj.getString("bg_contrast_mode"))
        if (obj.has("clock_24h")) editor.putBoolean("clock_24h", obj.getBoolean("clock_24h"))
        if (obj.has("hide_status_bar")) editor.putBoolean("hide_status_bar", obj.getBoolean("hide_status_bar"))
        if (obj.has("double_tap_command")) editor.putBoolean("double_tap_command", obj.getBoolean("double_tap_command"))
        if (obj.has("home_grid_columns")) editor.putInt("home_grid_columns", obj.getInt("home_grid_columns"))
        if (obj.has("friction_enabled")) editor.putBoolean("friction_enabled", obj.getBoolean("friction_enabled"))
        if (obj.has("direct_call_enabled")) editor.putBoolean("direct_call_enabled", obj.getBoolean("direct_call_enabled"))
        if (obj.has("auto_launch_enabled")) editor.putBoolean("auto_launch_enabled", obj.getBoolean("auto_launch_enabled"))
        if (obj.has("theme_icon_packs")) editor.putString("theme_icon_packs", obj.getJSONObject("theme_icon_packs").toString())
        if (obj.has("theme_icon_tints")) editor.putString("theme_icon_tints", obj.getJSONObject("theme_icon_tints").toString())
        if (obj.has("pinned_packages")) editor.putString("pinned_packages", obj.getJSONArray("pinned_packages").toString())
        if (obj.has("hidden_packages")) editor.putString("hidden_packages", obj.getJSONArray("hidden_packages").toString())
        if (obj.has("muted_hub_packages")) editor.putString("muted_hub_packages", obj.getJSONArray("muted_hub_packages").toString())
        if (obj.has("custom_labels")) editor.putString("custom_labels", obj.getJSONObject("custom_labels").toString())
        if (obj.has("custom_icons")) editor.putString("custom_icons", obj.getJSONObject("custom_icons").toString())
        if (obj.has("custom_ext_icons")) editor.putString("custom_ext_icons", obj.getJSONObject("custom_ext_icons").toString())
        if (obj.has("tasks_json")) editor.putString("tasks_json", obj.getJSONArray("tasks_json").toString())
        if (obj.has("notes_json")) editor.putString("notes_json", obj.getJSONArray("notes_json").toString())
        editor.putBoolean("seeded_defaults", true)
        editor.apply()
        true
    }.getOrDefault(false)
}
