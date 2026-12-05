import React from 'react';
import TrackRow from './TrackRow';
import { Music, Clock } from 'lucide-react';

export default function TrackList({
  tracks = [],
  playlistId = null,
  onRemoveFromPlaylist = null,
  onOpenAddToPlaylist = null,
  onTrackPlay = null,
  emptyMessage = 'No tracks found.'
}) {
  if (!tracks || tracks.length === 0) {
    return (
      <div
        className="echo-settings-group"
        style={{
          display: 'flex',
          flexDirection: 'column',
          alignItems: 'center',
          justifyContent: 'center',
          padding: '48px 20px',
          color: 'var(--text-muted)',
          gap: '12px',
          textAlign: 'center'
        }}
      >
        <div
          style={{
            width: '52px',
            height: '52px',
            borderRadius: 'var(--radius-full)',
            backgroundColor: 'var(--bg-surface)',
            border: '1px solid var(--border-subtle)',
            display: 'flex',
            alignItems: 'center',
            justifyContent: 'center'
          }}
        >
          <Music size={24} strokeWidth={1.6} />
        </div>
        <p style={{ fontSize: '0.92rem', fontWeight: 600, margin: 0 }}>{emptyMessage}</p>
      </div>
    );
  }

  return (
    <div
      className="echo-settings-group"
      style={{
        display: 'flex',
        flexDirection: 'column',
        gap: '3px',
        width: '100%',
        padding: '10px',
        overflow: 'visible'
      }}
    >
      <div className="track-table-header" style={{ marginBottom: '6px' }}>
        <div style={{ textAlign: 'center' }}>#</div>
        <div>Title</div>
        <div className="desktop-only">Album</div>
        <div style={{ textAlign: 'right', display: 'flex', alignItems: 'center', justifyContent: 'flex-end', gap: '4px' }}>
          <Clock size={13} />
        </div>
        <div />
      </div>

      {tracks.map((track, idx) => (
        <TrackRow
          key={`${track.id}-${idx}`}
          track={track}
          index={idx}
          playlistId={playlistId}
          onRemoveFromPlaylist={onRemoveFromPlaylist}
          onOpenAddToPlaylist={onOpenAddToPlaylist}
          onTrackPlay={onTrackPlay}
        />
      ))}
    </div>
  );
}
