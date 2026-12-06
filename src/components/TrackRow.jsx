import React, { useState } from 'react';
import { useNavigate } from 'react-router-dom';
import { usePlayer } from '../context/PlayerContext';
import { useLibrary } from '../context/LibraryContext';
import { Play, Pause, Heart, MoreHorizontal, Trash2, ListPlus, ListStart, FolderPlus, Dna, EyeOff, User, Disc } from 'lucide-react';
import { SpotifyMark } from './ImportSpotifyButton';
import { getTrackFallbackArtwork, handleArtworkError } from '../services/artworkUtils';

export default function TrackRow({
  track,
  index,
  playlistId = null,
  onRemoveFromPlaylist = null,
  onOpenAddToPlaylist = null,
  onTrackPlay = null
}) {
  const navigate = useNavigate();
  const { currentTrack, isPlaying, playTrack, togglePlay, playNext, addToQueue, openSongDna } = usePlayer();
  const { isLiked, toggleLike, excludeTrack } = useLibrary();

  const [isHovered, setIsHovered] = useState(false);
  const [showMenu, setShowMenu] = useState(false);

  const isCurrent = currentTrack?.id === track.id;
  const isThisPlaying = isCurrent && isPlaying;
  const isPlayable = track.isPlayable !== false && !['unmatched', 'unavailable'].includes(track.matchStatus);
  const liked = isLiked(track.id);

  const startTrack = (selectedTrack) => {
    if (!isPlayable) return;
    if (onTrackPlay) onTrackPlay(selectedTrack);
    else playTrack(selectedTrack);
  };

  const handlePlayToggle = (e) => {
    e.stopPropagation();
    if (!isPlayable) return;
    if (isCurrent) {
      togglePlay();
    } else {
      startTrack(track);
    }
  };

  return (
    <div
      className="track-row-grid"
      aria-disabled={!isPlayable}
      onMouseEnter={() => setIsHovered(true)}
      onMouseLeave={() => {
        setIsHovered(false);
        setShowMenu(false);
      }}
      onClick={() => {
        if (!isPlayable) return;
        if (!isCurrent) startTrack(track);
        else togglePlay();
      }}
      style={{
        backgroundColor: isCurrent ? 'var(--glass-pill-active)' : isHovered ? 'var(--bg-surface)' : 'transparent',
        border: '1px solid',
        borderColor: isCurrent ? 'var(--echo-accent-border)' : 'transparent',
        borderRadius: 'var(--radius-md)',
        cursor: isPlayable ? 'pointer' : 'default',
        opacity: isPlayable ? 1 : 0.72
      }}
    >
      {/* 1. Index / Play / Active Visualizer */}
      <div style={{ display: 'flex', alignItems: 'center', justifyContent: 'center' }}>
        {isHovered && isPlayable ? (
          <button
            type="button"
            onClick={handlePlayToggle}
            style={{
              color: 'var(--text-primary)',
              display: 'flex',
              alignItems: 'center',
              justifyContent: 'center'
            }}
          >
            {isThisPlaying ? <Pause size={15} fill="currentColor" /> : <Play size={15} fill="currentColor" />}
          </button>
        ) : isCurrent ? (
          <div className={`audio-visualizer ${isThisPlaying ? 'is-playing' : ''}`}>
            <span style={{ backgroundColor: 'var(--echo-accent)' }} />
            <span style={{ backgroundColor: 'var(--echo-accent)' }} />
            <span style={{ backgroundColor: 'var(--echo-accent)' }} />
          </div>
        ) : (
          <span style={{ color: 'var(--text-muted)', fontSize: '0.78rem', fontWeight: 600, fontVariantNumeric: 'tabular-nums' }}>
            {index + 1}
          </span>
        )}
      </div>

      {/* 2. Title & Artist & Rounded Thumbnail */}
      <div style={{ display: 'flex', alignItems: 'center', gap: '12px', overflow: 'hidden', minWidth: 0 }}>
        <img
          src={track.thumbnail || getTrackFallbackArtwork(track.title, track.artist)}
          alt={track.title}
          style={{
            width: '42px',
            height: '42px',
            borderRadius: 'var(--radius-sm)',
            objectFit: 'cover',
            flexShrink: 0,
            backgroundColor: 'var(--bg-surface)',
            border: '1px solid var(--border-subtle)'
          }}
          onError={(e) => handleArtworkError(e, getTrackFallbackArtwork(track.title, track.artist))}
        />

        <div style={{ overflow: 'hidden', minWidth: 0 }}>
          <div
            style={{
              fontWeight: 650,
              color: isCurrent ? 'var(--echo-accent)' : 'var(--text-primary)',
              whiteSpace: 'nowrap',
              overflow: 'hidden',
              textOverflow: 'ellipsis',
              fontSize: '0.88rem'
            }}
            title={track.title}
          >
            {track.title}
          </div>

          {track.source === 'spotify_import' && track.spotifyUrl && (
            <a
              className="spotify-attribution-link"
              href={track.spotifyUrl}
              target="_blank"
              rel="noreferrer"
              onClick={event => event.stopPropagation()}
              aria-label={`View ${track.title} on Spotify`}
            >
              <SpotifyMark size={13} />
              <span>View on Spotify</span>
            </a>
          )}

          <div
            onClick={(e) => {
              if (!track.artist) return;
              e.stopPropagation();
              navigate(`/artist/${encodeURIComponent(track.artist.split(',')[0].trim())}`);
            }}
            className={track.artist ? 'hover-underline' : ''}
            style={{
              fontSize: '0.75rem',
              color: 'var(--text-secondary)',
              whiteSpace: 'nowrap',
              overflow: 'hidden',
              textOverflow: 'ellipsis',
              cursor: track.artist ? 'pointer' : 'inherit',
              width: 'fit-content',
              maxWidth: '100%'
            }}
            title={track.artist}
          >
            {track.artist}
          </div>

          {!isPlayable && (
            <span className={`spotify-import-track-status ${track.matchStatus === 'unavailable' ? 'unavailable' : 'unmatched'}`}>
              {track.matchStatus === 'unavailable' ? 'Unavailable on Spotify' : 'Not found in NOIR catalog'}
            </span>
          )}
        </div>
      </div>

      {/* 3. Album / Genre (Desktop only) */}
      <div
        className={`desktop-only ${(track.albumId || track.album) ? 'hover-underline' : ''}`}
        onClick={(e) => {
          const albumTarget = track.albumId || track.album;
          if (!albumTarget) return;
          e.stopPropagation();
          navigate(`/album/${encodeURIComponent(albumTarget)}`);
        }}
        style={{
          color: 'var(--text-secondary)',
          fontSize: '0.8rem',
          whiteSpace: 'nowrap',
          overflow: 'hidden',
          textOverflow: 'ellipsis',
          cursor: (track.albumId || track.album) ? 'pointer' : 'inherit'
        }}
      >
        {track.album || track.genre || 'Single'}
      </div>

      {/* 4. Like Button & Duration */}
      <div style={{ display: 'flex', alignItems: 'center', justifyContent: 'flex-end', gap: '8px' }}>
        <button
          type="button"
          onClick={(e) => {
            e.stopPropagation();
            toggleLike(track);
          }}
          style={{
            color: liked ? 'var(--echo-accent)' : 'var(--text-muted)',
            opacity: liked || isHovered ? 1 : 0.65,
            display: 'flex',
            alignItems: 'center',
            padding: '5px',
            borderRadius: 'var(--radius-full)'
          }}
          title={liked ? 'Unlike' : 'Like'}
        >
          <Heart size={15} fill={liked ? 'currentColor' : 'none'} />
        </button>

        <span className="track-duration-text" style={{ color: 'var(--text-muted)', fontSize: '0.75rem', fontVariantNumeric: 'tabular-nums' }}>
          {track.durationFormatted || '3:30'}
        </span>
      </div>

      {/* 5. Options Menu */}
      <div style={{ position: 'relative', display: 'flex', justifyContent: 'center' }} onClick={(e) => e.stopPropagation()}>
        <button
          type="button"
          onClick={() => setShowMenu(!showMenu)}
          style={{
            color: 'var(--text-muted)',
            width: '28px',
            height: '28px',
            borderRadius: 'var(--radius-full)',
            display: 'flex',
            alignItems: 'center',
            justifyContent: 'center',
            backgroundColor: showMenu ? 'var(--bg-surface-hover)' : 'transparent',
            opacity: isHovered || showMenu ? 1 : 0.72
          }}
          title="More options"
        >
          <MoreHorizontal size={16} />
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
              minWidth: '180px',
              zIndex: 80,
              display: 'flex',
              flexDirection: 'column',
              gap: '2px'
            }}
          >
            {isPlayable && (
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
            )}

            {isPlayable && (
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
            )}

            {isPlayable && onOpenAddToPlaylist && (
              <button
                className="popover-item"
                onClick={() => {
                  onOpenAddToPlaylist(track);
                  setShowMenu(false);
                }}
              >
                <FolderPlus size={15} />
                <span>Add to Playlist</span>
              </button>
            )}

            <button
              className="popover-item"
              onClick={() => {
                if (track.artist) {
                  navigate(`/artist/${encodeURIComponent(track.artist.split(',')[0].trim())}`);
                }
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

            {playlistId && onRemoveFromPlaylist && (
              <>
                <div className="popover-divider" />
                <button
                  className="popover-item"
                  style={{ color: '#f87171' }}
                  onClick={() => {
                    onRemoveFromPlaylist(playlistId, track.id);
                    setShowMenu(false);
                  }}
                >
                  <Trash2 size={15} />
                  <span>Remove from Playlist</span>
                </button>
              </>
            )}
          </div>
        )}
      </div>
    </div>
  );
}
