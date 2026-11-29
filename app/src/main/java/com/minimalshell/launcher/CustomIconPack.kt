package com.minimalshell.launcher

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Typeface
import java.util.Locale

enum class IconRenderMode {
    PIXEL,
    DOT_MATRIX,
    LINE
}

data class CustomIconDef(val id: String, val label: String)

object CustomIconPack {

    val ALL_DEFS: List<CustomIconDef> = listOf(
        CustomIconDef("phone", "Phone"),
        CustomIconDef("message", "Messages"),
        CustomIconDef("chat", "Chat"),
        CustomIconDef("camera", "Camera"),
        CustomIconDef("maps", "Maps"),
        CustomIconDef("browser", "Browser"),
        CustomIconDef("mail", "Mail"),
        CustomIconDef("calendar", "Calendar"),
        CustomIconDef("clock", "Clock"),
        CustomIconDef("contacts", "Contacts"),
        CustomIconDef("calculator", "Calculator"),
        CustomIconDef("music", "Music"),
        CustomIconDef("video", "Video"),
        CustomIconDef("gallery", "Photos"),
        CustomIconDef("notes", "Notes"),
        CustomIconDef("files", "Files"),
        CustomIconDef("settings", "Settings"),
        CustomIconDef("store", "Store"),
        CustomIconDef("bank", "Bank"),
        CustomIconDef("pay", "Payments"),
        CustomIconDef("weather", "Weather"),
        CustomIconDef("cloud", "Cloud"),
        CustomIconDef("book", "Books"),
        CustomIconDef("code", "Terminal"),
        CustomIconDef("game", "Games"),
        CustomIconDef("health", "Health"),
        CustomIconDef("shield", "Security"),
        CustomIconDef("lock", "Vault"),
        CustomIconDef("train", "Transit"),
        CustomIconDef("food", "Food"),
        CustomIconDef("news", "News"),
        CustomIconDef("mic", "Voice"),
        CustomIconDef("compass", "Compass"),
        CustomIconDef("search", "Search"),
        CustomIconDef("download", "Downloads"),
        CustomIconDef("sync", "Sync"),
        CustomIconDef("social", "Social"),
        CustomIconDef("star", "Favorites"),
        CustomIconDef("bolt", "Utility"),
        CustomIconDef("home", "Home"),
        CustomIconDef("grid", "Apps"),
        CustomIconDef("spark", "AI")
    )

    private val pixelSprites: Map<String, IntArray> = mapOf(
        "phone" to intArrayOf(0x0000, 0x3C00, 0x7E00, 0x6600, 0x6600, 0x7C00, 0x3800, 0x1C00, 0x0E00, 0x073C, 0x03CC, 0x01CC, 0x00FC, 0x0078, 0x0000, 0x0000),
        "message" to intArrayOf(0x0000, 0x0000, 0x7FFE, 0x6006, 0x67E6, 0x6006, 0x6786, 0x6006, 0x7FFE, 0x7800, 0x7000, 0x6000, 0x0000, 0x0000, 0x0000, 0x0000),
        "chat" to intArrayOf(0x0000, 0x0FF0, 0x381C, 0x6006, 0x6666, 0x6006, 0x67E6, 0x6006, 0x381C, 0x3CF0, 0x7000, 0x6000, 0x0000, 0x0000, 0x0000, 0x0000),
        "camera" to intArrayOf(0x0000, 0x0000, 0x07E0, 0x0C30, 0x7FFE, 0x6006, 0x63C6, 0x6666, 0x6666, 0x63C6, 0x6006, 0x7FFE, 0x0000, 0x0000, 0x0000, 0x0000),
        "maps" to intArrayOf(0x0000, 0x07E0, 0x0C30, 0x1998, 0x1998, 0x1818, 0x0C30, 0x0660, 0x03C0, 0x0180, 0x0000, 0x3FFC, 0x6006, 0x7FFE, 0x0000, 0x0000),
        "browser" to intArrayOf(0x0000, 0x0FF0, 0x399C, 0x63C6, 0x6666, 0xC663, 0xFFFF, 0xC663, 0xC663, 0xFFFF, 0xC663, 0x6666, 0x63C6, 0x399C, 0x0FF0, 0x0000),
        "mail" to intArrayOf(0x0000, 0x0000, 0x7FFE, 0x700E, 0x6C36, 0x6666, 0x63C6, 0x6186, 0x6006, 0x6006, 0x6006, 0x7FFE, 0x0000, 0x0000, 0x0000, 0x0000),
        "calendar" to intArrayOf(0x0000, 0x1818, 0x1818, 0x7FFE, 0x7FFE, 0x6006, 0x6666, 0x6666, 0x6006, 0x6666, 0x6666, 0x6006, 0x7FFE, 0x0000, 0x0000, 0x0000),
        "clock" to intArrayOf(0x0000, 0x0FF0, 0x381C, 0x6186, 0x6186, 0xC183, 0xC183, 0xC1F3, 0xC003, 0xC003, 0x6006, 0x6006, 0x381C, 0x0FF0, 0x0000, 0x0000),
        "contacts" to intArrayOf(0x0000, 0x07E0, 0x0C30, 0x0C30, 0x0C30, 0x07E0, 0x0000, 0x1FF8, 0x300C, 0x6006, 0x6006, 0x6006, 0x7FFE, 0x0000, 0x0000, 0x0000),
        "calculator" to intArrayOf(0x0000, 0x3FFC, 0x300C, 0x37EC, 0x300C, 0x3FFC, 0x300C, 0x366C, 0x300C, 0x366C, 0x300C, 0x366C, 0x300C, 0x3FFC, 0x0000, 0x0000),
        "music" to intArrayOf(0x0000, 0x03FC, 0x03FC, 0x030C, 0x030C, 0x030C, 0x030C, 0x030C, 0x033C, 0x0F7C, 0x1F7C, 0x1F3C, 0x0F00, 0x0000, 0x0000, 0x0000),
        "video" to intArrayOf(0x0000, 0x0000, 0x7FFE, 0x6006, 0x6306, 0x63C6, 0x63F6, 0x63F6, 0x63C6, 0x6306, 0x6006, 0x7FFE, 0x0000, 0x0000, 0x0000, 0x0000),
        "gallery" to intArrayOf(0x0000, 0x7FFE, 0x6006, 0x6606, 0x6606, 0x6006, 0x6036, 0x667E, 0x6F7E, 0x7FFE, 0x7FFE, 0x7FFE, 0x0000, 0x0000, 0x0000, 0x0000),
        "notes" to intArrayOf(0x0000, 0x3FF0, 0x3038, 0x301C, 0x378C, 0x300C, 0x37EC, 0x300C, 0x37EC, 0x300C, 0x378C, 0x300C, 0x3FFC, 0x0000, 0x0000, 0x0000),
        "files" to intArrayOf(0x0000, 0x0000, 0x7E00, 0x7F00, 0x7FFE, 0x6006, 0x6006, 0x6006, 0x6006, 0x6006, 0x6006, 0x7FFE, 0x0000, 0x0000, 0x0000, 0x0000),
        "settings" to intArrayOf(0x0000, 0x03C0, 0x03C0, 0x33CC, 0x7FFE, 0x381C, 0xE3C7, 0xE667, 0xE667, 0xE3C7, 0x381C, 0x7FFE, 0x33CC, 0x03C0, 0x03C0, 0x0000),
        "store" to intArrayOf(0x0000, 0x07E0, 0x0C30, 0x0C30, 0x3FFC, 0x300C, 0x33CC, 0x300C, 0x300C, 0x300C, 0x300C, 0x300C, 0x3FFC, 0x0000, 0x0000, 0x0000),
        "bank" to intArrayOf(0x0000, 0x03C0, 0x0FF0, 0x3FFC, 0x7FFE, 0x33CC, 0x33CC, 0x33CC, 0x33CC, 0x33CC, 0x7FFE, 0x7FFE, 0x0000, 0x0000, 0x0000, 0x0000),
        "pay" to intArrayOf(0x0000, 0x0000, 0x7FFE, 0x6006, 0x7FFE, 0x7FFE, 0x6006, 0x6006, 0x6786, 0x6006, 0x7FFE, 0x0000, 0x0000, 0x0000, 0x0000, 0x0000),
        "weather" to intArrayOf(0x0000, 0x0180, 0x1998, 0x07E0, 0x0FF0, 0x6FF6, 0x0FF0, 0x07E0, 0x1998, 0x0180, 0x0000, 0x0000, 0x0000, 0x0000, 0x0000, 0x0000),
        "cloud" to intArrayOf(0x0000, 0x0000, 0x0000, 0x07E0, 0x0C30, 0x381C, 0x6006, 0xC003, 0xC003, 0xC003, 0x7FFE, 0x0000, 0x0000, 0x0000, 0x0000, 0x0000),
        "book" to intArrayOf(0x0000, 0x3E7C, 0x63C6, 0x6186, 0x6186, 0x6186, 0x6186, 0x6186, 0x6186, 0x6186, 0x63C6, 0x7FFE, 0x0000, 0x0000, 0x0000, 0x0000),
        "code" to intArrayOf(0x0000, 0x0000, 0x7FFE, 0x6006, 0x6C06, 0x6606, 0x6306, 0x6606, 0x6CF6, 0x6006, 0x7FFE, 0x0000, 0x0000, 0x0000, 0x0000, 0x0000),
        "game" to intArrayOf(0x0000, 0x0000, 0x0000, 0x3FFC, 0x6006, 0xCC03, 0xDE33, 0xCC13, 0xC003, 0xC7E3, 0x700E, 0x0000, 0x0000, 0x0000, 0x0000, 0x0000),
        "health" to intArrayOf(0x0000, 0x0000, 0x3C3C, 0x6666, 0xC3C3, 0xC003, 0xC003, 0x6006, 0x300C, 0x1818, 0x0C30, 0x0660, 0x03C0, 0x0180, 0x0000, 0x0000),
        "shield" to intArrayOf(0x0000, 0x0180, 0x0FF0, 0x381C, 0x300C, 0x318C, 0x33CC, 0x318C, 0x1818, 0x0C30, 0x0660, 0x03C0, 0x0180, 0x0000, 0x0000, 0x0000),
        "lock" to intArrayOf(0x0000, 0x07E0, 0x0C30, 0x0C30, 0x0C30, 0x3FFC, 0x300C, 0x318C, 0x318C, 0x318C, 0x300C, 0x3FFC, 0x0000, 0x0000, 0x0000, 0x0000),
        "train" to intArrayOf(0x0000, 0x0FF0, 0x1818, 0x1BD8, 0x1BD8, 0x1818, 0x1A58, 0x1FF8, 0x0C30, 0x1818, 0x3FFC, 0x0000, 0x0000, 0x0000, 0x0000, 0x0000),
        "food" to intArrayOf(0x0000, 0x248C, 0x249C, 0x249C, 0x3F9C, 0x0E0C, 0x0E0C, 0x0E0C, 0x0E0C, 0x0E0C, 0x0E0C, 0x0E0C, 0x0000, 0x0000, 0x0000, 0x0000),
        "news" to intArrayOf(0x0000, 0x7FF8, 0x6018, 0x6F1E, 0x6F1A, 0x601A, 0x6FDA, 0x601A, 0x6FDA, 0x601A, 0x6FDA, 0x7FFE, 0x0000, 0x0000, 0x0000, 0x0000),
        "mic" to intArrayOf(0x0000, 0x03C0, 0x0660, 0x0660, 0x0660, 0x1668, 0x13C8, 0x1818, 0x0FF0, 0x0180, 0x0180, 0x0FF0, 0x0000, 0x0000, 0x0000, 0x0000),
        "compass" to intArrayOf(0x0000, 0x0FF0, 0x381C, 0x6006, 0x6076, 0xC0E3, 0xC1C3, 0xC383, 0xC703, 0xCE03, 0x6006, 0x6006, 0x381C, 0x0FF0, 0x0000, 0x0000),
        "search" to intArrayOf(0x0000, 0x0FC0, 0x3870, 0x6018, 0x6018, 0x6018, 0x6018, 0x3870, 0x0FF0, 0x0078, 0x003C, 0x001C, 0x0000, 0x0000, 0x0000, 0x0000),
        "download" to intArrayOf(0x0000, 0x03C0, 0x03C0, 0x03C0, 0x03C0, 0x1FF8, 0x0FF0, 0x07E0, 0x03C0, 0x0180, 0x0000, 0x6006, 0x7FFE, 0x0000, 0x0000, 0x0000),
        "sync" to intArrayOf(0x0000, 0x0FF0, 0x381C, 0x600E, 0x601E, 0x0000, 0x0000, 0x0000, 0x0000, 0x7806, 0x7006, 0x381C, 0x0FF0, 0x0000, 0x0000, 0x0000),
        "social" to intArrayOf(0x0000, 0x0000, 0x0C30, 0x0C30, 0x3FFC, 0x3FFC, 0x0C30, 0x0C30, 0x3FFC, 0x3FFC, 0x0C30, 0x0C30, 0x0000, 0x0000, 0x0000, 0x0000),
        "star" to intArrayOf(0x0000, 0x0180, 0x0180, 0x03C0, 0x03C0, 0x7FFE, 0x3FFC, 0x1FF8, 0x0FF0, 0x1E78, 0x381C, 0x300C, 0x0000, 0x0000, 0x0000, 0x0000),
        "bolt" to intArrayOf(0x0000, 0x00F8, 0x01F0, 0x03E0, 0x07C0, 0x0FFE, 0x0FFE, 0x00F8, 0x01F0, 0x03E0, 0x07C0, 0x0F80, 0x1C00, 0x0000, 0x0000, 0x0000),
        "home" to intArrayOf(0x0000, 0x0180, 0x03C0, 0x0660, 0x0C30, 0x1818, 0x300C, 0x7FFE, 0x1818, 0x1BD8, 0x1A58, 0x1A58, 0x1FF8, 0x0000, 0x0000, 0x0000),
        "grid" to intArrayOf(0x0000, 0x0000, 0x3C3C, 0x3C3C, 0x3C3C, 0x3C3C, 0x0000, 0x0000, 0x3C3C, 0x3C3C, 0x3C3C, 0x3C3C, 0x0000, 0x0000, 0x0000, 0x0000),
        "spark" to intArrayOf(0x0000, 0x0180, 0x0180, 0x03C0, 0x07E0, 0x0FF0, 0x7FFE, 0x7FFE, 0x0FF0, 0x07E0, 0x03C0, 0x0180, 0x0180, 0x0000, 0x0000, 0x0000)
    )

    fun autoIconId(packageName: String, appLabel: String): String? {
        val pkg = packageName.lowercase(Locale.US)
        val lbl = appLabel.lowercase(Locale.US)
        val both = "$pkg $lbl"

        fun has(vararg words: String): Boolean = words.any { both.contains(it) }

        return when {
            has("dialer", "telecom", "truecaller") || lbl == "phone" -> "phone"
            has("whatsapp", "telegram", "signal", "discord", "viber", "messenger", "slack", "teams", "element") -> "chat"
            has("messaging", "mms", "sms") || lbl == "messages" -> "message"
            has("camera", "gcam", "opencamera") -> "camera"
            has("maps", "waze", "osmand", "navigation", "uber", "ola", "rapido") -> "maps"
            has("chrome", "firefox", "brave", "opera", "edge", "browser", "duckduckgo", "vivaldi", "fennec", "cromite", "torbrowser") -> "browser"
            has("gmail", "outlook", "protonmail", "k9", "thunderbird", "email", "mail") -> "mail"
            has("calendar", "etar", "agenda") -> "calendar"
            has("deskclock", "alarm", "clock", "timer", "stopwatch") -> "clock"
            has("contacts", "people") -> "contacts"
            has("calculator", "calc") -> "calculator"
            has("spotify", "music", "soundcloud", "audiomack", "wynk", "jiosaavn", "gaana", "poweramp", "musicolet", "bandcamp", "tidal", "apple.android.music", "innertune", "rimusic") -> "music"
            has("youtube", "newpipe", "libretube", "revanced", "netflix", "primevideo", "hotstar", "vlc", "mxtech", "mpv", "video", "twitch", "jellyfin", "plex") -> "video"
            has("photos", "gallery", "aves", "immich", "snapseed", "lightroom", "pixlr") -> "gallery"
            has("obsidian", "keep", "notion", "notes", "joplin", "evernote", "onenote", "standardnotes", "markor", "logseq", "todo", "ticktick", "tasks") -> "notes"
            has("files", "filemanager", "solidexplorer", "mixplorer", "zarchiver", "documentsui", "explorer", "folder") -> "files"
            has("settings", "preferences") -> "settings"
            has("vending", "fdroid", "f-droid", "aurora", "obtainium", "amazon", "flipkart", "myntra", "meesho", "store", "shop", "market") -> "store"
            has("phonepe", "paisa", "gpay", "paytm", "bhim", "cred", "upi", "paypal", "wallet") -> "pay"
            has("bank", "sbi", "hdfc", "icici", "axis", "kotak", "yono", "zerodha", "groww", "kite", "coin", "finance") -> "bank"
            has("weather", "breezy", "accuweather", "foreca") -> "weather"
            has("syncthing", "resilio", "foldersync", "sync") -> "sync"
            has("drive", "dropbox", "onedrive", "nextcloud", "mega", "terabox", "cloud") -> "cloud"
            has("kindle", "readera", "moonreader", "librera", "koreader", "ebook", "pdf", "acrobat", "docs", "word", "sheets", "office", "book", "wikipedia", "anki", "duolingo") -> "book"
            has("termux", "github", "gitlab", "vscode", "acode", "pydroid", "code", "terminal", "ssh", "juicessh", "connectbot", "droidvim") -> "code"
            has("minecraft", "mojang", "steam", "chess", "lichess", "roblox", "pubg", "bgmi", "cod", "game", "retroarch", "ppsspp", "dolphin", "drastic") -> "game"
            has("health", "fitness", "strava", "fit", "step", "workout", "meditat", "sleep", "run") -> "health"
            has("bitwarden", "keepass", "1password", "authenticator", "authy", "aegis", "2fas", "vault", "lock") -> "lock"
            has("vpn", "wireguard", "tailscale", "protonvpn", "mullvad", "orbot", "adguard", "blokada", "security", "antivirus", "shield") -> "shield"
            has("irctc", "redbus", "abhibus", "confirmtkt", "ixigo", "makemytrip", "rail", "train", "metro", "bus", "flight") -> "train"
            has("swiggy", "zomato", "ubereats", "blinkit", "zepto", "instamart", "dominos", "food", "recipe") -> "food"
            has("reddit", "inshorts", "news", "rss", "feeder", "feedly", "medium", "substack", "hackernews") -> "news"
            has("recorder", "voice", "podcast", "antennapod", "pocketcasts", "audible", "shazam", "mic") -> "mic"
            has("compass", "gps", "satellite", "altimeter") -> "compass"
            has("googlequicksearchbox", "search", "perplexity") -> "search"
            has("download", "torrent", "flud", "libretorrent", "1dm", "adm") -> "download"
            has("instagram", "twitter", "x.com", "facebook", "linkedin", "threads", "mastodon", "bluesky", "snapchat", "pinterest", "quora") -> "social"
            has("gemini", "openai", "chatgpt", "claude", "copilot", "ollama", "deepseek", "bard") -> "spark"
            has("mihome", "smarthome", "homeassistant", "tuya", "alexa", "chromecast") -> "home"
            has("flashlight", "torch", "macrodroid", "tasker", "automate", "shizuku", "battery", "cpu", "wifi", "speedtest", "scanner", "qr") -> "bolt"
            else -> null
        }
    }

    fun renderIcon(
        context: Context,
        iconId: String?,
        fallbackLabel: String,
        sizePx: Int,
        theme: LauncherTheme,
        mode: IconRenderMode,
        shapeId: String = IconShapes.THEME
    ): Bitmap {
        val bmp = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        val w = sizePx.toFloat()

        // Tile background + border respecting active Icon Shape
        val radiusFraction = IconShapes.radiusFraction(shapeId, theme)
        val radiusPx = w * radiusFraction
        val strokeW = context.dp(if (theme.id == Themes.BAUHAUS_SWISS.id) 2 else 1).toFloat().coerceAtLeast(1f)
        val half = strokeW / 2f
        val tileRect = RectF(half, half, w - half, w - half)

        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = theme.iconTile
            style = Paint.Style.FILL
        }
        val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = theme.iconBorder
            style = Paint.Style.STROKE
            strokeWidth = strokeW
        }
        canvas.drawRoundRect(tileRect, radiusPx, radiusPx, bgPaint)
        canvas.drawRoundRect(tileRect, radiusPx, radiusPx, borderPaint)

        val sprite = iconId?.let { pixelSprites[it] }
        if (iconId == null || sprite == null) {
            drawMonogram(context, canvas, fallbackLabel, w, theme, mode, radiusFraction)
            return bmp
        }

        when (mode) {
            IconRenderMode.PIXEL -> drawPixelSprite(canvas, sprite, w, theme.iconFg)
            IconRenderMode.DOT_MATRIX -> drawDotMatrixSprite(canvas, sprite, w, theme.iconFg)
            IconRenderMode.LINE -> drawLineGlyph(canvas, iconId, w, theme)
        }

        return bmp
    }

    private fun drawPixelSprite(canvas: Canvas, rows: IntArray, sizePx: Float, color: Int) {
        // Crisp integer pixel grid — no anti-aliasing blur
        val pad = (sizePx * 0.17f)
        val area = sizePx - pad * 2f
        val cell = (area / 16f).coerceAtLeast(1f)
        val offsetX = (sizePx - cell * 16f) / 2f
        val offsetY = (sizePx - cell * 16f) / 2f

        val paint = Paint().apply {
            this.color = color
            style = Paint.Style.FILL
            isAntiAlias = false
        }

        for (y in 0 until 16) {
            val mask = rows[y]
            if (mask == 0) continue
            val top = offsetY + y * cell
            val bottom = offsetY + (y + 1) * cell + 0.25f
            for (x in 0 until 16) {
                if ((mask and (1 shl (15 - x))) != 0) {
                    val left = offsetX + x * cell
                    val right = offsetX + (x + 1) * cell + 0.25f
                    canvas.drawRect(left, top, right, bottom, paint)
                }
            }
        }
    }

    private fun drawDotMatrixSprite(canvas: Canvas, rows: IntArray, sizePx: Float, color: Int) {
        val pad = sizePx * 0.16f
        val area = sizePx - pad * 2f
        val step = area / 16f
        val dotRadius = (step * 0.40f).coerceAtLeast(0.9f)
        val offsetX = (sizePx - step * 16f) / 2f
        val offsetY = (sizePx - step * 16f) / 2f

        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            this.color = color
            style = Paint.Style.FILL
        }

        for (y in 0 until 16) {
            val mask = rows[y]
            if (mask == 0) continue
            val cy = offsetY + (y + 0.5f) * step
            for (x in 0 until 16) {
                if ((mask and (1 shl (15 - x))) != 0) {
                    val cx = offsetX + (x + 0.5f) * step
                    canvas.drawCircle(cx, cy, dotRadius, paint)
                }
            }
        }
    }

    private fun drawMonogram(
        context: Context,
        canvas: Canvas,
        label: String,
        sizePx: Float,
        theme: LauncherTheme,
        mode: IconRenderMode,
        radiusFraction: Float
    ) {
        val clean = label.trim().replace(Regex("[^A-Za-z0-9 ]"), "")
        val words = clean.split(Regex("\\s+")).filter { it.isNotEmpty() }
        val mono = when {
            words.size >= 2 -> "${words[0][0]}${words[1][0]}"
            clean.length >= 2 -> clean.substring(0, 2)
            clean.length == 1 -> clean
            else -> "•"
        }.uppercase(Locale.US)

        // Subtle accent indicator positioned cleanly inside both rounded/square and circular tiles
        val cornerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = theme.accent
            style = Paint.Style.FILL
        }
        val dotSize = (sizePx * 0.065f).coerceAtLeast(2f)
        if (radiusFraction >= 0.42f) {
            canvas.drawCircle(sizePx / 2f, sizePx * 0.80f, dotSize / 2f, cornerPaint)
        } else {
            val cornerInset = sizePx * 0.16f
            if (mode == IconRenderMode.PIXEL) {
                canvas.drawRect(sizePx - cornerInset - dotSize, cornerInset, sizePx - cornerInset, cornerInset + dotSize, cornerPaint)
            } else {
                canvas.drawCircle(sizePx - cornerInset - dotSize / 2f, cornerInset + dotSize / 2f, dotSize / 2f, cornerPaint)
            }
        }

        val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = theme.iconFg
            textAlign = Paint.Align.CENTER
            textSize = sizePx * 0.36f
            typeface = when (mode) {
                IconRenderMode.PIXEL, IconRenderMode.DOT_MATRIX -> Typeface.create("monospace", Typeface.BOLD)
                IconRenderMode.LINE -> theme.uiTypeface(context)
            }
        }
        val fm = textPaint.fontMetrics
        val baseline = sizePx / 2f - (fm.ascent + fm.descent) / 2f
        canvas.drawText(mono, sizePx / 2f, baseline, textPaint)
    }

    private fun drawLineGlyph(canvas: Canvas, id: String, sizePx: Float, theme: LauncherTheme) {
        val pad = sizePx * 0.21f
        val s = (sizePx - pad * 2f) / 24f // 24x24 design coordinate space
        val stroke = (sizePx * (if (theme.id == Themes.BAUHAUS_SWISS.id) 0.058f else 0.046f)).coerceAtLeast(1.8f)

        val p = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = theme.iconFg
            style = Paint.Style.STROKE
            strokeWidth = stroke
            strokeCap = if (theme.cornerRadiusDp == 0) Paint.Cap.SQUARE else Paint.Cap.ROUND
            strokeJoin = if (theme.cornerRadiusDp == 0) Paint.Join.MITER else Paint.Join.ROUND
        }
        val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = theme.iconFg
            style = Paint.Style.FILL
        }

        fun gx(v: Float) = pad + v * s
        fun gy(v: Float) = pad + v * s
        fun rect(l: Float, t: Float, r: Float, b: Float) = RectF(gx(l), gy(t), gx(r), gy(b))
        fun line(x1: Float, y1: Float, x2: Float, y2: Float) = canvas.drawLine(gx(x1), gy(y1), gx(x2), gy(y2), p)
        fun circle(cx: Float, cy: Float, r: Float, filled: Boolean = false) =
            canvas.drawCircle(gx(cx), gy(cy), r * s, if (filled) fill else p)

        when (id) {
            "phone" -> {
                val path = Path().apply {
                    moveTo(gx(5.5f), gy(3.5f))
                    lineTo(gx(9f), gy(3.5f))
                    lineTo(gx(10.5f), gy(8f))
                    lineTo(gx(8f), gy(9.8f))
                    quadTo(gx(9.8f), gy(14.2f), gx(14.2f), gy(16f))
                    lineTo(gx(16f), gy(13.5f))
                    lineTo(gx(20.5f), gy(15f))
                    lineTo(gx(20.5f), gy(18.5f))
                    quadTo(gx(20.5f), gy(20.8f), gx(18f), gy(20.5f))
                    quadTo(gx(5.5f), gy(19f), gx(3.5f), gy(6f))
                    quadTo(gx(3.2f), gy(3.5f), gx(5.5f), gy(3.5f))
                    close()
                }
                canvas.drawPath(path, p)
            }
            "message" -> {
                val path = Path().apply {
                    moveTo(gx(3f), gy(5f))
                    lineTo(gx(21f), gy(5f))
                    lineTo(gx(21f), gy(17f))
                    lineTo(gx(9f), gy(17f))
                    lineTo(gx(4f), gy(21f))
                    lineTo(gx(4f), gy(17f))
                    lineTo(gx(3f), gy(17f))
                    close()
                }
                canvas.drawPath(path, p)
                line(7.5f, 9.5f, 16.5f, 9.5f)
                line(7.5f, 13f, 13.5f, 13f)
            }
            "chat" -> {
                val path = Path().apply {
                    addArc(rect(3f, 3.5f, 21f, 19.5f), 140f, 315f)
                    lineTo(gx(4f), gy(20.5f))
                    close()
                }
                canvas.drawPath(path, p)
                circle(9f, 11.5f, 1.1f, true)
                circle(12f, 11.5f, 1.1f, true)
                circle(15f, 11.5f, 1.1f, true)
            }
            "camera" -> {
                val path = Path().apply {
                    moveTo(gx(3f), gy(8f))
                    lineTo(gx(7f), gy(8f))
                    lineTo(gx(9f), gy(5f))
                    lineTo(gx(15f), gy(5f))
                    lineTo(gx(17f), gy(8f))
                    lineTo(gx(21f), gy(8f))
                    lineTo(gx(21f), gy(19.5f))
                    lineTo(gx(3f), gy(19.5f))
                    close()
                }
                canvas.drawPath(path, p)
                circle(12f, 13.5f, 3.5f)
            }
            "maps" -> {
                val path = Path().apply {
                    moveTo(gx(12f), gy(21f))
                    quadTo(gx(5f), gy(14f), gx(5f), gy(9.5f))
                    arcTo(rect(5f, 2.5f, 19f, 16.5f), 180f, 180f, false)
                    quadTo(gx(19f), gy(14f), gx(12f), gy(21f))
                    close()
                }
                canvas.drawPath(path, p)
                circle(12f, 9.5f, 2.5f)
            }
            "browser" -> {
                circle(12f, 12f, 9f)
                canvas.drawOval(rect(7.5f, 3f, 16.5f, 21f), p)
                line(3.3f, 9.5f, 20.7f, 9.5f)
                line(3.3f, 14.5f, 20.7f, 14.5f)
            }
            "mail" -> {
                canvas.drawRoundRect(rect(3f, 5f, 21f, 19f), 2f * s, 2f * s, p)
                val flap = Path().apply {
                    moveTo(gx(3.5f), gy(6f))
                    lineTo(gx(12f), gy(13f))
                    lineTo(gx(20.5f), gy(6f))
                }
                canvas.drawPath(flap, p)
            }
            "calendar" -> {
                canvas.drawRoundRect(rect(3.5f, 5f, 20.5f, 20.5f), 2f * s, 2f * s, p)
                line(3.5f, 10f, 20.5f, 10f)
                line(8f, 3f, 8f, 6.5f)
                line(16f, 3f, 16f, 6.5f)
                circle(8.5f, 14f, 1.0f, true)
                circle(12f, 14f, 1.0f, true)
                circle(15.5f, 14f, 1.0f, true)
                circle(8.5f, 17.5f, 1.0f, true)
                circle(12f, 17.5f, 1.0f, true)
            }
            "clock" -> {
                circle(12f, 12f, 9f)
                line(12f, 7f, 12f, 12f)
                line(12f, 12f, 16f, 14f)
            }
            "contacts" -> {
                circle(12f, 8f, 3.8f)
                val arc = Path().apply {
                    moveTo(gx(4.5f), gy(20.5f))
                    quadTo(gx(4.5f), gy(14.5f), gx(12f), gy(14.5f))
                    quadTo(gx(19.5f), gy(14.5f), gx(19.5f), gy(20.5f))
                }
                canvas.drawPath(arc, p)
            }
            "calculator" -> {
                canvas.drawRoundRect(rect(4.5f, 2.5f, 19.5f, 21.5f), 2f * s, 2f * s, p)
                canvas.drawRect(rect(7.5f, 5.5f, 16.5f, 9f), p)
                for (r in listOf(12.5f, 16f, 19f)) {
                    for (c in listOf(8.5f, 12f, 15.5f)) {
                        circle(c, r, 0.9f, true)
                    }
                }
            }
            "music" -> {
                line(10f, 17f, 10f, 6f)
                line(19f, 15f, 19f, 4f)
                line(10f, 6f, 19f, 4f)
                circle(7.5f, 17.5f, 2.5f)
                circle(16.5f, 15.5f, 2.5f)
            }
            "video" -> {
                canvas.drawRoundRect(rect(3f, 5f, 21f, 19f), 2.5f * s, 2.5f * s, p)
                val tri = Path().apply {
                    moveTo(gx(10f), gy(9f))
                    lineTo(gx(16f), gy(12f))
                    lineTo(gx(10f), gy(15f))
                    close()
                }
                canvas.drawPath(tri, p)
            }
            "gallery" -> {
                canvas.drawRoundRect(rect(3.5f, 4f, 20.5f, 20f), 2f * s, 2f * s, p)
                circle(8.5f, 9f, 1.5f, true)
                val mtn = Path().apply {
                    moveTo(gx(4f), gy(18f))
                    lineTo(gx(9.5f), gy(12.5f))
                    lineTo(gx(13f), gy(16f))
                    lineTo(gx(16f), gy(13f))
                    lineTo(gx(20f), gy(18f))
                }
                canvas.drawPath(mtn, p)
            }
            "notes" -> {
                val path = Path().apply {
                    moveTo(gx(5f), gy(3f))
                    lineTo(gx(15f), gy(3f))
                    lineTo(gx(19f), gy(7f))
                    lineTo(gx(19f), gy(21f))
                    lineTo(gx(5f), gy(21f))
                    close()
                }
                canvas.drawPath(path, p)
                line(8.5f, 11f, 15.5f, 11f)
                line(8.5f, 14.5f, 15.5f, 14.5f)
                line(8.5f, 18f, 13f, 18f)
            }
            "files" -> {
                val path = Path().apply {
                    moveTo(gx(3f), gy(6f))
                    lineTo(gx(10f), gy(6f))
                    lineTo(gx(12f), gy(8.5f))
                    lineTo(gx(21f), gy(8.5f))
                    lineTo(gx(21f), gy(19f))
                    lineTo(gx(3f), gy(19f))
                    close()
                }
                canvas.drawPath(path, p)
            }
            "settings" -> {
                circle(12f, 12f, 3.2f)
                circle(12f, 12f, 7.2f)
                line(12f, 2.5f, 12f, 4.8f)
                line(12f, 19.2f, 12f, 21.5f)
                line(2.5f, 12f, 4.8f, 12f)
                line(19.2f, 12f, 21.5f, 12f)
                line(5.3f, 5.3f, 7f, 7f)
                line(17f, 17f, 18.7f, 18.7f)
                line(18.7f, 5.3f, 17f, 7f)
                line(7f, 17f, 5.3f, 18.7f)
            }
            "store" -> {
                canvas.drawRoundRect(rect(4.5f, 8.5f, 19.5f, 20.5f), 2f * s, 2f * s, p)
                val handle = Path().apply {
                    moveTo(gx(8.5f), gy(8.5f))
                    quadTo(gx(8.5f), gy(3.5f), gx(12f), gy(3.5f))
                    quadTo(gx(15.5f), gy(3.5f), gx(15.5f), gy(8.5f))
                }
                canvas.drawPath(handle, p)
            }
            "bank" -> {
                val roof = Path().apply {
                    moveTo(gx(3f), gy(9.5f))
                    lineTo(gx(12f), gy(4f))
                    lineTo(gx(21f), gy(9.5f))
                    close()
                }
                canvas.drawPath(roof, p)
                line(6f, 10f, 6f, 18f)
                line(10f, 10f, 10f, 18f)
                line(14f, 10f, 14f, 18f)
                line(18f, 10f, 18f, 18f)
                line(3.5f, 19.5f, 20.5f, 19.5f)
            }
            "pay" -> {
                canvas.drawRoundRect(rect(3f, 5.5f, 21f, 18.5f), 2f * s, 2f * s, p)
                line(3f, 10f, 21f, 10f)
                line(6.5f, 14.5f, 11.5f, 14.5f)
            }
            "weather" -> {
                circle(12f, 12f, 4.2f)
                line(12f, 3f, 12f, 5.5f)
                line(12f, 18.5f, 12f, 21f)
                line(3f, 12f, 5.5f, 12f)
                line(18.5f, 12f, 21f, 12f)
                line(5.8f, 5.8f, 7.6f, 7.6f)
                line(16.4f, 16.4f, 18.2f, 18.2f)
                line(18.2f, 5.8f, 16.4f, 7.6f)
                line(7.6f, 16.4f, 5.8f, 18.2f)
            }
            "cloud" -> {
                val path = Path().apply {
                    moveTo(gx(7f), gy(18f))
                    lineTo(gx(17.5f), gy(18f))
                    quadTo(gx(21f), gy(18f), gx(21f), gy(14.5f))
                    quadTo(gx(21f), gy(11.2f), gx(17.8f), gy(11f))
                    quadTo(gx(17f), gy(6.5f), gx(12.2f), gy(6.5f))
                    quadTo(gx(8f), gy(6.5f), gx(7.2f), gy(10.8f))
                    quadTo(gx(3.5f), gy(11f), gx(3.5f), gy(14.5f))
                    quadTo(gx(3.5f), gy(18f), gx(7f), gy(18f))
                    close()
                }
                canvas.drawPath(path, p)
            }
            "book" -> {
                val path = Path().apply {
                    moveTo(gx(12f), gy(6.5f))
                    quadTo(gx(8f), gy(4.5f), gx(3.5f), gy(6f))
                    lineTo(gx(3.5f), gy(19f))
                    quadTo(gx(8f), gy(17.5f), gx(12f), gy(19.5f))
                    quadTo(gx(16f), gy(17.5f), gx(20.5f), gy(19f))
                    lineTo(gx(20.5f), gy(6f))
                    quadTo(gx(16f), gy(4.5f), gx(12f), gy(6.5f))
                    close()
                }
                canvas.drawPath(path, p)
                line(12f, 6.5f, 12f, 19.5f)
            }
            "code" -> {
                canvas.drawRoundRect(rect(3f, 4.5f, 21f, 19.5f), 2f * s, 2f * s, p)
                val chevron = Path().apply {
                    moveTo(gx(7f), gy(9.5f))
                    lineTo(gx(10.5f), gy(12.5f))
                    lineTo(gx(7f), gy(15.5f))
                }
                canvas.drawPath(chevron, p)
                line(12.5f, 15.5f, 17f, 15.5f)
            }
            "game" -> {
                canvas.drawRoundRect(rect(3f, 7f, 21f, 17.5f), 4f * s, 4f * s, p)
                line(6.5f, 12.2f, 10.5f, 12.2f)
                line(8.5f, 10.2f, 8.5f, 14.2f)
                circle(15.5f, 11.2f, 1.0f, true)
                circle(17.5f, 13.2f, 1.0f, true)
            }
            "health" -> {
                val path = Path().apply {
                    moveTo(gx(12f), gy(20f))
                    quadTo(gx(3.5f), gy(14f), gx(3.5f), gy(8.8f))
                    quadTo(gx(3.5f), gy(4.5f), gx(7.8f), gy(4.5f))
                    quadTo(gx(10.5f), gy(4.5f), gx(12f), gy(7.2f))
                    quadTo(gx(13.5f), gy(4.5f), gx(16.2f), gy(4.5f))
                    quadTo(gx(20.5f), gy(4.5f), gx(20.5f), gy(8.8f))
                    quadTo(gx(20.5f), gy(14f), gx(12f), gy(20f))
                    close()
                }
                canvas.drawPath(path, p)
            }
            "shield" -> {
                val path = Path().apply {
                    moveTo(gx(12f), gy(3f))
                    lineTo(gx(19.5f), gy(6f))
                    lineTo(gx(19.5f), gy(12.5f))
                    quadTo(gx(19.5f), gy(18f), gx(12f), gy(21f))
                    quadTo(gx(4.5f), gy(18f), gx(4.5f), gy(12.5f))
                    lineTo(gx(4.5f), gy(6f))
                    close()
                }
                canvas.drawPath(path, p)
            }
            "lock" -> {
                canvas.drawRoundRect(rect(5f, 10.5f, 19f, 20.5f), 2f * s, 2f * s, p)
                val shackle = Path().apply {
                    moveTo(gx(8f), gy(10.5f))
                    lineTo(gx(8f), gy(7.5f))
                    arcTo(rect(8f, 3.5f, 16f, 11.5f), 180f, 180f, false)
                    lineTo(gx(16f), gy(10.5f))
                }
                canvas.drawPath(shackle, p)
                circle(12f, 15.5f, 1.2f, true)
            }
            "train" -> {
                canvas.drawRoundRect(rect(6f, 3.5f, 18f, 17f), 2.5f * s, 2.5f * s, p)
                line(6f, 11f, 18f, 11f)
                circle(9f, 14f, 0.9f, true)
                circle(15f, 14f, 0.9f, true)
                line(8.5f, 17f, 6.5f, 20.5f)
                line(15.5f, 17f, 17.5f, 20.5f)
                line(6f, 20.5f, 18f, 20.5f)
            }
            "food" -> {
                line(7f, 4f, 7f, 10f)
                line(10f, 4f, 10f, 10f)
                line(7f, 10f, 10f, 10f)
                line(8.5f, 10f, 8.5f, 20f)
                line(16f, 4f, 16f, 20f)
                val blade = Path().apply {
                    moveTo(gx(16f), gy(4f))
                    quadTo(gx(19.5f), gy(6.5f), gx(16f), gy(12f))
                }
                canvas.drawPath(blade, p)
            }
            "news" -> {
                canvas.drawRoundRect(rect(3.5f, 4.5f, 20.5f, 19.5f), 1.5f * s, 1.5f * s, p)
                canvas.drawRect(rect(6.5f, 7.5f, 11.5f, 12f), p)
                line(14f, 8.5f, 18f, 8.5f)
                line(14f, 11.5f, 18f, 11.5f)
                line(6.5f, 15.5f, 18f, 15.5f)
            }
            "mic" -> {
                canvas.drawRoundRect(rect(9f, 3.5f, 15f, 13f), 3f * s, 3f * s, p)
                canvas.drawArc(rect(6f, 6.5f, 18f, 16.5f), 0f, 180f, false, p)
                line(12f, 16.5f, 12f, 20.5f)
                line(8.5f, 20.5f, 15.5f, 20.5f)
            }
            "compass" -> {
                circle(12f, 12f, 9f)
                val needle = Path().apply {
                    moveTo(gx(15.8f), gy(8.2f))
                    lineTo(gx(13.5f), gy(13.5f))
                    lineTo(gx(8.2f), gy(15.8f))
                    lineTo(gx(10.5f), gy(10.5f))
                    close()
                }
                canvas.drawPath(needle, p)
            }
            "search" -> {
                circle(10.5f, 10.5f, 6.5f)
                line(15.2f, 15.2f, 20.5f, 20.5f)
            }
            "download" -> {
                line(12f, 4f, 12f, 15.5f)
                val arrow = Path().apply {
                    moveTo(gx(7.5f), gy(11.5f))
                    lineTo(gx(12f), gy(16f))
                    lineTo(gx(16.5f), gy(11.5f))
                }
                canvas.drawPath(arrow, p)
                line(5f, 19.5f, 19f, 19.5f)
            }
            "sync" -> {
                canvas.drawArc(rect(4f, 4f, 20f, 20f), -160f, 130f, false, p)
                canvas.drawArc(rect(4f, 4f, 20f, 20f), 20f, 130f, false, p)
                line(16.5f, 6.5f, 19.5f, 8f)
                line(18.5f, 4.5f, 19.5f, 8f)
                line(7.5f, 17.5f, 4.5f, 16f)
                line(5.5f, 19.5f, 4.5f, 16f)
            }
            "social" -> {
                line(8.5f, 4f, 7f, 20f)
                line(17f, 4f, 15.5f, 20f)
                line(4f, 9f, 20f, 9f)
                line(3.5f, 15f, 19.5f, 15f)
            }
            "star" -> {
                val path = Path().apply {
                    moveTo(gx(12f), gy(3.2f))
                    lineTo(gx(14.7f), gy(8.8f))
                    lineTo(gx(20.8f), gy(9.6f))
                    lineTo(gx(16.4f), gy(13.8f))
                    lineTo(gx(17.5f), gy(19.8f))
                    lineTo(gx(12f), gy(16.9f))
                    lineTo(gx(6.5f), gy(19.8f))
                    lineTo(gx(7.6f), gy(13.8f))
                    lineTo(gx(3.2f), gy(9.6f))
                    lineTo(gx(9.3f), gy(8.8f))
                    close()
                }
                canvas.drawPath(path, p)
            }
            "bolt" -> {
                val path = Path().apply {
                    moveTo(gx(13.5f), gy(3f))
                    lineTo(gx(5.5f), gy(13.2f))
                    lineTo(gx(11.5f), gy(13.2f))
                    lineTo(gx(10.5f), gy(21f))
                    lineTo(gx(18.5f), gy(10.8f))
                    lineTo(gx(12.5f), gy(10.8f))
                    close()
                }
                canvas.drawPath(path, p)
            }
            "home" -> {
                val path = Path().apply {
                    moveTo(gx(3.5f), gy(11.5f))
                    lineTo(gx(12f), gy(4f))
                    lineTo(gx(20.5f), gy(11.5f))
                    moveTo(gx(6f), gy(9.5f))
                    lineTo(gx(6f), gy(20f))
                    lineTo(gx(18f), gy(20f))
                    lineTo(gx(18f), gy(9.5f))
                }
                canvas.drawPath(path, p)
            }
            "grid" -> {
                canvas.drawRoundRect(rect(4f, 4f, 10.5f, 10.5f), 1.2f * s, 1.2f * s, p)
                canvas.drawRoundRect(rect(13.5f, 4f, 20f, 10.5f), 1.2f * s, 1.2f * s, p)
                canvas.drawRoundRect(rect(4f, 13.5f, 10.5f, 20f), 1.2f * s, 1.2f * s, p)
                canvas.drawRoundRect(rect(13.5f, 13.5f, 20f, 20f), 1.2f * s, 1.2f * s, p)
            }
            "spark" -> {
                val path = Path().apply {
                    moveTo(gx(12f), gy(3f))
                    quadTo(gx(12.5f), gy(11.5f), gx(21f), gy(12f))
                    quadTo(gx(12.5f), gy(12.5f), gx(12f), gy(21f))
                    quadTo(gx(11.5f), gy(12.5f), gx(3f), gy(12f))
                    quadTo(gx(11.5f), gy(11.5f), gx(12f), gy(3f))
                    close()
                }
                canvas.drawPath(path, p)
            }
            else -> {
                canvas.drawRoundRect(rect(5f, 5f, 19f, 19f), 2f * s, 2f * s, p)
            }
        }
    }
}
