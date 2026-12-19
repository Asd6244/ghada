package com.ghada.navigation.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ghada.navigation.state.NavigationViewModel
import kotlin.math.cos
import kotlin.math.sin

@Composable
fun CompassScreen(
    viewModel: NavigationViewModel,
    onRequestLocationPermission: ((Boolean) -> Unit) -> Unit
) {
    val state by viewModel.uiState.collectAsState()

    var latInput by remember { mutableStateOf("26.3592") }
    var lonInput by remember { mutableStateOf("43.9818") }
    var labelInput by remember { mutableStateOf("هدف البر") }

    LaunchedEffect(Unit) {
        onRequestLocationPermission { granted ->
            viewModel.onPermissionChanged(granted)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(
            text = "غضا — الملاحة والبوصلة",
            fontSize = 22.sp,
            fontWeight = FontWeight.Bold
        )

        Text(text = state.statusMessage, style = MaterialTheme.typography.bodyMedium)

        if (!state.hasLocationPermission) {
            Button(onClick = {
                onRequestLocationPermission { granted ->
                    viewModel.onPermissionChanged(granted)
                }
            }) {
                Text("منح صلاحية الموقع")
            }
        }

        Box(
            modifier = Modifier.size(240.dp),
            contentAlignment = Alignment.Center
        ) {
            val azimuth = state.azimuthDeg
            val targetBearing = state.bearingToTargetDeg

            Canvas(modifier = Modifier.fillMaxSize()) {
                val center = Offset(size.width / 2f, size.height / 2f)
                val radius = size.minDimension / 2f - 12f

                drawCircle(
                    color = Color.Gray,
                    radius = radius,
                    center = center,
                    style = Stroke(width = 4f)
                )

                // مؤشر الشمال يتجه حسب الانحراف المغناطيسي
                rotate(degrees = -azimuth, pivot = center) {
                    val northTip = Offset(center.x, center.y - radius + 14f)
                    val path = Path().apply {
                        moveTo(northTip.x, northTip.y)
                        lineTo(center.x - 16f, center.y)
                        lineTo(center.x + 16f, center.y)
                        close()
                    }
                    drawPath(path = path, color = Color.Red)
                }

                // سهم الوجهة إذا تم تحديد إحداثيات
                if (targetBearing != null) {
                    val relativeAngle = (targetBearing - azimuth).toFloat()
                    rotate(degrees = relativeAngle, pivot = center) {
                        val rad = Math.toRadians(-90.0)
                        val end = Offset(
                            center.x + (radius * 0.75f * cos(rad)).toFloat(),
                            center.y + (radius * 0.75f * sin(rad)).toFloat()
                        )
                        drawLine(
                            color = Color(0xFF1E88E5),
                            start = center,
                            end = end,
                            strokeWidth = 8f
                        )
                    }
                }
            }

            Text(
                text = "${state.azimuthDeg.toInt()}°",
                fontSize = 20.sp,
                fontWeight = FontWeight.Bold
            )
        }

        state.gps?.let { gps ->
            Text(
                text = "الإحداثيات: ${"%.5f".format(gps.latitude)}, ${"%.5f".format(gps.longitude)}",
                style = MaterialTheme.typography.bodySmall
            )
            Text(
                text = "السرعة: ${(gps.speedMps * 3.6f).toInt()} كم/س",
                style = MaterialTheme.typography.bodySmall
            )
        }

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(
                value = latInput,
                onValueChange = { latInput = it },
                label = { Text("خط العرض") },
                modifier = Modifier.weight(1f),
                singleLine = true
            )
            OutlinedTextField(
                value = lonInput,
                onValueChange = { lonInput = it },
                label = { Text("خط الطول") },
                modifier = Modifier.weight(1f),
                singleLine = true
            )
        }

        OutlinedTextField(
            value = labelInput,
            onValueChange = { labelInput = it },
            label = { Text("اسم الوجهة") },
            modifier = Modifier.fillMaxWidth(),
            singleLine = true
        )

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(onClick = {
                val lat = latInput.toDoubleOrNull()
                val lon = lonInput.toDoubleOrNull()
                if (lat != null && lon != null) {
                    viewModel.setTarget(lat, lon, labelInput.ifBlank { "وجهة" })
                }
            }) {
                Text("تثبيت الوجهة")
            }

            OutlinedButton(onClick = { viewModel.clearTarget() }) {
                Text("مسح")
            }
        }

        if (state.distanceMeters != null && state.bearingToTargetDeg != null) {
            val km = state.distanceMeters!! / 1000.0
            Text(
                text = "${state.targetLabel}: ${"%.2f".format(km)} كم | الاتجاه ${state.bearingToTargetDeg!!.toInt()}°",
                fontWeight = FontWeight.SemiBold
            )
        }
    }
}
