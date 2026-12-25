package com.example.kiosksmc

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.runtime.getValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.kiosksmc.app.LockerApp
import com.example.kiosksmc.app.LockerViewModel
import com.example.kiosksmc.app.data.LockerRepository
import com.example.kiosksmc.core.designsystem.theme.KioskSMCTheme
import com.example.kiosksmc.core.session.SecureSessionStorage

class MainActivity : ComponentActivity() {
    private val model: LockerViewModel by viewModels {
        object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T =
                LockerViewModel(
                    LockerRepository(
                        SecureSessionStorage(applicationContext),
                        defaultServer = BuildConfig.API_BASE_URL,
                        allowHttp = BuildConfig.DEBUG,
                    )
                )
                    as T
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            KioskSMCTheme {
                val state by model.state.collectAsStateWithLifecycle()
                LockerApp(state, model)
            }
        }
    }

    override fun onResume() {
        super.onResume()
        model.setForeground(true)
    }

    override fun onPause() {
        model.setForeground(false)
        super.onPause()
    }
}
