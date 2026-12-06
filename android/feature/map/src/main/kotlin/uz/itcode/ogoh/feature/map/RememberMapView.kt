package uz.itcode.ogoh.feature.map

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import org.maplibre.android.MapLibre
import org.maplibre.android.maps.MapLibreMapOptions
import org.maplibre.android.maps.MapView

/**
 * A MapView that follows the composition's lifecycle. Leaving the composition (back to the drive
 * screen) walks it down to `onDestroy`, so the GL surface and tile cache are released.
 */
@Composable
@Suppress("DEPRECATION") // androidx.lifecycle.compose is not in the allowed library list (01 §2.4).
internal fun rememberMapView(): MapView {
    val context = LocalContext.current
    val mapView = remember { createMapView(context) }
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    DisposableEffect(lifecycle, mapView) {
        var reached = Lifecycle.Event.ON_CREATE
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_START -> mapView.onStart()
                Lifecycle.Event.ON_RESUME -> mapView.onResume()
                Lifecycle.Event.ON_PAUSE -> mapView.onPause()
                Lifecycle.Event.ON_STOP -> mapView.onStop()
                Lifecycle.Event.ON_DESTROY -> mapView.onDestroy()
                else -> Unit
            }
            reached = event
        }
        lifecycle.addObserver(observer)
        onDispose {
            lifecycle.removeObserver(observer)
            if (reached == Lifecycle.Event.ON_RESUME) mapView.onPause()
            if (reached == Lifecycle.Event.ON_RESUME ||
                reached == Lifecycle.Event.ON_START ||
                reached == Lifecycle.Event.ON_PAUSE
            ) {
                mapView.onStop()
            }
            if (reached != Lifecycle.Event.ON_DESTROY) mapView.onDestroy()
        }
    }
    return mapView
}

private fun createMapView(context: Context): MapView {
    MapLibre.getInstance(context)
    val options = MapLibreMapOptions.createFromAttributes(context)
        .textureMode(false)
        .compassEnabled(false)
        .logoEnabled(false)
        .attributionEnabled(false)
    return MapView(context, options).apply { onCreate(null) }
}
