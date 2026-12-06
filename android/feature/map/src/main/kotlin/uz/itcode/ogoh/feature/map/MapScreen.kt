package uz.itcode.ogoh.feature.map

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.viewinterop.AndroidView
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.maplibre.android.maps.MapLibreMap
import org.maplibre.android.maps.Style
import uz.itcode.ogoh.core.designsystem.component.OgohButtonVariant
import uz.itcode.ogoh.core.designsystem.component.OgohIconButton
import uz.itcode.ogoh.core.designsystem.component.OgohSheet
import uz.itcode.ogoh.core.designsystem.icon.OgohIcon
import uz.itcode.ogoh.core.designsystem.map.MapImages
import uz.itcode.ogoh.core.designsystem.theme.OgohTheme
import uz.itcode.ogoh.core.model.Camera

/**
 * Full-screen map (07 §7). Follows the car until the user drags the map; "Markazlash" returns to
 * following. [threeD] comes from [Map3dPolicy].
 */
@Composable
fun MapScreen(
    ui: MapUi,
    threeD: Boolean,
    onBack: () -> Unit,
    onVote: (Camera, Boolean) -> Unit = { _, _ -> },
    tilesUrl: String = MapStyle.DEFAULT_TILES_URL,
) {
    val context = LocalContext.current
    val colors = OgohTheme.colors
    val density = LocalDensity.current
    val dimens = OgohTheme.dimens
    val mapView = rememberMapView()
    var controller by remember { mutableStateOf<MapController?>(null) }
    var following by rememberSaveable { mutableStateOf(true) }
    var selectedId by rememberSaveable { mutableStateOf<Int?>(null) }
    val currentUi by rememberUpdatedState(ui)

    LaunchedEffect(mapView, colors.isDark, tilesUrl) {
        controller = null
        val json = withContext(Dispatchers.IO) { MapStyle.load(context, colors.isDark, tilesUrl) }
        val images = withContext(Dispatchers.Default) { HashMap(MapImages.render(colors, density)) }
        mapView.getMapAsync { map ->
            map.setStyle(Style.Builder().fromJson(json)) { style ->
                style.addImages(images)
                val created = MapController(map, style)
                setUp(map, created, onUserMove = { following = false }) { hit ->
                    when (hit) {
                        is MapHit.Marker -> selectedId = hit.cameraId
                        is MapHit.Cluster -> created.zoomInto(hit.point)
                    }
                }
                controller = created
            }
        }
    }

    val active = controller
    LaunchedEffect(active, threeD) { active?.setThreeD(threeD) }
    LaunchedEffect(active, ui.camerasVersion, ui.cameras.size) {
        if (active == null) return@LaunchedEffect
        val json = withContext(Dispatchers.Default) { CameraGeoJson.cameras(currentUi.cameras) }
        active.setCameras(json)
    }
    LaunchedEffect(active, ui.position, ui.headingDeg, following) {
        if (active == null) return@LaunchedEffect
        active.setUser(CameraGeoJson.user(ui.position, ui.headingDeg))
        val position = ui.position
        when {
            position != null && following -> active.follow(position, ui.headingDeg, animate = true)
            position == null && following -> active.showOverview(MapController.DefaultCenter)
        }
    }

    Box(Modifier.fillMaxSize().background(colors.bgBase)) {
        AndroidView(factory = { mapView }, modifier = Modifier.fillMaxSize())
        OgohIconButton(
            icon = OgohIcon.ChevronLeft,
            contentDescription = stringResource(R.string.map_back),
            onClick = onBack,
            modifier = Modifier.align(Alignment.TopStart).padding(dimens.screenEdge),
            variant = OgohButtonVariant.Secondary,
            size = dimens.mapControl,
        )
        MapControls(
            following = following,
            onCenter = { following = true },
            onZoom = { active?.zoomBy(it) },
            modifier = Modifier.align(Alignment.BottomEnd).padding(dimens.screenEdge),
        )
        BasicText(
            stringResource(R.string.map_attribution),
            modifier = Modifier.align(Alignment.BottomStart).padding(dimens.screenEdge),
            style = OgohTheme.type.caption.copy(color = colors.textTertiary),
        )
        val camera = selectedId?.let { id -> ui.cameras.firstOrNull { it.id == id } }
        OgohSheet(visible = camera != null, onDismissRequest = { selectedId = null }) {
            if (camera != null) {
                MarkerSheetContent(
                    details = CameraDetails.of(camera),
                    canVerify = ui.canVerify,
                    onVote = { yes ->
                        onVote(camera, yes)
                        selectedId = null
                    },
                    onClose = { selectedId = null },
                )
            }
        }
    }
}

private fun setUp(map: MapLibreMap, controller: MapController, onUserMove: () -> Unit, onHit: (MapHit) -> Unit) {
    map.uiSettings.setCompassEnabled(false)
    map.uiSettings.setLogoEnabled(false)
    map.uiSettings.setAttributionEnabled(false)
    map.addOnCameraMoveStartedListener { reason ->
        if (reason == MapLibreMap.OnCameraMoveStartedListener.REASON_API_GESTURE) onUserMove()
    }
    map.addOnMapClickListener { latLng ->
        val hit = controller.hitAt(latLng)
        hit?.let(onHit)
        hit != null
    }
}
