import React, { useMemo, useState } from 'react';
import { useLibrary } from '../context/LibraryContext';
import { usePlayer } from '../context/PlayerContext';
import TrackList from '../components/TrackList';
import { computeListeningSummary } from '../services/listeningStatsService';
import { Clock, Play, Music, Trash2, BarChart3 } from 'lucide-react';
import { useNavigate } from 'react-router-dom';

function formatStatDuration(ms) {
  const totalMins = Math.floor((Number(ms) || 0) / 60000);
  if (totalMins < 1) return '< 1m';
  const hrs = Math.floor(totalMins / 60);
  const mins = totalMins % 60;
  return hrs > 0 ? `${hrs}h ${mins}m` : `${mins}m`;
}

export default function RecentlyPlayed({ onOpenAddToPlaylist }) {
  const { recentlyPlayed, clearRecentlyPlayed, user } = useLibrary();
  const { playTrack, currentTrack } = usePlayer();
  const navigate = useNavigate();
  const [showInsights, setShowInsights] = useState(true);

  const statsSummary = useMemo(
    () => computeListeningSummary(user?.id || 'guest'),
    [user?.id, recentlyPlayed.length, currentTrack?.id]
  );

  const handlePlayAll = () => {
    if (recentlyPlayed.length > 0) {
      playTrack(recentlyPlayed[0], recentlyPlayed);
    }
  };

  return (
    <div className="page-container" style={{ gap: '24px' }}>
      {/* Echo History Hero Banner */}
      <div
        className="playlist-header-banner"
        style={{
          display: 'flex',
          alignItems: 'flex-end',
          gap: '24px',
          padding: '32px',
          borderRadius: 'var(--radius-2xl)',
          background: 'linear-gradient(135deg, var(--bg-card-hover) 0%, var(--bg-card) 100%)',
          border: '1px solid var(--border-medium)',
          boxShadow: 'var(--shadow-md)',
          flexWrap: 'wrap'
        }}
      >
        <div
          className="playlist-header-artwork"
          style={{
            width: '118px',
            height: '118px',
            borderRadius: 'var(--radius-xl)',
            backgroundColor: 'var(--glass-pill-active)',
            border: '1px solid var(--border-medium)',
            display: 'flex',
            alignItems: 'center',
            justifyContent: 'center',
            color: 'var(--echo-accent)',
            flexShrink: 0
          }}
        >
          <Clock size={48} />
        </div>

        <div className="playlist-header-content" style={{ display: 'flex', flexDirection: 'column', gap: '8px' }}>
          <span className="echo-page-eyebrow">Listening History &amp; Insights</span>
          <h1 style={{ fontFamily: 'var(--font-display)', fontSize: 'clamp(1.7rem, 4vw, 2.75rem)', fontWeight: 800, margin: 0 }}>
            Recently Played
          </h1>
          <div style={{ fontSize: '0.875rem', color: 'var(--text-secondary)' }}>
            {recentlyPlayed.length} {recentlyPlayed.length === 1 ? 'track' : 'tracks'} in recent rotation
          </div>
        </div>
      </div>

      {/* Action Controls */}
      {recentlyPlayed.length > 0 && (
        <div style={{ display: 'flex', alignItems: 'center', justifyContent: 'space-between', flexWrap: 'wrap', gap: '12px' }}>
          <button
            type="button"
            onClick={handlePlayAll}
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
              boxShadow: 'var(--shadow-sm)'
            }}
          >
            <Play size={16} fill="currentColor" />
            <span>Play History</span>
          </button>

          <button
            type="button"
            onClick={clearRecentlyPlayed}
            className="echo-chip"
            title="Clear listening history"
          >
            <Trash2 size={14} />
            <span>Clear History</span>
          </button>
        </div>
      )}

      {/* Echo-Style Listening Stats & Weekly Vibe Summary */}
      {statsSummary.totalPlays > 0 && (
        <section className="echo-settings-group" style={{ padding: '18px 20px' }}>
          <div style={{ display: 'flex', alignItems: 'center', justifyContent: 'space-between', marginBottom: showInsights ? '14px' : 0 }}>
            <div style={{ display: 'flex', alignItems: 'center', gap: '9px' }}>
              <BarChart3 size={18} style={{ color: 'var(--echo-accent)' }} />
              <span style={{ fontFamily: 'var(--font-display)', fontSize: '0.95rem', fontWeight: 800, color: 'var(--text-primary)' }}>
                Listening Insights · Weekly Vibe
              </span>
            </div>
            <button
              type="button"
              onClick={() => setShowInsights(prev => !prev)}
              className="echo-chip"
              style={{ padding: '4px 11px', fontSize: '0.73rem' }}
            >
              {showInsights ? 'Hide' : 'Show'}
            </button>
          </div>

          {showInsights && (
            <div style={{ display: 'grid', gridTemplateColumns: 'repeat(auto-fit, minmax(130px, 1fr))', gap: '10px' }}>
              <div style={{ padding: '12px 14px', borderRadius: 'var(--radius-lg)', backgroundColor: 'var(--bg-surface)', border: '1px solid var(--border-subtle)' }}>
                <div style={{ fontSize: '0.68rem', color: 'var(--text-muted)', textTransform: 'uppercase', letterSpacing: '0.06em', fontWeight: 700 }}>Today</div>
                <div style={{ fontFamily: 'var(--font-display)', fontSize: '1.15rem', fontWeight: 800, color: 'var(--text-primary)', marginTop: '3px' }}>{formatStatDuration(statsSummary.todayPlayMs)}</div>
              </div>
              <div style={{ padding: '12px 14px', borderRadius: 'var(--radius-lg)', backgroundColor: 'var(--bg-surface)', border: '1px solid var(--border-subtle)' }}>
                <div style={{ fontSize: '0.68rem', color: 'var(--text-muted)', textTransform: 'uppercase', letterSpacing: '0.06em', fontWeight: 700 }}>Total Plays</div>
                <div style={{ fontFamily: 'var(--font-display)', fontSize: '1.15rem', fontWeight: 800, color: 'var(--text-primary)', marginTop: '3px' }}>{statsSummary.totalPlays}</div>
              </div>
              <div style={{ padding: '12px 14px', borderRadius: 'var(--radius-lg)', backgroundColor: 'var(--bg-surface)', border: '1px solid var(--border-subtle)' }}>
                <div style={{ fontSize: '0.68rem', color: 'var(--text-muted)', textTransform: 'uppercase', letterSpacing: '0.06em', fontWeight: 700 }}>Dominant Vibe</div>
                <div style={{ fontFamily: 'var(--font-display)', fontSize: '1.15rem', fontWeight: 800, color: 'var(--echo-accent)', marginTop: '3px' }}>{statsSummary.dominantVibe}</div>
              </div>
              <div style={{ padding: '12px 14px', borderRadius: 'var(--radius-lg)', backgroundColor: 'var(--bg-surface)', border: '1px solid var(--border-subtle)' }}>
                <div style={{ fontSize: '0.68rem', color: 'var(--text-muted)', textTransform: 'uppercase', letterSpacing: '0.06em', fontWeight: 700 }}>Top Artist</div>
                <div style={{ fontFamily: 'var(--font-display)', fontSize: '0.98rem', fontWeight: 800, color: 'var(--text-primary)', marginTop: '4px', whiteSpace: 'nowrap', overflow: 'hidden', textOverflow: 'ellipsis' }}>
                  {statsSummary.topArtists[0]?.name || '—'}
                </div>
              </div>
            </div>
          )}
        </section>
      )}

      {/* Track List */}
      {recentlyPlayed.length === 0 ? (
        <div className="echo-settings-group" style={{ textAlign: 'center', padding: '56px 20px', color: 'var(--text-muted)', display: 'flex', flexDirection: 'column', alignItems: 'center', gap: '12px' }}>
          <Music size={44} strokeWidth={1.5} />
          <h3 style={{ fontSize: '1.15rem', color: 'var(--text-primary)', margin: 0 }}>No listening history yet</h3>
          <p style={{ fontSize: '0.875rem', maxWidth: '360px', margin: 0 }}>
            Tracks you play will be remembered here so you can easily jump back in.
          </p>
          <button
            type="button"
            onClick={() => navigate('/')}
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
            Browse Home
          </button>
        </div>
      ) : (
        <TrackList
          tracks={recentlyPlayed}
          onOpenAddToPlaylist={onOpenAddToPlaylist}
        />
      )}
    </div>
  );
}
