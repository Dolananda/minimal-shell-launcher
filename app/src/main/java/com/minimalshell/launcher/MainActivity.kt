package com.minimalshell.launcher

import android.Manifest
import android.app.Activity
import android.app.ActivityOptions
import android.view.WindowInsets
import android.view.animation.AccelerateInterpolator
import android.view.animation.DecelerateInterpolator
import android.content.BroadcastReceiver
import android.content.ClipData
import android.content.ClipboardManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.Typeface
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.net.Uri
import android.os.BatteryManager
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.provider.AlarmClock
import android.provider.Settings
import android.telephony.TelephonyManager
import android.text.Editable
import android.text.TextUtils
import android.text.TextWatcher
import android.view.GestureDetector
import android.view.Gravity
import android.view.HapticFeedbackConstants
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import android.view.ViewGroup
import android.view.WindowInsetsController
import android.view.WindowManager
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputMethodManager
import android.widget.ArrayAdapter
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.HorizontalScrollView
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ListView
import android.content.res.ColorStateList
import android.widget.ScrollView
import android.widget.SeekBar
import android.widget.TextView
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.Executors
import kotlin.math.abs

data class AppEntry(
    val label: String,
    val originalLabel: String,
    val packageName: String,
    val activityName: String
)

class MainActivity : Activity() {

    companion object {
        private const val REQ_CONTACTS = 101
        private const val REQ_CALL_PHONE = 102
        private const val REQ_EXPORT_BACKUP = 103
        private const val REQ_IMPORT_BACKUP = 104
        private const val REQ_IMPORT_FONT = 105
        private const val REQ_IMPORT_BG = 106
    }

    private lateinit var storage: Storage
    private lateinit var bundledIconEngine: BundledIconEngine
    private lateinit var iconPackManager: IconPackManager
    private lateinit var iconCache: AppIconCache
    private var activeTheme: LauncherTheme = Themes.NOTHING_DOT

    private lateinit var customBgImageView: ImageView
    private lateinit var overlayBgLayer: FrameLayout
    private lateinit var overlayBgImageView: ImageView
    private lateinit var overlayBgScrimView: View
    private var settingsBgPreviewImage: ImageView? = null
    private var settingsBgPreviewClock: TextView? = null
    private var settingsBgPreviewLabel: TextView? = null
    private var bgLoadToken = 0
    private var bgBlurRunnable: Runnable? = null
    private var activeSettingsPage: String? = null

    private val bgExecutor = Executors.newSingleThreadExecutor()
    private val mainHandler = Handler(Looper.getMainLooper())

    private var allApps: List<AppEntry> = emptyList()
    private var drawerFilteredApps: List<AppEntry> = emptyList()
    private var inlineMatchedApps: List<AppEntry> = emptyList()
    private var installedIconPacks: List<InstalledIconPack> = emptyList()
    private var pendingContactCommand: CommandAction? = null
    private var pendingCallNumber: String? = null
    private var lastCommandLength = 0
    private var lastDrawerQueryLength = 0
    private var activeInsightsRange = InsightsRange.TODAY

    // Home rearrange & scroll-safe full-screen swipe state
    private var isRearrangingHome = false
    private var homeTouchBlockedByStrip = false
    private var homeTouchInGlanceScroll = false
    private var homeDownScrollY = 0
    private var homeCanScrollUpAtDown = false
    private var homeCanScrollDownAtDown = false
    private var homeTouchOnHeader = false
    private val expandedTaskIds = mutableSetOf<Long>()
    private val expandedNoteIds = mutableSetOf<Long>()

    // Pending direct-uninstall tracking for post-uninstall themed trash toast
    private var pendingUninstallPkg: String? = null
    private var pendingUninstallLabel: String? = null

    // Timeline event reminder, calendar swipe guard & Hub card swipe / live timestamp state
    private val notifiedEventIds = mutableSetOf<Long>()
    private var isSwipingHubCard = false
    private var timelineSwipeBlockedByCalendar = false
    private val hubMetaViews = mutableListOf<Pair<TextView, NotificationEntry>>()

    // Drawer pull-down-at-top & A-Z scrubber state
    private var drawerDownX = 0f
    private var drawerDownY = 0f
    private var drawerWasAtTop = false
    private var drawerPullTriggered = false
    private var lastScrubbedLetter: String? = null
    private var lastScrubbedIndex = -1
    private val azLetterViews = mutableListOf<TextView>()

    // Settings scroll position preservation
    private val settingsRowScrollMap = mutableMapOf<String, HorizontalScrollView>()
    private val settingsRowSavedX = mutableMapOf<String, Int>()

    // Torch state
    private var cameraManager: CameraManager? = null
    private var torchCameraId: String? = null
    private var torchOn: Boolean = false
    private val torchCallback = object : CameraManager.TorchCallback() {
        override fun onTorchModeChanged(cameraId: String, enabled: Boolean) {
            if (cameraId == torchCameraId) {
                torchOn = enabled
                mainHandler.post { renderQuickChips() }
            }
        }
    }

    // Focus timer ticker
    private val focusTickRunnable = object : Runnable {
        override fun run() {
            updateFocusPill()
            if (isFocusActive()) {
                mainHandler.postDelayed(this, 1000L)
            }
        }
    }

    // Live Notification Hub timestamp ticker (updates every 15s only while Hub is open)
    private val hubTimeTickRunnable = object : Runnable {
        override fun run() {
            if (hubLayer.visibility == View.VISIBLE) {
                updateHubTimestampsLive()
                mainHandler.postDelayed(this, 15_000L)
            }
        }
    }

    // Root layers
    private lateinit var rootFrame: FrameLayout
    private lateinit var homeLayer: LinearLayout
    private lateinit var drawerLayer: LinearLayout
    private lateinit var hubLayer: LinearLayout
    private lateinit var timelineView: TimelineView
    private lateinit var insightsView: InsightsView
    private lateinit var settingsLayer: ScrollView
    private lateinit var themedSheetOverlay: ThemedSheetOverlay
    private lateinit var keypadOverlay: KeypadOverlay
    private lateinit var themedToastOverlay: ThemedToastOverlay

    // Dynamic system bar / notch / IME insets (API 30+ edge-to-edge)
    private var insetLeftPx = 0
    private var insetTopPx = 0
    private var insetRightPx = 0
    private var insetBottomPx = 0
    private var insetImeBottomPx = 0

    // Home UI components
    private lateinit var homeHeaderRow: LinearLayout
    private lateinit var clockText: TextView
    private lateinit var metaText: TextView
    private lateinit var focusPill: TextView
    private lateinit var hubBadgeBtn: TextView
    private lateinit var settingsIconBtn: TextView
    private lateinit var glanceContainer: AdaptiveGlanceLayout
    private lateinit var rearrangeBanner: LinearLayout
    private lateinit var rearrangeLabel: TextView
    private lateinit var rearrangeDoneBtn: TextView
    private lateinit var essentialsContainer: LinearLayout
    private lateinit var essentialsGridView: EssentialsGridView
    private lateinit var essentialsEmptyText: TextView
    private lateinit var previewContainer: LinearLayout
    private lateinit var chipScroll: HorizontalScrollView
    private lateinit var chipsContainer: LinearLayout
    private lateinit var commandBarContainer: LinearLayout
    private lateinit var commandInput: EditText
    private lateinit var commandSendBtn: TextView
    private lateinit var homeScroll: ScrollView

    // Drawer UI components
    private lateinit var drawerHeaderTitle: TextView
    private lateinit var drawerCloseBtn: TextView
    private lateinit var drawerSearchInput: EditText
    private lateinit var drawerListView: ListView
    private lateinit var azStrip: LinearLayout
    private lateinit var azBubble: TextView
    private var drawerAdapter: ArrayAdapter<AppEntry>? = null

    // Notification Hub UI components
    private lateinit var hubTitle: TextView
    private lateinit var hubBottomBar: LinearLayout
    private lateinit var hubClearAllBtn: TextView
    private lateinit var hubListContainer: LinearLayout

    // Settings UI container
    private lateinit var settingsContent: LinearLayout

    private lateinit var homeGestureDetector: GestureDetector
    private lateinit var overlayBackSwipeDetector: GestureDetector

    private val systemReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            when (intent?.action) {
                Intent.ACTION_TIME_TICK -> {
                    updateClockAndMeta()
                    renderGlance()
                    if (timelineView.visibility == View.VISIBLE) renderTimeline()
                    if (hubLayer.visibility == View.VISIBLE) updateHubTimestampsLive()
                }
                Intent.ACTION_BATTERY_CHANGED -> updateClockAndMeta()
                Intent.ACTION_USER_PRESENT -> {
                    storage.incrementUnlocks()
                    updateClockAndMeta()
                }
                Intent.ACTION_PACKAGE_ADDED, Intent.ACTION_PACKAGE_REMOVED -> {
                    val pkg = intent.data?.schemeSpecificPart
                    if (pkg != null) {
                        iconPackManager.invalidatePack(pkg)
                        if (intent.action == Intent.ACTION_PACKAGE_REMOVED &&
                            !intent.getBooleanExtra(Intent.EXTRA_REPLACING, false)
                        ) {
                            val removedLabel = if (pkg == pendingUninstallPkg && !pendingUninstallLabel.isNullOrBlank()) {
                                pendingUninstallLabel!!
                            } else {
                                allApps.firstOrNull { it.packageName == pkg }?.label
                            }
                            if (pkg == pendingUninstallPkg) {
                                pendingUninstallPkg = null
                                pendingUninstallLabel = null
                            }
                            val pinned = storage.getPinnedPackages()
                            if (pinned.remove(pkg)) storage.savePinnedPackages(pinned)
                            val hidden = storage.getHiddenPackages()
                            if (hidden.remove(pkg)) storage.saveHiddenPackages(hidden)
                            if (!removedLabel.isNullOrBlank()) {
                                showToast("Uninstalled $removedLabel", iconKind = "trash")
                            }
                        }
                    }
                    loadInstalledApps()
                    refreshInstalledIconPacks()
                }
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        storage = Storage(this)
        bundledIconEngine = BundledIconEngine(this)
        iconPackManager = IconPackManager(this)
        iconCache = AppIconCache(this, bundledIconEngine, iconPackManager)
        activeTheme = Themes.byId(storage.themeId)

        allApps = storage.getCachedApps()

        initTorch()

        homeGestureDetector = GestureDetector(this, object : GestureDetector.SimpleOnGestureListener() {
            override fun onFling(
                e1: MotionEvent?,
                e2: MotionEvent,
                velocityX: Float,
                velocityY: Float
            ): Boolean {
                if (e1 == null || !isHomeVisible()) return false
                val dy = e1.y - e2.y
                val dx = e2.x - e1.x
                val scrollMoved = abs(homeScroll.scrollY - homeDownScrollY) > dp(4)

                // Swipe UP -> All Apps only if Home did not scroll, not inside scrollable To-Do/Notes card, and at bottom edge
                if (dy > dp(75) && dy > abs(dx) * 1.25f && velocityY < -650) {
                    if (!homeTouchInGlanceScroll && !scrollMoved && !homeCanScrollDownAtDown && !homeScroll.canScrollVertically(1)) {
                        openDrawer()
                        return true
                    }
                    return false
                }
                // Swipe DOWN -> Notification Shade only from top header or when Home was at top edge outside scrollable card
                if (dy < -dp(75) && abs(dy) > abs(dx) * 1.25f && velocityY > 650) {
                    val atTopEdge = !homeTouchInGlanceScroll && !scrollMoved && !homeCanScrollUpAtDown &&
                        !homeScroll.canScrollVertically(-1) && homeScroll.scrollY == 0
                    if (homeTouchOnHeader || atTopEdge) {
                        expandNotificationShade()
                        return true
                    }
                    return false
                }
                // Swipe RIGHT -> Notification Hub
                if (dx > dp(70) && dx > abs(dy) * 1.25f && velocityX > 600) {
                    openHub()
                    return true
                }
                return false
            }

            override fun onDoubleTap(e: MotionEvent): Boolean {
                if (!storage.doubleTapCommandEnabled || !isHomeVisible() || isRearrangingHome) {
                    return false
                }
                if (isOnInteractiveHomeTarget(e)) return false
                focusCommandBar()
                return true
            }
        })

        // Swipe left anywhere in Notification Hub or Insights to return to Home
        overlayBackSwipeDetector = GestureDetector(this, object : GestureDetector.SimpleOnGestureListener() {
            override fun onFling(
                e1: MotionEvent?,
                e2: MotionEvent,
                velocityX: Float,
                velocityY: Float
            ): Boolean {
                if (e1 == null) return false
                val dx = e1.x - e2.x
                val dy = abs(e1.y - e2.y)
                if (dx > dp(64) && dx > dy * 1.25f && velocityX < -500) {
                    showHome()
                    return true
                }
                return false
            }
        })

        buildUI()
        setupEdgeToEdgeInsets()
        applyThemeToUI()
        bgExecutor.execute { bundledIconEngine.ensureLoaded() }
        loadInstalledApps()
        refreshInstalledIconPacks()
        preloadActiveIconPack()
        registerSystemReceivers()

        NotificationHubService.onChanged = {
            mainHandler.post {
                updateHubBadge()
                if (hubLayer.visibility == View.VISIBLE) renderHubContent()
            }
        }
        NotificationHubService.ensureBound(this, allowComponentBounce = false)
    }

    private fun isTouchInsideView(view: View, ev: MotionEvent): Boolean {
        if (view.visibility != View.VISIBLE) return false
        val loc = IntArray(2)
        view.getLocationOnScreen(loc)
        val x = ev.rawX
        val y = ev.rawY
        return x >= loc[0] && x <= loc[0] + view.width && y >= loc[1] && y <= loc[1] + view.height
    }

    private fun isOnInteractiveHomeTarget(ev: MotionEvent): Boolean {
        val interactive = listOf(
            clockText,
            metaText,
            focusPill,
            hubBadgeBtn,
            settingsIconBtn,
            previewContainer,
            chipScroll,
            commandBarContainer
        )
        if (interactive.any { isTouchInsideView(it, ev) }) return true

        if (glanceContainer.visibility == View.VISIBLE) {
            for (i in 0 until glanceContainer.childCount) {
                if (isTouchInsideView(glanceContainer.getChildAt(i), ev)) return true
            }
        }

        if (essentialsGridView.visibility == View.VISIBLE) {
            for (i in 0 until essentialsGridView.childCount) {
                val child = essentialsGridView.getChildAt(i)
                if (child is LinearLayout && isTouchInsideView(child, ev)) return true
            }
        }
        return false
    }

    private fun focusCommandBar() {
        rootFrame.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
        commandInput.requestFocus()
        commandInput.setSelection(commandInput.text?.length ?: 0)
        commandInput.post {
            val imm = getSystemService(Context.INPUT_METHOD_SERVICE) as InputMethodManager
            imm.showSoftInput(commandInput, InputMethodManager.SHOW_IMPLICIT)
        }
    }

    override fun dispatchTouchEvent(ev: MotionEvent): Boolean {
        if (!themedSheetOverlay.isVisible() &&
            keypadOverlay.visibility != View.VISIBLE &&
            !isSwipingHubCard &&
            (hubLayer.visibility == View.VISIBLE ||
                insightsView.visibility == View.VISIBLE ||
                timelineView.visibility == View.VISIBLE)
        ) {
            if (ev.actionMasked == MotionEvent.ACTION_DOWN) {
                timelineSwipeBlockedByCalendar =
                    timelineView.visibility == View.VISIBLE && timelineView.isTouchInsideCalendar(ev)
            }
            if (!timelineSwipeBlockedByCalendar && overlayBackSwipeDetector.onTouchEvent(ev)) {
                val cancel = MotionEvent.obtain(ev).apply { action = MotionEvent.ACTION_CANCEL }
                super.dispatchTouchEvent(cancel)
                cancel.recycle()
                return true
            }
            if (ev.actionMasked == MotionEvent.ACTION_UP || ev.actionMasked == MotionEvent.ACTION_CANCEL) {
                timelineSwipeBlockedByCalendar = false
            }
        } else if (isHomeVisible() && !isRearrangingHome) {
            if (ev.actionMasked == MotionEvent.ACTION_DOWN) {
                homeTouchBlockedByStrip =
                    isTouchInsideView(chipScroll, ev) || isTouchInsideView(commandBarContainer, ev)
                homeDownScrollY = homeScroll.scrollY
                homeCanScrollUpAtDown = homeScroll.canScrollVertically(-1)
                homeCanScrollDownAtDown = homeScroll.canScrollVertically(1)
                homeTouchOnHeader = isTouchInsideView(homeHeaderRow, ev)
                homeTouchInGlanceScroll = glanceContainer.isTouchInsideScrollableCard(ev)
            }
            if (!homeTouchBlockedByStrip) {
                if (homeGestureDetector.onTouchEvent(ev)) {
                    val cancel = MotionEvent.obtain(ev).apply { action = MotionEvent.ACTION_CANCEL }
                    super.dispatchTouchEvent(cancel)
                    cancel.recycle()
                    return true
                }
            }
            if (ev.actionMasked == MotionEvent.ACTION_UP || ev.actionMasked == MotionEvent.ACTION_CANCEL) {
                homeTouchBlockedByStrip = false
                homeTouchOnHeader = false
                homeTouchInGlanceScroll = false
            }
        }
        return super.dispatchTouchEvent(ev)
    }

    override fun onResume() {
        super.onResume()
        applyStatusBarVisibility()
        updateClockAndMeta()
        updateHubBadge()
        renderGlance()
        renderEssentials()
        startFocusTickerIfNeeded()
        NotificationHubService.ensureBound(this, allowComponentBounce = false)
        if (hubLayer.visibility == View.VISIBLE) {
            renderHubContent()
            startHubTimeTicker()
        }
        if (timelineView.visibility == View.VISIBLE) renderTimeline()
        if (insightsView.visibility == View.VISIBLE) loadInsights(activeInsightsRange)
        if (settingsLayer.visibility == View.VISIBLE) refreshInstalledIconPacks()
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) applyStatusBarVisibility()
    }

    override fun onPause() {
        super.onPause()
        mainHandler.removeCallbacksAndMessages(null)
        stopHubTimeTicker()
    }

    override fun onNewIntent(intent: Intent?) {
        super.onNewIntent(intent)
        returnToHome()
    }

    override fun onDestroy() {
        super.onDestroy()
        NotificationHubService.onChanged = null
        mainHandler.removeCallbacks(focusTickRunnable)
        runCatching { cameraManager?.unregisterTorchCallback(torchCallback) }
        runCatching { unregisterReceiver(systemReceiver) }
        iconCache.shutdown()
        bgExecutor.shutdownNow()
    }

    @Deprecated("Deprecated in Java")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (resultCode != RESULT_OK) return
        val uri = data?.data ?: return
        when (requestCode) {
            REQ_EXPORT_BACKUP -> {
                runCatching {
                    contentResolver.openOutputStream(uri)?.use { out ->
                        out.write(storage.exportBackupJson().toByteArray(Charsets.UTF_8))
                    }
                    showToast("Backup exported successfully")
                }.onFailure {
                    showToast("Failed to export backup")
                }
            }
            REQ_IMPORT_BACKUP -> {
                runCatching {
                    val bytes = readUriBytesBounded(uri, maxBytes = 5 * 1024 * 1024)
                    val json = bytes?.toString(Charsets.UTF_8)
                    if (json == null) {
                        showToast("Backup file too large (max 5 MB)")
                    } else if (json.isNotBlank() && storage.importBackupJson(json)) {
                        activeTheme = Themes.byId(storage.themeId)
                        iconCache.invalidate()
                        applyThemeToUI()
                        preloadActiveIconPack()
                        loadInstalledApps()
                        if (settingsLayer.visibility == View.VISIBLE) renderSettingsScreen()
                        showToast("Backup restored")
                    } else {
                        showToast("Invalid backup file")
                    }
                }.onFailure {
                    showToast("Failed to read backup file")
                }
            }
            REQ_IMPORT_FONT -> {
                val tmp = java.io.File(filesDir, "user_custom_font.tmp")
                runCatching {
                    val bytes = readUriBytesBounded(uri, maxBytes = 15 * 1024 * 1024)
                    if (bytes == null || bytes.size < 1024) {
                        showToast("Invalid or oversized font file (max 15 MB)")
                        return
                    }
                    tmp.writeBytes(bytes)
                    val tf = Typeface.createFromFile(tmp)
                    if (tf != null) {
                        val dest = FontManager.customFontFile(this)
                        if (dest.exists()) dest.delete()
                        if (!tmp.renameTo(dest)) {
                            tmp.copyTo(dest, overwrite = true)
                            tmp.delete()
                        }
                        FontManager.clearCustomFontCache()
                        storage.fontOverride = FontOverrides.CUSTOM
                        applyThemeToUI()
                        if (settingsLayer.visibility == View.VISIBLE) renderSettingsScreen()
                        showToast("Custom font applied")
                    } else {
                        tmp.delete()
                        showToast("Invalid font file (.ttf or .otf required)")
                    }
                }.onFailure {
                    tmp.delete()
                    showToast("Could not load font (.ttf or .otf required)")
                }
            }
            REQ_IMPORT_BG -> {
                showToast("Applying background…")
                bgExecutor.execute {
                    val ok = BackgroundManager.importFromUri(this, uri)
                    if (ok) {
                        BackgroundManager.loadBundle(this, storage.bgBlur, storage.bgLiquidGlass)
                    }
                    mainHandler.post {
                        if (isDestroyed || isFinishing) return@post
                        if (ok) {
                            iconCache.invalidate()
                            applyThemeToUI()
                            if (settingsLayer.visibility == View.VISIBLE) renderSettingsScreen()
                            showToast("Custom background applied")
                        } else {
                            showToast("Could not load image")
                        }
                    }
                }
            }
        }
    }

    override fun onRequestPermissionsResult(
        requestCode: Int,
        permissions: Array<out String>,
        grantResults: IntArray
    ) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        when (requestCode) {
            REQ_CONTACTS -> {
                val granted = grantResults.isNotEmpty() && grantResults[0] == PackageManager.PERMISSION_GRANTED
                val pending = pendingContactCommand
                pendingContactCommand = null
                if (granted && pending != null) {
                    when (pending) {
                        is CommandAction.Call -> executeCall(pending.target)
                        is CommandAction.Message -> executeMessage(pending.target, pending.body)
                        is CommandAction.WhatsApp -> executeWhatsApp(pending.target, pending.body)
                        else -> {}
                    }
                } else if (!granted) {
                    showToast("Contacts permission denied — use phone numbers directly")
                }
            }
            REQ_CALL_PHONE -> {
                val granted = grantResults.isNotEmpty() && grantResults[0] == PackageManager.PERMISSION_GRANTED
                val number = pendingCallNumber
                pendingCallNumber = null
                if (number != null) {
                    if (granted) {
                        placeDirectCall(number)
                    } else {
                        showToast("Call permission denied — opening dialer instead")
                        openDialer(number)
                    }
                } else if (settingsLayer.visibility == View.VISIBLE) {
                    renderSettingsScreen()
                }
            }
        }
    }

    @Deprecated("Deprecated in Java")
    override fun onBackPressed() {
        when {
            keypadOverlay.visibility == View.VISIBLE -> keypadOverlay.dismiss(countAsAvoided = true)
            themedSheetOverlay.isVisible() -> themedSheetOverlay.dismiss()
            isRearrangingHome -> setRearrangeMode(false)
            timelineView.visibility == View.VISIBLE -> showHome()
            insightsView.visibility == View.VISIBLE -> showHome()
            settingsLayer.visibility == View.VISIBLE -> handleSettingsBack()
            drawerLayer.visibility == View.VISIBLE -> showHome()
            hubLayer.visibility == View.VISIBLE -> showHome()
            commandInput.text.isNotEmpty() -> {
                commandInput.setText("")
                hideKeyboard()
            }
            else -> {
                // Default launcher stays on Home
            }
        }
    }

    private fun isHomeVisible(): Boolean =
        drawerLayer.visibility != View.VISIBLE &&
            hubLayer.visibility != View.VISIBLE &&
            timelineView.visibility != View.VISIBLE &&
            insightsView.visibility != View.VISIBLE &&
            settingsLayer.visibility != View.VISIBLE &&
            !themedSheetOverlay.isVisible() &&
            keypadOverlay.visibility != View.VISIBLE

    private fun isFocusActive(): Boolean = storage.focusEndTimeMillis > System.currentTimeMillis()

    private fun activeExternalPack(): String? = storage.getThemeIconPack(activeTheme.id)
    private fun activeTintExternal(): Boolean = storage.getThemeTintExternal(activeTheme.id)
    private fun activeFramedExternal(): Boolean = storage.externalIconFrame == IconFrameModes.FRAMED

    private fun refreshInstalledIconPacks() {
        bgExecutor.execute {
            val packs = iconPackManager.getInstalledPacks()
            mainHandler.post {
                installedIconPacks = packs
                if (settingsLayer.visibility == View.VISIBLE) renderSettingsScreen()
            }
        }
    }

    private fun preloadActiveIconPack() {
        val packPkg = activeExternalPack() ?: return
        bgExecutor.execute {
            val loaded = iconPackManager.loadPackSync(packPkg)
            mainHandler.post {
                if (loaded != null && activeExternalPack() == packPkg) {
                    iconCache.invalidate()
                    renderEssentials()
                    refreshDrawerList(drawerSearchInput.text?.toString().orEmpty())
                }
            }
        }
    }

    @Suppress("WrongConstant", "PrivateApi")
    private fun expandNotificationShade() {
        val opened = runCatching {
            val service = getSystemService("statusbar") ?: return@runCatching false
            val statusBarManager = Class.forName("android.app.StatusBarManager")
            val expand = statusBarManager.getMethod("expandNotificationsPanel")
            expand.invoke(service)
            true
        }.getOrDefault(false)
        if (!opened) {
            openHub()
        }
    }

    private fun initTorch() {
        runCatching {
            val cm = getSystemService(Context.CAMERA_SERVICE) as CameraManager
            cameraManager = cm
            torchCameraId = cm.cameraIdList.firstOrNull { id ->
                val chars = cm.getCameraCharacteristics(id)
                val hasFlash = chars.get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
                val isBack = chars.get(CameraCharacteristics.LENS_FACING) == CameraCharacteristics.LENS_FACING_BACK
                hasFlash && isBack
            } ?: cm.cameraIdList.firstOrNull { id ->
                cm.getCameraCharacteristics(id).get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
            }
            cm.registerTorchCallback(torchCallback, mainHandler)
        }
    }

    private fun toggleTorch() {
        val cm = cameraManager
        val id = torchCameraId
        if (cm == null || id == null) {
            showToast("Flashlight unavailable")
            return
        }
        runCatching {
            cm.setTorchMode(id, !torchOn)
            torchOn = !torchOn
            renderQuickChips()
        }.onFailure {
            showToast("Could not toggle flashlight")
        }
    }

    private fun registerSystemReceivers() {
        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_TIME_TICK)
            addAction(Intent.ACTION_USER_PRESENT)
            addAction(Intent.ACTION_BATTERY_CHANGED)
        }
        safeRegister(filter)

        val pkgFilter = IntentFilter().apply {
            addAction(Intent.ACTION_PACKAGE_ADDED)
            addAction(Intent.ACTION_PACKAGE_REMOVED)
            addDataScheme("package")
        }
        safeRegister(pkgFilter)
    }

    private fun safeRegister(filter: IntentFilter) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            registerReceiver(systemReceiver, filter, Context.RECEIVER_NOT_EXPORTED)
        } else {
            @Suppress("UnspecifiedRegisterReceiverFlag")
            registerReceiver(systemReceiver, filter)
        }
    }

    private fun buildUI() {
        rootFrame = FrameLayout(this)

        customBgImageView = ImageView(this).apply {
            scaleType = ImageView.ScaleType.CENTER_CROP
            visibility = View.GONE
        }
        rootFrame.addView(
            customBgImageView,
            FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
        )

        buildHomeLayer()
        buildDrawerLayer()
        buildHubLayer()
        timelineView = TimelineView(
            context = this,
            onClose = { showHome() },
            onAddEvent = { dayStart -> showAddTimelineEventSheet(dayStart) },
            onToggleTask = { task ->
                storage.toggleTask(task.id)
                renderTimeline()
                renderGlance()
            },
            onLongPressTask = { task -> showTaskOptionsSheet(task) }
        )
        insightsView = InsightsView(
            context = this,
            onClose = { showHome() },
            onSelectRange = { range -> loadInsights(range) },
            onRequestUsageAccess = {
                safeStartActivity(
                    Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS),
                    "Open Android Settings > Usage Access"
                )
            }
        )
        buildSettingsLayer()
        themedSheetOverlay = ThemedSheetOverlay(this)
        keypadOverlay = KeypadOverlay(this)
        themedToastOverlay = ThemedToastOverlay(this)

        val match = FrameLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT
        )
        overlayBgLayer = FrameLayout(this).apply {
            visibility = View.GONE
            isClickable = false
            isFocusable = false
        }
        overlayBgImageView = ImageView(this).apply {
            scaleType = ImageView.ScaleType.CENTER_CROP
        }
        overlayBgScrimView = View(this)
        overlayBgLayer.addView(overlayBgImageView, match)
        overlayBgLayer.addView(overlayBgScrimView, match)

        rootFrame.addView(homeLayer, match)
        rootFrame.addView(overlayBgLayer, match)
        rootFrame.addView(drawerLayer, match)
        rootFrame.addView(hubLayer, match)
        rootFrame.addView(timelineView, match)
        rootFrame.addView(insightsView, match)
        rootFrame.addView(settingsLayer, match)
        rootFrame.addView(themedSheetOverlay, match)
        rootFrame.addView(keypadOverlay, match)
        rootFrame.addView(themedToastOverlay, match)

        setContentView(rootFrame)
    }

    private fun setupEdgeToEdgeInsets() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            window.attributes = window.attributes.apply {
                layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
            }
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            window.setDecorFitsSystemWindows(false)
            window.statusBarColor = Color.TRANSPARENT
            window.navigationBarColor = Color.TRANSPARENT
            rootFrame.setOnApplyWindowInsetsListener { _, insets ->
                val sys = insets.getInsets(
                    WindowInsets.Type.systemBars() or WindowInsets.Type.displayCutout()
                )
                val ime = insets.getInsets(WindowInsets.Type.ime())
                insetLeftPx = sys.left
                insetTopPx = sys.top
                insetRightPx = sys.right
                insetBottomPx = sys.bottom
                insetImeBottomPx = maxOf(sys.bottom, ime.bottom)
                applySystemInsets()
                WindowInsets.CONSUMED
            }
            rootFrame.requestApplyInsets()
        }
    }

    private fun applyStatusBarVisibility() {
        val hide = storage.hideStatusBar
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            window.insetsController?.let { controller ->
                if (hide) {
                    controller.systemBarsBehavior =
                        WindowInsetsController.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
                    controller.hide(WindowInsets.Type.statusBars())
                } else {
                    controller.show(WindowInsets.Type.statusBars())
                }
            }
        } else {
            @Suppress("DEPRECATION")
            if (hide) {
                window.addFlags(WindowManager.LayoutParams.FLAG_FULLSCREEN)
            } else {
                window.clearFlags(WindowManager.LayoutParams.FLAG_FULLSCREEN)
            }
        }
    }

    private fun applySystemInsets() {
        homeLayer.setPadding(
            dp(20) + insetLeftPx,
            dp(16) + insetTopPx,
            dp(20) + insetRightPx,
            dp(14) + insetImeBottomPx
        )
        drawerLayer.setPadding(
            dp(18) + insetLeftPx,
            dp(14) + insetTopPx,
            dp(8) + insetRightPx,
            dp(12) + insetImeBottomPx
        )
        hubLayer.setPadding(
            dp(20) + insetLeftPx,
            dp(16) + insetTopPx,
            dp(20) + insetRightPx,
            dp(16) + insetBottomPx
        )
        timelineView.setSystemInsets(insetLeftPx, insetTopPx, insetRightPx, insetBottomPx)
        insightsView.setSystemInsets(insetLeftPx, insetTopPx, insetRightPx, insetBottomPx)
        settingsContent.setPadding(
            dp(20) + insetLeftPx,
            dp(16) + insetTopPx,
            dp(20) + insetRightPx,
            dp(32) + insetBottomPx
        )
        themedSheetOverlay.setSystemInsets(insetLeftPx, insetRightPx, insetImeBottomPx)
        keypadOverlay.setPadding(insetLeftPx, insetTopPx, insetRightPx, insetBottomPx)
        themedToastOverlay.setSystemInsets(insetLeftPx, insetRightPx, insetImeBottomPx)
    }

    private fun buildHomeLayer() {
        homeLayer = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20), dp(22), dp(20), dp(14))
        }

        homeHeaderRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.TOP
        }

        val clockCol = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        }

        clockText = TextView(this).apply {
            textSize = 48f
            setOnClickListener {
                runCatching { startActivity(Intent(AlarmClock.ACTION_SHOW_ALARMS)) }
            }
        }

        metaText = TextView(this).apply {
            textSize = 13f
            setPadding(dp(2), dp(2), 0, dp(6))
            setOnClickListener { openTimeline() }
        }

        focusPill = TextView(this).apply {
            textSize = 12f
            letterSpacing = 0.08f
            visibility = View.GONE
            setPadding(dp(10), dp(4), dp(10), dp(4))
            setOnClickListener {
                storage.focusEndTimeMillis = 0L
                updateFocusPill()
                showToast("Focus session stopped")
            }
        }

        clockCol.addView(clockText)
        clockCol.addView(metaText)
        clockCol.addView(focusPill, LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT
        ).apply { topMargin = dp(4); bottomMargin = dp(4) })

        val rightActions = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(0, dp(6), 0, 0)
        }

        hubBadgeBtn = TextView(this).apply {
            textSize = 11f
            visibility = View.GONE
            setPadding(dp(9), dp(5), dp(9), dp(5))
            setOnClickListener { openHub() }
        }

        settingsIconBtn = TextView(this).apply {
            text = "⋯"
            textSize = 18f
            gravity = Gravity.CENTER
            setPadding(dp(10), dp(3), dp(10), dp(3))
            setOnClickListener { openSettings() }
        }

        rightActions.addView(hubBadgeBtn, LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT
        ).apply { rightMargin = dp(6) })
        rightActions.addView(settingsIconBtn)

        homeHeaderRow.addView(clockCol)
        homeHeaderRow.addView(rightActions)
        homeLayer.addView(homeHeaderRow)

        homeScroll = ScrollView(this).apply {
            isVerticalScrollBarEnabled = false
            isFillViewport = true
            clipChildren = false
            clipToPadding = false
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f
            )
            addOnLayoutChangeListener { _, _, top, _, bottom, _, oldTop, _, oldBottom ->
                if ((bottom - top) != (oldBottom - oldTop)) {
                    updateGlanceBudget()
                }
            }
        }

        val scrollInner = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            clipChildren = false
            clipToPadding = false
            setPadding(0, dp(10), 0, dp(16))
        }

        glanceContainer = AdaptiveGlanceLayout(this)

        rearrangeBanner = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            visibility = View.GONE
            setPadding(dp(12), dp(8), dp(8), dp(8))
        }
        rearrangeLabel = TextView(this).apply {
            text = "DRAG APPS TO REARRANGE"
            textSize = 11f
            letterSpacing = 0.12f
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        }
        rearrangeDoneBtn = TextView(this).apply {
            text = "Done"
            textSize = 12.5f
            gravity = Gravity.CENTER
            setPadding(dp(14), dp(6), dp(14), dp(6))
            setOnClickListener {
                performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
                setRearrangeMode(false)
            }
        }
        rearrangeBanner.addView(rearrangeLabel)
        rearrangeBanner.addView(rearrangeDoneBtn)

        essentialsContainer = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            clipChildren = false
            clipToPadding = false
            setPadding(0, dp(6), 0, dp(8))
        }

        essentialsEmptyText = TextView(this).apply {
            text = "Swipe up for All Apps, swipe right for Notification Hub. Long-press any app to pin essentials here."
            textSize = 14f
            visibility = View.GONE
            setPadding(dp(2), dp(12), dp(2), dp(12))
        }

        essentialsGridView = EssentialsGridView(this)
        essentialsContainer.addView(essentialsEmptyText, LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
        ))
        essentialsContainer.addView(essentialsGridView, LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
        ))

        scrollInner.addView(glanceContainer)
        scrollInner.addView(rearrangeBanner, LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
        ).apply { bottomMargin = dp(8) })
        scrollInner.addView(essentialsContainer)
        homeScroll.addView(scrollInner)
        homeLayer.addView(homeScroll)

        previewContainer = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            visibility = View.GONE
            setPadding(dp(12), dp(8), dp(12), dp(8))
        }
        val previewLp = LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
        ).apply { bottomMargin = dp(8) }
        homeLayer.addView(previewContainer, previewLp)

        chipScroll = HorizontalScrollView(this).apply {
            isHorizontalScrollBarEnabled = false
        }
        chipsContainer = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            setPadding(0, dp(4), 0, dp(8))
        }
        chipScroll.addView(chipsContainer)
        homeLayer.addView(chipScroll)

        commandBarContainer = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(16), dp(6), dp(8), dp(6))
        }

        commandInput = EditText(this).apply {
            hint = "Type app or command..."
            textSize = 15f
            isSingleLine = true
            background = null
            imeOptions = EditorInfo.IME_ACTION_GO
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
            setPadding(0, dp(8), dp(8), dp(8))
            setOnEditorActionListener { _, actionId, _ ->
                if (actionId == EditorInfo.IME_ACTION_GO || actionId == EditorInfo.IME_ACTION_DONE) {
                    executeCommandInput()
                    true
                } else false
            }
            addTextChangedListener(object : TextWatcher {
                override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
                override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {}
                override fun afterTextChanged(s: Editable?) {
                    val text = s?.toString().orEmpty()
                    val isTypingForward = text.length > lastCommandLength
                    lastCommandLength = text.length
                    updateCommandPreview(text, allowAutoLaunch = isTypingForward)
                }
            })
        }

        commandSendBtn = TextView(this).apply {
            text = "→"
            textSize = 18f
            gravity = Gravity.CENTER
            setOnClickListener { executeCommandInput() }
        }
        val sendLp = LinearLayout.LayoutParams(dp(40), dp(36))

        commandBarContainer.addView(commandInput)
        commandBarContainer.addView(commandSendBtn, sendLp)
        homeLayer.addView(commandBarContainer)
    }

    private fun buildDrawerLayer() {
        drawerLayer = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            visibility = View.GONE
            setPadding(dp(18), dp(18), dp(8), dp(12))
        }

        val topRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(0, 0, dp(10), dp(10))
        }

        drawerHeaderTitle = TextView(this).apply {
            text = "ALL APPS"
            textSize = 13f
            letterSpacing = 0.16f
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        }

        drawerCloseBtn = TextView(this).apply {
            text = "✕"
            textSize = 18f
            setPadding(dp(12), dp(6), dp(6), dp(6))
            setOnClickListener { showHome() }
        }

        topRow.addView(drawerHeaderTitle)
        topRow.addView(drawerCloseBtn)
        drawerLayer.addView(topRow)

        drawerSearchInput = EditText(this).apply {
            hint = "Search apps..."
            textSize = 15f
            isSingleLine = true
            setPadding(dp(14), dp(10), dp(14), dp(10))
            addTextChangedListener(object : TextWatcher {
                override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
                override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {}
                override fun afterTextChanged(s: Editable?) {
                    val text = s?.toString().orEmpty()
                    val isTypingForward = text.length > lastDrawerQueryLength
                    lastDrawerQueryLength = text.length
                    refreshDrawerList(text, allowAutoLaunch = isTypingForward, preserveScroll = false)
                }
            })
        }
        val searchLp = LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
        ).apply {
            rightMargin = dp(10)
            bottomMargin = dp(10)
        }
        drawerLayer.addView(drawerSearchInput, searchLp)

        val bodyRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f
            )
        }

        drawerListView = ListView(this).apply {
            divider = null
            dividerHeight = 0
            isVerticalScrollBarEnabled = false
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1f)
            setOnItemClickListener { _, view, position, _ ->
                drawerFilteredApps.getOrNull(position)?.let { requestLaunchApp(it, view) }
            }
            setOnItemLongClickListener { _, _, position, _ ->
                drawerFilteredApps.getOrNull(position)?.let { showAppOptionsDialog(it) }
                true
            }
            setOnTouchListener { _, ev ->
                handleDrawerPullToSearch(ev)
                false
            }
        }

        azStrip = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            layoutParams = LinearLayout.LayoutParams(dp(26), ViewGroup.LayoutParams.MATCH_PARENT)
        }

        bodyRow.addView(drawerListView)
        bodyRow.addView(azStrip)

        val drawerBodyFrame = FrameLayout(this).apply {
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f
            )
        }
        bodyRow.layoutParams = FrameLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT
        )
        drawerBodyFrame.addView(bodyRow)

        azBubble = TextView(this).apply {
            textSize = 24f
            gravity = Gravity.CENTER
            visibility = View.GONE
            alpha = 0f
            elevation = dp(6).toFloat()
        }
        drawerBodyFrame.addView(azBubble, FrameLayout.LayoutParams(
            dp(54), dp(54), Gravity.END or Gravity.TOP
        ).apply { rightMargin = dp(38) })

        drawerLayer.addView(drawerBodyFrame)
    }

    private fun handleDrawerPullToSearch(ev: MotionEvent) {
        when (ev.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                drawerDownX = ev.x
                drawerDownY = ev.y
                drawerWasAtTop = !drawerListView.canScrollVertically(-1)
                drawerPullTriggered = false
            }
            MotionEvent.ACTION_MOVE -> {
                if (drawerWasAtTop && !drawerPullTriggered && !drawerListView.canScrollVertically(-1)) {
                    val dy = ev.y - drawerDownY
                    val dx = abs(ev.x - drawerDownX)
                    if (dy > dp(44) && dy > dx * 1.2f) {
                        drawerPullTriggered = true
                        focusDrawerSearch()
                    }
                }
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                drawerWasAtTop = false
                drawerPullTriggered = false
            }
        }
    }

    private fun focusDrawerSearch() {
        drawerSearchInput.requestFocus()
        drawerSearchInput.setSelection(drawerSearchInput.text?.length ?: 0)
        val imm = getSystemService(Context.INPUT_METHOD_SERVICE) as InputMethodManager
        imm.showSoftInput(drawerSearchInput, InputMethodManager.SHOW_IMPLICIT)
    }

    private fun buildHubLayer() {
        hubLayer = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            visibility = View.GONE
            setPadding(dp(20), dp(22), dp(20), dp(16))
        }

        val topRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(0, 0, 0, dp(14))
        }

        hubTitle = TextView(this).apply {
            text = "NOTIFICATION HUB"
            textSize = 13f
            letterSpacing = 0.16f
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        }

        topRow.addView(hubTitle)
        hubLayer.addView(topRow)

        val scroll = ScrollView(this).apply {
            isVerticalScrollBarEnabled = false
            isFillViewport = true
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f
            )
        }
        hubListContainer = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
            )
        }
        scroll.addView(hubListContainer)
        hubLayer.addView(scroll)

        // Bottom-centered clear-all button — shown only when notifications are present
        hubBottomBar = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
            visibility = View.GONE
            setPadding(0, dp(12), 0, dp(4))
        }
        hubClearAllBtn = TextView(this).apply {
            text = "✕"
            textSize = 19f
            gravity = Gravity.CENTER
            contentDescription = "Clear all notifications"
            setOnClickListener {
                performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
                NotificationHubService.clearAll(storage.getMutedHubPackages())
                showToast("Notifications cleared")
            }
        }
        hubBottomBar.addView(hubClearAllBtn, LinearLayout.LayoutParams(dp(52), dp(52)))
        hubLayer.addView(hubBottomBar)
    }

    private fun buildSettingsLayer() {
        settingsLayer = ScrollView(this).apply {
            visibility = View.GONE
            isVerticalScrollBarEnabled = false
        }
        settingsContent = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20), dp(22), dp(20), dp(32))
        }
        settingsLayer.addView(settingsContent)
    }

    private fun currentUiFont(): Typeface = activeTheme.uiTypeface(this, storage.fontOverride)
    private fun currentBoldFont(): Typeface = activeTheme.boldTypeface(this, storage.fontOverride)
    private fun currentClockFont(): Typeface = activeTheme.clockTypeface(this, storage.fontOverride)
    private fun currentMonoFont(): Typeface = activeTheme.monoTypeface(this)
    private fun currentMonoBoldFont(): Typeface = activeTheme.monoBoldTypeface(this)
    private fun scaledSp(baseSp: Float): Float = baseSp * activeTheme.effectiveUiTextScale(storage.fontOverride)
    private fun scaledClockSp(baseSp: Float): Float = baseSp * activeTheme.effectiveClockTextScale(storage.fontOverride)

    private fun applyThemeToUI(reloadBackground: Boolean = true) {
        val baseTheme = Themes.byId(storage.themeId)
        val hasCustomBg = BackgroundManager.hasCustomBackground(this)
        val glassOn = storage.bgLiquidGlass
        activeTheme = if (hasCustomBg) {
            BackgroundManager.resolveThemeFromCache(baseTheme, storage.bgOpacity, storage.bgContrastMode)
                .copy(liquidGlass = glassOn)
        } else {
            baseTheme.copy(liquidGlass = glassOn)
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            window.statusBarColor = Color.TRANSPARENT
            window.navigationBarColor = Color.TRANSPARENT
        } else {
            window.statusBarColor = activeTheme.bg
            window.navigationBarColor = activeTheme.bg
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val mask = WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS or
                WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS
            window.insetsController?.setSystemBarsAppearance(
                if (activeTheme.isLight) mask else 0, mask
            )
        } else {
            @Suppress("DEPRECATION")
            var flags = window.decorView.systemUiVisibility
            @Suppress("DEPRECATION")
            flags = if (activeTheme.isLight) {
                flags or View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR
            } else {
                flags and View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR.inv()
            }
            @Suppress("DEPRECATION")
            window.decorView.systemUiVisibility = flags
        }

        applyStatusBarVisibility()

        val radius = activeTheme.cornerRadiusDp
        val pillRadius = minOf(radius + 6, 26)
        if (hasCustomBg) {
            rootFrame.setBackgroundColor(baseTheme.bg)
            homeLayer.background = null
            drawerLayer.background = null
            hubLayer.background = null
            overlayBgLayer.setBackgroundColor(baseTheme.bg)
            if (glassOn) {
                overlayBgScrimView.background = liquidGlassBackdropScrim(activeTheme.isLight)
            } else {
                overlayBgScrimView.setBackgroundColor(
                    if (activeTheme.isLight) Color.argb(92, 248, 248, 250)
                    else Color.argb(110, 6, 8, 12)
                )
            }
        } else {
            rootFrame.setBackgroundColor(activeTheme.bg)
            homeLayer.background = themeBackdropDrawable(activeTheme)
            drawerLayer.background = themeBackdropDrawable(activeTheme)
            hubLayer.background = themeBackdropDrawable(activeTheme)
            overlayBgLayer.visibility = View.GONE
        }
        settingsLayer.background = themeBackdropDrawable(activeTheme)
        if (reloadBackground) applyCustomBackground()

        clockText.setTextColor(activeTheme.textPrimary)
        clockText.typeface = currentClockFont()
        clockText.textSize = scaledClockSp(48f)
        clockText.letterSpacing = activeTheme.clockLetterSpacing

        metaText.setTextColor(activeTheme.textSecondary)
        metaText.typeface = currentUiFont()
        metaText.textSize = scaledSp(13f)
        if (hasCustomBg && !activeTheme.isLight) {
            val shadowColor = Color.argb(185, 0, 0, 0)
            clockText.setShadowLayer(dp(4).toFloat(), 0f, dp(1).toFloat(), shadowColor)
            metaText.setShadowLayer(dp(3).toFloat(), 0f, dp(1).toFloat(), shadowColor)
        } else {
            clockText.setShadowLayer(0f, 0f, 0f, Color.TRANSPARENT)
            metaText.setShadowLayer(0f, 0f, 0f, Color.TRANSPARENT)
        }

        focusPill.typeface = currentMonoFont()
        focusPill.setTextColor(activeTheme.accentText)
        focusPill.background = roundedDrawable(activeTheme.accent, Color.TRANSPARENT, minOf(radius, 12), 0)

        hubBadgeBtn.typeface = currentMonoBoldFont()
        hubBadgeBtn.setTextColor(activeTheme.textPrimary)
        hubBadgeBtn.background = themeCardDrawable(activeTheme, minOf(radius, 12))

        settingsIconBtn.setTextColor(activeTheme.textPrimary)
        settingsIconBtn.background = themeCardDrawable(activeTheme, minOf(radius, 12))

        previewContainer.background = if (activeTheme.liquidGlass) {
            liquidGlassDrawable(activeTheme, minOf(radius, 14))
        } else {
            roundedDrawable(activeTheme.surface, activeTheme.border, minOf(radius, 14), 1)
        }

        commandBarContainer.background = if (activeTheme.liquidGlass) {
            liquidGlassDrawable(activeTheme, pillRadius)
        } else {
            roundedDrawable(activeTheme.surface, activeTheme.border, pillRadius, 1)
        }
        commandInput.setTextColor(activeTheme.textPrimary)
        commandInput.setHintTextColor(activeTheme.textSecondary)
        commandInput.typeface = currentUiFont()
        commandInput.textSize = scaledSp(15f)

        updateSendButtonState(commandInput.text.isNotEmpty())

        drawerHeaderTitle.setTextColor(activeTheme.textSecondary)
        drawerHeaderTitle.typeface = currentMonoFont()
        drawerCloseBtn.setTextColor(activeTheme.textPrimary)

        drawerSearchInput.setTextColor(activeTheme.textPrimary)
        drawerSearchInput.setHintTextColor(activeTheme.textSecondary)
        drawerSearchInput.typeface = currentUiFont()
        drawerSearchInput.textSize = scaledSp(15f)
        drawerSearchInput.background = if (activeTheme.liquidGlass) {
            liquidGlassDrawable(activeTheme, minOf(radius, 14))
        } else {
            roundedDrawable(activeTheme.surface, activeTheme.border, minOf(radius, 14), 1)
        }

        hubTitle.setTextColor(activeTheme.textSecondary)
        hubTitle.typeface = currentMonoFont()
        hubClearAllBtn.setTextColor(activeTheme.textPrimary)
        hubClearAllBtn.background = themeCardDrawable(activeTheme, radiusDp = if (activeTheme.cornerRadiusDp == 0) 0 else 26)

        rearrangeBanner.background = if (activeTheme.liquidGlass) {
            liquidGlassDrawable(activeTheme, minOf(radius, 12), selected = true)
        } else {
            roundedDrawable(activeTheme.surface, activeTheme.accent, minOf(radius, 12), 1)
        }
        rearrangeLabel.setTextColor(activeTheme.textPrimary)
        rearrangeLabel.typeface = currentMonoBoldFont()
        rearrangeDoneBtn.setTextColor(activeTheme.accentText)
        rearrangeDoneBtn.typeface = currentBoldFont()
        rearrangeDoneBtn.background = themeAccentDrawable(activeTheme, minOf(radius, 10))

        essentialsEmptyText.setTextColor(activeTheme.textSecondary)
        essentialsEmptyText.typeface = currentUiFont()
        essentialsEmptyText.textSize = scaledSp(14f)

        azBubble.setTextColor(activeTheme.accentText)
        azBubble.typeface = currentMonoBoldFont()
        azBubble.background = roundedDrawable(activeTheme.accent, Color.TRANSPARENT, minOf(radius, 14), 0)

        essentialsGridView.clearRenderCache()
        renderQuickChips()
        renderGlance()
        renderEssentials()
        renderAzStrip()
        refreshDrawerList(drawerSearchInput.text?.toString().orEmpty())
        updateClockAndMeta()
        updateHubBadge()
        updateFocusPill()
    }

    private fun updateSendButtonState(active: Boolean) {
        val radius = minOf(activeTheme.cornerRadiusDp + 2, 18)
        if (active) {
            commandSendBtn.background = themeAccentDrawable(activeTheme, radius)
            commandSendBtn.setTextColor(activeTheme.accentText)
        } else {
            commandSendBtn.background = if (activeTheme.liquidGlass) {
                themeCardDrawable(activeTheme, radius)
            } else {
                pressableDrawable(
                    fillColor = activeTheme.bg,
                    strokeColor = activeTheme.border,
                    pressedFillColor = activeTheme.surface,
                    pressedStrokeColor = activeTheme.accent,
                    radiusDp = radius,
                    strokeDp = 1
                )
            }
            commandSendBtn.setTextColor(activeTheme.textSecondary)
        }
    }

    private fun renderQuickChips() {
        chipsContainer.removeAllViews()
        val torchLabel = if (torchOn) "● Torch" else "Torch"
        val chips = listOf(
            "All Apps" to { openDrawer() },
            "Timeline" to { openTimeline() },
            "Hub" to { openHub() },
            "- To-Do" to { prefillCommand("- ") },
            "# Note" to { prefillCommand("# ") },
            "Focus" to { startFocusSession(25) },
            torchLabel to { toggleTorch() },
            "= Calc" to { prefillCommand("= ") }
        )
        val chipRadius = minOf(activeTheme.cornerRadiusDp, 14)
        chips.forEach { (label, action) ->
            val isTorchActive = label.startsWith("●")
            val tv = TextView(this).apply {
                text = label
                textSize = scaledSp(12f)
                typeface = currentUiFont()
                setTextColor(if (isTorchActive) activeTheme.accentText else activeTheme.textSecondary)
                background = if (isTorchActive) {
                    themeAccentDrawable(activeTheme, chipRadius)
                } else {
                    themeCardDrawable(activeTheme, chipRadius)
                }
                setPadding(dp(12), dp(6), dp(12), dp(6))
                setOnClickListener {
                    performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
                    action()
                }
            }
            val lp = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { rightMargin = dp(8) }
            chipsContainer.addView(tv, lp)
        }
    }

    private fun prefillCommand(prefix: String) {
        commandInput.setText(prefix)
        commandInput.setSelection(prefix.length)
        commandInput.requestFocus()
        val imm = getSystemService(Context.INPUT_METHOD_SERVICE) as InputMethodManager
        imm.showSoftInput(commandInput, InputMethodManager.SHOW_IMPLICIT)
    }

    private fun updateClockAndMeta() {
        val now = Date()
        val pattern = if (storage.clock24h) "HH:mm" else "h:mm a"
        clockText.text = SimpleDateFormat(pattern, Locale.getDefault()).format(now)
        val dateStr = SimpleDateFormat("EEE, MMM d", Locale.getDefault()).format(now)
        val bm = getSystemService(Context.BATTERY_SERVICE) as BatteryManager
        val pct = bm.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY)
        metaText.text = "$dateStr  ·  $pct%"
    }

    private fun updateHubBadge() {
        if (isFocusActive()) {
            hubBadgeBtn.visibility = View.GONE
            return
        }
        val count = NotificationHubService.count(storage.getMutedHubPackages())
        if (count > 0) {
            hubBadgeBtn.text = if (count == 1) "1 alert" else "$count alerts"
            hubBadgeBtn.visibility = View.VISIBLE
        } else {
            hubBadgeBtn.visibility = View.GONE
        }
    }

    private fun startFocusSession(minutes: Int) {
        storage.focusEndTimeMillis = System.currentTimeMillis() + minutes * 60_000L
        startFocusTickerIfNeeded()
        updateHubBadge()
        showToast("Focus timer started (${minutes}m) — Hub silenced")
    }

    private fun startFocusTickerIfNeeded() {
        mainHandler.removeCallbacks(focusTickRunnable)
        updateFocusPill()
        if (isFocusActive()) {
            mainHandler.postDelayed(focusTickRunnable, 1000L)
        }
    }

    private fun updateFocusPill() {
        val end = storage.focusEndTimeMillis
        if (end <= 0L) {
            focusPill.visibility = View.GONE
            updateHubBadge()
            return
        }
        val remMs = end - System.currentTimeMillis()
        if (remMs <= 0L) {
            storage.focusEndTimeMillis = 0L
            focusPill.visibility = View.GONE
            updateHubBadge()
            rootFrame.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
            showToast("Focus session complete", durationMs = 3400L)
            return
        }
        val totalSecs = (remMs / 1000L).toInt()
        val mins = totalSecs / 60
        val secs = totalSecs % 60
        focusPill.text = String.format(Locale.US, "FOCUS  %02d:%02d  ✕", mins, secs)
        focusPill.visibility = View.VISIBLE
    }

    private fun makeCardHeader(
        glyphKind: String,
        title: String,
        trailingAction: Pair<String, () -> Unit>? = null
    ): LinearLayout {
        val header = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(0, 0, 0, dp(6))
        }
        val style = IconStyles.resolve(storage.iconStyle, activeTheme)
        val glyphBmp = bundledIconEngine.renderUiGlyph(
            kind = glyphKind,
            sizePx = dp(14).coerceAtLeast(14),
            theme = activeTheme,
            iconStyle = style,
            tintColor = activeTheme.accent
        )
        val iv = ImageView(this).apply {
            scaleType = ImageView.ScaleType.FIT_CENTER
            setImageBitmap(glyphBmp)
        }
        header.addView(iv, LinearLayout.LayoutParams(dp(14), dp(14)).apply { rightMargin = dp(7) })

        header.addView(TextView(this).apply {
            text = title
            textSize = 10.5f
            letterSpacing = 0.14f
            typeface = currentMonoBoldFont()
            setTextColor(activeTheme.textSecondary)
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        })

        if (trailingAction != null) {
            header.addView(TextView(this).apply {
                text = trailingAction.first
                textSize = 11f
                typeface = currentMonoBoldFont()
                setTextColor(activeTheme.accent)
                setPadding(dp(8), dp(2), 0, dp(2))
                setOnClickListener {
                    performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
                    trailingAction.second()
                }
            })
        }
        return header
    }

    private fun updateGlanceBudget() {
        val availH = homeScroll.height - dp(26)
        val cols = storage.homeGridColumns
        val pinnedCount = storage.getPinnedPackages().size
        val pinnedRows = if (pinnedCount == 0) 0 else (pinnedCount + cols - 1) / cols
        val rowH = dp(if (cols == 3) 102 else 92)
        val reservedForApps = if (pinnedRows == 0) {
            dp(48)
        } else {
            minOf(pinnedRows, 2) * rowH + dp(20)
        }

        val budget = if (availH > dp(220)) {
            val maxAllowed = (availH * 0.64f).toInt().coerceAtLeast(dp(160))
            (availH - reservedForApps).coerceIn(dp(156), maxAllowed)
        } else {
            (resources.displayMetrics.heightPixels * 0.34f).toInt().coerceAtLeast(dp(180))
        }
        glanceContainer.setBudgetPx(budget)
    }

    private fun renderGlance() {
        val prevTodoScrollY = glanceContainer.getTodoScrollY()
        val prevNotesScrollY = glanceContainer.getNotesScrollY()

        val now = System.currentTimeMillis()
        val use24h = storage.clock24h
        val allTasks = storage.getTasks()
        val notes = storage.getNotes()
        val radius = minOf(activeTheme.cornerRadiusDp, 14)
        val activeIconStyle = IconStyles.resolve(storage.iconStyle, activeTheme)
        val glyphPx = dp(13).coerceAtLeast(13)
        val ellipsisBmp = bundledIconEngine.renderUiGlyph("ellipsis", glyphPx, activeTheme, activeIconStyle, activeTheme.accent)
        val collapseBmp = bundledIconEngine.renderUiGlyph("collapse_left", glyphPx, activeTheme, activeIconStyle, activeTheme.accent)

        // 1. Home Upcoming / Due Timeline Event Reminder Card
        var upcomingCardView: View? = null
        val upcomingEvent = allTasks
            .filter { !it.done && !it.allDay && it.scheduledAt != null }
            .filter {
                val diff = it.scheduledAt!! - now
                diff >= -20 * 60_000L && (ScheduleParser.isSameDay(it.scheduledAt, now) || diff <= 12 * 3_600_000L)
            }
            .minByOrNull { it.scheduledAt!! }

        if (upcomingEvent != null && upcomingEvent.scheduledAt != null) {
            val sched = upcomingEvent.scheduledAt
            val diffMin = ((sched - now) / 60_000L).toInt()
            val isDueNow = diffMin in -20..15

            if (diffMin in -2..0 && notifiedEventIds.add(upcomingEvent.id)) {
                rootFrame.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
            }

            val eventCard = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                background = themeCardDrawable(activeTheme, radiusDp = radius, selected = isDueNow)
                setPadding(dp(14), dp(10), dp(12), dp(10))
                setOnClickListener { openTimeline() }
            }

            val badgeText = if (isDueNow) {
                "NOW  ·  ${ScheduleParser.formatTimeOnly(sched, use24h)}"
            } else {
                "UP NEXT  ·  ${ScheduleParser.formatShortBadge(sched, false, use24h, now)}"
            }
            val countdown = ScheduleParser.formatCountdown(sched, now)
            eventCard.addView(makeCardHeader("calendar", badgeText, countdown to { openTimeline() }))

            val bodyRow = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
            }
            bodyRow.addView(TextView(this).apply {
                text = upcomingEvent.text
                textSize = scaledSp(14.5f)
                typeface = currentBoldFont()
                setTextColor(activeTheme.textPrimary)
                setLineSpacing(dp(2).toFloat(), 1f)
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
            })
            bodyRow.addView(TextView(this).apply {
                text = "✓"
                textSize = 14f
                gravity = Gravity.CENTER
                typeface = currentMonoBoldFont()
                setTextColor(if (isDueNow) activeTheme.accentText else activeTheme.accent)
                background = if (isDueNow) {
                    themeAccentDrawable(activeTheme, minOf(radius, 8))
                } else {
                    themeCardDrawable(activeTheme, minOf(radius, 8))
                }
                setPadding(dp(10), dp(4), dp(10), dp(4))
                setOnClickListener {
                    performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
                    storage.toggleTask(upcomingEvent.id)
                    renderGlance()
                }
            }, LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                leftMargin = dp(10)
            })

            eventCard.addView(bodyRow)
            upcomingCardView = eventCard
        }

        // 2. Dedicated TO-DO Card (sticky header + independent internal scroll + shrink-until-equal)
        var todoCardView: GlanceCardView? = null
        if (allTasks.isNotEmpty()) {
            val sortedTasks = allTasks.sortedWith(
                compareBy<TaskItem> { it.done }
                    .thenBy { it.scheduledAt ?: Long.MAX_VALUE }
            )
            val doneCount = allTasks.count { it.done }

            val trailing = if (doneCount > 0) {
                "Clear done ($doneCount)" to {
                    val removedDone = storage.getTasks().filter { it.done }
                    removedDone.forEach { expandedTaskIds.remove(it.id) }
                    storage.saveTasks(storage.getTasks().filterNot { it.done })
                    renderGlance()
                    showToast(
                        message = if (removedDone.size == 1) "1 completed task cleared" else "${removedDone.size} completed tasks cleared",
                        iconKind = "trash",
                        actionLabel = "UNDO"
                    ) {
                        val current = storage.getTasks()
                        current.addAll(removedDone)
                        storage.saveTasks(current)
                        renderGlance()
                    }
                }
            } else null

            val todoTitle = if (allTasks.size > 4) "TO-DO · ${allTasks.size}" else "TO-DO"
            val todoHeader = makeCardHeader("todo", todoTitle, trailing)

            val todoListCol = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
            }

            sortedTasks.forEachIndexed { idx, task ->
                val isTaskExpanded = task.id in expandedTaskIds
                val row = LinearLayout(this).apply {
                    orientation = LinearLayout.HORIZONTAL
                    gravity = Gravity.TOP
                    setPadding(0, dp(6), 0, dp(6))
                    setOnClickListener {
                        performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
                        storage.toggleTask(task.id)
                        renderGlance()
                    }
                    setOnLongClickListener {
                        performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
                        showTaskOptionsSheet(task)
                        true
                    }
                }

                val taskBlock = ExpandableGlanceText(this).apply {
                    bind(
                        text = (if (task.done) "☑  " else "☐  ") + task.text,
                        expanded = isTaskExpanded,
                        textSizeSp = scaledSp(14f),
                        typeface = currentUiFont(),
                        textColor = if (task.done) activeTheme.textSecondary else activeTheme.textPrimary,
                        strikeThrough = task.done,
                        theme = activeTheme,
                        iconBitmap = if (isTaskExpanded) collapseBmp else ellipsisBmp,
                        contentDesc = if (isTaskExpanded) "Collapse task" else "Expand task",
                        onToggle = {
                            if (isTaskExpanded) expandedTaskIds.remove(task.id) else expandedTaskIds.add(task.id)
                            renderGlance()
                        },
                        onLongPress = {
                            performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
                            showTaskOptionsSheet(task)
                            true
                        }
                    )
                    layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
                }
                row.addView(taskBlock)

                val sched = task.scheduledAt
                if (sched != null) {
                    row.addView(TextView(this).apply {
                        text = ScheduleParser.formatShortBadge(sched, task.allDay, use24h, now)
                        textSize = 11f
                        typeface = currentMonoFont()
                        setTextColor(if (task.done) activeTheme.textSecondary else activeTheme.accent)
                        setPadding(dp(8), dp(2), 0, 0)
                        setOnClickListener { openTimeline() }
                    })
                }
                todoListCol.addView(row)

                if (idx < sortedTasks.lastIndex) {
                    todoListCol.addView(View(this).apply {
                        setBackgroundColor(Color.argb(45, Color.red(activeTheme.border), Color.green(activeTheme.border), Color.blue(activeTheme.border)))
                    }, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 1))
                }
            }

            val todoScroll = CardItemsScrollView(this).apply {
                addView(todoListCol, FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
                ))
            }

            todoCardView = GlanceCardView(this, todoHeader, todoScroll).apply {
                background = roundedDrawable(activeTheme.surface, activeTheme.border, radius, 1)
                setPadding(dp(14), dp(10), dp(14), dp(8))
            }
        }

        // 3. Dedicated NOTES Card (sticky header + independent internal scroll + shrink-until-equal)
        var notesCardView: GlanceCardView? = null
        if (notes.isNotEmpty()) {
            val notesTitle = if (notes.size > 3) "NOTES · ${notes.size}" else "NOTES"
            val notesHeader = makeCardHeader("notes", notesTitle)

            val notesListCol = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
            }

            notes.forEachIndexed { idx, note ->
                val isExpanded = note.id in expandedNoteIds

                val noteBox = LinearLayout(this).apply {
                    orientation = LinearLayout.VERTICAL
                    setPadding(0, dp(6), 0, dp(6))
                    setOnLongClickListener {
                        performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
                        showNoteOptionsSheet(note)
                        true
                    }
                }

                val noteBlock = ExpandableGlanceText(this).apply {
                    bind(
                        text = note.text,
                        expanded = isExpanded,
                        textSizeSp = scaledSp(13.5f),
                        typeface = currentUiFont(),
                        textColor = activeTheme.textPrimary,
                        strikeThrough = false,
                        theme = activeTheme,
                        iconBitmap = if (isExpanded) collapseBmp else ellipsisBmp,
                        contentDesc = if (isExpanded) "Collapse note" else "Expand note",
                        onToggle = {
                            if (isExpanded) expandedNoteIds.remove(note.id) else expandedNoteIds.add(note.id)
                            renderGlance()
                        },
                        onLongPress = {
                            performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
                            showNoteOptionsSheet(note)
                            true
                        }
                    )
                    layoutParams = LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
                    )
                }
                noteBox.addView(noteBlock)

                notesListCol.addView(noteBox)

                if (idx < notes.lastIndex) {
                    notesListCol.addView(View(this).apply {
                        setBackgroundColor(Color.argb(45, Color.red(activeTheme.border), Color.green(activeTheme.border), Color.blue(activeTheme.border)))
                    }, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 1))
                }
            }

            val notesScroll = CardItemsScrollView(this).apply {
                addView(notesListCol, FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
                ))
            }

            notesCardView = GlanceCardView(this, notesHeader, notesScroll).apply {
                background = roundedDrawable(activeTheme.surface, activeTheme.border, radius, 1)
                setPadding(dp(14), dp(10), dp(14), dp(8))
            }
        }

        updateGlanceBudget()
        glanceContainer.setCards(
            upcoming = upcomingCardView,
            todo = todoCardView,
            notes = notesCardView,
            restoreTodoScrollY = prevTodoScrollY,
            restoreNotesScrollY = prevNotesScrollY
        )
    }

    private fun setRearrangeMode(enabled: Boolean) {
        if (isRearrangingHome == enabled) return
        isRearrangingHome = enabled
        rearrangeBanner.visibility = if (enabled) View.VISIBLE else View.GONE
        essentialsGridView.clearRenderCache()
        renderEssentials()
    }

    private fun renderEssentials() {
        val pinnedPkgs = storage.getPinnedPackages()
        val appMap = allApps.associateBy { it.packageName }
        val pinnedApps = pinnedPkgs.mapNotNull { appMap[it] }

        if (pinnedApps.isEmpty()) {
            if (isRearrangingHome) setRearrangeMode(false)
            essentialsEmptyText.visibility = View.VISIBLE
            essentialsGridView.visibility = View.GONE
            return
        }

        essentialsEmptyText.visibility = View.GONE
        essentialsGridView.visibility = View.VISIBLE
        rearrangeBanner.visibility = if (isRearrangingHome) View.VISIBLE else View.GONE

        updateGlanceBudget()
        essentialsGridView.bind(
            apps = pinnedApps,
            cols = storage.homeGridColumns,
            theme = activeTheme,
            uiFont = currentUiFont(),
            labelTextSizeSp = scaledSp(11.5f),
            iconCache = iconCache,
            extPack = activeExternalPack(),
            tintExt = activeTintExternal(),
            framedExt = activeFramedExternal(),
            customExtIcons = storage.getCustomExternalIcons(),
            customBuiltInIcons = storage.getCustomIcons(),
            builtInStyle = storage.iconStyle,
            iconShape = storage.iconShape,
            rearrangeMode = isRearrangingHome,
            onClick = { app, tileView -> launchDirectly(app, tileView) },
            onLongClick = { app -> showAppOptionsDialog(app) },
            onReordered = { newOrder ->
                storage.savePinnedPackages(newOrder)
            }
        )
    }

    private fun updateCommandPreview(raw: String, allowAutoLaunch: Boolean = false) {
        val parsed = CommandEngine.parse(raw)
        updateSendButtonState(raw.isNotBlank() && parsed !is CommandAction.IncompleteCommand)
        previewContainer.removeAllViews()
        inlineMatchedApps = emptyList()

        if (raw.isBlank()) {
            previewContainer.visibility = View.GONE
            return
        }

        if (parsed is CommandAction.Call || parsed is CommandAction.Message || parsed is CommandAction.WhatsApp) {
            val target = when (parsed) {
                is CommandAction.Call -> parsed.target
                is CommandAction.Message -> parsed.target
                is CommandAction.WhatsApp -> parsed.target
                else -> ""
            }
            val matches = ContactsHelper.findContacts(this, target, limit = 3)
            if (matches.isNotEmpty() && !ContactsHelper.isPhoneNumber(target)) {
                val prefix = when (parsed) {
                    is CommandAction.Call -> "Call"
                    is CommandAction.Message -> "SMS"
                    is CommandAction.WhatsApp -> "WA"
                    else -> ""
                }
                matches.forEachIndexed { idx, match ->
                    val tv = TextView(this).apply {
                        text = "$prefix  →  ${match.displayName} (${match.phoneNumber})"
                        textSize = 14f
                        typeface = currentUiFont()
                        setTextColor(if (idx == 0) activeTheme.accent else activeTheme.textPrimary)
                        setPadding(dp(4), dp(5), dp(4), dp(5))
                        setOnClickListener {
                            commandInput.setText("")
                            hideKeyboard()
                            when (parsed) {
                                is CommandAction.Call -> dialNumber(match.phoneNumber)
                                is CommandAction.Message -> smsNumber(match.phoneNumber, parsed.body)
                                is CommandAction.WhatsApp -> openWhatsApp(match.phoneNumber, parsed.body)
                                else -> {}
                            }
                        }
                    }
                    previewContainer.addView(tv)
                }
                previewContainer.visibility = View.VISIBLE
                return
            }
        }

        val hint = CommandEngine.previewHint(raw, storage.clock24h)
        if (hint != null) {
            val isIncomplete = parsed is CommandAction.IncompleteCommand
            val tv = TextView(this).apply {
                text = hint
                textSize = 14f
                typeface = currentUiFont()
                setTextColor(if (isIncomplete) activeTheme.textSecondary else activeTheme.accent)
                setPadding(dp(4), dp(4), dp(4), dp(4))
                if (!isIncomplete) setOnClickListener { executeCommandInput() }
            }
            previewContainer.addView(tv)
            previewContainer.visibility = View.VISIBLE
            return
        }

        val q = raw.trim().lowercase(Locale.US)
        val hidden = storage.getHiddenPackages()
        val matchedAll = allApps
            .filter {
                it.packageName !in hidden &&
                    (it.label.lowercase(Locale.US).contains(q) ||
                        it.originalLabel.lowercase(Locale.US).contains(q))
            }
            .sortedBy { !it.label.lowercase(Locale.US).startsWith(q) }

        if (allowAutoLaunch &&
            storage.autoLaunchEnabled &&
            q.length >= 2 &&
            matchedAll.size == 1 &&
            !CommandEngine.isCommandKeywordPrefix(q)
        ) {
            val uniqueApp = matchedAll[0]
            commandInput.setText("")
            hideKeyboard()
            requestLaunchApp(uniqueApp)
            return
        }

        inlineMatchedApps = matchedAll.take(5)

        if (inlineMatchedApps.isEmpty()) {
            val tv = TextView(this).apply {
                text = "No app matches \"$raw\" · Press → to search web"
                textSize = 13f
                typeface = currentUiFont()
                setTextColor(activeTheme.textSecondary)
                setPadding(dp(4), dp(4), dp(4), dp(4))
            }
            previewContainer.addView(tv)
        } else {
            val style = storage.iconStyle
            val shape = storage.iconShape
            val customIcons = storage.getCustomIcons()
            val customExtIcons = storage.getCustomExternalIcons()
            val extPack = activeExternalPack()
            val tintExt = activeTintExternal()
            val framedExt = activeFramedExternal()

            inlineMatchedApps.forEachIndexed { idx, app ->
                val row = LinearLayout(this).apply {
                    orientation = LinearLayout.HORIZONTAL
                    gravity = Gravity.CENTER_VERTICAL
                    setPadding(dp(4), dp(6), dp(4), dp(6))
                    setOnClickListener {
                        commandInput.setText("")
                        hideKeyboard()
                        requestLaunchApp(app, this)
                    }
                }
                val iv = ImageView(this).apply { scaleType = ImageView.ScaleType.FIT_CENTER }
                row.addView(iv, LinearLayout.LayoutParams(dp(26), dp(26)).apply { rightMargin = dp(10) })
                iconCache.bindAppIcon(
                    imageView = iv,
                    packageName = app.packageName,
                    activityName = app.activityName,
                    originalLabel = app.originalLabel,
                    displayLabel = app.label,
                    externalPackPkg = extPack,
                    tintExternal = tintExt,
                    framedExternal = framedExt,
                    customExternalDrawable = extPack?.let { customExtIcons["$it|${app.packageName}"] },
                    customBuiltInIconKey = customIcons[app.packageName],
                    sizeDp = 26,
                    theme = activeTheme,
                    builtInIconStyle = style,
                    iconShape = shape
                )

                val tv = TextView(this).apply {
                    text = app.label
                    textSize = 15.5f
                    typeface = currentUiFont()
                    setTextColor(if (idx == 0) activeTheme.accent else activeTheme.textPrimary)
                    maxLines = 1
                    ellipsize = TextUtils.TruncateAt.END
                }
                row.addView(tv)
                previewContainer.addView(row)
            }
        }
        previewContainer.visibility = View.VISIBLE
    }

    private fun executeCommandInput() {
        val raw = commandInput.text?.toString().orEmpty().trim()
        if (raw.isEmpty()) return

        when (val action = CommandEngine.parse(raw)) {
            is CommandAction.AddTask -> {
                val parsedSched = ScheduleParser.parse(action.text)
                storage.addTask(
                    text = parsedSched.cleanText,
                    scheduledAt = parsedSched.scheduledAtMillis,
                    allDay = parsedSched.allDay
                )
                commandInput.setText("")
                hideKeyboard()
                renderGlance()
                if (parsedSched.scheduledAtMillis != null) {
                    val whenStr = ScheduleParser.formatPreviewLabel(
                        parsedSched.scheduledAtMillis,
                        parsedSched.allDay,
                        storage.clock24h
                    )
                    showToast("Scheduled for $whenStr")
                }
            }
            is CommandAction.AddNote -> {
                storage.addNote(action.text)
                commandInput.setText("")
                hideKeyboard()
                renderGlance()
            }
            is CommandAction.SetTimer -> {
                val intent = Intent(AlarmClock.ACTION_SET_TIMER).apply {
                    putExtra(AlarmClock.EXTRA_LENGTH, action.seconds)
                    if (action.label.isNotEmpty()) putExtra(AlarmClock.EXTRA_MESSAGE, action.label)
                    putExtra(AlarmClock.EXTRA_SKIP_UI, true)
                }
                commandInput.setText("")
                hideKeyboard()
                safeStartActivity(intent, "No clock app found")
            }
            is CommandAction.StartFocus -> {
                commandInput.setText("")
                hideKeyboard()
                startFocusSession(action.minutes)
            }
            is CommandAction.StopFocus -> {
                storage.focusEndTimeMillis = 0L
                commandInput.setText("")
                hideKeyboard()
                updateFocusPill()
                showToast("Focus timer stopped")
            }
            is CommandAction.SetAlarm -> {
                val hh = action.hour.toString().padStart(2, '0')
                val mm = action.minute.toString().padStart(2, '0')
                val intent = Intent(AlarmClock.ACTION_SET_ALARM).apply {
                    putExtra(AlarmClock.EXTRA_HOUR, action.hour)
                    putExtra(AlarmClock.EXTRA_MINUTES, action.minute)
                    if (action.label.isNotEmpty()) putExtra(AlarmClock.EXTRA_MESSAGE, action.label)
                    putExtra(AlarmClock.EXTRA_SKIP_UI, true)
                }
                commandInput.setText("")
                hideKeyboard()
                runCatching {
                    startActivity(intent)
                    showToast("Alarm set for $hh:$mm")
                }.onFailure {
                    showToast("No clock app found")
                }
            }
            is CommandAction.Call -> {
                commandInput.setText("")
                hideKeyboard()
                executeCall(action.target)
            }
            is CommandAction.Message -> {
                commandInput.setText("")
                hideKeyboard()
                executeMessage(action.target, action.body)
            }
            is CommandAction.WhatsApp -> {
                commandInput.setText("")
                hideKeyboard()
                executeWhatsApp(action.target, action.body)
            }
            is CommandAction.MapSearch -> {
                commandInput.setText("")
                hideKeyboard()
                openMapSearch(action.query)
            }
            is CommandAction.ToggleTorch -> {
                commandInput.setText("")
                hideKeyboard()
                toggleTorch()
            }
            is CommandAction.OpenQuickSetting -> {
                commandInput.setText("")
                hideKeyboard()
                val intentAction = when (action.target) {
                    QuickSettingTarget.WIFI -> Settings.ACTION_WIFI_SETTINGS
                    QuickSettingTarget.BLUETOOTH -> Settings.ACTION_BLUETOOTH_SETTINGS
                    QuickSettingTarget.SOUND -> Settings.ACTION_SOUND_SETTINGS
                }
                safeStartActivity(Intent(intentAction), "Cannot open ${action.target.label}")
            }
            is CommandAction.WebSearch -> {
                val url = "https://duckduckgo.com/?q=${Uri.encode(action.query)}"
                commandInput.setText("")
                hideKeyboard()
                safeStartActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)), "No browser found")
            }
            is CommandAction.MathResult -> {
                val cm = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                cm.setPrimaryClip(ClipData.newPlainText("MinimalShell Calc", action.result))
                showToast("Copied ${action.result}")
                commandInput.setText("")
                hideKeyboard()
            }
            is CommandAction.OpenHub -> {
                commandInput.setText("")
                hideKeyboard()
                openHub()
            }
            is CommandAction.OpenCalendar -> {
                commandInput.setText("")
                hideKeyboard()
                openTimeline()
            }
            is CommandAction.OpenInsights -> {
                commandInput.setText("")
                hideKeyboard()
                openInsights()
            }
            is CommandAction.OpenSettings -> {
                commandInput.setText("")
                hideKeyboard()
                openSettings()
            }
            is CommandAction.ToggleLiquidGlass -> {
                commandInput.setText("")
                hideKeyboard()
                storage.bgLiquidGlass = !storage.bgLiquidGlass
                applyThemeToUI()
                if (settingsLayer.visibility == View.VISIBLE) renderSettingsScreen()
                showToast(if (storage.bgLiquidGlass) "Liquid Glass ON" else "Liquid Glass OFF")
            }
            is CommandAction.PickBackground -> {
                commandInput.setText("")
                hideKeyboard()
                launchBackgroundPicker()
            }
            is CommandAction.SetBgBlur -> {
                commandInput.setText("")
                hideKeyboard()
                storage.bgBlur = action.level
                applyCustomBackground()
                if (settingsLayer.visibility == View.VISIBLE) renderSettingsScreen()
                showToast("Background blur: ${if (action.level == 0) "Off" else action.level}")
            }
            is CommandAction.SetBgOpacity -> {
                commandInput.setText("")
                hideKeyboard()
                storage.bgOpacity = action.percent
                applyThemeToUI()
                if (settingsLayer.visibility == View.VISIBLE) renderSettingsScreen()
                showToast("Background opacity: ${action.percent}%")
            }
            is CommandAction.IncompleteCommand -> {
                // Wait for user to finish typing the command
            }
            is CommandAction.SearchApp -> {
                val top = inlineMatchedApps.firstOrNull()
                if (top != null) {
                    commandInput.setText("")
                    hideKeyboard()
                    requestLaunchApp(top)
                } else {
                    val url = "https://duckduckgo.com/?q=${Uri.encode(action.query)}"
                    commandInput.setText("")
                    hideKeyboard()
                    safeStartActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)), "No browser found")
                }
            }
        }
    }

    private fun executeCall(target: String) {
        if (ContactsHelper.isPhoneNumber(target)) {
            dialNumber(target)
            return
        }
        if (!ContactsHelper.hasPermission(this)) {
            pendingContactCommand = CommandAction.Call(target)
            requestPermissions(arrayOf(Manifest.permission.READ_CONTACTS), REQ_CONTACTS)
            return
        }
        val match = ContactsHelper.findContacts(this, target, limit = 1).firstOrNull()
        if (match != null) {
            dialNumber(match.phoneNumber)
        } else {
            showToast("No contact matching \"$target\"")
        }
    }

    private fun executeMessage(target: String, body: String) {
        if (ContactsHelper.isPhoneNumber(target)) {
            smsNumber(target, body)
            return
        }
        if (!ContactsHelper.hasPermission(this)) {
            pendingContactCommand = CommandAction.Message(target, body)
            requestPermissions(arrayOf(Manifest.permission.READ_CONTACTS), REQ_CONTACTS)
            return
        }
        val match = ContactsHelper.findContacts(this, target, limit = 1).firstOrNull()
        if (match != null) {
            smsNumber(match.phoneNumber, body)
        } else {
            showToast("No contact matching \"$target\"")
        }
    }

    private fun executeWhatsApp(target: String, body: String) {
        if (ContactsHelper.isPhoneNumber(target)) {
            openWhatsApp(target, body)
            return
        }
        if (!ContactsHelper.hasPermission(this)) {
            pendingContactCommand = CommandAction.WhatsApp(target, body)
            requestPermissions(arrayOf(Manifest.permission.READ_CONTACTS), REQ_CONTACTS)
            return
        }
        val match = ContactsHelper.findContacts(this, target, limit = 1).firstOrNull()
        if (match != null) {
            openWhatsApp(match.phoneNumber, body)
        } else {
            showToast("No contact matching \"$target\"")
        }
    }

    private fun normalizeWhatsAppNumber(rawNumber: String): String {
        val trimmed = rawNumber.trim()
        val hasPlus = trimmed.startsWith("+")
        var digits = trimmed.replace(Regex("[^\\d]"), "")
        if (!hasPlus && digits.startsWith("00")) {
            digits = digits.substring(2)
        } else if (!hasPlus && digits.length == 11 && digits.startsWith("0")) {
            digits = digits.substring(1)
        }
        if (!hasPlus && digits.length == 10) {
            val tm = runCatching { getSystemService(Context.TELEPHONY_SERVICE) as TelephonyManager }.getOrNull()
            val country = (tm?.simCountryIso?.takeIf { it.isNotBlank() } ?: Locale.getDefault().country).lowercase(Locale.US)
            val dialCode = when (country) {
                "in" -> "91"
                "us", "ca" -> "1"
                "gb" -> "44"
                "au" -> "61"
                "de" -> "49"
                "tw" -> "886"
                else -> ""
            }
            if (dialCode.isNotEmpty()) digits = dialCode + digits
        }
        return digits
    }

    private fun openWhatsApp(number: String, body: String) {
        val digits = normalizeWhatsAppNumber(number)
        if (digits.isEmpty()) {
            showToast("Invalid phone number for WhatsApp")
            return
        }
        val url = buildString {
            append("https://wa.me/")
            append(digits)
            if (body.isNotEmpty()) {
                append("?text=")
                append(Uri.encode(body))
            }
        }
        safeStartActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)), "WhatsApp or browser not found")
    }

    private fun openMapSearch(query: String) {
        val geoIntent = Intent(Intent.ACTION_VIEW, Uri.parse("geo:0,0?q=${Uri.encode(query)}"))
        val launched = runCatching {
            startActivity(geoIntent)
            true
        }.getOrDefault(false)
        if (!launched) {
            val webUrl = "https://maps.google.com/?q=${Uri.encode(query)}"
            safeStartActivity(Intent(Intent.ACTION_VIEW, Uri.parse(webUrl)), "No maps or browser app found")
        }
    }

    private fun dialNumber(number: String) {
        if (!storage.directCallEnabled) {
            openDialer(number)
            return
        }
        if (checkSelfPermission(Manifest.permission.CALL_PHONE) == PackageManager.PERMISSION_GRANTED) {
            placeDirectCall(number)
        } else {
            pendingCallNumber = number
            requestPermissions(arrayOf(Manifest.permission.CALL_PHONE), REQ_CALL_PHONE)
        }
    }

    private fun placeDirectCall(number: String) {
        val callIntent = Intent(Intent.ACTION_CALL, Uri.parse("tel:${Uri.encode(number)}"))
        runCatching { startActivity(callIntent) }
            .onFailure { openDialer(number) }
    }

    private fun openDialer(number: String) {
        val intent = Intent(Intent.ACTION_DIAL, Uri.parse("tel:${Uri.encode(number)}"))
        safeStartActivity(intent, "No dialer app found")
    }

    private fun smsNumber(number: String, body: String) {
        val intent = Intent(Intent.ACTION_SENDTO, Uri.parse("smsto:${Uri.encode(number)}")).apply {
            if (body.isNotEmpty()) putExtra("sms_body", body)
        }
        safeStartActivity(intent, "No messaging app found")
    }

    private fun loadInstalledApps() {
        bgExecutor.execute {
            val customLabels = storage.getCustomLabels()
            val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
            @Suppress("DEPRECATION")
            val resolved = packageManager.queryIntentActivities(intent, 0)
            val list = resolved
                .filter { it.activityInfo.packageName != packageName }
                .map {
                    val pkg = it.activityInfo.packageName
                    val orig = it.loadLabel(packageManager).toString().trim()
                    val display = customLabels[pkg]?.takeIf { l -> l.isNotBlank() } ?: orig
                    AppEntry(
                        label = display,
                        originalLabel = orig,
                        packageName = pkg,
                        activityName = it.activityInfo.name
                    )
                }
                .distinctBy { it.packageName }
                .sortedBy { it.label.lowercase(Locale.US) }

            storage.saveCachedApps(list)

            if (!storage.seededDefaults && list.isNotEmpty()) {
                val preferredKeywords = listOf("phone", "dialer", "messages", "whatsapp", "camera", "maps", "clock", "settings")
                val seeds = mutableListOf<String>()
                for (kw in preferredKeywords) {
                    val found = list.firstOrNull {
                        it.originalLabel.lowercase(Locale.US).contains(kw) ||
                            it.packageName.lowercase(Locale.US).contains(kw)
                    }
                    if (found != null && found.packageName !in seeds) seeds.add(found.packageName)
                    if (seeds.size >= 8) break
                }
                if (seeds.isNotEmpty()) storage.savePinnedPackages(seeds)
                storage.seededDefaults = true
            }

            mainHandler.post {
                allApps = list
                renderEssentials()
                refreshDrawerList(drawerSearchInput.text?.toString().orEmpty())
            }
        }
    }

    private class DrawerHolder(val icon: ImageView, val label: TextView, val pinDot: TextView)

    private fun refreshDrawerList(
        filter: String,
        allowAutoLaunch: Boolean = false,
        preserveScroll: Boolean = true
    ) {
        val savedPos = if (preserveScroll) drawerListView.firstVisiblePosition else 0
        val savedTop = if (preserveScroll) (drawerListView.getChildAt(0)?.top ?: 0) else 0
        val q = filter.trim().lowercase(Locale.US)
        val hidden = storage.getHiddenPackages()
        drawerFilteredApps = allApps.filter {
            it.packageName !in hidden && (q.isEmpty() ||
                it.label.lowercase(Locale.US).contains(q) ||
                it.originalLabel.lowercase(Locale.US).contains(q))
        }

        if (allowAutoLaunch &&
            storage.autoLaunchEnabled &&
            q.length >= 2 &&
            drawerFilteredApps.size == 1
        ) {
            val uniqueApp = drawerFilteredApps[0]
            drawerSearchInput.setText("")
            showHome()
            requestLaunchApp(uniqueApp)
            return
        }

        val pinned = storage.getPinnedPackages().toSet()
        val style = storage.iconStyle
        val shape = storage.iconShape
        val uiFont = currentUiFont()
        val customIcons = storage.getCustomIcons()
        val customExtIcons = storage.getCustomExternalIcons()
        val extPack = activeExternalPack()
        val tintExt = activeTintExternal()
        val framedExt = activeFramedExternal()

        drawerAdapter = object : ArrayAdapter<AppEntry>(this, 0, drawerFilteredApps) {
            override fun getView(position: Int, convertView: View?, parent: ViewGroup): View {
                val row: LinearLayout
                val holder: DrawerHolder
                if (convertView is LinearLayout && convertView.tag is DrawerHolder) {
                    row = convertView
                    holder = convertView.tag as DrawerHolder
                } else {
                    row = LinearLayout(this@MainActivity).apply {
                        orientation = LinearLayout.HORIZONTAL
                        gravity = Gravity.CENTER_VERTICAL
                        setPadding(dp(4), dp(8), dp(8), dp(8))
                    }
                    val iv = ImageView(this@MainActivity).apply {
                        scaleType = ImageView.ScaleType.FIT_CENTER
                    }
                    val tv = TextView(this@MainActivity).apply {
                        textSize = scaledSp(16.5f)
                        maxLines = 1
                        ellipsize = TextUtils.TruncateAt.END
                        layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
                    }
                    val dot = TextView(this@MainActivity).apply {
                        text = "•"
                        textSize = 16f
                        setPadding(dp(6), 0, dp(4), 0)
                    }
                    row.addView(iv, LinearLayout.LayoutParams(dp(34), dp(34)).apply { rightMargin = dp(12) })
                    row.addView(tv)
                    row.addView(dot)
                    holder = DrawerHolder(iv, tv, dot)
                    row.tag = holder
                }

                val item = drawerFilteredApps[position]
                holder.label.typeface = uiFont
                holder.label.textSize = scaledSp(16.5f)
                holder.label.setTextColor(activeTheme.textPrimary)
                holder.label.text = item.label
                holder.pinDot.setTextColor(activeTheme.accent)
                holder.pinDot.visibility = if (item.packageName in pinned) View.VISIBLE else View.GONE
                iconCache.bindAppIcon(
                    imageView = holder.icon,
                    packageName = item.packageName,
                    activityName = item.activityName,
                    originalLabel = item.originalLabel,
                    displayLabel = item.label,
                    externalPackPkg = extPack,
                    tintExternal = tintExt,
                    framedExternal = framedExt,
                    customExternalDrawable = extPack?.let { customExtIcons["$it|${item.packageName}"] },
                    customBuiltInIconKey = customIcons[item.packageName],
                    sizeDp = 34,
                    theme = activeTheme,
                    builtInIconStyle = style,
                    iconShape = shape
                )
                return row
            }
        }
        drawerListView.adapter = drawerAdapter
        if (preserveScroll && drawerFilteredApps.isNotEmpty() && (savedPos > 0 || savedTop != 0)) {
            val clampedPos = savedPos.coerceIn(0, drawerFilteredApps.lastIndex)
            drawerListView.setSelectionFromTop(clampedPos, if (clampedPos == savedPos) savedTop else 0)
        }
    }

    private fun renderAzStrip() {
        val hasCustomBg = BackgroundManager.hasCustomBackground(this)
        val isGlass = activeTheme.liquidGlass
        val isLight = activeTheme.isLight
        val baseBarVisible = isGlass || hasCustomBg
        val restingLetterColor = if (baseBarVisible) activeTheme.textPrimary else activeTheme.textSecondary

        azStrip.setPadding(0, dp(4), 0, dp(4))
        azStrip.clipChildren = false
        azStrip.clipToPadding = false
        azStrip.clipToOutline = false
        azStrip.foreground = null
        (azStrip.parent as? ViewGroup)?.apply {
            clipChildren = false
            clipToPadding = false
        }

        azStrip.removeAllViews()
        azLetterViews.clear()
        lastScrubbedLetter = null
        lastScrubbedIndex = -1
        val letters = ('A'..'Z').map { it.toString() }
        letters.forEach { letter ->
            val tv = TextView(this).apply {
                text = letter
                textSize = 10f
                typeface = currentMonoFont()
                gravity = Gravity.CENTER
                setTextColor(restingLetterColor)
                isClickable = false
                isFocusable = false
                layoutParams = LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f
                )
            }
            azLetterViews.add(tv)
            azStrip.addView(tv)
        }

        val maxShiftPx = dp(11).toFloat()
        val maxBulgePx = dp(17).toFloat()
        var waveCenterY = -1f
        var waveStrength = 0f
        var waveAnim: android.animation.ValueAnimator? = null

        val surf = activeTheme.surface
        val border = activeTheme.border
        val accent = activeTheme.accent
        val strokePx = maxOf(1.5f, dp(1).toFloat())
        val baseCapR = dp(13).toFloat()
        val stepPx = dp(3).coerceAtLeast(2)

        val wavePath = android.graphics.Path()
        val innerWavePath = android.graphics.Path()
        val arcRect = android.graphics.RectF()
        val pillRect = android.graphics.RectF()

        val fillPaint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG)
        val sheenPaint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG)
        val rimPaint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
            style = android.graphics.Paint.Style.STROKE
            strokeWidth = strokePx
        }
        val innerRimPaint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
            style = android.graphics.Paint.Style.STROKE
            strokeWidth = 1f
        }
        val crestGlowRadius = dp(44).toFloat()
        val crestMatrix = android.graphics.Matrix()
        val crestShader = android.graphics.RadialGradient(
            0f, 0f, crestGlowRadius,
            intArrayOf(
                Color.argb(if (isGlass) 88 else 58, Color.red(accent), Color.green(accent), Color.blue(accent)),
                Color.TRANSPARENT
            ),
            floatArrayOf(0f, 1f),
            android.graphics.Shader.TileMode.CLAMP
        )
        val crestPaint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
            shader = crestShader
        }

        val waveRimSpan = dp(60).toFloat()
        val waveRimMatrix = android.graphics.Matrix()
        val waveRimShader = android.graphics.LinearGradient(
            0f, -waveRimSpan, 0f, waveRimSpan,
            intArrayOf(
                Color.TRANSPARENT,
                Color.argb(if (isGlass) 215 else 185, Color.red(accent), Color.green(accent), Color.blue(accent)),
                Color.TRANSPARENT
            ),
            floatArrayOf(0f, 0.5f, 1f),
            android.graphics.Shader.TileMode.CLAMP
        )
        val waveRimPaint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
            style = android.graphics.Paint.Style.STROKE
            strokeWidth = maxOf(strokePx, dp(1).toFloat() * 1.4f)
            shader = waveRimShader
        }

        val thumbFillPaint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG)
        val thumbStrokePaint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
            style = android.graphics.Paint.Style.STROKE
            strokeWidth = maxOf(1.25f, dp(1).toFloat())
        }
        val thumbH = dp(22).toFloat()
        val thumbPadX = dp(3).toFloat()

        fun currentSpanPx(stripH: Float): Float {
            val innerH = (stripH - azStrip.paddingTop - azStrip.paddingBottom).coerceAtLeast(1f)
            return (innerH / letters.size.toFloat() * 3.6f).coerceAtLeast(dp(44).toFloat())
        }

        fun bulgeAt(y: Float, cy: Float, strength: Float, span: Float): Float {
            if (strength <= 0.001f || cy < 0f) return 0f
            val dist = kotlin.math.abs(y - cy)
            if (dist >= span) return 0f
            val u = 0.5f * (1f + kotlin.math.cos(kotlin.math.PI * dist / span).toFloat())
            return maxBulgePx * strength * u
        }

        fun buildWavePath(
            out: android.graphics.Path,
            w: Float,
            h: Float,
            inset: Float,
            cy: Float,
            strength: Float,
            span: Float
        ) {
            val left = inset
            val right = w - inset
            val top = inset
            val bottom = h - inset
            val r = minOf(baseCapR - inset, (right - left) / 2f).coerceAtLeast(1f)
            val yTop = top + r
            val yBot = (bottom - r).coerceAtLeast(yTop)

            val leftTop = left - bulgeAt(yTop, cy, strength, span)
            val leftBot = left - bulgeAt(yBot, cy, strength, span)

            out.reset()
            out.moveTo(right, yTop)
            out.lineTo(right, yBot)

            arcRect.set(right - 2f * r, bottom - 2f * r, right, bottom)
            out.arcTo(arcRect, 0f, 90f, false)
            out.lineTo(leftBot + r, bottom)
            arcRect.set(leftBot, bottom - 2f * r, leftBot + 2f * r, bottom)
            out.arcTo(arcRect, 90f, 90f, false)

            val steps = ((yBot - yTop) / stepPx).toInt().coerceIn(16, 180)
            for (i in 1..steps) {
                val frac = i.toFloat() / steps.toFloat()
                val y = yBot - (yBot - yTop) * frac
                out.lineTo(left - bulgeAt(y, cy, strength, span), y)
            }

            arcRect.set(leftTop, top, leftTop + 2f * r, top + 2f * r)
            out.arcTo(arcRect, 180f, 90f, false)
            out.lineTo(right - r, top)
            arcRect.set(right - 2f * r, top, right, top + 2f * r)
            out.arcTo(arcRect, 270f, 90f, false)
            out.close()
        }

        val waveDrawable = object : android.graphics.drawable.Drawable() {
            override fun onBoundsChange(bounds: android.graphics.Rect) {
                super.onBoundsChange(bounds)
                val w = bounds.width().toFloat()
                val h = bounds.height().toFloat()
                if (w <= 0f || h <= 0f) return

                if (isGlass) {
                    val liftR = Color.red(surf) + ((255 - Color.red(surf)) * 0.08f).toInt()
                    val liftG = Color.green(surf) + ((255 - Color.green(surf)) * 0.08f).toInt()
                    val liftB = Color.blue(surf) + ((255 - Color.blue(surf)) * 0.08f).toInt()
                    val topFill = if (isLight) {
                        Color.argb(136, 255, 255, 255)
                    } else {
                        Color.argb(92, liftR, liftG, liftB)
                    }
                    val botFill = if (isLight) {
                        Color.argb(116, Color.red(surf), Color.green(surf), Color.blue(surf))
                    } else {
                        Color.argb(116, Color.red(surf), Color.green(surf), Color.blue(surf))
                    }
                    fillPaint.shader = android.graphics.LinearGradient(
                        0f, 0f, 0f, h, topFill, botFill, android.graphics.Shader.TileMode.CLAMP
                    )
                    sheenPaint.shader = android.graphics.LinearGradient(
                        0f, 0f, 0f, h * 0.45f,
                        intArrayOf(
                            if (isLight) Color.argb(74, 255, 255, 255) else Color.argb(34, 255, 255, 255),
                            if (isLight) Color.argb(14, 255, 255, 255) else Color.argb(6, 255, 255, 255),
                            Color.TRANSPARENT
                        ),
                        floatArrayOf(0f, 0.50f, 1f),
                        android.graphics.Shader.TileMode.CLAMP
                    )
                    rimPaint.shader = android.graphics.LinearGradient(
                        -maxBulgePx, 0f, w, h,
                        intArrayOf(
                            if (isLight) Color.argb(195, 255, 255, 255) else Color.argb(122, 255, 255, 255),
                            if (isLight) Color.argb(46, 145, 155, 170) else Color.argb(24, 255, 255, 255),
                            if (isLight) Color.argb(138, 255, 255, 255) else Color.argb(70, 255, 255, 255)
                        ),
                        floatArrayOf(0f, 0.52f, 1f),
                        android.graphics.Shader.TileMode.CLAMP
                    )
                    innerRimPaint.shader = android.graphics.LinearGradient(
                        0f, 0f, 0f, h,
                        if (isLight) Color.argb(68, 255, 255, 255) else Color.argb(28, 255, 255, 255),
                        Color.TRANSPARENT,
                        android.graphics.Shader.TileMode.CLAMP
                    )
                } else {
                    fillPaint.shader = null
                    fillPaint.color = Color.argb(
                        if (isLight) 212 else 188,
                        Color.red(surf), Color.green(surf), Color.blue(surf)
                    )
                    rimPaint.shader = null
                    rimPaint.color = border
                }
            }

            override fun draw(canvas: android.graphics.Canvas) {
                val w = bounds.width().toFloat()
                val h = bounds.height().toFloat()
                if (w <= 0f || h <= 0f) return

                val barAlpha = if (baseBarVisible) 1f else waveStrength
                if (barAlpha <= 0.01f) return

                val half = strokePx / 2f
                val span = currentSpanPx(h)
                buildWavePath(wavePath, w, h, half, waveCenterY, waveStrength, span)

                val alphaInt = (255f * barAlpha).toInt().coerceIn(0, 255)
                if (isGlass) {
                    fillPaint.alpha = alphaInt
                    canvas.drawPath(wavePath, fillPaint)

                    val save = canvas.save()
                    canvas.clipPath(wavePath)
                    sheenPaint.alpha = alphaInt
                    canvas.drawRect(-maxBulgePx - 4f, 0f, w, h * 0.45f, sheenPaint)

                    if (waveStrength > 0.01f && waveCenterY >= 0f) {
                        val peakX = half - maxBulgePx * 0.4f * waveStrength
                        crestMatrix.setTranslate(peakX, waveCenterY)
                        crestShader.setLocalMatrix(crestMatrix)
                        crestPaint.alpha = (255f * waveStrength).toInt().coerceIn(0, 255)
                        canvas.drawCircle(peakX, waveCenterY, crestGlowRadius, crestPaint)
                    }
                    canvas.restoreToCount(save)

                    if (w > strokePx * 3f && h > strokePx * 3f) {
                        buildWavePath(innerWavePath, w, h, strokePx + 1f, waveCenterY, waveStrength, span)
                        innerRimPaint.alpha = alphaInt
                        canvas.drawPath(innerWavePath, innerRimPaint)
                    }
                    rimPaint.alpha = alphaInt
                    canvas.drawPath(wavePath, rimPaint)
                } else {
                    fillPaint.alpha = ((if (isLight) 212 else 188) * barAlpha).toInt().coerceIn(0, 255)
                    canvas.drawPath(wavePath, fillPaint)

                    if (waveStrength > 0.01f && waveCenterY >= 0f) {
                        val save = canvas.save()
                        canvas.clipPath(wavePath)
                        val peakX = half - maxBulgePx * 0.4f * waveStrength
                        crestMatrix.setTranslate(peakX, waveCenterY)
                        crestShader.setLocalMatrix(crestMatrix)
                        crestPaint.alpha = (255f * waveStrength).toInt().coerceIn(0, 255)
                        canvas.drawCircle(peakX, waveCenterY, crestGlowRadius, crestPaint)
                        canvas.restoreToCount(save)
                    }

                    rimPaint.alpha = alphaInt
                    canvas.drawPath(wavePath, rimPaint)
                }

                if (waveStrength > 0.01f && waveCenterY >= 0f) {
                    // Localized accent rim highlight gliding along the wave curve
                    waveRimMatrix.setTranslate(0f, waveCenterY)
                    waveRimShader.setLocalMatrix(waveRimMatrix)
                    waveRimPaint.alpha = (255f * waveStrength).toInt().coerceIn(0, 255)
                    canvas.drawPath(wavePath, waveRimPaint)

                    // Elastic bead highlight framing the active letter inside the wave crest
                    val halfThumb = thumbH / 2f
                    val pad = dp(4).toFloat()
                    val cy = waveCenterY.coerceIn(pad + halfThumb, (h - pad - halfThumb).coerceAtLeast(pad + halfThumb))
                    val peakBulge = bulgeAt(cy, waveCenterY, waveStrength, span)
                    val pLeft = half - peakBulge + thumbPadX
                    val pRight = (w - half - thumbPadX).coerceAtLeast(pLeft + dp(12))
                    pillRect.set(pLeft, cy - halfThumb, pRight, cy + halfThumb)
                    val pillR = halfThumb
                    thumbFillPaint.color = Color.argb(
                        (56f * waveStrength).toInt().coerceIn(0, 255),
                        Color.red(accent), Color.green(accent), Color.blue(accent)
                    )
                    thumbStrokePaint.color = Color.argb(
                        (185f * waveStrength).toInt().coerceIn(0, 255),
                        Color.red(accent), Color.green(accent), Color.blue(accent)
                    )
                    canvas.drawRoundRect(pillRect, pillR, pillR, thumbFillPaint)
                    canvas.drawRoundRect(pillRect, pillR, pillR, thumbStrokePaint)
                }
            }

            override fun setAlpha(alpha: Int) {}
            override fun setColorFilter(colorFilter: android.graphics.ColorFilter?) {}

            @Deprecated("Deprecated in Java")
            override fun getOpacity(): Int = android.graphics.PixelFormat.TRANSLUCENT
        }
        azStrip.background = waveDrawable

        val r0 = Color.red(restingLetterColor)
        val g0 = Color.green(restingLetterColor)
        val b0 = Color.blue(restingLetterColor)
        val a0 = Color.alpha(restingLetterColor)
        val r1 = Color.red(accent)
        val g1 = Color.green(accent)
        val b1 = Color.blue(accent)
        val a1 = Color.alpha(accent)

        val applyWaveFrame: () -> Unit = {
            val stripH = azStrip.height.coerceAtLeast(1)
            val padTop = azStrip.paddingTop.toFloat()
            val innerH = (stripH - padTop - azStrip.paddingBottom).coerceAtLeast(1f)
            val floatIdx = ((waveCenterY - padTop) / innerH) * letters.size - 0.5f

            if (waveStrength <= 0.002f || waveCenterY < 0f) {
                for (tv in azLetterViews) {
                    tv.translationX = 0f
                    tv.scaleX = 1f
                    tv.scaleY = 1f
                    tv.setTextColor(restingLetterColor)
                }
            } else {
                for (i in azLetterViews.indices) {
                    val tv = azLetterViews[i]
                    val dist = kotlin.math.abs(i - floatIdx)
                    val u = if (dist < 3.5f) {
                        0.5f * (1f + kotlin.math.cos(kotlin.math.PI * dist / 3.5f).toFloat())
                    } else 0f
                    val t = u * waveStrength
                    tv.translationX = -maxShiftPx * t
                    val scale = 1f + 0.34f * t
                    tv.scaleX = scale
                    tv.scaleY = scale
                    if (t > 0.01f) {
                        tv.setTextColor(
                            Color.argb(
                                (a0 + (a1 - a0) * t).toInt().coerceIn(0, 255),
                                (r0 + (r1 - r0) * t).toInt().coerceIn(0, 255),
                                (g0 + (g1 - g0) * t).toInt().coerceIn(0, 255),
                                (b0 + (b1 - b0) * t).toInt().coerceIn(0, 255)
                            )
                        )
                    } else {
                        tv.setTextColor(restingLetterColor)
                    }
                }
            }
            waveDrawable.invalidateSelf()
            azStrip.invalidate()
            (azStrip.parent as? View)?.invalidate()
        }

        val animateWaveStrength: (Float, Long) -> Unit = { target, durMs ->
            waveAnim?.cancel()
            waveAnim = android.animation.ValueAnimator.ofFloat(waveStrength, target).apply {
                duration = durMs
                interpolator = android.view.animation.DecelerateInterpolator(1.4f)
                addUpdateListener { anim ->
                    waveStrength = anim.animatedValue as Float
                    applyWaveFrame()
                }
                start()
            }
        }

        azStrip.setOnTouchListener { v, event ->
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN, MotionEvent.ACTION_MOVE -> {
                    val h = v.height.coerceAtLeast(1)
                    val padTop = v.paddingTop.toFloat()
                    val innerH = (h - padTop - v.paddingBottom).coerceAtLeast(1f)
                    val idx = (((event.y - padTop) / innerH) * letters.size)
                        .toInt()
                        .coerceIn(0, letters.lastIndex)
                    val letter = letters[idx]
                    waveCenterY = event.y.coerceIn(0f, h.toFloat())
                    positionAzBubble(event.y, h)
                    if (event.actionMasked == MotionEvent.ACTION_DOWN) {
                        animateWaveStrength(1f, 120L)
                    } else {
                        applyWaveFrame()
                    }
                    if (idx != lastScrubbedIndex) {
                        highlightAzLetter(idx)
                        lastScrubbedIndex = idx
                        lastScrubbedLetter = letter
                        v.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                        jumpToLetter(letter)
                        showAzBubble(letter)
                    }
                    true
                }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    highlightAzLetter(-1)
                    animateWaveStrength(0f, 220L)
                    lastScrubbedIndex = -1
                    lastScrubbedLetter = null
                    hideAzBubble()
                    true
                }
                else -> false
            }
        }
    }

    private fun highlightAzLetter(activeIdx: Int) {
        if (lastScrubbedIndex in azLetterViews.indices && lastScrubbedIndex != activeIdx) {
            azLetterViews[lastScrubbedIndex].typeface = currentMonoFont()
        }
        if (activeIdx in azLetterViews.indices) {
            azLetterViews[activeIdx].typeface = currentMonoBoldFont()
        }
    }

    private fun positionAzBubble(touchY: Float, stripHeight: Int) {
        val bubbleH = if (azBubble.height > 0) azBubble.height else dp(54)
        val maxY = (stripHeight - bubbleH).coerceAtLeast(0).toFloat()
        azBubble.translationY = (touchY - bubbleH / 2f).coerceIn(0f, maxY)
    }

    private fun showAzBubble(letter: String) {
        azBubble.text = letter
        azBubble.animate().cancel()
        if (azBubble.visibility != View.VISIBLE) {
            azBubble.alpha = 0f
            azBubble.scaleX = 0.85f
            azBubble.scaleY = 0.85f
            azBubble.visibility = View.VISIBLE
        }
        azBubble.animate()
            .alpha(1f)
            .scaleX(1f)
            .scaleY(1f)
            .setDuration(80L)
            .start()
    }

    private fun hideAzBubble() {
        azBubble.animate().cancel()
        azBubble.animate()
            .alpha(0f)
            .scaleX(0.85f)
            .scaleY(0.85f)
            .setDuration(130L)
            .withEndAction { azBubble.visibility = View.GONE }
            .start()
    }

    private fun jumpToLetter(letter: String) {
        val pos = drawerFilteredApps.indexOfFirst { it.label.startsWith(letter, ignoreCase = true) }
        if (pos >= 0) drawerListView.setSelection(pos)
    }

    private fun formatNotificationTime(postTime: Long, nowTs: Long = System.currentTimeMillis()): String {
        val diffMs = (nowTs - minOf(postTime, nowTs)).coerceAtLeast(0L)
        return when {
            diffMs < 60_000L -> "now"
            diffMs < 3_600_000L -> "${diffMs / 60_000L}m ago"
            diffMs < 86_400_000L -> "${diffMs / 3_600_000L}h ago"
            else -> "${diffMs / 86_400_000L}d ago"
        }
    }

    private fun updateHubTimestampsLive() {
        if (hubMetaViews.isEmpty()) return
        val nowTs = System.currentTimeMillis()
        hubMetaViews.forEach { (tv, entry) ->
            val relTime = formatNotificationTime(entry.postTime, nowTs)
            tv.text = "${entry.appLabel.uppercase(Locale.US)}  ·  $relTime"
        }
    }

    private fun startHubTimeTicker() {
        mainHandler.removeCallbacks(hubTimeTickRunnable)
        if (hubLayer.visibility == View.VISIBLE) {
            mainHandler.postDelayed(hubTimeTickRunnable, 15_000L)
        }
    }

    private fun stopHubTimeTicker() {
        mainHandler.removeCallbacks(hubTimeTickRunnable)
    }

    private fun renderHubContent() {
        hubListContainer.removeAllViews()
        hubMetaViews.clear()

        if (!NotificationHubService.isPermissionGranted(this)) {
            val card = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                background = if (activeTheme.liquidGlass) {
                    liquidGlassDrawable(activeTheme, minOf(activeTheme.cornerRadiusDp, 14))
                } else {
                    roundedDrawable(activeTheme.surface, activeTheme.border, minOf(activeTheme.cornerRadiusDp, 14), 1)
                }
                setPadding(dp(16), dp(16), dp(16), dp(16))
            }
            card.addView(TextView(this).apply {
                text = "Read notifications here as calm plain text — without opening distracting apps."
                textSize = 14f
                typeface = currentUiFont()
                setTextColor(activeTheme.textPrimary)
                setPadding(0, 0, 0, dp(14))
            })
            card.addView(TextView(this).apply {
                text = "Enable Notification Access"
                textSize = 14f
                gravity = Gravity.CENTER
                typeface = currentUiFont()
                setTextColor(activeTheme.accentText)
                background = roundedDrawable(activeTheme.accent, Color.TRANSPARENT, minOf(activeTheme.cornerRadiusDp, 12), 0)
                setPadding(dp(14), dp(11), dp(14), dp(11))
                setOnClickListener {
                    safeStartActivity(
                        Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS),
                        "Open Android Settings > Notification Access"
                    )
                }
            })
            hubListContainer.addView(card)
            hubBottomBar.visibility = View.GONE
            return
        }

        if (isFocusActive()) {
            val banner = TextView(this).apply {
                text = "Focus mode active — alert badge hidden on Home"
                textSize = 12f
                typeface = currentUiFont()
                setTextColor(activeTheme.textSecondary)
                setPadding(dp(2), 0, dp(2), dp(12))
            }
            hubListContainer.addView(banner)
        }

        val muted = storage.getMutedHubPackages()
        val entries = NotificationHubService.getEntries(muted)
        hubBottomBar.visibility = if (entries.isNotEmpty()) View.VISIBLE else View.GONE

        if (entries.isEmpty()) {
            val emptyBox = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                gravity = Gravity.CENTER
                layoutParams = LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f
                )
            }
            emptyBox.addView(TextView(this).apply {
                text = "All clear"
                textSize = scaledSp(16f)
                typeface = currentUiFont()
                gravity = Gravity.CENTER
                setTextColor(activeTheme.textSecondary)
            })
            hubListContainer.addView(emptyBox)
            return
        }

        entries.forEach { entry ->
            val card = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                background = themeCardDrawable(activeTheme, minOf(activeTheme.cornerRadiusDp, 14))
                setPadding(dp(14), dp(12), dp(14), dp(12))
                setOnClickListener {
                    val sent = runCatching {
                        entry.contentIntent?.send()
                        entry.contentIntent != null
                    }.getOrDefault(false)
                    if (!sent) {
                        val launchIntent = packageManager.getLaunchIntentForPackage(entry.packageName)
                        if (launchIntent != null) safeStartActivity(launchIntent, "Cannot open ${entry.appLabel}")
                    }
                }
                setOnLongClickListener {
                    if (isSwipingHubCard || abs(translationX) > 1f) return@setOnLongClickListener true
                    performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
                    showHubEntryOptions(entry)
                    true
                }
            }
            attachSwipeRightToDismiss(card, entry)

            val nowTs = System.currentTimeMillis()
            val relTime = formatNotificationTime(entry.postTime, nowTs)
            val metaTv = TextView(this).apply {
                text = "${entry.appLabel.uppercase(Locale.US)}  ·  $relTime"
                textSize = 11f
                letterSpacing = 0.08f
                typeface = currentMonoFont()
                setTextColor(activeTheme.accent)
            }
            hubMetaViews.add(metaTv to entry)
            card.addView(metaTv)

            if (entry.title.isNotEmpty()) {
                card.addView(TextView(this).apply {
                    text = entry.title
                    textSize = scaledSp(15f)
                    typeface = currentUiFont()
                    setTextColor(activeTheme.textPrimary)
                    setPadding(0, dp(4), 0, 0)
                })
            }

            if (entry.text.isNotEmpty()) {
                card.addView(TextView(this).apply {
                    text = entry.text
                    textSize = scaledSp(13f)
                    maxLines = 3
                    ellipsize = TextUtils.TruncateAt.END
                    typeface = currentUiFont()
                    setTextColor(activeTheme.textSecondary)
                    setPadding(0, dp(3), 0, 0)
                })
            }

            val lp = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = dp(10) }
            hubListContainer.addView(card, lp)
        }
    }

    private fun attachSwipeRightToDismiss(card: View, entry: NotificationEntry) {
        val slop = ViewConfiguration.get(this).scaledTouchSlop
        var downRawX = 0f
        var downRawY = 0f
        var swipingRight = false

        card.setOnTouchListener { v, ev ->
            when (ev.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    downRawX = ev.rawX
                    downRawY = ev.rawY
                    swipingRight = false
                    isSwipingHubCard = false
                    false
                }
                MotionEvent.ACTION_MOVE -> {
                    val dx = ev.rawX - downRawX
                    val dy = ev.rawY - downRawY
                    if (abs(dx) > slop || abs(dy) > slop) {
                        v.cancelLongPress()
                    }
                    if (!swipingRight && dx > slop && dx > abs(dy) * 1.25f) {
                        swipingRight = true
                        isSwipingHubCard = true
                        v.cancelLongPress()
                        v.parent?.requestDisallowInterceptTouchEvent(true)
                        v.isPressed = false
                    }
                    if (swipingRight) {
                        val clamped = dx.coerceAtLeast(0f)
                        v.translationX = clamped
                        val w = v.width.coerceAtLeast(dp(240)).toFloat()
                        v.alpha = (1f - clamped / (w * 0.9f)).coerceIn(0.15f, 1f)
                        true
                    } else {
                        false
                    }
                }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    if (swipingRight) {
                        val dx = v.translationX
                        val w = v.width.coerceAtLeast(dp(240)).toFloat()
                        v.parent?.requestDisallowInterceptTouchEvent(false)
                        swipingRight = false
                        isSwipingHubCard = false

                        if (ev.actionMasked == MotionEvent.ACTION_UP && dx > w * 0.30f) {
                            v.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                            v.animate()
                                .translationX(w)
                                .alpha(0f)
                                .setDuration(140L)
                                .setInterpolator(AccelerateInterpolator())
                                .withEndAction {
                                    NotificationHubService.dismiss(entry.key)
                                }
                                .start()
                        } else {
                            v.animate()
                                .translationX(0f)
                                .alpha(1f)
                                .setDuration(150L)
                                .setInterpolator(DecelerateInterpolator())
                                .start()
                        }
                        true
                    } else {
                        isSwipingHubCard = false
                        false
                    }
                }
                else -> false
            }
        }
    }

    private fun openTimeline() {
        hideKeyboard()
        stopHubTimeTicker()
        if (isRearrangingHome) setRearrangeMode(false)
        themedSheetOverlay.dismissImmediate()
        timelineView.resetToToday()
        renderTimeline()
        showOverlayLayer(timelineView, fromOffsetX = 0f, fromOffsetY = dp(18).toFloat())
    }

    private fun renderTimeline() {
        timelineView.render(
            tasks = storage.getTasks(),
            theme = activeTheme,
            fontOverride = storage.fontOverride,
            use24h = storage.clock24h
        )
    }

    private fun showAddTimelineEventSheet(selectedDayStartMillis: Long) {
        themedSheetOverlay.showTextInputSheet(
            title = "Add to Timeline",
            initialText = "",
            hint = "e.g. Be at that place by 10am",
            theme = activeTheme,
            fontOverride = storage.fontOverride,
            onSave = { raw ->
                val trimmed = raw.trim()
                if (trimmed.isEmpty()) return@showTextInputSheet
                val now = System.currentTimeMillis()
                val isSelectedToday = ScheduleParser.isSameDay(selectedDayStartMillis, now)
                val anchorNow = if (isSelectedToday) now else selectedDayStartMillis
                val parsed = ScheduleParser.parse(
                    raw = trimmed,
                    nowMillis = anchorNow,
                    allowRollToTomorrow = isSelectedToday
                )
                val sched = parsed.scheduledAtMillis ?: (selectedDayStartMillis + 9 * 3_600_000L)
                val allDay = if (parsed.scheduledAtMillis == null) true else parsed.allDay
                storage.addTask(parsed.cleanText, sched, allDay)
                renderGlance()
                if (timelineView.visibility == View.VISIBLE) renderTimeline()
                val whenStr = ScheduleParser.formatPreviewLabel(sched, allDay, storage.clock24h)
                showToast("Scheduled for $whenStr")
            }
        )
    }

    private fun showTaskOptionsSheet(task: TaskItem) {
        val actions = mutableListOf<SheetAction>()
        actions.add(
            SheetAction("Edit task", accent = true) {
                themedSheetOverlay.showTextInputSheet(
                    title = "Edit task",
                    initialText = task.text,
                    hint = "Task description...",
                    theme = activeTheme,
                    fontOverride = storage.fontOverride,
                    multiLine = true,
                    onSave = { editedRaw ->
                        val trimmed = editedRaw.trim()
                        if (trimmed.isEmpty()) return@showTextInputSheet
                        val parsed = ScheduleParser.parse(trimmed)
                        if (parsed.scheduledAtMillis != null) {
                            storage.updateTask(task.id, parsed.cleanText, parsed.scheduledAtMillis, parsed.allDay)
                            val whenStr = ScheduleParser.formatPreviewLabel(
                                parsed.scheduledAtMillis,
                                parsed.allDay,
                                storage.clock24h
                            )
                            showToast("Updated · $whenStr")
                        } else {
                            storage.updateTask(task.id, trimmed, task.scheduledAt, task.allDay)
                            showToast("Task updated")
                        }
                        renderGlance()
                        if (timelineView.visibility == View.VISIBLE) renderTimeline()
                    }
                )
            }
        )
        actions.add(
            SheetAction(if (task.scheduledAt != null) "Reschedule time" else "Add to Timeline") {
                themedSheetOverlay.showTextInputSheet(
                    title = "Schedule \"${task.text}\"",
                    initialText = "",
                    hint = "e.g. 10am, tomorrow 7:30pm, Mar 15 4pm",
                    theme = activeTheme,
                    fontOverride = storage.fontOverride,
                    onSave = { timeInput ->
                        val parsed = ScheduleParser.parse(timeInput)
                        if (parsed.scheduledAtMillis != null) {
                            storage.updateTaskSchedule(task.id, parsed.scheduledAtMillis, parsed.allDay)
                            renderGlance()
                            if (timelineView.visibility == View.VISIBLE) renderTimeline()
                            val whenStr = ScheduleParser.formatPreviewLabel(
                                parsed.scheduledAtMillis,
                                parsed.allDay,
                                storage.clock24h
                            )
                            showToast("Scheduled for $whenStr")
                        } else {
                            showToast("Could not recognize time — try e.g. 10am or 14:30")
                        }
                    }
                )
            }
        )
        if (task.scheduledAt != null) {
            actions.add(SheetAction("Remove from Timeline") {
                storage.updateTaskSchedule(task.id, null, false)
                renderGlance()
                if (timelineView.visibility == View.VISIBLE) renderTimeline()
                showToast("Removed from Timeline")
            })
        }
        actions.add(SheetAction("Delete task") {
            val removedTask = task
            expandedTaskIds.remove(removedTask.id)
            storage.deleteTask(removedTask.id)
            renderGlance()
            if (timelineView.visibility == View.VISIBLE) renderTimeline()
            showToast("Task removed", iconKind = "trash", actionLabel = "UNDO") {
                val current = storage.getTasks()
                current.add(0, removedTask)
                storage.saveTasks(current)
                renderGlance()
                if (timelineView.visibility == View.VISIBLE) renderTimeline()
            }
        })

        val sub = task.scheduledAt?.let {
            ScheduleParser.formatPreviewLabel(it, task.allDay, storage.clock24h)
        }
        themedSheetOverlay.showActionSheet(
            title = task.text,
            subtitle = sub,
            actions = actions,
            theme = activeTheme,
            fontOverride = storage.fontOverride
        )
    }

    private fun showNoteOptionsSheet(note: NoteItem) {
        themedSheetOverlay.showActionSheet(
            title = "Note",
            subtitle = note.text.replace('\n', ' '),
            actions = listOf(
                SheetAction("Edit note", accent = true) {
                    themedSheetOverlay.showTextInputSheet(
                        title = "Edit note",
                        initialText = note.text,
                        hint = "Note text...",
                        theme = activeTheme,
                        fontOverride = storage.fontOverride,
                        multiLine = true,
                        onSave = { editedRaw ->
                            val trimmed = editedRaw.trim()
                            if (trimmed.isEmpty()) return@showTextInputSheet
                            storage.updateNote(note.id, trimmed)
                            renderGlance()
                            showToast("Note updated")
                        }
                    )
                },
                SheetAction("Delete note") {
                    val removedNote = note
                    expandedNoteIds.remove(removedNote.id)
                    storage.deleteNote(removedNote.id)
                    renderGlance()
                    showToast("Note removed", iconKind = "trash", actionLabel = "UNDO") {
                        val current = storage.getNotes()
                        current.add(0, removedNote)
                        storage.saveNotes(current)
                        renderGlance()
                    }
                }
            ),
            theme = activeTheme,
            fontOverride = storage.fontOverride
        )
    }

    private fun showHubEntryOptions(entry: NotificationEntry) {
        themedSheetOverlay.showActionSheet(
            title = entry.appLabel,
            subtitle = entry.title.takeIf { it.isNotBlank() },
            actions = listOf(
                SheetAction("Dismiss notification") {
                    NotificationHubService.dismiss(entry.key)
                },
                SheetAction("Mute ${entry.appLabel} in Hub", accent = true) {
                    val muted = storage.getMutedHubPackages()
                    muted.add(entry.packageName)
                    storage.saveMutedHubPackages(muted)
                    updateHubBadge()
                    renderHubContent()
                    showToast("${entry.appLabel} muted in Hub")
                }
            ),
            theme = activeTheme,
            fontOverride = storage.fontOverride
        )
    }

    private fun openInsights() {
        hideKeyboard()
        stopHubTimeTicker()
        if (isRearrangingHome) setRearrangeMode(false)
        themedSheetOverlay.dismissImmediate()
        loadInsights(activeInsightsRange)
        showOverlayLayer(insightsView, fromOffsetX = 0f, fromOffsetY = dp(18).toFloat())
    }

    private fun loadInsights(range: InsightsRange) {
        activeInsightsRange = range
        insightsView.renderLoading(activeTheme, storage.fontOverride, range)
        val appsSnapshot = allApps
        bgExecutor.execute {
            val data = InsightsEngine.compute(this, storage, appsSnapshot, range)
            mainHandler.post {
                if (insightsView.visibility == View.VISIBLE && activeInsightsRange == range) {
                    insightsView.render(data, activeTheme, storage.fontOverride)
                }
            }
        }
    }

    private fun requestLaunchApp(app: AppEntry, sourceView: View? = null) {
        val isEssential = app.packageName in storage.getPinnedPackages()
        if (!storage.frictionEnabled || isEssential) {
            launchDirectly(app, sourceView)
        } else {
            hideKeyboard()
            keypadOverlay.show(
                appName = app.label,
                theme = activeTheme,
                fontOverride = storage.fontOverride,
                onSuccess = { launchDirectly(app, null) },
                onCancel = { storage.incrementPausedAvoided() }
            )
        }
    }

    private fun buildLaunchOptions(intent: Intent, sourceView: View?): Bundle? = runCatching {
        val anchor = sourceView?.takeIf { it.isAttachedToWindow && it.width > 0 && it.height > 0 }
        if (anchor != null) {
            val loc = IntArray(2)
            anchor.getLocationOnScreen(loc)
            intent.sourceBounds = Rect(loc[0], loc[1], loc[0] + anchor.width, loc[1] + anchor.height)
            ActivityOptions.makeClipRevealAnimation(
                anchor,
                0,
                0,
                anchor.width,
                anchor.height
            ).toBundle()
        } else if (rootFrame.isAttachedToWindow && rootFrame.width > 0 && rootFrame.height > 0) {
            val size = dp(72)
            val startX = ((rootFrame.width - size) / 2).coerceAtLeast(0)
            val startY = ((rootFrame.height - size) / 2).coerceAtLeast(0)
            val loc = IntArray(2)
            rootFrame.getLocationOnScreen(loc)
            intent.sourceBounds = Rect(
                loc[0] + startX,
                loc[1] + startY,
                loc[0] + startX + size,
                loc[1] + startY + size
            )
            ActivityOptions.makeClipRevealAnimation(
                rootFrame,
                startX,
                startY,
                size,
                size
            ).toBundle()
        } else {
            null
        }
    }.getOrNull()

    private fun launchDirectly(app: AppEntry, sourceView: View? = null) {
        storage.incrementLaunches()
        val intent = Intent(Intent.ACTION_MAIN).apply {
            addCategory(Intent.CATEGORY_LAUNCHER)
            component = ComponentName(app.packageName, app.activityName)
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED
        }
        val launchOpts = buildLaunchOptions(intent, sourceView)
        safeStartActivity(intent, "Unable to open ${app.label}", launchOpts)
    }

    private fun canUninstallPackage(packageName: String): Boolean = runCatching {
        val ai = packageManager.getApplicationInfo(packageName, 0)
        val isSystem = (ai.flags and ApplicationInfo.FLAG_SYSTEM) != 0
        val isUpdatedSystem = (ai.flags and ApplicationInfo.FLAG_UPDATED_SYSTEM_APP) != 0
        !isSystem || isUpdatedSystem
    }.getOrDefault(false)

    private fun showAppOptionsDialog(app: AppEntry) {
        val pinned = storage.getPinnedPackages()
        val pinnedIdx = pinned.indexOf(app.packageName)
        val isPinned = pinnedIdx >= 0

        val actions = mutableListOf<SheetAction>()
        if (isPinned) {
            if (pinned.size > 1) {
                actions.add(SheetAction("Rearrange Apps", accent = true) {
                    if (!isHomeVisible()) showHome()
                    setRearrangeMode(true)
                })
            }
            actions.add(SheetAction("Unpin from Home") {
                pinned.remove(app.packageName)
                storage.savePinnedPackages(pinned)
                renderEssentials()
                refreshDrawerList(drawerSearchInput.text?.toString().orEmpty())
            })
        } else {
            actions.add(SheetAction("Pin to Home (Essential)", accent = true) {
                pinned.add(app.packageName)
                storage.savePinnedPackages(pinned)
                renderEssentials()
                refreshDrawerList(drawerSearchInput.text?.toString().orEmpty())
            })
        }

        actions.add(SheetAction("Change Icon") {
            val extPack = activeExternalPack()
            if (extPack != null) showExternalIconPickerDialog(app, extPack) else showBuiltInIconPickerDialog(app)
        })
        actions.add(SheetAction("Rename App") { showRenameDialog(app) })
        actions.add(SheetAction("Hide App") {
            val hidden = storage.getHiddenPackages()
            hidden.add(app.packageName)
            storage.saveHiddenPackages(hidden)
            if (isPinned) {
                pinned.remove(app.packageName)
                storage.savePinnedPackages(pinned)
            }
            renderEssentials()
            refreshDrawerList(drawerSearchInput.text?.toString().orEmpty())
        })
        actions.add(SheetAction("App Info") {
            val infoIntent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                data = Uri.parse("package:${app.packageName}")
            }
            safeStartActivity(infoIntent, "Cannot open App Info")
        })
        if (canUninstallPackage(app.packageName)) {
            actions.add(SheetAction("Uninstall App") {
                pendingUninstallPkg = app.packageName
                pendingUninstallLabel = app.label
                val uninstallIntent = Intent(Intent.ACTION_DELETE).apply {
                    data = Uri.parse("package:${app.packageName}")
                }
                safeStartActivity(uninstallIntent, "Cannot uninstall ${app.label}")
            })
        }

        themedSheetOverlay.showActionSheet(
            title = app.label,
            subtitle = if (app.label != app.originalLabel) app.originalLabel else null,
            actions = actions,
            theme = activeTheme,
            fontOverride = storage.fontOverride
        )
    }

    // Searchable built-in picker across all bundled Arcticons + 42 categories!
    private fun showBuiltInIconPickerDialog(app: AppEntry) {
        val style = storage.iconStyle
        val shape = storage.iconShape

        // Combine 42 categories + all bundled Arcticons drawables into one searchable list
        val catalog = mutableListOf<Pair<String, String>>()
        CustomIconPack.ALL_DEFS.forEach { def -> catalog.add(def.id to def.label) }
        bundledIconEngine.getAllBundledArcticons().forEach { resName ->
            val pretty = resName.removePrefix("ic_arc_").replace('_', ' ')
            catalog.add(resName to pretty)
        }

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
        }

        val searchBox = EditText(this).apply {
            hint = "Search built-in icons..."
            textSize = 14f
            isSingleLine = true
            setTextColor(activeTheme.textPrimary)
            setHintTextColor(activeTheme.textSecondary)
            typeface = currentUiFont()
            background = roundedDrawable(activeTheme.surface, activeTheme.border, minOf(activeTheme.cornerRadiusDp, 10), 1)
            setPadding(dp(12), dp(9), dp(12), dp(9))
        }
        root.addView(searchBox, LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
        ).apply { bottomMargin = dp(8) })

        val statusText = TextView(this).apply {
            textSize = 11.5f
            typeface = currentMonoFont()
            setTextColor(activeTheme.textSecondary)
            setPadding(dp(2), 0, dp(2), dp(8))
        }
        root.addView(statusText)

        val scroll = ScrollView(this).apply {
            isVerticalScrollBarEnabled = false
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(300))
        }
        val gridCol = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
        }
        scroll.addView(gridCol)
        root.addView(scroll)

        fun renderMatches(query: String) {
            gridCol.removeAllViews()
            val q = query.trim().lowercase(Locale.US)
            val matches = if (q.isEmpty()) {
                catalog.take(50)
            } else {
                catalog.filter { it.second.lowercase(Locale.US).contains(q) || it.first.lowercase(Locale.US).contains(q) }
                    .sortedBy { !it.second.lowercase(Locale.US).startsWith(q) }
                    .take(50)
            }

            statusText.text = if (q.isEmpty()) {
                "${catalog.size} built-in icons · type to search"
            } else {
                "${matches.size} match(es) for \"$q\""
            }

            val cols = 5
            matches.chunked(cols).forEach { chunk ->
                val row = LinearLayout(this).apply {
                    orientation = LinearLayout.HORIZONTAL
                    gravity = Gravity.CENTER_VERTICAL
                    setPadding(0, dp(4), 0, dp(6))
                }
                chunk.forEach { (key, label) ->
                    val cell = LinearLayout(this).apply {
                        orientation = LinearLayout.VERTICAL
                        gravity = Gravity.CENTER_HORIZONTAL
                        background = themeTilePressDrawable(activeTheme, minOf(activeTheme.cornerRadiusDp, 10))
                        setPadding(dp(2), dp(4), dp(2), dp(4))
                        layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
                        setOnClickListener {
                            storage.setCustomIcon(app.packageName, key)
                            iconCache.invalidate()
                            renderEssentials()
                            refreshDrawerList(drawerSearchInput.text?.toString().orEmpty())
                            themedSheetOverlay.dismiss()
                        }
                    }
                    val iv = ImageView(this).apply { scaleType = ImageView.ScaleType.FIT_CENTER }
                    cell.addView(iv, LinearLayout.LayoutParams(dp(42), dp(42)))
                    iconCache.bindBundledPreview(iv, key, label, 42, activeTheme, style, shape)

                    cell.addView(TextView(this).apply {
                        text = label
                        textSize = 9f
                        typeface = currentMonoFont()
                        setTextColor(activeTheme.textSecondary)
                        gravity = Gravity.CENTER
                        maxLines = 1
                        ellipsize = TextUtils.TruncateAt.END
                        setPadding(0, dp(3), 0, 0)
                    })
                    row.addView(cell)
                }
                repeat(cols - chunk.size) {
                    row.addView(View(this), LinearLayout.LayoutParams(0, 1, 1f))
                }
                gridCol.addView(row)
            }
        }

        searchBox.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {}
            override fun afterTextChanged(s: Editable?) {
                renderMatches(s?.toString().orEmpty())
            }
        })

        renderMatches("")

        themedSheetOverlay.showCustomSheet(
            title = "Icon for ${app.label}",
            contentView = root,
            theme = activeTheme,
            fontOverride = storage.fontOverride,
            neutralLabel = "Reset Auto",
            onNeutral = {
                storage.setCustomIcon(app.packageName, null)
                iconCache.invalidate()
                renderEssentials()
                refreshDrawerList(drawerSearchInput.text?.toString().orEmpty())
            }
        )
    }

    private fun showExternalIconPickerDialog(app: AppEntry, packPkg: String) {
        val packLabel = installedIconPacks.firstOrNull { it.packageName == packPkg }?.label ?: "Icon Pack"
        val tintExt = activeTintExternal()
        val framedExt = activeFramedExternal()

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
        }

        val searchBox = EditText(this).apply {
            hint = "Search $packLabel icons..."
            textSize = 14f
            isSingleLine = true
            setTextColor(activeTheme.textPrimary)
            setHintTextColor(activeTheme.textSecondary)
            typeface = currentUiFont()
            background = roundedDrawable(activeTheme.surface, activeTheme.border, minOf(activeTheme.cornerRadiusDp, 10), 1)
            setPadding(dp(12), dp(9), dp(12), dp(9))
        }
        root.addView(searchBox, LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
        ).apply { bottomMargin = dp(10) })

        val statusText = TextView(this).apply {
            text = "Loading icons..."
            textSize = 12f
            typeface = currentMonoFont()
            setTextColor(activeTheme.textSecondary)
            setPadding(dp(2), 0, dp(2), dp(8))
        }
        root.addView(statusText)

        val scroll = ScrollView(this).apply {
            isVerticalScrollBarEnabled = false
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(300))
        }
        val gridCol = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
        }
        scroll.addView(gridCol)
        root.addView(scroll)

        var loadedNames: List<String> = emptyList()

        fun renderMatches(query: String) {
            gridCol.removeAllViews()
            val q = query.trim().lowercase(Locale.US)
            val matches = if (q.isEmpty()) {
                loadedNames.take(45)
            } else {
                loadedNames.filter { it.lowercase(Locale.US).contains(q) }
                    .sortedBy { !it.lowercase(Locale.US).startsWith(q) }
                    .take(45)
            }

            statusText.text = if (q.isEmpty()) {
                "Showing 45 of ${loadedNames.size} icons · type to search"
            } else {
                "${matches.size} match(es) for \"$q\""
            }

            val cols = 5
            matches.chunked(cols).forEach { chunk ->
                val row = LinearLayout(this).apply {
                    orientation = LinearLayout.HORIZONTAL
                    gravity = Gravity.CENTER_VERTICAL
                    setPadding(0, dp(4), 0, dp(6))
                }
                chunk.forEach { dName ->
                    val cell = LinearLayout(this).apply {
                        orientation = LinearLayout.VERTICAL
                        gravity = Gravity.CENTER_HORIZONTAL
                        background = themeTilePressDrawable(activeTheme, minOf(activeTheme.cornerRadiusDp, 10))
                        setPadding(dp(2), dp(4), dp(2), dp(4))
                        layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
                        setOnClickListener {
                            storage.setCustomExternalIcon(packPkg, app.packageName, dName)
                            iconCache.invalidate()
                            renderEssentials()
                            refreshDrawerList(drawerSearchInput.text?.toString().orEmpty())
                            themedSheetOverlay.dismiss()
                        }
                    }
                    val iv = ImageView(this).apply { scaleType = ImageView.ScaleType.FIT_CENTER }
                    cell.addView(iv, LinearLayout.LayoutParams(dp(40), dp(40)))
                    iconCache.bindExternalDrawablePreview(iv, packPkg, dName, 40, activeTheme, tintExt, framedExt)

                    cell.addView(TextView(this).apply {
                        text = dName.replace('_', ' ')
                        textSize = 9f
                        typeface = currentMonoFont()
                        setTextColor(activeTheme.textSecondary)
                        gravity = Gravity.CENTER
                        maxLines = 1
                        ellipsize = TextUtils.TruncateAt.END
                        setPadding(0, dp(3), 0, 0)
                    })
                    row.addView(cell)
                }
                repeat(cols - chunk.size) {
                    row.addView(View(this), LinearLayout.LayoutParams(0, 1, 1f))
                }
                gridCol.addView(row)
            }
        }

        searchBox.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {}
            override fun afterTextChanged(s: Editable?) {
                if (loadedNames.isNotEmpty()) renderMatches(s?.toString().orEmpty())
            }
        })

        themedSheetOverlay.showCustomSheet(
            title = "Icon for ${app.label}",
            contentView = root,
            theme = activeTheme,
            fontOverride = storage.fontOverride,
            neutralLabel = "Reset Auto",
            onNeutral = {
                storage.setCustomExternalIcon(packPkg, app.packageName, null)
                iconCache.invalidate()
                renderEssentials()
                refreshDrawerList(drawerSearchInput.text?.toString().orEmpty())
            }
        )

        bgExecutor.execute {
            val pack = iconPackManager.loadPackSync(packPkg)
            val names = pack?.allDrawableNames.orEmpty()
            mainHandler.post {
                loadedNames = names
                if (names.isEmpty()) {
                    statusText.text = "No searchable drawables found in $packLabel"
                } else {
                    val seed = app.originalLabel.lowercase(Locale.US).substringBefore(' ').take(10)
                    val hasSeed = names.any { it.lowercase(Locale.US).contains(seed) }
                    if (hasSeed && seed.length >= 3) {
                        searchBox.setText(seed)
                        searchBox.setSelection(seed.length)
                    } else {
                        renderMatches("")
                    }
                }
            }
        }
    }

    private fun showRenameDialog(app: AppEntry) {
        themedSheetOverlay.showTextInputSheet(
            title = "Rename ${app.originalLabel}",
            initialText = app.label,
            hint = app.originalLabel,
            theme = activeTheme,
            fontOverride = storage.fontOverride,
            onSave = { newLabel ->
                storage.setCustomLabel(app.packageName, newLabel)
                loadInstalledApps()
            },
            onReset = {
                storage.setCustomLabel(app.packageName, null)
                loadInstalledApps()
            }
        )
    }

    private fun showOverlayLayer(target: View, fromOffsetX: Float, fromOffsetY: Float) {
        val overlays = listOf(drawerLayer, hubLayer, timelineView, insightsView, settingsLayer)
        overlays.forEach { v ->
            v.animate().cancel()
            if (v !== target) {
                v.visibility = View.GONE
                v.alpha = 1f
                v.translationX = 0f
                v.translationY = 0f
            }
        }
        val useBlurredBg = (target === drawerLayer || target === hubLayer ||
            target === timelineView || target === insightsView) &&
            BackgroundManager.hasCustomBackground(this)
        if (useBlurredBg) {
            if (overlayBgLayer.visibility != View.VISIBLE) {
                overlayBgLayer.animate().cancel()
                overlayBgLayer.alpha = 0f
                overlayBgLayer.visibility = View.VISIBLE
                overlayBgLayer.animate()
                    .alpha(1f)
                    .setDuration(130L)
                    .setInterpolator(DecelerateInterpolator())
                    .start()
            }
        } else {
            overlayBgLayer.animate().cancel()
            overlayBgLayer.visibility = View.GONE
            overlayBgLayer.alpha = 1f
        }
        target.alpha = 0f
        target.translationX = fromOffsetX
        target.translationY = fromOffsetY
        target.visibility = View.VISIBLE
        target.animate()
            .alpha(1f)
            .translationX(0f)
            .translationY(0f)
            .setDuration(130L)
            .setInterpolator(DecelerateInterpolator())
            .start()
    }

    private fun hideOverlayLayer(v: View) {
        if (v.visibility != View.VISIBLE) return
        v.animate().cancel()
        v.animate()
            .alpha(0f)
            .setDuration(100L)
            .setInterpolator(AccelerateInterpolator())
            .withEndAction {
                v.visibility = View.GONE
                v.alpha = 1f
                v.translationX = 0f
                v.translationY = 0f
            }
            .start()
    }

    private fun openDrawer() {
        hideKeyboard()
        stopHubTimeTicker()
        if (isRearrangingHome) setRearrangeMode(false)
        themedSheetOverlay.dismissImmediate()
        drawerSearchInput.setText("")
        refreshDrawerList("", preserveScroll = false)
        showOverlayLayer(drawerLayer, fromOffsetX = 0f, fromOffsetY = dp(24).toFloat())
    }

    private fun openHub() {
        hideKeyboard()
        if (isRearrangingHome) setRearrangeMode(false)
        themedSheetOverlay.dismissImmediate()
        NotificationHubService.ensureBound(this, allowComponentBounce = true)
        renderHubContent()
        showOverlayLayer(hubLayer, fromOffsetX = -dp(24).toFloat(), fromOffsetY = 0f)
        startHubTimeTicker()
    }

    private fun openSettings() {
        activeSettingsPage = null
        hideKeyboard()
        stopHubTimeTicker()
        if (isRearrangingHome) setRearrangeMode(false)
        themedSheetOverlay.dismissImmediate()
        settingsLayer.scrollTo(0, 0)
        settingsRowSavedX.clear()
        refreshInstalledIconPacks()
        renderSettingsScreen()
        showOverlayLayer(settingsLayer, fromOffsetX = 0f, fromOffsetY = dp(18).toFloat())
    }

    private fun showHome() {
        hideKeyboard()
        stopHubTimeTicker()
        themedSheetOverlay.dismissImmediate()
        hideOverlayLayer(drawerLayer)
        hideOverlayLayer(hubLayer)
        hideOverlayLayer(timelineView)
        hideOverlayLayer(insightsView)
        hideOverlayLayer(settingsLayer)
        hideOverlayLayer(overlayBgLayer)
        keypadOverlay.dismiss(countAsAvoided = false)
        renderGlance()
        renderEssentials()
        updateClockAndMeta()
        updateHubBadge()
    }

    private fun returnToHome() {
        commandInput.setText("")
        showHome()
    }

    private fun resolvePackageLabel(pkg: String, appMap: Map<String, AppEntry>): String {
        appMap[pkg]?.let { return it.label }
        return runCatching {
            val ai = packageManager.getApplicationInfo(pkg, 0)
            packageManager.getApplicationLabel(ai).toString()
        }.getOrElse { pkg }
    }

    private fun readUriBytesBounded(uri: Uri, maxBytes: Int): ByteArray? {
        return contentResolver.openInputStream(uri)?.use { input ->
            val out = java.io.ByteArrayOutputStream()
            val buf = ByteArray(8192)
            var total = 0
            while (true) {
                val n = input.read(buf)
                if (n <= 0) break
                total += n
                if (total > maxBytes) return@use null
                out.write(buf, 0, n)
            }
            out.toByteArray()
        }
    }

    @Suppress("DEPRECATION")
    private fun getInstalledVersionName(): String = runCatching {
        packageManager.getPackageInfo(packageName, 0).versionName ?: "1.7.1"
    }.getOrDefault("1.7.1")

    private fun addSettingsSubheader(target: LinearLayout, title: String) {
        target.addView(TextView(this).apply {
            text = title
            textSize = 10.5f
            letterSpacing = 0.14f
            typeface = currentMonoBoldFont()
            setTextColor(activeTheme.textSecondary)
            setPadding(dp(2), dp(12), dp(2), dp(6))
        })
    }

    private fun navigateToSettingsPage(pageId: String?) {
        activeSettingsPage = pageId
        renderSettingsScreen(animateDir = if (pageId != null) 1 else -1, resetScroll = true)
    }

    private fun handleSettingsBack() {
        if (activeSettingsPage != null) {
            navigateToSettingsPage(null)
        } else {
            showHome()
        }
    }

    private fun addSettingsCategoryRow(id: String, title: String) {
        val radius = minOf(activeTheme.cornerRadiusDp, 12)
        val row = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            background = themeCardDrawable(activeTheme, radiusDp = radius)
            setPadding(dp(16), dp(15), dp(16), dp(15))
            setOnClickListener {
                performHapticFeedback(android.view.HapticFeedbackConstants.CLOCK_TICK)
                navigateToSettingsPage(id)
            }
        }

        row.addView(TextView(this).apply {
            text = title
            textSize = 13f
            letterSpacing = 0.14f
            typeface = currentMonoBoldFont()
            setTextColor(activeTheme.textPrimary)
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        })

        row.addView(TextView(this).apply {
            text = "→"
            textSize = 16f
            typeface = currentMonoFont()
            setTextColor(activeTheme.textSecondary)
            setPadding(dp(10), 0, 0, 0)
        })

        settingsContent.addView(
            row,
            LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = dp(8) }
        )
    }

    private fun renderSettingsScreen(animateDir: Int = 0, resetScroll: Boolean = false) {
        val savedScrollY = if (resetScroll) 0 else settingsLayer.scrollY
        settingsRowScrollMap.forEach { (key, hsv) ->
            settingsRowSavedX[key] = hsv.scrollX
        }
        settingsRowScrollMap.clear()
        settingsContent.removeAllViews()
        settingsBgPreviewImage = null
        settingsBgPreviewClock = null
        settingsBgPreviewLabel = null

        val page = activeSettingsPage
        val pageTitle = when (page) {
            "appearance" -> "APPEARANCE"
            "layout" -> "HOME & LAYOUT"
            "detox" -> "FOCUS & DETOX"
            "system" -> "SYSTEM & DATA"
            "about" -> "COMMANDS & ABOUT"
            else -> "MINIMALSHELL SETTINGS"
        }

        val topRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(0, 0, 0, dp(14))
        }

        if (page != null) {
            val backGroup = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                setPadding(0, dp(4), dp(12), dp(4))
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
                setOnClickListener {
                    performHapticFeedback(android.view.HapticFeedbackConstants.CLOCK_TICK)
                    navigateToSettingsPage(null)
                }
            }
            backGroup.addView(TextView(this).apply {
                text = "←"
                textSize = 18f
                typeface = currentMonoBoldFont()
                setTextColor(activeTheme.accent)
                setPadding(0, 0, dp(10), 0)
            })
            backGroup.addView(TextView(this).apply {
                text = pageTitle
                textSize = 13f
                letterSpacing = 0.16f
                typeface = currentMonoBoldFont()
                setTextColor(activeTheme.textPrimary)
            })
            topRow.addView(backGroup)
        } else {
            topRow.addView(TextView(this).apply {
                text = pageTitle
                textSize = 13f
                letterSpacing = 0.16f
                typeface = currentMonoFont()
                setTextColor(activeTheme.textSecondary)
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
            })
        }

        topRow.addView(TextView(this).apply {
            text = "✕"
            textSize = 18f
            setTextColor(activeTheme.textPrimary)
            setPadding(dp(12), dp(4), dp(4), dp(4))
            setOnClickListener {
                activeSettingsPage = null
                showHome()
            }
        })
        settingsContent.addView(topRow)

        val usageGranted = InsightsEngine.hasUsagePermission(this)
        val notifGranted = NotificationHubService.isPermissionGranted(this)
        val contactsGranted = ContactsHelper.hasPermission(this)
        val appMap = allApps.associateBy { it.packageName }
        val mutedPkgs = storage.getMutedHubPackages()
        val hiddenPkgs = storage.getHiddenPackages()
        val versionName = getInstalledVersionName()

        when (page) {
            null -> {
                // Main Settings Index
                val insightsBtn = LinearLayout(this).apply {
                    orientation = LinearLayout.HORIZONTAL
                    gravity = Gravity.CENTER_VERTICAL
                    background = themeAccentDrawable(activeTheme, minOf(activeTheme.cornerRadiusDp, 12))
                    setPadding(dp(16), dp(14), dp(16), dp(14))
                    setOnClickListener { openInsights() }
                }
                insightsBtn.addView(TextView(this).apply {
                    text = "Insights"
                    textSize = 15f
                    typeface = currentMonoBoldFont()
                    setTextColor(activeTheme.accentText)
                    layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
                })
                insightsBtn.addView(TextView(this).apply {
                    text = "→"
                    textSize = 16f
                    setTextColor(activeTheme.accentText)
                })
                settingsContent.addView(insightsBtn, LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
                ).apply { bottomMargin = dp(8) })

                addSettingsCategoryRow("appearance", "APPEARANCE")
                addSettingsCategoryRow("layout", "HOME & LAYOUT")
                addSettingsCategoryRow("detox", "FOCUS & DETOX")
                addSettingsCategoryRow("system", "SYSTEM & DATA")
                addSettingsCategoryRow("about", "COMMANDS & ABOUT")

                settingsContent.addView(TextView(this).apply {
                    text = "MinimalShell v$versionName  ·  Offline-first  ·  Zero internet permission"
                    textSize = 10.5f
                    typeface = currentMonoFont()
                    setTextColor(activeTheme.textSecondary)
                    gravity = Gravity.CENTER
                    setPadding(dp(4), dp(24), dp(4), dp(8))
                })
            }

            "appearance" -> {
                addSettingsSubheader(settingsContent, "THEMES")
                Themes.ALL.forEach { t ->
                    val selected = t.id == activeTheme.id
                    val card = LinearLayout(this).apply {
                        orientation = LinearLayout.HORIZONTAL
                        gravity = Gravity.CENTER_VERTICAL
                        background = themeCardDrawable(
                            activeTheme,
                            radiusDp = minOf(activeTheme.cornerRadiusDp, 12),
                            selected = selected
                        )
                        setPadding(dp(12), dp(10), dp(14), dp(10))
                        setOnClickListener {
                            storage.themeId = t.id
                            activeTheme = t
                            iconCache.invalidate()
                            applyThemeToUI()
                            preloadActiveIconPack()
                            renderSettingsScreen()
                        }
                    }

                    val iconHolder = FrameLayout(this).apply {
                        background = roundedDrawable(t.bg, t.border, minOf(t.cornerRadiusDp, 10), 1)
                        setPadding(dp(4), dp(4), dp(4), dp(4))
                    }
                    val previewIcon = ImageView(this).apply { scaleType = ImageView.ScaleType.FIT_CENTER }
                    iconHolder.addView(previewIcon, FrameLayout.LayoutParams(dp(34), dp(34), Gravity.CENTER))
                    card.addView(iconHolder, LinearLayout.LayoutParams(dp(42), dp(42)).apply { rightMargin = dp(12) })
                    iconCache.bindBundledPreview(previewIcon, "phone", "Phone", 34, t, IconStyles.THEME, IconShapes.THEME)

                    val textCol = LinearLayout(this).apply {
                        orientation = LinearLayout.VERTICAL
                        layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
                    }
                    textCol.addView(TextView(this).apply {
                        text = t.label
                        textSize = 15.5f * t.effectiveUiTextScale(FontOverrides.THEME)
                        typeface = t.boldTypeface(this@MainActivity, FontOverrides.THEME)
                        setTextColor(if (selected) activeTheme.accent else activeTheme.textPrimary)
                    })
                    textCol.addView(TextView(this).apply {
                        text = t.subtitle
                        textSize = 11f
                        typeface = currentMonoFont()
                        setTextColor(activeTheme.textSecondary)
                        maxLines = 1
                        ellipsize = TextUtils.TruncateAt.END
                    })
                    card.addView(textCol)

                    if (selected) {
                        card.addView(TextView(this).apply {
                            text = "●"
                            textSize = 14f
                            setTextColor(activeTheme.accent)
                        })
                    }

                    settingsContent.addView(card, LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
                    ).apply { bottomMargin = dp(8) })
                }

                addBackgroundSettingsSection(settingsContent)

                addSettingsSubheader(settingsContent, "ICON STYLE")
                settingsContent.addView(makeChipSelectorRow("icon_style", IconStyles.ALL, storage.iconStyle) { id ->
                    storage.iconStyle = id
                    if (activeExternalPack() != null) storage.setThemeIconPack(activeTheme.id, null)
                    iconCache.invalidate()
                    applyThemeToUI()
                    renderSettingsScreen()
                })

                addSettingsSubheader(settingsContent, "ICON SHAPE")
                settingsContent.addView(makeChipSelectorRow("icon_shape", IconShapes.ALL, storage.iconShape) { id ->
                    storage.iconShape = id
                    iconCache.invalidate()
                    renderEssentials()
                    refreshDrawerList(drawerSearchInput.text?.toString().orEmpty())
                    renderSettingsScreen()
                })

                addSettingsSubheader(settingsContent, "FONT STYLE")
                val fontOptions = FontOverrides.ALL.toMutableList()
                if (FontManager.hasCustomFont(this)) {
                    fontOptions.add(FontOverrides.CUSTOM to "Imported Font")
                }
                settingsContent.addView(makeFontChipSelectorRow("font_style", fontOptions, storage.fontOverride) { id ->
                    storage.fontOverride = id
                    applyThemeToUI()
                    renderSettingsScreen()
                })
                settingsContent.addView(makeSettingsActionRow(
                    if (FontManager.hasCustomFont(this)) "Replace Custom Font (.ttf / .otf)" else "Import Custom Font (.ttf / .otf)"
                ) {
                    val intent = Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
                        addCategory(Intent.CATEGORY_OPENABLE)
                        type = "*/*"
                    }
                    runCatching {
                        @Suppress("DEPRECATION")
                        startActivityForResult(intent, REQ_IMPORT_FONT)
                    }.onFailure { showToast("File picker unavailable") }
                })

                val activePackPkg = activeExternalPack()
                if (installedIconPacks.isNotEmpty() || activePackPkg != null) {
                    val installedMap = installedIconPacks.associateBy { it.packageName }
                    addSettingsSubheader(settingsContent, "EXTERNAL ICON PACK (OPTIONAL)")
                    val packOptions = mutableListOf<Pair<String, String>>()
                    packOptions.add("" to "Use Built-In")
                    installedIconPacks.forEach { packOptions.add(it.packageName to it.label) }
                    settingsContent.addView(makeChipSelectorRow("ext_pack", packOptions, activePackPkg.orEmpty()) { chosenPkg ->
                        val pkgOrNull = chosenPkg.takeIf { it.isNotBlank() }
                        storage.setThemeIconPack(activeTheme.id, pkgOrNull)
                        if (pkgOrNull != null) {
                            val packMeta = installedIconPacks.firstOrNull { it.packageName == pkgOrNull }
                            if (packMeta != null) storage.setThemeTintExternal(activeTheme.id, packMeta.likelyMonochrome)
                        }
                        iconCache.invalidate()
                        preloadActiveIconPack()
                        renderEssentials()
                        refreshDrawerList(drawerSearchInput.text?.toString().orEmpty())
                        renderSettingsScreen()
                    })

                    if (activePackPkg != null) {
                        val activePackLabel = installedMap[activePackPkg]?.label ?: activePackPkg.substringAfterLast('.')
                        settingsContent.addView(makeToggleRow(
                            "Tint $activePackLabel to theme colors",
                            activeTintExternal()
                        ) { checked ->
                            storage.setThemeTintExternal(activeTheme.id, checked)
                            iconCache.invalidate()
                            renderEssentials()
                            refreshDrawerList(drawerSearchInput.text?.toString().orEmpty())
                        })
                        settingsContent.addView(makeChipSelectorRow("ext_frame", IconFrameModes.ALL, storage.externalIconFrame) { mode ->
                            storage.externalIconFrame = mode
                            iconCache.invalidate()
                            renderEssentials()
                            refreshDrawerList(drawerSearchInput.text?.toString().orEmpty())
                            renderSettingsScreen()
                        })
                    }
                }
            }

            "layout" -> {
                addSettingsSubheader(settingsContent, "GRID COLUMNS")
                val gridColsOpts = listOf("4" to "4 Columns", "3" to "3 Columns")
                settingsContent.addView(makeChipSelectorRow("grid_cols", gridColsOpts, storage.homeGridColumns.toString()) { id ->
                    storage.homeGridColumns = id.toIntOrNull() ?: 4
                    renderEssentials()
                    renderSettingsScreen()
                })
                addSettingsSubheader(settingsContent, "DISPLAY & GESTURES")
                settingsContent.addView(makeToggleRow(
                    "24-hour clock format",
                    storage.clock24h
                ) { checked ->
                    storage.clock24h = checked
                    updateClockAndMeta()
                })
                settingsContent.addView(makeToggleRow(
                    "Hide top status bar",
                    storage.hideStatusBar
                ) { checked ->
                    storage.hideStatusBar = checked
                    applyStatusBarVisibility()
                    rootFrame.requestApplyInsets()
                })
                settingsContent.addView(makeToggleRow(
                    "Double-tap empty space for command bar",
                    storage.doubleTapCommandEnabled
                ) { checked ->
                    storage.doubleTapCommandEnabled = checked
                })
            }

            "detox" -> {
                addSettingsSubheader(settingsContent, "BEHAVIOR")
                settingsContent.addView(makeToggleRow(
                    "4-digit pause on non-essential apps",
                    storage.frictionEnabled
                ) { checked -> storage.frictionEnabled = checked })

                settingsContent.addView(makeToggleRow(
                    "Auto-launch unique app match",
                    storage.autoLaunchEnabled
                ) { checked -> storage.autoLaunchEnabled = checked })

                settingsContent.addView(makeToggleRow(
                    "Direct call (skip dialer on call command)",
                    storage.directCallEnabled
                ) { checked ->
                    storage.directCallEnabled = checked
                    if (checked && checkSelfPermission(Manifest.permission.CALL_PHONE) != PackageManager.PERMISSION_GRANTED) {
                        pendingCallNumber = null
                        requestPermissions(arrayOf(Manifest.permission.CALL_PHONE), REQ_CALL_PHONE)
                    }
                })

                if (mutedPkgs.isNotEmpty()) {
                    addSettingsSubheader(settingsContent, "MUTED IN HUB (TAP TO UNMUTE)")
                    mutedPkgs.forEach { pkg ->
                        val label = resolvePackageLabel(pkg, appMap)
                        settingsContent.addView(TextView(this).apply {
                            text = "Unmute  $label"
                            textSize = 14f
                            typeface = currentUiFont()
                            setTextColor(activeTheme.textPrimary)
                            setPadding(dp(4), dp(8), dp(4), dp(8))
                            setOnClickListener {
                                mutedPkgs.remove(pkg)
                                storage.saveMutedHubPackages(mutedPkgs)
                                updateHubBadge()
                                renderSettingsScreen()
                            }
                        })
                    }
                }

                if (hiddenPkgs.isNotEmpty()) {
                    addSettingsSubheader(settingsContent, "HIDDEN APPS (TAP TO RESTORE)")
                    hiddenPkgs.forEach { pkg ->
                        val label = resolvePackageLabel(pkg, appMap)
                        settingsContent.addView(TextView(this).apply {
                            text = "Restore  $label"
                            textSize = 14f
                            typeface = currentUiFont()
                            setTextColor(activeTheme.textPrimary)
                            setPadding(dp(4), dp(8), dp(4), dp(8))
                            setOnClickListener {
                                hiddenPkgs.remove(pkg)
                                storage.saveHiddenPackages(hiddenPkgs)
                                refreshDrawerList("")
                                renderSettingsScreen()
                            }
                        })
                    }
                }
            }

            "system" -> {
                addSettingsSubheader(settingsContent, "PERMISSIONS")
                settingsContent.addView(makeSettingsActionRow(
                    if (usageGranted) "Usage Access (Insights)  ·  Enabled" else "Enable Usage Access for Insights"
                ) {
                    safeStartActivity(
                        Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS),
                        "Open Android Settings > Usage Access"
                    )
                })
                settingsContent.addView(makeSettingsActionRow(
                    if (notifGranted) "Notification Hub  ·  Enabled" else "Enable Notification Hub Access"
                ) {
                    safeStartActivity(
                        Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS),
                        "Open Android Settings > Notification Access"
                    )
                })
                settingsContent.addView(makeSettingsActionRow(
                    if (contactsGranted) "Contact Lookup (call/msg/wa)  ·  Enabled" else "Enable Contacts for call / msg / wa"
                ) {
                    if (!contactsGranted) {
                        requestPermissions(arrayOf(Manifest.permission.READ_CONTACTS), REQ_CONTACTS)
                    } else {
                        showToast("Contacts lookup already enabled")
                    }
                })

                addSettingsSubheader(settingsContent, "BACKUP & RESTORE")
                val backupRow = LinearLayout(this).apply {
                    orientation = LinearLayout.HORIZONTAL
                }
                backupRow.addView(makeHalfButton("Export .json") {
                    val intent = Intent(Intent.ACTION_CREATE_DOCUMENT).apply {
                        addCategory(Intent.CATEGORY_OPENABLE)
                        type = "application/json"
                        putExtra(Intent.EXTRA_TITLE, "minimalshell-backup.json")
                    }
                    runCatching {
                        @Suppress("DEPRECATION")
                        startActivityForResult(intent, REQ_EXPORT_BACKUP)
                    }.onFailure { showToast("File picker unavailable") }
                }, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply { rightMargin = dp(8) })

                backupRow.addView(makeHalfButton("Import .json") {
                    val intent = Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
                        addCategory(Intent.CATEGORY_OPENABLE)
                        type = "*/*"
                    }
                    runCatching {
                        @Suppress("DEPRECATION")
                        startActivityForResult(intent, REQ_IMPORT_BACKUP)
                    }.onFailure { showToast("File picker unavailable") }
                }, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
                settingsContent.addView(backupRow)

                addSettingsSubheader(settingsContent, "LAUNCHER")
                settingsContent.addView(TextView(this).apply {
                    text = "Set / Switch Default Home App"
                    textSize = 15f
                    gravity = Gravity.CENTER
                    typeface = currentBoldFont()
                    setTextColor(activeTheme.accentText)
                    background = themeAccentDrawable(activeTheme, minOf(activeTheme.cornerRadiusDp, 12))
                    setPadding(dp(14), dp(12), dp(14), dp(12))
                    setOnClickListener {
                        safeStartActivity(Intent(Settings.ACTION_HOME_SETTINGS), "Open Android Settings > Default Apps")
                    }
                })
            }

            "about" -> {
                addSettingsSubheader(settingsContent, "COMMAND REFERENCE")
                settingsContent.addView(TextView(this).apply {
                    text = """
                        - buy milk       → Add To-Do on Home
                        # gate code 4421 → Save quick Note
                        !10m tea         → Start 10 min Timer
                        focus 25m        → Focus countdown (silences Hub)
                        alarm 07:30      → Set Alarm (supports am/pm)
                        call mom         → Direct call contact or number
                        msg mom hi       → Compose SMS
                        wa mom hi        → Direct WhatsApp chat
                        map coffee       → Search Google Maps
                        torch            → Toggle rear flashlight
                        wifi / bt / dnd  → Quick system settings
                        glass / bg       → Toggle Liquid Glass / Wallpaper
                        blur 12          → Set background blur (0–25)
                        opacity 80       → Set background opacity (0–100%)
                        ? query          → Web Search
                        = 245 * 18       → Calc (tap → to copy)
                        /cal · /hub      → Timeline Calendar / Hub
                        /insights        → Screen Time Insights
                    """.trimIndent()
                    textSize = 12f
                    typeface = currentMonoFont()
                    setTextColor(activeTheme.textSecondary)
                    setLineSpacing(dp(4).toFloat(), 1f)
                    background = if (activeTheme.liquidGlass) {
                        liquidGlassDrawable(activeTheme, minOf(activeTheme.cornerRadiusDp, 12))
                    } else {
                        roundedDrawable(activeTheme.surface, activeTheme.border, minOf(activeTheme.cornerRadiusDp, 12), 1)
                    }
                    setPadding(dp(14), dp(12), dp(14), dp(12))
                })

                settingsContent.addView(TextView(this).apply {
                    text = "MinimalShell v$versionName  ·  Offline-first  ·  Zero internet permission"
                    textSize = 10.5f
                    typeface = currentMonoFont()
                    setTextColor(activeTheme.textSecondary)
                    gravity = Gravity.CENTER
                    setPadding(dp(4), dp(22), dp(4), dp(8))
                })
            }
        }

        if (animateDir != 0) {
            settingsContent.animate().cancel()
            settingsContent.alpha = 0.25f
            settingsContent.translationX = dp(22 * animateDir).toFloat()
            settingsContent.animate()
                .alpha(1f)
                .translationX(0f)
                .setDuration(140L)
                .setInterpolator(android.view.animation.DecelerateInterpolator())
                .start()
        } else {
            settingsContent.animate().cancel()
            settingsContent.alpha = 1f
            settingsContent.translationX = 0f
        }

        settingsLayer.post { settingsLayer.scrollTo(0, savedScrollY) }
    }

    private fun makeFontChipSelectorRow(
        scrollKey: String,
        options: List<Pair<String, String>>,
        selectedId: String,
        onSelect: (String) -> Unit
    ): View {
        val scroll = HorizontalScrollView(this).apply {
            isHorizontalScrollBarEnabled = false
        }
        settingsRowScrollMap[scrollKey] = scroll
        val savedX = settingsRowSavedX[scrollKey] ?: 0
        if (savedX > 0) scroll.post { scroll.scrollTo(savedX, 0) }
        val row = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            setPadding(0, dp(2), 0, dp(8))
        }
        val r = minOf(activeTheme.cornerRadiusDp, 12)
        options.forEach { (id, label) ->
            val selected = id == selectedId
            val tv = TextView(this).apply {
                text = label
                textSize = 13f
                typeface = if (id == FontOverrides.THEME) currentUiFont()
                else FontManager.previewTypeface(this@MainActivity, id)
                setTextColor(if (selected) activeTheme.accentText else activeTheme.textPrimary)
                background = if (selected) themeAccentDrawable(activeTheme, r) else themeCardDrawable(activeTheme, r)
                setPadding(dp(12), dp(8), dp(12), dp(8))
                setOnClickListener {
                    performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
                    onSelect(id)
                }
            }
            row.addView(tv, LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { rightMargin = dp(8) })
        }
        scroll.addView(row)
        return scroll
    }

    private fun makeChipSelectorRow(
        scrollKey: String,
        options: List<Pair<String, String>>,
        selectedId: String,
        onSelect: (String) -> Unit
    ): View {
        val scroll = HorizontalScrollView(this).apply {
            isHorizontalScrollBarEnabled = false
        }
        settingsRowScrollMap[scrollKey] = scroll
        val savedX = settingsRowSavedX[scrollKey] ?: 0
        if (savedX > 0) scroll.post { scroll.scrollTo(savedX, 0) }
        val row = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            setPadding(0, dp(2), 0, dp(6))
        }
        val r = minOf(activeTheme.cornerRadiusDp, 12)
        options.forEach { (id, label) ->
            val selected = id == selectedId
            val tv = TextView(this).apply {
                text = label
                textSize = 12.5f
                typeface = currentUiFont()
                setTextColor(if (selected) activeTheme.accentText else activeTheme.textPrimary)
                background = if (selected) themeAccentDrawable(activeTheme, r) else themeCardDrawable(activeTheme, r)
                setPadding(dp(12), dp(8), dp(12), dp(8))
                setOnClickListener {
                    performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
                    onSelect(id)
                }
            }
            row.addView(tv, LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { rightMargin = dp(8) })
        }
        scroll.addView(row)
        return scroll
    }

    private fun makeHalfButton(label: String, onClick: () -> Unit): View = TextView(this).apply {
        text = label
        textSize = scaledSp(13.5f)
        gravity = Gravity.CENTER
        typeface = currentUiFont()
        setTextColor(activeTheme.textPrimary)
        background = themeCardDrawable(activeTheme, minOf(activeTheme.cornerRadiusDp, 12))
        setPadding(dp(12), dp(12), dp(12), dp(12))
        setOnClickListener {
            performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
            onClick()
        }
    }

    private fun makeToggleRow(label: String, initialValue: Boolean, onToggle: (Boolean) -> Unit): View {
        var checked = initialValue
        val rowRadius = minOf(activeTheme.cornerRadiusDp, 12)
        val trackW = dp(44)
        val trackH = dp(24)
        val thumbSize = dp(16)
        val pad = dp(4)
        val travel = (trackW - thumbSize - pad * 2).toFloat()
        val trackR = if (activeTheme.cornerRadiusDp == 0) 0 else 12
        val thumbR = if (activeTheme.cornerRadiusDp == 0) 0 else 8

        val track = FrameLayout(this)
        val thumb = View(this)
        track.addView(thumb, FrameLayout.LayoutParams(thumbSize, thumbSize, Gravity.START or Gravity.CENTER_VERTICAL).apply {
            leftMargin = pad
        })

        fun updateVisual(animate: Boolean) {
            track.background = if (checked) {
                roundedDrawable(activeTheme.accent, Color.TRANSPARENT, trackR, 0)
            } else {
                roundedDrawable(activeTheme.bg, activeTheme.border, trackR, 1)
            }
            thumb.background = roundedDrawable(
                if (checked) activeTheme.accentText else activeTheme.textSecondary,
                Color.TRANSPARENT,
                thumbR,
                0
            )
            val targetX = if (checked) travel else 0f
            thumb.animate().cancel()
            if (animate) {
                thumb.animate().translationX(targetX).setDuration(130L).setInterpolator(DecelerateInterpolator()).start()
            } else {
                thumb.translationX = targetX
            }
        }
        updateVisual(animate = false)

        val row = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            background = themeCardDrawable(activeTheme, rowRadius)
            setPadding(dp(14), dp(12), dp(14), dp(12))
            setOnClickListener {
                performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
                checked = !checked
                updateVisual(animate = true)
                onToggle(checked)
            }
        }
        row.addView(TextView(this).apply {
            text = label
            textSize = scaledSp(14f)
            typeface = currentUiFont()
            setTextColor(activeTheme.textPrimary)
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply {
                rightMargin = dp(12)
            }
        })
        row.addView(track, LinearLayout.LayoutParams(trackW, trackH))
        row.layoutParams = LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
        ).apply { bottomMargin = dp(8) }
        return row
    }

    private fun makeSettingsActionRow(label: String, onClick: () -> Unit): View {
        val tv = TextView(this).apply {
            text = label
            textSize = scaledSp(14f)
            typeface = currentUiFont()
            setTextColor(activeTheme.textPrimary)
            background = themeCardDrawable(activeTheme, minOf(activeTheme.cornerRadiusDp, 12))
            setPadding(dp(14), dp(12), dp(14), dp(12))
            setOnClickListener {
                performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
                onClick()
            }
        }
        tv.layoutParams = LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
        ).apply { bottomMargin = dp(8) }
        return tv
    }

    private fun applyCustomBackground() {
        val hasBg = BackgroundManager.hasCustomBackground(this)
        if (!hasBg) {
            customBgImageView.visibility = View.GONE
            customBgImageView.setImageDrawable(null)
            overlayBgImageView.setImageDrawable(null)
            overlayBgLayer.visibility = View.GONE
            settingsBgPreviewImage?.visibility = View.GONE
            settingsBgPreviewImage?.setImageDrawable(null)
            return
        }

        val alpha = storage.bgOpacity / 100f
        val blur = storage.bgBlur
        val liquidGlass = storage.bgLiquidGlass
        customBgImageView.visibility = View.VISIBLE
        customBgImageView.alpha = alpha
        overlayBgImageView.alpha = alpha
        settingsBgPreviewImage?.visibility = View.VISIBLE
        settingsBgPreviewImage?.alpha = alpha

        val token = ++bgLoadToken
        bgExecutor.execute {
            val bundle = BackgroundManager.loadBundle(this, blur, liquidGlass)
            mainHandler.post {
                if (isDestroyed || isFinishing || token != bgLoadToken) return@post
                val homeBmp = bundle.homeBitmap
                if (homeBmp != null && !homeBmp.isRecycled) {
                    customBgImageView.setImageBitmap(homeBmp)
                    settingsBgPreviewImage?.setImageBitmap(homeBmp)
                }
                val overlayBmp = bundle.overlayBitmap
                if (overlayBmp != null && !overlayBmp.isRecycled) {
                    overlayBgImageView.setImageBitmap(overlayBmp)
                }
                val baseTheme = Themes.byId(storage.themeId)
                val adapted = BackgroundManager.resolveTheme(baseTheme, storage.bgOpacity, bundle.samplePixels, storage.bgContrastMode)
                    .copy(liquidGlass = liquidGlass)
                if (adapted != activeTheme) {
                    activeTheme = adapted
                    applyThemeToUI(reloadBackground = false)
                    if (settingsLayer.visibility == View.VISIBLE) renderSettingsScreen()
                }
            }
        }
    }

    private fun scheduleCustomBgBlurUpdate(immediate: Boolean = false) {
        bgBlurRunnable?.let { mainHandler.removeCallbacks(it) }
        val task = Runnable { applyCustomBackground() }
        bgBlurRunnable = task
        if (immediate) {
            task.run()
        } else {
            mainHandler.postDelayed(task, 90L)
        }
    }

    private fun launchBackgroundPicker() {
        val intent = Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
            addCategory(Intent.CATEGORY_OPENABLE)
            type = "image/*"
        }
        runCatching {
            @Suppress("DEPRECATION")
            startActivityForResult(intent, REQ_IMPORT_BG)
        }.onFailure { showToast("Image picker unavailable") }
    }

    private fun updateSettingsBgPreviewText(theme: LauncherTheme) {
        val useShadow = !theme.isLight
        val shadow = Color.argb(185, 0, 0, 0)
        settingsBgPreviewClock?.apply {
            setTextColor(theme.textPrimary)
            if (useShadow) setShadowLayer(dp(4).toFloat(), 0f, dp(1).toFloat(), shadow)
            else setShadowLayer(0f, 0f, 0f, Color.TRANSPARENT)
        }
        settingsBgPreviewLabel?.apply {
            setTextColor(theme.textSecondary)
            if (useShadow) setShadowLayer(dp(3).toFloat(), 0f, dp(1).toFloat(), shadow)
            else setShadowLayer(0f, 0f, 0f, Color.TRANSPARENT)
        }
    }

    private fun addBackgroundSettingsSection(target: LinearLayout = settingsContent) {
        settingsBgPreviewImage = null
        settingsBgPreviewClock = null
        settingsBgPreviewLabel = null
        addSettingsSubheader(target, "BACKGROUND")

        val hasBg = BackgroundManager.hasCustomBackground(this)
        val baseTheme = Themes.byId(storage.themeId)
        val cardRadius = minOf(activeTheme.cornerRadiusDp, 12)

        if (hasBg) {
            val previewCard = FrameLayout(this).apply {
                background = roundedDrawable(baseTheme.bg, activeTheme.border, cardRadius, 1)
                clipToOutline = true
            }
            previewCard.addView(
                View(this).apply { setBackgroundColor(baseTheme.bg) },
                FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.MATCH_PARENT
                )
            )
            val previewImg = ImageView(this).apply {
                scaleType = ImageView.ScaleType.CENTER_CROP
                alpha = storage.bgOpacity / 100f
            }
            settingsBgPreviewImage = previewImg
            previewCard.addView(
                previewImg,
                FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.MATCH_PARENT
                )
            )
            val sampleOverlay = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                gravity = Gravity.CENTER
            }
            val previewClock = TextView(this).apply {
                text = "12:45"
                typeface = currentClockFont()
                textSize = scaledClockSp(32f)
                letterSpacing = activeTheme.clockLetterSpacing
                gravity = Gravity.CENTER
            }
            val previewLabel = TextView(this).apply {
                text = "ADAPTIVE HOME PREVIEW"
                typeface = currentMonoFont()
                textSize = 10f
                letterSpacing = 0.14f
                gravity = Gravity.CENTER
            }
            val previewPill = TextView(this).apply {
                text = if (storage.bgLiquidGlass) "Liquid Glass" else "Classic Blur"
                typeface = currentMonoFont()
                textSize = 10f
                setTextColor(activeTheme.textPrimary)
                background = themeCardDrawable(activeTheme, minOf(activeTheme.cornerRadiusDp + 6, 20))
                setPadding(dp(12), dp(4), dp(12), dp(4))
            }
            settingsBgPreviewClock = previewClock
            settingsBgPreviewLabel = previewLabel
            updateSettingsBgPreviewText(activeTheme)
            sampleOverlay.addView(previewClock)
            sampleOverlay.addView(previewLabel)
            sampleOverlay.addView(
                previewPill,
                LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
                ).apply { topMargin = dp(8) }
            )
            previewCard.addView(
                sampleOverlay,
                FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.MATCH_PARENT
                )
            )
            previewCard.addView(
                View(this).apply {
                    background = roundedDrawable(Color.TRANSPARENT, activeTheme.border, cardRadius, 1)
                },
                FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.MATCH_PARENT
                )
            )
            target.addView(
                previewCard,
                LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(124)).apply {
                    bottomMargin = dp(8)
                }
            )

            // Manual Contrast Override (Auto / Light Text / Dark Text)
            target.addView(
                makeChipSelectorRow("bg_contrast", BgContrastModes.ALL, storage.bgContrastMode) { mode ->
                    storage.bgContrastMode = mode
                    iconCache.invalidate()
                    applyThemeToUI(reloadBackground = false)
                    renderSettingsScreen()
                }
            )

            target.addView(
                makeSettingsSliderCard(
                    label = "Opacity",
                    max = 100,
                    initialValue = storage.bgOpacity,
                    formatValue = { "$it%" },
                    onChanged = { value, finished ->
                        storage.bgOpacity = value
                        val a = value / 100f
                        customBgImageView.alpha = a
                        overlayBgImageView.alpha = a
                        settingsBgPreviewImage?.alpha = a
                        val liveTheme = BackgroundManager.resolveThemeFromCache(
                            Themes.byId(storage.themeId),
                            value,
                            storage.bgContrastMode
                        ).copy(liquidGlass = storage.bgLiquidGlass)
                        updateSettingsBgPreviewText(liveTheme)
                        if (finished && liveTheme != activeTheme) {
                            activeTheme = liveTheme
                            applyThemeToUI(reloadBackground = false)
                            if (settingsLayer.visibility == View.VISIBLE) renderSettingsScreen()
                        }
                    }
                )
            )

            target.addView(
                makeSettingsSliderCard(
                    label = "Blur",
                    max = 25,
                    initialValue = storage.bgBlur,
                    formatValue = { if (it == 0) "Off" else "$it" },
                    onChanged = { value, finished ->
                        storage.bgBlur = value
                        scheduleCustomBgBlurUpdate(immediate = finished)
                    }
                )
            )

            target.addView(
                makeToggleRow("Liquid Glass style", storage.bgLiquidGlass) { checked ->
                    rootFrame.performHapticFeedback(android.view.HapticFeedbackConstants.CLOCK_TICK)
                    storage.bgLiquidGlass = checked
                    applyThemeToUI()
                    renderSettingsScreen()
                }
            )

            target.addView(makeSettingsActionRow("Change Background Image") {
                launchBackgroundPicker()
            })
            target.addView(makeSettingsActionRow("Remove Background") {
                bgBlurRunnable?.let { mainHandler.removeCallbacks(it) }
                bgLoadToken++
                BackgroundManager.clearBackground(this)
                activeTheme = Themes.byId(storage.themeId).copy(liquidGlass = storage.bgLiquidGlass)
                iconCache.invalidate()
                applyThemeToUI()
                renderSettingsScreen()
                showToast("Background removed")
            })

            applyCustomBackground()
        } else {
            target.addView(makeSettingsActionRow("Choose Background Image") {
                launchBackgroundPicker()
            })
            target.addView(
                makeToggleRow("Liquid Glass style", storage.bgLiquidGlass) { checked ->
                    rootFrame.performHapticFeedback(android.view.HapticFeedbackConstants.CLOCK_TICK)
                    storage.bgLiquidGlass = checked
                    applyThemeToUI()
                    renderSettingsScreen()
                }
            )
        }
    }

    private fun makeSettingsSliderCard(
        label: String,
        max: Int,
        initialValue: Int,
        formatValue: (Int) -> String,
        onChanged: (value: Int, finished: Boolean) -> Unit
    ): View {
        val card = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = themeCardDrawable(activeTheme, minOf(activeTheme.cornerRadiusDp, 12))
            setPadding(dp(14), dp(12), dp(14), dp(10))
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = dp(8) }
        }

        val header = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(0, 0, 0, dp(4))
        }
        header.addView(TextView(this).apply {
            text = label
            textSize = 14f
            typeface = currentUiFont()
            setTextColor(activeTheme.textPrimary)
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        })
        val valueText = TextView(this).apply {
            text = formatValue(initialValue)
            textSize = 12f
            typeface = currentMonoBoldFont()
            setTextColor(activeTheme.accent)
        }
        header.addView(valueText)
        card.addView(header)

        val seekBar = SeekBar(this).apply {
            this.max = max
            progress = initialValue.coerceIn(0, max)
            thumbTintList = ColorStateList.valueOf(activeTheme.accent)
            progressTintList = ColorStateList.valueOf(activeTheme.accent)
            progressBackgroundTintList = ColorStateList.valueOf(activeTheme.border)
            setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(sb: SeekBar?, value: Int, fromUser: Boolean) {
                    if (!fromUser) return
                    if (value == 0 || value == max) {
                        sb?.performHapticFeedback(android.view.HapticFeedbackConstants.CLOCK_TICK)
                    }
                    valueText.text = formatValue(value)
                    onChanged(value, false)
                }

                override fun onStartTrackingTouch(sb: SeekBar?) {}

                override fun onStopTrackingTouch(sb: SeekBar?) {
                    val v = sb?.progress ?: return
                    valueText.text = formatValue(v)
                    onChanged(v, true)
                }
            })
        }
        card.addView(
            seekBar,
            LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            )
        )
        return card
    }

    private fun addSectionTitle(title: String) {
        settingsContent.addView(TextView(this).apply {
            text = title
            textSize = 11f
            letterSpacing = 0.14f
            typeface = currentMonoBoldFont()
            setTextColor(activeTheme.textSecondary)
            setPadding(dp(2), dp(18), 0, dp(8))
        })
    }

    private fun showToast(
        message: String,
        durationMs: Long = 2200L,
        iconKind: String? = null,
        actionLabel: String? = null,
        onAction: (() -> Unit)? = null
    ) {
        val iconBmp = iconKind?.let { kind ->
            bundledIconEngine.renderUiGlyph(
                kind = kind,
                sizePx = dp(16).coerceAtLeast(16),
                theme = activeTheme,
                iconStyle = IconStyles.resolve(storage.iconStyle, activeTheme),
                tintColor = activeTheme.accent
            )
        }
        themedToastOverlay.show(
            message = message,
            theme = activeTheme,
            fontOverride = storage.fontOverride,
            durationMs = durationMs,
            aboveCommandBar = isHomeVisible(),
            iconBitmap = iconBmp,
            actionLabel = actionLabel,
            onAction = onAction
        )
    }

    private fun safeStartActivity(intent: Intent, fallbackMsg: String, options: Bundle? = null) {
        runCatching {
            if (options != null) startActivity(intent, options) else startActivity(intent)
        }.onFailure { showToast(fallbackMsg) }
    }

    private fun hideKeyboard() {
        val imm = getSystemService(Context.INPUT_METHOD_SERVICE) as InputMethodManager
        imm.hideSoftInputFromWindow(commandInput.windowToken, 0)
        imm.hideSoftInputFromWindow(drawerSearchInput.windowToken, 0)
        commandInput.clearFocus()
        drawerSearchInput.clearFocus()
    }
}
