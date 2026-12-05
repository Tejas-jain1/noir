import React, { useState } from 'react';
import { usePlayer } from '../context/PlayerContext';
import { useLibrary } from '../context/LibraryContext';
import { X, Trash2, Play, ListX, ChevronUp, ChevronDown, Save, Search } from 'lucide-react';
import { getTrackFallbackArtwork, handleArtworkError } from '../services/artworkUtils';

export default function QueueModal({ isOpen, onClose }) {
  const {
    currentTrack,
    queue,
    queueIndex,
    playTrack,
    removeFromQueue,
    clearQueue,
    reorderQueue,
    isPlaying
  } = usePlayer();
  const { createPlaylistWithTracks } = useLibrary();
  const [queueFilter, setQueueFilter] = useState('');

  if (!isOpen) return null;

  return (
    <div
      style={{
        position: 'fixed',
        inset: 0,
        backgroundColor: 'var(--bg-overlay)',
        backdropFilter: 'blur(10px)',
        WebkitBackdropFilter: 'blur(10px)',
        zIndex: 1000,
        display: 'flex',
        justifyContent: 'flex-end',
        padding: '12px',
        animation: 'fadeIn 0.2s ease'
      }}
      onClick={onClose}
    >
      <div
        className="echo-glass-strong animate-slide-up"
        onClick={(e) => e.stopPropagation()}
        style={{
          width: '100%',
          maxWidth: '430px',
          height: '100%',
          borderRadius: 'var(--radius-2xl)',
          display: 'flex',
          flexDirection: 'column',
          overflow: 'hidden'
        }}
      >
        {/* Echo Header */}
        <div
          style={{
            padding: '20px 22px 16px',
            borderBottom: '1px solid var(--border-subtle)',
            display: 'flex',
            alignItems: 'center',
            justifyContent: 'space-between',
            gap: '10px'
          }}
        >
          <div>
            <h3 style={{ fontFamily: 'var(--font-display)', fontSize: '1.25rem', fontWeight: 800, margin: 0 }}>
              Up Next
            </h3>
            <span style={{ fontSize: '0.76rem', color: 'var(--text-muted)', fontWeight: 600 }}>
              {queue.length} {queue.length === 1 ? 'track' : 'tracks'} in queue
            </span>
          </div>

          <div style={{ display: 'flex', alignItems: 'center', gap: '6px' }}>
            {queue.length > 1 && (
              <button
                type="button"
                onClick={() => createPlaylistWithTracks('Queue Mix', `Saved from Play Queue (${queue.length} tracks)`, queue)}
                className="echo-chip"
                style={{ padding: '7px 12px', fontSize: '0.76rem' }}
                title="Save queue as playlist"
              >
                <Save size={13} />
                <span>Save</span>
              </button>
            )}
            {queue.length > 0 && (
              <button
                type="button"
                onClick={clearQueue}
                className="echo-chip"
                style={{ padding: '7px 12px', fontSize: '0.76rem' }}
                title="Clear queue"
              >
                <ListX size={13} />
                <span>Clear</span>
              </button>
            )}

            <button
              type="button"
              onClick={onClose}
              className="echo-circle-btn"
              style={{ width: '34px', height: '34px' }}
              title="Close"
            >
              <X size={17} />
            </button>
          </div>
        </div>

        {/* Content */}
        <div style={{ flex: 1, overflowY: 'auto', padding: '18px 20px', display: 'flex', flexDirection: 'column', gap: '18px' }}>
          {/* Now Playing Pill Card */}
          {currentTrack && (
            <div>
              <span className="echo-page-eyebrow" style={{ display: 'block', marginBottom: '8px' }}>
                Now Playing
              </span>

              <div
                className="echo-settings-group"
                style={{
                  display: 'flex',
                  alignItems: 'center',
                  gap: '12px',
                  padding: '12px 14px',
                  borderColor: 'var(--echo-accent-border)'
                }}
              >
                <img
                  src={currentTrack.thumbnail || getTrackFallbackArtwork(currentTrack.title, currentTrack.artist)}
                  alt={currentTrack.title}
                  onError={(e) => handleArtworkError(e, getTrackFallbackArtwork(currentTrack.title, currentTrack.artist))}
                  style={{
                    width: '46px',
                    height: '46px',
                    borderRadius: 'var(--radius-sm)',
                    objectFit: 'cover',
                    flexShrink: 0
                  }}
                />

                <div style={{ flex: 1, overflow: 'hidden', minWidth: 0 }}>
                  <div
                    style={{
                      fontWeight: 700,
                      fontSize: '0.9rem',
                      color: 'var(--echo-accent)',
                      whiteSpace: 'nowrap',
                      overflow: 'hidden',
                      textOverflow: 'ellipsis'
                    }}
                  >
                    {currentTrack.title}
                  </div>
                  <div style={{ fontSize: '0.76rem', color: 'var(--text-secondary)', whiteSpace: 'nowrap', overflow: 'hidden', textOverflow: 'ellipsis' }}>
                    {currentTrack.artist}
                  </div>
                </div>

                <div className={`audio-visualizer ${isPlaying ? 'is-playing' : ''}`}>
                  <span style={{ backgroundColor: 'var(--echo-accent)' }} />
                  <span style={{ backgroundColor: 'var(--echo-accent)' }} />
                  <span style={{ backgroundColor: 'var(--echo-accent)' }} />
                </div>
              </div>
            </div>
          )}

          {/* Up Next Lineup */}
          <div>
            <div style={{ display: 'flex', alignItems: 'center', justifyContent: 'space-between', gap: '10px', marginBottom: '10px' }}>
              <span className="echo-page-eyebrow">Queued Tracks</span>

              {queue.length > 3 && (
                <div style={{ position: 'relative', flex: 1, maxWidth: '200px' }}>
                  <Search size={13} style={{ position: 'absolute', left: '11px', top: '50%', transform: 'translateY(-50%)', color: 'var(--text-muted)' }} />
                  <input
                    type="text"
                    value={queueFilter}
                    onChange={(e) => setQueueFilter(e.target.value)}
                    placeholder="Filter queue..."
                    style={{
                      width: '100%',
                      padding: '6px 12px 6px 30px',
                      borderRadius: 'var(--radius-full)',
                      backgroundColor: 'var(--bg-input)',
                      border: '1px solid var(--border-subtle)',
                      color: 'var(--text-primary)',
                      fontSize: '0.76rem'
                    }}
                  />
                </div>
              )}
            </div>

            {queue.length <= 1 ? (
              <div
                className="echo-settings-group"
                style={{
                  padding: '34px 16px',
                  textAlign: 'center',
                  color: 'var(--text-muted)',
                  fontSize: '0.84rem'
                }}
              >
                Queue is empty. Add songs from Search or Explore!
              </div>
            ) : (
              <div className="echo-settings-group" style={{ padding: '6px', display: 'flex', flexDirection: 'column', gap: '2px' }}>
                {queue.map((track, idx) => {
                  if (track.id === currentTrack?.id && idx === queueIndex) return null;
                  if (queueFilter.trim()) {
                    const q = queueFilter.trim().toLowerCase();
                    const matches = (track.title || '').toLowerCase().includes(q) || (track.artist || '').toLowerCase().includes(q);
                    if (!matches) return null;
                  }

                  return (
                    <div
                      key={`${track.id}-${idx}`}
                      style={{
                        display: 'flex',
                        alignItems: 'center',
                        gap: '10px',
                        padding: '8px 10px',
                        borderRadius: 'var(--radius-md)',
                        transition: 'background var(--transition-fast)'
                      }}
                    >
                      <button
                        type="button"
                        onClick={() => playTrack(track)}
                        className="echo-circle-btn"
                        style={{ width: '30px', height: '30px' }}
                        title="Play now"
                      >
                        <Play size={13} fill="currentColor" style={{ marginLeft: '1px' }} />
                      </button>

                      <img
                        src={track.thumbnail || getTrackFallbackArtwork(track.title, track.artist)}
                        alt={track.title}
                        onError={(e) => handleArtworkError(e, getTrackFallbackArtwork(track.title, track.artist))}
                        style={{
                          width: '38px',
                          height: '38px',
                          borderRadius: 'var(--radius-sm)',
                          objectFit: 'cover',
                          flexShrink: 0
                        }}
                      />

                      <div style={{ flex: 1, overflow: 'hidden', minWidth: 0 }}>
                        <div
                          style={{
                            fontWeight: 650,
                            fontSize: '0.84rem',
                            color: 'var(--text-primary)',
                            whiteSpace: 'nowrap',
                            overflow: 'hidden',
                            textOverflow: 'ellipsis'
                          }}
                        >
                          {track.title}
                        </div>
                        <div style={{ fontSize: '0.73rem', color: 'var(--text-muted)', whiteSpace: 'nowrap', overflow: 'hidden', textOverflow: 'ellipsis' }}>
                          {track.artist}
                        </div>
                      </div>

                      <div style={{ display: 'flex', alignItems: 'center', gap: '2px' }}>
                        <button
                          type="button"
                          onClick={() => idx > 0 && reorderQueue(idx, idx - 1)}
                          disabled={idx === 0}
                          style={{
                            color: idx === 0 ? 'var(--border-subtle)' : 'var(--text-muted)',
                            padding: '5px',
                            borderRadius: 'var(--radius-full)',
                            display: 'flex',
                            alignItems: 'center',
                            cursor: idx === 0 ? 'default' : 'pointer'
                          }}
                          title="Move up"
                        >
                          <ChevronUp size={15} />
                        </button>

                        <button
                          type="button"
                          onClick={() => idx < queue.length - 1 && reorderQueue(idx, idx + 1)}
                          disabled={idx === queue.length - 1}
                          style={{
                            color: idx === queue.length - 1 ? 'var(--border-subtle)' : 'var(--text-muted)',
                            padding: '5px',
                            borderRadius: 'var(--radius-full)',
                            display: 'flex',
                            alignItems: 'center',
                            cursor: idx === queue.length - 1 ? 'default' : 'pointer'
                          }}
                          title="Move down"
                        >
                          <ChevronDown size={15} />
                        </button>

                        <button
                          type="button"
                          onClick={() => removeFromQueue(idx)}
                          style={{
                            color: 'var(--text-muted)',
                            padding: '5px',
                            borderRadius: 'var(--radius-full)',
                            display: 'flex',
                            alignItems: 'center'
                          }}
                          title="Remove from queue"
                        >
                          <Trash2 size={14} />
                        </button>
                      </div>
                    </div>
                  );
                })}
              </div>
            )}
          </div>
        </div>
      </div>
    </div>
  );
}
