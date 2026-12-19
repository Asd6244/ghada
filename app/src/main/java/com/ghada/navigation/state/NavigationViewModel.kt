package com.ghada.navigation.state

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.ghada.navigation.location.GpsController
import com.ghada.navigation.location.GpsReading
import com.ghada.navigation.math.GeoMath
import com.ghada.navigation.sensor.CompassSensorController
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class NavigationUiState(
    val hasLocationPermission: Boolean = false,
    val gps: GpsReading? = null,
    val azimuthDeg: Float = 0f,
    val targetLat: Double? = null,
    val targetLon: Double? = null,
    val targetLabel: String = "",
    val distanceMeters: Double? = null,
    val bearingToTargetDeg: Double? = null,
    val statusMessage: String = "بانتظار صلاحية الموقع"
)

class NavigationViewModel(app: Application) : AndroidViewModel(app) {

    private val gpsController = GpsController(app)
    private val compassController = CompassSensorController(app)

    private val _uiState = MutableStateFlow(NavigationUiState())
    val uiState: StateFlow<NavigationUiState> = _uiState.asStateFlow()

    private var gpsJob: Job? = null
    private var compassJob: Job? = null

    fun onPermissionChanged(granted: Boolean) {
        _uiState.update {
            it.copy(
                hasLocationPermission = granted,
                statusMessage = if (granted) "جاري التقاط GPS والبوصلة..." else "تم رفض صلاحية الموقع"
            )
        }
        if (granted) {
            startSensors()
        } else {
            stopSensors()
        }
    }

    fun setTarget(lat: Double, lon: Double, label: String = "وجهة") {
        _uiState.update { state ->
            val current = state.gps
            val dist = current?.let { GeoMath.distanceMeters(it.latitude, it.longitude, lat, lon) }
            val brg = current?.let { GeoMath.bearingDegrees(it.latitude, it.longitude, lat, lon) }
            state.copy(
                targetLat = lat,
                targetLon = lon,
                targetLabel = label,
                distanceMeters = dist,
                bearingToTargetDeg = brg
            )
        }
    }

    fun clearTarget() {
        _uiState.update {
            it.copy(
                targetLat = null,
                targetLon = null,
                targetLabel = "",
                distanceMeters = null,
                bearingToTargetDeg = null
            )
        }
    }

    private fun startSensors() {
        if (gpsJob == null) {
            gpsJob = viewModelScope.launch {
                gpsController.locationUpdates()
                    .catch { e ->
                        _uiState.update { it.copy(statusMessage = "خطأ GPS: ${e.message}") }
                    }
                    .collect { reading ->
                        _uiState.update { state ->
                            val dist = if (state.targetLat != null && state.targetLon != null) {
                                GeoMath.distanceMeters(reading.latitude, reading.longitude, state.targetLat, state.targetLon)
                            } else null
                            val brg = if (state.targetLat != null && state.targetLon != null) {
                                GeoMath.bearingDegrees(reading.latitude, reading.longitude, state.targetLat, state.targetLon)
                            } else null
                            state.copy(
                                gps = reading,
                                distanceMeters = dist,
                                bearingToTargetDeg = brg,
                                statusMessage = "GPS نشط (دقة ${reading.accuracyMeters.toInt()} م)"
                            )
                        }
                    }
            }
        }

        if (compassJob == null) {
            compassJob = viewModelScope.launch {
                compassController.azimuthUpdates()
                    .catch { /* تجاهل إذا لم يتوفر مستشعر الدوران */ }
                    .collect { az ->
                        _uiState.update { it.copy(azimuthDeg = az) }
                    }
            }
        }
    }

    private fun stopSensors() {
        gpsJob?.cancel()
        gpsJob = null
        compassJob?.cancel()
        compassJob = null
    }

    override fun onCleared() {
        super.onCleared()
        stopSensors()
    }
}
