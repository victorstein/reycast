package dev.victorstein.reycast

import android.content.ActivityNotFoundException
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.PixelFormat
import android.graphics.drawable.Drawable
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.text.TextUtils
import android.util.Log
import android.view.Gravity
import android.view.View
import android.view.ViewTreeObserver
import android.view.WindowManager
import android.view.animation.PathInterpolator
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import dev.victorstein.reycast.core.SwitchHistory
import dev.victorstein.reycast.core.SwitchKey
import java.util.concurrent.ExecutorService

/** The Cmd+Tab bar: recent apps in a see-through row; releasing Cmd switches to the selected one. */
class SwitcherSession(
    private val service: ReyCastAccessibilityService,
    private val packages: List<String>,
    initialSelection: Int,
    private val icons: MutableMap<String, Drawable>,
    private val background: ExecutorService,
    private val requestedAtMs: Long,
    private val onClosed: () -> Unit,
) : Session {
    private val windowManager = service.getSystemService(WindowManager::class.java)
    private val packageManager = service.packageManager
    private val mainHandler = Handler(Looper.getMainLooper())
    private val density = service.resources.displayMetrics.density
    // The highlight is its own view under the tiles, so it can slide from one tile to the next.
    private val highlight = View(service).apply { setBackgroundResource(R.drawable.row_selected_bg) }
    private val row = LinearLayout(service).apply {
        orientation = LinearLayout.HORIZONTAL
        clipChildren = false
    }
    private val bar = FrameLayout(service).apply {
        background = SpinningBorder(BORDER_DP * density, 0f, fillColor = ReyCastColors.PANEL_FILL)
        val padding = dp(14)
        setPadding(padding, padding, padding, padding)
        addView(highlight, FrameLayout.LayoutParams(0, 0))
        addView(row)
    }
    private val tiles = List(minOf(packages.size, MAX_TILES)) { tile().also(row::addView) }
    private var highlightPlaced = false
    private var selected = initialSelection
    private var closed = false

    fun open() {
        service.switchKeyHandler = ::handleKey
        render()
        val quickTap = !service.altHeld()
        // Kept invisible on a quick tap, so the exit fade doesn't flash a bar that was never meant to show.
        if (quickTap) bar.alpha = 0f
        windowManager.addView(bar, windowParams())
        // A quick tap: Cmd was let go before the bar existed, so its release will never arrive.
        if (quickTap) {
            commit()
            return
        }
        logFirstFrame()
        playEntrance()
    }

    fun step(delta: Int) {
        if (closed) return
        selected = SwitchHistory.step(selected, delta, packages.size)
        render()
    }

    override fun close() {
        if (closed) return
        closed = true
        if (service.switchKeyHandler == ::handleKey) service.switchKeyHandler = null
        onClosed()
        if (bar.parent == null) return
        // Fades out after the switch has started, so the next app appears without waiting on it.
        bar.animate().alpha(0f).scaleX(EXIT_SCALE).scaleY(EXIT_SCALE).setDuration(EXIT_MS).setInterpolator(EASE_OUT)
            .withEndAction { if (bar.parent != null) windowManager.removeView(bar) }
            .start()
    }

    private fun handleKey(key: SwitchKey) {
        when (key) {
            SwitchKey.Next -> step(+1)
            SwitchKey.Previous -> step(-1)
            SwitchKey.Commit -> commit()
            SwitchKey.Cancel -> close()
            SwitchKey.Swallow, SwitchKey.Pass -> Unit
        }
    }

    // Started while the bar's window is attached: an attached overlay window is what exempts ReyCast from
    // Android's background-activity-start block.
    private fun commit() {
        if (closed) return
        val packageName = packages[selected]
        val intent = packageManager.getLaunchIntentForPackage(packageName)
            ?.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED)
        try {
            if (intent == null) throw ActivityNotFoundException(packageName)
            service.startActivity(intent)
        } catch (e: ActivityNotFoundException) {
            cannotOpen(packageName)
        } catch (e: SecurityException) {
            cannotOpen(packageName)
        }
        close()
    }

    private fun cannotOpen(packageName: String) {
        service.switchStore.remove(packageName)
        Toast.makeText(service, service.getString(R.string.cannot_open, label(packageName)), Toast.LENGTH_SHORT).show()
    }

    // With more apps than tiles, the visible window slides so the selection stays on screen.
    private fun render() {
        val first = (selected - tiles.size + 1).coerceIn(0, maxOf(0, packages.size - tiles.size))
        tiles.forEachIndexed { slot, tile ->
            val index = first + slot
            val packageName = packages[index]
            val isSelected = index == selected
            if (isSelected) moveHighlightTo(slot)
            tile.getChildAt(0).animate().scaleX(if (isSelected) SELECTED_SCALE else 1f)
                .scaleY(if (isSelected) SELECTED_SCALE else 1f)
                .setDuration(SLIDE_MS).setInterpolator(EASE_OUT).start()
            (tile.getChildAt(1) as TextView).apply {
                text = label(packageName)
                setTextColor(if (isSelected) ReyCastColors.BLUE else ReyCastColors.TEXT)
            }
            bindIcon(tile.getChildAt(0) as ImageView, packageName)
        }
    }

    // Tiles are equal width, so a slot's position is known before layout and the first placement can be instant.
    private fun moveHighlightTo(slot: Int) {
        val tileWidth = dp(TILE_DP) + 2 * dp(TILE_PADDING_DP)
        if (!highlightPlaced) {
            // A fixed height, not MATCH_PARENT: in a wrap-content FrameLayout a lone MATCH_PARENT child is
            // measured against the whole screen and stretches the bar to full height.
            row.measure(View.MeasureSpec.UNSPECIFIED, View.MeasureSpec.UNSPECIFIED)
            highlight.layoutParams = FrameLayout.LayoutParams(tileWidth, row.measuredHeight)
        }
        val x = (slot * tileWidth).toFloat()
        if (!highlightPlaced) {
            highlight.translationX = x
            highlightPlaced = true
        } else {
            highlight.animate().translationX(x).setDuration(SLIDE_MS).setInterpolator(EASE_OUT).start()
        }
    }

    private fun playEntrance() {
        bar.alpha = 0f
        bar.scaleX = ENTRANCE_SCALE
        bar.scaleY = ENTRANCE_SCALE
        bar.animate().alpha(1f).scaleX(1f).scaleY(1f).setDuration(ENTRANCE_MS).setInterpolator(EASE_OUT).start()
    }

    private fun label(packageName: String): String = try {
        packageManager.getApplicationLabel(packageManager.getApplicationInfo(packageName, PackageManager.ApplicationInfoFlags.of(0))).toString()
    } catch (e: PackageManager.NameNotFoundException) {
        packageName
    }

    private fun bindIcon(view: ImageView, packageName: String) {
        view.tag = packageName
        icons[packageName]?.let {
            view.setImageDrawable(it)
            return
        }
        view.setImageDrawable(null)
        background.execute {
            val icon = try {
                packageManager.getApplicationIcon(packageName)
            } catch (e: PackageManager.NameNotFoundException) {
                packageManager.defaultActivityIcon
            }
            mainHandler.post {
                icons[packageName] = icon
                if (!closed && view.tag == packageName) view.setImageDrawable(icon)
            }
        }
    }

    private fun tile() = LinearLayout(service).apply {
        orientation = LinearLayout.VERTICAL
        gravity = Gravity.CENTER_HORIZONTAL
        val padding = dp(TILE_PADDING_DP)
        setPadding(padding, padding, padding, padding)
        // The selected icon grows into the padding; clipping to it would crop the enlarged icon.
        clipToPadding = false
        clipChildren = false
        addView(ImageView(service), LinearLayout.LayoutParams(dp(ICON_DP), dp(ICON_DP)))
        addView(TextView(service).apply {
            textSize = LABEL_SP
            typeface = ReyCastFont.get(service)
            gravity = Gravity.CENTER
            maxLines = 1
            ellipsize = TextUtils.TruncateAt.END
            setPadding(0, dp(6), 0, 0)
        }, LinearLayout.LayoutParams(dp(TILE_DP), LinearLayout.LayoutParams.WRAP_CONTENT))
    }

    private fun windowParams() = WindowManager.LayoutParams(
        WindowManager.LayoutParams.WRAP_CONTENT,
        WindowManager.LayoutParams.WRAP_CONTENT,
        WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
        // Not focusable: the app underneath keeps focus, and keys reach the switcher through the
        // accessibility service's key filter instead.
        WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
            WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
        PixelFormat.TRANSLUCENT,
    ).apply {
        gravity = Gravity.CENTER
        title = "ReyCast switcher"
    }

    private fun logFirstFrame() {
        bar.viewTreeObserver.addOnDrawListener(object : ViewTreeObserver.OnDrawListener {
            private var logged = false
            override fun onDraw() {
                if (logged) return
                logged = true
                Log.i(TAG, "switcher first frame +${SystemClock.uptimeMillis() - requestedAtMs} ms")
                // Removing an OnDrawListener from inside onDraw throws.
                mainHandler.post { bar.viewTreeObserver.removeOnDrawListener(this) }
            }
        })
    }

    private fun dp(value: Int) = (value * density).toInt()

    private companion object {
        val EASE_OUT = PathInterpolator(0.2f, 0.8f, 0.2f, 1f)
        const val MAX_TILES = 10
        const val BORDER_DP = 1.5f
        const val TILE_PADDING_DP = 10
        const val SLIDE_MS = 140L
        const val ENTRANCE_MS = 160L
        const val EXIT_MS = 110L
        const val ENTRANCE_SCALE = 0.94f
        const val EXIT_SCALE = 0.97f
        const val SELECTED_SCALE = 1.12f
        const val ICON_DP = 48
        const val TILE_DP = 88
        const val LABEL_SP = 12f
        const val TAG = "ReyCast"
    }
}
