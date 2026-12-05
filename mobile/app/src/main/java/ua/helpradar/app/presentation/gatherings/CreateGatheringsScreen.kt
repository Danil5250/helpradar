package ua.helpradar.app.presentation.gatherings

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ua.helpradar.app.ui.theme.*
import ua.helpradar.app.util.CategoryLocalization

private val UrgentCardBg = Color(0xFFFBFCFA)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CreateGatheringsScreen(
    onNavigateBack: () -> Unit,
    onGatheringCreated: () -> Unit,
    viewModel: GatheringsViewModel
) {
    val state by viewModel.uiState.collectAsState()
    val context = LocalContext.current
    var isCategoryDropdownExpanded by remember { mutableStateOf(false) }
    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickMultipleVisualMedia(maxItems = 5)
    ) { uris ->
        if (uris.isNotEmpty()) viewModel.onCreatePhotosSelected(uris)
    }

    LaunchedEffect(Unit) {
        if (state.editingGatheringId == null) viewModel.beginCreateGathering()
    }

    LaunchedEffect(state.createSuccess) {
        if (state.createSuccess) {
            viewModel.consumeCreateSuccess()
            onGatheringCreated()
        }
    }

    Scaffold(
        containerColor = DesertSand,
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        if (state.editingGatheringId != null) "Редагувати збір" else "Створити збір",
                        fontFamily = KharkivTone,
                        fontSize = 20.sp,
                        color = CharcoalDark
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onNavigateBack) {
                        Icon(Icons.Default.Close, contentDescription = "Назад", tint = CharcoalDark)
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = DesertSand)
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            GatheringTextField(
                label = "Назва збору",
                value = state.createTitle,
                onValueChange = viewModel::onCreateTitleChange,
                placeholder = "Наприклад, рації для підрозділу",
                error = state.createTitleError
            )
            GatheringTextField(
                label = "Опис",
                value = state.createDescription,
                onValueChange = viewModel::onCreateDescriptionChange,
                placeholder = "Коротко опиши мету збору",
                minLines = 3
            )
            GatheringTextField(
                label = "Кому потрібна допомога",
                value = state.createWhoNeedsHelp,
                onValueChange = viewModel::onCreateWhoNeedsHelpChange,
                placeholder = "Наприклад, підрозділ 92 бригади",
                minLines = 2
            )
            GatheringTextField(
                label = "На що підуть кошти",
                value = state.createWhereSpent,
                onValueChange = viewModel::onCreateWhereSpentChange,
                placeholder = "Наприклад, рації та навушники",
                minLines = 2
            )
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxWidth()) {
                GatheringTextField(
                    label = "Цільова сума, ₴",
                    value = state.createTargetAmount,
                    onValueChange = viewModel::onCreateTargetAmountChange,
                    placeholder = "100000",
                    error = state.createTargetAmountError,
                    number = true,
                    modifier = Modifier.weight(1f)
                )
                GatheringTextField(
                    label = "Вже зібрано, ₴",
                    value = state.createCollectedAmount,
                    onValueChange = viewModel::onCreateCollectedAmountChange,
                    placeholder = "0",
                    number = true,
                    modifier = Modifier.weight(1f)
                )
            }
            GatheringTextField(
                label = "Посилання на банку Monobank",
                value = state.createJarUrl,
                onValueChange = viewModel::onCreateJarUrlChange,
                placeholder = "send.monobank.ua/jar/...",
                error = state.createJarUrlError
            )

            ExposedDropdownMenuBox(
                expanded = isCategoryDropdownExpanded,
                onExpandedChange = { isCategoryDropdownExpanded = !isCategoryDropdownExpanded }
            ) {
                OutlinedTextField(
                    value = state.categories
                        .firstOrNull { it.id == state.createCategoryId }
                        ?.let { CategoryLocalization.localize(it.name, it.id) }
                        ?: CategoryLocalization.localize(state.createCategory, state.createCategoryId),
                    onValueChange = {},
                    readOnly = true,
                    label = { Text("Категорія *") },
                    placeholder = {
                        Text(if (state.isCategoriesLoading) "Завантаження категорій..." else "Оберіть категорію")
                    },
                    trailingIcon = {
                        if (state.isCategoriesLoading) {
                            CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                        } else {
                            ExposedDropdownMenuDefaults.TrailingIcon(expanded = isCategoryDropdownExpanded)
                        }
                    },
                    isError = state.generalError == "Оберіть категорію",
                    supportingText = if (state.generalError == "Оберіть категорію") {
                        { Text("Оберіть категорію", color = MaterialTheme.colorScheme.error) }
                    } else null,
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
                            text = {
                                Text(CategoryLocalization.localize(category.name, category.id))
                            },
                            onClick = {
                                viewModel.onCreateCategorySelect(category)
                                isCategoryDropdownExpanded = false
                            }
                        )
                    }
                }
            }

            GatheringPhotoPickerSection(
                existingPhotos = state.createExistingPhotos,
                selectedPhotos = state.createSelectedPhotos,
                enabled = !state.isCreating,
                error = state.createPhotoError,
                onAddClick = {
                    photoPickerLauncher.launch(
                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                    )
                },
                onRemoveExisting = viewModel::onRemoveExistingCreatePhoto,
                onRemoveSelected = viewModel::onRemoveCreatePhoto
            )

            // Кнопка терміновості у стилі CreateRequestScreen
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = UrgentCardBg,
                border = BorderStroke(1.dp, RadarOrange.copy(alpha = 0.7f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .clickable { viewModel.onCreateIsUrgentChange(!state.createIsUrgent) }
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Checkbox(
                        checked = state.createIsUrgent,
                        onCheckedChange = viewModel::onCreateIsUrgentChange,
                        colors = CheckboxDefaults.colors(checkedColor = RadarOrange)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = "Терміновий збір",
                            fontFamily = Montserrat,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                            color = RadarOrange
                        )
                        Text(
                            text = "Виділити збір червоним маячком для швидкого реагування",
                            fontFamily = Montserrat,
                            fontSize = 11.sp,
                            lineHeight = 15.sp,
                            color = RadarOrange.copy(alpha = 0.85f)
                        )
                    }
                }
            }

            state.generalError?.let { message ->
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.errorContainer,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = message,
                        color = MaterialTheme.colorScheme.onErrorContainer,
                        fontFamily = Montserrat,
                        fontSize = 13.sp,
                        modifier = Modifier.padding(12.dp)
                    )
                }
            }

            Button(
                onClick = { viewModel.submitCreateGathering(context) },
                enabled = !state.isCreating,
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(containerColor = RadarOrange),
                modifier = Modifier.fillMaxWidth().height(48.dp)
            ) {
                if (state.isCreating) {
                    CircularProgressIndicator(color = Color.White, strokeWidth = 2.dp, modifier = Modifier.size(20.dp))
                } else {
                    Text(
                        if (state.editingGatheringId != null) "Зберегти зміни" else "Опублікувати збір",
                        fontFamily = Montserrat,
                        fontWeight = FontWeight.Bold,
                        fontSize = 15.sp
                    )
                }
            }
        }
    }
}

@Composable
private fun GatheringTextField(
    label: String,
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    error: String? = null,
    minLines: Int = 1,
    number: Boolean = false,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier) {
        Text(label, fontFamily = Montserrat, fontWeight = FontWeight.SemiBold, fontSize = 13.sp, color = CharcoalDark)
        Spacer(Modifier.height(6.dp))
        OutlinedTextField(
            value = value,
            onValueChange = onValueChange,
            placeholder = { Text(placeholder, fontFamily = Montserrat, fontSize = 13.sp, color = PlaceholderSage) },
            isError = error != null,
            supportingText = error?.let { { Text(it, color = MaterialTheme.colorScheme.error) } },
            keyboardOptions = if (number) KeyboardOptions(keyboardType = KeyboardType.Number) else KeyboardOptions.Default,
            minLines = minLines,
            maxLines = if (minLines > 1) 5 else 1,
            singleLine = minLines == 1,
            shape = RoundedCornerShape(12.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedContainerColor = Color(0xFFFAFAFA),
                unfocusedContainerColor = Color(0xFFFAFAFA),
                focusedBorderColor = OliveGreen,
                unfocusedBorderColor = BorderSand
            ),
            modifier = Modifier.fillMaxWidth()
        )
    }
}