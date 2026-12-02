package com.minimalshell.launcher

import java.util.Locale
import kotlin.math.floor

enum class QuickSettingTarget(val label: String) {
    WIFI("Wi-Fi Settings"),
    BLUETOOTH("Bluetooth Settings"),
    SOUND("Sound & DND Settings")
}

sealed class CommandAction {
    data class AddTask(val text: String) : CommandAction()
    data class AddNote(val text: String) : CommandAction()
    data class SetTimer(val seconds: Int, val label: String) : CommandAction()
    data class StartFocus(val minutes: Int) : CommandAction()
    object StopFocus : CommandAction()
    data class SetAlarm(val hour: Int, val minute: Int, val label: String) : CommandAction()
    data class Call(val target: String) : CommandAction()
    data class Message(val target: String, val body: String) : CommandAction()
    data class WhatsApp(val target: String, val body: String) : CommandAction()
    data class MapSearch(val query: String) : CommandAction()
    object ToggleTorch : CommandAction()
    data class OpenQuickSetting(val target: QuickSettingTarget) : CommandAction()
    data class WebSearch(val query: String) : CommandAction()
    data class MathResult(val expression: String, val result: String) : CommandAction()
    object OpenHub : CommandAction()
    object OpenCalendar : CommandAction()
    object OpenInsights : CommandAction()
    object OpenSettings : CommandAction()
    object ToggleLiquidGlass : CommandAction()
    object PickBackground : CommandAction()
    data class SetBgBlur(val level: Int) : CommandAction()
    data class SetBgOpacity(val percent: Int) : CommandAction()
    data class IncompleteCommand(val hint: String) : CommandAction()
    data class SearchApp(val query: String) : CommandAction()
}

object CommandEngine {

    private val keywordPrefixes = listOf(
        "todo", "note", "timer", "alarm", "call", "msg", "wa",
        "map", "maps", "web", "focus", "pomo", "torch", "flash",
        "wifi", "bt", "bluetooth", "dnd", "sound", "hub", "insights", "stats", "timeline", "schedule", "glass", "bg", "wallpaper", "blur", "opacity"
    )

    fun isCommandKeywordPrefix(query: String): Boolean {
        val q = query.trim().lowercase(Locale.US)
        if (q.isEmpty()) return false
        return keywordPrefixes.any { it.startsWith(q) }
    }

    fun parse(rawInput: String): CommandAction {
        val leadingTrimmed = rawInput.trimStart()
        val input = leadingTrimmed.trimEnd()
        if (input.isEmpty()) return CommandAction.SearchApp("")
        val lower = input.lowercase(Locale.US)
        val lowerLeading = leadingTrimmed.lowercase(Locale.US)

        when (lower) {
            "/settings", "/config" -> return CommandAction.OpenSettings
            "/hub", "hub" -> return CommandAction.OpenHub
            "/cal", "/timeline", "timeline", "/schedule", "schedule" -> return CommandAction.OpenCalendar
            "/insights", "insights", "/stats", "stats" -> return CommandAction.OpenInsights
            "torch", "/torch", "flash", "/flash" -> return CommandAction.ToggleTorch
            "wifi", "/wifi" -> return CommandAction.OpenQuickSetting(QuickSettingTarget.WIFI)
            "bt", "bluetooth", "/bt" -> return CommandAction.OpenQuickSetting(QuickSettingTarget.BLUETOOTH)
            "dnd", "sound", "/dnd" -> return CommandAction.OpenQuickSetting(QuickSettingTarget.SOUND)
            "pomo", "focus" -> return CommandAction.StartFocus(25)
            "focus stop", "focus off", "pomo stop" -> return CommandAction.StopFocus
            "glass", "/glass" -> return CommandAction.ToggleLiquidGlass
            "bg", "/bg", "wallpaper", "/wallpaper" -> return CommandAction.PickBackground
        }

        if (input.startsWith("/")) {
            return CommandAction.IncompleteCommand("Cmd    →  /cal · /hub · /insights · /settings · /glass · /bg · /torch")
        }

        if (lowerLeading.startsWith("blur ")) {
            val rest = lowerLeading.substring(5).trim()
            val lvl = rest.toIntOrNull()
            return if (lvl != null && lvl in 0..25) {
                CommandAction.SetBgBlur(lvl)
            } else {
                CommandAction.IncompleteCommand("Blur   →  e.g. blur 12 (0–25)")
            }
        }

        if (lowerLeading.startsWith("opacity ")) {
            val rest = lowerLeading.substring(8).trim().removeSuffix("%").trim()
            val pct = rest.toIntOrNull()
            return if (pct != null && pct in 0..100) {
                CommandAction.SetBgOpacity(pct)
            } else {
                CommandAction.IncompleteCommand("Opacity →  e.g. opacity 80 (0–100%)")
            }
        }

        if (lowerLeading.startsWith("focus ")) {
            val rest = lowerLeading.substring(6).trim().removeSuffix("m").trim()
            val mins = rest.toIntOrNull()
            return if (mins != null && mins in 1..240) {
                CommandAction.StartFocus(mins)
            } else {
                CommandAction.IncompleteCommand("Focus  →  e.g. focus 25m or focus stop")
            }
        }

        if (input.startsWith("-")) {
            val rest = input.substring(1).trim()
            return if (rest.isNotEmpty()) CommandAction.AddTask(rest)
            else CommandAction.IncompleteCommand("To-Do  →  Type task text...")
        }
        if (lowerLeading.startsWith("todo ")) {
            val rest = leadingTrimmed.substring(5).trim()
            return if (rest.isNotEmpty()) CommandAction.AddTask(rest)
            else CommandAction.IncompleteCommand("To-Do  →  Type task text...")
        }

        if (input.startsWith("#")) {
            val rest = input.substring(1).trim()
            return if (rest.isNotEmpty()) CommandAction.AddNote(rest)
            else CommandAction.IncompleteCommand("Note   →  Type note text...")
        }
        if (lowerLeading.startsWith("note ")) {
            val rest = leadingTrimmed.substring(5).trim()
            return if (rest.isNotEmpty()) CommandAction.AddNote(rest)
            else CommandAction.IncompleteCommand("Note   →  Type note text...")
        }

        if (input.startsWith("!")) {
            val rest = input.substring(1).trim()
            return parseTimer(rest)
                ?: CommandAction.IncompleteCommand("Timer  →  e.g. !10m tea or !90s")
        }
        if (lowerLeading.startsWith("timer ")) {
            val rest = leadingTrimmed.substring(6).trim()
            return parseTimer(rest)
                ?: CommandAction.IncompleteCommand("Timer  →  e.g. timer 10m tea")
        }

        if (lowerLeading.startsWith("alarm ")) {
            val rest = leadingTrimmed.substring(6).trim()
            return parseAlarm(rest)
                ?: CommandAction.IncompleteCommand("Alarm  →  e.g. alarm 07:30 or alarm 7:30pm")
        }

        if (input.startsWith("@")) {
            val rest = input.substring(1).trim()
            return if (rest.isNotEmpty()) CommandAction.Call(rest)
            else CommandAction.IncompleteCommand("Call   →  Type contact name or number...")
        }
        if (lowerLeading.startsWith("call ")) {
            val rest = leadingTrimmed.substring(5).trim()
            return if (rest.isNotEmpty()) CommandAction.Call(rest)
            else CommandAction.IncompleteCommand("Call   →  Type contact name or number...")
        }

        if (lowerLeading.startsWith("msg ")) {
            val rest = leadingTrimmed.substring(4).trim()
            if (rest.isEmpty()) {
                return CommandAction.IncompleteCommand("SMS    →  e.g. msg mom on my way")
            }
            val spaceIdx = rest.indexOf(' ')
            return if (spaceIdx > 0) {
                CommandAction.Message(rest.substring(0, spaceIdx), rest.substring(spaceIdx + 1).trim())
            } else {
                CommandAction.Message(rest, "")
            }
        }

        if (lowerLeading.startsWith("wa ")) {
            val rest = leadingTrimmed.substring(3).trim()
            if (rest.isEmpty()) {
                return CommandAction.IncompleteCommand("WA     →  e.g. wa mom on my way")
            }
            val spaceIdx = rest.indexOf(' ')
            return if (spaceIdx > 0) {
                CommandAction.WhatsApp(rest.substring(0, spaceIdx), rest.substring(spaceIdx + 1).trim())
            } else {
                CommandAction.WhatsApp(rest, "")
            }
        }

        if (lowerLeading.startsWith("map ") || lowerLeading.startsWith("maps ")) {
            val prefixLen = if (lowerLeading.startsWith("maps ")) 5 else 4
            val rest = leadingTrimmed.substring(prefixLen).trim()
            return if (rest.isNotEmpty()) CommandAction.MapSearch(rest)
            else CommandAction.IncompleteCommand("Map    →  Type place or address...")
        }

        if (input.startsWith("?")) {
            val rest = input.substring(1).trim()
            return if (rest.isNotEmpty()) CommandAction.WebSearch(rest)
            else CommandAction.IncompleteCommand("Web    →  Type search query...")
        }
        if (lowerLeading.startsWith("web ")) {
            val rest = leadingTrimmed.substring(4).trim()
            return if (rest.isNotEmpty()) CommandAction.WebSearch(rest)
            else CommandAction.IncompleteCommand("Web    →  Type search query...")
        }

        if (input.startsWith("=")) {
            val expr = input.substring(1).trim()
            if (expr.isEmpty()) {
                return CommandAction.IncompleteCommand("Calc   →  e.g. = 245 * 18")
            }
            val evaluated = evaluateMath(expr)
            return if (evaluated != null) {
                CommandAction.MathResult(expr, evaluated)
            } else {
                CommandAction.IncompleteCommand("Calc   →  Finish expression...")
            }
        }

        return CommandAction.SearchApp(input)
    }

    fun previewHint(rawInput: String, use24h: Boolean = true): String? {
        if (rawInput.isBlank()) return null
        return when (val action = parse(rawInput)) {
            is CommandAction.AddTask -> {
                val parsedSched = ScheduleParser.parse(action.text)
                if (parsedSched.scheduledAtMillis != null) {
                    val whenLabel = ScheduleParser.formatPreviewLabel(
                        parsedSched.scheduledAtMillis,
                        parsedSched.allDay,
                        use24h
                    )
                    "Schedule → \"${parsedSched.cleanText}\"  ·  $whenLabel"
                } else {
                    "To-Do  →  Add \"${action.text}\""
                }
            }
            is CommandAction.AddNote -> "Note   →  Save \"${action.text}\""
            is CommandAction.SetTimer -> {
                val mins = action.seconds / 60
                val secs = action.seconds % 60
                val fmt = if (mins > 0 && secs > 0) "${mins}m ${secs}s"
                else if (mins > 0) "${mins}m" else "${secs}s"
                "Timer  →  Set $fmt" + if (action.label.isNotEmpty()) " (${action.label})" else ""
            }
            is CommandAction.StartFocus -> "Focus  →  Start ${action.minutes}m countdown on Home"
            is CommandAction.StopFocus -> "Focus  →  Stop active countdown"
            is CommandAction.SetAlarm -> {
                val hh = action.hour.toString().padStart(2, '0')
                val mm = action.minute.toString().padStart(2, '0')
                "Alarm  →  Set $hh:$mm" + if (action.label.isNotEmpty()) " (${action.label})" else ""
            }
            is CommandAction.Call -> "Call   →  ${action.target}"
            is CommandAction.Message -> "SMS    →  ${action.target}" +
                if (action.body.isNotEmpty()) " · \"${action.body}\"" else ""
            is CommandAction.WhatsApp -> "WA     →  ${action.target}" +
                if (action.body.isNotEmpty()) " · \"${action.body}\"" else ""
            is CommandAction.MapSearch -> "Map    →  Search \"${action.query}\""
            is CommandAction.ToggleTorch -> "Torch  →  Toggle rear flashlight"
            is CommandAction.OpenQuickSetting -> "System →  Open ${action.target.label}"
            is CommandAction.WebSearch -> "Web    →  Search \"${action.query}\""
            is CommandAction.MathResult -> "= ${action.result}   (tap → to copy)"
            is CommandAction.OpenHub -> "Hub    →  Open Notification Hub"
            is CommandAction.OpenCalendar -> "Plan   →  Open Timeline Calendar"
            is CommandAction.OpenInsights -> "Stats  →  Open Screen Time Insights"
            is CommandAction.OpenSettings -> "System →  Open Settings"
            is CommandAction.ToggleLiquidGlass -> "Visual →  Toggle Liquid Glass style"
            is CommandAction.PickBackground -> "Visual →  Choose custom background image"
            is CommandAction.SetBgBlur -> "Visual →  Set background blur to ${if (action.level == 0) "Off" else action.level}"
            is CommandAction.SetBgOpacity -> "Visual →  Set background opacity to ${action.percent}%"
            is CommandAction.IncompleteCommand -> action.hint
            is CommandAction.SearchApp -> null
        }
    }

    private fun parseTimer(rest: String): CommandAction.SetTimer? {
        val regex = Regex("^(\\d+)\\s*([smhSMH]?)\\s*(.*)$")
        val match = regex.find(rest) ?: return null
        val amount = match.groupValues[1].toLongOrNull() ?: return null
        if (amount <= 0L) return null
        val unit = match.groupValues[2].lowercase(Locale.US)
        val label = match.groupValues[3].trim()
        val mult = when (unit) {
            "s" -> 1L
            "h" -> 3600L
            else -> 60L
        }
        val seconds = (amount.coerceAtMost(86_400L) * mult).coerceAtMost(86_400L).toInt()
        return CommandAction.SetTimer(seconds, label)
    }

    private fun parseAlarm(rest: String): CommandAction.SetAlarm? {
        val regex = Regex("^(\\d{1,2}):(\\d{2})\\s*(?:(am|pm)\\b)?\\s*(.*)$", RegexOption.IGNORE_CASE)
        val match = regex.find(rest) ?: return null
        val rawHour = match.groupValues[1].toIntOrNull() ?: return null
        val minute = match.groupValues[2].toIntOrNull() ?: return null
        val ampm = match.groupValues[3].lowercase(Locale.US)
        val label = match.groupValues[4].trim()
        if (minute !in 0..59) return null

        val hour = when (ampm) {
            "am" -> {
                if (rawHour !in 1..12) return null
                if (rawHour == 12) 0 else rawHour
            }
            "pm" -> {
                if (rawHour !in 1..12) return null
                if (rawHour == 12) 12 else rawHour + 12
            }
            else -> {
                if (rawHour !in 0..23) return null
                rawHour
            }
        }
        return CommandAction.SetAlarm(hour, minute, label)
    }

    private fun evaluateMath(expr: String): String? {
        if (expr.length > 256) return null
        return try {
            val result = MathParser(expr).parse()
            if (result.isNaN() || result.isInfinite() || kotlin.math.abs(result) > 1e15) null
            else if (result == floor(result)) result.toLong().toString()
            else String.format(Locale.US, "%.4f", result).trimEnd('0').trimEnd('.')
        } catch (_: Throwable) {
            null
        }
    }

    private class MathParser(private val s: String) {
        private var pos = -1
        private var ch = 0
        private var depth = 0

        fun parse(): Double {
            nextChar()
            val x = parseExpression()
            if (pos < s.length) throw IllegalArgumentException("Unexpected char")
            return x
        }

        private fun nextChar() {
            ch = if (++pos < s.length) s[pos].code else -1
        }

        private fun eat(charToEat: Int): Boolean {
            while (ch == ' '.code) nextChar()
            if (ch == charToEat) {
                nextChar()
                return true
            }
            return false
        }

        private fun parseExpression(): Double {
            var x = parseTerm()
            while (true) {
                x = when {
                    eat('+'.code) -> x + parseTerm()
                    eat('-'.code) -> x - parseTerm()
                    else -> return x
                }
            }
        }

        private fun parseTerm(): Double {
            var x = parseFactor()
            while (true) {
                x = when {
                    eat('*'.code) -> x * parseFactor()
                    eat('/'.code) -> x / parseFactor()
                    else -> return x
                }
            }
        }

        private fun parseFactor(): Double {
            if (++depth > 64) throw IllegalArgumentException("Expression too deep")
            try {
                if (eat('+'.code)) return parseFactor()
                if (eat('-'.code)) return -parseFactor()
                val startPos = pos
                val x: Double
                if (eat('('.code)) {
                    x = parseExpression()
                    if (!eat(')'.code)) throw IllegalArgumentException("Missing )")
                } else if ((ch in '0'.code..'9'.code) || ch == '.'.code) {
                    while ((ch in '0'.code..'9'.code) || ch == '.'.code) nextChar()
                    x = s.substring(startPos, pos).toDouble()
                } else {
                    throw IllegalArgumentException("Unexpected")
                }
                return x
            } finally {
                depth--
            }
        }
    }
}
