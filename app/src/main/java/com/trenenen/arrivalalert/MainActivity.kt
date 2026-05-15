package com.trenenen.arrivalalert

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.EaseInOut
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.foundation.Canvas
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.ArrowForward
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DirectionsSubway
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.PlayCircleOutline
import androidx.compose.material.icons.filled.Science
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import kotlin.math.sqrt
import androidx.compose.ui.draw.rotate
import kotlin.math.sin
import kotlin.math.cos
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.viewmodel.compose.viewModel
import com.trenenen.arrivalalert.data.Station
import com.trenenen.arrivalalert.ui.TripUiState
import com.trenenen.arrivalalert.ui.TripViewModel

// ── Design tokens ─────────────────────────────────────────────────────────────
private val NavyDark    = Color(0xFF060C1A)
private val NavyMid     = Color(0xFF0F172A)
private val NavyCard    = Color(0xFF1E293B)
private val NavyBorder  = Color(0xFF334155)
private val LRT1Color   = Color(0xFFEF4444)
private val LRT2Color   = Color(0xFFA855F7)
private val MRT3Color   = Color(0xFFF59E0B)
private val CyanAccent  = Color(0xFF38BDF8)
private val GreenActive = Color(0xFF4ADE80)
private val TextPri     = Color(0xFFF8FAFC)
private val TextSec     = Color(0xFF94A3B8)
private val TextMuted   = Color(0xFF475569)

private fun lineColor(line: String) = when (line) {
    "LRT-1" -> LRT1Color
    "LRT-2" -> LRT2Color
    "MRT-3" -> MRT3Color
    else    -> CyanAccent
}

// ── Activity ──────────────────────────────────────────────────────────────────
class MainActivity : ComponentActivity() {
    private val tripViewModel: TripViewModel by viewModels()

    private val backgroundPermLauncher =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
            if (!granted) tripViewModel.setPermissionDenied()
        }

    private val foregroundPermLauncher =
        registerForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { grants ->
            if (grants.values.all { it }) requestBackgroundPermission()
            else tripViewModel.setPermissionDenied()
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        requestForegroundPermissions()
        setContent {
            AppTheme {
                val vm: TripViewModel = viewModel(factory = defaultViewModelProviderFactory)
                val state by vm.state.collectAsState()
                val snackbarHostState = remember { SnackbarHostState() }

                if (state.showPermissionDeniedMessage) {
                    LaunchedEffect(state.showPermissionDeniedMessage) {
                        snackbarHostState.showSnackbar(
                            "Go to Settings → Permissions → Location → Allow all the time"
                        )
                        vm.clearPermissionDenied()
                    }
                }

                Scaffold(
                    containerColor = NavyDark,
                    snackbarHost = {
                        SnackbarHost(snackbarHostState) { data -> Snackbar(snackbarData = data) }
                    }
                ) { padding ->
                    Box(Modifier.padding(padding).fillMaxSize()) {
                        when {
                            state.showArrivalSuccess -> ArrivalSuccessScreen(vm)
                            state.monitoringEnabled  -> ActiveTripScreen(state, vm)
                            else                     -> HomeScreen(state, vm)
                        }
                    }
                }
            }
        }
    }

    private fun requestForegroundPermissions() {
        val foreground = listOf(
            Manifest.permission.ACCESS_COARSE_LOCATION,
            Manifest.permission.ACCESS_FINE_LOCATION
        )
        val missing = foreground.filter {
            ContextCompat.checkSelfPermission(this, it) != PackageManager.PERMISSION_GRANTED
        }
        if (missing.isNotEmpty()) foregroundPermLauncher.launch(missing.toTypedArray())
        else requestBackgroundPermission()
    }

    private fun requestBackgroundPermission() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val already = ContextCompat.checkSelfPermission(
                this, Manifest.permission.ACCESS_BACKGROUND_LOCATION
            ) == PackageManager.PERMISSION_GRANTED
            if (!already) backgroundPermLauncher.launch(Manifest.permission.ACCESS_BACKGROUND_LOCATION)
        }
    }
}

// ── Theme ─────────────────────────────────────────────────────────────────────
@Composable
private fun AppTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = darkColorScheme(
            primary = CyanAccent,
            onPrimary = NavyDark,
            background = NavyDark,
            surface = NavyCard,
            onSurface = TextPri,
            onBackground = TextPri,
            surfaceVariant = NavyMid,
            outline = NavyBorder
        ),
        content = content
    )
}

// ── Home Screen ───────────────────────────────────────────────────────────────
@Composable
private fun HomeScreen(state: TripUiState, vm: TripViewModel) {
    Column(Modifier.fillMaxSize().background(NavyDark)) {
        AppHeader()
        LineFilterRow(state.lineFilter, vm::setLineFilter)
        LazyColumn(
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(state.filteredStations, key = { it.id }) { station ->
                StationCard(
                    station = station,
                    isSelected = station.id == state.selectedStationId,
                    onClick = { vm.selectStation(station.id) }
                )
            }
            item { Spacer(Modifier.height(8.dp)) }
        }
        AnimatedVisibility(
            visible = state.showTestMode,
            enter = expandVertically(),
            exit = shrinkVertically()
        ) {
            TestModePanel(state, vm)
        }
        BottomControls(state, vm)
    }
}

@Composable
private fun AppHeader() {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(Brush.verticalGradient(listOf(NavyMid, NavyDark)))
            .padding(horizontal = 20.dp, vertical = 16.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(44.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(CyanAccent.copy(alpha = 0.15f)),
            contentAlignment = Alignment.Center
        ) {
            androidx.compose.material3.Icon(
                imageVector = Icons.Filled.DirectionsSubway,
                contentDescription = null,
                tint = CyanAccent,
                modifier = Modifier.size(26.dp)
            )
        }
        Spacer(Modifier.width(14.dp))
        Column {
            Text(
                text = "Riles",
                color = TextPri,
                fontSize = 22.sp,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = "LRT · MRT Philippines",
                color = TextMuted,
                fontSize = 12.sp
            )
        }
    }
}

@Composable
private fun LineFilterRow(selected: String, onSelect: (String) -> Unit) {
    LazyRow(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        val filters = listOf("ALL", "LRT-1", "LRT-2", "MRT-3")
        items(filters) { filter ->
            val isSelected = filter == selected
            val activeColor = when (filter) {
                "LRT-1" -> LRT1Color
                "LRT-2" -> LRT2Color
                "MRT-3" -> MRT3Color
                else    -> CyanAccent
            }
            FilterChip(
                selected = isSelected,
                onClick = { onSelect(filter) },
                label = {
                    Text(
                        filter,
                        fontSize = 12.sp,
                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal
                    )
                },
                colors = FilterChipDefaults.filterChipColors(
                    selectedContainerColor = activeColor,
                    selectedLabelColor = if (filter == "ALL") NavyDark else Color.White,
                    containerColor = NavyCard,
                    labelColor = TextSec
                ),
                border = FilterChipDefaults.filterChipBorder(
                    enabled = true,
                    selected = isSelected,
                    borderColor = NavyBorder,
                    selectedBorderColor = Color.Transparent
                )
            )
        }
    }
}

@Composable
private fun StationCard(station: Station, isSelected: Boolean, onClick: () -> Unit) {
    val lc = lineColor(station.line)
    Card(
        modifier = Modifier.fillMaxWidth().clickable(onClick = onClick),
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (isSelected) lc.copy(alpha = 0.10f) else NavyCard
        ),
        border = if (isSelected) BorderStroke(1.dp, lc.copy(alpha = 0.7f))
                 else BorderStroke(1.dp, NavyBorder)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                Modifier
                    .width(4.dp)
                    .height(38.dp)
                    .clip(RoundedCornerShape(2.dp))
                    .background(lc)
            )
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Text(station.name, color = TextPri, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                Text(station.line, color = lc, fontSize = 12.sp, fontWeight = FontWeight.Medium)
            }
            if (isSelected) {
                androidx.compose.material3.Icon(
                    imageVector = Icons.Filled.CheckCircle,
                    contentDescription = null,
                    tint = lc,
                    modifier = Modifier.size(22.dp)
                )
            }
        }
    }
}

@Composable
private fun BottomControls(state: TripUiState, vm: TripViewModel) {
    Surface(color = NavyMid, tonalElevation = 4.dp) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Button(
                onClick = vm::startMonitoring,
                modifier = Modifier.fillMaxWidth().height(52.dp),
                enabled = state.selectedStationId != null,
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = CyanAccent,
                    contentColor = NavyDark,
                    disabledContainerColor = NavyCard,
                    disabledContentColor = TextMuted
                )
            ) {
                androidx.compose.material3.Icon(
                    imageVector = Icons.Filled.PlayArrow,
                    contentDescription = null,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = if (state.selectedStation != null)
                        "Start → ${state.selectedStation!!.name}"
                    else "Select a station above",
                    fontWeight = FontWeight.Bold,
                    fontSize = 14.sp
                )
            }
            OutlinedButton(
                onClick = vm::toggleTestMode,
                modifier = Modifier.fillMaxWidth().height(44.dp),
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = TextSec),
                border = BorderStroke(1.dp, if (state.showTestMode) CyanAccent else NavyBorder)
            ) {
                androidx.compose.material3.Icon(
                    imageVector = Icons.Filled.Science,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(Modifier.width(6.dp))
                Text("Test Mode", fontSize = 13.sp)
                Spacer(Modifier.width(4.dp))
                androidx.compose.material3.Icon(
                    imageVector = if (state.showTestMode) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp)
                )
            }
        }
    }
}

// ── Test Mode Panel ───────────────────────────────────────────────────────────
@Composable
private fun TestModePanel(state: TripUiState, vm: TripViewModel) {
    Surface(color = NavyMid.copy(alpha = 0.95f)) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    androidx.compose.material3.Icon(
                        imageVector = Icons.Filled.Science,
                        contentDescription = null,
                        tint = CyanAccent,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(8.dp))
                    Text("Real Location Test", color = TextPri, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                }
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(NavyCard)
                        .clickable { vm.toggleTestMode() }
                        .padding(horizontal = 12.dp, vertical = 6.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        androidx.compose.material3.Icon(
                            imageVector = Icons.Filled.ArrowBack,
                            contentDescription = "Close",
                            tint = TextSec,
                            modifier = Modifier.size(14.dp)
                        )
                        Spacer(Modifier.width(4.dp))
                        Text("Close", color = TextSec, fontSize = 12.sp)
                    }
                }
            }
            Text(
                "Pin a spot near you using your real GPS. Walk there and the alert fires through your earphones.",
                color = TextMuted,
                fontSize = 12.sp
            )

            // Step 1: Get GPS location
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(NavyCard)
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text("STEP 1 — Your current position", color = CyanAccent, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                Text(state.testGpsStatus, color = if (state.hasTestLocation) GreenActive else TextSec, fontSize = 13.sp)
                Button(
                    onClick = vm::fetchCurrentLocation,
                    modifier = Modifier.fillMaxWidth().height(40.dp),
                    shape = RoundedCornerShape(10.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = CyanAccent.copy(alpha = 0.15f),
                        contentColor = CyanAccent
                    )
                ) {
                    androidx.compose.material3.Icon(Icons.Filled.LocationOn, null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(if (state.hasTestLocation) "Refresh location" else "Get my location", fontSize = 13.sp)
                }
            }

            // Step 2: Set destination offset
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(NavyCard)
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("STEP 2 — Pin destination offset", color = CyanAccent, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                    if (state.testOffsetNorthM != 0 || state.testOffsetEastM != 0) {
                        TextButton(
                            onClick = vm::resetTestOffset,
                            contentPadding = PaddingValues(horizontal = 6.dp, vertical = 0.dp)
                        ) { Text("Reset", color = TextMuted, fontSize = 11.sp) }
                    }
                }
                Text(
                    buildPinSummary(state.testOffsetNorthM, state.testOffsetEastM),
                    color = if (state.testOffsetNorthM == 0 && state.testOffsetEastM == 0) TextMuted else TextPri,
                    fontSize = 13.sp
                )
                OffsetRow("N / S", state.testOffsetNorthM, "N", "S",
                    { vm.setTestOffsetNorth(-5) }, { vm.setTestOffsetNorth(+5) })
                OffsetRow("E / W", state.testOffsetEastM, "E", "W",
                    { vm.setTestOffsetEast(-5) }, { vm.setTestOffsetEast(+5) })
            }

            // Step 3: Arrival radius
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(NavyCard)
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text("STEP 3 — Alert fires within", color = CyanAccent, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(5, 10, 15, 20).forEach { r ->
                        val selected = state.testRadiusM == r
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .background(if (selected) CyanAccent else NavyBorder.copy(alpha = 0.5f))
                                .clickable { vm.setTestRadius(r) }
                                .padding(horizontal = 14.dp, vertical = 8.dp)
                        ) {
                            Text("${r}m", color = if (selected) NavyDark else TextSec,
                                fontSize = 13.sp, fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal)
                        }
                    }
                }
            }

            // Start test button
            Button(
                onClick = vm::startTestMonitoring,
                modifier = Modifier.fillMaxWidth().height(50.dp),
                shape = RoundedCornerShape(14.dp),
                enabled = state.hasTestLocation,
                colors = ButtonDefaults.buttonColors(
                    containerColor = GreenActive.copy(alpha = 0.15f),
                    contentColor = GreenActive,
                    disabledContainerColor = NavyCard,
                    disabledContentColor = TextMuted
                )
            ) {
                androidx.compose.material3.Icon(Icons.Filled.PlayCircleOutline, null, modifier = Modifier.size(20.dp))
                Spacer(Modifier.width(8.dp))
                Text("Start Real-World Test", fontWeight = FontWeight.Bold, fontSize = 14.sp)
            }

            // Status message
            state.testStatusMessage?.let { msg ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(TextSec.copy(0.08f))
                        .padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    androidx.compose.material3.Icon(Icons.Filled.Info, null, tint = TextSec, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(msg, color = TextSec, fontSize = 13.sp)
                }
            }
        }
    }
}

private fun buildPinSummary(northM: Int, eastM: Int): String {
    if (northM == 0 && eastM == 0) return "Pin is at your current position (0m offset)"
    val parts = mutableListOf<String>()
    if (northM != 0) parts.add("${Math.abs(northM)}m ${if (northM > 0) "North" else "South"}")
    if (eastM != 0) parts.add("${Math.abs(eastM)}m ${if (eastM > 0) "East" else "West"}")
    return "Pin is ${parts.joinToString(" + ")} of you"
}

@Composable
private fun OffsetRow(
    label: String,
    value: Int,
    positiveLabel: String,
    negativeLabel: String,
    onDecrement: () -> Unit,
    onIncrement: () -> Unit
) {
    val dirLabel = when { value > 0 -> positiveLabel; value < 0 -> negativeLabel; else -> "—" }
    val displayColor = if (value != 0) CyanAccent else TextMuted
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text(label, color = TextMuted, fontSize = 12.sp, modifier = Modifier.width(36.dp))
        Box(
            modifier = Modifier.size(34.dp).clip(RoundedCornerShape(8.dp))
                .background(NavyBorder.copy(alpha = 0.5f)).clickable(onClick = onDecrement),
            contentAlignment = Alignment.Center
        ) { Text("−", color = TextSec, fontSize = 18.sp, fontWeight = FontWeight.Bold) }
        Box(
            modifier = Modifier.weight(1f).clip(RoundedCornerShape(8.dp))
                .background(NavyMid).padding(vertical = 8.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = if (value == 0) "0 m" else "${Math.abs(value)} m  $dirLabel",
                color = displayColor, fontSize = 13.sp, fontWeight = FontWeight.SemiBold
            )
        }
        Box(
            modifier = Modifier.size(34.dp).clip(RoundedCornerShape(8.dp))
                .background(NavyBorder.copy(alpha = 0.5f)).clickable(onClick = onIncrement),
            contentAlignment = Alignment.Center
        ) { Text("+", color = TextSec, fontSize = 18.sp, fontWeight = FontWeight.Bold) }
    }
}

// ── Arrival Success Screen ────────────────────────────────────────────────────
@Composable
private fun ArrivalSuccessScreen(vm: TripViewModel) {
    val infiniteTransition = rememberInfiniteTransition(label = "glow")
    val glowAlpha by infiniteTransition.animateFloat(
        initialValue = 0.15f, targetValue = 0.35f,
        animationSpec = infiniteRepeatable(tween(1000, easing = EaseInOut), RepeatMode.Reverse),
        label = "glow"
    )
    Column(
        modifier = Modifier.fillMaxSize().background(NavyDark).padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Box(contentAlignment = Alignment.Center) {
            Box(
                Modifier.size(140.dp).clip(CircleShape)
                    .background(GreenActive.copy(alpha = glowAlpha))
            )
            Box(
                Modifier.size(110.dp).clip(CircleShape)
                    .background(GreenActive.copy(alpha = 0.18f)),
                contentAlignment = Alignment.Center
            ) {
                androidx.compose.material3.Icon(
                    imageVector = Icons.Filled.CheckCircle,
                    contentDescription = null,
                    tint = GreenActive,
                    modifier = Modifier.size(72.dp)
                )
            }
        }
        Spacer(Modifier.height(32.dp))
        Text("Arrived!", color = GreenActive, fontSize = 40.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(8.dp))
        Text(
            "You reached the test pin.",
            color = TextSec,
            fontSize = 16.sp,
            textAlign = TextAlign.Center
        )
        Spacer(Modifier.height(56.dp))
        Button(
            onClick = vm::dismissArrival,
            modifier = Modifier.fillMaxWidth().height(52.dp),
            shape = RoundedCornerShape(14.dp),
            colors = ButtonDefaults.buttonColors(containerColor = GreenActive, contentColor = NavyDark)
        ) {
            Text("Done", fontWeight = FontWeight.Bold, fontSize = 16.sp)
        }
    }
}

// ── Radar View ────────────────────────────────────────────────────────────────
@Composable
private fun RadarView(relNorthM: Float?, relEastM: Float?, radiusM: Float, distanceM: Float?, userHeading: Float? = null) {
    val context = androidx.compose.ui.platform.LocalContext.current
    var azimuth by remember { androidx.compose.runtime.mutableFloatStateOf(0f) }
    androidx.compose.runtime.DisposableEffect(Unit) {
        val sm = context.getSystemService(android.content.Context.SENSOR_SERVICE) as android.hardware.SensorManager
        val sensor = sm.getDefaultSensor(android.hardware.Sensor.TYPE_ROTATION_VECTOR)
        val rotMat = FloatArray(9); val ori = FloatArray(3)
        val listener = object : android.hardware.SensorEventListener {
            override fun onSensorChanged(event: android.hardware.SensorEvent) {
                android.hardware.SensorManager.getRotationMatrixFromVector(rotMat, event.values)
                android.hardware.SensorManager.getOrientation(rotMat, ori)
                val deg = Math.toDegrees(ori[0].toDouble()).toFloat()
                val diff = ((deg - azimuth + 540f) % 360f) - 180f
                azimuth += diff * 0.35f
            }
            override fun onAccuracyChanged(s: android.hardware.Sensor?, a: Int) {}
        }
        sensor?.let { sm.registerListener(listener, it, android.hardware.SensorManager.SENSOR_DELAY_GAME) }
        onDispose { sm.unregisterListener(listener) }
    }

    val dist = distanceM ?: 0f
    val north = relNorthM ?: 0f
    val east  = relEastM  ?: 0f
    // Auto-scale: pin always fits with breathing room
    val maxRange = maxOf(sqrt(north * north + east * east) * 1.7f, radiusM * 3f, 20f)

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 8.dp),
        contentAlignment = Alignment.Center
    ) {
        Box(modifier = Modifier.size(260.dp).rotate(-azimuth), contentAlignment = Alignment.Center) {
            Canvas(modifier = Modifier.size(260.dp)) {
                val cx = size.width / 2f
                val cy = size.height / 2f
                val r  = size.width / 2f - 24.dp.toPx()
                val dashEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 6f))

                // Background fill
                drawCircle(color = Color(0xFF1E293B), radius = r)
                // Outer border
                drawCircle(color = Color(0xFF334155), radius = r, style = Stroke(1.dp.toPx()))
                // Inner rings
                drawCircle(color = Color(0xFF334155).copy(alpha = 0.5f), radius = r * 0.66f, style = Stroke(1.dp.toPx()))
                drawCircle(color = Color(0xFF334155).copy(alpha = 0.5f), radius = r * 0.33f, style = Stroke(1.dp.toPx()))
                // N-S axis
                drawLine(Color(0xFF334155).copy(alpha = 0.6f), Offset(cx, cy - r), Offset(cx, cy + r), 1.dp.toPx())
                // E-W axis
                drawLine(Color(0xFF334155).copy(alpha = 0.6f), Offset(cx - r, cy), Offset(cx + r, cy), 1.dp.toPx())

                // Pin is always at center — user moves around it
                val geofencePx = if (distanceM != null) radiusM * (r / maxRange) else radiusM * (r / maxRange)
                drawCircle(LRT1Color.copy(alpha = 0.12f), geofencePx, Offset(cx, cy))
                drawCircle(LRT1Color.copy(alpha = 0.55f), geofencePx, Offset(cx, cy), style = Stroke(1.5.dp.toPx()))
                // Pin dot (red) at center
                drawCircle(LRT1Color, 9.dp.toPx(), Offset(cx, cy))
                drawCircle(Color.White.copy(alpha = 0.6f), 4.dp.toPx(), Offset(cx, cy))

                if (distanceM != null) {
                    val scale = r / maxRange
                    // User is at inverse of the relative offset:
                    // relNorthM > 0 means pin is north of user → user is SOUTH of pin → userY > cy
                    // relEastM  > 0 means pin is east  of user → user is WEST  of pin → userX < cx
                    val rawUserX = cx - east  * scale
                    val rawUserY = cy + north * scale

                    // Clamp user dot to within the radar circle
                    val vecX = rawUserX - cx
                    val vecY = rawUserY - cy
                    val vecLen = sqrt(vecX * vecX + vecY * vecY)
                    val (userX, userY) = if (vecLen <= r * 0.95f) Pair(rawUserX, rawUserY)
                    else Pair(cx + vecX / vecLen * r * 0.92f, cy + vecY / vecLen * r * 0.92f)

                    // Dashed line: pin → user
                    drawLine(
                        color = CyanAccent.copy(alpha = 0.35f),
                        start = Offset(cx, cy),
                        end   = Offset(userX, userY),
                        strokeWidth = 1.5.dp.toPx(),
                        pathEffect = dashEffect
                    )

                    // User arrowhead — points in direction of travel
                    val headRad = Math.toRadians((userHeading ?: 0f).toDouble()).toFloat()
                    val aLen = 18.dp.toPx(); val aWing = 9.dp.toPx()
                    val tipX2 = userX + sin(headRad) * aLen
                    val tipY2 = userY - cos(headRad) * aLen
                    val lx = userX + sin(headRad + 2.45f) * aWing
                    val ly = userY - cos(headRad + 2.45f) * aWing
                    val rx = userX + sin(headRad - 2.45f) * aWing
                    val ry = userY - cos(headRad - 2.45f) * aWing
                    val arrowPath = androidx.compose.ui.graphics.Path().apply {
                        moveTo(tipX2, tipY2); lineTo(lx, ly)
                        lineTo(userX - sin(headRad)*aWing*0.35f, userY + cos(headRad)*aWing*0.35f)
                        lineTo(rx, ry); close()
                    }
                    drawPath(arrowPath, CyanAccent.copy(alpha = 0.35f))
                    drawPath(arrowPath, CyanAccent, style = Stroke(2.dp.toPx()))
                } else {
                    // No fix yet — static arrow placeholder
                    val px = cx; val py = cy + r * 0.55f
                    val pLen = 14.dp.toPx(); val pWing = 7.dp.toPx()
                    val ph = androidx.compose.ui.graphics.Path().apply {
                        moveTo(px, py - pLen); lineTo(px - pWing, py + pLen*0.3f)
                        lineTo(px, py); lineTo(px + pWing, py + pLen*0.3f); close()
                    }
                    drawPath(ph, CyanAccent.copy(alpha = 0.25f))
                    drawPath(ph, CyanAccent.copy(alpha = 0.45f), style = Stroke(1.5.dp.toPx()))
                }
            }

            // Compass labels
            Text("N", color = CyanAccent, fontSize = 11.sp, fontWeight = FontWeight.Bold,
                modifier = Modifier.align(Alignment.TopCenter).padding(top = 4.dp).rotate(azimuth))
            Text("S", color = TextMuted,  fontSize = 11.sp, fontWeight = FontWeight.Bold,
                modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 4.dp).rotate(azimuth))
            Text("W", color = TextMuted,  fontSize = 11.sp, fontWeight = FontWeight.Bold,
                modifier = Modifier.align(Alignment.CenterStart).padding(start = 4.dp).rotate(azimuth))
            Text("E", color = TextMuted,  fontSize = 11.sp, fontWeight = FontWeight.Bold,
                modifier = Modifier.align(Alignment.CenterEnd).padding(end = 4.dp).rotate(azimuth))

            // Center label
            if (distanceM == null) {
                Text("Waiting for\nGPS fix...", color = TextMuted, fontSize = 11.sp,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.align(Alignment.Center).padding(top = 24.dp))
            }
        }

        // Legend
    }
    // Legend row below radar
    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(Modifier.size(10.dp).clip(CircleShape).background(CyanAccent))
        Spacer(Modifier.width(4.dp))
        Text("You", color = TextMuted, fontSize = 11.sp)
        Spacer(Modifier.width(16.dp))
        Box(Modifier.size(10.dp).clip(CircleShape).background(LRT1Color))
        Spacer(Modifier.width(4.dp))
        Text("Pin", color = TextMuted, fontSize = 11.sp)
        if (distanceM != null) {
            Spacer(Modifier.width(16.dp))
            Text("Range: %.0fm".format(maxOf(sqrt((relNorthM ?: 0f) * (relNorthM ?: 0f) + (relEastM ?: 0f) * (relEastM ?: 0f)) * 1.7f, radiusM * 3f, 20f)),
                color = TextMuted, fontSize = 11.sp)
        }
    }
}

// ── Live Distance Card ────────────────────────────────────────────────────────
@Composable
private fun LiveDistanceCard(distanceM: Float?, relNorthM: Float?, relEastM: Float?) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = NavyCard),
        border = BorderStroke(1.dp, CyanAccent.copy(alpha = 0.35f))
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                "PIN DISTANCE",
                color = CyanAccent,
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 1.5.sp
            )
            if (distanceM == null) {
                Text("Waiting for GPS fix...", color = TextMuted, fontSize = 14.sp)
            } else {
                // Big distance number
                val distText = if (distanceM < 1000f) "%.1f m".format(distanceM)
                               else "%.2f km".format(distanceM / 1000f)
                Text(
                    distText,
                    color = if (distanceM < 15f) GreenActive else TextPri,
                    fontSize = 36.sp,
                    fontWeight = FontWeight.Bold
                )
                // Directional breakdown — pin relative to user
                val north = relNorthM ?: 0f
                val east  = relEastM  ?: 0f
                fun fmt(v: Float) = if (kotlin.math.abs(v) >= 10f) "%.0fm".format(kotlin.math.abs(v))
                                    else "%.1fm".format(kotlin.math.abs(v))
                val nsLabel = when { north > 0.2f -> "${fmt(north)} N"; north < -0.2f -> "${fmt(north)} S"; else -> null }
                val ewLabel = when { east  > 0.2f -> "${fmt(east)} E";  east  < -0.2f -> "${fmt(east)} W";  else -> null }
                val dirLine = listOfNotNull(nsLabel, ewLabel).joinToString("  ·  ")
                if (dirLine.isNotBlank()) {
                    Text(
                        "Pin is  $dirLine  from you",
                        color = TextSec,
                        fontSize = 13.sp,
                        textAlign = TextAlign.Center
                    )
                }
                // Visual compass strip
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(8.dp))
                        .background(NavyMid)
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    val arrowNS = when { north > 0.2f -> "↑ N"; north < -0.2f -> "↓ S"; else -> "— " }
                    val arrowEW = when { east  > 0.2f -> "E →"; east  < -0.2f -> "← W"; else -> " —" }
                    Text(arrowNS, color = if (kotlin.math.abs(north) > 0.2f) CyanAccent else TextMuted, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                    Text("( 0 , 0 )  pin", color = TextMuted, fontSize = 12.sp)
                    Text(arrowEW, color = if (kotlin.math.abs(east)  > 0.2f) CyanAccent else TextMuted, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                }
            }
        }
    }
}

// ── Active Trip Screen ────────────────────────────────────────────────────────
@Composable
private fun ActiveTripScreen(state: TripUiState, vm: TripViewModel) {
    val destination = if (state.testMonitoringActive) null else state.selectedStation

    val infiniteTransition = rememberInfiniteTransition(label = "pulse")
    val pulseScale by infiniteTransition.animateFloat(
        initialValue = 1f,
        targetValue = 1.08f,
        animationSpec = infiniteRepeatable(
            animation = tween(1400, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "scale"
    )
    val ringAlpha by infiniteTransition.animateFloat(
        initialValue = 0.08f,
        targetValue = 0.22f,
        animationSpec = infiniteRepeatable(
            animation = tween(1400, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "alpha"
    )

    val scrollState = androidx.compose.foundation.rememberScrollState()
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(NavyDark)
            .verticalScroll(scrollState)
            .padding(horizontal = 24.dp, vertical = 32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Top
    ) {
        // Back button — only shown in test mode
        if (state.testMonitoringActive) {
            Row(modifier = Modifier.fillMaxWidth()) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(12.dp))
                        .background(NavyCard)
                        .clickable { vm.stopMonitoring() }
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        androidx.compose.material3.Icon(
                            imageVector = Icons.Filled.ArrowBack,
                            contentDescription = "Back",
                            tint = TextSec,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text("Back", color = TextSec, fontSize = 13.sp)
                    }
                }
            }
            Spacer(Modifier.height(16.dp))
        }

        // Active badge
        Row(
            modifier = Modifier
                .clip(RoundedCornerShape(20.dp))
                .background(GreenActive.copy(alpha = 0.14f))
                .padding(horizontal = 16.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(Modifier.size(8.dp).clip(CircleShape).background(GreenActive))
            Spacer(Modifier.width(8.dp))
            Text(
                if (state.testMonitoringActive) "Test Mode Active" else "Monitoring Active",
                color = GreenActive, fontSize = 13.sp, fontWeight = FontWeight.Bold
            )
        }

        Spacer(Modifier.height(24.dp))

        if (state.testMonitoringActive) {
            // Radar replaces destination card in test mode
            RadarView(
                relNorthM   = state.testLiveRelNorthM,
                relEastM    = state.testLiveRelEastM,
                radiusM     = state.testRadiusM.toFloat(),
                distanceM   = state.testLiveDistanceM,
                userHeading = state.testLiveHeading
            )
        } else {
            // Normal station mode — pulse card
            val lc = destination?.let { lineColor(it.line) } ?: CyanAccent
            Box(contentAlignment = Alignment.Center) {
                Box(
                    Modifier
                        .size(224.dp)
                        .scale(pulseScale)
                        .clip(RoundedCornerShape(32.dp))
                        .background(lc.copy(alpha = ringAlpha))
                )
                Card(
                    modifier = Modifier.size(200.dp),
                    shape = RoundedCornerShape(28.dp),
                    colors = CardDefaults.cardColors(containerColor = NavyCard),
                    border = BorderStroke(1.5.dp, lc.copy(alpha = 0.65f))
                ) {
                    Column(
                        modifier = Modifier.fillMaxSize().padding(20.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        androidx.compose.material3.Icon(
                            imageVector = Icons.Filled.LocationOn,
                            contentDescription = null,
                            tint = lc,
                            modifier = Modifier.size(38.dp)
                        )
                        Spacer(Modifier.height(12.dp))
                        Text(
                            text = destination?.name ?: "—",
                            color = TextPri,
                            fontSize = 20.sp,
                            fontWeight = FontWeight.Bold,
                            textAlign = TextAlign.Center
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = destination?.line ?: "",
                            color = lc,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Medium
                        )
                    }
                }
            }
        }

        Spacer(Modifier.height(16.dp))

        // Live distance tracker — only shown during test mode
        if (state.testMonitoringActive) {
            LiveDistanceCard(
                distanceM = state.testLiveDistanceM,
                relNorthM = state.testLiveRelNorthM,
                relEastM = state.testLiveRelEastM
            )
            Spacer(Modifier.height(16.dp))
        } else {
            Text("Listening for your arrival...", color = TextMuted, fontSize = 14.sp)
            Text("Keep your earphones connected", color = TextMuted, fontSize = 12.sp)
            Spacer(Modifier.height(48.dp))
        }

        // Test alert sound button
        OutlinedButton(
            onClick = vm::testAlertSound,
            modifier = Modifier.fillMaxWidth().height(46.dp),
            shape = RoundedCornerShape(14.dp),
            colors = ButtonDefaults.outlinedButtonColors(contentColor = CyanAccent),
            border = BorderStroke(1.dp, CyanAccent.copy(alpha = 0.4f))
        ) {
            androidx.compose.material3.Icon(
                imageVector = Icons.Filled.VolumeUp,
                contentDescription = null,
                modifier = Modifier.size(18.dp)
            )
            Spacer(Modifier.width(8.dp))
            Text("Test Alert Sound", fontSize = 14.sp)
        }

        Spacer(Modifier.height(10.dp))

        // Stop button
        Button(
            onClick = vm::stopMonitoring,
            modifier = Modifier.fillMaxWidth().height(52.dp),
            shape = RoundedCornerShape(14.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = LRT1Color.copy(alpha = 0.15f),
                contentColor = LRT1Color
            )
        ) {
            androidx.compose.material3.Icon(
                imageVector = Icons.Filled.Stop,
                contentDescription = null,
                modifier = Modifier.size(20.dp)
            )
            Spacer(Modifier.width(8.dp))
            Text("Stop Monitoring", fontWeight = FontWeight.Bold, fontSize = 15.sp)
        }
    }
}
