package dev.linuxdeck

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    private val permLauncher =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { refreshTick.intValue++ }
    val refreshTick = mutableIntStateOf(0)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            MaterialTheme(colorScheme = deckColors) {
                Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                    DeckScreen(
                        tick = refreshTick.intValue,
                        askPermission = { permLauncher.launch(Termux.PERMISSION) }
                    )
                }
            }
        }
    }
}

private val deckColors = darkColorScheme(
    primary = Color(0xFF7CC4FF),
    onPrimary = Color(0xFF00213A),
    secondary = Color(0xFF9EE6A8),
    background = Color(0xFF0E1116),
    surface = Color(0xFF161B22),
    surfaceVariant = Color(0xFF1F2630),
    onSurface = Color(0xFFE6EDF3),
    onSurfaceVariant = Color(0xFF9DA7B3),
)

private data class Status(
    val connected: Boolean? = null, // null = checking
    val installed: Boolean = false,
    val running: Boolean = false,
    val debian: Boolean = false,
    val turnip: Boolean = false,
    val virgl: Boolean = false,
)

private fun parseStatus(out: String): Status {
    val m = out.lines().mapNotNull { l -> l.split("=", limit = 2).takeIf { it.size == 2 } }
        .associate { it[0].trim() to it[1].trim() }
    return Status(
        connected = true,
        installed = m["installed"] == "1",
        running = m["running"] == "1",
        debian = m["debian"] == "1",
        turnip = m["turnip"] == "1",
        virgl = m["virgl"] == "1",
    )
}

@Composable
private fun DeckScreen(tick: Int, askPermission: () -> Unit) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val prefs = remember { ctx.getSharedPreferences("deck", Context.MODE_PRIVATE) }
    val gpuName = remember { Gpu.renderer() }

    var desktop by remember { mutableStateOf(prefs.getString("desktop", "xfce")!!) }
    var withDebian by remember { mutableStateOf(prefs.getBoolean("debian", false)) }
    var gpuMode by remember { mutableStateOf(prefs.getString("gpu", "auto")!!) }
    var status by remember { mutableStateOf(Status()) }
    var testOutput by remember { mutableStateOf<String?>(null) }
    var testing by remember { mutableStateOf(false) }
    var resumeTick by remember { mutableIntStateOf(0) }

    val hasTermux = remember(tick, resumeTick) { Termux.installed(ctx, Termux.PKG) }
    val hasX11 = remember(tick, resumeTick) { Termux.installed(ctx, Termux.X11_PKG) }
    val hasPerm = remember(tick, resumeTick) { Termux.hasPermission(ctx) }

    val lifecycle = LocalLifecycleOwner.current.lifecycle
    DisposableEffect(lifecycle) {
        val obs = LifecycleEventObserver { _, e -> if (e == Lifecycle.Event.ON_RESUME) resumeTick++ }
        lifecycle.addObserver(obs)
        onDispose { lifecycle.removeObserver(obs) }
    }

    // Ask Termux for status whenever we come back to the app.
    LaunchedEffect(tick, resumeTick, hasTermux, hasPerm) {
        if (!hasTermux || !hasPerm) return@LaunchedEffect
        val id = Termux.run(ctx, "status", background = true)
        if (id < 0) { status = status.copy(connected = false); return@LaunchedEffect }
        repeat(30) {
            delay(150)
            Termux.results.value[id]?.let { r ->
                status = if (r.error != null && r.stdout.isBlank()) status.copy(connected = false)
                else parseStatus(r.stdout)
                return@LaunchedEffect
            }
        }
        status = status.copy(connected = false)
    }

    val effectiveMode = if (gpuMode == "auto") Gpu.autoMode(gpuName) else gpuMode
    val ready = hasTermux && hasX11 && hasPerm && status.connected == true

    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .systemBarsPadding()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Header(gpuName, status)

        // ---------- 1. Setup ----------
        if (!ready) {
            Section("Setup", Icons.Default.Build) {
                StepRow(
                    "Termux", hasTermux,
                    "Install it from F-Droid or GitHub (not the Play Store)."
                ) { openUrl(ctx, "https://github.com/termux/termux-app/releases/latest") }
                StepRow(
                    "Termux:X11", hasX11,
                    "The display app the desktop shows up in."
                ) { openUrl(ctx, "https://github.com/termux/termux-x11/releases/tag/nightly") }
                StepRow(
                    "Allow Linux Deck to control Termux", hasPerm,
                    "Android permission.", actionLabel = "Allow"
                ) { askPermission() }
                StepRow(
                    "Turn on external apps in Termux", status.connected == true,
                    "Tap Copy, paste into Termux, press Enter, then come back.",
                    actionLabel = "Copy",
                    enabled = hasTermux
                ) {
                    copy(ctx, Termux.ENABLE_CMD)
                    Toast.makeText(ctx, "Copied. Paste it in Termux.", Toast.LENGTH_LONG).show()
                    Termux.openTermux(ctx)
                }
                if (hasTermux && hasPerm && status.connected == null) {
                    Text("Checking Termux…", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 13.sp)
                }
            }
        }

        // ---------- 2. Install ----------
        Section(if (status.installed) "Linux (installed)" else "Install Linux", Icons.Default.Download) {
            Text("Desktop", style = MaterialTheme.typography.labelLarge)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("xfce" to "XFCE", "lxqt" to "LXQt").forEach { (k, label) ->
                    FilterChip(selected = desktop == k, onClick = {
                        desktop = k; prefs.edit().putString("desktop", k).apply()
                    }, label = { Text(label) })
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("Add Debian", fontWeight = FontWeight.Medium)
                    Text(
                        "Full apt for apps Termux doesn't have (~1 GB)",
                        fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Switch(checked = withDebian, onCheckedChange = {
                    withDebian = it; prefs.edit().putBoolean("debian", it).apply()
                })
            }
            Button(
                onClick = {
                    Termux.run(ctx, "install", listOf(desktop, if (withDebian) "1" else "0"), background = false)
                    Termux.openTermux(ctx)
                },
                enabled = ready,
                modifier = Modifier.fillMaxWidth()
            ) { Text(if (status.installed) "Reinstall / update" else "Install (opens Termux, ~10 min)") }
        }

        // ---------- 3. Launch ----------
        Section("Desktop", Icons.Default.DesktopWindows) {
            Text("GPU mode", style = MaterialTheme.typography.labelLarge)
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf("auto" to "Auto", "turnip" to "Turnip", "virgl" to "VirGL", "software" to "CPU")
                    .forEach { (k, label) ->
                        FilterChip(selected = gpuMode == k, onClick = {
                            gpuMode = k; prefs.edit().putString("gpu", k).apply()
                        }, label = { Text(label) })
                    }
            }
            Text(
                modeHint(effectiveMode, gpuMode == "auto"),
                fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Button(
                onClick = {
                    Termux.run(ctx, "start", listOf(effectiveMode, desktop), background = true)
                    scope.launch {
                        delay(1200)
                        Termux.openX11(ctx)
                        delay(2000)
                        resumeTick++
                    }
                },
                enabled = ready && status.installed,
                modifier = Modifier.fillMaxWidth().height(52.dp)
            ) {
                Icon(Icons.Default.PlayArrow, null)
                Spacer(Modifier.width(6.dp))
                Text(if (status.running) "Restart desktop" else "Start desktop", fontSize = 16.sp)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(
                    onClick = { Termux.openX11(ctx) },
                    enabled = status.running, modifier = Modifier.weight(1f)
                ) { Text("Show") }
                OutlinedButton(
                    onClick = {
                        Termux.run(ctx, "stop", background = true)
                        scope.launch { delay(800); resumeTick++ }
                    },
                    enabled = ready, modifier = Modifier.weight(1f)
                ) { Text("Stop") }
            }
        }

        // ---------- 4. Tools ----------
        Section("Tools", Icons.Default.Tune) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(
                    onClick = {
                        testing = true; testOutput = null
                        val id = Termux.run(ctx, "testgpu", background = true)
                        scope.launch {
                            repeat(200) {
                                delay(200)
                                Termux.results.value[id]?.let { r ->
                                    testOutput = (r.stdout + r.stderr).ifBlank { r.error ?: "No output" }
                                    testing = false
                                    return@launch
                                }
                            }
                            testOutput = "Timed out."; testing = false
                        }
                    },
                    enabled = ready && status.installed && !testing,
                    modifier = Modifier.weight(1f)
                ) { Text(if (testing) "Testing…" else "Test GPU") }
                OutlinedButton(
                    onClick = {
                        Termux.run(ctx, "debian", background = false); Termux.openTermux(ctx)
                    },
                    enabled = ready && status.debian,
                    modifier = Modifier.weight(1f)
                ) { Text("Debian shell") }
            }
            testOutput?.let {
                SelectionContainer {
                    Text(
                        it.trim(),
                        fontFamily = FontFamily.Monospace, fontSize = 11.sp,
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(Color(0xFF0A0D12), RoundedCornerShape(8.dp))
                            .padding(10.dp)
                    )
                }
            }
            TextButton(onClick = { Termux.openTermux(ctx) }) { Text("Open Termux") }
        }
    }
}

private fun modeHint(mode: String, auto: Boolean): String {
    val prefix = if (auto) "Auto picked: " else ""
    return prefix + when (mode) {
        "turnip" -> "Turnip + Zink — open-source Adreno Vulkan driver. Fastest on Snapdragon."
        "virgl" -> "VirGL — uses Android's own GPU driver. Works on any phone, a bit slower."
        else -> "CPU rendering (llvmpipe). Slow but always works."
    }
}

@Composable
private fun Header(gpu: String, s: Status) {
    Column(Modifier.padding(top = 8.dp, bottom = 4.dp)) {
        Text("Linux Deck", fontSize = 30.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(4.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Pill(gpu, MaterialTheme.colorScheme.primary)
            when {
                s.running -> Pill("Running", MaterialTheme.colorScheme.secondary)
                s.installed -> Pill("Stopped", MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@Composable
private fun Pill(text: String, color: Color) {
    Text(
        text, color = color, fontSize = 12.sp,
        modifier = Modifier
            .background(color.copy(alpha = 0.12f), RoundedCornerShape(50))
            .padding(horizontal = 10.dp, vertical = 4.dp)
    )
}

@Composable
private fun Section(title: String, icon: ImageVector, content: @Composable ColumnScope.() -> Unit) {
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        shape = RoundedCornerShape(18.dp)
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(icon, null, tint = MaterialTheme.colorScheme.primary)
                Spacer(Modifier.width(8.dp))
                Text(title, fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
            }
            content()
        }
    }
}

@Composable
private fun StepRow(
    title: String,
    done: Boolean,
    hint: String,
    actionLabel: String = "Get",
    enabled: Boolean = true,
    onAction: () -> Unit
) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(
            if (done) Icons.Default.CheckCircle else Icons.Default.RadioButtonUnchecked, null,
            tint = if (done) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Text(title, fontWeight = FontWeight.Medium)
            if (!done) Text(hint, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        if (!done) TextButton(onClick = onAction, enabled = enabled) { Text(actionLabel) }
    }
}

private fun openUrl(ctx: Context, url: String) =
    ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))

private fun copy(ctx: Context, text: String) {
    val cm = ctx.getSystemService(ClipboardManager::class.java)
    cm.setPrimaryClip(ClipData.newPlainText("termux", text))
}
