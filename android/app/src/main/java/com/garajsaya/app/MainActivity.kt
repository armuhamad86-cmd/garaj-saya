package com.garajsaya.app

import android.Manifest
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import com.garajsaya.app.ui.GarajNavHost
import com.garajsaya.app.ui.theme.GarajTheme

class MainActivity : ComponentActivity() {
    private val askNotif = registerForActivityResult(ActivityResultContracts.RequestPermission()) {}

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        if (Build.VERSION.SDK_INT >= 33) askNotif.launch(Manifest.permission.POST_NOTIFICATIONS)
        setContent { GarajTheme { GarajNavHost() } }
    }

    override fun onStart() {
        super.onStart()
        (application as GarajApp).sync.schedule(300) // pick up changes made on other devices
    }
}
