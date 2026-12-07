@file:OptIn(ExperimentalMaterial3Api::class)

package com.presenterremote.app

import android.bluetooth.BluetoothDevice
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay

// ------------------------------------------------------------------ theme

@Immutable
data class Palette(
    val bg: Color, val pad: Color, val padPressed: Color, val outline: Color,
    val fg: Color, val dim: Color, val laser: Color, val ok: Color, val warn: Color,
    val hero: Color, val heroPressed: Color,
)

private val Dark = Palette(
    bg = Color(0xFF0A0A0B), pad = Color(0xFF161618), padPressed = Color(0xFF26262A),
    outline = Color(0xFF232326), fg = Color(0xFFF5F5F5), dim = Color(0xFF8A8A90),
    laser = Color(0xFFFF453A), ok = Color(0xFF30D158), warn = Color(0xFFFFB020),
    hero = Color(0xFF2C2C30), heroPressed = Color(0xFF3A3A3F),
)
private val Light = Palette(
    bg = Color(0xFFF4F4F5), pad = Color(0xFFFFFFFF), padPressed = Color(0xFFE6E6E9),
    outline = Color(0xFFE4E4E7), fg = Color(0xFF0A0A0B), dim = Color(0xFF71717A),
    laser = Color(0xFFFF3B30), ok = Color(0xFF16A34A), warn = Color(0xFFD97706),
    hero = Color(0xFFE2E2E6), heroPressed = Color(0xFFD2D2D7),
)

private val LocalPalette = staticCompositionLocalOf { Dark }
private val P @Composable get() = LocalPalette.current

@Composable
private fun RemoteTheme(mode: Int, content: @Composable () -> Unit) {
    val dark = when (mode) { 1 -> true; 2 -> false; else -> isSystemInDarkTheme() }
    val p = if (dark) Dark else Light

    val activity = LocalContext.current as ComponentActivity
    DisposableEffect(dark) {
        val t = android.graphics.Color.TRANSPARENT
        val style = if (dark) SystemBarStyle.dark(t) else SystemBarStyle.light(t, t)
        activity.enableEdgeToEdge(style, style)
        onDispose {}
    }

    val scheme = (if (dark) darkColorScheme() else lightColorScheme()).copy(
        primary = p.fg, onPrimary = p.bg, background = p.bg, surface = p.pad,
        onSurface = p.fg, onSurfaceVariant = p.dim, outline = p.outline,
        surfaceContainerLow = p.pad, surfaceContainerHighest = p.padPressed,
    )
    CompositionLocalProvider(LocalPalette provides p) {
        MaterialTheme(colorScheme = scheme, content = content)
    }
}

// ------------------------------------------------------------------ screen

@Composable
fun RemoteApp(remote: Remote, onMakeDiscoverable: () -> Unit, onRetry: () -> Unit) {
    val settings = remote.settings
    RemoteTheme(settings.theme) {
        var showHosts by remember { mutableStateOf(false) }
        var showSettings by remember { mutableStateOf(false) }
        var elapsed by rememberSaveable { mutableIntStateOf(0) }
        var running by rememberSaveable { mutableStateOf(false) }

        LaunchedEffect(running) {
            while (running) {
                delay(1000)
                elapsed++
                val total = settings.talkMinutes * 60
                if (total > 0) when (elapsed) {
                    total - 120 -> remote.haptics.alert()
                    total -> remote.haptics.finish()
                }
            }
        }

        Column(
            Modifier.fillMaxSize().background(P.bg).safeDrawingPadding()
                .padding(horizontal = 18.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            // Top: connection + timer
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                StatusPill(remote.hid) {
                    if (remote.hid.state == HidController.State.OFF) onRetry() else showHosts = true
                }
                Spacer(Modifier.weight(1f))
                TimerChip(elapsed, running, settings.talkMinutes,
                    onTap = { running = !running },
                    onLongPress = { running = false; elapsed = 0; remote.slide = 1; remote.haptics.soft() })
            }

            remote.hid.error?.let {
                Text(it, color = P.warn, fontSize = 13.sp, modifier = Modifier.padding(horizontal = 4.dp))
            }

            // Hero: NEXT
            Pad(Modifier.weight(1f).fillMaxWidth(), primary = true, onTap = remote::next) {
                Text(
                    "SLIDE  %02d".format(remote.slide), color = P.dim,
                    fontSize = 12.sp, letterSpacing = 2.sp, fontFamily = FontFamily.Monospace,
                    modifier = Modifier.align(Alignment.TopStart).padding(22.dp),
                )
                Chevron(left = false, color = P.fg, size = 60.dp, stroke = 6.dp)
                Label("NEXT", P.dim, Modifier.align(Alignment.BottomCenter).padding(20.dp))
            }

            // Back + Laser
            Row(Modifier.fillMaxWidth().weight(0.7f), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Pad(Modifier.weight(1f).fillMaxHeight(), onTap = remote::back) {
                    Chevron(left = true, color = P.fg, size = 34.dp, stroke = 4.dp)
                    Label("BACK", P.dim, Modifier.align(Alignment.BottomCenter).padding(14.dp))
                }
                Pad(
                    Modifier.weight(1f).fillMaxHeight(),
                    active = remote.laserOn,
                    onHold = if (remote.laserAvailable) remote::laser else null,
                ) {
                    LaserDot(on = remote.laserOn, enabled = remote.laserAvailable)
                    Label(
                        if (!remote.laserAvailable) "NO GYRO" else if (remote.laserOn) "POINTING" else "HOLD · LASER",
                        if (remote.laserOn) P.laser else P.dim,
                        Modifier.align(Alignment.BottomCenter).padding(14.dp),
                    )
                }
            }

            // Start + Black
            Row(Modifier.fillMaxWidth().height(68.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                SmallPad(onTap = remote::startShow) { PlayIcon(P.fg); Spacer(Modifier.width(8.dp)); SmallLabel("Start") }
                SmallPad(active = remote.blacked, onTap = remote::black) {
                    SquareIcon(P.fg); Spacer(Modifier.width(8.dp)); SmallLabel("Black")
                }
            }

            // Settings, alone in the bottom-right corner
            Row(Modifier.fillMaxWidth().height(52.dp)) {
                Spacer(Modifier.weight(1f))
                Pad(Modifier.width(76.dp).fillMaxHeight(), radius = 18.dp, onTap = { showSettings = true }) { DotsIcon(P.fg) }
            }
        }

        if (showHosts) HostSheet(remote.hid, onMakeDiscoverable) { showHosts = false }
        if (showSettings) SettingsSheet(settings) { showSettings = false }
    }
}

// ------------------------------------------------------------------ pieces

@Composable
private fun Pad(
    modifier: Modifier,
    primary: Boolean = false,
    active: Boolean = false,
    radius: Dp = 30.dp,
    onTap: (() -> Unit)? = null,
    onHold: ((Boolean) -> Unit)? = null,
    content: @Composable BoxScope.() -> Unit,
) {
    var pressed by remember { mutableStateOf(false) }
    val tap by rememberUpdatedState(onTap)
    val hold by rememberUpdatedState(onHold)
    val scale by animateFloatAsState(if (pressed) 0.97f else 1f, tween(90), label = "scale")
    val base = if (primary) P.hero else P.pad
    val pressedColor = if (primary) P.heroPressed else P.padPressed
    val bg by animateColorAsState(if (pressed || active) pressedColor else base, tween(90), label = "bg")
    val shape = RoundedCornerShape(radius)

    Box(
        modifier
            .scale(scale)
            .clip(shape)
            .background(bg)
            .then(if (primary) Modifier else Modifier.border(1.dp, if (active) P.laser.copy(alpha = 0.6f) else P.outline, shape))
            .pointerInput(Unit) {
                detectTapGestures(
                    onPress = {
                        pressed = true
                        hold?.invoke(true)
                        tryAwaitRelease()
                        pressed = false
                        hold?.invoke(false)
                    },
                    onTap = { tap?.invoke() },
                )
            },
        contentAlignment = Alignment.Center,
        content = content,
    )
}

@Composable
private fun RowScope.SmallPad(
    weight: Float = 1f,
    active: Boolean = false,
    onTap: () -> Unit,
    content: @Composable RowScope.() -> Unit,
) {
    Pad(Modifier.weight(weight).fillMaxSize(), active = active, radius = 20.dp, onTap = onTap) {
        Row(verticalAlignment = Alignment.CenterVertically, content = content)
    }
}

@Composable
private fun Label(text: String, color: Color, modifier: Modifier) =
    Text(text, color = color, fontSize = 11.sp, letterSpacing = 2.5.sp, fontWeight = FontWeight.Medium, modifier = modifier)

@Composable
private fun SmallLabel(text: String) =
    Text(text, color = P.fg, fontSize = 14.sp, fontWeight = FontWeight.Medium)

@Composable
private fun StatusPill(hid: HidController, onClick: () -> Unit) {
    val (dot, text) = when (hid.state) {
        HidController.State.OFF -> P.dim to "Not ready · tap to set up"
        HidController.State.STARTING -> P.dim to "Starting…"
        HidController.State.READY -> P.warn to "Not connected · tap"
        HidController.State.CONNECTING -> P.warn to "Connecting…"
        HidController.State.CONNECTED -> P.ok to (hid.hostName ?: "Connected")
    }
    val pulse = rememberInfiniteTransition(label = "pulse")
        .animateFloat(0.35f, 1f, infiniteRepeatable(tween(700), RepeatMode.Reverse), label = "a")
    val alpha = if (hid.state == HidController.State.CONNECTING) pulse.value else 1f

    Row(
        Modifier.clip(CircleShape).background(P.pad).border(1.dp, P.outline, CircleShape)
            .clickable(onClick = onClick).padding(horizontal = 14.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(8.dp).clip(CircleShape).background(dot.copy(alpha = alpha)))
        Spacer(Modifier.width(9.dp))
        Text(text, color = P.fg, fontSize = 13.sp, maxLines = 1)
    }
}

@Composable
private fun TimerChip(elapsed: Int, running: Boolean, talkMinutes: Int, onTap: () -> Unit, onLongPress: () -> Unit) {
    val total = talkMinutes * 60
    val color = when {
        total > 0 && elapsed >= total -> P.laser
        total > 0 && elapsed >= total - 120 -> P.warn
        running -> P.fg
        else -> P.dim
    }
    val tap by rememberUpdatedState(onTap)
    val long by rememberUpdatedState(onLongPress)
    Text(
        "%d:%02d".format(elapsed / 60, elapsed % 60) + if (total > 0) " / $talkMinutes:00" else "",
        color = color, fontSize = 15.sp, fontFamily = FontFamily.Monospace,
        modifier = Modifier.clip(CircleShape)
            .pointerInput(Unit) { detectTapGestures(onTap = { tap() }, onLongPress = { long() }) }
            .padding(horizontal = 10.dp, vertical = 8.dp),
    )
}

// ------------------------------------------------------------------ icons (drawn, so they stay crisp and on-palette)

@Composable
private fun Chevron(left: Boolean, color: Color, size: Dp, stroke: Dp) = Canvas(Modifier.size(size)) {
    val w = this.size.width; val h = this.size.height
    val path = Path().apply {
        if (left) { moveTo(w * 0.62f, h * 0.18f); lineTo(w * 0.30f, h * 0.5f); lineTo(w * 0.62f, h * 0.82f) }
        else { moveTo(w * 0.38f, h * 0.18f); lineTo(w * 0.70f, h * 0.5f); lineTo(w * 0.38f, h * 0.82f) }
    }
    drawPath(path, color, style = Stroke(stroke.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
}

@Composable
private fun LaserDot(on: Boolean, enabled: Boolean) {
    val c = if (enabled) P.laser else P.dim
    val glow by animateFloatAsState(if (on) 1f else 0f, tween(160), label = "glow")
    Canvas(Modifier.size(56.dp)) {
        val r = 7.dp.toPx() + glow * 2.dp.toPx()
        if (glow > 0f) drawCircle(
            Brush.radialGradient(listOf(c.copy(alpha = 0.45f * glow), Color.Transparent), center, this.size.minDimension / 2),
        )
        drawCircle(c, r, center)
    }
}

@Composable
private fun PlayIcon(color: Color) = Canvas(Modifier.size(14.dp)) {
    val w = size.width; val h = size.height
    drawPath(Path().apply { moveTo(w * 0.15f, 0f); lineTo(w, h / 2); lineTo(w * 0.15f, h); close() }, color)
}

@Composable
private fun SquareIcon(color: Color) = Canvas(Modifier.size(13.dp)) {
    drawRoundRect(color, cornerRadius = CornerRadius(2.dp.toPx()))
}

@Composable
private fun DotsIcon(color: Color) = Canvas(Modifier.size(width = 22.dp, height = 6.dp)) {
    val r = size.height / 2
    listOf(r, size.width / 2, size.width - r).forEach { drawCircle(color, r, Offset(it, r)) }
}

// ------------------------------------------------------------------ sheets

@Composable
private fun Sheet(onDismiss: () -> Unit, title: String, content: @Composable () -> Unit) {
    ModalBottomSheet(onDismissRequest = onDismiss, containerColor = P.pad, contentColor = P.fg) {
        Column(
            Modifier.fillMaxWidth().padding(horizontal = 24.dp).padding(bottom = 24.dp).navigationBarsPadding(),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Text(title, fontSize = 20.sp, fontWeight = FontWeight.SemiBold, color = P.fg)
            content()
        }
    }
}

@Composable
private fun HostSheet(hid: HidController, onMakeDiscoverable: () -> Unit, onDismiss: () -> Unit) {
    val devices: List<BluetoothDevice> = remember { hid.pairedDevices() }
    Sheet(onDismiss, "Laptop") {
        if (hid.isConnected) {
            SheetRow("Connected to ${hid.hostName}", "Disconnect") { hid.disconnect() }
        }
        if (devices.isNotEmpty()) {
            Text("PAIRED", color = P.dim, fontSize = 11.sp, letterSpacing = 2.sp)
            devices.forEach { d ->
                SheetRow(hid.deviceLabel(d), "Connect") { hid.connect(d); onDismiss() }
            }
        }
        Text("NEW LAPTOP", color = P.dim, fontSize = 11.sp, letterSpacing = 2.sp)
        Text(
            "1. Tap below to make this phone visible for 2 minutes.\n" +
                "2. On the laptop open Bluetooth settings and pair with this phone.\n" +
                "3. It connects automatically, and next time it reconnects on its own.",
            color = P.dim, fontSize = 14.sp, lineHeight = 21.sp,
        )
        Box(
            Modifier.fillMaxWidth().height(52.dp).clip(RoundedCornerShape(16.dp)).background(P.fg)
                .clickable(onClick = onMakeDiscoverable),
            contentAlignment = Alignment.Center,
        ) { Text("Make phone visible", color = P.bg, fontWeight = FontWeight.SemiBold) }
    }
}

@Composable
private fun SheetRow(label: String, action: String, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(P.bg)
            .clickable(onClick = onClick).padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, color = P.fg, fontSize = 15.sp, modifier = Modifier.weight(1f), maxLines = 1)
        Text(action, color = P.dim, fontSize = 13.sp)
    }
}

@Composable
private fun SettingsSheet(s: Settings, onDismiss: () -> Unit) {
    Sheet(onDismiss, "Settings") {
        SettingLabel("Theme")
        Row(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(P.bg).padding(4.dp),
        ) {
            listOf("System", "Dark", "Light").forEachIndexed { i, name ->
                val sel = s.theme == i
                Box(
                    Modifier.weight(1f).height(40.dp).clip(RoundedCornerShape(11.dp))
                        .background(if (sel) P.pad else Color.Transparent)
                        .clickable { s.updateTheme(i) },
                    contentAlignment = Alignment.Center,
                ) { Text(name, color = if (sel) P.fg else P.dim, fontSize = 14.sp, fontWeight = FontWeight.Medium) }
            }
        }

        SettingLabel("Laser speed  ·  ${"%.1f".format(s.sensitivity)}×")
        Slider(
            value = s.sensitivity, onValueChange = { s.updateSensitivity(it) }, valueRange = 0.4f..2.5f,
            colors = SliderDefaults.colors(thumbColor = P.fg, activeTrackColor = P.fg, inactiveTrackColor = P.outline),
        )

        ToggleRow("Swap volume buttons", "Default: Volume down = next", s.swapVolume, s::updateSwapVolume)

        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("Talk length", color = P.fg, fontSize = 15.sp)
                Text("Buzzes 2 min before and at the end", color = P.dim, fontSize = 12.sp)
            }
            Stepper("−") { s.updateTalkMinutes((s.talkMinutes - 5).coerceAtLeast(0)) }
            Text(
                if (s.talkMinutes == 0) "Off" else "${s.talkMinutes}m",
                color = P.fg, fontSize = 15.sp, fontFamily = FontFamily.Monospace,
                modifier = Modifier.width(52.dp).padding(horizontal = 6.dp),
                textAlign = androidx.compose.ui.text.style.TextAlign.Center,
            )
            Stepper("+") { s.updateTalkMinutes((s.talkMinutes + 5).coerceAtMost(120)) }
        }
        Text(
            "Tip: tap the timer to start/pause it, long-press it to reset the timer and slide count.",
            color = P.dim, fontSize = 12.sp, lineHeight = 18.sp,
        )
    }
}

@Composable
private fun SettingLabel(text: String) = Text(text, color = P.fg, fontSize = 15.sp)

@Composable
private fun ToggleRow(title: String, sub: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(title, color = P.fg, fontSize = 15.sp)
            Text(sub, color = P.dim, fontSize = 12.sp)
        }
        Switch(
            checked = checked, onCheckedChange = onChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = P.bg, checkedTrackColor = P.fg,
                uncheckedThumbColor = P.dim, uncheckedTrackColor = P.bg, uncheckedBorderColor = P.outline,
            ),
        )
    }
}

@Composable
private fun Stepper(symbol: String, onClick: () -> Unit) {
    Box(
        Modifier.size(36.dp).clip(CircleShape).background(P.bg).clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) { Text(symbol, color = P.fg, fontSize = 18.sp) }
}
