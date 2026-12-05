import React, { useState, useMemo } from 'react';
import { useLibrary } from '../context/LibraryContext';
import { usePlayer } from '../context/PlayerContext';
import { useNavigate } from 'react-router-dom';
import {
  Library,
  Plus,
  Heart,
  Music2,
  Clock,
  SlidersHorizontal,
  TrendingUp,
  ArrowUp,
  ArrowDown,
  ListMusic
} from 'lucide-react';
import ImportSpotifyButton, { SpotifyMark } from '../components/ImportSpotifyButton';
import { getTrackFallbackArtwork, handleArtworkError } from '../services/artworkUtils';

export default function LibraryPage({ onOpenCreatePlaylist, onOpenSpotifyImport }) {
  const { playlists, likedSongs, recentlyPlayed } = useLibrary();
  const { openAudioEffects } = usePlayer();
  const navigate = useNavigate();

  const [sourceTab, setSourceTab] = useState('in-app'); // 'in-app' | 'spotify'
  const [chipFilter, setChipFilter] = useState('all'); // 'all' | 'playlists' | 'liked'
  const [sortBy, setSortBy] = useState('recent'); // 'recent' | 'name' | 'tracks'
  const [sortAsc, setSortAsc] = useState(false);

  const visiblePlaylists = useMemo(() => {
    const filtered = playlists.filter((pl) => {
      const isSpotify = pl.sourceType === 'spotify' || pl.source === 'spotify_import';
      if (sourceTab === 'spotify') return isSpotify;
      return true;
    });

    const sorted = [...filtered].sort((a, b) => {
      if (sortBy === 'name') {
        return (a.name || '').localeCompare(b.name || '');
      }
      if (sortBy === 'tracks') {
        const lenA = (a.tracks || a.trackIds || []).length;
        const lenB = (b.tracks || b.trackIds || []).length;
        return lenB - lenA;
      }
      return (b.updatedAt || b.createdAt || 0) > (a.updatedAt || a.createdAt || 0) ? 1 : -1;
    });

    return sortAsc ? sorted.reverse() : sorted;
  }, [playlists, sourceTab, sortBy, sortAsc]);

  const sortLabelMap = {
    recent: 'Date added',
    name: 'Alphabetical',
    tracks: 'Song count'
  };

  const cycleSort = () => {
    const order = ['recent', 'name', 'tracks'];
    const next = order[(order.indexOf(sortBy) + 1) % order.length];
    setSortBy(next);
  };

  return (
    <div className="page-container" style={{ gap: '24px' }}>
      {/* 1. Echo Bold Display Header */}
      <div className="echo-page-header">
        <div className="echo-page-title-wrap">
          <span className="echo-page-eyebrow">Your Personal Collection</span>
          <h1 className="echo-page-title">Library</h1>
        </div>

        <div className="echo-page-actions">
          <ImportSpotifyButton onClick={() => onOpenSpotifyImport?.('')} compact />
          <button
            type="button"
            onClick={onOpenCreatePlaylist}
            style={{
              display: 'inline-flex',
              alignItems: 'center',
              gap: '7px',
              padding: '9px 16px',
              borderRadius: 'var(--radius-full)',
              backgroundColor: 'var(--accent-solid)',
              color: 'var(--accent-text)',
              fontSize: '0.82rem',
              fontWeight: 700,
              boxShadow: 'var(--shadow-sm)'
            }}
          >
            <Plus size={16} />
            <span>New Playlist</span>
          </button>
        </div>
      </div>

      {/* 2. Echo Filter Chips Strip (Playlists / Liked / All) */}
      <div className="echo-chip-row">
        {[
          { id: 'all', label: 'All Collections' },
          { id: 'playlists', label: 'Playlists' },
          { id: 'liked', label: 'Liked Songs' }
        ].map((chip) => (
          <button
            key={chip.id}
            type="button"
            onClick={() => setChipFilter(chip.id)}
            className={`echo-chip ${chipFilter === chip.id ? 'active' : ''}`}
          >
            <span>{chip.label}</span>
          </button>
        ))}
      </div>

      {/* 3. Echo Segmented Pill Switcher (matching library.png In App Library | Spotify) */}
      <div className="echo-segmented-control" style={{ maxWidth: '520px' }}>
        <button
          type="button"
          onClick={() => setSourceTab('in-app')}
          className={`echo-segmented-btn ${sourceTab === 'in-app' ? 'active' : ''}`}
        >
          <Library size={15} />
          <span>In App Library</span>
        </button>

        <button
          type="button"
          onClick={() => setSourceTab('spotify')}
          className={`echo-segmented-btn ${sourceTab === 'spotify' ? 'active' : ''}`}
        >
          <SpotifyMark size={15} />
          <span>Spotify</span>
        </button>
      </div>

      {/* 4. Echo 2-up / 4-up Quick Action Pill Grid (library.png pattern) */}
      <div className="echo-quick-pill-grid">
        <button
          type="button"
          onClick={() => navigate('/liked')}
          className="echo-quick-pill"
        >
          <Heart size={17} fill="var(--echo-accent)" style={{ color: 'var(--echo-accent)', flexShrink: 0 }} />
          <span>Liked ({likedSongs.length})</span>
        </button>

        <button
          type="button"
          onClick={() => navigate('/recent')}
          className="echo-quick-pill"
        >
          <Clock size={17} style={{ color: 'var(--text-primary)', flexShrink: 0 }} />
          <span>Recent ({recentlyPlayed.length})</span>
        </button>

        <button
          type="button"
          onClick={() => openAudioEffects && openAudioEffects('eq')}
          className="echo-quick-pill"
        >
          <SlidersHorizontal size={17} style={{ color: 'var(--text-primary)', flexShrink: 0 }} />
          <span>Audio EQ</span>
        </button>

        <button
          type="button"
          onClick={() => navigate('/explore')}
          className="echo-quick-pill"
        >
          <TrendingUp size={17} style={{ color: 'var(--text-primary)', flexShrink: 0 }} />
          <span>Top Discovery</span>
        </button>
      </div>

      {/* 5. Playlists & Liked Section Header + Sort Pills (library.png) */}
      <div>
        <div style={{ display: 'flex', alignItems: 'center', justifyContent: 'space-between', flexWrap: 'wrap', gap: '12px', marginBottom: '14px' }}>
          <h2 style={{ fontFamily: 'var(--font-display)', fontSize: '1.35rem', fontWeight: 800, margin: 0 }}>
            {sourceTab === 'spotify' ? 'Imported from Spotify' : 'Playlists'}
          </h2>

          <div style={{ display: 'flex', alignItems: 'center', gap: '8px' }}>
            <button
              type="button"
              onClick={cycleSort}
              className="echo-chip"
              style={{ color: 'var(--text-primary)' }}
              title="Change sort order"
            >
              <ListMusic size={14} />
              <span>{sortLabelMap[sortBy]}</span>
            </button>

            <button
              type="button"
              onClick={() => setSortAsc(!sortAsc)}
              className="echo-circle-btn"
              style={{ width: '34px', height: '34px' }}
              title={sortAsc ? 'Sort Ascending' : 'Sort Descending'}
            >
              {sortAsc ? <ArrowDown size={15} /> : <ArrowUp size={15} />}
            </button>
          </div>
        </div>

        {/* Grid */}
        <div
          className="mobile-cards-grid library-cards-grid"
          style={{
            display: 'grid',
            gridTemplateColumns: 'repeat(auto-fill, minmax(195px, 1fr))',
            gap: '14px'
          }}
        >
          {/* Liked Songs Card */}
          {sourceTab === 'in-app' && (chipFilter === 'all' || chipFilter === 'liked') && (
            <div
              className="library-card echo-glass"
              onClick={() => navigate('/liked')}
              style={{
                padding: '18px',
                borderRadius: 'var(--radius-xl)',
                background: 'linear-gradient(145deg, var(--echo-accent-soft) 0%, var(--bg-card) 100%)',
                border: '1px solid var(--echo-accent-border)',
                cursor: 'pointer',
                display: 'flex',
                flexDirection: 'column',
                justifyContent: 'space-between',
                minHeight: '184px',
                transition: 'transform var(--transition-fast)'
              }}
            >
              <div
                style={{
                  width: '44px',
                  height: '44px',
                  borderRadius: '14px',
                  backgroundColor: 'var(--echo-accent)',
                  color: '#ffffff',
                  display: 'flex',
                  alignItems: 'center',
                  justifyContent: 'center',
                  boxShadow: 'var(--shadow-sm)'
                }}
              >
                <Heart size={20} fill="currentColor" />
              </div>

              <div>
                <h3 style={{ fontFamily: 'var(--font-display)', fontSize: '1.12rem', fontWeight: 800, margin: '0 0 4px' }}>
                  Liked Songs
                </h3>
                <p style={{ fontSize: '0.8rem', color: 'var(--text-secondary)', margin: 0 }}>
                  {likedSongs.length} {likedSongs.length === 1 ? 'track' : 'tracks'} saved
                </p>
              </div>
            </div>
          )}

          {/* User Playlists */}
          {(chipFilter === 'all' || chipFilter === 'playlists') && visiblePlaylists.map((pl) => {
            const songCount = pl.tracks ? pl.tracks.length : (pl.trackIds ? pl.trackIds.length : 0);
            const cover = pl.coverUrl || pl.thumbnail || pl.cover || pl.tracks?.[0]?.thumbnail || null;

            return (
              <div
                key={pl.id}
                className="library-card"
                onClick={() => navigate(`/playlist/${pl.id}`)}
                style={{
                  padding: '16px',
                  borderRadius: 'var(--radius-xl)',
                  backgroundColor: 'var(--bg-card)',
                  border: '1px solid var(--border-subtle)',
                  cursor: 'pointer',
                  display: 'flex',
                  flexDirection: 'column',
                  justifyContent: 'space-between',
                  minHeight: '184px',
                  transition: 'transform var(--transition-fast), border-color var(--transition-fast), background var(--transition-fast)'
                }}
              >
                {cover ? (
                  <img
                    className="library-playlist-artwork"
                    src={cover}
                    alt={pl.name}
                    loading="lazy"
                    onError={(e) => handleArtworkError(e, getTrackFallbackArtwork(pl.name, 'Playlist'))}
                    style={{
                      width: '68px',
                      height: '68px',
                      borderRadius: 'var(--radius-md)',
                      objectFit: 'cover',
                      boxShadow: 'var(--shadow-sm)',
                      border: '1px solid var(--border-subtle)'
                    }}
                  />
                ) : (
                  <div
                    style={{
                      width: '60px',
                      height: '60px',
                      borderRadius: 'var(--radius-md)',
                      backgroundColor: 'var(--bg-surface)',
                      border: '1px solid var(--border-medium)',
                      display: 'flex',
                      alignItems: 'center',
                      justifyContent: 'center',
                      color: 'var(--text-primary)'
                    }}
                  >
                    <Music2 size={24} />
                  </div>
                )}

                <div style={{ marginTop: '12px' }}>
                  <h3
                    style={{
                      fontSize: '0.98rem',
                      fontWeight: 700,
                      margin: '0 0 3px',
                      whiteSpace: 'nowrap',
                      overflow: 'hidden',
                      textOverflow: 'ellipsis'
                    }}
                    title={pl.name}
                  >
                    {pl.name}
                  </h3>
                  <p
                    style={{
                      fontSize: '0.75rem',
                      color: 'var(--text-secondary)',
                      margin: 0,
                      whiteSpace: 'nowrap',
                      overflow: 'hidden',
                      textOverflow: 'ellipsis'
                    }}
                  >
                    {pl.sourceType === 'spotify' || pl.source === 'spotify_import'
                      ? 'Imported from Spotify'
                      : (pl.description || `${songCount} songs`)}
                  </p>
                  <span style={{ fontSize: '0.7rem', color: 'var(--text-muted)', display: 'block', marginTop: '4px' }}>
                    {songCount} {songCount === 1 ? 'song' : 'songs'}
                  </span>
                  {(pl.sourceType === 'spotify' || pl.source === 'spotify_import') && (
                    <div
                      style={{
                        display: 'inline-flex',
                        alignItems: 'center',
                        gap: '5px',
                        marginTop: '6px',
                        color: '#1DB954',
                        fontSize: '0.7rem',
                        fontWeight: 700
                      }}
                    >
                      <SpotifyMark size={13} />
                      <span>Spotify Playlist</span>
                    </div>
                  )}
                </div>
              </div>
            );
          })}
        </div>

        {/* Empty State when Spotify tab or filter has 0 playlists */}
        {visiblePlaylists.length === 0 && (sourceTab === 'spotify' || chipFilter === 'playlists') && (
          <div
            className="echo-settings-group"
            style={{
              marginTop: '12px',
              padding: '32px 20px',
              textAlign: 'center',
              color: 'var(--text-muted)',
              fontSize: '0.88rem'
            }}
          >
            {sourceTab === 'spotify'
              ? 'No Spotify playlists imported yet. Use Import Spotify above to bring them into NOIR.'
              : 'Your playlists will show up here.'}
          </div>
        )}
      </div>
    </div>
  );
}
