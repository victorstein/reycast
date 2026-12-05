package dev.victorstein.reycast

import android.content.ActivityNotFoundException
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.PixelFormat
import android.graphics.drawable.Drawable
import android.graphics.drawable.LayerDrawable
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.text.Editable
import android.text.TextWatcher
import android.util.Log
import android.view.ContextThemeWrapper
import android.view.Display
import android.view.KeyEvent
import android.view.LayoutInflater
import android.view.View
import android.view.ViewTreeObserver
import android.view.WindowManager
import android.view.animation.PathInterpolator
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import dev.victorstein.reycast.android.AppCatalog
import dev.victorstein.reycast.android.UsageStore
import dev.victorstein.reycast.core.CatalogEntry
import dev.victorstein.reycast.core.KeyAction
import dev.victorstein.reycast.core.KeyRouter
import dev.victorstein.reycast.core.Ranker
import java.util.concurrent.ExecutorService

class OverlaySession(
    private val context: Context,
    private val catalog: AppCatalog,
    private val usage: UsageStore,
    private val icons: MutableMap<String, Drawable>,
    private val background: ExecutorService,
    private val requestedAtMs: Long,
    private val windowType: Int,
    private val onClosed: () -> Unit,
) : Session {
    private val windowManager = context.getSystemService(WindowManager::class.java)
    private val mainHandler = Handler(Looper.getMainLooper())
    private val root = LayoutInflater.from(ContextThemeWrapper(context, android.R.style.Theme_DeviceDefault))
        .inflate(R.layout.overlay_panel, null) as OverlayRoot
    private val query: EditText = root.findViewById(R.id.query)
    private val rows: List<View>
    private val placeholderIcon: Drawable by lazy { context.getDrawable(android.R.drawable.sym_def_app_icon)!! }
    private val iconsLoading = HashSet<String>()
    private var entries: List<CatalogEntry> = emptyList()
    private var frecency: Map<String, Int> = emptyMap()
    private var results: List<CatalogEntry> = emptyList()
    private var selected = 0
    private var closed = false

    init {
        val container = root.findViewById<LinearLayout>(R.id.results)
        val inflater = LayoutInflater.from(root.context)
        rows = List(Ranker.MAX_RESULTS) {
            inflater.inflate(R.layout.row_result, container, false).also(container::addView)
        }
    }

    fun open() {
        placePanel()
        root.setOnClickListener { close() }
        root.onFocusLost = ::close
        root.onKey = ::handleKey
        query.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) = Unit
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) = Unit
            override fun afterTextChanged(s: Editable?) {
                selected = 0
                render()
            }
        })

        frecency = usage.scores()
        entries = catalog.cached()
        render()
        logFirstFrame()
        frost()
        playEntrance()
        windowManager.addView(root, overlayParams())
        query.requestFocus()

        val cachedEntries = entries
        background.execute {
            val fresh = catalog.refresh(cachedEntries)
            mainHandler.post {
                if (!closed && fresh != entries) {
                    entries = fresh
                    render()
                }
            }
        }
    }

    override fun close() {
        if (closed) return
        closed = true
        try {
            if (root.parent != null) windowManager.removeView(root)
        } finally {
            onClosed()
        }
    }

    private fun placePanel() {
        val screen = windowManager.maximumWindowMetrics.bounds
        val panel = root.findViewById<View>(R.id.panel)
        panel.background = SpinningBorder(
            BORDER_DP * context.resources.displayMetrics.density, 0f, fillColor = ReyCastColors.PANEL_FILL,
        )
        panel.layoutParams = (panel.layoutParams as FrameLayout.LayoutParams).apply {
            width = (screen.width() * 0.40).toInt()
            topMargin = (screen.height() * 0.15).toInt()
        }
    }

    private fun overlayParams() = WindowManager.LayoutParams(
        WindowManager.LayoutParams.MATCH_PARENT,
        WindowManager.LayoutParams.MATCH_PARENT,
        windowType,
        WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
        PixelFormat.TRANSLUCENT,
    ).apply {
        // placePanel() positions the panel from maximumWindowMetrics (the full display), so the window must
        // cover the full display, bars' areas included. A TYPE_APPLICATION_OVERLAY sits below the status bar
        // and taskbar, so clicks there never reach the scrim; the resulting focus loss closes the panel.
        fitInsetsTypes = 0
        title = "ReyCast"
    }

    private fun logFirstFrame() {
        root.viewTreeObserver.addOnDrawListener(object : ViewTreeObserver.OnDrawListener {
            private var logged = false
            override fun onDraw() {
                if (logged) return
                logged = true
                Log.i(TAG, "first frame +${SystemClock.uptimeMillis() - requestedAtMs} ms")
                // Removing an OnDrawListener from inside onDraw throws.
                mainHandler.post { root.viewTreeObserver.removeOnDrawListener(this) }
            }
        })
    }

    private fun frost() {
        val service = context as? ReyCastAccessibilityService ?: return
        val panel = root.findViewById<View>(R.id.panel)
        val backdrop = FrostedBackdrop(panel)
        panel.background = LayerDrawable(arrayOf(backdrop, panel.background))
        // Requested once the first frame is drawn: asked for earlier, the screenshot delays that frame ~30 ms.
        root.viewTreeObserver.addOnDrawListener(object : ViewTreeObserver.OnDrawListener {
            private var requested = false
            override fun onDraw() {
                if (requested) return
                requested = true
                // Removing an OnDrawListener from inside onDraw throws.
                mainHandler.post {
                    root.viewTreeObserver.removeOnDrawListener(this)
                    if (closed) return@post
                    service.frost(Display.DEFAULT_DISPLAY) { blurred, width, height ->
                        if (!closed) backdrop.show(blurred, width, height)
                    }
                }
            }
        })
    }

    // Drop & cascade: the panel drops in as it fades, then the visible rows ripple in. Only on open, so
    // typing never replays it, and it starts on the first frame, so the summon is no slower.
    private fun playEntrance() {
        val density = context.resources.displayMetrics.density
        root.findViewById<View>(R.id.panel).apply {
            alpha = 0f
            translationY = -14 * density
            animate().alpha(1f).translationY(0f).setDuration(PANEL_MS).setInterpolator(EASE_OUT).start()
        }
        rows.filter { it.visibility == View.VISIBLE }.forEachIndexed { index, row ->
            row.alpha = 0f
            row.translationY = -6 * density
            row.animate().alpha(1f).translationY(0f)
                .setStartDelay(ROW_DELAY_MS + index * ROW_STAGGER_MS)
                .setDuration(ROW_MS)
                .setInterpolator(EASE_OUT)
                .start()
        }
    }

    private fun render() {
        results = Ranker.rank(entries, query.text.toString(), frecency)
        selected = selected.coerceIn(0, maxOf(0, results.lastIndex))
        rows.forEachIndexed { index, row ->
            val entry = results.getOrNull(index)
            row.visibility = if (entry == null) View.GONE else View.VISIBLE
            if (entry != null) {
                row.tag = entry.component
                row.findViewById<TextView>(R.id.label).apply {
                    text = entry.label
                    setTextColor(if (index == selected) ReyCastColors.BLUE else ReyCastColors.TEXT)
                }
                row.setBackgroundResource(if (index == selected) R.drawable.row_selected_bg else 0)
                bindIcon(row.findViewById(R.id.icon), entry.component)
            }
        }
    }

    private fun bindIcon(view: ImageView, component: String) {
        icons[component]?.let {
            view.setImageDrawable(it)
            return
        }
        view.setImageDrawable(null)
        if (!iconsLoading.add(component)) return
        background.execute {
            val icon = catalog.loadIcon(component)
            mainHandler.post {
                val loaded = icon ?: placeholderIcon
                icons[component] = loaded
                if (closed) return@post
                rows.firstOrNull { it.visibility == View.VISIBLE && it.tag == component }
                    ?.findViewById<ImageView>(R.id.icon)
                    ?.setImageDrawable(loaded)
            }
        }
    }

    // Handled before the text field: it would consume ↑, move focus out on ↓ and turn Enter into an
    // editor action.
    private fun handleKey(event: KeyEvent): Boolean {
        if (closed) return true
        val unicodeWithoutAlt = event.getUnicodeChar(event.metaState and KeyEvent.META_ALT_MASK.inv())
        // Alt that produces no character is the Cmd key (system Meta→Alt remap); AltGr symbols like @ must type.
        val cmdHeld = event.isAltPressed && event.getUnicodeChar(event.metaState) <= 0
        val action = KeyRouter.route(event.keyCode, event.isCtrlPressed, cmdHeld, unicodeWithoutAlt)
        if (action == KeyAction.PassThrough) return false
        if (event.action == KeyEvent.ACTION_DOWN) perform(action)
        return true
    }

    private fun perform(action: KeyAction) {
        when (action) {
            KeyAction.MoveUp -> moveSelection(-1)
            KeyAction.MoveDown -> moveSelection(1)
            KeyAction.Launch -> results.getOrNull(selected)?.let(::launch)
            KeyAction.Close -> close()
            is KeyAction.Type -> {
                val start = query.selectionStart.coerceAtLeast(0)
                val end = query.selectionEnd.coerceAtLeast(0)
                query.text.replace(minOf(start, end), maxOf(start, end), action.char.toString())
            }
            KeyAction.PassThrough -> Unit
        }
    }

    private fun moveSelection(delta: Int) {
        selected = (selected + delta).coerceIn(0, maxOf(0, results.lastIndex))
        render()
    }

    // Started while the overlay is still visible: a visible overlay window is what exempts ReyCast from
    // Android's background-activity-start block.
    private fun launch(entry: CatalogEntry) {
        val component = ComponentName.unflattenFromString(entry.component) ?: return cannotOpen(entry)
        val intent = Intent(Intent.ACTION_MAIN)
            .addCategory(Intent.CATEGORY_LAUNCHER)
            .setComponent(component)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED)
        try {
            context.startActivity(intent)
        } catch (e: ActivityNotFoundException) {
            return cannotOpen(entry)
        } catch (e: SecurityException) {
            return cannotOpen(entry)
        }
        usage.record(entry.component)
        close()
    }

    private fun cannotOpen(entry: CatalogEntry) {
        Toast.makeText(context, context.getString(R.string.cannot_open, entry.label), Toast.LENGTH_SHORT).show()
        entries = entries - entry
        render()
    }

    private companion object {
        val EASE_OUT = PathInterpolator(0.2f, 0.8f, 0.2f, 1f)
        const val PANEL_MS = 320L
        const val ROW_MS = 340L
        const val ROW_DELAY_MS = 80L
        const val ROW_STAGGER_MS = 50L
        const val TAG = "ReyCast"
        const val BORDER_DP = 1.5f
    }
}
