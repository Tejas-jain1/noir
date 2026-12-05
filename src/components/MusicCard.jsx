import React, { useState } from 'react';
import { useNavigate } from 'react-router-dom';
import { usePlayer } from '../context/PlayerContext';
import { useLibrary } from '../context/LibraryContext';
import {
  Play,
  Pause,
  Heart,
  MoreHorizontal,
  ListPlus,
  ListStart,
  FolderPlus,
  User,
  Disc,
  Dna,
  EyeOff
} from 'lucide-react';
import { getTrackFallbackArtwork, handleArtworkError } from '../services/artworkUtils';

export default function MusicCard({ track, onOpenAddToPlaylist, playQueue = null }) {
  const navigate = useNavigate();
  const { currentTrack, isPlaying, playTrack, togglePlay, playNext, addToQueue, openSongDna } = usePlayer();
  const { isLiked, toggleLike, excludeTrack } = useLibrary();

  const [showMenu, setShowMenu] = useState(false);
  const [isHovered, setIsHovered] = useState(false);

  const isCurrent = currentTrack?.id === track.id;
  const isThisPlaying = isCurrent && isPlaying;
  const liked = isLiked(track.id);

  const handleCardClick = () => {
    if (isCurrent) {
      togglePlay();
    } else {
      playTrack(track, Array.isArray(playQueue) ? playQueue : null);
    }
  };

  return (
    <div
      className="music-card"
      onMouseEnter={() => setIsHovered(true)}
      onMouseLeave={() => {
        setIsHovered(false);
        setShowMenu(false);
      }}
      onClick={handleCardClick}
      style={{
        background: isCurrent ? 'var(--bg-card-hover)' : 'var(--bg-card)',
        borderRadius: 'var(--radius-xl)',
        padding: '11px',
        border: '1px solid',
        borderColor: isCurrent ? 'var(--echo-accent-border)' : isHovered ? 'var(--border-medium)' : 'var(--border-subtle)',
        display: 'flex',
        flexDirection: 'column',
        position: 'relative',
        transition: 'transform var(--transition-fast), background var(--transition-fast), border-color var(--transition-fast), box-shadow var(--transition-fast)',
        transform: isHovered ? 'translateY(-3px)' : 'none',
        boxShadow: isHovered ? 'var(--shadow-md)' : 'none',
        cursor: 'pointer'
      }}
    >
      {/* Square Echo Artwork */}
      <div
        style={{
          width: '100%',
          aspectRatio: '1/1',
          borderRadius: 'var(--radius-md)',
          overflow: 'hidden',
          position: 'relative',
          backgroundColor: 'var(--bg-surface)'
        }}
      >
        <img
          src={track.thumbnail || getTrackFallbackArtwork(track.title, track.artist)}
          alt={track.title}
          loading="lazy"
          style={{
            width: '100%',
            height: '100%',
            objectFit: 'cover',
            transition: 'transform 0.45s cubic-bezier(0.16, 1, 0.3, 1)',
            transform: isHovered ? 'scale(1.05)' : 'scale(1)'
          }}
          onError={(e) => handleArtworkError(e, getTrackFallbackArtwork(track.title, track.artist))}
        />

        {/* Echo-style subtle top-left corner indicator / Visualizer */}
        {isCurrent ? (
          <div
            style={{
              position: 'absolute',
              top: '8px',
              left: '8px',
              backgroundColor: 'rgba(10, 10, 14, 0.72)',
              backdropFilter: 'blur(10px)',
              padding: '5px 8px',
              borderRadius: 'var(--radius-full)',
              display: 'flex',
              alignItems: 'center',
              gap: '5px',
              border: '1px solid rgba(255,255,255,0.16)'
            }}
          >
            <div className={`audio-visualizer ${isThisPlaying ? 'is-playing' : ''}`}>
              <span style={{ backgroundColor: 'var(--echo-accent)' }} />
              <span style={{ backgroundColor: 'var(--echo-accent)' }} />
              <span style={{ backgroundColor: 'var(--echo-accent)' }} />
            </div>
          </div>
        ) : (
          <div
            style={{
              position: 'absolute',
              top: '8px',
              left: '8px',
              width: '24px',
              height: '24px',
              borderRadius: '50%',
              backgroundColor: 'rgba(10, 10, 14, 0.45)',
              backdropFilter: 'blur(6px)',
              display: 'flex',
              alignItems: 'center',
              justifyContent: 'center',
              color: 'rgba(255, 255, 255, 0.9)',
              border: '1px solid rgba(255, 255, 255, 0.16)',
              opacity: 0.88
            }}
          >
            <Disc size={12} />
          </div>
        )}

        {/* Floating Play Pill on Hover / Playing */}
        <div
          style={{
            position: 'absolute',
            bottom: '10px',
            right: '10px',
            opacity: isHovered || isThisPlaying ? 1 : 0,
            transform: isHovered || isThisPlaying ? 'translateY(0) scale(1)' : 'translateY(8px) scale(0.92)',
            transition: 'all var(--transition-fast)'
          }}
        >
          <button
            type="button"
            onClick={(e) => {
              e.stopPropagation();
              handleCardClick();
            }}
            style={{
              width: '40px',
              height: '40px',
              borderRadius: '50%',
              backgroundColor: 'var(--accent-solid)',
              color: 'var(--accent-text)',
              display: 'flex',
              alignItems: 'center',
              justifyContent: 'center',
              boxShadow: 'var(--shadow-md)'
            }}
            title={isThisPlaying ? 'Pause' : 'Play'}
          >
            {isThisPlaying ? <Pause size={18} fill="currentColor" /> : <Play size={18} fill="currentColor" style={{ marginLeft: '2px' }} />}
          </button>
        </div>
      </div>

      {/* Info & Metadata */}
      <div style={{ marginTop: '10px', display: 'flex', flexDirection: 'column', gap: '3px', minWidth: 0 }}>
        <div style={{ display: 'flex', alignItems: 'center', justifyContent: 'space-between', gap: '6px', minWidth: 0 }}>
          <h4
            style={{
              fontSize: '0.89rem',
              fontWeight: 700,
              whiteSpace: 'nowrap',
              overflow: 'hidden',
              textOverflow: 'ellipsis',
              color: isCurrent ? 'var(--echo-accent)' : 'var(--text-primary)',
              flex: 1,
              minWidth: 0,
              margin: 0
            }}
            title={track.title}
          >
            {track.title}
          </h4>

          {/* Context Menu Trigger */}
          <div style={{ position: 'relative' }} onClick={(e) => e.stopPropagation()}>
            <button
              type="button"
              onClick={() => setShowMenu(!showMenu)}
              style={{
                color: 'var(--text-muted)',
                width: '26px',
                height: '26px',
                borderRadius: 'var(--radius-full)',
                display: 'flex',
                alignItems: 'center',
                justifyContent: 'center',
                backgroundColor: showMenu ? 'var(--bg-surface-hover)' : 'transparent'
              }}
              title="More options"
            >
              <MoreHorizontal size={15} />
            </button>

            {showMenu && (
              <div
                className="echo-glass-strong animate-fade-in"
                style={{
                  position: 'absolute',
                  top: 'calc(100% + 4px)',
                  right: 0,
                  borderRadius: 'var(--radius-lg)',
                  padding: '6px',
                  minWidth: '176px',
                  zIndex: 80,
                  display: 'flex',
                  flexDirection: 'column',
                  gap: '2px'
                }}
              >
                <button
                  className="popover-item"
                  onClick={() => {
                    playNext(track);
                    setShowMenu(false);
                  }}
                >
                  <ListStart size={15} />
                  <span>Play Next</span>
                </button>

                <button
                  className="popover-item"
                  onClick={() => {
                    addToQueue(track);
                    setShowMenu(false);
                  }}
                >
                  <ListPlus size={15} />
                  <span>Add to Queue</span>
                </button>

                <button
                  className="popover-item"
                  onClick={() => {
                    if (onOpenAddToPlaylist) onOpenAddToPlaylist(track);
                    setShowMenu(false);
                  }}
                >
                  <FolderPlus size={15} />
                  <span>Add to Playlist</span>
                </button>

                <button
                  className="popover-item"
                  onClick={() => {
                    toggleLike(track);
                    setShowMenu(false);
                  }}
                >
                  <Heart size={15} fill={liked ? 'currentColor' : 'none'} style={{ color: liked ? 'var(--echo-accent)' : 'currentColor' }} />
                  <span>{liked ? 'Remove Like' : 'Like Song'}</span>
                </button>

                <div className="popover-divider" />

                <button
                  className="popover-item"
                  onClick={() => {
                    navigate(`/artist/${encodeURIComponent(track.artist)}`);
                    setShowMenu(false);
                  }}
                >
                  <User size={15} />
                  <span>View Artist</span>
                </button>

                <button
                  className="popover-item"
                  onClick={() => {
                    const albumTarget = track.albumId || track.album || 'featured';
                    navigate(`/album/${encodeURIComponent(albumTarget)}`);
                    setShowMenu(false);
                  }}
                >
                  <Disc size={15} />
                  <span>View Album</span>
                </button>

                <button
                  className="popover-item"
                  onClick={() => {
                    openSongDna(track);
                    setShowMenu(false);
                  }}
                >
                  <Dna size={15} />
                  <span>Song DNA</span>
                </button>

                <button
                  className="popover-item"
                  style={{ color: 'var(--text-secondary)' }}
                  onClick={() => {
                    excludeTrack(track);
                    setShowMenu(false);
                  }}
                >
                  <EyeOff size={15} />
                  <span>Not Interested</span>
                </button>
              </div>
            )}
          </div>
        </div>

        <p
          onClick={(e) => {
            e.stopPropagation();
            navigate(`/artist/${encodeURIComponent(track.artist)}`);
          }}
          className="hover-underline"
          style={{
            fontSize: '0.78rem',
            color: 'var(--text-secondary)',
            whiteSpace: 'nowrap',
            overflow: 'hidden',
            textOverflow: 'ellipsis',
            margin: 0,
            cursor: 'pointer'
          }}
          title={track.artist}
        >
          {track.artist}
        </p>

        {track.durationFormatted && (
          <span style={{ fontSize: '0.7rem', color: 'var(--text-muted)', marginTop: '2px', fontVariantNumeric: 'tabular-nums' }}>
            {track.durationFormatted}
          </span>
        )}
      </div>
    </div>
  );
}
