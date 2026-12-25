package com.example.kiosksmc.features.auth.domain

import com.example.kiosksmc.core.session.AuthSession
import com.example.kiosksmc.features.user.domain.UserProfile

data class LoginResult(val session: AuthSession, val profile: UserProfile)
