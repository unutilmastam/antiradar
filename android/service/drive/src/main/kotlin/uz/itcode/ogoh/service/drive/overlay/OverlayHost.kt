package uz.itcode.ogoh.service.drive.overlay

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.VectorConverter
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalViewConfiguration
import androidx.compose.ui.platform.ViewConfiguration
import androidx.compose.ui.unit.IntOffset
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import uz.itcode.ogoh.core.datastore.OverlayPosition
import uz.itcode.ogoh.core.designsystem.component.OgohOverlay
import uz.itcode.ogoh.core.designsystem.component.OverlayContent
import uz.itcode.ogoh.core.designsystem.component.OverlayPanel
import uz.itcode.ogoh.core.designsystem.component.rememberCountdown
import uz.itcode.ogoh.core.designsystem.theme.OgohTheme
import uz.itcode.ogoh.core.model.DriveState
import uz.itcode.ogoh.core.model.VerifyRequest

/** Panel + gestures: drag, snap to the nearest vertical edge, tap opens the app, 600 ms hides. */
@Composable
internal fun OverlayHost(window: OverlayWindow, state: StateFlow<DriveState>, actions: OverlayActions) {
    OgohTheme {
        val drive by state.collectAsState()
        val remaining = rememberCountdown(drive.verify?.startedAtMs, VerifyRequest.TIMEOUT_MS)
        val content = OverlayModel.content(drive).let {
            if (it is OverlayContent.Verify) it.copy(remaining = remaining) else it
        }
        val margin = with(LocalDensity.current) { OgohOverlay.edgeMargin.roundToPx() }
        val motion = OgohTheme.motion
        val scope = rememberCoroutineScope()
        val offset = remember { Animatable(IntOffset.Zero, IntOffset.VectorConverter) }
        val position = remember { mutableStateOf(OverlayPosition()) }
        val orientation = LocalConfiguration.current.orientation

        LaunchedEffect(orientation) {
            position.value = actions.load(window.landscape)
            window.place(position.value, margin)
        }
        val base = LocalViewConfiguration.current
        CompositionLocalProvider(LocalViewConfiguration provides LongPress(base)) {
            Box(
                Modifier
                    .onSizeChanged {
                        window.onPanelSize(it.width, it.height)
                        window.place(position.value, margin)
                    }
                    .pointerInput(Unit) {
                        detectTapGestures(onTap = { actions.onOpenApp() }, onLongPress = { actions.onHide() })
                    }
                    .pointerInput(Unit) {
                        var drag = Offset.Zero
                        detectDragGestures(
                            onDragStart = { drag = Offset(window.left.toFloat(), window.top.toFloat()) },
                            onDrag = { change, amount ->
                                change.consume()
                                drag += amount
                                window.moveTo(drag.x.toInt(), drag.y.toInt())
                            },
                            onDragEnd = {
                                val geometry = window.geometry(margin)
                                val snapped = geometry.snap(window.left, window.top)
                                position.value = snapped
                                scope.launch {
                                    offset.snapTo(IntOffset(window.left, window.top))
                                    offset.animateTo(
                                        IntOffset(geometry.left(snapped), geometry.top(snapped)),
                                        motion.base(),
                                    ) {
                                        window.moveTo(value.x, value.y)
                                    }
                                    actions.save(window.landscape, snapped)
                                }
                            },
                        )
                    },
            ) {
                OverlayPanel(content, onVerify = actions::onVerify)
            }
        }
    }
}

/** "600 ms uzoq bosish" (07 §4); the platform default is shorter. */
private class LongPress(private val base: ViewConfiguration) : ViewConfiguration by base {
    override val longPressTimeoutMillis: Long get() = LONG_PRESS_MS

    private companion object {
        const val LONG_PRESS_MS = 600L
    }
}
