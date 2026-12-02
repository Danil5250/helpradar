package ua.helpradar.app.presentation.auth

import androidx.compose.foundation.Image
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Handshake
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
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
            // Верхній рядок з кнопкою "← Назад" як у макеті Figma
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

            Image(
                painter = painterResource(id = R.drawable.logo_radar),
                contentDescription = "HelpRadar Logo",
                modifier = Modifier
                    .size(56.dp)
                    .clip(RoundedCornerShape(14.dp))
            )

            Spacer(modifier = Modifier.height(14.dp))

            Text(
                text = "Приєднуйтесь до HelpRadar",
                fontFamily = KharkivTone,
                fontSize = 24.sp,
                lineHeight = 32.sp,
                fontWeight = FontWeight.Bold,
                color = CharcoalDark,
                textAlign = TextAlign.Center
            )

            Spacer(modifier = Modifier.height(6.dp))

            Text(
                text = "Створіть обліковий запис для надання або отримання допомоги",
                fontFamily = Montserrat,
                fontSize = 14.sp,
                lineHeight = 20.sp,
                color = DeepSage,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(horizontal = 16.dp)
            )

            Spacer(modifier = Modifier.height(22.dp))

            // Поле 1: Ім'я
            CustomLabel("Ім'я *")
            CustomInputField(
                value = state.firstName,
                onValueChange = viewModel::onFirstNameChange,
                placeholder = "Ваше ім'я",
                errorMessage = state.firstNameError
            )

            Spacer(modifier = Modifier.height(12.dp))

            // Поле 2: Прізвище
            CustomLabel("Прізвище *")
            CustomInputField(
                value = state.lastName,
                onValueChange = viewModel::onLastNameChange,
                placeholder = "Ваше прізвище",
                errorMessage = state.lastNameError
            )

            Spacer(modifier = Modifier.height(12.dp))

            // Поле 3: Email
            CustomLabel("Електронна пошта *")
            CustomInputField(
                value = state.email,
                onValueChange = viewModel::onEmailChange,
                placeholder = "you@example.com",
                keyboardType = KeyboardType.Email,
                errorMessage = state.emailError
            )

            Spacer(modifier = Modifier.height(12.dp))

            // Поле 4: Пароль
            CustomLabel("Пароль *")
            CustomInputField(
                value = state.password,
                onValueChange = viewModel::onPasswordChange,
                placeholder = "Від 8 символів (літера та цифра)",
                isPassword = true,
                isPasswordVisible = isPasswordVisible,
                onTogglePassword = { isPasswordVisible = !isPasswordVisible },
                errorMessage = state.passwordError
            )

            Spacer(modifier = Modifier.height(12.dp))

            // Поле 5: Підтвердження пароля
            CustomLabel("Підтвердження пароля *")
            CustomInputField(
                value = state.confirmPassword,
                onValueChange = viewModel::onConfirmPasswordChange,
                placeholder = "Повторіть пароль",
                isPassword = true,
                isPasswordVisible = isConfirmPasswordVisible,
                onTogglePassword = { isConfirmPasswordVisible = !isConfirmPasswordVisible },
                errorMessage = state.confirmPasswordError
            )

            Spacer(modifier = Modifier.height(12.dp))

            // Поле 6: Область (Dropdown)
            CustomLabel("Область *")
            ExposedDropdownMenuBox(
                expanded = isRegionDropdownExpanded,
                onExpandedChange = { isRegionDropdownExpanded = !isRegionDropdownExpanded },
                modifier = Modifier.fillMaxWidth()
            ) {
                OutlinedTextField(
                    value = state.region,
                    onValueChange = {},
                    readOnly = true,
                    textStyle = TextStyle(
                        fontFamily = Montserrat,
                        fontSize = 15.sp,
                        color = CharcoalDark
                    ),
                    placeholder = {
                        Text(
                            text = "Оберіть область",
                            fontFamily = Montserrat,
                            color = PlaceholderSage,
                            fontSize = 15.sp
                        )
                    },
                    trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = isRegionDropdownExpanded) },
                    isError = state.regionError != null,
                    supportingText = state.regionError?.let {
                        { Text(it, fontFamily = Montserrat, color = MaterialTheme.colorScheme.error) }
                    },
                    shape = RoundedCornerShape(12.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = Color.White.copy(alpha = 0.8f),
                        unfocusedContainerColor = Color.White.copy(alpha = 0.8f),
                        focusedBorderColor = if (state.regionError != null) MaterialTheme.colorScheme.error else OliveGreen,
                        unfocusedBorderColor = if (state.regionError != null) MaterialTheme.colorScheme.error else DeepSage.copy(alpha = 0.6f),
                        focusedTextColor = CharcoalDark,
                        unfocusedTextColor = CharcoalDark
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .menuAnchor()
                )
                ExposedDropdownMenu(
                    expanded = isRegionDropdownExpanded,
                    onDismissRequest = { isRegionDropdownExpanded = false }
                ) {
                    regionsWithCities.keys.forEach { regionName ->
                        DropdownMenuItem(
                            text = { Text(regionName, fontFamily = Montserrat) },
                            onClick = {
                                viewModel.onRegionSelect(regionName)
                                isRegionDropdownExpanded = false
                            }
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Поле 7: Місто (Dropdown)
            CustomLabel("Місто або населений пункт *")
            ExposedDropdownMenuBox(
                expanded = isCityDropdownExpanded && state.availableCities.isNotEmpty(),
                onExpandedChange = {
                    if (state.availableCities.isNotEmpty()) {
                        isCityDropdownExpanded = !isCityDropdownExpanded
                    }
                },
                modifier = Modifier.fillMaxWidth()
            ) {
                OutlinedTextField(
                    value = state.city,
                    onValueChange = {},
                    readOnly = true,
                    textStyle = TextStyle(
                        fontFamily = Montserrat,
                        fontSize = 15.sp,
                        color = CharcoalDark
                    ),
                    placeholder = {
                        Text(
                            text = if (state.region.isEmpty()) "Спочатку оберіть область" else "Оберіть місто",
                            fontFamily = Montserrat,
                            color = PlaceholderSage,
                            fontSize = 15.sp
                        )
                    },
                    trailingIcon = {
                        if (state.availableCities.isNotEmpty()) {
                            ExposedDropdownMenuDefaults.TrailingIcon(expanded = isCityDropdownExpanded)
                        }
                    },
                    enabled = state.availableCities.isNotEmpty(),
                    isError = state.cityError != null,
                    supportingText = state.cityError?.let {
                        { Text(it, fontFamily = Montserrat, color = MaterialTheme.colorScheme.error) }
                    },
                    shape = RoundedCornerShape(12.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = Color.White.copy(alpha = 0.8f),
                        unfocusedContainerColor = Color.White.copy(alpha = 0.8f),
                        disabledContainerColor = Color.White.copy(alpha = 0.5f),
                        focusedBorderColor = if (state.cityError != null) MaterialTheme.colorScheme.error else OliveGreen,
                        unfocusedBorderColor = if (state.cityError != null) MaterialTheme.colorScheme.error else DeepSage.copy(alpha = 0.6f),
                        focusedTextColor = CharcoalDark,
                        unfocusedTextColor = CharcoalDark,
                        disabledTextColor = Color.Gray
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .menuAnchor()
                )
                ExposedDropdownMenu(
                    expanded = isCityDropdownExpanded && state.availableCities.isNotEmpty(),
                    onDismissRequest = { isCityDropdownExpanded = false }
                ) {
                    state.availableCities.forEach { cityName ->
                        DropdownMenuItem(
                            text = { Text(cityName, fontFamily = Montserrat) },
                            onClick = {
                                viewModel.onCitySelect(cityName)
                                isCityDropdownExpanded = false
                            }
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Поле 8: Номер телефону
            CustomLabel("Номер телефону (необов'язково)")
            CustomInputField(
                value = state.phoneNumber,
                onValueChange = viewModel::onPhoneNumberChange,
                placeholder = "+380XXXXXXXXX",
                keyboardType = KeyboardType.Phone
            )

            Spacer(modifier = Modifier.height(16.dp))

            // Блок вибору ролі "Я хочу... *"
            CustomLabel("Я хочу... *")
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

            // Чекбокси (тексти як у Figma)
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { viewModel.onTermsChange(!state.agreedToTerms) }
            ) {
                Checkbox(
                    checked = state.agreedToTerms,
                    onCheckedChange = viewModel::onTermsChange,
                    colors = CheckboxDefaults.colors(checkedColor = OliveGreen)
                )
                Text(
                    text = "Я приймаю Умови використання та Політику конфіденційності",
                    fontFamily = Montserrat,
                    fontSize = 13.sp,
                    color = CharcoalDark
                )
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { viewModel.onAgeChange(!state.isAgeConfirmed) }
            ) {
                Checkbox(
                    checked = state.isAgeConfirmed,
                    onCheckedChange = viewModel::onAgeChange,
                    colors = CheckboxDefaults.colors(checkedColor = OliveGreen)
                )
                Text(
                    text = "Підтверджую, що мені 18 років або більше",
                    fontFamily = Montserrat,
                    fontSize = 13.sp,
                    color = CharcoalDark
                )
            }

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

            // Pill-кнопка створення акаунта (radius 9999px)
            Button(
                onClick = viewModel::submitRegistration,
                enabled = !state.isLoading,
                colors = ButtonDefaults.buttonColors(containerColor = OliveGreen),
                shape = CircleShape,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .shadow(elevation = 2.dp, shape = CircleShape)
            ) {
                if (state.isLoading) {
                    CircularProgressIndicator(color = Color.White, modifier = Modifier.size(24.dp))
                } else {
                    Text(
                        text = "Створити акаунт",
                        fontFamily = Montserrat,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color.White
                    )
                }
            }

            Spacer(modifier = Modifier.height(20.dp))

            Row(
                modifier = Modifier.padding(bottom = 48.dp),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Вже маєте акаунт? ",
                    fontFamily = Montserrat,
                    color = DeepSage,
                    fontSize = 14.sp
                )
                Text(
                    text = "Увійти",
                    fontFamily = Montserrat,
                    color = OliveGreen,
                    fontWeight = FontWeight.Bold,
                    fontSize = 14.sp,
                    textDecoration = TextDecoration.Underline,
                    modifier = Modifier.clickable { onNavigateToLogin() }
                )
            }
        }
    }
}

@Composable
private fun CustomLabel(text: String) {
    Text(
        text = text,
        fontFamily = Montserrat,
        fontSize = 14.sp,
        fontWeight = FontWeight.Medium,
        color = CharcoalDark,
        modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = 6.dp)
    )
}

@Composable
private fun CustomInputField(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    errorMessage: String? = null,
    isPassword: Boolean = false,
    isPasswordVisible: Boolean = false,
    onTogglePassword: (() -> Unit)? = null,
    keyboardType: KeyboardType = KeyboardType.Text
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        OutlinedTextField(
            value = value,
            onValueChange = onValueChange,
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
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Normal
                )
            },
            singleLine = true,
            visualTransformation = if (isPassword && !isPasswordVisible) PasswordVisualTransformation() else VisualTransformation.None,
            trailingIcon = if (isPassword && onTogglePassword != null) {
                {
                    IconButton(onClick = onTogglePassword) {
                        Icon(
                            imageVector = if (isPasswordVisible) Icons.Default.Visibility else Icons.Default.VisibilityOff,
                            contentDescription = null,
                            tint = DeepSage
                        )
                    }
                }
            } else null,
            keyboardOptions = KeyboardOptions(keyboardType = keyboardType),
            shape = RoundedCornerShape(12.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedContainerColor = Color.White.copy(alpha = 0.8f),
                unfocusedContainerColor = Color.White.copy(alpha = 0.8f),
                focusedBorderColor = if (errorMessage != null) MaterialTheme.colorScheme.error else OliveGreen,
                unfocusedBorderColor = if (errorMessage != null) MaterialTheme.colorScheme.error else DeepSage.copy(alpha = 0.6f),
                focusedTextColor = CharcoalDark,
                unfocusedTextColor = CharcoalDark
            ),
            modifier = Modifier.fillMaxWidth()
        )
        if (errorMessage != null) {
            Text(
                text = errorMessage,
                fontFamily = Montserrat,
                color = MaterialTheme.colorScheme.error,
                fontSize = 12.sp,
                modifier = Modifier.padding(start = 6.dp, top = 2.dp)
            )
        }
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