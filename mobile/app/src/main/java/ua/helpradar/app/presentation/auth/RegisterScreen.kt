package ua.helpradar.app.presentation.auth

import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Handshake
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import ua.helpradar.app.R
import ua.helpradar.app.ui.theme.*

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RegisterScreen(
    onNavigateToLogin: () -> Unit,
    onRegistrationSuccess: () -> Unit,
    viewModel: RegisterViewModel = viewModel()
) {
    val state by viewModel.uiState.collectAsState()
    var isPasswordVisible by remember { mutableStateOf(false) }
    var isConfirmPasswordVisible by remember { mutableStateOf(false) }
    var isRegionDropdownExpanded by remember { mutableStateOf(false) }
    var isCityDropdownExpanded by remember { mutableStateOf(false) }

    LaunchedEffect(state.isSuccess) {
        if (state.isSuccess) {
            onRegistrationSuccess()
        }
    }

    Scaffold(
        containerColor = DesertSand
    ) { paddingValues ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
                .padding(horizontal = 16.dp)
                .verticalScroll(rememberScrollState()),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .clickable { onNavigateToLogin() }
                        .padding(vertical = 6.dp, horizontal = 4.dp)
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "Назад",
                        tint = CharcoalDark,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "Назад",
                        fontFamily = Montserrat,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Medium,
                        color = CharcoalDark
                    )
                }
            }

            Spacer(modifier = Modifier.height(6.dp))

            AuthHeader(
                logoResId = R.drawable.logo_radar,
                title = "Приєднуйтесь до HelpRadar",
                subtitle = "Створіть обліковий запис для надання або отримання допомоги",
                subtitleHorizontalPadding = 16.dp
            )

            Spacer(modifier = Modifier.height(22.dp))

            AuthLabel("Ім'я *")
            AuthInputField(
                value = state.firstName,
                onValueChange = viewModel::onFirstNameChange,
                placeholder = "Ваше ім'я",
                errorMessage = state.firstNameError
            )

            Spacer(modifier = Modifier.height(12.dp))

            AuthLabel("Прізвище *")
            AuthInputField(
                value = state.lastName,
                onValueChange = viewModel::onLastNameChange,
                placeholder = "Ваше прізвище",
                errorMessage = state.lastNameError
            )

            Spacer(modifier = Modifier.height(12.dp))

            AuthLabel("Електронна пошта *")
            AuthInputField(
                value = state.email,
                onValueChange = viewModel::onEmailChange,
                placeholder = "you@example.com",
                keyboardType = KeyboardType.Email,
                errorMessage = state.emailError
            )

            Spacer(modifier = Modifier.height(12.dp))

            AuthLabel("Пароль *")
            AuthInputField(
                value = state.password,
                onValueChange = viewModel::onPasswordChange,
                placeholder = "Від 8 символів (літера та цифра)",
                isPassword = true,
                isPasswordVisible = isPasswordVisible,
                onTogglePassword = { isPasswordVisible = !isPasswordVisible },
                errorMessage = state.passwordError
            )

            Spacer(modifier = Modifier.height(12.dp))

            AuthLabel("Підтвердження пароля *")
            AuthInputField(
                value = state.confirmPassword,
                onValueChange = viewModel::onConfirmPasswordChange,
                placeholder = "Повторіть пароль",
                isPassword = true,
                isPasswordVisible = isConfirmPasswordVisible,
                onTogglePassword = { isConfirmPasswordVisible = !isConfirmPasswordVisible },
                errorMessage = state.confirmPasswordError
            )

            Spacer(modifier = Modifier.height(12.dp))

            AuthLabel("Область *")
            LocationDropdownField(
                value = state.region,
                placeholder = "Оберіть область",
                expanded = isRegionDropdownExpanded,
                enabled = true,
                options = regionsWithCities.keys.toList(),
                errorMessage = state.regionError,
                onExpandedChange = { isRegionDropdownExpanded = it },
                onSelect = viewModel::onRegionSelect
            )

            Spacer(modifier = Modifier.height(12.dp))

            AuthLabel("Місто або населений пункт *")
            LocationDropdownField(
                value = state.city,
                placeholder = if (state.region.isEmpty()) "Спочатку оберіть область" else "Оберіть місто",
                expanded = isCityDropdownExpanded && state.availableCities.isNotEmpty(),
                enabled = state.availableCities.isNotEmpty(),
                options = state.availableCities,
                errorMessage = state.cityError,
                onExpandedChange = {
                    if (state.availableCities.isNotEmpty()) isCityDropdownExpanded = it
                },
                onSelect = viewModel::onCitySelect
            )

            Spacer(modifier = Modifier.height(12.dp))

            AuthLabel("Номер телефону (необов'язково)")
            AuthInputField(
                value = state.phoneNumber,
                onValueChange = viewModel::onPhoneNumberChange,
                placeholder = "+380XXXXXXXXX",
                keyboardType = KeyboardType.Phone
            )

            Spacer(modifier = Modifier.height(16.dp))

            AuthLabel("Я хочу... *")
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(IntrinsicSize.Max),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                FigmaRoleCard(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight(),
                    title = "Волонтер",
                    subtitle = "Допомагати іншим",
                    isSelected = state.selectedRole == UserRole.VOLUNTEER,
                    icon = {
                        Icon(
                            imageVector = Icons.Default.Handshake,
                            contentDescription = null,
                            tint = if (state.selectedRole == UserRole.VOLUNTEER) OliveGreen else CharcoalDark,
                            modifier = Modifier.size(28.dp)
                        )
                    },
                    onClick = { viewModel.onRoleSelect(UserRole.VOLUNTEER) }
                )
                FigmaRoleCard(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight(),
                    title = "Потребую допомоги",
                    subtitle = "Отримати підтримку",
                    isSelected = state.selectedRole == UserRole.PERSON_IN_NEED,
                    icon = {
                        Icon(
                            painter = painterResource(id = R.drawable.hands_emoji),
                            contentDescription = null,
                            tint = if (state.selectedRole == UserRole.PERSON_IN_NEED) OliveGreen else CharcoalDark,
                            modifier = Modifier.size(28.dp)
                        )
                    },
                    onClick = { viewModel.onRoleSelect(UserRole.PERSON_IN_NEED) }
                )
            }

            state.roleError?.let {
                Text(
                    text = it,
                    fontFamily = Montserrat,
                    color = MaterialTheme.colorScheme.error,
                    fontSize = 12.sp,
                    modifier = Modifier.padding(top = 4.dp)
                )
            }

            Spacer(modifier = Modifier.height(14.dp))

            AuthConsentCheckbox(
                checked = state.agreedToTerms,
                label = "Я приймаю Умови використання та Політику конфіденційності",
                onCheckedChange = viewModel::onTermsChange
            )

            AuthConsentCheckbox(
                checked = state.isAgeConfirmed,
                label = "Підтверджую, що мені 18 років або більше",
                onCheckedChange = viewModel::onAgeChange
            )

            state.termsError?.let {
                Text(
                    text = it,
                    fontFamily = Montserrat,
                    color = MaterialTheme.colorScheme.error,
                    fontSize = 12.sp
                )
            }

            state.generalError?.let {
                Text(
                    text = it,
                    fontFamily = Montserrat,
                    color = MaterialTheme.colorScheme.error,
                    fontSize = 13.sp,
                    modifier = Modifier.padding(vertical = 4.dp)
                )
            }

            Spacer(modifier = Modifier.height(20.dp))

            AuthPrimaryButton(
                text = "Створити акаунт",
                isLoading = state.isLoading,
                onClick = viewModel::submitRegistration
            )

            Spacer(modifier = Modifier.height(20.dp))

            AuthSwitchPrompt(
                promptText = "Вже маєте акаунт? ",
                actionText = "Увійти",
                bottomPadding = 48.dp,
                onActionClick = onNavigateToLogin
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun LocationDropdownField(
    value: String,
    placeholder: String,
    expanded: Boolean,
    enabled: Boolean,
    options: List<String>,
    errorMessage: String?,
    onExpandedChange: (Boolean) -> Unit,
    onSelect: (String) -> Unit
) {
    ExposedDropdownMenuBox(
        expanded = expanded,
        onExpandedChange = onExpandedChange,
        modifier = Modifier.fillMaxWidth()
    ) {
        OutlinedTextField(
            value = value,
            onValueChange = {},
            readOnly = true,
            enabled = enabled,
            textStyle = TextStyle(
                fontFamily = Montserrat,
                fontSize = 15.sp,
                color = CharcoalDark
            ),
            placeholder = {
                Text(
                    text = placeholder,
                    fontFamily = Montserrat,
                    color = PlaceholderSage,
                    fontSize = 15.sp
                )
            },
            trailingIcon = {
                if (options.isNotEmpty()) {
                    ExposedDropdownMenuDefaults.TrailingIcon(expanded = expanded)
                }
            },
            isError = errorMessage != null,
            supportingText = errorMessage?.let {
                { Text(it, fontFamily = Montserrat, color = MaterialTheme.colorScheme.error) }
            },
            shape = RoundedCornerShape(12.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedContainerColor = Color.White.copy(alpha = 0.8f),
                unfocusedContainerColor = Color.White.copy(alpha = 0.8f),
                disabledContainerColor = Color.White.copy(alpha = 0.5f),
                focusedBorderColor = if (errorMessage != null) MaterialTheme.colorScheme.error else OliveGreen,
                unfocusedBorderColor = if (errorMessage != null) MaterialTheme.colorScheme.error else DeepSage.copy(alpha = 0.6f),
                focusedTextColor = CharcoalDark,
                unfocusedTextColor = CharcoalDark,
                disabledTextColor = Color.Gray
            ),
            modifier = Modifier
                .fillMaxWidth()
                .menuAnchor()
        )
        ExposedDropdownMenu(
            expanded = expanded,
            onDismissRequest = { onExpandedChange(false) }
        ) {
            options.forEach { option ->
                DropdownMenuItem(
                    text = { Text(option, fontFamily = Montserrat) },
                    onClick = {
                        onSelect(option)
                        onExpandedChange(false)
                    }
                )
            }
        }
    }
}

@Composable
private fun AuthConsentCheckbox(
    checked: Boolean,
    label: String,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onCheckedChange(!checked) }
    ) {
        Checkbox(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = CheckboxDefaults.colors(checkedColor = OliveGreen)
        )
        Text(
            text = label,
            fontFamily = Montserrat,
            fontSize = 13.sp,
            color = CharcoalDark
        )
    }
}

@Composable
private fun FigmaRoleCard(
    title: String,
    subtitle: String,
    isSelected: Boolean,
    icon: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val bgColor = if (isSelected) Color(0xFFEEF2E0) else Color.White.copy(alpha = 0.6f)
    val borderColor = if (isSelected) OliveGreen else DeepSage

    Card(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .border(width = 1.dp, color = borderColor, shape = RoundedCornerShape(12.dp))
            .clickable { onClick() },
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = bgColor),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 16.dp, horizontal = 14.dp),
            horizontalAlignment = Alignment.Start,
            verticalArrangement = Arrangement.Center
        ) {
            icon()
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = title,
                fontFamily = Montserrat,
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold,
                color = CharcoalDark
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = subtitle,
                fontFamily = Montserrat,
                fontSize = 12.sp,
                color = DeepSage
            )
        }
    }
}