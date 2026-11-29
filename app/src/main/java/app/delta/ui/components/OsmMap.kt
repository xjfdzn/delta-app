package app.delta.ui.components

import android.graphics.Color as AColor
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import org.osmdroid.tileprovider.tilesource.TileSourceFactory
import org.osmdroid.util.BoundingBox
import org.osmdroid.util.GeoPoint
import org.osmdroid.views.MapView
import org.osmdroid.views.overlay.Marker
import org.osmdroid.views.overlay.Polyline

data class MapPoint(val id: String, val lat: Double, val lng: Double, val title: String, val snippet: String = "")

/**
 * Mapa OpenStreetMap (osmdroid). Os blocos do mapa vistos ficam em cache no aparelho
 * e continuam disponíveis sem internet.
 */
@Composable
fun OsmMap(
    points: List<MapPoint>,
    modifier: Modifier = Modifier,
    lines: List<List<Pair<Double, Double>>> = emptyList(),
    fallbackCenter: Pair<Double, Double>? = null,
    fallbackZoom: Double = 5.0,
    singleZoom: Double = 14.0,
    onPointClick: (String) -> Unit = {},
    onLongPress: ((Double, Double) -> Unit)? = null,
) {
    val context = LocalContext.current
    val map = remember {
        MapView(context).apply {
            setTileSource(TileSourceFactory.MAPNIK)
            setMultiTouchControls(true)
            zoomController.setVisibility(org.osmdroid.views.CustomZoomButtonsController.Visibility.SHOW_AND_FADEOUT)
            minZoomLevel = 2.0
        }
    }
    DisposableEffect(map) {
        map.onResume()
        onDispose {
            map.onPause()
            map.onDetach()
        }
    }
    AndroidView(
        factory = { map },
        modifier = modifier,
        update = { view ->
            view.overlays.clear()
            if (onLongPress != null) {
                view.overlays.add(
                    org.osmdroid.views.overlay.MapEventsOverlay(object : org.osmdroid.events.MapEventsReceiver {
                        override fun singleTapConfirmedHelper(p: GeoPoint?): Boolean = false
                        override fun longPressHelper(p: GeoPoint?): Boolean {
                            if (p != null) onLongPress(p.latitude, p.longitude)
                            return true
                        }
                    }),
                )
            }
            lines.filter { it.size > 1 }.forEach { pts ->
                val line = Polyline(view)
                line.setPoints(pts.map { GeoPoint(it.first, it.second) })
                line.outlinePaint.color = AColor.rgb(194, 65, 12)
                line.outlinePaint.strokeWidth = 8f
                view.overlays.add(line)
            }
            points.forEach { p ->
                val m = Marker(view)
                m.position = GeoPoint(p.lat, p.lng)
                m.title = p.title
                m.snippet = p.snippet
                m.setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_BOTTOM)
                m.setOnMarkerClickListener { marker, mv ->
                    if (marker.isInfoWindowShown) {
                        onPointClick(p.id)
                    } else {
                        marker.showInfoWindow()
                        mv.controller.animateTo(marker.position)
                    }
                    true
                }
                view.overlays.add(m)
            }
            val all = points.map { it.lat to it.lng } + lines.flatten()
            if (view.tag != all.size) {
                view.tag = all.size
                when {
                    all.size == 1 -> {
                        view.controller.setZoom(singleZoom)
                        view.controller.setCenter(GeoPoint(all[0].first, all[0].second))
                    }
                    all.size > 1 -> {
                        val box = BoundingBox.fromGeoPoints(all.map { GeoPoint(it.first, it.second) })
                        view.post { view.zoomToBoundingBox(box.increaseByScale(1.3f), false, 64) }
                    }
                    fallbackCenter != null -> {
                        view.controller.setZoom(fallbackZoom)
                        view.controller.setCenter(GeoPoint(fallbackCenter.first, fallbackCenter.second))
                    }
                }
            }
            view.invalidate()
        },
    )
}
