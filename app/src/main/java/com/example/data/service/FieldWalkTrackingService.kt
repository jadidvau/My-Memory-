package com.example.data.service

import android.Manifest
import android.annotation.SuppressLint
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.location.Location
import android.os.Build
import android.os.IBinder
import android.os.Looper
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R
import com.example.data.local.PerfectMemoryDatabase
import com.example.data.local.PreferencesManager
import com.example.data.local.WalkSessionEntity
import com.example.data.model.AppLanguage
import com.example.data.model.WalkPoint
import com.example.data.model.WalkSession
import com.example.data.model.WalkStop
import com.example.data.model.WalkStopKind
import com.google.android.gms.location.FusedLocationProviderClient
import com.google.android.gms.location.LocationCallback
import com.google.android.gms.location.LocationRequest
import com.google.android.gms.location.LocationResult
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject
import java.text.NumberFormat
import java.util.Locale
import java.util.UUID
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.math.sqrt

data class WalkTrackingState(
    val isTracking: Boolean = false,
    val isPaused: Boolean = false,
    val steps: Int = 0,
    val gpsDistanceKm: Double = 0.0,
    val estimatedDistanceKm: Double = 0.0,
    val durationSec: Long = 0L,
    val calories: Int = 0,
    val paceMinPerKm: Double = 0.0,
    val startedAt: Long = 0L,
    val currentLocation: WalkPoint? = null,
    val routePoints: List<WalkPoint> = emptyList(),
    val stops: List<WalkStop> = emptyList(),
    val sensorSource: String = "STEP_COUNTER",
    val gpsAccuracyMeters: Float? = null,
    val isIndoorsEstimate: Boolean = false,
    val startPlaceName: String = ""
) {
    val totalDistanceKm: Double
        get() = maxOf(gpsDistanceKm, estimatedDistanceKm)
}

object FieldWalkTrackingStateHolder {
    private val _state = MutableStateFlow(WalkTrackingState())
    val state: StateFlow<WalkTrackingState> = _state.asStateFlow()

    private val _completedWalk = MutableSharedFlow<WalkSession>(extraBufferCapacity = 2)
    val completedWalk: SharedFlow<WalkSession> = _completedWalk.asSharedFlow()

    internal fun update(transform: (WalkTrackingState) -> WalkTrackingState) {
        _state.value = transform(_state.value)
    }

    internal fun emitCompleted(session: WalkSession) {
        _completedWalk.tryEmit(session)
    }

    internal fun reset() {
        _state.value = WalkTrackingState()
    }
}

class FieldWalkTrackingService : Service(), SensorEventListener {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private var timerJob: Job? = null

    private lateinit var sensorManager: SensorManager
    private var stepCounterSensor: Sensor? = null
    private var stepDetectorSensor: Sensor? = null
    private var accelSensor: Sensor? = null
    private var activeSensorSource: String = "STEP_COUNTER"

    private var fusedClient: FusedLocationProviderClient? = null
    private var locationCallback: LocationCallback? = null

    // Step counter math
    private var counterBaseline: Float? = null
    private var accumulatedStepsBeforePause: Int = 0
    private var lastCounterSessionSteps: Int = 0
    private var detectorSteps: Int = 0

    // Accelerometer fallback peak detector
    private val gravity = FloatArray(3)
    private var accelFilteredMag: Float = 0f
    private var lastPeakTimeMs: Long = 0L
    private var lastAccelMag: Float = 0f
    private var accelRising: Boolean = false

    // Distance & timer bookkeeping
    private var activeStartMs: Long = 0L
    private var sessionStartMs: Long = 0L
    private var lastGpsMoveMs: Long = 0L
    private var lastGpsFixMs: Long = 0L
    private var gpsDistanceMeters: Double = 0.0
    private var indoorAddedMeters: Double = 0.0
    private var lastStepCountForDistance: Int = 0
    private var elapsedBeforePauseSec: Long = 0L
    private var resumeEpochMs: Long = 0L

    // Auto-stop detection (25m radius for 60+ seconds) & pause halts
    private var dwellAnchorPoint: WalkPoint? = null
    private var dwellAnchorStartMs: Long = 0L
    private var activeAutoStopId: String? = null
    private var pauseStartMs: Long = 0L
    private var pauseAnchorPoint: WalkPoint? = null
    private var startPlaceGeocoded: Boolean = false

    private var isFinishing = false

    override fun onCreate() {
        super.onCreate()
        sensorManager = getSystemService(Context.SENSOR_SERVICE) as SensorManager
        stepCounterSensor = sensorManager.getDefaultSensor(Sensor.TYPE_STEP_COUNTER)
        stepDetectorSensor = sensorManager.getDefaultSensor(Sensor.TYPE_STEP_DETECTOR)
        accelSensor = sensorManager.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
        fusedClient = try {
            LocationServices.getFusedLocationProviderClient(this)
        } catch (_: Exception) {
            null
        }
        createNotificationChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_START -> startWalkSession()
            ACTION_PAUSE -> pauseWalkSession()
            ACTION_RESUME -> resumeWalkSession()
            ACTION_ADD_MANUAL_PIN -> {
                val note = intent.getStringExtra(EXTRA_PIN_NOTE).orEmpty()
                val customLabel = intent.getStringExtra(EXTRA_PIN_LABEL).orEmpty()
                addManualPin(customLabel, note)
            }
            ACTION_FINISH -> finishWalkSession()
            ACTION_DISCARD -> discardWalkSession()
        }
        return START_STICKY
    }

    override fun onBind(intent: Intent?): IBinder? = null

    private fun startWalkSession() {
        if (FieldWalkTrackingStateHolder.state.value.isTracking) return

        isFinishing = false
        val now = System.currentTimeMillis()
        sessionStartMs = now
        activeStartMs = now
        resumeEpochMs = now
        lastGpsMoveMs = now
        elapsedBeforePauseSec = 0L
        counterBaseline = null
        accumulatedStepsBeforePause = 0
        lastCounterSessionSteps = 0
        detectorSteps = 0
        gpsDistanceMeters = 0.0
        indoorAddedMeters = 0.0
        lastStepCountForDistance = 0
        dwellAnchorPoint = null
        dwellAnchorStartMs = 0L
        activeAutoStopId = null
        pauseStartMs = 0L
        pauseAnchorPoint = null
        startPlaceGeocoded = false

        registerBestStepSensor()

        FieldWalkTrackingStateHolder.update {
            WalkTrackingState(
                isTracking = true,
                isPaused = false,
                steps = 0,
                startedAt = now,
                sensorSource = activeSensorSource
            )
        }

        startForegroundSafely(buildNotification(FieldWalkTrackingStateHolder.state.value))
        startLocationUpdates()
        startTimerLoop()
    }

    private fun pauseWalkSession() {
        val current = FieldWalkTrackingStateHolder.state.value
        if (!current.isTracking || current.isPaused) return

        val now = System.currentTimeMillis()
        accumulatedStepsBeforePause = current.steps
        elapsedBeforePauseSec = current.durationSec
        counterBaseline = null
        pauseStartMs = now
        pauseAnchorPoint = current.currentLocation ?: current.routePoints.lastOrNull()

        // Finalize any open auto-dwell stop up to pause start so durations stay clean
        activeAutoStopId?.let { stopId ->
            val durSec = ((now - dwellAnchorStartMs) / 1000L).coerceAtLeast(0L)
            FieldWalkTrackingStateHolder.update { st ->
                st.copy(stops = st.stops.map {
                    if (it.id == stopId) it.copy(departedAt = now, durationSec = durSec) else it
                })
            }
            activeAutoStopId = null
            dwellAnchorPoint = null
        }

        unregisterStepSensors()
        stopLocationUpdates()

        FieldWalkTrackingStateHolder.update { it.copy(isPaused = true) }
        updateNotification(FieldWalkTrackingStateHolder.state.value)
    }

    private fun resumeWalkSession() {
        val current = FieldWalkTrackingStateHolder.state.value
        if (!current.isTracking || !current.isPaused) return

        val now = System.currentTimeMillis()
        recordPauseStopIfNeeded(now, current.steps, current.totalDistanceKm)
        pauseStartMs = 0L
        pauseAnchorPoint = null

        resumeEpochMs = now
        lastGpsMoveMs = now
        counterBaseline = null
        lastCounterSessionSteps = 0

        registerBestStepSensor()
        startLocationUpdates()

        FieldWalkTrackingStateHolder.update { it.copy(isPaused = false, sensorSource = activeSensorSource) }
        updateNotification(FieldWalkTrackingStateHolder.state.value)
    }

    private fun recordPauseStopIfNeeded(endMs: Long, stepsNow: Int, distKmNow: Double) {
        val pStart = pauseStartMs
        if (pStart <= 0L) return
        val durSec = ((endMs - pStart) / 1000L).coerceAtLeast(0L)
        if (durSec < 5L) return
        val pt = pauseAnchorPoint ?: return
        val stopId = "pstop_${UUID.randomUUID().toString().take(8)}"
        val stop = WalkStop(
            id = stopId,
            kind = WalkStopKind.PAUSE,
            placeName = LocationHelper.formatCoords(pt.latitude, pt.longitude),
            latitude = pt.latitude,
            longitude = pt.longitude,
            arrivedAt = pStart,
            departedAt = endMs,
            durationSec = durSec,
            stepsAtStop = stepsNow,
            distanceKmAtStop = distKmNow
        )
        FieldWalkTrackingStateHolder.update { st -> st.copy(stops = st.stops + stop) }
        serviceScope.launch(Dispatchers.IO) {
            val label = LocationHelper.reverseGeocodeSafe(applicationContext, pt.latitude, pt.longitude)
            FieldWalkTrackingStateHolder.update { st ->
                st.copy(stops = st.stops.map { if (it.id == stopId) it.copy(placeName = label) else it })
            }
        }
    }

    private fun finishWalkSession() {
        if (isFinishing) return
        isFinishing = true

        val endedAt = System.currentTimeMillis()
        timerJob?.cancel()
        unregisterStepSensors()
        stopLocationUpdates()

        val preFinalState = FieldWalkTrackingStateHolder.state.value
        // Finalize any open dwell stop or pause halt
        if (preFinalState.isPaused && pauseStartMs > 0L) {
            val pStart = pauseStartMs
            val durSec = ((endedAt - pStart) / 1000L).coerceAtLeast(0L)
            val anchor = pauseAnchorPoint
            if (durSec >= 5L && anchor != null) {
                val stopId = "pstop_${UUID.randomUUID().toString().take(8)}"
                val pStop = WalkStop(
                    id = stopId,
                    kind = WalkStopKind.PAUSE,
                    placeName = LocationHelper.formatCoords(anchor.latitude, anchor.longitude),
                    latitude = anchor.latitude,
                    longitude = anchor.longitude,
                    arrivedAt = pStart,
                    departedAt = endedAt,
                    durationSec = durSec,
                    stepsAtStop = preFinalState.steps,
                    distanceKmAtStop = preFinalState.totalDistanceKm
                )
                FieldWalkTrackingStateHolder.update { st -> st.copy(stops = st.stops + pStop) }
            }
            pauseStartMs = 0L
            pauseAnchorPoint = null
        } else if (activeAutoStopId != null) {
            val stopId = activeAutoStopId!!
            val durSec = ((endedAt - dwellAnchorStartMs) / 1000L).coerceAtLeast(0L)
            FieldWalkTrackingStateHolder.update { st ->
                st.copy(stops = st.stops.map {
                    if (it.id == stopId) it.copy(departedAt = endedAt, durationSec = durSec) else it
                })
            }
            activeAutoStopId = null
        }

        val finalState = FieldWalkTrackingStateHolder.state.value
        if (finalState.isTracking && (finalState.steps > 0 || finalState.routePoints.isNotEmpty() || finalState.durationSec >= 5)) {
            serviceScope.launch(Dispatchers.IO) {
                val id = "walk_${UUID.randomUUID().toString().take(8)}"
                val pts = finalState.routePoints
                val firstPt = pts.firstOrNull()
                val lastPt = pts.lastOrNull()

                val isBangla = runCatching {
                    PreferencesManager(applicationContext).settingsFlow.first().language == AppLanguage.BANGLA
                }.getOrDefault(false)

                val districtsSet = LinkedHashSet<String>()
                fun addRegion(detail: com.example.data.service.ReverseGeoDetail?) {
                    val region = detail?.regionLabel.orEmpty().trim()
                    if (region.isNotBlank() && districtsSet.none { it.equals(region, ignoreCase = true) }) {
                        districtsSet.add(region)
                    }
                }

                val startDetail = if (firstPt != null) {
                    LocationHelper.reverseGeocodeDetailed(applicationContext, firstPt.latitude, firstPt.longitude, isBangla)
                } else null
                addRegion(startDetail)
                val resolvedStart = startDetail?.displayName?.takeIf { !LocationHelper.isRawCoordinates(it) }
                    ?: finalState.startPlaceName.ifBlank { startDetail?.displayName.orEmpty() }

                val endDetail = if (lastPt != null) {
                    if (firstPt != null && LocationHelper.distanceMeters(firstPt.latitude, firstPt.longitude, lastPt.latitude, lastPt.longitude) < 35.0) {
                        startDetail
                    } else {
                        LocationHelper.reverseGeocodeDetailed(applicationContext, lastPt.latitude, lastPt.longitude, isBangla)
                    }
                } else null
                addRegion(endDetail)
                val resolvedEnd = endDetail?.displayName ?: resolvedStart

                // Reverse-geocode stops (and collect every district/upazila stopped at)
                val resolvedStops = finalState.stops.sortedBy { it.arrivedAt }.map { st ->
                    val detail = LocationHelper.reverseGeocodeDetailed(applicationContext, st.latitude, st.longitude, isBangla)
                    addRegion(detail)
                    if (LocationHelper.isRawCoordinates(st.placeName) || st.placeName.isBlank()) {
                        st.copy(placeName = detail.displayName)
                    } else st
                }

                // Sample intermediate waypoints along longer routes (> 2 km) to capture every district passed through
                if (pts.size >= 4 && finalState.totalDistanceKm >= 2.0) {
                    val sampleCount = minOf(6, pts.size - 2)
                    for (sIdx in 1..sampleCount) {
                        val ptIdx = ((sIdx.toFloat() / (sampleCount + 1)) * (pts.size - 1)).toInt().coerceIn(1, pts.size - 2)
                        val sp = pts[ptIdx]
                        val d = LocationHelper.reverseGeocodeDetailed(applicationContext, sp.latitude, sp.longitude, isBangla)
                        addRegion(d)
                    }
                }

                // Farthest point from Start
                var farthestDistM = 0.0
                var farthestLat: Double? = null
                var farthestLon: Double? = null
                if (firstPt != null) {
                    pts.forEach { p ->
                        val d = LocationHelper.distanceMeters(firstPt.latitude, firstPt.longitude, p.latitude, p.longitude)
                        if (d > farthestDistM) {
                            farthestDistM = d
                            farthestLat = p.latitude
                            farthestLon = p.longitude
                        }
                    }
                    resolvedStops.forEach { st ->
                        val d = LocationHelper.distanceMeters(firstPt.latitude, firstPt.longitude, st.latitude, st.longitude)
                        if (d > farthestDistM) {
                            farthestDistM = d
                            farthestLat = st.latitude
                            farthestLon = st.longitude
                        }
                    }
                }
                val farthestKm = farthestDistM / 1000.0
                val farthestPlace = if (farthestLat != null && farthestLon != null && farthestDistM >= 20.0) {
                    val fDetail = LocationHelper.reverseGeocodeDetailed(applicationContext, farthestLat!!, farthestLon!!, isBangla)
                    addRegion(fDetail)
                    fDetail.displayName
                } else resolvedStart

                val pauseHaltSec = resolvedStops
                    .filter { it.kind == WalkStopKind.PAUSE }
                    .sumOf { it.durationSec.coerceAtLeast(0L) }
                val autoHaltSec = resolvedStops
                    .filter { it.kind == WalkStopKind.AUTO }
                    .sumOf { it.durationSec.coerceAtLeast(0L) }
                val totalDuration = (finalState.durationSec + pauseHaltSec).coerceAtLeast(1L)
                val totalHaltSec = (autoHaltSec + pauseHaltSec).coerceIn(0L, totalDuration)

                val defaultTitle = buildDefaultTitle(finalState.startedAt, resolvedStops, resolvedStart)
                val distKm = finalState.totalDistanceKm
                val pace = if (distKm >= 0.05 && totalDuration > 0) {
                    (totalDuration / 60.0) / distKm
                } else 0.0

                val session = WalkSession(
                    id = id,
                    title = defaultTitle,
                    steps = finalState.steps,
                    distanceKm = distKm,
                    durationSec = totalDuration,
                    calories = finalState.calories,
                    startedAt = finalState.startedAt.takeIf { it > 0L } ?: endedAt,
                    endedAt = endedAt,
                    routePoints = pts,
                    stops = resolvedStops,
                    snapshotPath = null,
                    sensorSource = finalState.sensorSource,
                    avgPaceMinPerKm = pace,
                    startPlaceName = resolvedStart,
                    endPlaceName = resolvedEnd,
                    totalHaltSec = totalHaltSec,
                    farthestDistanceKm = farthestKm,
                    farthestPlaceName = farthestPlace,
                    pdfPath = null,
                    districtsVisited = districtsSet.toList()
                )

                val posterPath = WalkRecapGenerator.generateDarkPosterPng(
                    context = applicationContext,
                    session = session,
                    isBangla = isBangla
                ).getOrNull()

                val pdfPath = WalkRecapGenerator.generateWalkPdfReport(
                    context = applicationContext,
                    session = session,
                    posterPath = posterPath,
                    isBangla = isBangla
                ).getOrNull()

                val enriched = session.copy(snapshotPath = posterPath, pdfPath = pdfPath)

                val db = PerfectMemoryDatabase.getInstance(applicationContext)
                db.walkSessionDao().upsert(enriched.toEntity())

                FieldWalkTrackingStateHolder.emitCompleted(enriched)
                FieldWalkTrackingStateHolder.reset()
                stopForegroundCompat()
                stopSelf()
            }
        } else {
            FieldWalkTrackingStateHolder.reset()
            stopForegroundCompat()
            stopSelf()
        }
    }

    private fun discardWalkSession() {
        isFinishing = true
        timerJob?.cancel()
        unregisterStepSensors()
        stopLocationUpdates()
        FieldWalkTrackingStateHolder.reset()
        stopForegroundCompat()
        stopSelf()
    }

    private fun addManualPin(customLabel: String, note: String) {
        val current = FieldWalkTrackingStateHolder.state.value
        if (!current.isTracking) return
        val point = current.currentLocation ?: current.routePoints.lastOrNull() ?: return
        val now = System.currentTimeMillis()
        val stopId = "mstop_${UUID.randomUUID().toString().take(8)}"
        val initialLabel = customLabel.trim().ifBlank { LocationHelper.formatCoords(point.latitude, point.longitude) }

        val newStop = WalkStop(
            id = stopId,
            kind = WalkStopKind.MANUAL,
            placeName = initialLabel,
            latitude = point.latitude,
            longitude = point.longitude,
            arrivedAt = now,
            departedAt = now,
            durationSec = 0L,
            note = note.trim(),
            stepsAtStop = current.steps,
            distanceKmAtStop = current.totalDistanceKm
        )
        FieldWalkTrackingStateHolder.update { it.copy(stops = it.stops + newStop) }

        if (customLabel.isBlank()) {
            serviceScope.launch(Dispatchers.IO) {
                val place = LocationHelper.reverseGeocodeSafe(applicationContext, point.latitude, point.longitude)
                FieldWalkTrackingStateHolder.update { state ->
                    state.copy(stops = state.stops.map { if (it.id == stopId) it.copy(placeName = place) else it })
                }
            }
        }
    }

    private fun registerBestStepSensor() {
        unregisterStepSensors()
        val hasActivityPerm = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            ContextCompat.checkSelfPermission(this, Manifest.permission.ACTIVITY_RECOGNITION) == PackageManager.PERMISSION_GRANTED
        } else true

        if (hasActivityPerm && stepCounterSensor != null) {
            activeSensorSource = "STEP_COUNTER"
            sensorManager.registerListener(this, stepCounterSensor, SensorManager.SENSOR_DELAY_FASTEST)
        } else if (hasActivityPerm && stepDetectorSensor != null) {
            activeSensorSource = "STEP_DETECTOR"
            sensorManager.registerListener(this, stepDetectorSensor, SensorManager.SENSOR_DELAY_FASTEST)
        } else if (accelSensor != null) {
            activeSensorSource = "ACCELEROMETER"
            sensorManager.registerListener(this, accelSensor, SensorManager.SENSOR_DELAY_GAME)
        } else {
            activeSensorSource = "GPS_ONLY"
        }
    }

    private fun unregisterStepSensors() {
        try {
            sensorManager.unregisterListener(this)
        } catch (_: Exception) {
        }
    }

    override fun onSensorChanged(event: SensorEvent?) {
        event ?: return
        val current = FieldWalkTrackingStateHolder.state.value
        if (!current.isTracking || current.isPaused) return

        when (event.sensor.type) {
            Sensor.TYPE_STEP_COUNTER -> {
                val value = event.values.firstOrNull() ?: return
                if (counterBaseline == null) {
                    counterBaseline = value
                }
                val sessionDelta = (value - (counterBaseline ?: value)).roundToInt().coerceAtLeast(0)
                lastCounterSessionSteps = sessionDelta
                val totalSteps = accumulatedStepsBeforePause + sessionDelta
                onNewStepCount(totalSteps)
            }
            Sensor.TYPE_STEP_DETECTOR -> {
                detectorSteps += 1
                onNewStepCount(accumulatedStepsBeforePause + detectorSteps)
            }
            Sensor.TYPE_ACCELEROMETER -> {
                val alpha = 0.8f
                gravity[0] = alpha * gravity[0] + (1 - alpha) * event.values[0]
                gravity[1] = alpha * gravity[1] + (1 - alpha) * event.values[1]
                gravity[2] = alpha * gravity[2] + (1 - alpha) * event.values[2]

                val lx = event.values[0] - gravity[0]
                val ly = event.values[1] - gravity[1]
                val lz = event.values[2] - gravity[2]
                val mag = sqrt(lx * lx + ly * ly + lz * lz)

                // Low-pass smoothing
                accelFilteredMag = 0.65f * accelFilteredMag + 0.35f * mag
                val now = System.currentTimeMillis()
                val threshold = 1.65f
                if (accelFilteredMag > lastAccelMag) {
                    accelRising = true
                } else if (accelRising && lastAccelMag > threshold && (now - lastPeakTimeMs) > 310L) {
                    accelRising = false
                    lastPeakTimeMs = now
                    detectorSteps += 1
                    onNewStepCount(accumulatedStepsBeforePause + detectorSteps)
                } else {
                    accelRising = false
                }
                lastAccelMag = accelFilteredMag
            }
        }
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit

    private fun onNewStepCount(totalSteps: Int) {
        val stepDelta = (totalSteps - lastStepCountForDistance).coerceAtLeast(0)
        lastStepCountForDistance = totalSteps

        val now = System.currentTimeMillis()
        // If GPS hasn't moved recently (e.g. indoors/under cover), blend stride-length estimate
        val gpsStale = (now - lastGpsMoveMs) > 8_000L
        if (stepDelta > 0 && gpsStale) {
            indoorAddedMeters += stepDelta * STRIDE_LENGTH_METERS
        }

        val gpsKm = gpsDistanceMeters / 1000.0
        val combinedEstimateKm = (gpsDistanceMeters + indoorAddedMeters) / 1000.0
        val strideOnlyKm = (totalSteps * STRIDE_LENGTH_METERS) / 1000.0
        val displayKm = maxOf(gpsKm, combinedEstimateKm, strideOnlyKm * 0.92)
        val calories = (totalSteps * 0.042).roundToInt()

        FieldWalkTrackingStateHolder.update { st ->
            val pace = if (displayKm >= 0.05 && st.durationSec > 0) {
                (st.durationSec / 60.0) / displayKm
            } else 0.0
            st.copy(
                steps = totalSteps,
                gpsDistanceKm = gpsKm,
                estimatedDistanceKm = displayKm,
                calories = calories,
                paceMinPerKm = pace,
                isIndoorsEstimate = gpsStale
            )
        }
    }

    @SuppressLint("MissingPermission")
    private fun startLocationUpdates() {
        val hasLoc = ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED ||
            ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED
        if (!hasLoc) return

        val client = fusedClient ?: return
        stopLocationUpdates()

        val req = LocationRequest.Builder(Priority.PRIORITY_HIGH_ACCURACY, 4000L)
            .setMinUpdateIntervalMillis(2500L)
            .setMinUpdateDistanceMeters(5f)
            .setWaitForAccurateLocation(false)
            .build()

        val cb = object : LocationCallback() {
            override fun onLocationResult(result: LocationResult) {
                for (loc in result.locations) {
                    handleNewLocation(loc)
                }
            }
        }
        locationCallback = cb
        try {
            client.requestLocationUpdates(req, cb, Looper.getMainLooper())
            client.lastLocation.addOnSuccessListener { loc ->
                if (loc != null && loc.accuracy <= MAX_ACCEPTABLE_ACCURACY_M) {
                    handleNewLocation(loc)
                }
            }
        } catch (_: SecurityException) {
        } catch (_: Exception) {
        }
    }

    private fun stopLocationUpdates() {
        val cb = locationCallback ?: return
        try {
            fusedClient?.removeLocationUpdates(cb)
        } catch (_: Exception) {
        }
        locationCallback = null
    }

    private fun handleNewLocation(loc: Location) {
        val current = FieldWalkTrackingStateHolder.state.value
        if (!current.isTracking || current.isPaused) return

        // Strictly ignore noisy GPS jumps (> 25m accuracy)
        if (loc.hasAccuracy() && loc.accuracy > MAX_ACCEPTABLE_ACCURACY_M) {
            FieldWalkTrackingStateHolder.update { it.copy(gpsAccuracyMeters = loc.accuracy) }
            return
        }

        val now = System.currentTimeMillis()
        lastGpsFixMs = now
        val lastPt = current.routePoints.lastOrNull()
        val movedMeters = if (lastPt != null) {
            LocationHelper.distanceMeters(lastPt.latitude, lastPt.longitude, loc.latitude, loc.longitude)
        } else 999.0
        val dtSec = if (lastPt != null) ((now - lastPt.timestamp) / 1000.0).coerceAtLeast(0.0) else 0.0
        val computedSpeedMps = when {
            loc.hasSpeed() && loc.speed >= 0f && loc.speed < 45f -> loc.speed
            lastPt != null && dtSec > 0.5 && movedMeters < 500.0 -> (movedMeters / dtSec).toFloat()
            else -> 0f
        }
        val mode = when {
            computedSpeedMps >= 2.22f -> "TRANSIT" // > 8 km/h
            activeAutoStopId != null || (lastPt != null && movedMeters < MIN_JITTER_METERS && dtSec >= 10.0) -> "HALT"
            else -> "WALK"
        }

        val newPt = WalkPoint(
            latitude = loc.latitude,
            longitude = loc.longitude,
            timestamp = now,
            accuracy = if (loc.hasAccuracy()) loc.accuracy else 0f,
            speedMps = computedSpeedMps,
            mode = mode
        )

        if (!startPlaceGeocoded) {
            startPlaceGeocoded = true
            serviceScope.launch(Dispatchers.IO) {
                val label = LocationHelper.reverseGeocodeSafe(applicationContext, newPt.latitude, newPt.longitude)
                FieldWalkTrackingStateHolder.update { st ->
                    if (st.startPlaceName.isBlank()) st.copy(startPlaceName = label) else st
                }
            }
        }

        // Always update current dot & accuracy, but filter tiny jitter (< 3m) from polyline
        if (lastPt == null || movedMeters >= MIN_JITTER_METERS) {
            if (lastPt != null && movedMeters < 200.0) {
                gpsDistanceMeters += movedMeters
                lastGpsMoveMs = now
            } else if (lastPt == null) {
                lastGpsMoveMs = now
            }

            // If we have moved further than 25m from our dwell anchor, finalize/reset dwell detection
            checkDwellTransition(newPt, now)

            val gpsKm = gpsDistanceMeters / 1000.0
            val strideOnlyKm = (current.steps * STRIDE_LENGTH_METERS) / 1000.0
            val estKm = maxOf(gpsKm, (gpsDistanceMeters + indoorAddedMeters) / 1000.0, strideOnlyKm * 0.92)

            FieldWalkTrackingStateHolder.update { st ->
                val pace = if (estKm >= 0.05 && st.durationSec > 0) {
                    (st.durationSec / 60.0) / estKm
                } else 0.0
                st.copy(
                    currentLocation = newPt,
                    routePoints = st.routePoints + newPt,
                    gpsDistanceKm = gpsKm,
                    estimatedDistanceKm = estKm,
                    paceMinPerKm = pace,
                    gpsAccuracyMeters = if (loc.hasAccuracy()) loc.accuracy else st.gpsAccuracyMeters,
                    isIndoorsEstimate = false
                )
            }
        } else {
            // Still within jitter radius — update dwell timer if applicable
            checkDwellTransition(newPt, now)
            FieldWalkTrackingStateHolder.update {
                it.copy(
                    currentLocation = newPt,
                    gpsAccuracyMeters = if (loc.hasAccuracy()) loc.accuracy else it.gpsAccuracyMeters
                )
            }
        }
    }

    private fun checkDwellTransition(point: WalkPoint, nowMs: Long) {
        val anchor = dwellAnchorPoint
        if (anchor == null) {
            dwellAnchorPoint = point
            dwellAnchorStartMs = nowMs
            activeAutoStopId = null
            return
        }
        val distFromAnchor = LocationHelper.distanceMeters(
            anchor.latitude, anchor.longitude, point.latitude, point.longitude
        )
        if (distFromAnchor > STOP_RADIUS_METERS) {
            // User moved away — finalize existing auto stop departure time if active
            activeAutoStopId?.let { stopId ->
                val durSec = ((nowMs - dwellAnchorStartMs) / 1000L).coerceAtLeast(0L)
                FieldWalkTrackingStateHolder.update { st ->
                    st.copy(stops = st.stops.map {
                        if (it.id == stopId) it.copy(departedAt = nowMs, durationSec = durSec) else it
                    })
                }
            }
            dwellAnchorPoint = point
            dwellAnchorStartMs = nowMs
            activeAutoStopId = null
        } else {
            evaluateDwellDuration(nowMs)
        }
    }

    private fun evaluateDwellDuration(nowMs: Long) {
        val anchor = dwellAnchorPoint ?: return
        val dwellMs = nowMs - dwellAnchorStartMs
        if (dwellMs < STOP_DWELL_THRESHOLD_MS) return

        val durSec = dwellMs / 1000L
        val existingId = activeAutoStopId
        if (existingId != null) {
            FieldWalkTrackingStateHolder.update { st ->
                st.copy(stops = st.stops.map {
                    if (it.id == existingId) it.copy(departedAt = nowMs, durationSec = durSec) else it
                })
            }
        } else {
            val stopId = "astop_${UUID.randomUUID().toString().take(8)}"
            activeAutoStopId = stopId
            val snapState = FieldWalkTrackingStateHolder.state.value
            val stop = WalkStop(
                id = stopId,
                kind = WalkStopKind.AUTO,
                placeName = LocationHelper.formatCoords(anchor.latitude, anchor.longitude),
                latitude = anchor.latitude,
                longitude = anchor.longitude,
                arrivedAt = dwellAnchorStartMs,
                departedAt = nowMs,
                durationSec = durSec,
                stepsAtStop = snapState.steps,
                distanceKmAtStop = snapState.totalDistanceKm
            )
            FieldWalkTrackingStateHolder.update { st -> st.copy(stops = st.stops + stop) }
            serviceScope.launch(Dispatchers.IO) {
                val label = LocationHelper.reverseGeocodeSafe(applicationContext, anchor.latitude, anchor.longitude)
                FieldWalkTrackingStateHolder.update { st ->
                    st.copy(stops = st.stops.map { if (it.id == stopId) it.copy(placeName = label) else it })
                }
            }
        }
    }

    private fun startTimerLoop() {
        timerJob?.cancel()
        timerJob = serviceScope.launch {
            while (true) {
                delay(1000L)
                val st = FieldWalkTrackingStateHolder.state.value
                if (!st.isTracking) break
                if (!st.isPaused) {
                    val now = System.currentTimeMillis()
                    val elapsedSec = elapsedBeforePauseSec + ((now - resumeEpochMs) / 1000L).coerceAtLeast(0L)
                    val gpsStale = (now - lastGpsMoveMs) > 8_000L
                    val pace = if (st.totalDistanceKm >= 0.05 && elapsedSec > 0) {
                        (elapsedSec / 60.0) / st.totalDistanceKm
                    } else 0.0

                    // Even if GPS didn't emit a new move packet, check if user has dwelled >= 2 min
                    evaluateDwellDuration(now)

                    FieldWalkTrackingStateHolder.update { cur ->
                        cur.copy(
                            durationSec = elapsedSec,
                            paceMinPerKm = pace,
                            isIndoorsEstimate = gpsStale
                        )
                    }
                    updateNotification(FieldWalkTrackingStateHolder.state.value)
                }
            }
        }
    }

    private fun startForegroundSafely(notification: Notification) {
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val hasLoc = ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED ||
                    ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED
                val hasActivity = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    ContextCompat.checkSelfPermission(this, Manifest.permission.ACTIVITY_RECOGNITION) == PackageManager.PERMISSION_GRANTED
                } else false

                var fgsType = 0
                if (hasLoc) {
                    fgsType = fgsType or ServiceInfo.FOREGROUND_SERVICE_TYPE_LOCATION
                }
                if (hasActivity && Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                    fgsType = fgsType or ServiceInfo.FOREGROUND_SERVICE_TYPE_HEALTH
                }
                if (fgsType != 0) {
                    startForeground(NOTIFICATION_ID, notification, fgsType)
                } else {
                    startForeground(NOTIFICATION_ID, notification)
                }
            } else {
                startForeground(NOTIFICATION_ID, notification)
            }
        } catch (_: Exception) {
            try {
                startForeground(NOTIFICATION_ID, notification)
            } catch (_: Exception) {
            }
        }
    }

    private fun stopForegroundCompat() {
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
                stopForeground(STOP_FOREGROUND_REMOVE)
            } else {
                @Suppress("DEPRECATION")
                stopForeground(true)
            }
        } catch (_: Exception) {
        }
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            val ch = NotificationChannel(
                CHANNEL_ID,
                "Field Walk Tracker",
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "Live step counter and GPS walk tracking"
                setShowBadge(false)
            }
            nm.createNotificationChannel(ch)
        }
    }

    private fun updateNotification(state: WalkTrackingState) {
        val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        nm.notify(NOTIFICATION_ID, buildNotification(state))
    }

    private fun buildNotification(state: WalkTrackingState): Notification {
        val numFmt = NumberFormat.getIntegerInstance(Locale.getDefault())
        val stepsFormatted = numFmt.format(state.steps)
        val distFormatted = "%.2f km".format(Locale.US, state.totalDistanceKm)
        val timeFormatted = formatWalkDuration(state.durationSec)
        val statusPrefix = if (state.isPaused) "Paused" else "Walking"
        val contentText = "$statusPrefix • $stepsFormatted steps • $distFormatted • $timeFormatted"

        val openIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(EXTRA_OPEN_STEP_TRACKER, true)
        }
        val openPending = PendingIntent.getActivity(
            this,
            101,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val toggleAction = if (state.isPaused) ACTION_RESUME else ACTION_PAUSE
        val toggleLabel = if (state.isPaused) "Resume" else "Pause"
        val toggleIntent = Intent(this, FieldWalkTrackingService::class.java).apply { action = toggleAction }
        val togglePending = PendingIntent.getService(
            this,
            102,
            toggleIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val finishIntent = Intent(this, FieldWalkTrackingService::class.java).apply { action = ACTION_FINISH }
        val finishPending = PendingIntent.getService(
            this,
            103,
            finishIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle("Perfect Memory • Field Walk")
            .setContentText(contentText)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setSilent(true)
            .setContentIntent(openPending)
            .addAction(0, toggleLabel, togglePending)
            .addAction(0, "Finish", finishPending)
            .setCategory(NotificationCompat.CATEGORY_WORKOUT)
            .setForegroundServiceBehavior(NotificationCompat.FOREGROUND_SERVICE_IMMEDIATE)
            .build()
    }

    private fun buildDefaultTitle(startedAt: Long, stops: List<WalkStop>, startPlace: String = ""): String {
        val hour = java.util.Calendar.getInstance().apply { timeInMillis = startedAt }.get(java.util.Calendar.HOUR_OF_DAY)
        val part = when {
            hour < 11 -> "Morning Walk"
            hour < 16 -> "Midday Field Walk"
            hour < 19 -> "Evening Walk"
            else -> "Night Walk"
        }
        val firstNamed = startPlace.takeIf { it.isNotBlank() && !it.matches(Regex("^-?\\d+\\.\\d+,\\s*-?\\d+\\.\\d+$")) }?.substringBefore(",")
            ?: stops.firstOrNull { it.placeName.isNotBlank() && !it.placeName.contains(",") }?.placeName
            ?: stops.firstOrNull()?.placeName?.substringBefore(",")
        return if (!firstNamed.isNullOrBlank()) "$part • $firstNamed" else part
    }

    override fun onDestroy() {
        timerJob?.cancel()
        unregisterStepSensors()
        stopLocationUpdates()
        serviceScope.cancel()
        super.onDestroy()
    }

    companion object {
        const val CHANNEL_ID = "field_walk_tracker_channel"
        const val NOTIFICATION_ID = 4201

        const val ACTION_START = "com.example.action.WALK_START"
        const val ACTION_PAUSE = "com.example.action.WALK_PAUSE"
        const val ACTION_RESUME = "com.example.action.WALK_RESUME"
        const val ACTION_ADD_MANUAL_PIN = "com.example.action.WALK_ADD_PIN"
        const val ACTION_FINISH = "com.example.action.WALK_FINISH"
        const val ACTION_DISCARD = "com.example.action.WALK_DISCARD"

        const val EXTRA_PIN_NOTE = "extra_pin_note"
        const val EXTRA_PIN_LABEL = "extra_pin_label"
        const val EXTRA_OPEN_STEP_TRACKER = "extra_open_step_tracker"

        private const val STRIDE_LENGTH_METERS = 0.74
        private const val MAX_ACCEPTABLE_ACCURACY_M = 25f
        private const val MIN_JITTER_METERS = 3.0
        private const val STOP_RADIUS_METERS = 25.0
        private const val STOP_DWELL_THRESHOLD_MS = 60_000L // 60 seconds

        fun start(context: Context) {
            val intent = Intent(context, FieldWalkTrackingService::class.java).apply { action = ACTION_START }
            ContextCompat.startForegroundService(context, intent)
        }

        fun pause(context: Context) {
            context.startService(Intent(context, FieldWalkTrackingService::class.java).apply { action = ACTION_PAUSE })
        }

        fun resume(context: Context) {
            context.startService(Intent(context, FieldWalkTrackingService::class.java).apply { action = ACTION_RESUME })
        }

        fun addManualPin(context: Context, label: String = "", note: String = "") {
            context.startService(
                Intent(context, FieldWalkTrackingService::class.java).apply {
                    action = ACTION_ADD_MANUAL_PIN
                    putExtra(EXTRA_PIN_LABEL, label)
                    putExtra(EXTRA_PIN_NOTE, note)
                }
            )
        }

        fun finish(context: Context) {
            context.startService(Intent(context, FieldWalkTrackingService::class.java).apply { action = ACTION_FINISH })
        }

        fun discard(context: Context) {
            context.startService(Intent(context, FieldWalkTrackingService::class.java).apply { action = ACTION_DISCARD })
        }

        fun formatWalkDuration(totalSec: Long): String {
            val s = totalSec.coerceAtLeast(0L)
            val h = s / 3600L
            val m = (s % 3600L) / 60L
            val sec = s % 60L
            return if (h > 0L) "%d:%02d:%02d".format(Locale.US, h, m, sec)
            else "%02d:%02d".format(Locale.US, m, sec)
        }

        fun formatPace(paceMinPerKm: Double): String {
            if (paceMinPerKm <= 0.1 || paceMinPerKm > 45.0 || paceMinPerKm.isNaN()) return "—"
            val totalSec = (paceMinPerKm * 60.0).roundToInt()
            val m = totalSec / 60
            val s = totalSec % 60
            return "%d:%02d /km".format(Locale.US, m, s)
        }

        fun encodePointsJson(points: List<WalkPoint>): String {
            val arr = JSONArray()
            points.forEach { p ->
                arr.put(
                    JSONObject().apply {
                        put("lat", p.latitude)
                        put("lon", p.longitude)
                        put("ts", p.timestamp)
                        put("acc", p.accuracy.toDouble())
                        put("spd", p.speedMps.toDouble())
                        put("mode", p.mode)
                    }
                )
            }
            return arr.toString()
        }

        fun decodePointsJson(raw: String): List<WalkPoint> {
            if (raw.isBlank()) return emptyList()
            return try {
                val arr = JSONArray(raw)
                buildList {
                    for (i in 0 until arr.length()) {
                        val o = arr.optJSONObject(i) ?: continue
                        add(
                            WalkPoint(
                                latitude = o.optDouble("lat", 0.0),
                                longitude = o.optDouble("lon", 0.0),
                                timestamp = o.optLong("ts", 0L),
                                accuracy = o.optDouble("acc", 0.0).toFloat(),
                                speedMps = o.optDouble("spd", 0.0).toFloat(),
                                mode = o.optString("mode", "WALK").ifBlank { "WALK" }
                            )
                        )
                    }
                }
            } catch (_: Exception) {
                emptyList()
            }
        }

        fun encodeStopsJson(stops: List<WalkStop>): String {
            val arr = JSONArray()
            stops.forEach { st ->
                arr.put(
                    JSONObject().apply {
                        put("id", st.id)
                        put("kind", st.kind.name)
                        put("place", st.placeName)
                        put("lat", st.latitude)
                        put("lon", st.longitude)
                        put("arr", st.arrivedAt)
                        put("dep", st.departedAt)
                        put("dur", st.durationSec)
                        put("note", st.note)
                        put("stp", st.stepsAtStop)
                        put("dst", st.distanceKmAtStop)
                    }
                )
            }
            return arr.toString()
        }

        fun decodeStopsJson(raw: String): List<WalkStop> {
            if (raw.isBlank()) return emptyList()
            return try {
                val arr = JSONArray(raw)
                buildList {
                    for (i in 0 until arr.length()) {
                        val o = arr.optJSONObject(i) ?: continue
                        add(
                            WalkStop(
                                id = o.optString("id", UUID.randomUUID().toString()),
                                kind = WalkStopKind.fromName(o.optString("kind", "AUTO")),
                                placeName = o.optString("place", "Stop"),
                                latitude = o.optDouble("lat", 0.0),
                                longitude = o.optDouble("lon", 0.0),
                                arrivedAt = o.optLong("arr", 0L),
                                departedAt = o.optLong("dep", 0L),
                                durationSec = o.optLong("dur", 0L),
                                note = o.optString("note", ""),
                                stepsAtStop = o.optInt("stp", 0),
                                distanceKmAtStop = o.optDouble("dst", 0.0)
                            )
                        )
                    }
                }
            } catch (_: Exception) {
                emptyList()
            }
        }
    }
}

fun WalkSession.toEntity(): WalkSessionEntity = WalkSessionEntity(
    id = id,
    title = title,
    steps = steps,
    distanceKm = distanceKm,
    durationSec = durationSec,
    calories = calories,
    startedAt = startedAt,
    endedAt = endedAt,
    routePointsJson = FieldWalkTrackingService.encodePointsJson(routePoints),
    stopsJson = FieldWalkTrackingService.encodeStopsJson(stops),
    snapshotPath = snapshotPath,
    sensorSource = sensorSource,
    avgPaceMinPerKm = avgPaceMinPerKm,
    startPlaceName = startPlaceName,
    endPlaceName = endPlaceName,
    totalHaltSec = totalHaltSec,
    farthestDistanceKm = farthestDistanceKm,
    farthestPlaceName = farthestPlaceName,
    pdfPath = pdfPath,
    districtsVisitedCsv = districtsVisited.map { it.trim() }.filter { it.isNotEmpty() }.distinct().joinToString("|")
)

fun WalkSessionEntity.toDomain(): WalkSession = WalkSession(
    id = id,
    title = title,
    steps = steps,
    distanceKm = distanceKm,
    durationSec = durationSec,
    calories = calories,
    startedAt = startedAt,
    endedAt = endedAt,
    routePoints = FieldWalkTrackingService.decodePointsJson(routePointsJson),
    stops = FieldWalkTrackingService.decodeStopsJson(stopsJson),
    snapshotPath = snapshotPath,
    sensorSource = sensorSource,
    avgPaceMinPerKm = avgPaceMinPerKm,
    startPlaceName = startPlaceName,
    endPlaceName = endPlaceName,
    totalHaltSec = totalHaltSec,
    farthestDistanceKm = farthestDistanceKm,
    farthestPlaceName = farthestPlaceName,
    pdfPath = pdfPath,
    districtsVisited = if (districtsVisitedCsv.isBlank()) emptyList() else districtsVisitedCsv.split("|").map { it.trim() }.filter { it.isNotEmpty() }
)
