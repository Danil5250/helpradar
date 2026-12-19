package ua.helpradar.app.presentation.gatherings

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ua.helpradar.app.R
import ua.helpradar.app.presentation.common.UrgentOptionCard
import ua.helpradar.app.ui.theme.*
import ua.helpradar.app.util.CategoryLocalization
import ua.helpradar.app.util.UiText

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

    val isCategoryRequiredError =
        state.generalError == UiText.StringResource(R.string.gathering_error_category_required)

    Scaffold(
        containerColor = DesertSand,
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        stringResource(
                            if (state.editingGatheringId != null) R.string.gathering_edit_title
                            else R.string.gathering_create_title
                        ),
                        fontFamily = KharkivTone,
                        fontSize = 20.sp,
                        color = CharcoalDark
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onNavigateBack) {
                        Icon(
                            Icons.Default.Close,
                            contentDescription = stringResource(R.string.common_back),
                            tint = CharcoalDark
                        )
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
                label = stringResource(R.string.gathering_field_title),
                value = state.createTitle,
                onValueChange = viewModel::onCreateTitleChange,
                placeholder = stringResource(R.string.gathering_field_title_placeholder),
                error = state.createTitleError?.asString()
            )
            GatheringTextField(
                label = stringResource(R.string.gathering_field_description),
                value = state.createDescription,
                onValueChange = viewModel::onCreateDescriptionChange,
                placeholder = stringResource(R.string.gathering_field_description_placeholder),
                minLines = 3
            )
            GatheringTextField(
                label = stringResource(R.string.gathering_field_who),
                value = state.createWhoNeedsHelp,
                onValueChange = viewModel::onCreateWhoNeedsHelpChange,
                placeholder = stringResource(R.string.gathering_field_who_placeholder),
                minLines = 2
            )
            GatheringTextField(
                label = stringResource(R.string.gathering_field_where),
                value = state.createWhereSpent,
                onValueChange = viewModel::onCreateWhereSpentChange,
                placeholder = stringResource(R.string.gathering_field_where_placeholder),
                minLines = 2
            )
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxWidth()) {
                GatheringTextField(
                    label = stringResource(R.string.gathering_field_goal),
                    value = state.createTargetAmount,
                    onValueChange = viewModel::onCreateTargetAmountChange,
                    placeholder = "100000",
                    error = state.createTargetAmountError?.asString(),
                    number = true,
                    modifier = Modifier.weight(1f)
                )
                GatheringTextField(
                    label = stringResource(R.string.gathering_field_collected),
                    value = state.createCollectedAmount,
                    onValueChange = viewModel::onCreateCollectedAmountChange,
                    placeholder = "0",
                    number = true,
                    modifier = Modifier.weight(1f)
                )
            }
            GatheringTextField(
                label = stringResource(R.string.gathering_field_jar),
                value = state.createJarUrl,
                onValueChange = viewModel::onCreateJarUrlChange,
                placeholder = stringResource(R.string.gathering_field_jar_placeholder),
                error = state.createJarUrlError?.asString()
            )

            Column(modifier = Modifier.fillMaxWidth()) {
                Text(
                    text = stringResource(R.string.request_category_label),
                    fontFamily = Montserrat,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 13.sp,
                    color = CharcoalDark
                )
                Spacer(Modifier.height(6.dp))
                ExposedDropdownMenuBox(
                    expanded = isCategoryDropdownExpanded,
                    onExpandedChange = { isCategoryDropdownExpanded = !isCategoryDropdownExpanded },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    val matchedCategory = state.categories.firstOrNull { it.id == state.createCategoryId }
                    val categoryDisplay = if (matchedCategory != null) {
                        CategoryLocalization.localize(matchedCategory.name, matchedCategory.id)
                    } else {
                        CategoryLocalization.localize(state.createCategory, state.createCategoryId)
                    }

                    OutlinedTextField(
                        value = categoryDisplay,
                        onValueChange = {},
                        readOnly = true,
                        singleLine = true,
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
                                CircularProgressIndicator(
                                    modifier = Modifier.size(18.dp),
                                    strokeWidth = 2.dp,
                                    color = OliveGreen
                                )
                            } else {
                                ExposedDropdownMenuDefaults.TrailingIcon(expanded = isCategoryDropdownExpanded)
                            }
                        },
                        isError = isCategoryRequiredError,
                        supportingText = if (isCategoryRequiredError) {
                            {
                                Text(
                                    text = stringResource(R.string.gathering_error_category_required),
                                    fontFamily = Montserrat,
                                    color = MaterialTheme.colorScheme.error
                                )
                            }
                        } else null,
                        shape = RoundedCornerShape(12.dp),
                        colors = gatheringFieldColors(),
                        modifier = Modifier
                            .fillMaxWidth()
                            .menuAnchor(ExposedDropdownMenuAnchorType.PrimaryNotEditable)
                    )
                    ExposedDropdownMenu(
                        expanded = isCategoryDropdownExpanded,
                        onDismissRequest = { isCategoryDropdownExpanded = false },
                        containerColor = GatheringFieldBg,
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        state.categories.forEach { category ->
                            val isSelected = category.id == state.createCategoryId
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        text = CategoryLocalization.localize(category.name, category.id),
                                        fontFamily = Montserrat,
                                        fontSize = 14.sp,
                                        fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                                        color = if (isSelected) OliveGreen else CharcoalDark
                                    )
                                },
                                trailingIcon = if (isSelected) {
                                    {
                                        Icon(
                                            imageVector = Icons.Default.Check,
                                            contentDescription = null,
                                            tint = OliveGreen,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                } else null,
                                onClick = {
                                    viewModel.onCreateCategorySelect(category)
                                    isCategoryDropdownExpanded = false
                                }
                            )
                        }
                    }
                }
            }

            GatheringPhotoPickerSection(
                existingPhotos = state.createExistingPhotos,
                selectedPhotos = state.createSelectedPhotos,
                enabled = !state.isCreating,
                error = state.createPhotoError?.asString(),
                onAddClick = {
                    photoPickerLauncher.launch(
                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                    )
                },
                onRemoveExisting = viewModel::onRemoveExistingCreatePhoto,
                onRemoveSelected = viewModel::onRemoveCreatePhoto
            )

            UrgentOptionCard(
                title = stringResource(R.string.gathering_urgent_title),
                subtitle = stringResource(R.string.gathering_urgent_subtitle),
                checked = state.createIsUrgent,
                onCheckedChange = viewModel::onCreateIsUrgentChange
            )

            state.generalError?.let { message ->
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.errorContainer,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = message.asString(),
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
                        stringResource(
                            if (state.editingGatheringId != null) R.string.common_save_changes
                            else R.string.gathering_publish_button
                        ),
                        fontFamily = Montserrat,
                        fontWeight = FontWeight.Bold,
                        fontSize = 15.sp
                    )
                }
            }
        }
    }
}

private val GatheringFieldBg = Color(0xFFFAFAFA)

@Composable
private fun gatheringFieldColors() = OutlinedTextFieldDefaults.colors(
    focusedContainerColor = GatheringFieldBg,
    unfocusedContainerColor = GatheringFieldBg,
    errorContainerColor = GatheringFieldBg,
    focusedBorderColor = OliveGreen,
    unfocusedBorderColor = BorderSand,
    focusedTextColor = CharcoalDark,
    unfocusedTextColor = CharcoalDark,
    focusedTrailingIconColor = OliveGreen,
    unfocusedTrailingIconColor = DeepSage,
    errorTrailingIconColor = MaterialTheme.colorScheme.error
)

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
            textStyle = TextStyle(fontFamily = Montserrat, fontSize = 14.sp, color = CharcoalDark),
            placeholder = { Text(placeholder, fontFamily = Montserrat, fontSize = 13.sp, color = PlaceholderSage) },
            isError = error != null,
            supportingText = error?.let { { Text(it, fontFamily = Montserrat, color = MaterialTheme.colorScheme.error) } },
            keyboardOptions = if (number) KeyboardOptions(keyboardType = KeyboardType.Number) else KeyboardOptions.Default,
            minLines = minLines,
            maxLines = if (minLines > 1) 5 else 1,
            singleLine = minLines == 1,
            shape = RoundedCornerShape(12.dp),
            colors = gatheringFieldColors(),
            modifier = Modifier.fillMaxWidth()
        )
    }
}
