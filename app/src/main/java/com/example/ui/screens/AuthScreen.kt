package com.example.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.local.FactoryType
import com.example.ui.theme.Cyan400
import com.example.ui.theme.Navy900
import com.example.ui.theme.Navy950

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AuthScreen(
    authError: String?,
    isSubmitting: Boolean,
    onClearError: () -> Unit,
    onSignIn: (email: String, password: String) -> Unit,
    onDemoSignIn: () -> Unit,
    onResetPassword: (email: String, newPassword: String, onResult: (Result<Unit>) -> Unit) -> Unit,
    onRegisterFactory: (
        factoryName: String,
        factoryType: FactoryType,
        country: String,
        address: String,
        ownerName: String,
        email: String,
        password: String,
        asSuperAdmin: Boolean,
        includeSampleData: Boolean
    ) -> Unit
) {
    var selectedTab by remember { mutableIntStateOf(0) }

    // Separate state per tab so switching tabs never mixes inputs
    var signInEmail by remember { mutableStateOf("") }
    var signInPassword by remember { mutableStateOf("") }
    var signInPasswordVisible by remember { mutableStateOf(false) }

    var factoryName by remember { mutableStateOf("") }
    var selectedFactoryType by remember { mutableStateOf(FactoryType.COMBINED) }
    var country by remember { mutableStateOf("Bangladesh") }
    var address by remember { mutableStateOf("Gazipur Industrial Zone") }
    var ownerName by remember { mutableStateOf("") }
    var regEmail by remember { mutableStateOf("") }
    var regPassword by remember { mutableStateOf("") }
    var regPasswordVisible by remember { mutableStateOf(false) }
    var asSuperAdmin by remember { mutableStateOf(false) }
    var includeSampleData by remember { mutableStateOf(false) }

    var localValidationError by remember { mutableStateOf<String?>(null) }
    var showResetDialog by remember { mutableStateOf(false) }

    val displayedError = localValidationError ?: authError

    fun submitSignIn() {
        val e = signInEmail.trim()
        val p = signInPassword.trim()
        if (e.isBlank() || p.isBlank()) {
            localValidationError = "Please enter your work email and password."
            return
        }
        localValidationError = null
        onSignIn(e, p)
    }

    fun submitRegister() {
        val f = factoryName.trim()
        val o = ownerName.trim()
        val e = regEmail.trim()
        val p = regPassword.trim()
        when {
            f.isBlank() -> localValidationError = "Please enter your Factory Name."
            o.isBlank() -> localValidationError = "Please enter Admin / Owner Full Name."
            e.isBlank() || !e.contains("@") -> localValidationError = "Please enter a valid Admin Email."
            p.length < 6 -> localValidationError = "Password must be at least 6 characters."
            else -> {
                localValidationError = null
                onRegisterFactory(
                    f,
                    selectedFactoryType,
                    country,
                    address,
                    o,
                    e,
                    p,
                    asSuperAdmin,
                    includeSampleData
                )
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .imePadding()
            .verticalScroll(rememberScrollState())
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(190.dp)
                .background(Navy950)
        ) {
            Image(
                painter = painterResource(id = R.drawable.img_smart_factory_banner_1796725983528),
                contentDescription = "MERCHAI ERP Smart Factory Banner",
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
                alpha = 0.65f
            )
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(Color.Transparent, Navy950.copy(alpha = 0.92f))
                        )
                    )
            )
            Column(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.ic_merchai_logo_1796725985274),
                        contentDescription = "MERCHAI ERP Logo",
                        modifier = Modifier
                            .size(44.dp)
                            .clip(RoundedCornerShape(12.dp))
                    )
                    Column {
                        Text(
                            text = "MERCHAI ERP",
                            style = MaterialTheme.typography.headlineLarge,
                            color = Color.White,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Smart Factory. Intelligent Management.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = Cyan400
                        )
                    }
                }
            }
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 560.dp)
                .align(Alignment.CenterHorizontally)
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            TabRow(
                selectedTabIndex = selectedTab,
                containerColor = MaterialTheme.colorScheme.surfaceVariant,
                modifier = Modifier.clip(RoundedCornerShape(12.dp))
            ) {
                Tab(
                    selected = selectedTab == 0,
                    onClick = {
                        selectedTab = 0
                        localValidationError = null
                        onClearError()
                    },
                    text = { Text("Sign In") },
                    modifier = Modifier.testTag("auth_tab_signin")
                )
                Tab(
                    selected = selectedTab == 1,
                    onClick = {
                        selectedTab = 1
                        localValidationError = null
                        onClearError()
                    },
                    text = { Text("Register Factory") },
                    modifier = Modifier.testTag("auth_tab_register")
                )
            }

            if (selectedTab == 0) {
                ElevatedCard(shape = RoundedCornerShape(16.dp)) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text("Workspace Sign In", style = MaterialTheme.typography.titleLarge)
                        OutlinedTextField(
                            value = signInEmail,
                            onValueChange = {
                                signInEmail = it
                                localValidationError = null
                                onClearError()
                            },
                            label = { Text("Work Email") },
                            leadingIcon = { Icon(Icons.Default.Email, contentDescription = null) },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(
                                keyboardType = KeyboardType.Email,
                                imeAction = ImeAction.Next
                            ),
                            modifier = Modifier.fillMaxWidth().testTag("signin_email_input")
                        )
                        OutlinedTextField(
                            value = signInPassword,
                            onValueChange = {
                                signInPassword = it
                                localValidationError = null
                                onClearError()
                            },
                            label = { Text("Password") },
                            leadingIcon = { Icon(Icons.Default.Lock, contentDescription = null) },
                            trailingIcon = {
                                IconButton(
                                    onClick = { signInPasswordVisible = !signInPasswordVisible },
                                    modifier = Modifier.testTag("signin_password_toggle")
                                ) {
                                    Icon(
                                        imageVector = if (signInPasswordVisible) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                                        contentDescription = if (signInPasswordVisible) "Hide password" else "Show password"
                                    )
                                }
                            },
                            visualTransformation = if (signInPasswordVisible) VisualTransformation.None else PasswordVisualTransformation(),
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(
                                keyboardType = KeyboardType.Password,
                                imeAction = ImeAction.Done
                            ),
                            keyboardActions = KeyboardActions(onDone = { submitSignIn() }),
                            modifier = Modifier.fillMaxWidth().testTag("signin_password_input")
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.End
                        ) {
                            TextButton(
                                onClick = { showResetDialog = true },
                                modifier = Modifier.testTag("forgot_password_button")
                            ) {
                                Text("Forgot Password?")
                            }
                        }

                        if (!displayedError.isNullOrBlank()) {
                            AuthErrorBanner(displayedError)
                        }

                        Button(
                            onClick = { submitSignIn() },
                            enabled = !isSubmitting,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(50.dp)
                                .testTag("signin_submit_button"),
                            colors = ButtonDefaults.buttonColors(containerColor = Navy900, contentColor = Color.White)
                        ) {
                            if (isSubmitting) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(20.dp),
                                    color = Color.White,
                                    strokeWidth = 2.dp
                                )
                            } else {
                                Text("Sign In to Factory ERP")
                            }
                        }

                        HorizontalDivider()

                        OutlinedButton(
                            onClick = {
                                localValidationError = null
                                onClearError()
                                onDemoSignIn()
                            },
                            enabled = !isSubmitting,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("demo_signin_button")
                        ) {
                            Icon(Icons.Default.PlayCircleOutline, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("Try Demo Factory Workspace")
                        }
                    }
                }
            } else {
                ElevatedCard(shape = RoundedCornerShape(16.dp)) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text("Provision Factory Tenant", style = MaterialTheme.typography.titleLarge)

                        OutlinedTextField(
                            value = factoryName,
                            onValueChange = {
                                factoryName = it
                                localValidationError = null
                                onClearError()
                            },
                            label = { Text("Factory Name") },
                            placeholder = { Text("e.g., Apex Knitwear Ltd.") },
                            leadingIcon = { Icon(Icons.Default.Factory, contentDescription = null) },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                            modifier = Modifier.fillMaxWidth().testTag("register_factory_name_input")
                        )

                        Text("Factory Type", style = MaterialTheme.typography.labelMedium)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            FactoryType.entries.forEach { type ->
                                FilterChip(
                                    selected = selectedFactoryType == type,
                                    onClick = { selectedFactoryType = type },
                                    label = { Text(type.label.substringBefore(" ")) }
                                )
                            }
                        }

                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            OutlinedTextField(
                                value = country,
                                onValueChange = { country = it },
                                label = { Text("Country") },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                                modifier = Modifier.weight(1f)
                            )
                            OutlinedTextField(
                                value = address,
                                onValueChange = { address = it },
                                label = { Text("Industrial Zone") },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                                modifier = Modifier.weight(1f)
                            )
                        }

                        HorizontalDivider()

                        OutlinedTextField(
                            value = ownerName,
                            onValueChange = {
                                ownerName = it
                                localValidationError = null
                                onClearError()
                            },
                            label = { Text("Admin / Owner Full Name") },
                            leadingIcon = { Icon(Icons.Default.Person, contentDescription = null) },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                            modifier = Modifier.fillMaxWidth().testTag("register_owner_name_input")
                        )
                        OutlinedTextField(
                            value = regEmail,
                            onValueChange = {
                                regEmail = it
                                localValidationError = null
                                onClearError()
                            },
                            label = { Text("Admin Email") },
                            leadingIcon = { Icon(Icons.Default.Email, contentDescription = null) },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(
                                keyboardType = KeyboardType.Email,
                                imeAction = ImeAction.Next
                            ),
                            modifier = Modifier.fillMaxWidth().testTag("register_email_input")
                        )
                        OutlinedTextField(
                            value = regPassword,
                            onValueChange = {
                                regPassword = it
                                localValidationError = null
                                onClearError()
                            },
                            label = { Text("Password (6+ chars)") },
                            leadingIcon = { Icon(Icons.Default.Lock, contentDescription = null) },
                            trailingIcon = {
                                IconButton(
                                    onClick = { regPasswordVisible = !regPasswordVisible },
                                    modifier = Modifier.testTag("register_password_toggle")
                                ) {
                                    Icon(
                                        imageVector = if (regPasswordVisible) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                                        contentDescription = if (regPasswordVisible) "Hide password" else "Show password"
                                    )
                                }
                            },
                            visualTransformation = if (regPasswordVisible) VisualTransformation.None else PasswordVisualTransformation(),
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(
                                keyboardType = KeyboardType.Password,
                                imeAction = ImeAction.Done
                            ),
                            keyboardActions = KeyboardActions(onDone = { submitRegister() }),
                            modifier = Modifier.fillMaxWidth().testTag("register_password_input")
                        )

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Checkbox(
                                checked = asSuperAdmin,
                                onCheckedChange = { asSuperAdmin = it }
                            )
                            Text(
                                "Provision as Super Admin (enables Platform Admin Console)",
                                style = MaterialTheme.typography.bodyMedium
                            )
                        }

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Checkbox(
                                checked = includeSampleData,
                                onCheckedChange = { includeSampleData = it },
                                modifier = Modifier.testTag("register_sample_checkbox")
                            )
                            Text(
                                "Include labeled sample garments dataset for evaluation",
                                style = MaterialTheme.typography.bodyMedium
                            )
                        }

                        if (!displayedError.isNullOrBlank()) {
                            AuthErrorBanner(displayedError)
                        }

                        Button(
                            onClick = { submitRegister() },
                            enabled = !isSubmitting,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(50.dp)
                                .testTag("register_submit_button"),
                            colors = ButtonDefaults.buttonColors(containerColor = Navy900, contentColor = Color.White)
                        ) {
                            if (isSubmitting) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(20.dp),
                                    color = Color.White,
                                    strokeWidth = 2.dp
                                )
                            } else {
                                Text("Create Factory Workspace")
                            }
                        }
                    }
                }
            }
        }
    }

    if (showResetDialog) {
        var resetEmail by remember { mutableStateOf(signInEmail) }
        var newPass by remember { mutableStateOf("") }
        var confirmPass by remember { mutableStateOf("") }
        var showPass by remember { mutableStateOf(false) }
        var resetError by remember { mutableStateOf<String?>(null) }
        var resetting by remember { mutableStateOf(false) }

        AlertDialog(
            onDismissRequest = { if (!resetting) showResetDialog = false },
            title = { Text("Reset Account Password") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        "Enter your registered email address and choose a new password (6+ characters).",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedTextField(
                        value = resetEmail,
                        onValueChange = { resetEmail = it; resetError = null },
                        label = { Text("Registered Email") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                        modifier = Modifier.fillMaxWidth().testTag("reset_email_input")
                    )
                    OutlinedTextField(
                        value = newPass,
                        onValueChange = { newPass = it; resetError = null },
                        label = { Text("New Password (6+ chars)") },
                        trailingIcon = {
                            IconButton(onClick = { showPass = !showPass }) {
                                Icon(
                                    if (showPass) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                                    contentDescription = if (showPass) "Hide password" else "Show password"
                                )
                            }
                        },
                        visualTransformation = if (showPass) VisualTransformation.None else PasswordVisualTransformation(),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("reset_new_password_input")
                    )
                    OutlinedTextField(
                        value = confirmPass,
                        onValueChange = { confirmPass = it; resetError = null },
                        label = { Text("Confirm New Password") },
                        visualTransformation = if (showPass) VisualTransformation.None else PasswordVisualTransformation(),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("reset_confirm_password_input")
                    )
                    if (!resetError.isNullOrBlank()) {
                        AuthErrorBanner(resetError!!)
                    }
                }
            },
            confirmButton = {
                Button(
                    enabled = !resetting,
                    onClick = {
                        val cleanEmail = resetEmail.trim()
                        val cleanNew = newPass.trim()
                        val cleanConfirm = confirmPass.trim()
                        when {
                            cleanEmail.isBlank() || !cleanEmail.contains("@") ->
                                resetError = "Enter a valid registered email."
                            cleanNew.length < 6 ->
                                resetError = "Password must be at least 6 characters."
                            cleanNew != cleanConfirm ->
                                resetError = "Passwords do not match."
                            else -> {
                                resetting = true
                                onResetPassword(cleanEmail, cleanNew) { result ->
                                    resetting = false
                                    result.fold(
                                        onSuccess = {
                                            signInEmail = cleanEmail
                                            signInPassword = ""
                                            showResetDialog = false
                                        },
                                        onFailure = { err ->
                                            resetError = err.message ?: "Reset failed"
                                        }
                                    )
                                }
                            }
                        }
                    },
                    modifier = Modifier.testTag("reset_submit_button")
                ) {
                    Text(if (resetting) "Updating..." else "Update Password")
                }
            },
            dismissButton = {
                TextButton(
                    enabled = !resetting,
                    onClick = { showResetDialog = false }
                ) {
                    Text("Cancel")
                }
            }
        )
    }
}

@Composable
private fun AuthErrorBanner(message: String) {
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.error.copy(alpha = 0.12f)),
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier.fillMaxWidth().testTag("auth_error_banner")
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(Icons.Default.ErrorOutline, contentDescription = "Error", tint = MaterialTheme.colorScheme.error)
            Text(message, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium)
        }
    }
}
