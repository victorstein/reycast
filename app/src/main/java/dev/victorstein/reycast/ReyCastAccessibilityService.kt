package dev.victorstein.reycast

import android.accessibilityservice.AccessibilityService
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.view.accessibility.AccessibilityEvent
import dev.victorstein.reycast.android.LinkServer

/** Owns TYPE_ACCESSIBILITY_OVERLAY windows, which DeX does not force-hide, the link server and notice banners. */
class ReyCastAccessibilityService : AccessibilityService() {
    private var linkServer: LinkServer? = null
    private var noticeBanner: NoticeBanner? = null
    // The focus timer's callback doesn't advance in deep sleep; check it as soon as the screen comes back.
    private val screenOn = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) = FocusSession.checkDue()
    }
    private var screenOnRegistered = false

    override fun onServiceConnected() {
        ReyCastOverlay.accessibilityService = this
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
}
