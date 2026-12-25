package com.example.kiosksmc.features.card.domain

data class OperationsPage(
    val content: List<CardOperation>,
    val page: Int,
    val totalPages: Int,
    val totalElements: Long,
)
