package com.dastora.documentvault

import androidx.compose.foundation.focusable
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.key.utf16CodePoint
import android.content.ContextWrapper
import android.view.ViewGroup
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

// ---------- Mint Fresh palette ----------
private val Mint = Color(0xFF00A37A)
private val MintLight = Color(0xFF47D3AA)
private val MintBorder = Color(0xFFBFEBDD)
private val MintKeyPressed = Color(0xFFD9F7EA)
private val Ink = Color(0xFF0B3326)
private val MutedMint = Color(0xFF4F7A6A)
private val ErrRed = Color(0xFFC62828)
private val ErrBg = Color(0xFFFFF3F2)

@Composable
fun PinLockScreen(
    isFirstSetup: Boolean,
    onPinAccepted: (String) -> Boolean,
    onBiometricAccepted: () -> Unit
) {
    var pin by remember { mutableStateOf("") }
    var confirmPin by remember { mutableStateOf("") }
    var message by remember { mutableStateOf("") }
    var activeField by remember { mutableStateOf(0) }
    var shakeKey by remember { mutableStateOf(0) }
    var hasError by remember { mutableStateOf(false) }
    var errorTarget by remember { mutableStateOf(-1) }
    var showSuccess by remember { mutableStateOf(false) }
    val context = LocalContext.current
    val shake = remember { Animatable(0f) }

    val activity = remember(context) {
        var ctx = context
        while (ctx is ContextWrapper) {
            if (ctx is FragmentActivity) break
            ctx = ctx.baseContext
        }
        ctx as? FragmentActivity
    }

    val biometricAvailable = remember(context) {
        val biometricManager = BiometricManager.from(context)
        val canWeak = biometricManager.canAuthenticate(BiometricManager.Authenticators.BIOMETRIC_WEAK)
        val canStrong = biometricManager.canAuthenticate(BiometricManager.Authenticators.BIOMETRIC_STRONG)

        canWeak == BiometricManager.BIOMETRIC_SUCCESS ||
                canStrong == BiometricManager.BIOMETRIC_SUCCESS ||
                canWeak == BiometricManager.BIOMETRIC_ERROR_NONE_ENROLLED ||
                canStrong == BiometricManager.BIOMETRIC_ERROR_NONE_ENROLLED
    }

    // Shake + clear after a wrong entry (visual only)
    LaunchedEffect(shakeKey) {
        if (shakeKey > 0) {
            for (v in listOf(-12f, 12f, -8f, 8f, -4f, 0f)) {
                shake.animateTo(v, tween(50))
            }
            delay(400)
            if (errorTarget == 0) {
                pin = ""
                activeField = 0
            } else if (errorTarget == 1) {
                confirmPin = ""
                activeField = 1
            }
            hasError = false
        }
    }

    // Input stays locked while the unlock celebration plays
    LaunchedEffect(showSuccess) {
        if (showSuccess) {
            delay(2800)
            showSuccess = false
            pin = ""
            confirmPin = ""
            activeField = 0
        }
    }

    fun onDigit(d: String) {
        if (hasError || showSuccess) return
        message = ""
        if (!isFirstSetup || activeField == 0) {
            if (pin.length < 6) {
                pin += d
                if (isFirstSetup && pin.length == 6) activeField = 1
            }
        } else {
            if (confirmPin.length < 6) confirmPin += d
        }
    }

    fun onBackspace() {
        if (hasError || showSuccess) return
        message = ""
        if (!isFirstSetup || activeField == 0) {
            pin = pin.dropLast(1)
        } else if (confirmPin.isNotEmpty()) {
            confirmPin = confirmPin.dropLast(1)
        } else {
            activeField = 0
            pin = pin.dropLast(1)
        }
    }

    fun submitPin() {
        if (hasError || showSuccess) return
        // Naya PIN 6 digit ka; purana 4-5 digit PIN abhi bhi khulega
        val validLength = if (isFirstSetup) pin.length == 6 else pin.length in 4..6
        when {
            !validLength -> {
                message = if (isFirstSetup) "PIN must be 6 digits." else "Enter your full PIN."
                errorTarget = -1
                hasError = true
                shakeKey++
            }

            isFirstSetup && pin != confirmPin -> {
                message = "PINs do not match."
                errorTarget = 1
                hasError = true
                shakeKey++
            }

            else -> {
                if (onPinAccepted(pin)) {
                    message = ""
                    showSuccess = true
                    if (activity != null) showUnlockCelebration(activity, isFirstSetup)
                } else {
                    message = "Incorrect PIN. Try again."
                    errorTarget = 0
                    hasError = true
                    shakeKey++
                }
            }
        }
    }

    fun startBiometric() {
        message = ""
        if (activity == null) {
            message = "Activity not found. Cannot start biometric prompt."
            return
        }

        val biometricManager = BiometricManager.from(activity)
        val canAuth = biometricManager.canAuthenticate(
            BiometricManager.Authenticators.BIOMETRIC_WEAK
        )

        if (canAuth != BiometricManager.BIOMETRIC_SUCCESS) {
            message = when (canAuth) {
                BiometricManager.BIOMETRIC_ERROR_NONE_ENROLLED ->
                    "No fingerprint enrolled. Please add a fingerprint in device Settings."
                BiometricManager.BIOMETRIC_ERROR_NO_HARDWARE ->
                    "Biometric hardware is not supported on this device."
                BiometricManager.BIOMETRIC_ERROR_HW_UNAVAILABLE ->
                    "Biometric sensor is currently unavailable."
                else ->
                    "Biometric authentication is unavailable."
            }
            return
        }

        try {
            val executor = ContextCompat.getMainExecutor(activity)
            val prompt = BiometricPrompt(
                activity,
                executor,
                object : BiometricPrompt.AuthenticationCallback() {
                    override fun onAuthenticationSucceeded(
                        result: BiometricPrompt.AuthenticationResult
                    ) {
                        super.onAuthenticationSucceeded(result)
                        message = ""
                        showSuccess = true
                        showUnlockCelebration(activity, false)
                        onBiometricAccepted()
                    }

                    override fun onAuthenticationError(
                        errorCode: Int,
                        errString: CharSequence
                    ) {
                        super.onAuthenticationError(errorCode, errString)
                        if (errorCode != BiometricPrompt.ERROR_NEGATIVE_BUTTON &&
                            errorCode != BiometricPrompt.ERROR_USER_CANCELED
                        ) {
                            message = errString.toString()
                        }
                    }

                    override fun onAuthenticationFailed() {
                        super.onAuthenticationFailed()
                        message = "Fingerprint not recognized. Try again."
                    }
                }
            )

            val promptInfo = BiometricPrompt.PromptInfo.Builder()
                .setTitle("Unlock Dastora")
                .setSubtitle("Verify your fingerprint")
                .setNegativeButtonText("Use PIN")
                .setAllowedAuthenticators(
                    BiometricManager.Authenticators.BIOMETRIC_WEAK
                )
                .build()

            prompt.authenticate(promptInfo)
        } catch (e: Exception) {
            message = "Could not start biometric prompt: ${e.localizedMessage}"
        }
    }

    // ---------- UI ----------
    val focusRequester = remember { FocusRequester() }
    LaunchedEffect(Unit) { focusRequester.requestFocus() }

    // ---------- UI ----------
    Box(
        modifier = Modifier
            .fillMaxSize()
            .onPreviewKeyEvent { event ->
                val char = event.utf16CodePoint.toChar()
                val isDigit = char in '0'..'9'
                val isBackspace = event.key == Key.Backspace
                val isEnter = event.key == Key.Enter || event.key == Key.NumPadEnter

                if (event.type == KeyEventType.KeyDown) {
                    when {
                        isDigit -> onDigit(char.toString())
                        isBackspace -> onBackspace()
                        isEnter -> submitPin()
                    }
                }
                isDigit || isBackspace || isEnter
            }
            .focusRequester(focusRequester)
            .focusable()
            .background(
                Brush.verticalGradient(
                    listOf(Color(0xFFEAFCF5), Color(0xFFD3F5E8))
                )
            )
    ) {
        Backdrop()

        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val viewportHeight = maxHeight
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .heightIn(min = viewportHeight)
                    .graphicsLayer { translationX = shake.value.dp.toPx() }
                    .padding(horizontal = 24.dp, vertical = 16.dp),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                LogoHeader()

                Spacer(modifier = Modifier.height(10.dp))

                Text(
                    text = if (isFirstSetup) "Create Your PIN" else "Dastora is Locked",
                    color = Ink,
                    fontSize = 24.sp,
                    fontWeight = FontWeight.SemiBold
                )

                Spacer(modifier = Modifier.height(20.dp))

                if (isFirstSetup) {
                    Text("PIN", color = MutedMint, fontSize = 12.sp)
                    Spacer(modifier = Modifier.height(6.dp))
                    PinBoxes(
                        value = pin,
                        active = activeField == 0,
                        error = hasError && errorTarget != 1,
                        onClick = { activeField = 0 }
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    Text("Confirm PIN", color = MutedMint, fontSize = 12.sp)
                    Spacer(modifier = Modifier.height(6.dp))
                    PinBoxes(
                        value = confirmPin,
                        active = activeField == 1,
                        error = hasError && errorTarget == 1,
                        onClick = { activeField = 1 }
                    )
                } else {
                    PinBoxes(
                        value = pin,
                        active = true,
                        error = hasError,
                        onClick = {}
                    )
                }

                Spacer(modifier = Modifier.height(10.dp))

                Text(
                    text = if (message.isNotEmpty()) {
                        message
                    } else if (isFirstSetup) {
                        "Choose a 6 digit PIN"
                    } else {
                        "Enter your PIN"
                    },
                    color = if (message.isNotEmpty()) ErrRed else MutedMint,
                    fontSize = 13.sp,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.heightIn(min = 20.dp)
                )

                Spacer(modifier = Modifier.height(12.dp))

                NumberPad(
                    onDigit = { d -> onDigit(d) },
                    onBackspace = { onBackspace() }
                )

                Spacer(modifier = Modifier.height(18.dp))

                MintButton(
                    text = if (isFirstSetup) "Save PIN" else "Unlock",
                    onClick = { submitPin() }
                ) {
                    LockIcon(modifier = Modifier.size(20.dp))
                }

                val fingerprintOn = context.getSharedPreferences("dastora_lock", android.content.Context.MODE_PRIVATE)
                    .getBoolean("fingerprint_enabled", true)
                if (!isFirstSetup && biometricAvailable && fingerprintOn) {
                    Spacer(modifier = Modifier.height(12.dp))
                    OutlineMintButton(
                        text = "Unlock with fingerprint",
                        onClick = { startBiometric() }
                    ) {
                        FingerprintIcon(modifier = Modifier.size(22.dp), color = Color(0xFF00805F))
                    }
                }
            }
        }

    }
}

// ---------- Background ----------
@Composable
private fun Backdrop() {
    val inf = rememberInfiniteTransition()
    val p by inf.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(7000, easing = LinearEasing), RepeatMode.Reverse)
    )
    Canvas(modifier = Modifier.fillMaxSize()) {
        val d = 14.dp.toPx() * p
        drawCircle(
            Color(0xFF8FE6C6).copy(alpha = 0.55f),
            105.dp.toPx(),
            Offset(size.width + 10.dp.toPx() - d, 40.dp.toPx() + d)
        )
        drawCircle(
            Color(0xFF7FDCBB).copy(alpha = 0.5f),
            125.dp.toPx(),
            Offset(-10.dp.toPx() + d, size.height + 10.dp.toPx() - d)
        )
        drawCircle(
            Color(0xFFF9D56E).copy(alpha = 0.45f),
            34.dp.toPx(),
            Offset(48.dp.toPx(), size.height * 0.22f + d)
        )
    }
}

@Composable
private fun LogoHeader() {
    val inf = rememberInfiniteTransition()
    val p by inf.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(2400, easing = LinearEasing))
    )
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Box(modifier = Modifier.size(82.dp), contentAlignment = Alignment.Center) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val base = 64.dp.toPx()
                val s = base * (0.9f + 0.3f * p)
                drawRoundRect(
                    color = Mint.copy(alpha = 0.35f * (1f - p)),
                    topLeft = Offset((size.width - s) / 2f, (size.height - s) / 2f),
                    size = Size(s, s),
                    cornerRadius = CornerRadius(s * 0.22f),
                    style = Stroke(width = 2.dp.toPx())
                )
            }
            DastoraLogo(modifier = Modifier.size(64.dp))
        }
        Column {
            Text(
                text = "Dastora",
                color = Color(0xFF0288D1),
                fontSize = 30.sp,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = "DOCUMENT VAULT",
                color = Color(0xFF6A7B86),
                fontSize = 11.sp,
                letterSpacing = 2.4.sp
            )
        }
    }
}

// ---------- PIN boxes ----------
@Composable
private fun PinBoxes(
    value: String,
    active: Boolean,
    error: Boolean,
    onClick: () -> Unit
) {
    val inf = rememberInfiniteTransition()
    val caretAlpha by inf.animateFloat(
        initialValue = 1f,
        targetValue = 0f,
        animationSpec = infiniteRepeatable(tween(500, easing = LinearEasing), RepeatMode.Reverse)
    )
    val shape = RoundedCornerShape(12.dp)

    Row(
        modifier = Modifier.clickable(
            interactionSource = remember { MutableInteractionSource() },
            indication = null,
            onClick = onClick
        ),
        horizontalArrangement = Arrangement.spacedBy(7.dp)
    ) {
        repeat(6) { i ->
            val filled = i < value.length
            val isActive = active && i == value.length && value.length < 6
            val dotScale by animateFloatAsState(
                targetValue = if (filled) 1f else 0f,
                animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy)
            )
            val borderColor = when {
                error -> ErrRed
                isActive || filled -> Mint
                else -> MintBorder
            }
            val fillColor = when {
                error -> ErrBg
                filled -> Color(0xFFF2FFFA)
                else -> Color.White
            }
            Box(
                modifier = Modifier
                    .size(width = 38.dp, height = 48.dp)
                    .shadow(3.dp, shape)
                    .background(fillColor, shape)
                    .border(if (isActive) 2.dp else 1.5.dp, borderColor, shape),
                contentAlignment = Alignment.Center
            ) {
                if (dotScale > 0.01f) {
                    Box(
                        modifier = Modifier
                            .size(12.dp)
                            .graphicsLayer {
                                scaleX = dotScale
                                scaleY = dotScale
                            }
                            .background(
                                if (error) Brush.linearGradient(listOf(ErrRed, ErrRed))
                                else Brush.linearGradient(listOf(Mint, MintLight)),
                                CircleShape
                            )
                    )
                }
                if (isActive && !error) {
                    Box(
                        modifier = Modifier
                            .width(2.dp)
                            .height(20.dp)
                            .graphicsLayer { alpha = caretAlpha }
                            .background(Mint)
                    )
                }
            }
        }
    }
}

// ---------- Number pad ----------
@Composable
private fun NumberPad(
    onDigit: (String) -> Unit,
    onBackspace: () -> Unit
) {
    val rows = listOf(
        listOf("1", "2", "3"),
        listOf("4", "5", "6"),
        listOf("7", "8", "9")
    )
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        rows.forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(20.dp)) {
                row.forEach { d ->
                    KeypadKey(onClick = { onDigit(d) }) {
                        Text(d, color = Ink, fontSize = 22.sp, fontWeight = FontWeight.Medium)
                    }
                }
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(20.dp)) {
            Spacer(modifier = Modifier.size(62.dp))
            KeypadKey(onClick = { onDigit("0") }) {
                Text("0", color = Ink, fontSize = 22.sp, fontWeight = FontWeight.Medium)
            }
            KeypadKey(onClick = onBackspace) {
                BackspaceIcon(modifier = Modifier.size(24.dp), color = Ink)
            }
        }
    }
}

@Composable
private fun KeypadKey(
    onClick: () -> Unit,
    content: @Composable () -> Unit
) {
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val scale by animateFloatAsState(targetValue = if (pressed) 0.9f else 1f)
    val shape = RoundedCornerShape(18.dp)
    Box(
        modifier = Modifier
            .size(62.dp)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .shadow(5.dp, shape)
            .background(if (pressed) MintKeyPressed else Color.White, shape)
            .clickable(interactionSource = source, indication = null, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        content()
    }
}

// ---------- Buttons ----------
@Composable
private fun MintButton(
    text: String,
    onClick: () -> Unit,
    icon: @Composable () -> Unit
) {
    val inf = rememberInfiniteTransition()
    val p by inf.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(3200, easing = LinearEasing))
    )
    val shape = RoundedCornerShape(26.dp)
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(52.dp)
            .shadow(8.dp, shape)
            .clip(shape)
            .background(Brush.horizontalGradient(listOf(Mint, MintLight)))
            .clickable(onClick = onClick)
            .drawWithContent {
                drawContent()
                val q = (p / 0.4f).coerceIn(0f, 1f)
                val band = size.width * 0.35f
                val x = -band + (size.width + band * 2f) * q
                drawRect(
                    brush = Brush.horizontalGradient(
                        colors = listOf(
                            Color.Transparent,
                            Color.White.copy(alpha = 0.45f),
                            Color.Transparent
                        ),
                        startX = x,
                        endX = x + band
                    ),
                    topLeft = Offset(x, 0f),
                    size = Size(band, size.height)
                )
            },
        contentAlignment = Alignment.Center
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            icon()
            Text(text, color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
        }
    }
}

@Composable
private fun OutlineMintButton(
    text: String,
    onClick: () -> Unit,
    icon: @Composable () -> Unit
) {
    val shape = RoundedCornerShape(26.dp)
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(52.dp)
            .clip(shape)
            .border(2.dp, Mint, shape)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            icon()
            Text(text, color = Color(0xFF00805F), fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
        }
    }
}

// ---------- Icons (drawn with Canvas, no extra dependencies) ----------
@Composable
private fun LockIcon(modifier: Modifier = Modifier, color: Color = Color.White, accent: Color = Mint) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val sw = w * 0.09f
        drawArc(
            color = color,
            startAngle = 180f,
            sweepAngle = 180f,
            useCenter = false,
            topLeft = Offset(w * 0.3f, h * 0.12f),
            size = Size(w * 0.4f, h * 0.4f),
            style = Stroke(width = sw, cap = StrokeCap.Round)
        )
        drawLine(color, Offset(w * 0.3f, h * 0.32f), Offset(w * 0.3f, h * 0.48f), sw, StrokeCap.Round)
        drawLine(color, Offset(w * 0.7f, h * 0.32f), Offset(w * 0.7f, h * 0.48f), sw, StrokeCap.Round)
        drawRoundRect(
            color = color,
            topLeft = Offset(w * 0.18f, h * 0.45f),
            size = Size(w * 0.64f, h * 0.45f),
            cornerRadius = CornerRadius(w * 0.1f)
        )
        drawCircle(accent, w * 0.06f, Offset(w * 0.5f, h * 0.65f))
    }
}

@Composable
private fun FingerprintIcon(modifier: Modifier = Modifier, color: Color) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val sw = w * 0.075f
        val c = Offset(w * 0.5f, h * 0.58f)
        listOf(0.40f, 0.27f, 0.14f).forEach { r ->
            drawArc(
                color = color,
                startAngle = 180f,
                sweepAngle = 180f,
                useCenter = false,
                topLeft = Offset(c.x - w * r, c.y - w * r),
                size = Size(w * r * 2f, w * r * 2f),
                style = Stroke(width = sw, cap = StrokeCap.Round)
            )
        }
        drawLine(color, c, Offset(c.x, h * 0.9f), sw, StrokeCap.Round)
        drawLine(color, Offset(c.x - w * 0.27f, c.y), Offset(c.x - w * 0.27f, h * 0.8f), sw, StrokeCap.Round)
        drawLine(color, Offset(c.x + w * 0.27f, c.y), Offset(c.x + w * 0.27f, h * 0.8f), sw, StrokeCap.Round)
    }
}

@Composable
private fun BackspaceIcon(modifier: Modifier = Modifier, color: Color) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val sw = w * 0.08f
        val path = Path().apply {
            moveTo(w * 0.36f, h * 0.22f)
            lineTo(w * 0.9f, h * 0.22f)
            lineTo(w * 0.9f, h * 0.78f)
            lineTo(w * 0.36f, h * 0.78f)
            lineTo(w * 0.1f, h * 0.5f)
            close()
        }
        drawPath(path, color, style = Stroke(width = sw, cap = StrokeCap.Round, join = StrokeJoin.Round))
        drawLine(color, Offset(w * 0.5f, h * 0.38f), Offset(w * 0.72f, h * 0.62f), sw, StrokeCap.Round)
        drawLine(color, Offset(w * 0.72f, h * 0.38f), Offset(w * 0.5f, h * 0.62f), sw, StrokeCap.Round)
    }
}

private fun lerpOffset(a: Offset, b: Offset, t: Float): Offset =
    Offset(a.x + (b.x - a.x) * t, a.y + (b.y - a.y) * t)

private fun DrawScope.drawCheck(progress: Float, color: Color) {
    val w = size.width
    val h = size.height
    val sw = w * 0.09f
    val a = Offset(w * 0.27f, h * 0.52f)
    val b = Offset(w * 0.42f, h * 0.67f)
    val c = Offset(w * 0.74f, h * 0.34f)
    if (progress > 0f) {
        val t1 = (progress / 0.33f).coerceIn(0f, 1f)
        drawLine(color, a, lerpOffset(a, b, t1), sw, StrokeCap.Round)
        if (progress > 0.33f) {
            val t2 = ((progress - 0.33f) / 0.67f).coerceIn(0f, 1f)
            drawLine(color, b, lerpOffset(b, c, t2), sw, StrokeCap.Round)
        }
    }
}

// ---------- Unlock success animation ----------
@Composable
private fun SuccessOverlay(
    visible: Boolean,
    isFirstSetup: Boolean,
    onFinished: () -> Unit
) {
    val reveal = remember { Animatable(0f) }
    val disc = remember { Animatable(0f) }
    val tick = remember { Animatable(0f) }
    val textAnim = remember { Animatable(0f) }
    val bar = remember { Animatable(0f) }
    val burst = remember { Animatable(0f) }
    val fade = remember { Animatable(1f) }
    val finished = rememberUpdatedState(onFinished)

    val confettiColors = remember {
        listOf(
            Color(0xFFF9D56E), Color.White, Color(0xFFB9F6DE),
            Color(0xFF4FC3F7), Color(0xFFD9A21B), Color.White
        )
    }
    val particles = remember {
        List(28) { i ->
            Triple(
                Random.nextFloat() * 6.2832f,
                90f + Random.nextFloat() * 130f,
                confettiColors[i % confettiColors.size]
            )
        }
    }

    LaunchedEffect(visible) {
        if (visible) {
            reveal.animateTo(1f, tween(600))
            launch { burst.animateTo(1f, tween(1300)) }
            disc.animateTo(
                1f,
                spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium)
            )
            tick.animateTo(1f, tween(450))
            textAnim.animateTo(1f, tween(450))
            bar.animateTo(1f, tween(900, easing = LinearEasing))
            delay(250)
            fade.animateTo(0f, tween(350))
            finished.value.invoke()
        } else {
            reveal.snapTo(0f)
            disc.snapTo(0f)
            tick.snapTo(0f)
            textAnim.snapTo(0f)
            bar.snapTo(0f)
            burst.snapTo(0f)
            fade.snapTo(1f)
        }
    }

    if (reveal.value > 0f) {
        val ringTransition = rememberInfiniteTransition()
        val ring by ringTransition.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(tween(1600, easing = LinearEasing))
        )

        Box(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer { alpha = fade.value }
                .drawBehind {
                    val center = Offset(size.width / 2f, size.height * 0.82f)
                    val r = maxOf(size.width, size.height) * 1.3f * reveal.value
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(Color(0xFF2FD3A3), Color(0xFF00A37A), Color(0xFF007A5C)),
                            center = center,
                            radius = maxOf(r, 1f)
                        ),
                        radius = r,
                        center = center
                    )
                }
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = {}
                ),
            contentAlignment = Alignment.Center
        ) {
            // confetti
            Canvas(modifier = Modifier.fillMaxSize()) {
                val e = burst.value
                if (e > 0f && e < 1f) {
                    val center = Offset(size.width / 2f, size.height * 0.45f)
                    particles.forEach { (angle, dist, col) ->
                        val dx = cos(angle) * dist.dp.toPx() * e
                        val dy = sin(angle) * dist.dp.toPx() * e - 20.dp.toPx() * e
                        drawRoundRect(
                            color = col.copy(alpha = 1f - e),
                            topLeft = Offset(center.x + dx, center.y + dy),
                            size = Size(9.dp.toPx(), 9.dp.toPx()),
                            cornerRadius = CornerRadius(2.dp.toPx())
                        )
                    }
                }
            }

            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Box(modifier = Modifier.size(120.dp), contentAlignment = Alignment.Center) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        if (disc.value > 0.8f) {
                            drawCircle(
                                color = Color.White.copy(alpha = 0.55f * (1f - ring)),
                                radius = (46f + 40f * ring).dp.toPx(),
                                style = Stroke(width = 2.dp.toPx())
                            )
                        }
                    }
                    Box(
                        modifier = Modifier
                            .size(92.dp)
                            .graphicsLayer {
                                scaleX = disc.value
                                scaleY = disc.value
                            }
                            .shadow(12.dp, CircleShape)
                            .background(Color.White, CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Canvas(modifier = Modifier.size(56.dp)) {
                            drawCheck(tick.value, Mint)
                        }
                    }
                }

                Spacer(modifier = Modifier.height(22.dp))

                Text(
                    text = if (isFirstSetup) "PIN Saved" else "Vault Unlocked",
                    color = Color.White,
                    fontSize = 26.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.graphicsLayer {
                        alpha = textAnim.value
                        translationY = (1f - textAnim.value) * 12.dp.toPx()
                    }
                )
                Text(
                    text = if (isFirstSetup) "Your documents are protected" else "Welcome back to Dastora",
                    color = Color.White.copy(alpha = 0.9f),
                    fontSize = 14.sp,
                    modifier = Modifier
                        .padding(top = 6.dp)
                        .graphicsLayer {
                            alpha = textAnim.value
                            translationY = (1f - textAnim.value) * 12.dp.toPx()
                        }
                )

                Spacer(modifier = Modifier.height(26.dp))

                Box(
                    modifier = Modifier
                        .width(150.dp)
                        .height(5.dp)
                        .graphicsLayer { alpha = textAnim.value }
                        .clip(RoundedCornerShape(3.dp))
                        .background(Color.White.copy(alpha = 0.3f))
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(bar.value)
                            .fillMaxHeight()
                            .background(Color.White)
                    )
                }
            }
        }
    }
}

// ---------- Dastora logo (drawn in code: always sharp, no image file needed) ----------
@Composable
internal fun DastoraLogo(modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val s = size.minDimension / 100f
        val sky = Color(0xFF039BE5)

        fun quad(path: Path, x0: Float, y0: Float, cx: Float, cy: Float, x1: Float, y1: Float) {
            path.cubicTo(
                (x0 + 2f / 3f * (cx - x0)) * s, (y0 + 2f / 3f * (cy - y0)) * s,
                (x1 + 2f / 3f * (cx - x1)) * s, (y1 + 2f / 3f * (cy - y1)) * s,
                x1 * s, y1 * s
            )
        }

        drawRoundRect(
            brush = Brush.linearGradient(
                colors = listOf(Color(0xFFF9D56E), Color(0xFFD9A21B)),
                start = Offset(0f, 0f),
                end = Offset(size.width, size.height)
            ),
            cornerRadius = CornerRadius(22f * s)
        )

        val d = Path().apply {
            fillType = PathFillType.EvenOdd
            // outer "D"
            moveTo(26f * s, 20f * s)
            lineTo(50f * s, 20f * s)
            cubicTo(69f * s, 20f * s, 82f * s, 33f * s, 82f * s, 50f * s)
            cubicTo(82f * s, 67f * s, 69f * s, 80f * s, 50f * s, 80f * s)
            lineTo(26f * s, 80f * s)
            close()
            // folder + keyhole cut-out
            moveTo(43f * s, 36f * s)
            quad(this, 43f, 36f, 43f, 34f, 45f, 34f)
            lineTo(51f * s, 34f * s)
            lineTo(54f * s, 37f * s)
            lineTo(63f * s, 37f * s)
            quad(this, 63f, 37f, 65f, 37f, 65f, 39f)
            lineTo(65f * s, 51f * s)
            quad(this, 65f, 51f, 65f, 53f, 63f, 53f)
            lineTo(57.5f * s, 53f * s)
            lineTo(60f * s, 70f * s)
            lineTo(48f * s, 70f * s)
            lineTo(50.5f * s, 53f * s)
            lineTo(45f * s, 53f * s)
            quad(this, 45f, 53f, 43f, 53f, 43f, 51f)
            close()
        }
        drawPath(d, sky)

        // small lock inside the folder
        drawRoundRect(
            color = sky,
            topLeft = Offset(50.2f * s, 45.6f * s),
            size = Size(7.6f * s, 5f * s),
            cornerRadius = CornerRadius(1.2f * s)
        )
        drawArc(
            color = sky,
            startAngle = 180f,
            sweepAngle = 180f,
            useCenter = false,
            topLeft = Offset(51.6f * s, 41.8f * s),
            size = Size(4.8f * s, 4.8f * s),
            style = Stroke(width = 1.8f * s, cap = StrokeCap.Round)
        )
        drawLine(sky, Offset(51.6f * s, 44.2f * s), Offset(51.6f * s, 46f * s), 1.8f * s, StrokeCap.Round)
        drawLine(sky, Offset(56.4f * s, 44.2f * s), Offset(56.4f * s, 46f * s), 1.8f * s, StrokeCap.Round)
    }
}

// ---------- Plays the unlock celebration above the whole app ----------
// Added to the activity's root view, so it keeps playing even when the parent
// screen switches to the home screen right after the PIN/fingerprint is accepted.
private fun showUnlockCelebration(activity: FragmentActivity, isFirstSetup: Boolean) {
    val root = activity.findViewById<ViewGroup>(android.R.id.content) ?: return
    val overlay = ComposeView(activity)
    overlay.setContent {
        var visible by remember { mutableStateOf(true) }
        SuccessOverlay(
            visible = visible,
            isFirstSetup = isFirstSetup,
            onFinished = {
                visible = false
                overlay.post { root.removeView(overlay) }
            }
        )
    }
    root.addView(
        overlay,
        ViewGroup.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.MATCH_PARENT
        )
    )
}