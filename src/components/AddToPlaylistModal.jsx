import React from 'react';
import { useLibrary } from '../context/LibraryContext';
import { X, FolderPlus, Plus, Music2, Check } from 'lucide-react';
import { getTrackFallbackArtwork, handleArtworkError } from '../services/artworkUtils';

export default function AddToPlaylistModal({ track, isOpen, onClose, onOpenCreatePlaylist }) {
  const { playlists, addTrackToPlaylist } = useLibrary();

  if (!isOpen || !track) return null;

  return (
    <div
      className="settings-modal-overlay"
      style={{ zIndex: 3500 }}
      onClick={onClose}
    >
      <div
        className="settings-modal-card animate-slide-up"
        onClick={(e) => e.stopPropagation()}
        style={{ maxWidth: '440px' }}
      >
        <div className="settings-modal-header">
          <div style={{ display: 'flex', alignItems: 'center', gap: '10px' }}>
            <FolderPlus size={20} style={{ color: 'var(--echo-accent)' }} />
            <h3 style={{ fontFamily: 'var(--font-display)', fontSize: '1.2rem', fontWeight: 800, margin: 0 }}>
              Add to Playlist
            </h3>
          </div>
          <button
            type="button"
            onClick={onClose}
            className="echo-circle-btn"
            style={{ width: '34px', height: '34px' }}
          >
            <X size={18} />
          </button>
        </div>

        {/* Selected Track Preview Pill */}
        <div
          style={{
            padding: '12px 20px',
            backgroundColor: 'var(--bg-surface)',
            borderBottom: '1px solid var(--border-subtle)',
            display: 'flex',
            alignItems: 'center',
            gap: '12px'
          }}
        >
          <img
            src={track.thumbnail || getTrackFallbackArtwork(track.title, track.artist)}
            alt={track.title}
            onError={(e) => handleArtworkError(e, getTrackFallbackArtwork(track.title, track.artist))}
            style={{ width: '42px', height: '42px', borderRadius: 'var(--radius-sm)', objectFit: 'cover', flexShrink: 0 }}
          />
          <div style={{ overflow: 'hidden', minWidth: 0 }}>
            <div style={{ fontWeight: 700, fontSize: '0.88rem', whiteSpace: 'nowrap', overflow: 'hidden', textOverflow: 'ellipsis' }}>
              {track.title}
            </div>
            <div style={{ fontSize: '0.74rem', color: 'var(--text-secondary)', whiteSpace: 'nowrap', overflow: 'hidden', textOverflow: 'ellipsis' }}>
              {track.artist}
            </div>
          </div>
        </div>

        {/* Playlists List */}
        <div style={{ maxHeight: '300px', overflowY: 'auto', padding: '16px 20px', display: 'flex', flexDirection: 'column', gap: '10px' }}>
          <button
            type="button"
            onClick={() => {
              onClose();
              if (onOpenCreatePlaylist) onOpenCreatePlaylist();
            }}
            style={{
              display: 'flex',
              alignItems: 'center',
              justifyContent: 'center',
              gap: '8px',
              padding: '12px',
              borderRadius: 'var(--radius-full)',
              backgroundColor: 'var(--accent-solid)',
              color: 'var(--accent-text)',
              fontSize: '0.85rem',
              fontWeight: 700
            }}
          >
            <Plus size={16} />
            <span>Create New Playlist</span>
          </button>

          {playlists.length > 0 && (
            <div className="echo-settings-group">
              {playlists.map((pl) => {
                const hasTrack = (pl.tracks || []).some(t => t.id === track.id);

                return (
                  <button
                    key={pl.id}
                    type="button"
                    onClick={() => {
                      addTrackToPlaylist(pl.id, track);
                      onClose();
                    }}
                    className="echo-settings-row"
                  >
                    <div style={{ display: 'flex', alignItems: 'center', gap: '10px', overflow: 'hidden' }}>
                      <Music2 size={16} style={{ color: 'var(--echo-accent)', flexShrink: 0 }} />
                      <span style={{ fontWeight: 650, fontSize: '0.88rem', whiteSpace: 'nowrap', overflow: 'hidden', textOverflow: 'ellipsis' }}>
                        {pl.name}
                      </span>
                    </div>

                    {hasTrack ? (
                      <span style={{ display: 'inline-flex', alignItems: 'center', gap: '4px', fontSize: '0.74rem', fontWeight: 700, color: 'var(--echo-accent)' }}>
                        <Check size={14} /> Added
                      </span>
                    ) : (
                      <span style={{ fontSize: '0.75rem', color: 'var(--text-muted)' }}>
                        {(pl.tracks || []).length} songs
                      </span>
                    )}
                  </button>
                );
              })}
            </div>
          )}
        </div>
      </div>
    </div>
  );
}
