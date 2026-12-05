import React, { useState, useEffect, useRef } from 'react';
import { usePlayer } from '../context/PlayerContext';
import { useLibrary } from '../context/LibraryContext';
import { formatTime } from '../services/youtubeApi';
import AmbientMode from './AmbientMode';
import { getTrackFallbackArtwork, handleArtworkError } from '../services/artworkUtils';
import {
  Play,
  Pause,
  SkipBack,
  SkipForward,
  Shuffle,
  Repeat,
  Repeat1,
  Volume2,
  VolumeX,
  Volume1,
  Heart,
  ListMusic,
  ListPlus,
  PlusCircle,
  Sparkles,
  Radio,
  Music2,
  MoreHorizontal,
  Loader2,
  Dna,
  SlidersHorizontal,
  EyeOff
} from 'lucide-react';

export default function MusicPlayer({ onOpenQueue, onOpenAddToPlaylist }) {
  const {
    currentTrack,
    isPlaying,
    isBuffering,
    currentTime,
    duration,
    volume,
    isMuted,
    shuffle,
    repeatMode,
    queue,
    isRadio,
    radioStation,
    togglePlay,
    seekTo,
    nextTrack,
    prevTrack,
    setVolumeLevel,
    toggleMute,
    toggleShuffle,
    cycleRepeat,
    autoplayEnabled,
    toggleAutoplay,
    addToQueue,
    openSongDna,
    openAudioEffects,
    eqSettings,
    sleepTimerMode,
    playbackRate,
    setIsMobilePlayerOpen
  } = usePlayer();

  const { isLiked, toggleLike, excludeTrack } = useLibrary();

  const [isScrubbing, setIsScrubbing] = useState(false);
  const [scrubValue, setScrubValue] = useState(0);
  const [isMenuOpen, setIsMenuOpen] = useState(false);
  const [isAmbientOpen, setIsAmbientOpen] = useState(false);

  const menuRef = useRef(null);
  const menuButtonRef = useRef(null);
  const mobileMenuButtonRef = useRef(null);

  // Sync scrubValue with currentTime when not user-scrubbing
  useEffect(() => {
    if (!isScrubbing) {
      setScrubValue(currentTime);
    }
  }, [currentTime, isScrubbing]);

  // Click outside / escape to close floating 3-dots popover menu
  useEffect(() => {
    if (!isMenuOpen) return;
    const handleClickOutside = (e) => {
      const isInsideMenu = menuRef.current && menuRef.current.contains(e.target);
      const isDesktopButton = menuButtonRef.current && menuButtonRef.current.contains(e.target);
      const isMobileButton = mobileMenuButtonRef.current && mobileMenuButtonRef.current.contains(e.target);

      if (!isInsideMenu && !isDesktopButton && !isMobileButton) {
        setIsMenuOpen(false);
      }
    };

    const handleKeyDown = (e) => {
      if (e.key === 'Escape') {
        setIsMenuOpen(false);
      }
    };

    document.addEventListener('pointerdown', handleClickOutside);
    document.addEventListener('keydown', handleKeyDown);
    return () => {
      document.removeEventListener('pointerdown', handleClickOutside);
      document.removeEventListener('keydown', handleKeyDown);
    };
  }, [isMenuOpen]);

  if (!currentTrack) return null;

  const liked = isLiked(currentTrack.id);
  const progressPercent = duration > 0 ? (scrubValue / duration) * 100 : 0;

  const handleSeekChange = (e) => {
    const val = parseFloat(e.target.value);
    setScrubValue(val);
    seekTo(val);
  };

  const handleSeekCommit = (e) => {
    const newTime = parseFloat(e.target.value);
    seekTo(newTime);
    setIsScrubbing(false);
  };

  return (
    <>
      <footer
        className="music-player-grid floating-player-dock"
        style={{
          position: 'relative',
          zIndex: 30,
          userSelect: 'none'
        }}
      >
        {/* ========================================================
            1. Track Info (Left on Desktop & Left on Mobile)
            ======================================================== */}
        <div
          style={{
            display: 'flex',
            alignItems: 'center',
            gap: '12px',
            minWidth: 0,
            overflow: 'hidden',
            flex: 1,
            cursor: 'pointer'
          }}
          onClick={() => setIsMobilePlayerOpen(true)}
        >
          {/* Artwork with Echo circular progress ring on mobile / rounded cover on desktop */}
          <div
            className="mini-player-art"
            style={{
              position: 'relative',
              width: '48px',
              height: '48px',
              borderRadius: '14px',
              flexShrink: 0,
              display: 'flex',
              alignItems: 'center',
              justifyContent: 'center'
            }}
            title="Click to expand player"
          >
            {/* Mobile Echo circular progress ring */}
            <svg
              className="mobile-only"
              width="48"
              height="48"
              viewBox="0 0 48 48"
              style={{ position: 'absolute', inset: 0, transform: 'rotate(-90deg)', pointerEvents: 'none' }}
            >
              <circle
                cx="24"
                cy="24"
                r="21.5"
                fill="none"
                stroke="var(--border-medium)"
                strokeWidth="2.5"
              />
              <circle
                cx="24"
                cy="24"
                r="21.5"
                fill="none"
                stroke="var(--echo-accent)"
                strokeWidth="2.5"
                strokeLinecap="round"
                strokeDasharray={`${2 * Math.PI * 21.5}`}
                strokeDashoffset={`${2 * Math.PI * 21.5 * (1 - Math.min(1, Math.max(0, progressPercent / 100)))}`}
                style={{ transition: 'stroke-dashoffset 0.25s linear' }}
              />
            </svg>

            <div
              style={{
                width: '42px',
                height: '42px',
                borderRadius: 'var(--radius-md)',
                overflow: 'hidden',
                backgroundColor: 'var(--bg-surface)',
                boxShadow: 'var(--shadow-sm)',
                position: 'relative'
              }}
            >
              <img
                src={currentTrack.thumbnail || getTrackFallbackArtwork(currentTrack.title, currentTrack.artist)}
                alt={currentTrack.title}
                style={{ width: '100%', height: '100%', objectFit: 'cover' }}
                onError={(e) => handleArtworkError(e, getTrackFallbackArtwork(currentTrack.title, currentTrack.artist))}
              />

              {isBuffering && (
                <div
                  style={{
                    position: 'absolute',
                    inset: 0,
                    backgroundColor: 'rgba(0, 0, 0, 0.55)',
                    display: 'flex',
                    alignItems: 'center',
                    justifyContent: 'center',
                    color: '#ffffff'
                  }}
                >
                  <Loader2 size={15} className="brand-logo-spin" />
                </div>
              )}
            </div>
          </div>

          <div style={{ minWidth: 0, overflow: 'hidden', flex: 1 }}>
            <div
              style={{
                fontWeight: 700,
                fontSize: '0.88rem',
                color: 'var(--text-primary)',
                whiteSpace: 'nowrap',
                overflow: 'hidden',
                textOverflow: 'ellipsis',
                letterSpacing: '-0.015em',
                display: 'flex',
                alignItems: 'center',
                gap: '6px'
              }}
              title={currentTrack.title}
            >
              <span style={{ overflow: 'hidden', textOverflow: 'ellipsis' }}>{currentTrack.title}</span>
              {isRadio && (
                <span
                  style={{
                    fontSize: '0.62rem',
                    fontWeight: 700,
                    textTransform: 'uppercase',
                    padding: '1px 6px',
                    borderRadius: '9999px',
                    backgroundColor: 'var(--echo-accent-soft)',
                    color: 'var(--echo-accent)',
                    border: '1px solid var(--echo-accent-border)',
                    flexShrink: 0
                  }}
                >
                  Radio
                </span>
              )}
            </div>
            <div
              style={{
                fontSize: '0.74rem',
                color: 'var(--text-secondary)',
                whiteSpace: 'nowrap',
                overflow: 'hidden',
                textOverflow: 'ellipsis',
                marginTop: '1px'
              }}
              title={currentTrack.artist}
            >
              {currentTrack.artist}
            </div>
          </div>

          {/* Desktop Like Heart Button */}
          <button
            className="desktop-only"
            onClick={(e) => {
              e.stopPropagation();
              toggleLike(currentTrack);
            }}
            style={{
              color: liked ? 'var(--echo-accent)' : 'var(--text-muted)',
              padding: '6px',
              borderRadius: '50%',
              display: 'flex',
              alignItems: 'center',
              justifyContent: 'center',
              flexShrink: 0,
              cursor: 'pointer',
              transition: 'transform var(--transition-fast), color var(--transition-fast)'
            }}
            title={liked ? 'Remove from Liked Songs' : 'Save to Liked Songs'}
          >
            <Heart size={18} fill={liked ? 'currentColor' : 'none'} />
          </button>
        </div>

        {/* ========================================================
            Mobile Mini-Player Action Controls (Right on Mobile only)
            ======================================================== */}
        <div
          className="mobile-only mini-player-actions"
          style={{
            display: 'flex',
            alignItems: 'center',
            gap: '6px',
            flexShrink: 0
          }}
          onClick={(e) => e.stopPropagation()}
        >
          {/* Like Button */}
          <button
            onClick={() => toggleLike(currentTrack)}
            style={{
              color: liked ? 'var(--accent-solid)' : 'var(--text-muted)',
              padding: '8px',
              display: 'flex',
              alignItems: 'center',
              justifyContent: 'center'
            }}
            title={liked ? 'Unlike' : 'Like'}
          >
            <Heart size={18} fill={liked ? 'currentColor' : 'none'} />
          </button>

          {/* Play / Pause Echo Squircle Button */}
          <button
            onClick={togglePlay}
            style={{
              width: '38px',
              height: '38px',
              borderRadius: '13px',
              backgroundColor: 'var(--accent-solid)',
              color: 'var(--accent-text)',
              display: 'flex',
              alignItems: 'center',
              justifyContent: 'center',
              boxShadow: 'var(--shadow-sm)'
            }}
            title={isPlaying ? 'Pause' : 'Play'}
          >
            {isPlaying ? (
              <Pause size={18} fill="currentColor" />
            ) : (
              <Play size={18} fill="currentColor" style={{ marginLeft: '2px' }} />
            )}
          </button>

          {/* Next Track Button */}
          <button
            onClick={nextTrack}
            style={{
              color: 'var(--text-primary)',
              padding: '8px',
              display: 'flex',
              alignItems: 'center'
            }}
            title="Next Track"
          >
            <SkipForward size={18} />
          </button>

          <button
            onClick={toggleAutoplay}
            aria-label={`Autoplay ${autoplayEnabled ? 'on' : 'off'}`}
            aria-pressed={autoplayEnabled}
            style={{
              color: autoplayEnabled ? 'var(--accent-solid)' : 'var(--text-muted)',
              padding: '6px',
              display: 'flex',
              alignItems: 'center'
            }}
            title={`Autoplay ${autoplayEnabled ? 'on' : 'off'}`}
          >
            <Sparkles size={17} />
          </button>

          {/* Mobile 3-Dots More Options Button */}
          <button
            ref={mobileMenuButtonRef}
            onClick={() => setIsMenuOpen((prev) => !prev)}
            className="player-more-btn-mobile"
            style={{
              color: isMenuOpen ? 'var(--text-primary)' : 'var(--text-secondary)',
              padding: '8px',
              display: 'flex',
              alignItems: 'center',
              background: 'transparent',
              border: 'none',
              cursor: 'pointer'
            }}
            title="More Options"
            aria-label="More Options"
            aria-expanded={isMenuOpen}
          >
            <MoreHorizontal size={18} />
          </button>
        </div>

        {/* ========================================================
            2. Controls & Seek Bar (Center on Desktop)
            ======================================================== */}
        <div
          className="desktop-only"
          style={{
            display: 'flex',
            flexDirection: 'column',
            alignItems: 'center',
            gap: '6px',
            maxWidth: '560px',
            margin: '0 auto',
            width: '100%'
          }}
        >
          {/* Playback Controls Row: SkipBack, Play/Pause, SkipForward */}
          <div style={{ display: 'flex', alignItems: 'center', gap: '16px' }}>
            {/* Previous Track */}
            <button
              onClick={prevTrack}
              style={{
                color: 'var(--text-secondary)',
                padding: '6px',
                borderRadius: '50%',
                display: 'flex',
                alignItems: 'center',
                justifyContent: 'center',
                cursor: 'pointer',
                transition: 'color var(--transition-fast)'
              }}
              title="Previous"
            >
              <SkipBack size={19} />
            </button>

            {/* Play / Pause Button */}
            <button
              onClick={togglePlay}
              style={{
                width: '40px',
                height: '40px',
                borderRadius: '14px',
                backgroundColor: 'var(--accent-solid)',
                color: 'var(--accent-text)',
                display: 'flex',
                alignItems: 'center',
                justifyContent: 'center',
                boxShadow: 'var(--shadow-sm)',
                cursor: 'pointer',
                transition: 'transform var(--transition-fast)'
              }}
              title={isPlaying ? 'Pause' : 'Play'}
            >
              {isPlaying ? (
                <Pause size={19} fill="currentColor" />
              ) : (
                <Play size={19} fill="currentColor" style={{ marginLeft: '2px' }} />
              )}
            </button>

            {/* Next Track */}
            <button
              onClick={nextTrack}
              style={{
                color: 'var(--text-secondary)',
                padding: '6px',
                borderRadius: '50%',
                display: 'flex',
                alignItems: 'center',
                justifyContent: 'center',
                cursor: 'pointer',
                transition: 'color var(--transition-fast)'
              }}
              title="Next"
            >
              <SkipForward size={19} />
            </button>

            <button
              onClick={toggleAutoplay}
              aria-label={`Autoplay ${autoplayEnabled ? 'on' : 'off'}`}
              aria-pressed={autoplayEnabled}
              style={{
                color: autoplayEnabled ? 'var(--accent-solid)' : 'var(--text-muted)',
                padding: '6px',
                borderRadius: '50%',
                display: 'flex',
                alignItems: 'center',
                justifyContent: 'center',
                cursor: 'pointer'
              }}
              title={`Autoplay ${autoplayEnabled ? 'on' : 'off'}`}
            >
              <Sparkles size={18} />
            </button>
          </div>

          {/* Seek Bar & Timestamps */}
          <div style={{ display: 'flex', alignItems: 'center', gap: '10px', width: '100%' }}>
            <span
              style={{
                fontSize: '0.725rem',
                color: 'var(--text-muted)',
                width: '36px',
                textAlign: 'right',
                fontVariantNumeric: 'tabular-nums'
              }}
            >
              {formatTime(scrubValue)}
            </span>

            {/* Range Slider Scrubber */}
            <div style={{ flex: 1, position: 'relative', display: 'flex', alignItems: 'center' }}>
              <input
                type="range"
                min={0}
                max={duration || 100}
                step={0.5}
                value={scrubValue}
                onChange={handleSeekChange}
                onMouseUp={handleSeekCommit}
                onTouchEnd={handleSeekCommit}
                className="player-seek-slider"
                style={{
                  width: '100%',
                  background: `linear-gradient(to right, var(--accent-solid) 0%, var(--accent-solid) ${progressPercent}%, var(--border-medium) ${progressPercent}%, var(--border-medium) 100%)`
                }}
              />
            </div>

            <span
              style={{
                fontSize: '0.725rem',
                color: 'var(--text-muted)',
                width: '36px',
                textAlign: 'left',
                fontVariantNumeric: 'tabular-nums'
              }}
            >
              {formatTime(duration)}
            </span>
          </div>
        </div>

        {/* ========================================================
            3. Right Actions: Volume, [Lyrics] Pill, [···] Popover Menu
            ======================================================== */}
        <div
          className="desktop-only"
          style={{
            display: 'flex',
            alignItems: 'center',
            justifyContent: 'flex-end',
            gap: '12px',
            position: 'relative'
          }}
        >
          {/* Equalizer Visualizer Indicator */}
          <div
            className={`audio-visualizer ${isPlaying ? 'is-playing' : ''}`}
            style={{ marginRight: '4px' }}
            title="Audio visualizer"
          >
            <span />
            <span />
            <span />
          </div>

          {/* Volume Control */}
          <div style={{ display: 'flex', alignItems: 'center', gap: '8px' }}>
            <button
              onClick={toggleMute}
              style={{
                color: 'var(--text-secondary)',
                padding: '4px',
                display: 'flex',
                alignItems: 'center',
                cursor: 'pointer'
              }}
              title={isMuted ? 'Unmute' : 'Mute'}
            >
              {isMuted || volume === 0 ? (
                <VolumeX size={18} />
              ) : volume < 50 ? (
                <Volume1 size={18} />
              ) : (
                <Volume2 size={18} />
              )}
            </button>

            <input
              type="range"
              min={0}
              max={100}
              value={isMuted ? 0 : volume}
              onChange={(e) => setVolumeLevel(e.target.value)}
              className="player-volume-slider"
              style={{
                width: '80px',
                background: `linear-gradient(to right, var(--accent-solid) 0%, var(--accent-solid) ${isMuted ? 0 : volume}%, var(--border-medium) ${isMuted ? 0 : volume}%, var(--border-medium) 100%)`
              }}
              title={`Volume: ${isMuted ? 0 : volume}%`}
            />
          </div>

          {/* [···] 3-Dots More Options Button */}
          <button
            ref={menuButtonRef}
            onClick={() => setIsMenuOpen((prev) => !prev)}
            className="player-more-btn"
            style={{
              width: '36px',
              height: '36px',
              borderRadius: '50%',
              display: 'flex',
              alignItems: 'center',
              justifyContent: 'center',
              backgroundColor: isMenuOpen ? 'var(--bg-surface)' : 'transparent',
              border: '1px solid',
              borderColor: isMenuOpen ? 'var(--border-medium)' : 'transparent',
              color: isMenuOpen ? 'var(--text-primary)' : 'var(--text-secondary)',
              cursor: 'pointer',
              transition: 'all 0.2s cubic-bezier(0.16, 1, 0.3, 1)'
            }}
            title="More Options"
            aria-label="More Options"
          >
            <MoreHorizontal size={20} />
          </button>
        </div>

        {/* ========================================================
            Floating Popover Context Menu ([···] Menu)
            ======================================================== */}
        {isMenuOpen && (
          <div
            ref={menuRef}
            className="player-context-popover echo-glass-strong"
            style={{
              position: 'absolute',
              bottom: 'calc(100% + 10px)',
              right: '16px',
              width: '236px',
              maxWidth: 'calc(100vw - 32px)',
              borderRadius: '20px',
              padding: '7px',
              zIndex: 1000,
              animation: 'menuSlideUp 0.18s cubic-bezier(0.16, 1, 0.3, 1)',
              display: 'flex',
              flexDirection: 'column',
              gap: '2px'
            }}
          >
            {/* 1. Now Playing View */}
            <button
              onClick={() => {
                setIsMobilePlayerOpen(true);
                setIsMenuOpen(false);
              }}
              className="popover-item"
            >
              <Music2 size={16} style={{ color: 'var(--accent-solid)' }} />
              <span>Now Playing View</span>
            </button>

            {/* 2. Ambient Mode */}
            <button
              onClick={() => {
                setIsAmbientOpen(true);
                setIsMenuOpen(false);
              }}
              className="popover-item"
            >
              <Sparkles size={16} style={{ color: 'var(--accent-solid)' }} />
              <span>Ambient Mode</span>
            </button>

            {/* 2b. Song DNA */}
            <button
              onClick={() => {
                openSongDna(currentTrack);
                setIsMenuOpen(false);
              }}
              className="popover-item"
            >
              <Dna size={16} style={{ color: 'var(--accent-solid)' }} />
              <span>Song DNA</span>
            </button>

            {/* 2c. Audio, EQ & Sleep Timer */}
            <button
              onClick={() => {
                openAudioEffects();
                setIsMenuOpen(false);
              }}
              className="popover-item"
              style={{ justifyContent: 'space-between' }}
            >
              <div style={{ display: 'flex', alignItems: 'center', gap: '10px' }}>
                <SlidersHorizontal size={16} />
                <span>Audio & Sleep Timer</span>
              </div>
              {(eqSettings?.enabled || sleepTimerMode !== 'off' || Math.abs((playbackRate || 1) - 1) > 0.01) && (
                <span style={{ fontSize: '0.7rem', fontWeight: 700, padding: '2px 7px', borderRadius: '9999px', backgroundColor: 'var(--accent-solid)', color: 'var(--accent-text)' }}>
                  Active
                </span>
              )}
            </button>

            {/* Divider */}
            <div className="popover-divider" />

            {/* 3. Add to Playlist */}
            <button
              onClick={() => {
                if (onOpenAddToPlaylist) {
                  onOpenAddToPlaylist(currentTrack);
                }
                setIsMenuOpen(false);
              }}
              className="popover-item"
            >
              <PlusCircle size={16} />
              <span>Add to playlist</span>
            </button>

            {/* 4. Add to Queue */}
            <button
              onClick={() => {
                addToQueue(currentTrack);
                setIsMenuOpen(false);
              }}
              className="popover-item"
            >
              <ListPlus size={16} />
              <span>Add to queue</span>
            </button>

            {/* 4b. Exclude from Recommendations */}
            <button
              onClick={() => {
                excludeTrack(currentTrack);
                setIsMenuOpen(false);
              }}
              className="popover-item"
            >
              <EyeOff size={16} />
              <span>Don&apos;t recommend</span>
            </button>

            {/* Divider */}
            <div className="popover-divider" />

            {/* 5. Shuffle: On / Off */}
            <button
              onClick={() => {
                toggleShuffle();
              }}
              className="popover-item"
              style={{
                justifyContent: 'space-between'
              }}
            >
              <div style={{ display: 'flex', alignItems: 'center', gap: '10px' }}>
                <Shuffle
                  size={16}
                  style={{
                    color: shuffle ? 'var(--accent-solid)' : 'inherit'
                  }}
                />
                <span>Shuffle</span>
              </div>
              <span
                style={{
                  fontSize: '0.75rem',
                  fontWeight: 600,
                  padding: '2px 8px',
                  borderRadius: '9999px',
                  backgroundColor: shuffle ? 'var(--accent-solid)' : 'var(--bg-surface)',
                  color: shuffle ? 'var(--accent-text)' : 'var(--text-muted)'
                }}
              >
                {shuffle ? 'On' : 'Off'}
              </span>
            </button>

            {/* 6. Repeat: Off / All / One */}
            <button
              onClick={() => {
                cycleRepeat();
              }}
              className="popover-item"
              style={{
                justifyContent: 'space-between'
              }}
            >
              <div style={{ display: 'flex', alignItems: 'center', gap: '10px' }}>
                {repeatMode === 'one' ? (
                  <Repeat1
                    size={16}
                    style={{
                      color: 'var(--accent-solid)'
                    }}
                  />
                ) : (
                  <Repeat
                    size={16}
                    style={{
                      color: repeatMode !== 'off' ? 'var(--accent-solid)' : 'inherit'
                    }}
                  />
                )}
                <span>Repeat</span>
              </div>
              <span
                style={{
                  fontSize: '0.75rem',
                  fontWeight: 600,
                  padding: '2px 8px',
                  borderRadius: '9999px',
                  backgroundColor: repeatMode !== 'off' ? 'var(--accent-solid)' : 'var(--bg-surface)',
                  color: repeatMode !== 'off' ? 'var(--accent-text)' : 'var(--text-muted)',
                  textTransform: 'capitalize'
                }}
              >
                {repeatMode}
              </span>
            </button>

            {/* Divider */}
            <div className="popover-divider" />

            {/* 7. Queue (count) */}
            <button
              onClick={() => {
                if (onOpenQueue) onOpenQueue();
                setIsMenuOpen(false);
              }}
              className="popover-item"
              style={{
                justifyContent: 'space-between'
              }}
            >
              <div style={{ display: 'flex', alignItems: 'center', gap: '10px' }}>
                <ListMusic size={16} />
                <span>Queue</span>
              </div>
              <span
                style={{
                  fontSize: '0.75rem',
                  fontWeight: 600,
                  padding: '2px 8px',
                  borderRadius: '9999px',
                  backgroundColor: 'var(--bg-surface)',
                  color: 'var(--text-secondary)'
                }}
              >
                {queue?.length || 0}
              </span>
            </button>
          </div>
        )}
      </footer>

      {/* Fullscreen Immersive Ambient Mode Overlay */}
      <AmbientMode
        isOpen={isAmbientOpen}
        onClose={() => setIsAmbientOpen(false)}
        onOpenAddToPlaylist={onOpenAddToPlaylist}
      />
    </>
  );
}
