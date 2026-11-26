package com.example.ui.screens

import android.util.Patterns
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material.icons.outlined.Email
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ui.theme.AmberWarning
import com.example.ui.theme.ChispaRed
import com.example.ui.theme.CrispWhite
import com.example.ui.theme.CrimsonError
import com.example.ui.theme.NoirBorder
import com.example.ui.theme.NoirSurface
import com.example.ui.theme.NoirSurfaceElevated
import com.example.ui.theme.NoirSurfaceGlass
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.SilverMuted
import com.example.ui.theme.SlateDim
import com.example.ui.theme.VipGold

enum class AuthMode(val label: String) {
    LOGIN("Iniciar sesión"),
    REGISTER("Registrarse")
}

@Composable
fun AuthScreen(
    isSignedIn: Boolean,
    isAuthBusy: Boolean,
    authMessage: String?,
    onGoogleSignInClick: () -> Unit,
    onContinueAsGuest: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onBack)

    LaunchedEffect(isSignedIn) {
        if (isSignedIn) {
            onBack()
        }
    }

    var mode by rememberSaveable { mutableStateOf(AuthMode.LOGIN) }
    var fullName by rememberSaveable { mutableStateOf("") }
    var email by rememberSaveable { mutableStateOf("") }
    var password by rememberSaveable { mutableStateOf("") }
    var confirmPassword by rememberSaveable { mutableStateOf("") }
    var passwordVisible by rememberSaveable { mutableStateOf(false) }
    var confirmVisible by rememberSaveable { mutableStateOf(false) }

    var nameError by remember { mutableStateOf<String?>(null) }
    var emailError by remember { mutableStateOf<String?>(null) }
    var passwordError by remember { mutableStateOf<String?>(null) }
    var confirmError by remember { mutableStateOf<String?>(null) }
    var emailConsoleNotice by remember { mutableStateOf<String?>(null) }

    val focusManager = LocalFocusManager.current

    fun validateAndSubmitEmailForm() {
        focusManager.clearFocus()
        val trimmedName = fullName.trim()
        val trimmedEmail = email.trim()

        nameError = if (mode == AuthMode.REGISTER && trimmedName.length < 2) {
            "Introduce tu nombre (mínimo 2 caracteres)."
        } else null

        emailError = when {
            trimmedEmail.isBlank() -> "Introduce tu correo electrónico."
            !Patterns.EMAIL_ADDRESS.matcher(trimmedEmail).matches() -> "El formato del correo no es válido."
            else -> null
        }

        passwordError = when {
            password.isBlank() -> "Introduce tu contraseña."
            password.length < 6 -> "La contraseña debe tener al menos 6 caracteres."
            else -> null
        }

        confirmError = if (mode == AuthMode.REGISTER && confirmPassword != password) {
            "Las contraseñas no coinciden."
        } else null

        val hasError = nameError != null || emailError != null || passwordError != null || confirmError != null
        emailConsoleNotice = if (!hasError) {
            "El acceso por correo y contraseña requiere activar el proveedor Email/Password en Firebase Console (Authentication → Sign-in method). Puedes entrar al instante usando el botón «Acceder con Google»."
        } else {
            null
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(ObsidianBg)
            .testTag("auth_screen")
    ) {
        // Atmospheric Cinema Poster Backdrop + Crimson Radial Glow
        Image(
            painter = painterResource(id = R.drawable.img_poster_cenizas),
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .fillMaxSize()
                .alpha(0.24f)
        )
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        listOf(
                            ObsidianBg.copy(alpha = 0.72f),
                            ObsidianBg.copy(alpha = 0.88f),
                            ObsidianBg
                        )
                    )
                )
                .drawBehind {
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(
                                ChispaRed.copy(alpha = 0.24f),
                                Color.Transparent
                            ),
                            center = Offset(size.width * 0.5f, size.height * 0.14f),
                            radius = size.minDimension * 0.75f
                        ),
                        center = Offset(size.width * 0.5f, size.height * 0.14f),
                        radius = size.minDimension * 0.75f
                    )
                }
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 14.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Top Bar
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = onBack,
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(NoirSurfaceGlass)
                        .testTag("auth_back_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "Volver",
                        tint = CrispWhite
                    )
                }

                Surface(
                    color = NoirSurfaceGlass,
                    border = BorderStroke(1.dp, NoirBorder),
                    shape = RoundedCornerShape(50)
                ) {
                    Text(
                        text = "Acceso seguro · CHISPA",
                        style = MaterialTheme.typography.labelSmall,
                        color = SilverMuted,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                    )
                }
            }

            Spacer(Modifier.height(18.dp))

            // Brand Crest + Headline
            Surface(
                color = ChispaRed,
                shape = RoundedCornerShape(16.dp),
                shadowElevation = 12.dp,
                modifier = Modifier.size(56.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Filled.Bolt,
                        contentDescription = null,
                        tint = CrispWhite,
                        modifier = Modifier.size(34.dp)
                    )
                }
            }

            Spacer(Modifier.height(12.dp))

            Text(
                text = "CHISPA",
                style = MaterialTheme.typography.displayMedium,
                color = CrispWhite,
                fontWeight = FontWeight.ExtraBold
            )
            Text(
                text = "Microdramas verticales. Sincroniza tu lista, historial y pase VIP.",
                style = MaterialTheme.typography.bodyMedium,
                color = SilverMuted,
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .widthIn(max = 360.dp)
                    .padding(top = 4.dp)
            )

            Spacer(Modifier.height(22.dp))

            // Main Glassmorphic Dark Auth Card
            Surface(
                color = NoirSurface.copy(alpha = 0.94f),
                shape = MaterialTheme.shapes.large,
                border = BorderStroke(1.dp, NoirBorder),
                tonalElevation = 6.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 460.dp)
            ) {
                Column(
                    modifier = Modifier.padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    // Mode Switcher: Login / Register
                    Surface(
                        color = ObsidianBg,
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, NoirBorder),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(4.dp),
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            AuthMode.entries.forEach { tab ->
                                val selected = mode == tab
                                val tag = if (tab == AuthMode.LOGIN) "auth_mode_login" else "auth_mode_register"
                                Surface(
                                    color = if (selected) ChispaRed else Color.Transparent,
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(44.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .clickable {
                                            mode = tab
                                            nameError = null
                                            emailError = null
                                            passwordError = null
                                            confirmError = null
                                            emailConsoleNotice = null
                                        }
                                        .testTag(tag)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Text(
                                            text = tab.label,
                                            style = MaterialTheme.typography.labelLarge,
                                            color = if (selected) CrispWhite else SilverMuted,
                                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // Register-only Full Name Field
                    AnimatedVisibility(visible = mode == AuthMode.REGISTER) {
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            OutlinedTextField(
                                value = fullName,
                                onValueChange = {
                                    fullName = it
                                    nameError = null
                                },
                                label = { Text("Nombre completo") },
                                placeholder = { Text("Elena Valmont") },
                                leadingIcon = {
                                    Icon(Icons.Outlined.Person, contentDescription = null, tint = SilverMuted)
                                },
                                singleLine = true,
                                isError = nameError != null,
                                keyboardOptions = KeyboardOptions(
                                    keyboardType = KeyboardType.Text,
                                    imeAction = ImeAction.Next
                                ),
                                colors = chispaAuthFieldColors(),
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("auth_name_input")
                            )
                            if (nameError != null) {
                                Text(nameError!!, style = MaterialTheme.typography.labelSmall, color = CrimsonError)
                            }
                        }
                    }

                    // Email Field
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        OutlinedTextField(
                            value = email,
                            onValueChange = {
                                email = it
                                emailError = null
                                emailConsoleNotice = null
                            },
                            label = { Text("Correo electrónico") },
                            placeholder = { Text("nombre@correo.com") },
                            leadingIcon = {
                                Icon(Icons.Outlined.Email, contentDescription = null, tint = SilverMuted)
                            },
                            singleLine = true,
                            isError = emailError != null,
                            keyboardOptions = KeyboardOptions(
                                keyboardType = KeyboardType.Email,
                                imeAction = ImeAction.Next
                            ),
                            colors = chispaAuthFieldColors(),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("auth_email_input")
                        )
                        if (emailError != null) {
                            Text(emailError!!, style = MaterialTheme.typography.labelSmall, color = CrimsonError)
                        }
                    }

                    // Password Field
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        OutlinedTextField(
                            value = password,
                            onValueChange = {
                                password = it
                                passwordError = null
                                emailConsoleNotice = null
                            },
                            label = { Text("Contraseña") },
                            placeholder = { Text("Mínimo 6 caracteres") },
                            leadingIcon = {
                                Icon(Icons.Outlined.Lock, contentDescription = null, tint = SilverMuted)
                            },
                            trailingIcon = {
                                IconButton(
                                    onClick = { passwordVisible = !passwordVisible },
                                    modifier = Modifier.testTag("auth_password_toggle")
                                ) {
                                    Icon(
                                        imageVector = if (passwordVisible) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
                                        contentDescription = if (passwordVisible) "Ocultar contraseña" else "Mostrar contraseña",
                                        tint = SilverMuted
                                    )
                                }
                            },
                            visualTransformation = if (passwordVisible) VisualTransformation.None else PasswordVisualTransformation(),
                            singleLine = true,
                            isError = passwordError != null,
                            keyboardOptions = KeyboardOptions(
                                keyboardType = KeyboardType.Password,
                                imeAction = if (mode == AuthMode.LOGIN) ImeAction.Done else ImeAction.Next
                            ),
                            keyboardActions = KeyboardActions(
                                onDone = {
                                    if (mode == AuthMode.LOGIN) validateAndSubmitEmailForm()
                                }
                            ),
                            colors = chispaAuthFieldColors(),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("auth_password_input")
                        )
                        if (passwordError != null) {
                            Text(passwordError!!, style = MaterialTheme.typography.labelSmall, color = CrimsonError)
                        }
                    }

                    // Register-only Confirm Password Field
                    AnimatedVisibility(visible = mode == AuthMode.REGISTER) {
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            OutlinedTextField(
                                value = confirmPassword,
                                onValueChange = {
                                    confirmPassword = it
                                    confirmError = null
                                },
                                label = { Text("Confirmar contraseña") },
                                placeholder = { Text("Repite tu contraseña") },
                                leadingIcon = {
                                    Icon(Icons.Outlined.Lock, contentDescription = null, tint = SilverMuted)
                                },
                                trailingIcon = {
                                    IconButton(onClick = { confirmVisible = !confirmVisible }) {
                                        Icon(
                                            imageVector = if (confirmVisible) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
                                            contentDescription = if (confirmVisible) "Ocultar confirmación" else "Mostrar confirmación",
                                            tint = SilverMuted
                                        )
                                    }
                                },
                                visualTransformation = if (confirmVisible) VisualTransformation.None else PasswordVisualTransformation(),
                                singleLine = true,
                                isError = confirmError != null,
                                keyboardOptions = KeyboardOptions(
                                    keyboardType = KeyboardType.Password,
                                    imeAction = ImeAction.Done
                                ),
                                keyboardActions = KeyboardActions(
                                    onDone = { validateAndSubmitEmailForm() }
                                ),
                                colors = chispaAuthFieldColors(),
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("auth_confirm_password_input")
                            )
                            if (confirmError != null) {
                                Text(confirmError!!, style = MaterialTheme.typography.labelSmall, color = CrimsonError)
                            }
                        }
                    }

                    // Primary Email/Password Submit CTA
                    Button(
                        onClick = { validateAndSubmitEmailForm() },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = ChispaRed,
                            contentColor = CrispWhite
                        ),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp)
                            .testTag("auth_email_submit_button")
                    ) {
                        Text(
                            text = if (mode == AuthMode.LOGIN) "Iniciar sesión con email" else "Crear cuenta",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                    }

                    // Honest status notice if email/password provider requires Firebase Console activation
                    if (!emailConsoleNotice.isNullOrBlank()) {
                        Surface(
                            color = NoirSurfaceElevated,
                            border = BorderStroke(1.dp, AmberWarning.copy(alpha = 0.55f)),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("auth_email_notice")
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                verticalAlignment = Alignment.Top
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Info,
                                    contentDescription = null,
                                    tint = AmberWarning,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = emailConsoleNotice!!,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = SilverMuted
                                )
                            }
                        }
                    }

                    // Divider
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        HorizontalDivider(modifier = Modifier.weight(1f), color = NoirBorder)
                        Text(
                            text = "o continúa con",
                            style = MaterialTheme.typography.labelSmall,
                            color = SlateDim
                        )
                        HorizontalDivider(modifier = Modifier.weight(1f), color = NoirBorder)
                    }

                    // Official Google Sign-In Button (CredentialManager)
                    Button(
                        onClick = onGoogleSignInClick,
                        enabled = !isAuthBusy,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = CrispWhite,
                            contentColor = ObsidianBg,
                            disabledContainerColor = CrispWhite.copy(alpha = 0.65f),
                            disabledContentColor = ObsidianBg
                        ),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp)
                            .testTag("auth_google_button")
                    ) {
                        if (isAuthBusy) {
                            CircularProgressIndicator(
                                color = ChispaRed,
                                strokeWidth = 2.5.dp,
                                modifier = Modifier.size(22.dp)
                            )
                            Spacer(Modifier.width(10.dp))
                            Text(
                                text = "Conectando con Google...",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                        } else {
                            GoogleMarkIcon(modifier = Modifier.size(20.dp))
                            Spacer(Modifier.width(12.dp))
                            Text(
                                text = "Acceder con Google",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }

                    if (!authMessage.isNullOrBlank()) {
                        Text(
                            text = authMessage,
                            style = MaterialTheme.typography.bodyMedium,
                            color = VipGold,
                            textAlign = TextAlign.Center,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("auth_status_message")
                        )
                    }
                }
            }

            Spacer(Modifier.height(12.dp))

            TextButton(
                onClick = onContinueAsGuest,
                modifier = Modifier.testTag("auth_continue_guest_button")
            ) {
                Text(
                    text = "Seguir explorando en modo local (chispa_v1)",
                    style = MaterialTheme.typography.labelLarge,
                    color = SilverMuted
                )
            }

            Spacer(Modifier.height(12.dp))
        }
    }
}

@Composable
private fun chispaAuthFieldColors() = OutlinedTextFieldDefaults.colors(
    focusedBorderColor = ChispaRed,
    unfocusedBorderColor = NoirBorder,
    errorBorderColor = CrimsonError,
    focusedContainerColor = ObsidianBg.copy(alpha = 0.65f),
    unfocusedContainerColor = ObsidianBg.copy(alpha = 0.45f),
    focusedTextColor = CrispWhite,
    unfocusedTextColor = CrispWhite,
    focusedLabelColor = CrispWhite,
    unfocusedLabelColor = SilverMuted,
    cursorColor = ChispaRed
)

@Composable
private fun GoogleMarkIcon(modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val strokeWidth = size.minDimension * 0.21f
        val inset = strokeWidth / 2f
        val arcSize = Size(size.width - strokeWidth, size.height - strokeWidth)
        val topLeft = Offset(inset, inset)

        // Red top arc
        drawArc(
            color = Color(0xFFEA4335),
            startAngle = -140f,
            sweepAngle = 95f,
            useCenter = false,
            topLeft = topLeft,
            size = arcSize,
            style = Stroke(width = strokeWidth, cap = StrokeCap.Butt)
        )
        // Yellow left arc
        drawArc(
            color = Color(0xFFFBBC05),
            startAngle = 145f,
            sweepAngle = 75f,
            useCenter = false,
            topLeft = topLeft,
            size = arcSize,
            style = Stroke(width = strokeWidth, cap = StrokeCap.Butt)
        )
        // Green bottom arc
        drawArc(
            color = Color(0xFF34A853),
            startAngle = 45f,
            sweepAngle = 100f,
            useCenter = false,
            topLeft = topLeft,
            size = arcSize,
            style = Stroke(width = strokeWidth, cap = StrokeCap.Butt)
        )
        // Blue right arc + crossbar
        drawArc(
            color = Color(0xFF4285F4),
            startAngle = -5f,
            sweepAngle = 55f,
            useCenter = false,
            topLeft = topLeft,
            size = arcSize,
            style = Stroke(width = strokeWidth, cap = StrokeCap.Butt)
        )
        drawLine(
            color = Color(0xFF4285F4),
            start = Offset(size.width * 0.52f, size.height * 0.5f),
            end = Offset(size.width - inset, size.height * 0.5f),
            strokeWidth = strokeWidth,
            cap = StrokeCap.Butt
        )
    }
}
