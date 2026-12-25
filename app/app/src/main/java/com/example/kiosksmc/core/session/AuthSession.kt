package com.example.kiosksmc.core.session

data class AuthSession(val token: String, val expiresAt: Long, val serverUrl: String)
