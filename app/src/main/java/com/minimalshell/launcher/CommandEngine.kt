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
    object ToggleTorch : CommandAction()
    data class OpenQuickSetting(val target: QuickSettingTarget) : CommandAction()
    data class WebSearch(val query: String) : CommandAction()
    data class MathResult(val expression: String, val result: String) : CommandAction()
    object OpenHub : CommandAction()
    object OpenSettings : CommandAction()
    data class SearchApp(val query: String) : CommandAction()
}

object CommandEngine {

    fun parse(rawInput: String): CommandAction {
        val input = rawInput.trim()
        if (input.isEmpty()) return CommandAction.SearchApp("")
        val lower = input.lowercase(Locale.US)

        when (lower) {
            "/settings", "/config" -> return CommandAction.OpenSettings
            "/hub", "hub" -> return CommandAction.OpenHub
            "torch", "/torch", "flash", "/flash" -> return CommandAction.ToggleTorch
            "wifi", "/wifi" -> return CommandAction.OpenQuickSetting(QuickSettingTarget.WIFI)
            "bt", "bluetooth", "/bt" -> return CommandAction.OpenQuickSetting(QuickSettingTarget.BLUETOOTH)
            "dnd", "sound", "/dnd" -> return CommandAction.OpenQuickSetting(QuickSettingTarget.SOUND)
            "pomo", "focus" -> return CommandAction.StartFocus(25)
            "focus stop", "focus off", "pomo stop" -> return CommandAction.StopFocus
        }

        // Focus countdown: "focus 15" or "focus 45m"
        if (lower.startsWith("focus ")) {
            val rest = lower.substring(6).trim().removeSuffix("m").trim()
            val mins = rest.toIntOrNull()
            if (mins != null && mins in 1..240) {
                return CommandAction.StartFocus(mins)
            }
        }

        // To-Do: "- buy milk" or "todo buy milk"
        if (input.startsWith("-") && input.length > 1) {
            return CommandAction.AddTask(input.substring(1).trim())
        }
        if (lower.startsWith("todo ") && input.length > 5) {
            return CommandAction.AddTask(input.substring(5).trim())
        }

        // Note: "# idea" or "note idea"
        if (input.startsWith("#") && input.length > 1) {
            return CommandAction.AddNote(input.substring(1).trim())
        }
        if (lower.startsWith("note ") && input.length > 5) {
            return CommandAction.AddNote(input.substring(5).trim())
        }

        // Timer: "!5m", "!90s", "timer 10m tea"
        if (input.startsWith("!") || lower.startsWith("timer ")) {
            val rest = if (input.startsWith("!")) input.substring(1).trim() else input.substring(6).trim()
            parseTimer(rest)?.let { return it }
        }

        // Alarm: "alarm 7:30 wake up"
        if (lower.startsWith("alarm ")) {
            parseAlarm(input.substring(6).trim())?.let { return it }
        }

        // Call: "@mom" or "call mom" or "call 9876543210"
        if (input.startsWith("@") && input.length > 1) {
            return CommandAction.Call(input.substring(1).trim())
        }
        if (lower.startsWith("call ") && input.length > 5) {
            return CommandAction.Call(input.substring(5).trim())
        }

        // SMS: "msg mom hello" or "msg 9876543210 hello"
        if (lower.startsWith("msg ") && input.length > 4) {
            val rest = input.substring(4).trim()
            val spaceIdx = rest.indexOf(' ')
            return if (spaceIdx > 0) {
                CommandAction.Message(rest.substring(0, spaceIdx), rest.substring(spaceIdx + 1).trim())
            } else {
                CommandAction.Message(rest, "")
            }
        }

        // Web search: "? weather" or "web weather"
        if (input.startsWith("?") && input.length > 1) {
            return CommandAction.WebSearch(input.substring(1).trim())
        }
        if (lower.startsWith("web ") && input.length > 4) {
            return CommandAction.WebSearch(input.substring(4).trim())
        }

        // Inline calculator: "= 245 * 18"
        if (input.startsWith("=") && input.length > 1) {
            val expr = input.substring(1).trim()
            val evaluated = evaluateMath(expr)
            if (evaluated != null) {
                return CommandAction.MathResult(expr, evaluated)
            }
        }

        return CommandAction.SearchApp(input)
    }

    fun previewHint(rawInput: String): String? {
        val input = rawInput.trim()
        if (input.isEmpty()) return null
        return when (val action = parse(input)) {
            is CommandAction.AddTask -> "To-Do  →  Add \"${action.text}\""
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
            is CommandAction.ToggleTorch -> "Torch  →  Toggle rear flashlight"
            is CommandAction.OpenQuickSetting -> "System →  Open ${action.target.label}"
            is CommandAction.WebSearch -> "Web    →  Search \"${action.query}\""
            is CommandAction.MathResult -> "= ${action.result}   (tap → to copy)"
            is CommandAction.OpenHub -> "Hub    →  Open Notification Hub"
            is CommandAction.OpenSettings -> "System →  Open Settings"
            is CommandAction.SearchApp -> null
        }
    }

    private fun parseTimer(rest: String): CommandAction.SetTimer? {
        val regex = Regex("^(\\d+)\\s*([smhSMH]?)\\s*(.*)$")
        val match = regex.find(rest) ?: return null
        val amount = match.groupValues[1].toIntOrNull() ?: return null
        if (amount <= 0) return null
        val unit = match.groupValues[2].lowercase(Locale.US)
        val label = match.groupValues[3].trim()
        val seconds = when (unit) {
            "s" -> amount
            "h" -> amount * 3600
            else -> amount * 60
        }
        return CommandAction.SetTimer(seconds, label)
    }

    private fun parseAlarm(rest: String): CommandAction.SetAlarm? {
        val regex = Regex("^(\\d{1,2}):(\\d{2})\\s*(.*)$")
        val match = regex.find(rest) ?: return null
        val h = match.groupValues[1].toIntOrNull() ?: return null
        val m = match.groupValues[2].toIntOrNull() ?: return null
        if (h !in 0..23 || m !in 0..59) return null
        return CommandAction.SetAlarm(h, m, match.groupValues[3].trim())
    }

    private fun evaluateMath(expr: String): String? {
        return try {
            val result = MathParser(expr).parse()
            if (result.isNaN() || result.isInfinite()) null
            else if (result == floor(result)) result.toLong().toString()
            else String.format(Locale.US, "%.4f", result).trimEnd('0').trimEnd('.')
        } catch (_: Exception) {
            null
        }
    }

    private class MathParser(private val s: String) {
        private var pos = -1
        private var ch = 0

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
        }
    }
}
