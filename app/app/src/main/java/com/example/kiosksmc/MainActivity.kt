package com.example.kiosksmc

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.activity.viewModels
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.runtime.getValue
import com.example.kiosksmc.data.LockerRepository
import com.example.kiosksmc.data.SecureSessionStorage
import com.example.kiosksmc.ui.LockerViewModel
import com.example.kiosksmc.ui.LockerApp
import com.example.kiosksmc.ui.theme.KioskSMCTheme

class MainActivity : ComponentActivity() {
    private val model: LockerViewModel by viewModels {
        object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T = LockerViewModel(
                LockerRepository(SecureSessionStorage(applicationContext), defaultServer = BuildConfig.API_BASE_URL, allowHttp = BuildConfig.DEBUG)
            ) as T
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
    override fun onResume() { super.onResume(); model.setForeground(true) }
    override fun onPause() { model.setForeground(false); super.onPause() }
}
