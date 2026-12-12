package ua.helpradar.app.util

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.location.Location
import android.net.Uri
import android.widget.Toast
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import org.osmdroid.util.GeoPoint
import ua.helpradar.app.R
import java.net.HttpURLConnection
import java.net.URL
import java.util.Locale
import kotlin.math.roundToInt

data class RoutePreviewInfo(
    val distanceText: UiText,
    val estimatedDurationText: UiText,
    val isFromLiveGps: Boolean,
    val isRoadRoute: Boolean = false,
    val pathPoints: List<GeoPoint> = emptyList()
)

object MapNavigationUtils {

    fun formatDistanceText(meters: Float): UiText = when {
        meters < 1000f -> UiText.StringResource(R.string.distance_meters, meters.roundToInt())
        meters < 10_000f -> UiText.StringResource(R.string.distance_km_decimal, meters / 1000f)
        else -> UiText.StringResource(R.string.distance_km_int, (meters / 1000f).roundToInt())
    }

    fun formatDurationMinutesText(minutes: Int): UiText = when {
        minutes < 60 -> UiText.StringResource(R.string.duration_minutes_approx, minutes)
        else -> {
            val hours = minutes / 60
            val remMin = minutes % 60
            if (remMin == 0) {
                UiText.StringResource(R.string.duration_hours_approx, hours)
            } else {
                UiText.StringResource(R.string.duration_hours_minutes_approx, hours, remMin)
            }
        }
    }

    fun buildStraightLinePreview(
        startLat: Double?,
        startLng: Double?,
        destLat: Double?,
        destLng: Double?,
        isFromLiveGps: Boolean
    ): RoutePreviewInfo? {
        if (startLat == null || startLng == null || destLat == null || destLng == null) return null
        if (destLat == 0.0 && destLng == 0.0) return null

        val results = FloatArray(1)
        Location.distanceBetween(startLat, startLng, destLat, destLng, results)
        val meters = results[0]

        val minutes = if (meters <= 2000f) {
            ((meters / 1000f) / 5f * 60f).roundToInt().coerceAtLeast(1)
        } else {
            ((meters / 1000f) / 35f * 60f).roundToInt().coerceAtLeast(3)
        }

        return RoutePreviewInfo(
            distanceText = formatDistanceText(meters),
            estimatedDurationText = formatDurationMinutesText(minutes),
            isFromLiveGps = isFromLiveGps,
            isRoadRoute = false,
            pathPoints = listOf(GeoPoint(startLat, startLng), GeoPoint(destLat, destLng))
        )
    }

    suspend fun fetchRoadRoute(
        startLat: Double,
        startLng: Double,
        destLat: Double,
        destLng: Double,
        isFromLiveGps: Boolean
    ): RoutePreviewInfo? = withContext(Dispatchers.IO) {
        try {
            val urlString = String.format(
                Locale.US,
                "https://router.project-osrm.org/route/v1/driving/%.6f,%.6f;%.6f,%.6f?overview=full&geometries=geojson",
                startLng,
                startLat,
                destLng,
                destLat
            )
            val connection = (URL(urlString).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 6000
                readTimeout = 6000
                setRequestProperty("User-Agent", "HelpRadar-Android/1.0")
            }

            if (connection.responseCode == HttpURLConnection.HTTP_OK) {
                val responseText = connection.inputStream.bufferedReader().use { it.readText() }
                val json = JSONObject(responseText)
                if (json.optString("code") == "Ok") {
                    val routes = json.optJSONArray("routes")
                    if (routes != null && routes.length() > 0) {
                        val firstRoute = routes.getJSONObject(0)
                        val distanceMeters = firstRoute.optDouble("distance", 0.0).toFloat()
                        val durationSeconds = firstRoute.optDouble("duration", 0.0)
                        val geometry = firstRoute.getJSONObject("geometry")
                        val coords = geometry.getJSONArray("coordinates")

                        val geoPoints = ArrayList<GeoPoint>(coords.length())
                        for (i in 0 until coords.length()) {
                            val pair = coords.getJSONArray(i)
                            val lon = pair.getDouble(0)
                            val lat = pair.getDouble(1)
                            geoPoints.add(GeoPoint(lat, lon))
                        }

                        if (geoPoints.size >= 2) {
                            val minutes = (durationSeconds / 60.0).roundToInt().coerceAtLeast(1)
                            return@withContext RoutePreviewInfo(
                                distanceText = formatDistanceText(distanceMeters),
                                estimatedDurationText = formatDurationMinutesText(minutes),
                                isFromLiveGps = isFromLiveGps,
                                isRoadRoute = true,
                                pathPoints = geoPoints
                            )
                        }
                    }
                }
            }
        } catch (_: Exception) {
        }

        buildStraightLinePreview(startLat, startLng, destLat, destLng, isFromLiveGps)
    }

    fun openExternalNavigation(
        context: Context,
        destLat: Double,
        destLng: Double,
        label: String
    ) {
        val encodedLabel = Uri.encode(label)
        val geoUri = Uri.parse("geo:$destLat,$destLng?q=$destLat,$destLng($encodedLabel)")
        val geoIntent = Intent(Intent.ACTION_VIEW, geoUri)

        try {
            context.startActivity(geoIntent)
        } catch (_: ActivityNotFoundException) {
            val webUri = Uri.parse(
                "https://www.google.com/maps/dir/?api=1&destination=$destLat,$destLng"
            )
            try {
                context.startActivity(Intent(Intent.ACTION_VIEW, webUri))
            } catch (_: ActivityNotFoundException) {
                Toast.makeText(
                    context,
                    context.getString(R.string.error_no_navigation_app),
                    Toast.LENGTH_SHORT
                ).show()
            }
        }
    }
}
