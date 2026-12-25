package com.example.kiosksmc.features.user.domain

data class UserProfile(
    val code: String,
    val fullName: String,
    val dateOfBirth: String,
    val hometown: String,
    val phone: String,
    val email: String,
    val username: String,
    val passwordChangeRequired: Boolean = false,
)
