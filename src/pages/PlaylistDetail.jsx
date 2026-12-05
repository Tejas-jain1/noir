import React, { useState } from 'react';
import { useParams, useNavigate } from 'react-router-dom';
import { useLibrary } from '../context/LibraryContext';
import { usePlayer } from '../context/PlayerContext';
import { getTrackById } from '../services/mockCatalog';
import TrackList from '../components/TrackList';
import { SpotifyMark } from '../components/ImportSpotifyButton';
import { Music2, Play, Shuffle, Edit2, Trash2, Check, X } from 'lucide-react';
import { getTrackFallbackArtwork, handleArtworkError } from '../services/artworkUtils';

export default function PlaylistDetail({ onOpenAddToPlaylist }) {
  const { id } = useParams();
  const navigate = useNavigate();
  const { playlists, updatePlaylist, deletePlaylist, removeTrackFromPlaylist } = useLibrary();
  const { playTrack, toggleShuffle } = usePlayer();

  const playlist = playlists.find(p => p.id === id);

  const [isEditing, setIsEditing] = useState(false);
  const [editName, setEditName] = useState(playlist?.name || '');
  const [editDesc, setEditDesc] = useState(playlist?.description || '');

  if (!playlist) {
    return (
      <div className="page-container">
        <div className="echo-settings-group" style={{ padding: '56px 24px', textAlign: 'center', color: 'var(--text-muted)' }}>
          <h2 style={{ color: 'var(--text-primary)', marginBottom: '12px' }}>Playlist not found</h2>
          <button
            type="button"
            onClick={() => navigate('/library')}
            style={{
              padding: '10px 22px',
              borderRadius: 'var(--radius-full)',
              backgroundColor: 'var(--accent-solid)',
              color: 'var(--accent-text)',
              fontWeight: 700,
              fontSize: '0.86rem'
            }}
          >
            Return to Library
          </button>
        </div>
      </div>
    );
  }

  let tracks = playlist.tracks || [];
  if (tracks.length === 0 && playlist.trackIds && playlist.trackIds.length > 0) {
    tracks = playlist.trackIds.map(tid => getTrackById(tid)).filter(Boolean);
  }

  const playableTracks = tracks.filter(track => track.isPlayable !== false && !['unmatched', 'unavailable'].includes(track.matchStatus));
  const totalDuration = tracks.reduce((acc, t) => acc + (t.duration || 0), 0);
  const totalMinutes = Math.floor(totalDuration / 60);
  const heroArt = playlist.coverUrl || playlist.tracks?.[0]?.thumbnail || null;

  const handleSaveEdit = (e) => {
    e.preventDefault();
    if (!editName.trim()) return;
    updatePlaylist(playlist.id, {
      name: editName.trim(),
      description: editDesc.trim()
    });
    setIsEditing(false);
  };

  const handleDelete = () => {
    if (window.confirm(`Are you sure you want to delete the playlist "${playlist.name}"?`)) {
      deletePlaylist(playlist.id);
      navigate('/library');
    }
  };

  const handlePlayAll = () => {
    if (playableTracks.length > 0) {
      playTrack(playableTracks[0], playableTracks);
    }
  };

  const handleShuffleAll = () => {
    if (playableTracks.length > 0) {
      const shuffled = [...playableTracks].sort(() => Math.random() - 0.5);
      playTrack(shuffled[0], shuffled);
      toggleShuffle();
    }
  };

  return (
    <div className="page-container" style={{ gap: '24px' }}>
      {/* Echo Blurred Artwork Hero Banner */}
      <div
        className="playlist-header-banner"
        style={{
          position: 'relative',
          overflow: 'hidden',
          display: 'flex',
          alignItems: 'flex-end',
          gap: '24px',
          padding: '32px',
          borderRadius: 'var(--radius-2xl)',
          backgroundColor: '#121218',
          border: '1px solid var(--border-medium)',
          boxShadow: 'var(--shadow-md)',
          flexWrap: 'wrap',
          color: '#ffffff'
        }}
      >
        {heroArt && (
          <img
            src={heroArt}
            alt=""
            aria-hidden="true"
            style={{
              position: 'absolute',
              inset: 0,
              width: '100%',
              height: '100%',
              objectFit: 'cover',
              filter: 'blur(48px) saturate(145%) brightness(0.4)',
              transform: 'scale(1.2)',
              pointerEvents: 'none'
            }}
          />
        )}
        <div
          aria-hidden="true"
          style={{
            position: 'absolute',
            inset: 0,
            background: 'linear-gradient(125deg, rgba(10,10,16,0.5) 0%, rgba(10,10,16,0.88) 100%)',
            pointerEvents: 'none'
          }}
        />

        <div
          className="playlist-header-artwork"
          style={{
            position: 'relative',
            zIndex: 2,
            width: '140px',
            height: '140px',
            borderRadius: 'var(--radius-xl)',
            backgroundColor: 'rgba(255, 255, 255, 0.08)',
            border: '1px solid rgba(255, 255, 255, 0.2)',
            display: 'flex',
            alignItems: 'center',
            justifyContent: 'center',
            color: '#ffffff',
            boxShadow: '0 14px 32px rgba(0, 0, 0, 0.5)',
            flexShrink: 0,
            overflow: 'hidden'
          }}
        >
          {heroArt ? (
            <img
              src={heroArt}
              alt={`${playlist.name} cover`}
              style={{ width: '100%', height: '100%', objectFit: 'cover' }}
              onError={(e) => handleArtworkError(e, getTrackFallbackArtwork(playlist.name, 'Playlist'))}
            />
          ) : (
            <Music2 size={56} />
          )}
        </div>

        <div className="playlist-header-content" style={{ position: 'relative', zIndex: 2, flex: 1, minWidth: '240px' }}>
          <span style={{ fontSize: '0.72rem', fontWeight: 700, textTransform: 'uppercase', letterSpacing: '0.1em', color: 'rgba(255, 255, 255, 0.7)' }}>
            {playlist.sourceType === 'spotify' ? 'Imported Spotify Playlist' : 'Playlist'}
          </span>

          {isEditing ? (
            <form onSubmit={handleSaveEdit} style={{ display: 'flex', flexDirection: 'column', gap: '10px', marginTop: '8px' }}>
              <input
                type="text"
                value={editName}
                onChange={(e) => setEditName(e.target.value)}
                autoFocus
                style={{
                  fontSize: '1.35rem',
                  fontWeight: 800,
                  padding: '8px 14px',
                  borderRadius: 'var(--radius-md)',
                  backgroundColor: 'rgba(255, 255, 255, 0.12)',
                  border: '1px solid rgba(255, 255, 255, 0.3)',
                  color: '#ffffff'
                }}
              />
              <textarea
                value={editDesc}
                onChange={(e) => setEditDesc(e.target.value)}
                placeholder="Playlist description"
                rows={2}
                style={{
                  fontSize: '0.85rem',
                  padding: '8px 14px',
                  borderRadius: 'var(--radius-md)',
                  backgroundColor: 'rgba(255, 255, 255, 0.12)',
                  border: '1px solid rgba(255, 255, 255, 0.3)',
                  color: '#ffffff',
                  resize: 'none'
                }}
              />
              <div style={{ display: 'flex', gap: '8px' }}>
                <button
                  type="submit"
                  style={{
                    display: 'inline-flex',
                    alignItems: 'center',
                    gap: '6px',
                    padding: '7px 14px',
                    borderRadius: 'var(--radius-full)',
                    backgroundColor: '#ffffff',
                    color: '#09090d',
                    fontSize: '0.8rem',
                    fontWeight: 700
                  }}
                >
                  <Check size={14} />
                  <span>Save</span>
                </button>
                <button
                  type="button"
                  onClick={() => setIsEditing(false)}
                  style={{
                    display: 'inline-flex',
                    alignItems: 'center',
                    gap: '6px',
                    padding: '7px 14px',
                    borderRadius: 'var(--radius-full)',
                    backgroundColor: 'rgba(255, 255, 255, 0.14)',
                    color: '#ffffff',
                    fontSize: '0.8rem',
                    fontWeight: 600
                  }}
                >
                  <X size={14} />
                  <span>Cancel</span>
                </button>
              </div>
            </form>
          ) : (
            <>
              <h1 style={{ fontFamily: 'var(--font-display)', fontSize: 'clamp(1.65rem, 3.8vw, 2.75rem)', fontWeight: 800, margin: '4px 0 6px', color: '#ffffff' }}>
                {playlist.name}
              </h1>
              {playlist.description && (
                <p style={{ fontSize: '0.875rem', color: 'rgba(255, 255, 255, 0.78)', margin: '0 0 8px', lineHeight: 1.4 }}>
                  {playlist.description}
                </p>
              )}
              {playlist.sourceType === 'spotify' && playlist.sourceUrl && (
                <a className="spotify-attribution-link playlist-spotify-attribution" href={playlist.sourceUrl} target="_blank" rel="noreferrer" style={{ color: '#1DB954' }}>
                  <SpotifyMark size={16} />
                  <span>Open playlist on Spotify</span>
                </a>
              )}
              <div style={{ display: 'flex', alignItems: 'center', gap: '8px', fontSize: '0.8rem', color: 'rgba(255, 255, 255, 0.72)', flexWrap: 'wrap' }}>
                <span style={{ fontWeight: 700, color: '#ffffff' }}>
                  {playlist.sourceType === 'spotify' ? (playlist.ownerName || 'Spotify collection') : 'Personal Collection'}
                </span>
                <span>•</span>
                <span>{playlist.totalTrackCount || tracks.length} {playlist.totalTrackCount === 1 ? 'song' : 'songs'}</span>
                {totalMinutes > 0 && (
                  <>
                    <span>•</span>
                    <span>about {totalMinutes} min</span>
                  </>
                )}
              </div>
              {playlist.sourceType === 'spotify' && (
                <p className="spotify-import-results" style={{ marginTop: '8px', color: 'rgba(255, 255, 255, 0.75)' }}>
                  {playlist.matchedTrackCount || 0} playable · {playlist.unmatchedTrackCount || 0} unmatched · {playlist.unavailableTrackCount || 0} unavailable
                </p>
              )}
            </>
          )}
        </div>
      </div>

      {/* Action Controls */}
      <div style={{ display: 'flex', alignItems: 'center', justifyContent: 'space-between', flexWrap: 'wrap', gap: '12px' }}>
        <div style={{ display: 'flex', alignItems: 'center', gap: '10px' }}>
          <button
            type="button"
            onClick={handlePlayAll}
            disabled={playableTracks.length === 0}
            style={{
              display: 'inline-flex',
              alignItems: 'center',
              gap: '8px',
              padding: '11px 22px',
              borderRadius: 'var(--radius-full)',
              backgroundColor: 'var(--accent-solid)',
              color: 'var(--accent-text)',
              fontSize: '0.86rem',
              fontWeight: 700,
              boxShadow: 'var(--shadow-sm)',
              opacity: playableTracks.length === 0 ? 0.5 : 1,
              cursor: playableTracks.length === 0 ? 'not-allowed' : 'pointer'
            }}
          >
            <Play size={16} fill="currentColor" />
            <span>Play All</span>
          </button>

          <button
            type="button"
            onClick={handleShuffleAll}
            disabled={playableTracks.length === 0}
            className="echo-chip"
            style={{ padding: '10px 18px', color: 'var(--text-primary)' }}
          >
            <Shuffle size={15} />
            <span>Shuffle</span>
          </button>
        </div>

        <div style={{ display: 'flex', alignItems: 'center', gap: '8px' }}>
          <button
            type="button"
            onClick={() => {
              setEditName(playlist.name);
              setEditDesc(playlist.description || '');
              setIsEditing(!isEditing);
            }}
            className="echo-chip"
          >
            <Edit2 size={14} />
            <span>Edit</span>
          </button>

          <button
            type="button"
            onClick={handleDelete}
            className="echo-chip"
            style={{ color: '#f87171' }}
          >
            <Trash2 size={14} />
            <span>Delete</span>
          </button>
        </div>
      </div>

      {/* Tracks Table */}
      {tracks.length === 0 ? (
        <div className="echo-settings-group" style={{ textAlign: 'center', padding: '56px 20px', color: 'var(--text-muted)', display: 'flex', flexDirection: 'column', alignItems: 'center', gap: '12px' }}>
          <Music2 size={44} strokeWidth={1.5} />
          <h3 style={{ fontSize: '1.15rem', color: 'var(--text-primary)', margin: 0 }}>This playlist is empty</h3>
          <p style={{ fontSize: '0.875rem', maxWidth: '360px', margin: 0 }}>
            Add songs from Search, Home, or Explore using &ldquo;Add to Playlist&rdquo; on any track.
          </p>
          <button
            type="button"
            onClick={() => navigate('/search')}
            style={{
              marginTop: '6px',
              padding: '10px 22px',
              borderRadius: 'var(--radius-full)',
              backgroundColor: 'var(--accent-solid)',
              color: 'var(--accent-text)',
              fontWeight: 700,
              fontSize: '0.86rem'
            }}
          >
            Search Songs
          </button>
        </div>
      ) : (
        <TrackList
          tracks={tracks}
          playlistId={playlist.id}
          onRemoveFromPlaylist={removeTrackFromPlaylist}
          onOpenAddToPlaylist={onOpenAddToPlaylist}
          onTrackPlay={track => {
            if (track.isPlayable === false || ['unmatched', 'unavailable'].includes(track.matchStatus)) return;
            playTrack(track, playableTracks);
          }}
        />
      )}
    </div>
  );
}
