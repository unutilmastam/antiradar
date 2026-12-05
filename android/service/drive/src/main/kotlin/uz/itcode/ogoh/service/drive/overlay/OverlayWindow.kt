package uz.itcode.ogoh.service.drive.overlay

import android.content.Context
import android.graphics.PixelFormat
import android.os.Build
import android.view.Gravity
import android.view.WindowManager
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner
import timber.log.Timber
import uz.itcode.ogoh.core.datastore.OverlayPosition

/**
 * The overlay's window (07 §4): a ComposeView added to the WindowManager above other apps.
 * Positions are in pixels from the top-left corner; [OverlayGeometry] does the snapping.
 */
internal class OverlayWindow(private val context: Context) {
    private val windowManager = context.getSystemService(WindowManager::class.java)
    private val owner = OverlayOwner()
    private var view: ComposeView? = null
    private var panelW = 0
    private var panelH = 0

    private val params = WindowManager.LayoutParams(
        WindowManager.LayoutParams.WRAP_CONTENT,
        WindowManager.LayoutParams.WRAP_CONTENT,
        windowType(),
        WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
        PixelFormat.TRANSLUCENT,
    ).apply { gravity = Gravity.TOP or Gravity.START }

    val left: Int get() = params.x
    val top: Int get() = params.y
    val landscape: Boolean get() = context.resources.displayMetrics.let { it.widthPixels > it.heightPixels }

    fun show(content: ComposeView.() -> Unit): Boolean {
        if (view != null) return true
        val compose = ComposeView(context).apply {
            setViewTreeLifecycleOwner(owner)
            setViewTreeSavedStateRegistryOwner(owner)
            setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnDetachedFromWindow)
            content()
        }
        owner.resume()
        return try {
            windowManager.addView(compose, params)
            view = compose
            true
        } catch (e: WindowManager.BadTokenException) {
            Timber.w(e, "Overlay refused")
            false
        } catch (e: SecurityException) {
            Timber.w(e, "Overlay permission missing")
            false
        }
    }

    fun hide() {
        view?.let { runCatching { windowManager.removeView(it) } }
        view = null
        owner.destroy()
    }

    fun geometry(margin: Int): OverlayGeometry {
        val metrics = context.resources.displayMetrics
        return OverlayGeometry(metrics.widthPixels, metrics.heightPixels, panelW, panelH, margin)
    }

    fun onPanelSize(width: Int, height: Int) {
        panelW = width
        panelH = height
    }

    fun place(position: OverlayPosition, margin: Int) {
        val geometry = geometry(margin)
        moveTo(geometry.left(position), geometry.top(position))
    }

    fun moveTo(x: Int, y: Int) {
        params.x = x
        params.y = y
        view?.let { runCatching { windowManager.updateViewLayout(it, params) } }
    }

    private fun windowType(): Int = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
        WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
    } else {
        @Suppress("DEPRECATION")
        WindowManager.LayoutParams.TYPE_PHONE
    }
}
