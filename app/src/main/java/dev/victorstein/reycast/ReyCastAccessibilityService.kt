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
import android.view.accessibility.AccessibilityEvent
import dev.victorstein.reycast.android.LinkServer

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
    }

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

    override fun onAccessibilityEvent(event: AccessibilityEvent?) = Unit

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
    }
}
