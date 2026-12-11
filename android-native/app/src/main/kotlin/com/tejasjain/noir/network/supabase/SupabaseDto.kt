package com.tejasjain.noir.network.supabase

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * DTOs aligned with the existing NOIR Supabase Postgres schema (`supabase/schema.sql`).
 * Kept read/sync-ready; cloud writes are deferred until schema migration approval.
 */
@Serializable
data class SupabaseProfileDto(
    val id: String,
    val email: String? = null,
    @SerialName("display_name") val displayName: String? = null,
    @SerialName("avatar_url") val avatarUrl: String? = null
)

@Serializable
data class SupabasePlaylistDto(
    val id: String,
    @SerialName("user_id") val userId: String,
    val name: String,
    val description: String = "",
    @SerialName("cover_url") val coverUrl: String? = null,
    @SerialName("source_type") val sourceType: String = "noir",
    @SerialName("is_public") val isPublic: Boolean = false
)

@Serializable
data class SupabaseLikedTrackDto(
    @SerialName("user_id") val userId: String,
    @SerialName("track_id") val trackId: String,
    val title: String = "",
    val artist: String = "",
    val artwork: String = "",
    val duration: Int = 0
)

@Serializable
data class SupabaseHistoryDto(
    @SerialName("user_id") val userId: String,
    @SerialName("track_id") val trackId: String,
    val title: String = "",
    val artist: String = "",
    val artwork: String = "",
    val duration: Int = 0,
    @SerialName("progress_ms") val progressMs: Int = 0,
    @SerialName("played_at") val playedAt: String? = null
)
