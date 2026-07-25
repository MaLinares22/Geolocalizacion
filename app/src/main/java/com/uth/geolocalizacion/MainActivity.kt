package com.uth.geolocalizacion

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import com.uth.geolocalizacion.ui.theme.GeolocalizacionTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            GeolocalizacionTheme {
                MapScreen()
            }
        }
    }
}
