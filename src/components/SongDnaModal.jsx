import React, { useEffect, useState } from 'react';
import { useNavigate } from 'react-router-dom';
import { usePlayer } from '../context/PlayerContext';
import { fetchSongDna, extractTrackCredits } from '../services/songDnaService';
import { getTrackFallbackArtwork, handleArtworkError } from '../services/artworkUtils';
import { Dna, X, Disc, User, ExternalLink, Loader2, Music2 } from 'lucide-react';

export default function SongDnaModal() {
  const navigate = useNavigate();
  const { songDnaTrack, closeSongDna } = usePlayer();
  const [dnaData, setDnaData] = useState(null);
  const [loading, setLoading] = useState(false);

  useEffect(() => {
    if (!songDnaTrack) {
      setDnaData(null);
      return;
    }

    let isCancelled = false;
    setLoading(true);
    setDnaData({ credits: extractTrackCredits(songDnaTrack), artistBio: null, songStory: null });

    fetchSongDna(songDnaTrack)
      .then((res) => {
        if (!isCancelled) {
          setDnaData(res);
          setLoading(false);
        }
      })
      .catch(() => {
        if (!isCancelled) setLoading(false);
      });

    return () => {
      isCancelled = true;
    };
  }, [songDnaTrack]);

  useEffect(() => {
    if (!songDnaTrack) return;
    const handleKeyDown = (e) => {
      if (e.key === 'Escape') closeSongDna();
    };
    window.addEventListener('keydown', handleKeyDown);
    return () => window.removeEventListener('keydown', handleKeyDown);
  }, [songDnaTrack, closeSongDna]);

  if (!songDnaTrack) return null;

  const credits = dnaData?.credits || extractTrackCredits(songDnaTrack);
  const artistBio = dnaData?.artistBio || null;
  const songStory = dnaData?.songStory || null;

  return (
    <div className="settings-modal-overlay" onClick={closeSongDna}>
      <div
        className="settings-modal-card animate-slide-up"
        style={{ maxWidth: '520px' }}
        onClick={(e) => e.stopPropagation()}
      >
        <div className="settings-modal-header">
          <div style={{ display: 'flex', alignItems: 'center', gap: '10px' }}>
            <Dna size={20} style={{ color: 'var(--echo-accent)' }} />
            <h3 style={{ fontFamily: 'var(--font-display)', fontSize: '1.2rem', fontWeight: 800, margin: 0 }}>
              Song DNA
            </h3>
          </div>
          <button
            type="button"
            onClick={closeSongDna}
            aria-label="Close Song DNA"
            className="echo-circle-btn"
            style={{ width: '34px', height: '34px' }}
          >
            <X size={18} />
          </button>
        </div>

        <div className="settings-modal-body" style={{ gap: '16px' }}>
          {/* Track Identity Card */}
          <div
            className="echo-settings-group"
            style={{
              display: 'flex',
              alignItems: 'center',
              gap: '14px',
              padding: '14px'
            }}
          >
            <img
              src={songDnaTrack.thumbnail || getTrackFallbackArtwork(songDnaTrack.title, songDnaTrack.artist)}
              alt={songDnaTrack.title}
              onError={(e) => handleArtworkError(e, getTrackFallbackArtwork(songDnaTrack.title, songDnaTrack.artist))}
              style={{
                width: '68px',
                height: '68px',
                borderRadius: 'var(--radius-md)',
                objectFit: 'cover',
                flexShrink: 0
              }}
            />
            <div style={{ minWidth: 0, flex: 1 }}>
              <h4 style={{ margin: 0, fontSize: '1.02rem', fontWeight: 800, color: 'var(--text-primary)', overflow: 'hidden', textOverflow: 'ellipsis', whiteSpace: 'nowrap' }}>
                {credits.cleanTitle}
              </h4>
              <p style={{ margin: '3px 0 0', fontSize: '0.82rem', color: 'var(--text-secondary)', overflow: 'hidden', textOverflow: 'ellipsis', whiteSpace: 'nowrap' }}>
                {songDnaTrack.artist || credits.primaryArtist}
              </p>
              <div style={{ display: 'flex', flexWrap: 'wrap', gap: '6px', marginTop: '8px' }}>
                {credits.releaseYear && (
                  <span style={{ fontSize: '0.7rem', padding: '2px 9px', borderRadius: 'var(--radius-full)', backgroundColor: 'var(--bg-surface)', border: '1px solid var(--border-subtle)', color: 'var(--text-secondary)', fontWeight: 600 }}>
                    {credits.releaseYear}
                  </span>
                )}
                {credits.language && (
                  <span style={{ fontSize: '0.7rem', padding: '2px 9px', borderRadius: 'var(--radius-full)', backgroundColor: 'var(--bg-surface)', border: '1px solid var(--border-subtle)', color: 'var(--text-secondary)', textTransform: 'capitalize', fontWeight: 600 }}>
                    {credits.language}
                  </span>
                )}
                <span style={{ fontSize: '0.7rem', padding: '2px 9px', borderRadius: 'var(--radius-full)', backgroundColor: 'var(--echo-accent-soft)', color: 'var(--echo-accent)', fontWeight: 700 }}>
                  {credits.sourceLabel}
                </span>
              </div>
            </div>
          </div>

          {/* Quick Links: Artist & Album */}
          <div style={{ display: 'flex', flexWrap: 'wrap', gap: '8px' }}>
            {credits.primaryArtist && (
              <button
                type="button"
                onClick={() => {
                  closeSongDna();
                  navigate(`/artist/${encodeURIComponent(credits.primaryArtist)}`);
                }}
                className="echo-chip"
                style={{ color: 'var(--text-primary)' }}
              >
                <User size={14} />
                <span>View {credits.primaryArtist}</span>
              </button>
            )}
            {(songDnaTrack.albumId || credits.album) && (
              <button
                type="button"
                onClick={() => {
                  closeSongDna();
                  navigate(`/album/${encodeURIComponent(songDnaTrack.albumId || credits.album)}`);
                }}
                className="echo-chip"
                style={{ color: 'var(--text-primary)' }}
              >
                <Disc size={14} />
                <span>{credits.album || 'View Album'}</span>
              </button>
            )}
          </div>

          {loading && (
            <div className="echo-settings-group" style={{ display: 'flex', alignItems: 'center', gap: '10px', padding: '12px 14px', color: 'var(--text-secondary)', fontSize: '0.825rem' }}>
              <Loader2 size={16} className="brand-logo-spin" style={{ color: 'var(--echo-accent)' }} />
              <span>Analyzing track backstory &amp; artist biography...</span>
            </div>
          )}

          {songStory?.extract && (
            <section className="echo-settings-group" style={{ padding: '14px 16px' }}>
              <div style={{ display: 'flex', alignItems: 'center', justifyContent: 'space-between', marginBottom: '6px' }}>
                <span className="echo-page-eyebrow">Behind the Track · {songStory.title}</span>
                {songStory.url && (
                  <a href={songStory.url} target="_blank" rel="noreferrer" style={{ color: 'var(--echo-accent)', display: 'inline-flex', alignItems: 'center', gap: '4px', fontSize: '0.72rem', fontWeight: 700 }}>
                    <span>Wikipedia</span>
                    <ExternalLink size={12} />
                  </a>
                )}
              </div>
              <p style={{ margin: 0, fontSize: '0.84rem', lineHeight: 1.55, color: 'var(--text-secondary)' }}>
                {songStory.extract}
              </p>
            </section>
          )}

          {artistBio?.extract && (
            <section className="echo-settings-group" style={{ padding: '14px 16px' }}>
              <div style={{ display: 'flex', alignItems: 'center', justifyContent: 'space-between', marginBottom: '6px' }}>
                <span className="echo-page-eyebrow">About {artistBio.title}</span>
                {artistBio.url && (
                  <a href={artistBio.url} target="_blank" rel="noreferrer" style={{ color: 'var(--echo-accent)', display: 'inline-flex', alignItems: 'center', gap: '4px', fontSize: '0.72rem', fontWeight: 700 }}>
                    <span>Wikipedia</span>
                    <ExternalLink size={12} />
                  </a>
                )}
              </div>
              <p style={{ margin: 0, fontSize: '0.84rem', lineHeight: 1.55, color: 'var(--text-secondary)' }}>
                {artistBio.extract}
              </p>
            </section>
          )}

          {!loading && !songStory?.extract && !artistBio?.extract && (
            <div className="echo-settings-group" style={{ padding: '14px 16px', display: 'flex', alignItems: 'center', gap: '10px', color: 'var(--text-muted)', fontSize: '0.825rem' }}>
              <Music2 size={18} />
              <span>No extended editorial notes found for this track yet.</span>
            </div>
          )}

          {/* Credits Group */}
          <section className="echo-settings-group" style={{ padding: '14px 16px' }}>
            <span className="echo-page-eyebrow" style={{ display: 'block', marginBottom: '10px' }}>
              Track Credits &amp; Metadata
            </span>
            <div style={{ display: 'grid', gridTemplateColumns: 'repeat(2, minmax(0, 1fr))', gap: '12px', fontSize: '0.82rem' }}>
              <div>
                <div style={{ color: 'var(--text-muted)', fontSize: '0.72rem' }}>Performers</div>
                <div style={{ color: 'var(--text-primary)', fontWeight: 650 }}>{credits.performers?.join(', ') || 'Unknown'}</div>
              </div>
              <div>
                <div style={{ color: 'var(--text-muted)', fontSize: '0.72rem' }}>Album / Release</div>
                <div style={{ color: 'var(--text-primary)', fontWeight: 650 }}>{credits.album || 'Single'}</div>
              </div>
              {credits.genre && (
                <div>
                  <div style={{ color: 'var(--text-muted)', fontSize: '0.72rem' }}>Genre</div>
                  <div style={{ color: 'var(--text-primary)', fontWeight: 650, textTransform: 'capitalize' }}>{credits.genre}</div>
                </div>
              )}
              {credits.durationFormatted && (
                <div>
                  <div style={{ color: 'var(--text-muted)', fontSize: '0.72rem' }}>Duration</div>
                  <div style={{ color: 'var(--text-primary)', fontWeight: 650 }}>{credits.durationFormatted}</div>
                </div>
              )}
            </div>
          </section>
        </div>
      </div>
    </div>
  );
}
