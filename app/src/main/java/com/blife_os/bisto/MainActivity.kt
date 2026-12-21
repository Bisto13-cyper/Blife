package com.blife_os.bisto

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.SystemBarStyle
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.collectAsState
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.unit.dp
import androidx.compose.runtime.getValue
import com.blife_os.bisto.ui.BlifeApp
import com.blife_os.bisto.ui.theme.BlifeThemeHost

class MainActivity : FragmentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
        )
        val app = application as BlifeApplication

        setContent {
            val preview by app.themePreview.collectAsState()
            BlifeThemeHost(preferences = app.preferences, preview = preview) {
                val context = LocalContext.current
                val permissionLauncher = rememberLauncherForActivityResult(
                    contract = ActivityResultContracts.RequestPermission()
                ) { /* reminders stay off if the person says no; nothing else breaks */ }

                LaunchedEffect(Unit) {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        val granted = ContextCompat.checkSelfPermission(
                            context,
                            Manifest.permission.POST_NOTIFICATIONS
                        ) == PackageManager.PERMISSION_GRANTED
                        if (!granted) {
                            permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                        }
                    }
                }

                val pet by app.preferences.pet.collectAsState()
                val petCorner by app.preferences.petCorner.collectAsState()
                val scheme = androidx.compose.material3.MaterialTheme.colorScheme
                val isDark = scheme.background.luminance() < 0.5f
                val page = com.blife_os.bisto.ui.theme.BlifePalette.page(
                    dark = isDark,
                    amoled = scheme.background == androidx.compose.ui.graphics.Color.Black,
                    accent = scheme.primary
                )
                androidx.compose.foundation.layout.Box(
                    modifier = androidx.compose.ui.Modifier
                        .fillMaxSize()
                        .background(com.blife_os.bisto.ui.theme.BlifePalette.groundColor(isDark, scheme.background == androidx.compose.ui.graphics.Color.Black))
                        .background(page)
                ) {
                    BlifeApp()
                    com.blife_os.bisto.ui.pets.PetOverlay(
                        pet = pet,
                        corner = petCorner,
                        modifier = androidx.compose.ui.Modifier
                            .fillMaxSize()
                            .padding(bottom = 72.dp)
                    )
                }
            }
        }
    }
}
