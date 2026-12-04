package ua.helpradar.app.presentation.gatherings

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import coil.compose.AsyncImage
import ua.helpradar.app.data.model.GatheringStatus
import ua.helpradar.app.data.model.GatheringItem
import ua.helpradar.app.ui.theme.*
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GatheringDetailsScreen(
    gatheringId: Int,
    onNavigateBack: () -> Unit,
    onDeleted: () -> Unit = {},
    onEdit: (GatheringItem) -> Unit = {},
    viewModel: GatheringDetailsViewModel = viewModel()
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val state by viewModel.uiState.collectAsState()
    var photoKindReport by remember { mutableStateOf(false) }
    var showDeleteDialog by remember { mutableStateOf(false) }
    val photoLauncher = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        uri?.let { viewModel.addPhoto(context, gatheringId, it, photoKindReport) }
    }

    LaunchedEffect(gatheringId) {
        viewModel.load(gatheringId)
    }

    DisposableEffect(lifecycleOwner) {
        var isFirstResume = true
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                if (isFirstResume) isFirstResume = false
                else viewModel.load(gatheringId)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    Scaffold(
        containerColor = DesertSand,
        topBar = {
            TopAppBar(
                title = { Text("Збір", fontFamily = Montserrat, fontWeight = FontWeight.Bold) },
                navigationIcon = {
                    IconButton(onClick = onNavigateBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Назад")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = DesertSand)
            )
        }
    ) { padding ->
        Box(Modifier.fillMaxSize().padding(padding)) {
            when {
                state.isLoading -> CircularProgressIndicator(Modifier.align(Alignment.Center), color = OliveGreen)
                state.errorMessage != null -> Text(state.errorMessage ?: "", modifier = Modifier.align(Alignment.Center).padding(24.dp))
                state.gathering != null -> {
                    val gathering = state.gathering!!
                    Column(
                        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text(gathering.title, fontFamily = KharkivTone, fontSize = 24.sp, color = CharcoalDark)
                        Text(gathering.category, fontFamily = Montserrat, fontSize = 13.sp, color = DeepSage)
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = Color.White,
                            border = BorderStroke(1.dp, BorderSand),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Text(gathering.description, fontFamily = Montserrat, fontSize = 15.sp, color = CharcoalDark)
                                if (gathering.whoNeedsHelp.isNotBlank()) {
                                    Text("Кому потрібна допомога", fontFamily = Montserrat, fontWeight = FontWeight.Bold)
                                    Text(gathering.whoNeedsHelp, fontFamily = Montserrat)
                                }
                                if (gathering.whereSpent.isNotBlank()) {
                                    Text("На що підуть кошти", fontFamily = Montserrat, fontWeight = FontWeight.Bold)
                                    Text(gathering.whereSpent, fontFamily = Montserrat)
                                }
                            }
                        }
                        Surface(shape = RoundedCornerShape(16.dp), color = Color.White, modifier = Modifier.fillMaxWidth()) {
                            Column(Modifier.padding(16.dp)) {
                                Text("${formatGatheringAmount(gathering.currentAmount)} / ${formatGatheringAmount(gathering.targetAmount)} ₴",
                                    fontFamily = Montserrat, fontWeight = FontWeight.Bold, fontSize = 18.sp)
                                Spacer(Modifier.height(8.dp))
                                LinearProgressIndicator(
                                    progress = { gathering.progressPercentage / 100f },
                                    modifier = Modifier.fillMaxWidth(),
                                    color = OliveGreen,
                                    drawStopIndicator = {}
                                )
                            }
                        }
                        if (gathering.photos.isNotEmpty()) {
                            Text("Фото", fontFamily = Montserrat, fontWeight = FontWeight.Bold)
                            gathering.photos.forEach { photo ->
                                AsyncImage(
                                    model = photo.url,
                                    contentDescription = null,
                                    modifier = Modifier.fillMaxWidth().height(220.dp)
                                )
                                if (gathering.isMine) {
                                    TextButton(
                                        onClick = { viewModel.removePhoto(gatheringId, photo.id) },
                                        enabled = !state.isSaving
                                    ) { Text("Видалити фото") }
                                }
                            }
                        }
                        if (gathering.status != GatheringStatus.COMPLETED && !gathering.isMine) {
                            Button(
                                onClick = {
                                    val url = if (gathering.jarUrl.startsWith("http")) gathering.jarUrl
                                    else "https://${gathering.jarUrl}"
                                    context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
                                },
                                shape = RoundedCornerShape(12.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = RadarOrange),
                                modifier = Modifier.fillMaxWidth().height(48.dp)
                            ) {
                                Icon(Icons.Default.Favorite, contentDescription = null)
                                Spacer(Modifier.width(8.dp))
                                Text("Підтримати через банку")
                            }
                        }
                        if (gathering.isMine) {
                            TextButton(
                                onClick = {
                                    val url = if (gathering.jarUrl.startsWith("http")) gathering.jarUrl
                                    else "https://${gathering.jarUrl}"
                                    context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
                                },
                                modifier = Modifier.align(Alignment.Start)
                            ) { Text("Посилання на банку", color = DeepSage) }
                        }
                        if (gathering.isMine && gathering.status != GatheringStatus.COMPLETED) {
                            OutlinedButton(
                                onClick = { viewModel.close(gatheringId) },
                                enabled = !state.isSaving,
                                shape = RoundedCornerShape(12.dp),
                                border = BorderStroke(1.dp, OliveGreen),
                                colors = ButtonDefaults.outlinedButtonColors(contentColor = OliveGreen),
                                modifier = Modifier.fillMaxWidth().height(48.dp)
                            ) { Text("Закрити збір") }
                        }
                        if (gathering.isMine) {
                            Button(
                                onClick = { onEdit(gathering) },
                                enabled = !state.isSaving,
                                shape = RoundedCornerShape(12.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = OliveGreen),
                                modifier = Modifier.fillMaxWidth().height(48.dp)
                            ) { Text("Редагувати збір") }
                            OutlinedButton(
                                onClick = {
                                    photoKindReport = false
                                    photoLauncher.launch("image/*")
                                },
                                enabled = !state.isSaving,
                                shape = RoundedCornerShape(12.dp),
                                border = BorderStroke(1.dp, BorderSand),
                                modifier = Modifier.fillMaxWidth().height(48.dp)
                            ) { Text("Додати фото") }
                            OutlinedButton(
                                onClick = { showDeleteDialog = true },
                                enabled = !state.isSaving,
                                shape = RoundedCornerShape(12.dp),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.error),
                                colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                                modifier = Modifier.fillMaxWidth().height(48.dp)
                            ) { Text("Видалити збір") }
                        }
                        if (gathering.status == GatheringStatus.COMPLETED && gathering.isMine) {
                            Text("Звіт", fontFamily = Montserrat, fontWeight = FontWeight.Bold)
                            OutlinedTextField(
                                value = state.reportText,
                                onValueChange = viewModel::onReportTextChange,
                                minLines = 4,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.fillMaxWidth()
                            )
                            Button(
                                onClick = { viewModel.saveReport(gatheringId) },
                                enabled = !state.isSaving,
                                shape = RoundedCornerShape(12.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = OliveGreen),
                                modifier = Modifier.fillMaxWidth().height(48.dp)
                            ) { Text("Зберегти звіт") }
                            OutlinedButton(
                                onClick = {
                                    photoKindReport = true
                                    photoLauncher.launch("image/*")
                                },
                                enabled = !state.isSaving,
                                shape = RoundedCornerShape(12.dp),
                                border = BorderStroke(1.dp, BorderSand),
                                modifier = Modifier.fillMaxWidth().height(48.dp)
                            ) { Text("Додати фото до звіту") }
                        }
                        if (!gathering.report.isNullOrBlank() && !gathering.isMine) {
                            Text("Звіт", fontFamily = Montserrat, fontWeight = FontWeight.Bold)
                            Text(gathering.report ?: "", fontFamily = Montserrat)
                        }
                        if (gathering.reportPhotos.isNotEmpty()) {
                            gathering.reportPhotos.forEach { photo ->
                                AsyncImage(
                                    model = photo.url,
                                    contentDescription = null,
                                    modifier = Modifier.fillMaxWidth().height(220.dp)
                                )
                            }
                        }

                        if (showDeleteDialog) {
                            AlertDialog(
                                onDismissRequest = { showDeleteDialog = false },
                                title = { Text("Видалити збір?", fontFamily = Montserrat, fontWeight = FontWeight.Bold) },
                                text = { Text("Цю дію неможливо скасувати", fontFamily = Montserrat) },
                                confirmButton = {
                                    TextButton(
                                        onClick = {
                                            showDeleteDialog = false
                                            viewModel.delete(gatheringId, onDeleted)
                                        },
                                        colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error)
                                    ) { Text("Видалити", fontFamily = Montserrat, fontWeight = FontWeight.Bold) }
                                },
                                dismissButton = {
                                    TextButton(onClick = { showDeleteDialog = false }) {
                                        Text("Скасувати", fontFamily = Montserrat)
                                    }
                                },
                                shape = RoundedCornerShape(16.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

private fun formatGatheringAmount(amount: Int): String =
    String.format(Locale("uk"), "%,d", amount).replace(',', ' ')
