package ua.helpradar.app.presentation.map

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.DashPathEffect
import android.graphics.Paint
import android.graphics.Path
import android.graphics.drawable.BitmapDrawable
import android.location.Geocoder
import android.location.Location
import android.location.LocationManager
import android.provider.Settings
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.ChevronLeft
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material.icons.filled.Navigation
import androidx.compose.material.icons.filled.OpenInNew
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.viewmodel.compose.viewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.osmdroid.config.Configuration
import org.osmdroid.events.DelayedMapListener
import org.osmdroid.events.MapListener
import org.osmdroid.events.ScrollEvent
import org.osmdroid.events.ZoomEvent
import org.osmdroid.tileprovider.tilesource.TileSourceFactory
import org.osmdroid.util.BoundingBox
import org.osmdroid.util.GeoPoint
import org.osmdroid.views.CustomZoomButtonsController
import org.osmdroid.views.MapView
import org.osmdroid.views.overlay.Marker
import org.osmdroid.views.overlay.Polygon
import org.osmdroid.views.overlay.Polyline
import org.osmdroid.views.overlay.mylocation.GpsMyLocationProvider
import org.osmdroid.views.overlay.mylocation.MyLocationNewOverlay
import ua.helpradar.app.R
import ua.helpradar.app.presentation.feed.AnnouncementItem
import ua.helpradar.app.presentation.feed.AnnouncementType
import ua.helpradar.app.presentation.feed.FeedViewModel
import ua.helpradar.app.ui.theme.*
import ua.helpradar.app.util.CategoryLocalization
import ua.helpradar.app.util.LocaleManager
import ua.helpradar.app.util.MapNavigationUtils
import ua.helpradar.app.util.RoutePreviewInfo
import ua.helpradar.app.util.UiText
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.ln
import kotlin.math.pow
import kotlin.math.tan

private data class AnnouncementCluster(
    val center: GeoPoint,
    val items: List<AnnouncementItem>
)

private object MapCameraMemory {
    var lastCameraCenter: GeoPoint? = null
    var lastZoom: Double? = null
    var lastSearchCenter: GeoPoint? = null
    var lastRadiusKm: Int? = 10
}

private val DEFAULT_UKRAINE_CENTER = GeoPoint(49.9935, 36.2304)

private fun isLocationEnabled(context: Context): Boolean {
    val locationManager = context.getSystemService(Context.LOCATION_SERVICE) as? LocationManager
        ?: return false
    return try {
        locationManager.isProviderEnabled(LocationManager.GPS_PROVIDER) ||
                locationManager.isProviderEnabled(LocationManager.NETWORK_PROVIDER)
    } catch (_: Exception) {
        false
    }
}

private fun hasLocationPermission(context: Context): Boolean {
    val hasFine = ContextCompat.checkSelfPermission(
        context,
        Manifest.permission.ACCESS_FINE_LOCATION
    ) == PackageManager.PERMISSION_GRANTED
    val hasCoarse = ContextCompat.checkSelfPermission(
        context,
        Manifest.permission.ACCESS_COARSE_LOCATION
    ) == PackageManager.PERMISSION_GRANTED
    return hasFine || hasCoarse
}

private fun zoomForRadiusKm(radiusKm: Int?): Double {
    return when (radiusKm) {
        1 -> 14.5
        3 -> 13.0
        5 -> 12.2
        10 -> 11.2
        25 -> 10.0
        50 -> 9.0
        null -> 6.2
        else -> 11.2
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MapScreen(
    onNavigateBack: () -> Unit,
    onAnnouncementClick: (Int) -> Unit = {},
    feedViewModel: FeedViewModel = viewModel()
) {
    val state by feedViewModel.uiState.collectAsState()
    val context = LocalContext.current
    val resources = LocalResources.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val coroutineScope = rememberCoroutineScope()

    var mapViewRef by remember { mutableStateOf<MapView?>(null) }
    var userLocationOverlay by remember { mutableStateOf<MyLocationNewOverlay?>(null) }
    var liveUserLocation by remember { mutableStateOf<GeoPoint?>(null) }

    var selectedCluster by remember { mutableStateOf<List<AnnouncementItem>>(emptyList()) }
    var selectedClusterIndex by remember { mutableIntStateOf(0) }
    var isCardCollapsed by remember { mutableStateOf(false) }

    var activeRoute by remember { mutableStateOf<RoutePreviewInfo?>(null) }
    var isBuildingRoute by remember { mutableStateOf(false) }

    var searchCenterPoint by remember { mutableStateOf<GeoPoint?>(MapCameraMemory.lastSearchCenter) }
    var currentZoom by remember {
        mutableDoubleStateOf(MapCameraMemory.lastZoom ?: zoomForRadiusKm(MapCameraMemory.lastRadiusKm))
    }

    val availableRadii = listOf(null, 1, 3, 5, 10, 25, 50)
    var selectedRadiusKm by remember { mutableStateOf<Int?>(MapCameraMemory.lastRadiusKm) }
    var searchQuery by remember { mutableStateOf("") }
    var isSearching by remember { mutableStateOf(false) }

    var locationErrorBanner by remember { mutableStateOf<UiText?>(null) }
    var isPermissionDenied by remember { mutableStateOf(false) }

    val blueArrowBitmap = remember { createBlueArrowBitmap() }
    val blueDotBitmap = remember { createBlueDotBitmap() }

    fun refreshLocationStatus() {
        val permGranted = hasLocationPermission(context)
        val gpsOn = isLocationEnabled(context)
        isPermissionDenied = !permGranted
        locationErrorBanner = when {
            !permGranted -> UiText.StringResource(R.string.map_error_permission_denied)
            !gpsOn -> UiText.StringResource(R.string.map_error_gps_off)
            else -> null
        }
    }

    fun fitCameraToRoute(points: List<GeoPoint>) {
        val mv = mapViewRef ?: return
        if (points.size < 2) return
        try {
            val box = BoundingBox.fromGeoPoints(points)
            mv.zoomToBoundingBox(box, true, 140)
        } catch (_: Exception) {
        }
    }

    LaunchedEffect(Unit) {
        Configuration.getInstance().load(context, context.getSharedPreferences("osmdroid", Context.MODE_PRIVATE))
        Configuration.getInstance().userAgentValue = context.packageName
        refreshLocationStatus()
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                refreshLocationStatus()
                if (hasLocationPermission(context) && isLocationEnabled(context)) {
                    userLocationOverlay?.enableMyLocation()
                    userLocationOverlay?.myLocation?.let { liveUserLocation = it }
                }
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { permissions ->
        val granted = permissions[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
                permissions[Manifest.permission.ACCESS_COARSE_LOCATION] == true
        refreshLocationStatus()
        if (granted && isLocationEnabled(context)) {
            userLocationOverlay?.enableMyLocation()
            userLocationOverlay?.runOnFirstFix {
                val loc = userLocationOverlay?.myLocation
                if (loc != null) {
                    val hadSavedCamera = MapCameraMemory.lastCameraCenter != null
                    coroutineScope.launch(Dispatchers.Main) {
                        liveUserLocation = loc
                        if (searchCenterPoint == null) {
                            searchCenterPoint = loc
                            MapCameraMemory.lastSearchCenter = loc
                        }
                        if (!hadSavedCamera) {
                            val targetZoom = zoomForRadiusKm(selectedRadiusKm)
                            MapCameraMemory.lastCameraCenter = loc
                            MapCameraMemory.lastZoom = targetZoom
                            currentZoom = targetZoom
                            mapViewRef?.controller?.animateTo(loc, targetZoom, 900L)
                        }
                    }
                }
            }
        } else if (searchCenterPoint == null && MapCameraMemory.lastCameraCenter == null) {
            searchCenterPoint = DEFAULT_UKRAINE_CENTER
            mapViewRef?.controller?.setCenter(DEFAULT_UKRAINE_CENTER)
        }
    }

    LaunchedEffect(Unit) {
        if (!hasLocationPermission(context)) {
            permissionLauncher.launch(
                arrayOf(
                    Manifest.permission.ACCESS_FINE_LOCATION,
                    Manifest.permission.ACCESS_COARSE_LOCATION
                )
            )
        } else if (!isLocationEnabled(context) && searchCenterPoint == null && MapCameraMemory.lastCameraCenter == null) {
            searchCenterPoint = DEFAULT_UKRAINE_CENTER
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            mapViewRef?.let { mv ->
                val center = mv.mapCenter
                MapCameraMemory.lastCameraCenter = GeoPoint(center.latitude, center.longitude)
                MapCameraMemory.lastZoom = mv.zoomLevelDouble
            }
            MapCameraMemory.lastSearchCenter = searchCenterPoint
            MapCameraMemory.lastRadiusKm = selectedRadiusKm
            userLocationOverlay?.disableMyLocation()
            userLocationOverlay?.disableFollowLocation()
            mapViewRef?.onPause()
            mapViewRef?.onDetach()
        }
    }

    val selectedItem = if (selectedCluster.isNotEmpty()) {
        selectedCluster[selectedClusterIndex.coerceIn(0, selectedCluster.lastIndex)]
    } else null

    val effectiveUserPoint = liveUserLocation ?: userLocationOverlay?.myLocation
    val routeStartPoint = effectiveUserPoint ?: searchCenterPoint
    val isLiveGpsStart = effectiveUserPoint != null

    val quickPreview = remember(
        selectedItem?.id,
        selectedItem?.latitude,
        selectedItem?.longitude,
        routeStartPoint?.latitude,
        routeStartPoint?.longitude,
        isLiveGpsStart
    ) {
        val target = selectedItem
        val start = routeStartPoint
        if (target == null || start == null) null
        else MapNavigationUtils.buildStraightLinePreview(
            startLat = start.latitude,
            startLng = start.longitude,
            destLat = target.latitude,
            destLng = target.longitude,
            isFromLiveGps = isLiveGpsStart
        )
    }

    fun buildRouteForSelected() {
        val target = selectedItem ?: return
        val start = routeStartPoint
        val destLat = target.latitude
        val destLng = target.longitude
        if (start == null || destLat == null || destLng == null || (destLat == 0.0 && destLng == 0.0)) {
            Toast.makeText(
                context,
                resources.getString(R.string.map_enable_gps_or_search_toast),
                Toast.LENGTH_SHORT
            ).show()
            return
        }
        coroutineScope.launch {
            isBuildingRoute = true
            val roadRoute = MapNavigationUtils.fetchRoadRoute(
                startLat = start.latitude,
                startLng = start.longitude,
                destLat = destLat,
                destLng = destLng,
                isFromLiveGps = isLiveGpsStart
            )
            activeRoute = roadRoute
            isBuildingRoute = false
            if (roadRoute != null && roadRoute.pathPoints.size >= 2) {
                fitCameraToRoute(roadRoute.pathPoints)
            }
        }
    }

    fun searchCity(cityName: String) {
        if (cityName.isBlank()) return
        isSearching = true
        coroutineScope.launch {
            val point = withContext(Dispatchers.IO) {
                try {
                    val geocoder = Geocoder(context, LocaleManager.currentLocale())
                    @Suppress("DEPRECATION")
                    val results = geocoder.getFromLocationName(cityName, 1)
                    if (!results.isNullOrEmpty()) {
                        GeoPoint(results[0].latitude, results[0].longitude)
                    } else null
                } catch (_: Exception) {
                    null
                }
            }
            isSearching = false
            if (point != null) {
                searchCenterPoint = point
                MapCameraMemory.lastSearchCenter = point
                val targetZoom = zoomForRadiusKm(selectedRadiusKm)
                currentZoom = targetZoom
                MapCameraMemory.lastCameraCenter = point
                MapCameraMemory.lastZoom = targetZoom
                mapViewRef?.controller?.animateTo(point, targetZoom, 900L)
            } else {
                Toast.makeText(
                    context,
                    resources.getString(R.string.map_city_not_found_toast, cityName),
                    Toast.LENGTH_SHORT
                ).show()
            }
        }
    }

    val filteredAnnouncements = remember(state.announcements, searchCenterPoint, selectedRadiusKm) {
        val center = searchCenterPoint
        val radius = selectedRadiusKm
        if (center == null || radius == null) {
            state.announcements
        } else {
            state.announcements.filter { item ->
                val lat = item.latitude
                val lon = item.longitude
                if (lat != null && lon != null && lat != 0.0 && lon != 0.0) {
                    val distanceMeters = FloatArray(1)
                    Location.distanceBetween(center.latitude, center.longitude, lat, lon, distanceMeters)
                    distanceMeters[0] <= radius * 1000
                } else false
            }
        }
    }

    val clusters = remember(filteredAnnouncements, currentZoom) {
        clusterAnnouncements(filteredAnnouncements, currentZoom)
    }

    Scaffold(
        containerColor = DesertSand,
        topBar = {
            Surface(color = DesertSand, shadowElevation = 0.dp) {
                Column {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .statusBarsPadding()
                            .padding(horizontal = 16.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(onClick = onNavigateBack) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = stringResource(R.string.common_back),
                                tint = CharcoalDark
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = stringResource(R.string.map_title),
                            fontFamily = KharkivTone,
                            fontSize = 18.sp,
                            color = CharcoalDark
                        )
                    }
                    HorizontalDivider(color = BorderSand.copy(alpha = 0.6f), thickness = 1.dp)
                }
            }
        }
    ) { padding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            AndroidView(
                factory = { ctx ->
                    MapView(ctx).apply {
                        setTileSource(TileSourceFactory.MAPNIK)
                        setMultiTouchControls(true)
                        zoomController.setVisibility(CustomZoomButtonsController.Visibility.NEVER)
                        val initialZoom = MapCameraMemory.lastZoom ?: zoomForRadiusKm(selectedRadiusKm)
                        val initialCenter = MapCameraMemory.lastCameraCenter
                            ?: searchCenterPoint
                            ?: DEFAULT_UKRAINE_CENTER
                        controller.setZoom(initialZoom)
                        controller.setCenter(initialCenter)
                        addMapListener(
                            DelayedMapListener(
                                object : MapListener {
                                    override fun onScroll(event: ScrollEvent?): Boolean {
                                        val c = mapCenter
                                        MapCameraMemory.lastCameraCenter = GeoPoint(c.latitude, c.longitude)
                                        return false
                                    }

                                    override fun onZoom(event: ZoomEvent?): Boolean {
                                        val z = event?.zoomLevel ?: zoomLevelDouble
                                        MapCameraMemory.lastZoom = z
                                        if (abs(z - currentZoom) >= 0.3) {
                                            currentZoom = z
                                        }
                                        return false
                                    }
                                },
                                120L
                            )
                        )
                        val myLoc = MyLocationNewOverlay(GpsMyLocationProvider(ctx), this).apply {
                            if (hasLocationPermission(ctx) && isLocationEnabled(ctx)) {
                                enableMyLocation()
                            }
                            setDirectionIcon(blueArrowBitmap)
                            setDirectionAnchor(0.5f, 0.5f)
                            setPersonIcon(blueDotBitmap)
                            setPersonAnchor(0.5f, 0.5f)
                            runOnFirstFix {
                                val loc = myLocation
                                if (loc != null) {
                                    val hadSavedCamera = MapCameraMemory.lastCameraCenter != null
                                    coroutineScope.launch(Dispatchers.Main) {
                                        liveUserLocation = loc
                                        if (searchCenterPoint == null) {
                                            searchCenterPoint = loc
                                            MapCameraMemory.lastSearchCenter = loc
                                        }
                                        if (!hadSavedCamera) {
                                            val targetZoom = zoomForRadiusKm(selectedRadiusKm)
                                            MapCameraMemory.lastCameraCenter = loc
                                            MapCameraMemory.lastZoom = targetZoom
                                            currentZoom = targetZoom
                                            controller.animateTo(loc, targetZoom, 900L)
                                        }
                                    }
                                }
                            }
                        }
                        overlays.add(myLoc)
                        userLocationOverlay = myLoc
                        mapViewRef = this
                    }
                },
                update = { mapView ->
                    mapViewRef = mapView
                    val myLocOverlay = userLocationOverlay
                    mapView.overlays.clear()
                    if (myLocOverlay != null) {
                        myLocOverlay.myLocation?.let { liveUserLocation = it }
                        mapView.overlays.add(myLocOverlay)
                    }

                    val center = searchCenterPoint
                    val radius = selectedRadiusKm
                    if (center != null && radius != null) {
                        val circlePoints = Polygon.pointsAsCircle(center, (radius * 1000).toDouble())
                        val circleOverlay = Polygon(mapView).apply {
                            points = circlePoints
                            fillPaint.color = 0x221B5E20.toInt()
                            outlinePaint.color = 0x882E7D32.toInt()
                            outlinePaint.strokeWidth = 3f
                        }
                        mapView.overlays.add(circleOverlay)
                    }

                    val route = activeRoute
                    if (route != null && route.pathPoints.size >= 2) {
                        val routePolyline = Polyline(mapView).apply {
                            setPoints(route.pathPoints)
                            outlinePaint.color = if (route.isRoadRoute) {
                                android.graphics.Color.parseColor("#1976D2")
                            } else {
                                android.graphics.Color.parseColor("#E65100")
                            }
                            outlinePaint.strokeWidth = 11f
                            outlinePaint.strokeCap = Paint.Cap.ROUND
                            outlinePaint.strokeJoin = Paint.Join.ROUND
                            if (!route.isRoadRoute) {
                                outlinePaint.pathEffect = DashPathEffect(floatArrayOf(20f, 14f), 0f)
                            }
                        }
                        mapView.overlays.add(routePolyline)
                    }

                    clusters.forEach { cluster ->
                        val marker = Marker(mapView).apply {
                            position = cluster.center
                            if (cluster.items.size > 1) {
                                title = resources.getString(R.string.map_cluster_title, cluster.items.size)
                                icon = BitmapDrawable(
                                    mapView.context.resources,
                                    createClusterBitmap(cluster.items.size)
                                )
                                setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_CENTER)
                            } else {
                                val single = cluster.items.first()
                                title = single.title
                                snippet = single.description
                                setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_BOTTOM)
                            }
                            setOnMarkerClickListener { _, _ ->
                                selectedCluster = cluster.items
                                selectedClusterIndex = 0
                                isCardCollapsed = false
                                activeRoute = null
                                MapCameraMemory.lastCameraCenter = position
                                MapCameraMemory.lastZoom = mapView.zoomLevelDouble
                                mapView.controller.animateTo(position)
                                true
                            }
                        }
                        mapView.overlays.add(marker)
                    }
                    mapView.invalidate()
                },
                modifier = Modifier.fillMaxSize()
            )

            // Верхній блок: Пошук міста + pill-чипси радіуса + статус
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.TopCenter)
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = Color.White.copy(alpha = 0.96f),
                    border = BorderStroke(1.dp, BorderSand),
                    shadowElevation = 3.dp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 8.dp, vertical = 2.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Default.Search,
                            contentDescription = null,
                            tint = DeepSage,
                            modifier = Modifier.padding(start = 6.dp)
                        )
                        OutlinedTextField(
                            value = searchQuery,
                            onValueChange = { searchQuery = it },
                            textStyle = TextStyle(fontFamily = Montserrat, fontSize = 13.sp, color = CharcoalDark),
                            placeholder = {
                                Text(
                                    text = stringResource(R.string.map_search_placeholder),
                                    fontFamily = Montserrat,
                                    fontSize = 13.sp,
                                    color = PlaceholderSage
                                )
                            },
                            singleLine = true,
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = Color.Transparent,
                                unfocusedBorderColor = Color.Transparent
                            ),
                            modifier = Modifier.weight(1f)
                        )
                        if (isSearching) {
                            CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp, color = OliveGreen)
                        } else if (searchQuery.isNotEmpty()) {
                            IconButton(onClick = { searchCity(searchQuery) }) {
                                Icon(Icons.Default.LocationOn, contentDescription = stringResource(R.string.common_find), tint = RadarOrange)
                            }
                        }
                    }
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    availableRadii.forEach { radius ->
                        val isSelected = selectedRadiusKm == radius
                        Surface(
                            shape = CircleShape,
                            color = if (isSelected) OliveGreen else Color.White.copy(alpha = 0.95f),
                            border = BorderStroke(1.dp, OliveGreen),
                            shadowElevation = 1.dp,
                            modifier = Modifier
                                .height(32.dp)
                                .clip(CircleShape)
                                .clickable {
                                    selectedRadiusKm = radius
                                    MapCameraMemory.lastRadiusKm = radius
                                    val targetZoom = zoomForRadiusKm(radius)
                                    currentZoom = targetZoom
                                    MapCameraMemory.lastZoom = targetZoom
                                    val focusCenter = searchCenterPoint
                                        ?: mapViewRef?.mapCenter?.let { GeoPoint(it.latitude, it.longitude) }
                                    if (focusCenter != null) {
                                        MapCameraMemory.lastCameraCenter = focusCenter
                                        mapViewRef?.controller?.animateTo(focusCenter, targetZoom, 650L)
                                    } else {
                                        mapViewRef?.controller?.setZoom(targetZoom)
                                    }
                                }
                        ) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier.padding(horizontal = 14.dp)
                            ) {
                                Text(
                                    text = if (radius == null) stringResource(R.string.map_all_map)
                                    else stringResource(R.string.filter_radius_km, radius),
                                    fontFamily = Montserrat,
                                    fontSize = 12.sp,
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                    color = if (isSelected) Color.White else CharcoalDark
                                )
                            }
                        }
                    }
                }

                locationErrorBanner?.let { errorText ->
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.errorContainer,
                        shadowElevation = 3.dp,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.WarningAmber,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.error,
                                modifier = Modifier.size(20.dp)
                            )
                            Text(
                                text = errorText.asString(),
                                fontFamily = Montserrat,
                                fontSize = 12.sp,
                                color = MaterialTheme.colorScheme.onErrorContainer,
                                modifier = Modifier.weight(1f)
                            )
                            TextButton(
                                onClick = {
                                    if (isPermissionDenied) {
                                        permissionLauncher.launch(
                                            arrayOf(
                                                Manifest.permission.ACCESS_FINE_LOCATION,
                                                Manifest.permission.ACCESS_COARSE_LOCATION
                                            )
                                        )
                                    } else {
                                        context.startActivity(Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS))
                                    }
                                },
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
                            ) {
                                Text(
                                    text = stringResource(R.string.map_enable_action),
                                    fontFamily = Montserrat,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 12.sp,
                                    color = MaterialTheme.colorScheme.error
                                )
                            }
                        }
                    }
                }

                Surface(
                    shape = CircleShape,
                    color = CharcoalDark.copy(alpha = 0.82f),
                    modifier = Modifier.align(Alignment.Start)
                ) {
                    val activeRadius = selectedRadiusKm
                    Text(
                        text = if (activeRadius != null)
                            stringResource(R.string.map_found_in_radius, filteredAnnouncements.size, activeRadius)
                        else
                            stringResource(R.string.map_total_announcements, filteredAnnouncements.size),
                        fontFamily = Montserrat,
                        color = Color.White,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Medium,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp)
                    )
                }
            }

            val hasPopup = selectedCluster.isNotEmpty()
            val targetBottomControlsPadding = when {
                !hasPopup -> 24.dp
                isCardCollapsed && selectedCluster.size > 1 -> 154.dp
                isCardCollapsed -> 114.dp
                selectedCluster.size > 1 -> 310.dp
                else -> 270.dp
            }
            val bottomControlsPadding by animateDpAsState(
                targetValue = targetBottomControlsPadding,
                label = "bottomControlsPadding"
            )

            // Круглі кнопки масштабування (− / +)
            Row(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = bottomControlsPadding),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    shape = CircleShape,
                    color = Color.White,
                    border = BorderStroke(1.dp, OliveGreen.copy(alpha = 0.87f)),
                    shadowElevation = 4.dp,
                    modifier = Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .clickable { mapViewRef?.controller?.zoomOut() }
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(
                            text = "−",
                            fontFamily = Montserrat,
                            fontWeight = FontWeight.Bold,
                            fontSize = 20.sp,
                            color = CharcoalDark
                        )
                    }
                }

                Surface(
                    shape = CircleShape,
                    color = Color.White,
                    border = BorderStroke(1.dp, OliveGreen.copy(alpha = 0.87f)),
                    shadowElevation = 4.dp,
                    modifier = Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .clickable { mapViewRef?.controller?.zoomIn() }
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(
                            text = "+",
                            fontFamily = Montserrat,
                            fontWeight = FontWeight.Bold,
                            fontSize = 20.sp,
                            color = CharcoalDark
                        )
                    }
                }
            }

            // Кругла кнопка центрування на GPS праворуч
            Surface(
                shape = CircleShape,
                color = Color.White,
                border = BorderStroke(1.dp, OliveGreen.copy(alpha = 0.87f)),
                shadowElevation = 4.dp,
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(end = 16.dp, bottom = bottomControlsPadding)
                    .size(44.dp)
                    .clip(CircleShape)
                    .clickable {
                        refreshLocationStatus()
                        if (!hasLocationPermission(context)) {
                            permissionLauncher.launch(
                                arrayOf(
                                    Manifest.permission.ACCESS_FINE_LOCATION,
                                    Manifest.permission.ACCESS_COARSE_LOCATION
                                )
                            )
                            return@clickable
                        }
                        if (!isLocationEnabled(context)) {
                            Toast.makeText(
                                context,
                                resources.getString(R.string.map_enable_gps_toast),
                                Toast.LENGTH_LONG
                            ).show()
                            return@clickable
                        }
                        val myLoc = userLocationOverlay?.myLocation
                        if (myLoc != null) {
                            liveUserLocation = myLoc
                            searchCenterPoint = myLoc
                            MapCameraMemory.lastSearchCenter = myLoc
                            val targetZoom = zoomForRadiusKm(selectedRadiusKm ?: 5)
                            currentZoom = targetZoom
                            MapCameraMemory.lastCameraCenter = myLoc
                            MapCameraMemory.lastZoom = targetZoom
                            mapViewRef?.controller?.animateTo(myLoc, targetZoom, 800L)
                        } else {
                            Toast.makeText(context, resources.getString(R.string.map_locating_gps_toast), Toast.LENGTH_SHORT).show()
                            userLocationOverlay?.enableMyLocation()
                        }
                    }
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Default.MyLocation,
                        contentDescription = stringResource(R.string.map_my_location_cd),
                        tint = OliveGreen,
                        modifier = Modifier.size(22.dp)
                    )
                }
            }

            // Спливаюча картка вибраного оголошення (з можливістю згортання)
            AnimatedVisibility(
                visible = selectedCluster.isNotEmpty(),
                enter = slideInVertically { it },
                exit = slideOutVertically { it },
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(16.dp)
            ) {
                if (selectedItem != null) {
                    val safeIndex = selectedClusterIndex.coerceIn(0, selectedCluster.lastIndex)
                    MapAnnouncementPopupCard(
                        item = selectedItem,
                        currentIndex = safeIndex,
                        totalCount = selectedCluster.size,
                        isCollapsed = isCardCollapsed,
                        routePreview = activeRoute ?: quickPreview,
                        hasBuiltRoute = activeRoute != null,
                        isBuildingRoute = isBuildingRoute,
                        onToggleCollapse = { isCardCollapsed = !isCardCollapsed },
                        onPrevious = {
                            selectedClusterIndex = if (safeIndex - 1 < 0) selectedCluster.lastIndex else safeIndex - 1
                            activeRoute = null
                        },
                        onNext = {
                            selectedClusterIndex = (safeIndex + 1) % selectedCluster.size
                            activeRoute = null
                        },
                        onClose = {
                            selectedCluster = emptyList()
                            selectedClusterIndex = 0
                            isCardCollapsed = false
                            activeRoute = null
                        },
                        onToggleRouteClick = {
                            if (activeRoute != null) {
                                activeRoute = null
                            } else {
                                buildRouteForSelected()
                            }
                        },
                        onOpenNavigatorClick = {
                            val lat = selectedItem.latitude
                            val lng = selectedItem.longitude
                            if (lat != null && lng != null && (lat != 0.0 || lng != 0.0)) {
                                MapNavigationUtils.openExternalNavigation(
                                    context = context,
                                    destLat = lat,
                                    destLng = lng,
                                    label = selectedItem.title
                                )
                            } else {
                                Toast.makeText(
                                    context,
                                    resources.getString(R.string.map_coords_unavailable_toast),
                                    Toast.LENGTH_SHORT
                                ).show()
                            }
                        },
                        onDetailsClick = {
                            mapViewRef?.let { mv ->
                                val c = mv.mapCenter
                                MapCameraMemory.lastCameraCenter = GeoPoint(c.latitude, c.longitude)
                                MapCameraMemory.lastZoom = mv.zoomLevelDouble
                            }
                            MapCameraMemory.lastSearchCenter = searchCenterPoint
                            MapCameraMemory.lastRadiusKm = selectedRadiusKm
                            onAnnouncementClick(selectedItem.id)
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun MapAnnouncementPopupCard(
    item: AnnouncementItem,
    currentIndex: Int,
    totalCount: Int,
    isCollapsed: Boolean,
    routePreview: RoutePreviewInfo?,
    hasBuiltRoute: Boolean,
    isBuildingRoute: Boolean,
    onToggleCollapse: () -> Unit,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
    onClose: () -> Unit,
    onToggleRouteClick: () -> Unit,
    onOpenNavigatorClick: () -> Unit,
    onDetailsClick: () -> Unit
) {
    val isOffer = item.type == AnnouncementType.OFFER
    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White),
        elevation = CardDefaults.cardElevation(defaultElevation = 8.dp),
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, BorderSand, RoundedCornerShape(18.dp))
            .animateContentSize()
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (totalCount > 1) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(DesertSand, CircleShape)
                        .padding(horizontal = 6.dp, vertical = 2.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = onPrevious,
                        modifier = Modifier.size(32.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.ChevronLeft,
                            contentDescription = stringResource(R.string.map_prev_announcement_cd),
                            tint = CharcoalDark
                        )
                    }
                    Text(
                        text = stringResource(R.string.map_cluster_counter, currentIndex + 1, totalCount),
                        fontFamily = Montserrat,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = CharcoalDark
                    )
                    IconButton(
                        onClick = onNext,
                        modifier = Modifier.size(32.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.ChevronRight,
                            contentDescription = stringResource(R.string.map_next_announcement_cd),
                            tint = CharcoalDark
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    Surface(
                        shape = CircleShape,
                        color = OliveGreen
                    ) {
                        Text(
                            text = stringResource(if (isOffer) R.string.type_offer_short else R.string.type_request_short),
                            fontFamily = Montserrat,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color.White,
                            maxLines = 1,
                            softWrap = false,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
                        )
                    }
                    Surface(
                        shape = CircleShape,
                        color = DeepSage
                    ) {
                        Text(
                            text = CategoryLocalization.localize(item.categoryName),
                            fontFamily = Montserrat,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Medium,
                            color = Color.White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
                        )
                    }
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    IconButton(
                        onClick = onToggleCollapse,
                        modifier = Modifier.size(28.dp)
                    ) {
                        Icon(
                            imageVector = if (isCollapsed) Icons.Default.KeyboardArrowUp else Icons.Default.KeyboardArrowDown,
                            contentDescription = null,
                            tint = CharcoalDark
                        )
                    }
                    IconButton(
                        onClick = onClose,
                        modifier = Modifier.size(28.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = stringResource(R.string.common_close),
                            tint = CharcoalDark
                        )
                    }
                }
            }

            Text(
                text = item.title,
                fontFamily = KharkivTone,
                fontSize = 16.sp,
                color = CharcoalDark,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = if (isCollapsed) {
                    Modifier.clickable { onToggleCollapse() }
                } else {
                    Modifier
                }
            )

            if (!isCollapsed) {
                Text(
                    text = item.description,
                    fontFamily = Montserrat,
                    fontSize = 13.sp,
                    color = CharcoalDark.copy(alpha = 0.75f),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )

                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = SelectedRoleBg.copy(alpha = 0.85f),
                    border = BorderStroke(1.dp, BorderSand),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Navigation,
                            contentDescription = null,
                            tint = Color(0xFF1976D2),
                            modifier = Modifier.size(18.dp)
                        )
                        if (routePreview != null) {
                            Column(modifier = Modifier.weight(1f)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Text(
                                        text = "${routePreview.distanceText.asString()} • ${routePreview.estimatedDurationText.asString()}",
                                        fontFamily = Montserrat,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 12.sp,
                                        color = CharcoalDark
                                    )
                                    if (isBuildingRoute) {
                                        CircularProgressIndicator(
                                            modifier = Modifier.size(12.dp),
                                            strokeWidth = 1.5.dp,
                                            color = OliveGreen
                                        )
                                    }
                                }
                                val routeModePrefix = stringResource(
                                    when {
                                        hasBuiltRoute && routePreview.isRoadRoute -> R.string.map_route_road
                                        hasBuiltRoute -> R.string.map_route_straight_built
                                        else -> R.string.map_route_straight_distance
                                    }
                                )
                                val routeOriginSuffix = stringResource(
                                    if (routePreview.isFromLiveGps) R.string.map_route_from_gps
                                    else R.string.map_route_from_search
                                )
                                Text(
                                    text = "$routeModePrefix$routeOriginSuffix",
                                    fontFamily = Montserrat,
                                    fontSize = 11.sp,
                                    color = DeepSage,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        } else {
                            Text(
                                text = stringResource(R.string.map_route_enable_hint),
                                fontFamily = Montserrat,
                                fontSize = 11.sp,
                                color = DeepSage,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(
                        imageVector = Icons.Default.LocationOn,
                        contentDescription = null,
                        tint = if (isOffer) OliveGreen else RadarOrange,
                        modifier = Modifier.size(14.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    val authorDisplay = item.authorName.ifBlank { stringResource(R.string.common_user) }
                    Text(
                        text = stringResource(R.string.map_author_approx_area, authorDisplay),
                        fontFamily = Montserrat,
                        fontSize = 11.sp,
                        color = CharcoalDark.copy(alpha = 0.85f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    val routeColor = if (hasBuiltRoute) MaterialTheme.colorScheme.error else Color(0xFF1976D2)
                    OutlinedButton(
                        onClick = onToggleRouteClick,
                        enabled = !isBuildingRoute,
                        border = BorderStroke(1.dp, routeColor),
                        shape = CircleShape,
                        contentPadding = PaddingValues(horizontal = 4.dp, vertical = 0.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(40.dp)
                    ) {
                        Icon(
                            imageVector = if (hasBuiltRoute) Icons.Default.Close else Icons.Default.Navigation,
                            contentDescription = null,
                            tint = routeColor,
                            modifier = Modifier.size(13.dp)
                        )
                        Spacer(modifier = Modifier.width(3.dp))
                        Text(
                            text = stringResource(if (hasBuiltRoute) R.string.map_route_reset else R.string.common_route),
                            fontFamily = Montserrat,
                            fontWeight = FontWeight.Bold,
                            fontSize = 11.sp,
                            color = routeColor,
                            maxLines = 1,
                            softWrap = false
                        )
                    }

                    OutlinedButton(
                        onClick = onOpenNavigatorClick,
                        border = BorderStroke(1.dp, OliveGreen),
                        shape = CircleShape,
                        contentPadding = PaddingValues(horizontal = 4.dp, vertical = 0.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(40.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.OpenInNew,
                            contentDescription = null,
                            tint = OliveGreen,
                            modifier = Modifier.size(13.dp)
                        )
                        Spacer(modifier = Modifier.width(3.dp))
                        Text(
                            text = stringResource(R.string.map_navigator),
                            fontFamily = Montserrat,
                            fontWeight = FontWeight.Bold,
                            fontSize = 10.5.sp,
                            color = OliveGreen,
                            maxLines = 1,
                            softWrap = false
                        )
                    }

                    Button(
                        onClick = onDetailsClick,
                        colors = ButtonDefaults.buttonColors(containerColor = OliveGreen),
                        shape = CircleShape,
                        contentPadding = PaddingValues(horizontal = 4.dp, vertical = 0.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(40.dp)
                    ) {
                        Text(
                            text = stringResource(R.string.common_details),
                            fontFamily = Montserrat,
                            fontWeight = FontWeight.Bold,
                            fontSize = 10.5.sp,
                            color = Color.White,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }
            }
        }
    }
}

private fun geoToPixel(lat: Double, lon: Double, zoom: Double): Pair<Double, Double> {
    val scale = 256.0 * 2.0.pow(zoom)
    val x = (lon + 180.0) / 360.0 * scale
    val clampedLat = lat.coerceIn(-85.0511, 85.0511)
    val latRad = Math.toRadians(clampedLat)
    val y = (1.0 - ln(tan(latRad) + 1.0 / cos(latRad)) / Math.PI) / 2.0 * scale
    return Pair(x, y)
}

private fun clusterAnnouncements(
    items: List<AnnouncementItem>,
    zoom: Double,
    thresholdPx: Double = 110.0
): List<AnnouncementCluster> {
    val validItems = items.filter {
        it.latitude != null && it.longitude != null && it.latitude != 0.0 && it.longitude != 0.0
    }
    if (validItems.isEmpty()) return emptyList()
    val projected = validItems.map { item ->
        item to geoToPixel(item.latitude!!, item.longitude!!, zoom)
    }
    val visited = BooleanArray(projected.size)
    val clusters = mutableListOf<AnnouncementCluster>()
    for (i in projected.indices) {
        if (visited[i]) continue
        visited[i] = true
        val (baseItem, basePx) = projected[i]
        val group = mutableListOf(baseItem)
        for (j in i + 1 until projected.size) {
            if (visited[j]) continue
            val (candItem, candPx) = projected[j]
            val dx = basePx.first - candPx.first
            val dy = basePx.second - candPx.second
            if (hypot(dx, dy) <= thresholdPx) {
                visited[j] = true
                group.add(candItem)
            }
        }
        val avgLat = group.map { it.latitude!! }.average()
        val avgLon = group.map { it.longitude!! }.average()
        clusters.add(AnnouncementCluster(GeoPoint(avgLat, avgLon), group))
    }
    return clusters
}

private fun createClusterBitmap(count: Int): Bitmap {
    val size = 84
    val bitmap = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bitmap)
    val outerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = android.graphics.Color.parseColor("#444A5D23")
        style = Paint.Style.FILL
    }
    val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = android.graphics.Color.parseColor("#4A5D23")
        style = Paint.Style.FILL
    }
    val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = android.graphics.Color.WHITE
        style = Paint.Style.STROKE
        strokeWidth = 4f
    }
    val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = android.graphics.Color.WHITE
        textSize = 30f
        textAlign = Paint.Align.CENTER
        isFakeBoldText = true
    }
    val center = size / 2f
    canvas.drawCircle(center, center, center - 2f, outerPaint)
    val innerRadius = center - 10f
    canvas.drawCircle(center, center, innerRadius, fillPaint)
    canvas.drawCircle(center, center, innerRadius, strokePaint)
    val textY = center - (textPaint.descent() + textPaint.ascent()) / 2f
    canvas.drawText(count.toString(), center, textY, textPaint)
    return bitmap
}

private fun createBlueArrowBitmap(): Bitmap {
    val size = 64
    val bitmap = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bitmap)
    val arrowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = android.graphics.Color.parseColor("#1976D2")
        style = Paint.Style.FILL
    }
    val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = android.graphics.Color.WHITE
        style = Paint.Style.STROKE
        strokeWidth = 3f
        strokeJoin = Paint.Join.ROUND
    }
    val path = Path().apply {
        moveTo(size / 2f, 4f)
        lineTo(size - 8f, size - 8f)
        lineTo(size / 2f, size - 18f)
        lineTo(8f, size - 8f)
        close()
    }
    canvas.drawPath(path, arrowPaint)
    canvas.drawPath(path, strokePaint)
    return bitmap
}

private fun createBlueDotBitmap(): Bitmap {
    val size = 48
    val bitmap = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bitmap)
    val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = android.graphics.Color.parseColor("#1976D2")
        style = Paint.Style.FILL
    }
    val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = android.graphics.Color.WHITE
        style = Paint.Style.STROKE
        strokeWidth = 4f
    }
    val center = size / 2f
    val radius = center - 4f
    canvas.drawCircle(center, center, radius, fillPaint)
    canvas.drawCircle(center, center, radius, strokePaint)
    return bitmap
}