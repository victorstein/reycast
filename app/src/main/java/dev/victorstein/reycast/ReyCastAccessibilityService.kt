package dev.victorstein.reycast

import android.accessibilityservice.AccessibilityService
import android.content.BroadcastReceiver
import android.graphics.Bitmap
import android.os.Handler
import android.os.Looper
import android.util.Log
import java.util.concurrent.Executors
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.util.AtomicFile
import android.view.KeyEvent
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityWindowInfo
import dev.victorstein.reycast.android.LinkServer
import dev.victorstein.reycast.android.SwitchStore
import dev.victorstein.reycast.core.SwitchKey
import dev.victorstein.reycast.core.OpenTasks
import dev.victorstein.reycast.core.SwitchKeys
import java.io.File
import java.io.IOException

/** Owns TYPE_ACCESSIBILITY_OVERLAY windows, which DeX does not force-hide, the link server and notice banners. */
class ReyCastAccessibilityService : AccessibilityService() {
    private var linkServer: LinkServer? = null
    private var noticeBanner: NoticeBanner? = null
    private val frostExecutor = Executors.newSingleThreadExecutor()
    private val mainHandler = Handler(Looper.getMainLooper())
    // The focus timer's callback doesn't advance in deep sleep; check it as soon as the screen comes back.
    private val screenOn = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) = FocusSession.checkDue()
    }
    private var screenOnRegistered = false
    private val focusTracker = Executors.newSingleThreadExecutor()
    private val launchable = java.util.concurrent.ConcurrentHashMap<String, Boolean>()
    private var homePackages: Set<String> = emptySet()
    private val syncSoon = Runnable { focusTracker.execute(::syncOpenTasks) }
    // One flag per key rather than a count: a missed key-up then fixes itself on that key's next release.
    private var altLeftDown = false
    private var altRightDown = false

    val switchStore: SwitchStore by lazy {
        SwitchStore(AtomicFile(File(filesDir, "switch.tsv")), focusTracker, ::excludedFromSwitcher)
    }

    /** Set by the open switcher; while null, key events are only watched for Alt, never consumed. */
    var switchKeyHandler: ((SwitchKey) -> Unit)? = null

    /** Cmd arrives as Alt after the system Meta→Alt remap. */
    fun altHeld(): Boolean = altLeftDown || altRightDown

    override fun onServiceConnected() {
        ReyCastOverlay.accessibilityService = this
        ReyCastOverlay.onServiceConnected?.invoke()
        linkServer?.stop()
        noticeBanner?.release()
        val banner = NoticeBanner(this).also { noticeBanner = it }
        linkServer = LinkServer(this, banner::show).also { it.start() }
        if (!screenOnRegistered) {
            val filter = IntentFilter().apply {
                addAction(Intent.ACTION_SCREEN_ON)
                addAction(Intent.ACTION_USER_PRESENT)
            }
            registerReceiver(screenOn, filter, RECEIVER_NOT_EXPORTED)
            screenOnRegistered = true
        }
        focusTracker.execute {
            homePackages = packageManager
                .queryIntentActivities(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME), PackageManager.ResolveInfoFlags.of(0))
                .map { it.activityInfo.packageName }.toSet()
            // Bottom to top, so the window on top ends up newest; the order of the others is not knowable.
            applicationWindows().reversed().forEach { window -> window.root?.packageName?.let { switchStore.focused(it.toString()) } }
            syncOpenTasks()
        }
    }

    /** Drops apps whose task is gone from the switcher; minimized ones keep their task and stay. */
    private fun syncOpenTasks() {
        val dump = try {
            val process = ProcessBuilder("dumpsys", "activity", "activities").redirectErrorStream(true).start()
            process.inputStream.bufferedReader().use { it.readText() }.also { process.waitFor() }
        } catch (e: IOException) {
            Log.w(TAG, "switcher can't read open tasks", e)
            return
        }
        val open = OpenTasks.parse(dump)
        // Never empty when readable: the home activity always has a task.
        if (open.isEmpty()) {
            Log.w(TAG, "switcher can't read open tasks (grant DUMP and PACKAGE_USAGE_STATS: scripts/install.sh): ${dump.take(200)}")
            return
        }
        switchStore.sync(open)
    }

    private fun applicationWindows(): List<AccessibilityWindowInfo> =
        windows.filter { it.type == AccessibilityWindowInfo.TYPE_APPLICATION }

    private fun trackFocus() {
        val apps = applicationWindows()
        val window = apps.firstOrNull { it.isFocused } ?: apps.firstOrNull { it.isActive } ?: return
        window.root?.packageName?.let { switchStore.focused(it.toString()) }
    }

    private fun excludedFromSwitcher(packageName: String): Boolean =
        packageName == this.packageName || packageName == SYSTEM_UI || packageName in homePackages ||
            !launchable.getOrPut(packageName) { packageManager.getLaunchIntentForPackage(packageName) != null }

    /**
     * Screenshots [displayId] and hands the blurred result to [onFrost] on the main thread, for
     * [FrostedBackdrop]. Android allows about one screenshot a second; a refused one is simply skipped.
     */
    fun frost(
        displayId: Int,
        halvings: Int = FrostedBackdrop.HALVINGS,
        onFailed: () -> Unit = {},
        onFrost: (blurred: Bitmap, screenWidth: Int, screenHeight: Int) -> Unit,
    ) {
        takeScreenshot(displayId, frostExecutor, object : TakeScreenshotCallback {
            override fun onSuccess(result: ScreenshotResult) {
                val buffer = result.hardwareBuffer
                val shot = Bitmap.wrapHardwareBuffer(buffer, result.colorSpace)
                buffer.close()
                if (shot == null) {
                    mainHandler.post(onFailed)
                    return
                }
                val blurred = FrostedBackdrop.blur(shot, halvings)
                mainHandler.post { onFrost(blurred, shot.width, shot.height) }
            }

            override fun onFailure(errorCode: Int) {
                Log.i(TAG, "frost screenshot refused: $errorCode")
                mainHandler.post(onFailed)
            }
        })
    }

    fun notice(text: String, onTap: () -> Unit) {
        noticeBanner?.show(text, onTap)
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        when (event?.eventType) {
            AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED, AccessibilityEvent.TYPE_WINDOWS_CHANGED -> {
                focusTracker.execute(::trackFocus)
                if (event.windowChanges and WINDOW_ADDED_OR_REMOVED != 0) {
                    // Coalesces a burst of window changes into one dumpsys; the task may outlive its window briefly.
                    mainHandler.removeCallbacks(syncSoon)
                    mainHandler.postDelayed(syncSoon, SYNC_DELAY_MS)
                }
            }
        }
    }

    // Every key passes through here once key filtering is on, so anything but an open switcher returns at once.
    override fun onKeyEvent(event: KeyEvent): Boolean {
        val isDown = event.action == KeyEvent.ACTION_DOWN
        when (event.keyCode) {
            KeyEvent.KEYCODE_ALT_LEFT -> altLeftDown = isDown
            KeyEvent.KEYCODE_ALT_RIGHT -> altRightDown = isDown
        }
        val handler = switchKeyHandler ?: return false
        val key = SwitchKeys.route(event.keyCode, event.action, event.isShiftPressed)
        if (key == SwitchKey.Pass) return false
        if (key != SwitchKey.Swallow) mainHandler.post { handler(key) }
        // The app underneath saw Alt go down, so it must see it come up too or it keeps Alt held.
        return key != SwitchKey.Commit
    }

    override fun onInterrupt() = Unit

    override fun onUnbind(intent: Intent?): Boolean {
        release()
        return super.onUnbind(intent)
    }

    override fun onDestroy() {
        release()
        super.onDestroy()
    }

    private fun release() {
        switchKeyHandler = null
        if (screenOnRegistered) {
            unregisterReceiver(screenOn)
            screenOnRegistered = false
        }
        linkServer?.stop()
        linkServer = null
        noticeBanner?.release()
        noticeBanner = null
        ReyCastOverlay.closeSession()
        if (ReyCastOverlay.accessibilityService === this) ReyCastOverlay.accessibilityService = null
    }

    private companion object {
        const val TAG = "ReyCast"
        const val SYSTEM_UI = "com.android.systemui"
        const val SYNC_DELAY_MS = 500L
        const val WINDOW_ADDED_OR_REMOVED = AccessibilityEvent.WINDOWS_CHANGE_ADDED or AccessibilityEvent.WINDOWS_CHANGE_REMOVED
    }
}
