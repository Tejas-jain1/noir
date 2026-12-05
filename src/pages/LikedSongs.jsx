import React, { useState } from 'react';
import { useLibrary } from '../context/LibraryContext';
import { usePlayer } from '../context/PlayerContext';
import TrackList from '../components/TrackList';
import { Heart, Play, Shuffle, Search } from 'lucide-react';
import { useNavigate } from 'react-router-dom';

export default function LikedSongs({ onOpenAddToPlaylist }) {
  const { likedSongs } = useLibrary();
  const { playTrack, toggleShuffle } = usePlayer();
  const navigate = useNavigate();

  const [filterQuery, setFilterQuery] = useState('');

  const filteredSongs = likedSongs.filter(track =>
    track.title.toLowerCase().includes(filterQuery.toLowerCase()) ||
    track.artist.toLowerCase().includes(filterQuery.toLowerCase())
  );

  const totalDuration = likedSongs.reduce((acc, t) => acc + (t.duration || 180), 0);
  const totalMinutes = Math.floor(totalDuration / 60);

  const handlePlayAll = () => {
    if (likedSongs.length > 0) {
      playTrack(likedSongs[0], likedSongs);
    }
  };

  const handleShuffleAll = () => {
    if (likedSongs.length > 0) {
      const shuffled = [...likedSongs].sort(() => Math.random() - 0.5);
      playTrack(shuffled[0], shuffled);
      toggleShuffle();
    }
  };

  return (
    <div className="page-container" style={{ gap: '24px' }}>
      {/* Echo Warm Rose Glass Hero Banner */}
      <div
        className="playlist-header-banner"
        style={{
          display: 'flex',
          alignItems: 'flex-end',
          gap: '24px',
          padding: '32px',
          borderRadius: 'var(--radius-2xl)',
          background: 'linear-gradient(135deg, rgba(237, 85, 100, 0.24) 0%, var(--bg-card) 100%)',
          border: '1px solid var(--echo-accent-border)',
          boxShadow: 'var(--shadow-md)',
          flexWrap: 'wrap'
        }}
      >
        <div
          className="playlist-header-artwork"
          style={{
            width: '132px',
            height: '132px',
            borderRadius: 'var(--radius-xl)',
            backgroundColor: 'var(--echo-accent)',
            color: '#ffffff',
            display: 'flex',
            alignItems: 'center',
            justifyContent: 'center',
            boxShadow: '0 14px 32px rgba(237, 85, 100, 0.35)',
            flexShrink: 0
          }}
        >
          <Heart size={56} fill="currentColor" />
        </div>

        <div className="playlist-header-content" style={{ display: 'flex', flexDirection: 'column', gap: '8px' }}>
          <span className="echo-page-eyebrow" style={{ color: 'var(--echo-accent)' }}>
            Favorites Collection
          </span>
          <h1 style={{ fontFamily: 'var(--font-display)', fontSize: 'clamp(1.75rem, 4vw, 2.9rem)', fontWeight: 800, margin: 0 }}>
            Liked Songs
          </h1>
          <div style={{ display: 'flex', alignItems: 'center', gap: '8px', fontSize: '0.875rem', color: 'var(--text-secondary)' }}>
            <span style={{ fontWeight: 700, color: 'var(--text-primary)' }}>You</span>
            <span>•</span>
            <span>{likedSongs.length} {likedSongs.length === 1 ? 'song' : 'songs'}</span>
            {totalMinutes > 0 && (
              <>
                <span>•</span>
                <span>about {totalMinutes} min</span>
              </>
            )}
          </div>
        </div>
      </div>

      {/* Action Controls & Search Within */}
      <div style={{ display: 'flex', alignItems: 'center', justifyContent: 'space-between', flexWrap: 'wrap', gap: '12px' }}>
        <div style={{ display: 'flex', alignItems: 'center', gap: '10px' }}>
          <button
            type="button"
            onClick={handlePlayAll}
            disabled={likedSongs.length === 0}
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
              opacity: likedSongs.length === 0 ? 0.5 : 1,
              cursor: likedSongs.length === 0 ? 'not-allowed' : 'pointer'
            }}
          >
            <Play size={16} fill="currentColor" />
            <span>Play All</span>
          </button>

          <button
            type="button"
            onClick={handleShuffleAll}
            disabled={likedSongs.length === 0}
            className="echo-chip"
            style={{ padding: '10px 18px', color: 'var(--text-primary)' }}
          >
            <Shuffle size={15} />
            <span>Shuffle</span>
          </button>
        </div>

        {likedSongs.length > 0 && (
          <div className="banner-search-wrapper" style={{ position: 'relative', width: '240px' }}>
            <Search size={15} style={{ position: 'absolute', left: '14px', top: '50%', transform: 'translateY(-50%)', color: 'var(--text-muted)' }} />
            <input
              type="text"
              placeholder="Filter liked songs..."
              value={filterQuery}
              onChange={(e) => setFilterQuery(e.target.value)}
              style={{
                width: '100%',
                height: '38px',
                padding: '0 14px 0 38px',
                borderRadius: 'var(--radius-full)',
                backgroundColor: 'var(--bg-input)',
                border: '1px solid var(--border-medium)',
                color: 'var(--text-primary)',
                fontSize: '0.82rem'
              }}
            />
          </div>
        )}
      </div>

      {/* Track List */}
      {likedSongs.length === 0 ? (
        <div className="echo-settings-group" style={{ textAlign: 'center', padding: '56px 20px', color: 'var(--text-muted)', display: 'flex', flexDirection: 'column', alignItems: 'center', gap: '12px' }}>
          <Heart size={44} strokeWidth={1.5} style={{ color: 'var(--echo-accent)' }} />
          <h3 style={{ fontSize: '1.15rem', color: 'var(--text-primary)', margin: 0 }}>Songs you like will appear here</h3>
          <p style={{ fontSize: '0.875rem', maxWidth: '360px', margin: 0 }}>
            Tap the heart icon on any song to save it to your favorites collection.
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
            Explore Music
          </button>
        </div>
      ) : (
        <TrackList
          tracks={filteredSongs}
          onOpenAddToPlaylist={onOpenAddToPlaylist}
          emptyMessage={filterQuery ? `No liked songs match "${filterQuery}".` : 'No liked songs found.'}
        />
      )}
    </div>
  );
}
