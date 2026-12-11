package com.tejasjain.noir.domain.model

data class ListeningHistoryItem(
    val id: Long = 0L,
    val song: Song,
    val playedAtMs: Long,
    val progressMs: Long = 0L
)
