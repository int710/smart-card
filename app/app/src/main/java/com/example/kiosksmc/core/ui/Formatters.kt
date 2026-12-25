package com.example.kiosksmc.core.ui

import java.text.NumberFormat
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

private val vi = Locale.forLanguageTag("vi-VN")

fun money(value: Long?): String =
    value?.let { NumberFormat.getIntegerInstance(vi).format(it) + "đ" } ?: "Chưa đồng bộ"

fun displayTime(value: String?): String =
    try {
        DateTimeFormatter.ofPattern("HH:mm · dd/MM/yyyy", vi)
            .withZone(ZoneId.systemDefault())
            .format(Instant.parse(value))
    } catch (_: Exception) {
        "Chưa có thời gian cập nhật"
    }

fun displayDate(value: String?): String =
    try {
        DateTimeFormatter.ofPattern("dd/MM/yyyy", vi)
            .withZone(ZoneId.systemDefault())
            .format(Instant.parse(value))
    } catch (_: Exception) {
        "Chưa xác định"
    }

fun birthDate(value: String): String =
    try {
        java.time.LocalDate.parse(value).format(DateTimeFormatter.ofPattern("dd/MM/yyyy"))
    } catch (_: Exception) {
        "Chưa có thông tin"
    }

fun initials(name: String): String =
    name
        .trim()
        .split(Regex("\\s+"))
        .filter { it.isNotEmpty() }
        .takeLast(2)
        .map { it.first().uppercaseChar() }
        .joinToString("")
        .ifEmpty { "K" }
