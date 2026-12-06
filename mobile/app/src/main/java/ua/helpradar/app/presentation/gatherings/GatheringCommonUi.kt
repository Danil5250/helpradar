package ua.helpradar.app.presentation.gatherings

import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.compose.LocalLifecycleOwner
import ua.helpradar.app.data.model.GatheringItem
import ua.helpradar.app.data.model.GatheringPhoto
import ua.helpradar.app.data.model.GatheringStatus
import ua.helpradar.app.ui.theme.CharcoalDark
import ua.helpradar.app.ui.theme.DeepSage
import ua.helpradar.app.ui.theme.Montserrat
import ua.helpradar.app.ui.theme.OliveGreen
import ua.helpradar.app.ui.theme.RadarOrange
import coil.compose.SubcomposeAsyncImage
import java.util.Locale

@Composable
fun OnResumeEffect(onResume: () -> Unit) {
    val lifecycleOwner = LocalLifecycleOwner.current
    val currentOnResume by rememberUpdatedState(onResume)
    var hasResumedOnce by rememberSaveable { mutableStateOf(false) }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                if (!hasResumedOnce) hasResumedOnce = true
                else currentOnResume()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }
}

fun formatGatheringAmount(amount: Int): String =
    String.format(Locale.forLanguageTag("uk"), "%,d", amount).replace(',', ' ')

fun userInitials(name: String): String {
    val parts = name.trim().split("\\s+".toRegex()).filter { it.isNotEmpty() }
    return when {
        parts.size >= 2 -> "${parts[0].first().uppercaseChar()}${parts[1].first().uppercaseChar()}"
        parts.size == 1 -> parts[0].take(2).uppercase(Locale.getDefault())
        else -> "Я"
    }
}

@Composable
fun GatheringStatusBadge(
    status: GatheringStatus,
    showIndicator: Boolean = false
) {
    val (label, backgroundColor, foregroundColor) = when (status) {
        GatheringStatus.URGENT -> Triple("Терміновий", Color(0xFFFFF0E5), RadarOrange)
        GatheringStatus.ACTIVE -> Triple("Активний", Color(0xFFEAF3E4), OliveGreen)
        GatheringStatus.NEARLY_DONE -> Triple("Майже готово", Color(0xFFFFF4E5), RadarOrange)
        GatheringStatus.COMPLETED -> Triple("Завершено", Color(0xFFEEEEEE), CharcoalDark)
    }

    Surface(
        shape = RoundedCornerShape(if (showIndicator) 12.dp else 10.dp),
        color = backgroundColor,
        modifier = Modifier.wrapContentWidth()
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            if (showIndicator) {
                Box(
                    modifier = Modifier
                        .size(6.dp)
                        .clip(CircleShape)
                        .background(foregroundColor)
                )
            }
            Text(
                text = label,
                fontFamily = Montserrat,
                fontWeight = FontWeight.SemiBold,
                fontSize = 11.sp,
                color = foregroundColor
            )
        }
    }
}

@Composable
fun GatheringProgressSection(
    item: GatheringItem,
    modifier: Modifier = Modifier,
    showPercentage: Boolean = true,
    amountFontSize: TextUnit = 16.sp
) {
    val progressColor = if (
        item.status == GatheringStatus.URGENT || item.status == GatheringStatus.NEARLY_DONE
    ) RadarOrange else OliveGreen

    Column(modifier = modifier) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Bottom
        ) {
            Row(verticalAlignment = Alignment.Bottom) {
                Text(
                    text = "${formatGatheringAmount(item.totalCollected)} ₴ ",
                    fontFamily = Montserrat,
                    fontWeight = FontWeight.Bold,
                    fontSize = amountFontSize,
                    color = CharcoalDark
                )
                Text(
                    text = "з ${formatGatheringAmount(item.targetAmount)} ₴",
                    fontFamily = Montserrat,
                    fontSize = 12.sp,
                    color = DeepSage
                )
            }
            if (showPercentage) {
                Text(
                    text = "${item.progressPercentage}%",
                    fontFamily = Montserrat,
                    fontWeight = FontWeight.Bold,
                    fontSize = 13.sp,
                    color = progressColor
                )
            }
        }
        Spacer(modifier = Modifier.height(6.dp))
        LinearProgressIndicator(
            progress = { item.progressPercentage / 100f },
            modifier = Modifier
                .fillMaxWidth()
                .height(6.dp)
                .clip(RoundedCornerShape(3.dp)),
            color = progressColor,
            trackColor = Color(0xFFE5E7EB),
            drawStopIndicator = {}
        )
    }
}

@Composable
fun GatheringPhotoPickerSection(
    existingPhotos: List<GatheringPhoto>,
    selectedPhotos: List<Uri>,
    enabled: Boolean,
    error: String?,
    onAddClick: () -> Unit,
    onRemoveExisting: (Int) -> Unit,
    onRemoveSelected: (Uri) -> Unit
) {
    val photoCount = existingPhotos.size + selectedPhotos.size

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            text = "Фотографії ($photoCount/5)",
            fontSize = 14.sp,
            fontWeight = FontWeight.Medium,
            color = CharcoalDark
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (photoCount < 5) {
                OutlinedButton(
                    onClick = onAddClick,
                    enabled = enabled,
                    modifier = Modifier.size(80.dp),
                    shape = RoundedCornerShape(10.dp),
                    contentPadding = PaddingValues(0.dp)
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Icon(
                            Icons.Default.AddPhotoAlternate,
                            contentDescription = "Додати фото",
                            tint = OliveGreen
                        )
                        Text("Додати", fontSize = 11.sp, color = OliveGreen)
                    }
                }
            }

            existingPhotos.forEach { photo ->
                GatheringPhotoTile(
                    model = photo.url.toGatheringPhotoUrl(),
                    contentDescription = "Фото збору",
                    enabled = enabled,
                    onRemove = { onRemoveExisting(photo.id) }
                )
            }

            selectedPhotos.forEach { uri ->
                GatheringPhotoTile(
                    model = uri,
                    contentDescription = "Вибране фото",
                    enabled = enabled,
                    onRemove = { onRemoveSelected(uri) }
                )
            }
        }
        error?.let {
            Text(it, color = androidx.compose.material3.MaterialTheme.colorScheme.error, fontSize = 12.sp)
        }
    }
}

@Composable
private fun GatheringPhotoTile(
    model: Any,
    contentDescription: String,
    enabled: Boolean,
    onRemove: () -> Unit
) {
    Box(
        modifier = Modifier
            .size(80.dp)
            .clip(RoundedCornerShape(10.dp))
    ) {
        SubcomposeAsyncImage(
            model = model,
            contentDescription = contentDescription,
            modifier = Modifier.fillMaxSize(),
            contentScale = ContentScale.Crop
        )
        IconButton(
            onClick = onRemove,
            enabled = enabled,
            modifier = Modifier
                .align(Alignment.TopEnd)
                .size(24.dp)
                .background(Color.Black.copy(alpha = 0.5f), CircleShape)
        ) {
            Icon(
                Icons.Default.Close,
                contentDescription = "Видалити фото",
                tint = Color.White,
                modifier = Modifier.size(16.dp)
            )
        }
    }
}

private fun String.toGatheringPhotoUrl(): String =
    if (startsWith("http")) this else "http://10.0.2.2:3000$this"
