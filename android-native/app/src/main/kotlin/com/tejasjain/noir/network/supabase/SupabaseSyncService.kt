package com.tejasjain.noir.network.supabase

import io.github.jan.supabase.postgrest.from
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Cloud synchronization gateway for NOIR Supabase Postgres tables.
 * Read-only scaffolding for initial phase; cloud mutations remain disabled until
 * cloud schema updates are approved.
 */
@Singleton
class SupabaseSyncService @Inject constructor(
    private val provider: SupabaseClientProvider
) {
    suspend fun fetchUserPlaylists(userId: String): Result<List<SupabasePlaylistDto>> = runCatching {
        val client = provider.client ?: error("Supabase is not configured")
        client.from("playlists")
            .select {
                filter { eq("user_id", userId) }
            }
            .decodeList<SupabasePlaylistDto>()
    }

    suspend fun fetchLikedTracks(userId: String): Result<List<SupabaseLikedTrackDto>> = runCatching {
        val client = provider.client ?: error("Supabase is not configured")
        client.from("liked_tracks")
            .select {
                filter { eq("user_id", userId) }
            }
            .decodeList<SupabaseLikedTrackDto>()
    }
}
