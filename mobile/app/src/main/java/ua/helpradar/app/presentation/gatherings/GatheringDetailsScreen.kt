package ua.helpradar.app.presentation.gatherings

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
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
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import coil.compose.AsyncImage
import ua.helpradar.app.data.model.GatheringItem
import ua.helpradar.app.data.model.GatheringStatus
import ua.helpradar.app.ui.theme.*
import ua.helpradar.app.util.CategoryLocalization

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
    val state by viewModel.uiState.collectAsState()
    var showDeleteDialog by remember { mutableStateOf(false) }
    val photoLauncher = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        uri?.let { viewModel.addPhoto(context, gatheringId, it, report = true) }
    }

    LaunchedEffect(gatheringId) {
        viewModel.load(gatheringId)
    }

    OnResumeEffect {
        if (state.pendingInvoiceId != null) viewModel.checkPendingPayment(gatheringId)
        else viewModel.load(gatheringId)
    }

    LaunchedEffect(state.pendingPaymentUrl) {
        val url = state.pendingPaymentUrl ?: return@LaunchedEffect
        try {
            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
        } catch (e: Exception) {
            viewModel.onPaymentLaunchError(e.localizedMessage ?: "Не вдалося відкрити сторінку оплати")
        } finally {
            viewModel.consumePendingPaymentUrl()
        }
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
                                contentDescription = "Назад",
                                tint = CharcoalDark
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Деталі збору",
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
        Box(Modifier.fillMaxSize().padding(padding)) {
            when {
                state.isLoading -> CircularProgressIndicator(Modifier.align(Alignment.Center), color = OliveGreen)
                state.errorMessage != null -> Text(state.errorMessage ?: "", modifier = Modifier.align(Alignment.Center).padding(24.dp))
                state.gathering != null -> {
                    val gathering = state.gathering!!
                    val isCompleted = gathering.status == GatheringStatus.COMPLETED
                    val isUrgent = gathering.status == GatheringStatus.URGENT

                    Column(
                        Modifier
                            .fillMaxSize()
                            .verticalScroll(rememberScrollState())
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        // Pill-теги статусу, категорії та терміновості у стилі AnnouncementDetailsScreen
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Surface(
                                shape = CircleShape,
                                color = if (isCompleted) CharcoalDark else OliveGreen
                            ) {
                                Text(
                                    text = when (gathering.status) {
                                        GatheringStatus.COMPLETED -> "Завершено"
                                        GatheringStatus.NEARLY_DONE -> "Майже готово"
                                        else -> "Активний"
                                    },
                                    fontFamily = Montserrat,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White,
                                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 5.dp)
                                )
                            }

                            Surface(
                                shape = CircleShape,
                                color = DeepSage
                            ) {
                                Text(
                                    text = CategoryLocalization.localize(gathering.category),
                                    fontFamily = Montserrat,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = Color.White,
                                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 5.dp)
                                )
                            }

                            if (isUrgent) {
                                Surface(
                                    shape = CircleShape,
                                    color = RadarOrange
                                ) {
                                    Text(
                                        text = "Терміново",
                                        fontFamily = Montserrat,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = Color.White,
                                        modifier = Modifier.padding(horizontal = 20.dp, vertical = 5.dp)
                                    )
                                }
                            }
                        }

                        // Заголовок збору
                        Text(
                            text = gathering.title,
                            fontFamily = KharkivTone,
                            fontSize = 24.sp,
                            color = CharcoalDark
                        )

                        // Картка опису та цільового призначення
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

                        // Прогрес збору
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = Color.White,
                            border = BorderStroke(1.dp, BorderSand),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(Modifier.padding(16.dp)) {
                                GatheringProgressSection(
                                    item = gathering,
                                    showPercentage = false,
                                    amountFontSize = 18.sp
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
                            }
                        }

                        if ((gathering.cardPaymentsEnabled && !gathering.isMine &&
                                gathering.status != GatheringStatus.COMPLETED) ||
                            state.paymentStatus != null
                        ) {
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = Color.White,
                                border = BorderStroke(1.dp, BorderSand),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier.padding(16.dp),
                                    verticalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    state.paymentStatus?.let { status ->
                                        val (message, canRetry) = when (status) {
                                            "checking" -> "Перевіряємо платіж…" to false
                                            "created", "processing", "hold" ->
                                                "Очікуємо підтвердження платежу." to true
                                            "success" -> "Дякуємо! Ваш внесок зараховано до збору." to false
                                            "failure", "expired" ->
                                                "Оплату не завершено. Ви можете зробити новий внесок." to false
                                            "reversed" ->
                                                "Платіж повернено, тому він більше не враховується у зборі." to false
                                            else -> "Не вдалося перевірити платіж. Перевірте його статус ще раз перед наступним внеском." to true
                                        }
                                        Text(
                                            text = message,
                                            fontFamily = Montserrat,
                                            color = if (status == "success") OliveGreen else CharcoalDark,
                                            fontWeight = if (status == "success") {
                                                FontWeight.SemiBold
                                            } else {
                                                FontWeight.Normal
                                            }
                                        )
                                        if (canRetry) {
                                            OutlinedButton(
                                                onClick = { viewModel.checkPendingPayment(gatheringId) },
                                                enabled = state.pendingInvoiceId != null,
                                                shape = RoundedCornerShape(12.dp),
                                                border = BorderStroke(1.dp, BorderSand),
                                                modifier = Modifier.fillMaxWidth().height(48.dp)
                                            ) {
                                                Text("Перевірити статус платежу")
                                            }
                                        }
                                    }

                                    if (gathering.cardPaymentsEnabled && !gathering.isMine &&
                                        gathering.status != GatheringStatus.COMPLETED
                                    ) {
                                        Text(
                                            "Сума внеску карткою (грн)",
                                            fontFamily = Montserrat,
                                            fontWeight = FontWeight.SemiBold,
                                            color = CharcoalDark
                                        )
                                        OutlinedTextField(
                                            value = state.donationAmount,
                                            onValueChange = viewModel::onDonationAmountChange,
                                            modifier = Modifier.fillMaxWidth(),
                                            singleLine = true,
                                            isError = state.donationAmountError != null,
                                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                            shape = RoundedCornerShape(12.dp),
                                            colors = OutlinedTextFieldDefaults.colors(
                                                focusedBorderColor = OliveGreen,
                                                unfocusedBorderColor = BorderSand
                                            )
                                        )
                                        state.donationAmountError?.let {
                                            Text(it, color = MaterialTheme.colorScheme.error, fontSize = 12.sp)
                                        }
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            listOf(50, 100, 200, 500).forEach { amount ->
                                                FilterChip(
                                                    selected = state.donationAmount == amount.toString(),
                                                    onClick = { viewModel.onDonationAmountChange(amount.toString()) },
                                                    label = { Text("$amount ₴") },
                                                    modifier = Modifier.weight(1f),
                                                    colors = FilterChipDefaults.filterChipColors(
                                                        containerColor = Color.White,
                                                        labelColor = CharcoalDark,
                                                        selectedContainerColor = Color(0xFFEEF2E0),
                                                        selectedLabelColor = OliveGreen
                                                    ),
                                                    border = BorderStroke(
                                                        1.dp,
                                                        if (state.donationAmount == amount.toString()) OliveGreen else BorderSand
                                                    )
                                                )
                                            }
                                        }
                                        state.paymentError?.let {
                                            Text(it, color = MaterialTheme.colorScheme.error, fontSize = 12.sp)
                                        }
                                        Button(
                                            onClick = { viewModel.submitCardDonation(gatheringId) },
                                            enabled = !state.isStartingPayment &&
                                                (state.pendingInvoiceId == null || state.paymentStatus == "unknown"),
                                            shape = RoundedCornerShape(12.dp),
                                            colors = ButtonDefaults.buttonColors(containerColor = RadarOrange),
                                            modifier = Modifier.fillMaxWidth().height(48.dp)
                                        ) {
                                            if (state.isStartingPayment) {
                                                CircularProgressIndicator(
                                                    color = Color.White,
                                                    strokeWidth = 2.dp,
                                                    modifier = Modifier.size(18.dp)
                                                )
                                                Spacer(Modifier.width(8.dp))
                                            }
                                            Text(
                                                if (state.isStartingPayment) "Відкриваємо monobank…"
                                                else "Підтримати карткою (monobank)"
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        if (gathering.status != GatheringStatus.COMPLETED && !gathering.isMine) {
                            OutlinedButton(
                                onClick = {
                                    val url = if (gathering.jarUrl.startsWith("http")) gathering.jarUrl
                                    else "https://${gathering.jarUrl}"
                                    context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
                                },
                                shape = RoundedCornerShape(12.dp),
                                border = BorderStroke(1.dp, BorderSand),
                                colors = ButtonDefaults.outlinedButtonColors(contentColor = OliveGreen),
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