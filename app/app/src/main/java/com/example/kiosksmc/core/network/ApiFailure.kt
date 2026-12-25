package com.example.kiosksmc.core.network

class ApiFailure(val status: Int, override val message: String) : Exception(message)
