package com.uppergrades.videoprodpro.ui.gimbal

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.uppergrades.videoprodpro.domain.gimbal.PanDirection
import com.uppergrades.videoprodpro.domain.gimbal.GimbalConnectionState
import com.uppergrades.videoprodpro.gimbal.GimbalDrivers
import com.uppergrades.videoprodpro.gimbal.GimbalTestController

/**
 * Hidden test screen for the Osmo Mobile 6 (test builds only): connect, hold-to-move, live
 * heading, a direction check and a full pan test. Leaving the screen or the app stops the gimbal.
 */
@Composable
fun GimbalTestScreen(onClose: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val controller = remember { GimbalTestController(context, scope) }
    val ui by controller.ui.collectAsState()
    val driver by controller.driver.collectAsState()
    val connection by driver.state.collectAsState()
    val log by driver.log.collectAsState()
    var jogSpeed by remember { mutableFloatStateOf(10f) }

    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_STOP) controller.stopAll()
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            controller.close()
        }
    }

    val permissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { granted ->
        if (granted.values.all { it }) controller.connect()
    }
    fun connectWithPermission() {
        val permissions = driver.requiredPermissions.toTypedArray()
        val missing = permissions.any { ContextCompat.checkSelfPermission(context, it) != PackageManager.PERMISSION_GRANTED }
        if (missing) permissionLauncher.launch(permissions) else controller.connect()
    }

    Dialog(
        onDismissRequest = onClose,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.surface) {
            Column(modifier = Modifier.fillMaxSize()) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    IconButton(onClick = onClose) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back") }
                    Text("Gimbal test (experimental)", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                }
                Button(
                    onClick = { controller.stopAll() },
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFDC2626), contentColor = Color.White),
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp).height(52.dp),
                ) { Text("STOP", fontWeight = FontWeight.Bold, fontSize = 18.sp) }

                Column(
                    modifier = Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    ui.question?.let { q ->
                        Card(modifier = Modifier.fillMaxWidth()) {
                            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Text(
                                    text = when (q) {
                                        GimbalTestController.Question.DID_IT_TURN_RIGHT -> "Did the camera turn to the RIGHT (as you look at the phone's screen from behind)?"
                                        GimbalTestController.Question.DID_IT_TILT_UP -> "Did the camera tilt UP?"
                                    },
                                    fontWeight = FontWeight.SemiBold,
                                )
                                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                    Button(onClick = { controller.answer(true) }) { Text("Yes") }
                                    OutlinedButton(onClick = { controller.answer(false) }) { Text("No, the other way") }
                                }
                            }
                        }
                    }

                    Section("1. Connect") {
                        Text(
                            "Experimental: built and tested on an Osmo Mobile 6. Other Osmo Mobile models may work; nothing is guaranteed.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            GimbalDrivers.Kind.entries.forEach { k ->
                                FilterChip(selected = ui.kind == k, onClick = { controller.choose(k) }, label = { Text(k.label) })
                            }
                        }
                        if (ui.kind != GimbalDrivers.Kind.PRACTICE) {
                            Text(
                                text = when (val c = connection) {
                                    GimbalConnectionState.Idle -> "Not connected. Switch the gimbal on and close the DJI Mimo app."
                                    GimbalConnectionState.Searching -> "Looking for your gimbal…"
                                    is GimbalConnectionState.Connecting -> "Connecting to ${c.name}…"
                                    is GimbalConnectionState.Ready -> "Connected to ${c.name}"
                                    is GimbalConnectionState.Failed -> c.message
                                },
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                Button(onClick = { connectWithPermission() }) { Text("Connect") }
                                OutlinedButton(onClick = controller::disconnect) { Text("Disconnect") }
                            }
                            Text(
                                text = "Model: ${ui.model ?: "–"} · Messages: ${ui.messages} · Battery: ${ui.battery?.let { "$it%" } ?: "–"}\n" +
                                    "Gimbal joystick: x ${"%.2f".format(ui.joystickX)}, y ${"%.2f".format(ui.joystickY)}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }

                    Section("2. Where the phone is pointing") {
                        val a = ui.angles
                        Text(
                            text = if (a == null) "Waiting for the motion sensor…" else "Pan ${"%+.1f".format(a.panDeg)}°   Tilt ${"%+.1f".format(a.tiltDeg)}°",
                            fontFamily = FontFamily.Monospace,
                            fontSize = 22.sp,
                        )
                        OutlinedButton(onClick = controller::zeroHere) { Text("Zero here") }
                    }

                    Section("3. Hold to move") {
                        Text("Speed: ${jogSpeed.toInt()}°/s", style = MaterialTheme.typography.bodySmall)
                        Slider(value = jogSpeed, onValueChange = { jogSpeed = it }, valueRange = 2f..40f)
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                            HoldButton("◀") { if (it) controller.jog(-jogSpeed.toDouble(), 0.0) else controller.stopJog() }
                            HoldButton("▶") { if (it) controller.jog(jogSpeed.toDouble(), 0.0) else controller.stopJog() }
                            HoldButton("▲") { if (it) controller.jog(0.0, jogSpeed.toDouble()) else controller.stopJog() }
                            HoldButton("▼") { if (it) controller.jog(0.0, -jogSpeed.toDouble()) else controller.stopJog() }
                        }
                    }

                    Section("4. Check directions") {
                        Text(
                            "Turns right for a second, asks you which way it went, then the same for tilt. Do this once before the pan test.",
                            style = MaterialTheme.typography.bodySmall,
                        )
                        Button(onClick = controller::checkDirections, enabled = !ui.busy) { Text("Check directions") }
                        Text(
                            "Signs: pan wire ${ui.panWireSign}, pan sensor ${ui.panSensorSign}, tilt wire ${ui.tiltWireSign}, tilt sensor ${ui.tiltSensorSign}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }

                    Section("5. Pan test") {
                        Text("Move to where the shot should start, then tap Set start. Do the same for the end.", style = MaterialTheme.typography.bodySmall)
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Button(onClick = controller::setStart) { Text("Set start") }
                            Button(onClick = controller::setEnd) { Text("Set end") }
                        }
                        Text(
                            "Start: ${ui.startPan?.let { "%+.1f°".format(it) } ?: "–"}   End: ${ui.endPan?.let { "%+.1f°".format(it) } ?: "–"}",
                            fontFamily = FontFamily.Monospace,
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            FilterChip(selected = ui.direction == PanDirection.LEFT, onClick = { controller.setDirection(PanDirection.LEFT) }, label = { Text("Left") })
                            FilterChip(selected = ui.direction == PanDirection.RIGHT, onClick = { controller.setDirection(PanDirection.RIGHT) }, label = { Text("Right") })
                        }
                        Text("Time: ${ui.seconds.toInt()} s", style = MaterialTheme.typography.bodySmall)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf(5, 10, 20, 30).forEach { s ->
                                FilterChip(selected = ui.seconds.toInt() == s, onClick = { controller.setSeconds(s.toDouble()) }, label = { Text("$s s") })
                            }
                        }
                        Slider(value = ui.seconds.toFloat(), onValueChange = { controller.setSeconds(it.toDouble().let { v -> Math.round(v).toDouble() }) }, valueRange = 2f..60f)
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text("Go back to the start afterwards", modifier = Modifier.weight(1f))
                            Switch(checked = ui.backToStartAfter, onCheckedChange = controller::setBackToStartAfter)
                        }
                        ui.plan?.let { plan ->
                            Text(
                                "Pans ${"%.0f".format(plan.totalDeg)}° ${ui.direction.name.lowercase()} · average ${"%.1f".format(plan.averageDegPerSec)}°/s, fastest ${"%.1f".format(plan.peakDegPerSec)}°/s",
                            )
                            plan.warnings.forEach { Text(it.message, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            OutlinedButton(onClick = controller::goToStart, enabled = ui.startPan != null && !ui.busy) { Text("Go to start") }
                            Button(onClick = controller::runPan, enabled = ui.plan != null && !ui.busy) { Text("Run pan") }
                        }
                        ui.lastRunError?.let { Text("Last pan: worst tracking error ${"%.1f".format(it)}°", style = MaterialTheme.typography.bodySmall) }
                    }

                    if (ui.status.isNotBlank()) Text(ui.status, fontWeight = FontWeight.SemiBold)

                    Section("Log") {
                        log.takeLast(25).reversed().forEach {
                            Text(it, style = MaterialTheme.typography.bodySmall, fontFamily = FontFamily.Monospace)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun Section(title: String, content: @Composable () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
        content()
    }
}

/** A button that reports true while held and false when let go. */
@Composable
private fun HoldButton(label: String, onHeld: (Boolean) -> Unit) {
    val currentOnHeld by androidx.compose.runtime.rememberUpdatedState(onHeld)
    Box(
        modifier = Modifier
            .size(64.dp)
            .background(MaterialTheme.colorScheme.primaryContainer, RoundedCornerShape(14.dp))
            .pointerInput(Unit) {
                detectTapGestures(onPress = {
                    currentOnHeld(true)
                    try {
                        tryAwaitRelease()
                    } finally {
                        currentOnHeld(false)
                    }
                })
            },
        contentAlignment = Alignment.Center,
    ) {
        Text(label, fontSize = 26.sp, color = MaterialTheme.colorScheme.onPrimaryContainer)
    }
}
