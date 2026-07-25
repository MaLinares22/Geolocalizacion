package com.uth.geolocalizacion

import android.Manifest
import android.content.Context
import android.os.Bundle
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Button
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import com.google.android.gms.location.FusedLocationProviderClient
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import com.google.android.gms.maps.CameraUpdateFactory
import com.google.android.gms.maps.GoogleMap
import com.google.android.gms.maps.MapView
import com.google.android.gms.maps.model.BitmapDescriptorFactory
import com.google.android.gms.maps.model.LatLng
import com.google.android.gms.maps.model.MarkerOptions
import com.google.android.gms.tasks.CancellationTokenSource
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import java.util.Locale

private val DefaultCenter = LatLng(14.0723, -87.1921)

private data class MapMarkerEntry(
    val id: Long,
    val position: LatLng,
    val title: String,
    val snippet: String,
)

private enum class MapMode(val label: String, val mapType: Int) {
    Normal("Normal", GoogleMap.MAP_TYPE_NORMAL),
    Satellite("Satélite", GoogleMap.MAP_TYPE_SATELLITE),
    Terrain("Terreno", GoogleMap.MAP_TYPE_TERRAIN),
    Hybrid("Híbrido", GoogleMap.MAP_TYPE_HYBRID)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MapScreen() {
    val context = LocalContext.current
    val fusedLocationClient = remember { LocationServices.getFusedLocationProviderClient(context) }
    val mapView = rememberMapViewWithLifecycle()

    var googleMap by remember { mutableStateOf<GoogleMap?>(null) }
    var hasLocationPermission by rememberSaveable { mutableStateOf(false) }
    var statusMessage by rememberSaveable {
        mutableStateOf("Solicita permisos para mostrar tu ubicación y centrar el mapa.")
    }
    var selectedMapMode by rememberSaveable { mutableStateOf(MapMode.Normal) }
    var cameraTarget by remember { mutableStateOf(DefaultCenter) }
    var cameraZoom by rememberSaveable { mutableStateOf(15f) }
    var currentLocation by remember { mutableStateOf<LatLng?>(null) }
    var showFunctionsPanel by rememberSaveable { mutableStateOf(true) }
    var showMapControlsPanel by rememberSaveable { mutableStateOf(true) }
    var selectedMarkerId by rememberSaveable { mutableStateOf<Long?>(null) }

    val additionalMarkers = remember {
        mutableStateListOf(
            MapMarkerEntry(
                id = 1L,
                position = LatLng(14.0723, -87.1921),
                title = "Grupo 3 - Proyecto",
                snippet = "Punto de referencia principal"
            ),
            MapMarkerEntry(
                id = 2L,
                position = LatLng(14.0815, -87.2069),
                title = "Centro de Tegucigalpa",
                snippet = "Marcador adicional para comparar ubicaciones"
            )
        )
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { result ->
        hasLocationPermission = result[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
                result[Manifest.permission.ACCESS_COARSE_LOCATION] == true

        if (hasLocationPermission) {
            statusMessage = "Permisos concedidos. Obteniendo la ubicación actual..."
            requestCurrentLocation(
                context = context,
                fusedLocationClient = fusedLocationClient,
                onLocationFound = { location ->
                    currentLocation = location
                    cameraTarget = location
                    cameraZoom = 16f
                    statusMessage = "Ubicación actual obtenida correctamente."
                },
                onMessage = { message ->
                    statusMessage = message
                }
            )
        } else {
            statusMessage = "Sin permisos no se puede obtener la ubicación del usuario."
        }
    }

    var permissionRequestedOnce by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(permissionRequestedOnce) {
        if (!permissionRequestedOnce) {
            permissionRequestedOnce = true
            permissionLauncher.launch(
                arrayOf(
                    Manifest.permission.ACCESS_FINE_LOCATION,
                    Manifest.permission.ACCESS_COARSE_LOCATION
                )
            )
        }
    }

    Scaffold(
        topBar = {
            CenterAlignedTopAppBar(
                title = { Text("Geolocalización - Grupo 3") },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                    titleContentColor = MaterialTheme.colorScheme.onPrimaryContainer
                )
            )
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            AndroidView(
                factory = { mapView },
                modifier = Modifier.fillMaxSize()
            ) { view ->
                if (googleMap == null) {
                    view.getMapAsync { map ->
                        googleMap = map
                    }
                }
            }

            if (googleMap == null) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(MaterialTheme.colorScheme.background),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
                }
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (showFunctionsPanel) {
                    ElevatedCard(
                        modifier = Modifier.fillMaxWidth(),
                        colors = CardDefaults.elevatedCardColors(
                            containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.96f)
                        )
                    ) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "Funciones activas",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                OutlinedButton(
                                    onClick = { showFunctionsPanel = false }
                                ) {
                                    Text("Ocultar")
                                }
                            }
                            Spacer(Modifier.height(8.dp))
                            Text(
                                text = "• Ubicación actual\n• Marcador en tu posición\n• Marcadores adicionales\n• Cambio de tipo de mapa\n• Toque para agregar nuevos marcadores\n• Zoom y centrado automático",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Spacer(Modifier.height(10.dp))
                            Text(
                                text = statusMessage,
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.secondary
                            )
                        }
                    }
                } else {
                    OutlinedButton(
                        onClick = { showFunctionsPanel = true },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Mostrar panel de funciones")
                    }
                }

                if (showMapControlsPanel) {
                    ElevatedCard(
                        modifier = Modifier.fillMaxWidth(),
                        colors = CardDefaults.elevatedCardColors(
                            containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.96f)
                        )
                    ) {
                        val compactButtonPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)

                        Column(
                            modifier = Modifier
                                .padding(10.dp)
                                .verticalScroll(rememberScrollState()),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "Tipo de mapa y zoom",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold
                                )
                                OutlinedButton(
                                    onClick = { showMapControlsPanel = false },
                                    contentPadding = compactButtonPadding
                                ) {
                                    Text("Ocultar", style = MaterialTheme.typography.labelSmall)
                                }
                            }

                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                MapMode.entries.forEach { mapMode ->
                                    if (selectedMapMode == mapMode) {
                                        Button(
                                            onClick = { selectedMapMode = mapMode },
                                            contentPadding = compactButtonPadding
                                        ) {
                                            Text(mapMode.label, style = MaterialTheme.typography.labelSmall)
                                        }
                                    } else {
                                        OutlinedButton(
                                            onClick = { selectedMapMode = mapMode },
                                            contentPadding = compactButtonPadding
                                        ) {
                                            Text(mapMode.label, style = MaterialTheme.typography.labelSmall)
                                        }
                                    }
                                }
                            }

                            HorizontalDivider()

                            val coordinatesText = currentLocation?.let {
                                formatCoordinates(it)
                            } ?: "Esperando ubicación actual..."

                            Text(
                                text = coordinatesText,
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.primary
                            )

                            Text(
                                text = "Marcadores guardados: ${additionalMarkers.size}",
                                style = MaterialTheme.typography.bodySmall
                            )

                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Button(
                                    onClick = {
                                        permissionLauncher.launch(
                                            arrayOf(
                                                Manifest.permission.ACCESS_FINE_LOCATION,
                                                Manifest.permission.ACCESS_COARSE_LOCATION
                                            )
                                        )
                                    },
                                    contentPadding = compactButtonPadding
                                ) {
                                    Text("Solicitar permisos", style = MaterialTheme.typography.labelSmall)
                                }
                                OutlinedButton(
                                    onClick = {
                                        requestCurrentLocation(
                                            context = context,
                                            fusedLocationClient = fusedLocationClient,
                                            onLocationFound = { location ->
                                                currentLocation = location
                                                cameraTarget = location
                                                cameraZoom = 16f
                                                statusMessage = "Ubicación actual actualizada."
                                            },
                                            onMessage = { message ->
                                                statusMessage = message
                                            }
                                        )
                                    },
                                    enabled = hasLocationPermission,
                                    contentPadding = compactButtonPadding
                                ) {
                                    Text("Actualizar ubicación", style = MaterialTheme.typography.labelSmall)
                                }
                                OutlinedButton(
                                    onClick = {
                                        additionalMarkers.clear()
                                        selectedMarkerId = null
                                        statusMessage = if (currentLocation != null) {
                                            "Marcadores eliminados. Solo queda tu ubicación actual."
                                        } else {
                                            "Marcadores eliminados. Cuando obtengas tu ubicación, solo se mostrará ese marcador."
                                        }
                                    },
                                    contentPadding = compactButtonPadding
                                ) {
                                    Text("Eliminar marcadores", style = MaterialTheme.typography.labelSmall)
                                }
                            }

                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                OutlinedButton(
                                    onClick = {
                                        cameraZoom = (cameraZoom + 1f).coerceAtMost(20f)
                                        cameraTarget = currentLocation ?: cameraTarget
                                    },
                                    contentPadding = compactButtonPadding
                                ) {
                                    Text("Zoom +", style = MaterialTheme.typography.labelSmall)
                                }
                                OutlinedButton(
                                    onClick = {
                                        cameraZoom = (cameraZoom - 1f).coerceAtLeast(3f)
                                        cameraTarget = currentLocation ?: cameraTarget
                                    },
                                    contentPadding = compactButtonPadding
                                ) {
                                    Text("Zoom -", style = MaterialTheme.typography.labelSmall)
                                }
                                OutlinedButton(
                                    onClick = {
                                        cameraTarget = currentLocation ?: DefaultCenter
                                        cameraZoom = if (currentLocation != null) 16f else 12f
                                        statusMessage = if (currentLocation != null) {
                                            "Mapa centrado en tu ubicación actual."
                                        } else {
                                            "No hay ubicación actual; centrando en el punto base del proyecto."
                                        }
                                    },
                                    contentPadding = compactButtonPadding
                                ) {
                                    Text("Centrar", style = MaterialTheme.typography.labelSmall)
                                }
                            }
                        }
                    }
                } else {
                    OutlinedButton(
                        onClick = { showMapControlsPanel = true },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Mostrar panel de mapa y zoom")
                    }
                }
            }

            val markerToDelete = additionalMarkers.firstOrNull { it.id == selectedMarkerId }
            if (markerToDelete != null) {
                Row(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(16.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    OutlinedButton(
                        onClick = { selectedMarkerId = null },
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                    ) {
                        Text("Cerrar", style = MaterialTheme.typography.labelSmall)
                    }
                    Button(
                        onClick = {
                            additionalMarkers.removeAll { it.id == selectedMarkerId }
                            selectedMarkerId = null
                            statusMessage = "Marcador eliminado."
                        },
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                    ) {
                        Text("Eliminar marcador", style = MaterialTheme.typography.labelSmall)
                    }
                }
            }
        }
    }

    LaunchedEffect(googleMap, selectedMapMode, hasLocationPermission, currentLocation, additionalMarkers.size) {
        val map = googleMap ?: return@LaunchedEffect

        map.mapType = selectedMapMode.mapType
        map.uiSettings.isZoomControlsEnabled = false
        map.uiSettings.isCompassEnabled = true
        map.uiSettings.isMapToolbarEnabled = false
        map.uiSettings.isMyLocationButtonEnabled = hasLocationPermission

        try {
            map.isMyLocationEnabled = hasLocationPermission
        } catch (_: SecurityException) {
            // Ignore security issues if permissions are not fully available yet.
        }

        map.setOnMapClickListener { latLng ->
            val newMarker = MapMarkerEntry(
                id = System.currentTimeMillis(),
                position = latLng,
                title = "Marcador ${additionalMarkers.size + 1}",
                snippet = formatCoordinates(latLng)
            )
            additionalMarkers.add(newMarker)
            selectedMarkerId = null
            cameraTarget = latLng
            cameraZoom = 15f
            statusMessage = "Marcador agregado tocando el mapa."
        }

        map.setOnMarkerClickListener { marker ->
            val tagId = marker.tag as? Long
            if (tagId != null && tagId != 0L && tagId != -1L) {
                selectedMarkerId = tagId
            } else {
                selectedMarkerId = null
            }
            marker.showInfoWindow()
            true
        }

        map.clear()

        val markersToRender = buildList {
            currentLocation?.let { location ->
                add(
                    MapMarkerEntry(
                        id = 0L,
                        position = location,
                        title = "Tu ubicación",
                        snippet = formatCoordinates(location)
                    )
                )
            }
            addAll(additionalMarkers)
            if (isEmpty()) {
                add(
                    MapMarkerEntry(
                        id = -1L,
                        position = DefaultCenter,
                        title = "Proyecto Grupo 3",
                        snippet = "Punto base inicial"
                    )
                )
            }
        }

        markersToRender.forEach { entry ->
            val hue = if (entry.id == 0L) {
                BitmapDescriptorFactory.HUE_AZURE
            } else if (entry.id == -1L) {
                BitmapDescriptorFactory.HUE_GREEN
            } else {
                BitmapDescriptorFactory.HUE_RED
            }

            map.addMarker(
                MarkerOptions()
                    .position(entry.position)
                    .title(entry.title)
                    .snippet(entry.snippet)
                    .icon(BitmapDescriptorFactory.defaultMarker(hue))
            )?.tag = entry.id
        }

        if (additionalMarkers.none { it.id == selectedMarkerId }) {
            selectedMarkerId = null
        }
    }

    LaunchedEffect(googleMap, cameraTarget, cameraZoom) {
        val map = googleMap ?: return@LaunchedEffect
        map.animateCamera(CameraUpdateFactory.newLatLngZoom(cameraTarget, cameraZoom))
    }
}

@Composable
private fun rememberMapViewWithLifecycle(): MapView {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val mapView = remember { MapView(context) }

    DisposableEffect(lifecycleOwner, mapView) {
        mapView.onCreate(Bundle())

        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_START -> mapView.onStart()
                Lifecycle.Event.ON_RESUME -> mapView.onResume()
                Lifecycle.Event.ON_PAUSE -> mapView.onPause()
                Lifecycle.Event.ON_STOP -> mapView.onStop()
                else -> Unit
            }
        }

        lifecycleOwner.lifecycle.addObserver(observer)

        when {
            lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED) -> {
                mapView.onStart()
                mapView.onResume()
            }

            lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED) -> {
                mapView.onStart()
            }
        }

        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            mapView.onDestroy()
        }
    }

    return mapView
}

private fun requestCurrentLocation(
    context: Context,
    fusedLocationClient: FusedLocationProviderClient,
    onLocationFound: (LatLng) -> Unit,
    onMessage: (String) -> Unit,
) {
    val hasFineLocation = ContextCompat.checkSelfPermission(
        context,
        Manifest.permission.ACCESS_FINE_LOCATION
    ) == android.content.pm.PackageManager.PERMISSION_GRANTED
    val hasCoarseLocation = ContextCompat.checkSelfPermission(
        context,
        Manifest.permission.ACCESS_COARSE_LOCATION
    ) == android.content.pm.PackageManager.PERMISSION_GRANTED

    if (!hasFineLocation && !hasCoarseLocation) {
        onMessage("Debes conceder el permiso de ubicación antes de continuar.")
        return
    }

    val tokenSource = CancellationTokenSource()
    fusedLocationClient.getCurrentLocation(Priority.PRIORITY_HIGH_ACCURACY, tokenSource.token)
        .addOnSuccessListener { location ->
            if (location != null) {
                onLocationFound(LatLng(location.latitude, location.longitude))
                return@addOnSuccessListener
            }

            fusedLocationClient.lastLocation
                .addOnSuccessListener { lastLocation ->
                    if (lastLocation != null) {
                        onLocationFound(LatLng(lastLocation.latitude, lastLocation.longitude))
                    } else {
                        onMessage("No fue posible obtener la ubicación actual.")
                    }
                }
                .addOnFailureListener {
                    onMessage("Error al consultar la última ubicación conocida.")
                }
        }
        .addOnFailureListener { error ->
            onMessage("Error al obtener la ubicación: ${error.localizedMessage ?: "desconocido"}")
        }
}

private fun formatCoordinates(latLng: LatLng): String {
    return String.format(Locale.getDefault(), "Lat: %.6f | Lng: %.6f", latLng.latitude, latLng.longitude)
}




