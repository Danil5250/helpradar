package ua.helpradar.app.presentation.request

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.net.Uri
import android.view.MotionEvent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Fullscreen
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.viewmodel.compose.viewModel
import coil.compose.SubcomposeAsyncImage
import coil.compose.rememberAsyncImagePainter
import org.osmdroid.config.Configuration
import org.osmdroid.events.MapEventsReceiver
import org.osmdroid.tileprovider.tilesource.TileSourceFactory
import org.osmdroid.util.GeoPoint
import org.osmdroid.views.MapView
import org.osmdroid.views.overlay.MapEventsOverlay
import org.osmdroid.views.overlay.Marker
import ua.helpradar.app.R
import ua.helpradar.app.ui.theme.*
import ua.helpradar.app.util.CategoryLocalization
import java.util.Locale

private val FormCardBg = Color(0xFFEEECE2)
private val FormFieldBg = Color(0xFFFBFCFA)
private val BannerLightBg = Color(0xFFF2F1EB)
private val VolunteerBannerBg = Color(0xFFDAD8CC)
private val EmergencyRed = Color(0xFFCD0001)
private val SelectedPillBg = Color(0xFFEDF2E2)
private val SelectedPillBorder = Color(0xFFB4CA9C)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CreateRequestScreen(
    onNavigateBack: () -> Unit,
    onRequestCreated: () -> Unit,
    viewModel: CreateRequestViewModel = viewModel()
) {
    val state by viewModel.uiState.collectAsState()
    val context = LocalContext.current
    var isCategoryDropdownExpanded by remember { mutableStateOf(false) }
    var isFullScreenMapOpen by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        Configuration.getInstance().load(context, context.getSharedPreferences("osmdroid", Context.MODE_PRIVATE))
        Configuration.getInstance().userAgentValue = context.packageName
        if (CreateRequestViewModel.itemToEdit != null || state.editingAnnouncementId != null) {
            viewModel.loadCategories(context)
        }
    }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickMultipleVisualMedia(maxItems = 5)
    ) { uris: List<Uri> ->
        if (uris.isNotEmpty()) {
            viewModel.onAddPhotos(context, uris)
        }
    }

    val locationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { permissions ->
        val fineGranted = permissions[Manifest.permission.ACCESS_FINE_LOCATION] == true
        val coarseGranted = permissions[Manifest.permission.ACCESS_COARSE_LOCATION] == true
        if (fineGranted || coarseGranted) {
            viewModel.fetchCurrentLocation(context)
        } else {
            viewModel.onLocationChange(state.location)
        }
    }

    val isVolunteer = state.isVolunteer
    val isEditMode = state.editingAnnouncementId != null

    LaunchedEffect(state.isSuccess) {
        if (state.isSuccess) {
            onRequestCreated()
        }
    }

    if (isFullScreenMapOpen) {
        FullScreenLocationPickerDialog(
            initialLat = state.latitude,
            initialLon = state.longitude,
            resolvedAddress = state.location,
            isLocating = state.isLocating,
            onPointSelected = { lat, lon ->
                viewModel.onMapLocationSelected(context, lat, lon)
            },
            onRequestGps = {
                locationPermissionLauncher.launch(
                    arrayOf(
                        Manifest.permission.ACCESS_FINE_LOCATION,
                        Manifest.permission.ACCESS_COARSE_LOCATION
                    )
                )
            },
            onDismiss = { isFullScreenMapOpen = false }
        )
    }

    Scaffold(
        containerColor = DesertSand,
        topBar = {
            Surface(color = DesertSand, shadowElevation = 0.dp) {
                Column {
                    TopAppBar(
                        title = {
                            Text(
                                text = stringResource(
                                    when {
                                        isEditMode -> R.string.request_edit_title
                                        isVolunteer -> R.string.request_create_offer_title
                                        else -> R.string.request_create_request_title
                                    }
                                ),
                                fontFamily = Montserrat,
                                color = CharcoalDark,
                                fontWeight = FontWeight.Bold,
                                fontSize = 18.sp
                            )
                        },
                        navigationIcon = {
                            IconButton(onClick = onNavigateBack) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                    contentDescription = stringResource(R.string.common_back),
                                    tint = CharcoalDark
                                )
                            }
                        },
                        colors = TopAppBarDefaults.topAppBarColors(containerColor = DesertSand)
                    )
                    HorizontalDivider(color = BorderSand.copy(alpha = 0.6f), thickness = 1.dp)
                }
            }
        }
    ) { paddingValues ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
                .padding(horizontal = 20.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            Spacer(modifier = Modifier.height(4.dp))

            // Заголовок та підзаголовок екрану як у Figma
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                // Підзаголовок-підказка без дублювання заголовка з TopAppBar
                Text(
                    text = stringResource(
                        if (isVolunteer) R.string.request_subtitle_offer else R.string.request_subtitle_request
                    ),
                    fontFamily = Montserrat,
                    fontSize = 15.sp,
                    lineHeight = 21.sp,
                    fontWeight = FontWeight.Medium,
                    color = DeepSage
                )
            }

            if (!isVolunteer) {
                Surface(
                    shape = RoundedCornerShape(11.dp),
                    color = BannerLightBg,
                    border = BorderStroke(1.dp, BorderSand),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(13.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.WarningAmber,
                            contentDescription = null,
                            tint = EmergencyRed,
                            modifier = Modifier.size(22.dp)
                        )
                        Text(
                            text = stringResource(R.string.request_emergency_banner),
                            fontFamily = Montserrat,
                            color = EmergencyRed,
                            fontSize = 12.sp,
                            lineHeight = 17.sp,
                            fontWeight = FontWeight.Medium,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            } else {
                Surface(
                    shape = RoundedCornerShape(11.dp),
                    color = VolunteerBannerBg,
                    border = BorderStroke(1.dp, BorderSand),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(13.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Info,
                            contentDescription = null,
                            tint = OliveGreen,
                            modifier = Modifier.size(22.dp)
                        )
                        Text(
                            text = stringResource(R.string.request_volunteer_banner),
                            fontFamily = Montserrat,
                            color = DeepSage,
                            fontSize = 12.sp,
                            lineHeight = 17.sp,
                            fontWeight = FontWeight.Medium,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }

            Surface(
                shape = RoundedCornerShape(18.dp),
                color = FormCardBg,
                border = BorderStroke(1.dp, BorderSand),
                shadowElevation = 2.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 17.dp, vertical = 20.dp),
                    verticalArrangement = Arrangement.spacedBy(18.dp)
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        FormFieldLabel(
                            text = stringResource(
                                if (isVolunteer) R.string.request_title_label_offer else R.string.request_title_label_request
                            ),
                            required = true
                        )
                        OutlinedTextField(
                            value = state.title,
                            onValueChange = viewModel::onTitleChange,
                            textStyle = TextStyle(fontFamily = Montserrat, fontSize = 14.sp, color = CharcoalDark),
                            placeholder = {
                                Text(
                                    text = stringResource(
                                        if (isVolunteer) R.string.request_title_placeholder_offer
                                        else R.string.request_title_placeholder_request
                                    ),
                                    fontFamily = Montserrat,
                                    fontSize = 13.sp,
                                    color = PlaceholderSage
                                )
                            },
                            isError = state.titleError != null,
                            supportingText = state.titleError?.let {
                                { Text(it.asString(), fontFamily = Montserrat, color = MaterialTheme.colorScheme.error) }
                            },
                            shape = RoundedCornerShape(8.dp),
                            colors = formFieldColors(hasError = state.titleError != null),
                            modifier = Modifier.fillMaxWidth(),
                            singleLine = true
                        )
                    }

                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        FormFieldLabel(text = stringResource(R.string.request_category_label), required = true)
                        ExposedDropdownMenuBox(
                            expanded = isCategoryDropdownExpanded,
                            onExpandedChange = { isCategoryDropdownExpanded = !isCategoryDropdownExpanded },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            OutlinedTextField(
                                value = state.selectedCategory?.let { CategoryLocalization.localize(it.name, it.id) } ?: "",
                                onValueChange = {},
                                readOnly = true,
                                textStyle = TextStyle(fontFamily = Montserrat, fontSize = 14.sp, color = CharcoalDark),
                                placeholder = {
                                    Text(
                                        text = stringResource(
                                            if (state.isCategoriesLoading) R.string.request_category_loading
                                            else R.string.request_category_placeholder
                                        ),
                                        fontFamily = Montserrat,
                                        fontSize = 13.sp,
                                        color = PlaceholderSage
                                    )
                                },
                                trailingIcon = {
                                    if (state.isCategoriesLoading) {
                                        CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = OliveGreen)
                                    } else {
                                        ExposedDropdownMenuDefaults.TrailingIcon(expanded = isCategoryDropdownExpanded)
                                    }
                                },
                                isError = state.categoryError != null,
                                supportingText = state.categoryError?.let {
                                    { Text(it.asString(), fontFamily = Montserrat, color = MaterialTheme.colorScheme.error) }
                                },
                                shape = RoundedCornerShape(8.dp),
                                colors = formFieldColors(hasError = state.categoryError != null),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .menuAnchor()
                            )
                            ExposedDropdownMenu(
                                expanded = isCategoryDropdownExpanded,
                                onDismissRequest = { isCategoryDropdownExpanded = false }
                            ) {
                                state.categories.forEach { category ->
                                    DropdownMenuItem(
                                        text = { Text(CategoryLocalization.localize(category.name, category.id), fontFamily = Montserrat) },
                                        onClick = {
                                            viewModel.onCategorySelect(category)
                                            isCategoryDropdownExpanded = false
                                        }
                                    )
                                }
                            }
                        }
                    }

                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        FormFieldLabel(text = stringResource(R.string.request_description_label), required = true)
                        OutlinedTextField(
                            value = state.description,
                            onValueChange = viewModel::onDescriptionChange,
                            textStyle = TextStyle(fontFamily = Montserrat, fontSize = 14.sp, color = CharcoalDark),
                            placeholder = {
                                Text(
                                    text = stringResource(
                                        if (isVolunteer) R.string.request_description_placeholder_offer
                                        else R.string.request_description_placeholder_request
                                    ),
                                    fontFamily = Montserrat,
                                    fontSize = 13.sp,
                                    color = PlaceholderSage
                                )
                            },
                            isError = state.descriptionError != null,
                            supportingText = state.descriptionError?.let {
                                { Text(it.asString(), fontFamily = Montserrat, color = MaterialTheme.colorScheme.error) }
                            },
                            shape = RoundedCornerShape(8.dp),
                            colors = formFieldColors(hasError = state.descriptionError != null),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(125.dp),
                            maxLines = 6
                        )
                    }

                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = stringResource(
                                if (isEditMode) R.string.request_extend_expiry_label else R.string.request_expiry_label
                            ),
                            fontFamily = Montserrat,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                            color = CharcoalDark
                        )
                        val currentExpiry = state.currentExpiresAtFormatted
                        if (isEditMode && currentExpiry != null) {
                            Text(
                                text = stringResource(R.string.request_current_expiry, currentExpiry),
                                fontFamily = Montserrat,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = OliveGreen
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            state.availableExpiryDays.forEach { days ->
                                val isSelected = if (isEditMode) state.extendDays == days else state.expiryDays == days
                                val prefix = if (isEditMode) "+" else ""
                                val daysLabel = pluralStringResource(R.plurals.days_count, days, days)
                                Surface(
                                    shape = CircleShape,
                                    color = if (isSelected) SelectedPillBg else DesertSand,
                                    border = BorderStroke(
                                        width = 1.dp,
                                        color = if (isSelected) SelectedPillBorder else OliveGreen
                                    ),
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(34.dp)
                                        .clip(CircleShape)
                                        .clickable { viewModel.onExpiryDaysChange(days) }
                                ) {
                                    Box(
                                        contentAlignment = Alignment.Center,
                                        modifier = Modifier.padding(horizontal = 4.dp)
                                    ) {
                                        Text(
                                            text = "$prefix$daysLabel",
                                            fontFamily = Montserrat,
                                            fontSize = 12.sp,
                                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                            color = if (isSelected) OliveGreen else CharcoalDark,
                                            maxLines = 1,
                                            softWrap = false,
                                            overflow = TextOverflow.Clip
                                        )
                                    }
                                }
                            }
                        }
                        val expiryHintText = if (isEditMode) {
                            val ext = state.extendDays
                            if (ext != null) {
                                stringResource(
                                    R.string.request_extend_selected_hint,
                                    pluralStringResource(R.plurals.days_count, ext, ext)
                                )
                            } else {
                                stringResource(R.string.request_extend_unselected_hint)
                            }
                        } else {
                            stringResource(R.string.request_expiry_create_hint)
                        }
                        Text(
                            text = expiryHintText,
                            fontFamily = Montserrat,
                            fontSize = 11.sp,
                            lineHeight = 15.sp,
                            color = DeepSage
                        )
                    }

                    val totalPhotosCount = state.existingPhotos.size + state.selectedPhotos.size
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = stringResource(R.string.common_photos_counter, totalPhotosCount),
                            fontFamily = Montserrat,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                            color = CharcoalDark
                        )
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            if (totalPhotosCount < 5) {
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = FormFieldBg,
                                    border = BorderStroke(1.dp, BorderSand),
                                    modifier = Modifier
                                        .size(56.dp)
                                        .clip(RoundedCornerShape(8.dp))
                                        .clickable {
                                            photoPickerLauncher.launch(
                                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                            )
                                        }
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            imageVector = Icons.Default.AddPhotoAlternate,
                                            contentDescription = stringResource(R.string.common_add_photo),
                                            tint = CharcoalDark,
                                            modifier = Modifier.size(26.dp)
                                        )
                                    }
                                }
                            }

                            state.existingPhotos.forEach { photo ->
                                val fullPhotoUrl = if (photo.url.startsWith("http")) photo.url else "https://helpradar-abbbbf5bc2d0.herokuapp.com${photo.url}"
                                Box(
                                    modifier = Modifier
                                        .size(56.dp)
                                        .clip(RoundedCornerShape(8.dp))
                                ) {
                                    SubcomposeAsyncImage(
                                        model = fullPhotoUrl,
                                        contentDescription = stringResource(R.string.common_existing_photo),
                                        modifier = Modifier.fillMaxSize(),
                                        contentScale = ContentScale.Crop
                                    )
                                    IconButton(
                                        onClick = { viewModel.onRemoveExistingPhoto(photo.id) },
                                        modifier = Modifier
                                            .align(Alignment.TopEnd)
                                            .size(20.dp)
                                            .background(Color.Black.copy(alpha = 0.55f), CircleShape)
                                    ) {
                                        Icon(Icons.Default.Close, contentDescription = stringResource(R.string.common_remove_photo), tint = Color.White, modifier = Modifier.size(13.dp))
                                    }
                                }
                            }

                            state.selectedPhotos.forEach { uri ->
                                Box(
                                    modifier = Modifier
                                        .size(56.dp)
                                        .clip(RoundedCornerShape(8.dp))
                                ) {
                                    Image(
                                        painter = rememberAsyncImagePainter(uri),
                                        contentDescription = null,
                                        modifier = Modifier.fillMaxSize(),
                                        contentScale = ContentScale.Crop
                                    )
                                    IconButton(
                                        onClick = { viewModel.onRemovePhoto(uri) },
                                        modifier = Modifier
                                            .align(Alignment.TopEnd)
                                            .size(20.dp)
                                            .background(Color.Black.copy(alpha = 0.55f), CircleShape)
                                    ) {
                                        Icon(Icons.Default.Close, contentDescription = stringResource(R.string.common_delete), tint = Color.White, modifier = Modifier.size(13.dp))
                                    }
                                }
                            }
                        }
                        state.photoError?.let {
                            Text(it.asString(), fontFamily = Montserrat, color = MaterialTheme.colorScheme.error, fontSize = 12.sp)
                        }
                    }

                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        FormFieldLabel(text = stringResource(R.string.request_location_label), required = true)
                        OutlinedTextField(
                            value = state.location,
                            onValueChange = viewModel::onLocationChange,
                            textStyle = TextStyle(fontFamily = Montserrat, fontSize = 14.sp, color = CharcoalDark),
                            placeholder = {
                                Text(
                                    text = stringResource(R.string.request_location_placeholder),
                                    fontFamily = Montserrat,
                                    fontSize = 13.sp,
                                    color = PlaceholderSage
                                )
                            },
                            trailingIcon = {
                                if (state.isLocating) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(18.dp),
                                        strokeWidth = 2.dp,
                                        color = OliveGreen
                                    )
                                } else {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        if (state.location.isNotBlank()) {
                                            IconButton(onClick = { viewModel.searchAddressOnMap(context) }) {
                                                Icon(
                                                    imageVector = Icons.Default.Search,
                                                    contentDescription = stringResource(R.string.request_search_address_cd),
                                                    tint = DeepSage
                                                )
                                            }
                                        }
                                        IconButton(
                                            onClick = {
                                                locationPermissionLauncher.launch(
                                                    arrayOf(
                                                        Manifest.permission.ACCESS_FINE_LOCATION,
                                                        Manifest.permission.ACCESS_COARSE_LOCATION
                                                    )
                                                )
                                            }
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.MyLocation,
                                                contentDescription = stringResource(R.string.request_my_location_cd),
                                                tint = CharcoalDark
                                            )
                                        }
                                    }
                                }
                            },
                            isError = state.locationError != null,
                            supportingText = {
                                if (state.locationError != null) {
                                    Text(state.locationError!!.asString(), fontFamily = Montserrat, color = MaterialTheme.colorScheme.error)
                                } else {
                                    Text(
                                        text = stringResource(R.string.request_location_hint),
                                        fontFamily = Montserrat,
                                        fontSize = 11.sp,
                                        lineHeight = 15.sp,
                                        color = DeepSage
                                    )
                                }
                            },
                            shape = RoundedCornerShape(8.dp),
                            colors = formFieldColors(hasError = state.locationError != null),
                            modifier = Modifier.fillMaxWidth(),
                            singleLine = true
                        )

                        InlineLocationPickerMap(
                            latitude = state.latitude,
                            longitude = state.longitude,
                            onPointSelected = { lat, lon ->
                                viewModel.onMapLocationSelected(context, lat, lon)
                            },
                            onExpandClick = { isFullScreenMapOpen = true }
                        )
                    }

                    if (!isVolunteer) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = FormFieldBg,
                            border = BorderStroke(1.dp, RadarOrange.copy(alpha = 0.7f)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .clickable { viewModel.onUrgentToggle(!state.isUrgent) }
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Checkbox(
                                    checked = state.isUrgent,
                                    onCheckedChange = viewModel::onUrgentToggle,
                                    colors = CheckboxDefaults.colors(checkedColor = RadarOrange)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Text(
                                        text = stringResource(R.string.request_urgent_title),
                                        fontFamily = Montserrat,
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = RadarOrange
                                    )
                                    Text(
                                        text = stringResource(R.string.request_urgent_subtitle),
                                        fontFamily = Montserrat,
                                        fontSize = 11.sp,
                                        lineHeight = 15.sp,
                                        color = RadarOrange.copy(alpha = 0.85f)
                                    )
                                }
                            }
                        }
                    }

                    state.generalError?.let {
                        Text(
                            text = it.asString(),
                            fontFamily = Montserrat,
                            color = MaterialTheme.colorScheme.error,
                            fontSize = 13.sp
                        )
                    }

                    Button(
                        onClick = { viewModel.submitRequest(context) },
                        enabled = !state.isLoading,
                        colors = ButtonDefaults.buttonColors(containerColor = OliveGreen),
                        shape = CircleShape,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                    ) {
                        if (state.isLoading) {
                            CircularProgressIndicator(color = Color.White, modifier = Modifier.size(22.dp))
                        } else {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.Center
                            ) {
                                Text(
                                    text = stringResource(
                                        when {
                                            isEditMode -> R.string.common_save_changes
                                            isVolunteer -> R.string.request_publish_offer
                                            else -> R.string.request_publish_request
                                        }
                                    ),
                                    fontFamily = Montserrat,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.Send,
                                    contentDescription = null,
                                    tint = Color.White,
                                    modifier = Modifier.size(17.dp)
                                )
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}

@Composable
private fun FormFieldLabel(text: String, required: Boolean = false) {
    Text(
        text = buildAnnotatedString {
            append(text)
            if (required) {
                append(" ")
                withStyle(SpanStyle(color = EmergencyRed)) {
                    append("*")
                }
            }
        },
        fontFamily = Montserrat,
        fontSize = 13.sp,
        fontWeight = FontWeight.Bold,
        color = CharcoalDark
    )
}

@Composable
private fun formFieldColors(hasError: Boolean) = OutlinedTextFieldDefaults.colors(
    focusedContainerColor = FormFieldBg,
    unfocusedContainerColor = FormFieldBg,
    focusedBorderColor = if (hasError) MaterialTheme.colorScheme.error else OliveGreen,
    unfocusedBorderColor = if (hasError) MaterialTheme.colorScheme.error else OliveGreen.copy(alpha = 0.75f),
    focusedTextColor = CharcoalDark,
    unfocusedTextColor = CharcoalDark
)

@SuppressLint("ClickableViewAccessibility")
@Composable
private fun InlineLocationPickerMap(
    latitude: Double?,
    longitude: Double?,
    onPointSelected: (Double, Double) -> Unit,
    onExpandClick: () -> Unit
) {
    val hasCoordinates = latitude != null && longitude != null && latitude != 0.0 && longitude != 0.0
    var lastCenteredCoords by remember { mutableStateOf<Pair<Double, Double>?>(null) }
    val selectedPlaceTitle = stringResource(R.string.request_map_selected_place)

    Card(
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White),
        modifier = Modifier
            .fillMaxWidth()
            .height(190.dp)
            .border(1.dp, BorderSand, RoundedCornerShape(12.dp))
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            AndroidView(
                factory = { ctx ->
                    MapView(ctx).apply {
                        setTileSource(TileSourceFactory.MAPNIK)
                        setMultiTouchControls(true)
                        setOnTouchListener { v, event ->
                            when (event.action) {
                                MotionEvent.ACTION_DOWN, MotionEvent.ACTION_MOVE -> {
                                    v.parent?.requestDisallowInterceptTouchEvent(true)
                                }
                                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                                    v.parent?.requestDisallowInterceptTouchEvent(false)
                                }
                            }
                            false
                        }
                        if (hasCoordinates) {
                            controller.setZoom(15.0)
                            controller.setCenter(GeoPoint(latitude!!, longitude!!))
                        } else {
                            controller.setZoom(5.5)
                            controller.setCenter(GeoPoint(49.0, 31.5))
                        }
                    }
                },
                update = { mapView ->
                    mapView.overlays.clear()
                    val eventsOverlay = MapEventsOverlay(object : MapEventsReceiver {
                        override fun singleTapConfirmedHelper(p: GeoPoint?): Boolean {
                            if (p != null) {
                                onPointSelected(p.latitude, p.longitude)
                            }
                            return true
                        }
                        override fun longPressHelper(p: GeoPoint?): Boolean = false
                    })
                    mapView.overlays.add(eventsOverlay)
                    if (hasCoordinates) {
                        val currentPair = Pair(latitude!!, longitude!!)
                        val geoPoint = GeoPoint(latitude, longitude)
                        val marker = Marker(mapView).apply {
                            position = geoPoint
                            setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_BOTTOM)
                            title = selectedPlaceTitle
                        }
                        mapView.overlays.add(marker)
                        if (lastCenteredCoords != currentPair) {
                            lastCenteredCoords = currentPair
                            val targetZoom = if (mapView.zoomLevelDouble < 12.0) 15.0 else mapView.zoomLevelDouble
                            mapView.controller.animateTo(geoPoint, targetZoom, 600L)
                        }
                    }
                    mapView.invalidate()
                },
                modifier = Modifier.fillMaxSize()
            )

            Surface(
                shape = RoundedCornerShape(8.dp),
                color = CharcoalDark.copy(alpha = 0.78f),
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(8.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.LocationOn,
                        contentDescription = null,
                        tint = RadarOrange,
                        modifier = Modifier.size(14.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = if (hasCoordinates) {
                            String.format(Locale.US, "%.4f, %.4f", latitude, longitude)
                        } else {
                            stringResource(R.string.request_map_tap_hint)
                        },
                        fontFamily = Montserrat,
                        color = Color.White,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Medium
                    )
                }
            }

            IconButton(
                onClick = onExpandClick,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(8.dp)
                    .size(34.dp)
                    .background(Color.White.copy(alpha = 0.92f), CircleShape)
                    .border(1.dp, BorderSand, CircleShape)
            ) {
                Icon(
                    imageVector = Icons.Default.Fullscreen,
                    contentDescription = stringResource(R.string.request_map_expand_cd),
                    tint = CharcoalDark,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
    }
}

@Composable
private fun FullScreenLocationPickerDialog(
    initialLat: Double?,
    initialLon: Double?,
    resolvedAddress: String,
    isLocating: Boolean,
    onPointSelected: (Double, Double) -> Unit,
    onRequestGps: () -> Unit,
    onDismiss: () -> Unit
) {
    val hasCoordinates = initialLat != null && initialLon != null && initialLat != 0.0 && initialLon != 0.0
    var lastCenteredCoords by remember { mutableStateOf<Pair<Double, Double>?>(null) }
    val selectedLocationTitle = stringResource(R.string.request_map_selected_location)

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Scaffold(
            containerColor = DesertSand,
            topBar = {
                Surface(color = DesertSand, shadowElevation = 2.dp) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .statusBarsPadding()
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconButton(onClick = onDismiss) {
                                Icon(Icons.Default.Close, contentDescription = stringResource(R.string.common_close), tint = CharcoalDark)
                            }
                            Text(
                                text = stringResource(R.string.request_map_picker_title),
                                fontFamily = KharkivTone,
                                fontSize = 17.sp,
                                color = CharcoalDark
                            )
                        }
                        IconButton(onClick = onRequestGps) {
                            Icon(Icons.Default.MyLocation, contentDescription = stringResource(R.string.map_my_location_cd), tint = OliveGreen)
                        }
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
                            if (hasCoordinates) {
                                controller.setZoom(15.0)
                                controller.setCenter(GeoPoint(initialLat!!, initialLon!!))
                            } else {
                                controller.setZoom(6.0)
                                controller.setCenter(GeoPoint(49.0, 31.5))
                            }
                        }
                    },
                    update = { mapView ->
                        mapView.overlays.clear()
                        val eventsOverlay = MapEventsOverlay(object : MapEventsReceiver {
                            override fun singleTapConfirmedHelper(p: GeoPoint?): Boolean {
                                if (p != null) {
                                    onPointSelected(p.latitude, p.longitude)
                                }
                                return true
                            }
                            override fun longPressHelper(p: GeoPoint?): Boolean = false
                        })
                        mapView.overlays.add(eventsOverlay)
                        if (hasCoordinates) {
                            val currentPair = Pair(initialLat!!, initialLon!!)
                            val geoPoint = GeoPoint(initialLat, initialLon)
                            val marker = Marker(mapView).apply {
                                position = geoPoint
                                setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_BOTTOM)
                                title = selectedLocationTitle
                            }
                            mapView.overlays.add(marker)
                            if (lastCenteredCoords != currentPair) {
                                lastCenteredCoords = currentPair
                                val targetZoom = if (mapView.zoomLevelDouble < 12.0) 15.0 else mapView.zoomLevelDouble
                                mapView.controller.animateTo(geoPoint, targetZoom, 600L)
                            }
                        }
                        mapView.invalidate()
                    },
                    modifier = Modifier.fillMaxSize()
                )

                Card(
                    shape = RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp),
                    colors = CardDefaults.cardColors(containerColor = Color.White),
                    elevation = CardDefaults.cardElevation(8.dp),
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.LocationOn, contentDescription = null, tint = RadarOrange)
                            Spacer(modifier = Modifier.width(8.dp))
                            if (isLocating) {
                                Text(stringResource(R.string.request_map_detecting_address), fontFamily = Montserrat, fontSize = 14.sp, color = DeepSage)
                            } else {
                                Text(
                                    text = resolvedAddress.ifBlank { stringResource(R.string.request_map_tap_anywhere) },
                                    fontFamily = Montserrat,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = CharcoalDark
                                )
                            }
                        }
                        Button(
                            onClick = onDismiss,
                            colors = ButtonDefaults.buttonColors(containerColor = OliveGreen),
                            shape = CircleShape,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                        ) {
                            Icon(Icons.Default.Check, contentDescription = null, tint = Color.White)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(stringResource(R.string.request_map_confirm_location), fontFamily = Montserrat, fontWeight = FontWeight.Bold, color = Color.White)
                        }
                    }
                }
            }
        }
    }
}