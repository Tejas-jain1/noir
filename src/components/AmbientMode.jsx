import React, { useState, useEffect, useRef } from 'react';
import { usePlayer } from '../context/PlayerContext';
import { useLibrary } from '../context/LibraryContext';
import { formatTime } from '../services/youtubeApi';
import { NOIR_TRACK_ARTWORK_FALLBACK, handleArtworkError } from '../services/artworkUtils';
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
  X,
  Maximize2,
  Minimize2,
  Loader2,
  Music2,
  MoreVertical,
  ListPlus,
  ListMusic,
  Share2,
  ArrowLeft,
  Sparkles,
  Dna,
  SlidersHorizontal
} from 'lucide-react';
import { extractArtworkPalette, getDeterministicPalette } from '../services/ambientColorService';
import { initAudioVisualizer, resumeAudioVisualizer, resetAudioMetrics } from '../services/ambientAudioVisualizer';
import AmbientBeatLighting from './AmbientBeatLighting';

export default function AmbientMode({ isOpen, onClose, onOpenAddToPlaylist }) {
  const {
    audioRef,
    currentTrack,
    isPlaying,
    currentTime,
    duration,
    volume,
    isMuted,
    shuffle,
    repeatMode,
    togglePlay,
    seekTo,
    nextTrack,
    prevTrack,
    setVolumeLevel,
    toggleMute,
    toggleShuffle,
    cycleRepeat,
    addToQueue,
    lyricsData,
    lyricsLoading,
    activeLyricIndex,
    openSongDna,
    openAudioEffects
  } = usePlayer();

  const { isLiked, toggleLike, showToast } = useLibrary();

  const [palette, setPalette] = useState(() =>
    getDeterministicPalette(currentTrack?.title, currentTrack?.artist)
  );
  const [lightingEnabled, setLightingEnabled] = useState(() => {
    try {
      return localStorage.getItem('noir_ambient_lighting') !== 'false';
    } catch {
      return true;
    }
  });

  const [isScrubbing, setIsScrubbing] = useState(false);
  const [scrubValue, setScrubValue] = useState(0);
  const [isFullscreen, setIsFullscreen] = useState(false);
  const [controlsVisible, setControlsVisible] = useState(true);
  const [isMenuOpen, setIsMenuOpen] = useState(false);

  const lyricsContainerRef = useRef(null);
  const activeLineRef = useRef(null);
  const hideControlsTimerRef = useRef(null);
  const menuRef = useRef(null);

  // Initialize Audio Visualizer when Ambient Mode opens
  useEffect(() => {
    if (!isOpen) return;
    initAudioVisualizer(audioRef?.current);
    resumeAudioVisualizer();
  }, [isOpen, audioRef]);

  // Extract artwork palette whenever track changes
  useEffect(() => {
    if (!currentTrack) return;
    let isCancelled = false;
    resetAudioMetrics();
    resumeAudioVisualizer();

    extractArtworkPalette(currentTrack.thumbnail, currentTrack.title, currentTrack.artist).then((newPalette) => {
      if (!isCancelled && newPalette) {
        setPalette(newPalette);
      }
    });

    return () => {
      isCancelled = true;
    };
  }, [currentTrack?.id, currentTrack?.thumbnail, currentTrack?.title, currentTrack?.artist]);

  // Sync fullscreen state with document.fullscreenElement
  useEffect(() => {
    const handleFullscreenChange = () => {
      setIsFullscreen(Boolean(document.fullscreenElement));
    };
    document.addEventListener('fullscreenchange', handleFullscreenChange);
    return () => {
      document.removeEventListener('fullscreenchange', handleFullscreenChange);
    };
  }, []);

  // Dismiss 3-dots menu on click outside or touch outside
  useEffect(() => {
    if (!isMenuOpen) return;
    const handleClickOutside = (e) => {
      if (menuRef.current && !menuRef.current.contains(e.target)) {
        setIsMenuOpen(false);
      }
    };
    document.addEventListener('mousedown', handleClickOutside);
    document.addEventListener('touchstart', handleClickOutside);
    return () => {
      document.removeEventListener('mousedown', handleClickOutside);
      document.removeEventListener('touchstart', handleClickOutside);
    };
  }, [isMenuOpen]);

  // Sync scrubValue with currentTime
  useEffect(() => {
    if (!isScrubbing) {
      setScrubValue(currentTime);
    }
  }, [currentTime, isScrubbing]);

  // Smoothly scroll active lyric to vertical center of lyrics container only
  useEffect(() => {
    const container = lyricsContainerRef.current;
    const activeLine = activeLineRef.current;
    if (!container || !activeLine) return;

    try {
      const containerRect = container.getBoundingClientRect();
      const lineRect = activeLine.getBoundingClientRect();
      const lineCenterInContainer = (lineRect.top - containerRect.top) + (lineRect.height / 2);
      const containerCenter = container.clientHeight / 2;
      const delta = lineCenterInContainer - containerCenter;

      container.scrollTo({
        top: container.scrollTop + delta,
        behavior: 'smooth'
      });
    } catch {
      if (typeof container.scrollTop === 'number' && typeof activeLine.offsetTop === 'number') {
        container.scrollTop = activeLine.offsetTop - (container.clientHeight / 2);
      }
    }
  }, [activeLyricIndex]);

  // Handle ESC and Spacebar shortcuts
  useEffect(() => {
    if (!isOpen) return;

    const handleKeyDown = (e) => {
      if (e.key === 'Escape') {
        onClose();
      } else if (e.code === 'Space' && e.target.tagName !== 'INPUT') {
        e.preventDefault();
        togglePlay();
      }
    };

    window.addEventListener('keydown', handleKeyDown);
    return () => window.removeEventListener('keydown', handleKeyDown);
  }, [isOpen, onClose, togglePlay]);

  // Auto-hide controls after inactivity for cinema experience
  const handleMouseMove = () => {
    setControlsVisible(true);
    if (hideControlsTimerRef.current) clearTimeout(hideControlsTimerRef.current);
    hideControlsTimerRef.current = setTimeout(() => {
      setControlsVisible(false);
    }, 4500);
  };

  useEffect(() => {
    return () => {
      if (hideControlsTimerRef.current) clearTimeout(hideControlsTimerRef.current);
    };
  }, []);

  // Fullscreen / Landscape toggle
  const toggleFullscreenMode = () => {
    if (!document.fullscreenElement) {
      document.documentElement.requestFullscreen?.().then(() => {
        setIsFullscreen(true);
        try {
          window.screen.orientation?.lock?.('landscape').catch(() => {});
        } catch {}
      }).catch(() => {});
    } else {
      document.exitFullscreen?.().then(() => {
        setIsFullscreen(false);
      }).catch(() => {});
    }
  };

  if (!isOpen || !currentTrack) return null;

  const liked = isLiked(currentTrack.id);
  const progressPercent = duration > 0 ? (scrubValue / duration) * 100 : 0;
  const hasSyncedLyrics = lyricsData?.syncedLyrics && lyricsData.syncedLyrics.length > 0;
  const hasPlainLyrics = !hasSyncedLyrics && Boolean(lyricsData?.plainLyrics);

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
    <div
      className="ambient-mode-overlay"
      onMouseMove={handleMouseMove}
      style={{
        position: 'fixed',
        inset: 0,
        zIndex: 3000,
        backgroundColor: '#0a0a0c',
        color: '#ffffff',
        display: 'flex',
        flexDirection: 'column',
        justifyContent: 'space-between',
        overflow: 'hidden',
        userSelect: 'none',
        animation: 'fadeIn 0.3s cubic-bezier(0.16, 1, 0.3, 1)'
      }}
    >
      {/* ─── 1. Moody Dynamic Blurred Ambient Backdrop & Layered Gradients ─── */}
      <div
        className="ambient-backdrop-image"
        style={{
          position: 'absolute',
          inset: '-20px',
          backgroundImage: currentTrack.thumbnail ? `url(${currentTrack.thumbnail})` : 'none',
          backgroundSize: 'cover',
          backgroundPosition: 'center',
          filter: 'blur(90px) brightness(0.24) saturate(180%)',
          transform: 'scale(1.15)',
          zIndex: 0,
          pointerEvents: 'none',
          transition: 'background-image 0.8s ease'
        }}
      />
      <div
        className="ambient-backdrop-colors"
        style={{
          position: 'absolute',
          inset: 0,
          background: palette.glowGradient,
          zIndex: 1,
          pointerEvents: 'none',
          transition: 'background 1.2s cubic-bezier(0.16, 1, 0.3, 1)'
        }}
      />
      <div
        className="ambient-backdrop-vignette"
        style={{
          position: 'absolute',
          inset: 0,
          background: 'radial-gradient(ellipse at 50% 50%, rgba(8, 8, 10, 0.38) 0%, rgba(6, 6, 8, 0.90) 80%, #060608 100%)',
          zIndex: 1,
          pointerEvents: 'none'
        }}
      />

      {/* ─── Full-Screen Ambient Bias Backlighting (TV / Monitor Edge Backlight) ─── */}
      <AmbientBeatLighting
        palette={palette}
        isPlaying={isPlaying}
        enabled={lightingEnabled}
        audioRef={audioRef}
      />

      {/* ─── 2. Top Navigation Bar (3-Dots Menu, Fullscreen & Exit) ─── */}
      <header
        style={{
          display: 'flex',
          alignItems: 'center',
          justifyContent: 'space-between',
          padding: '24px 32px',
          zIndex: 10,
          position: 'relative',
          opacity: controlsVisible ? 1 : 0,
          transition: 'opacity 0.35s ease'
        }}
      >
        {/* Left: 3-Dots Menu Container */}
        <div ref={menuRef} style={{ position: 'relative' }}>
          <button
            onClick={() => setIsMenuOpen((prev) => !prev)}
            style={{
              background: isMenuOpen ? 'rgba(255, 255, 255, 0.2)' : 'rgba(255, 255, 255, 0.08)',
              border: '1px solid rgba(255, 255, 255, 0.14)',
              borderRadius: '50%',
              width: '40px',
              height: '40px',
              color: '#ffffff',
              display: 'flex',
              alignItems: 'center',
              justifyContent: 'center',
              cursor: 'pointer',
              backdropFilter: 'blur(16px)',
              transition: 'background-color 0.2s ease, transform 0.15s ease'
            }}
            title="Ambient options"
            aria-expanded={isMenuOpen}
          >
            <MoreVertical size={18} />
          </button>

          {/* 3-Dots Dropdown Popover */}
          {isMenuOpen && (
            <div className="ambient-popover-menu">
              {/* Back to normal mode */}
              <button
                onClick={() => {
                  setIsMenuOpen(false);
                  onClose();
                }}
                className="ambient-menu-item"
              >
                <ArrowLeft size={16} />
                <span>Back to normal mode</span>
              </button>

              {/* Fullscreen Toggle */}
              <button
                onClick={() => {
                  setIsMenuOpen(false);
                  toggleFullscreenMode();
                }}
                className="ambient-menu-item"
              >
                {isFullscreen ? <Minimize2 size={16} /> : <Maximize2 size={16} />}
                <span>{isFullscreen ? 'Exit full screen' : 'Full screen'}</span>
              </button>

              {/* Full-Screen Ambient Bias Lighting Toggle */}
              <button
                onClick={() => {
                  setLightingEnabled((prev) => {
                    const next = !prev;
                    try {
                      localStorage.setItem('noir_ambient_lighting', String(next));
                    } catch {}
                    if (showToast) {
                      showToast(next ? 'Ambient backlighting enabled' : 'Ambient backlighting disabled', 'info');
                    }
                    return next;
                  });
                }}
                className="ambient-menu-item"
              >
                <Sparkles size={16} color={lightingEnabled ? 'var(--accent-solid, #a855f7)' : 'currentColor'} />
                <span>{lightingEnabled ? 'Ambient Backlighting: ON' : 'Ambient Backlighting: OFF'}</span>
              </button>

              <div style={{ height: '1px', backgroundColor: 'rgba(255, 255, 255, 0.08)', margin: '4px 6px' }} />

              {/* Add to playlist */}
              <button
                onClick={() => {
                  setIsMenuOpen(false);
                  if (onOpenAddToPlaylist) {
                    onOpenAddToPlaylist(currentTrack);
                  }
                }}
                className="ambient-menu-item"
              >
                <ListPlus size={16} />
                <span>Add to playlist</span>
              </button>

              {/* Add to queue */}
              <button
                onClick={() => {
                  setIsMenuOpen(false);
                  addToQueue(currentTrack);
                  if (showToast) {
                    showToast(`Added "${currentTrack.title}" to queue`, 'info');
                  }
                }}
                className="ambient-menu-item"
              >
                <ListMusic size={16} />
                <span>Add to queue</span>
              </button>

              {/* Song DNA */}
              <button
                onClick={() => {
                  setIsMenuOpen(false);
                  openSongDna(currentTrack);
                }}
                className="ambient-menu-item"
              >
                <Dna size={16} />
                <span>Song DNA</span>
              </button>

              {/* Audio, EQ & Sleep Timer */}
              <button
                onClick={() => {
                  setIsMenuOpen(false);
                  openAudioEffects();
                }}
                className="ambient-menu-item"
              >
                <SlidersHorizontal size={16} />
                <span>Audio & Sleep Timer</span>
              </button>

              {/* Favorite / Like Toggle */}
              <button
                onClick={() => {
                  setIsMenuOpen(false);
                  toggleLike(currentTrack);
                }}
                className="ambient-menu-item"
              >
                <Heart size={16} fill={liked ? '#ef4444' : 'none'} color={liked ? '#ef4444' : 'currentColor'} />
                <span>{liked ? 'Remove from favorites' : 'Add to favorites'}</span>
              </button>

              <div style={{ height: '1px', backgroundColor: 'rgba(255, 255, 255, 0.08)', margin: '4px 6px' }} />

              {/* Share track link */}
              <button
                onClick={() => {
                  setIsMenuOpen(false);
                  const shareUrl = window.location.origin + (currentTrack.id ? `?track=${currentTrack.id}` : '');
                  if (navigator.clipboard?.writeText) {
                    navigator.clipboard.writeText(shareUrl).then(() => {
                      if (showToast) showToast('Track link copied to clipboard!', 'success');
                    }).catch(() => {});
                  }
                }}
                className="ambient-menu-item"
              >
                <Share2 size={16} />
                <span>Share song</span>
              </button>
            </div>
          )}
        </div>

        {/* Right: Quick Fullscreen & Close Buttons */}
        <div style={{ display: 'flex', alignItems: 'center', gap: '10px' }}>
          <button
            onClick={toggleFullscreenMode}
            style={{
              background: 'rgba(255, 255, 255, 0.08)',
              border: '1px solid rgba(255, 255, 255, 0.12)',
              borderRadius: '50%',
              width: '40px',
              height: '40px',
              color: '#ffffff',
              display: 'flex',
              alignItems: 'center',
              justifyContent: 'center',
              cursor: 'pointer',
              backdropFilter: 'blur(16px)',
              transition: 'all 0.2s ease'
            }}
            title={isFullscreen ? 'Exit Full Screen' : 'Full Screen'}
          >
            {isFullscreen ? <Minimize2 size={18} /> : <Maximize2 size={18} />}
          </button>

          {/* Close Button */}
          <button
            onClick={onClose}
            style={{
              background: 'rgba(255, 255, 255, 0.08)',
              border: '1px solid rgba(255, 255, 255, 0.12)',
              borderRadius: '50%',
              width: '40px',
              height: '40px',
              color: '#ffffff',
              display: 'flex',
              alignItems: 'center',
              justifyContent: 'center',
              cursor: 'pointer',
              backdropFilter: 'blur(16px)',
              transition: 'all 0.2s ease'
            }}
            title="Exit Ambient Mode (Esc)"
          >
            <X size={20} />
          </button>
        </div>
      </header>

      {/* ─── 3. Horizontal Cinema Split Stage (Artwork on Left, Synchronized Lyrics on Right) ─── */}
      <main
        className="ambient-cinema-stage"
        style={{
          display: 'flex',
          alignItems: 'center',
          justifyContent: 'center',
          flex: 1,
          width: '100%',
          maxWidth: '1440px',
          margin: '0 auto',
          padding: '0 40px',
          gap: 'clamp(36px, 6vw, 84px)',
          zIndex: 5,
          position: 'relative',
          minHeight: 0,
          overflow: 'hidden'
        }}
      >
        {/* LEFT COLUMN: Song Artwork & Details */}
        <div
          className="ambient-artwork-column"
          style={{
            display: 'flex',
            flexDirection: 'column',
            alignItems: 'flex-start',
            gap: '20px',
            flexShrink: 0,
            maxWidth: '440px',
            width: 'clamp(260px, 34vw, 420px)'
          }}
        >
          {/* Rounded Square Cover Art */}
          <div
            className="ambient-cover-wrapper"
            style={{
              width: '100%',
              aspectRatio: '1/1',
              borderRadius: '24px',
              overflow: 'hidden',
              boxShadow: '0 24px 60px rgba(0, 0, 0, 0.75), 0 0 40px rgba(0, 0, 0, 0.4)',
              border: '1px solid rgba(255, 255, 255, 0.1)',
              backgroundColor: '#18181c',
              position: 'relative'
            }}
          >
            <img
              src={currentTrack.thumbnail || NOIR_TRACK_ARTWORK_FALLBACK}
              alt={currentTrack.title}
              style={{
                width: '100%',
                height: '100%',
                objectFit: 'cover'
              }}
              onError={handleArtworkError}
            />
          </div>

          {/* Track Info & Like */}
          <div
            className="ambient-track-details"
            style={{
              display: 'flex',
              alignItems: 'center',
              justifyContent: 'space-between',
              width: '100%',
              gap: '12px'
            }}
          >
            <div style={{ minWidth: 0, flex: 1 }}>
              <h2
                style={{
                  fontSize: 'clamp(1.3rem, 2.4vw, 1.85rem)',
                  fontWeight: 700,
                  margin: 0,
                  color: '#ffffff',
                  whiteSpace: 'nowrap',
                  overflow: 'hidden',
                  textOverflow: 'ellipsis',
                  letterSpacing: '-0.02em',
                  textShadow: '0 2px 10px rgba(0,0,0,0.5)'
                }}
                title={currentTrack.title}
              >
                {currentTrack.title}
              </h2>
              <p
                style={{
                  fontSize: 'clamp(0.95rem, 1.6vw, 1.15rem)',
                  color: 'rgba(255, 255, 255, 0.65)',
                  margin: '4px 0 0',
                  whiteSpace: 'nowrap',
                  overflow: 'hidden',
                  textOverflow: 'ellipsis'
                }}
                title={currentTrack.artist}
              >
                {currentTrack.artist}
              </p>
            </div>

            <button
              onClick={() => toggleLike(currentTrack)}
              style={{
                color: liked ? 'var(--accent-solid, #a855f7)' : 'rgba(255, 255, 255, 0.5)',
                padding: '8px',
                borderRadius: '50%',
                display: 'flex',
                alignItems: 'center',
                justifyContent: 'center',
                cursor: 'pointer',
                background: 'rgba(255, 255, 255, 0.08)',
                border: '1px solid rgba(255, 255, 255, 0.12)',
                backdropFilter: 'blur(12px)',
                flexShrink: 0
              }}
              title={liked ? 'Remove from Liked' : 'Save to Liked'}
            >
              <Heart size={20} fill={liked ? 'currentColor' : 'none'} />
            </button>
          </div>
        </div>

        {/* RIGHT COLUMN: Apple Music-style Animated Synchronized Lyrics */}
        <div
          ref={lyricsContainerRef}
          className="ambient-lyrics-column"
          style={{
            flex: 1,
            height: 'min(540px, 72vh)',
            overflowY: 'auto',
            position: 'relative',
            maskImage: 'linear-gradient(to bottom, transparent 0%, black 16%, black 84%, transparent 100%)',
            WebkitMaskImage: 'linear-gradient(to bottom, transparent 0%, black 16%, black 84%, transparent 100%)',
            scrollbarWidth: 'none',
            msOverflowStyle: 'none'
          }}
        >
          {lyricsLoading ? (
            <div
              style={{
                display: 'flex',
                flexDirection: 'column',
                alignItems: 'flex-start',
                justifyContent: 'center',
                height: '100%',
                gap: '14px',
                color: 'rgba(255, 255, 255, 0.5)'
              }}
            >
              <Loader2 size={28} className="brand-logo-spin" style={{ color: 'var(--accent-solid, #a855f7)' }} />
              <span style={{ fontSize: '1.1rem', fontWeight: 600 }}>Syncing lyrics...</span>
            </div>
          ) : hasSyncedLyrics ? (
            <div
              style={{
                paddingTop: '200px',
                paddingBottom: '200px',
                display: 'flex',
                flexDirection: 'column',
                gap: '30px'
              }}
            >
              {lyricsData.syncedLyrics.map((line, idx) => {
                const isActive = idx === activeLyricIndex;
                const isPast = idx < activeLyricIndex;

                return (
                  <p
                    key={`${line.time}-${idx}`}
                    ref={isActive ? activeLineRef : null}
                    onClick={() => seekTo(line.time)}
                    style={{
                      margin: 0,
                      fontSize: isActive
                        ? 'clamp(1.5rem, 2.8vw, 2.25rem)'
                        : 'clamp(1.15rem, 2.1vw, 1.6rem)',
                      fontWeight: isActive ? 800 : 600,
                      color: isActive
                        ? '#ffffff'
                        : isPast
                        ? 'rgba(255, 255, 255, 0.45)'
                        : 'rgba(255, 255, 255, 0.35)',
                      lineHeight: 1.35,
                      letterSpacing: '-0.02em',
                      cursor: 'pointer',
                      transition: 'all 0.35s cubic-bezier(0.16, 1, 0.3, 1)',
                      transform: isActive ? 'scale(1.02)' : 'none',
                      transformOrigin: 'left center',
                      textShadow: isActive
                        ? '0 0 28px rgba(255, 255, 255, 0.35), 0 2px 10px rgba(0,0,0,0.8)'
                        : 'none'
                    }}
                    className="ambient-lyric-line"
                  >
                    {line.text}
                  </p>
                );
              })}
            </div>
          ) : hasPlainLyrics ? (
            <div
              style={{
                padding: '40px 0',
                display: 'flex',
                flexDirection: 'column',
                gap: '16px',
                whiteSpace: 'pre-line',
                fontSize: 'clamp(1.1rem, 2vw, 1.45rem)',
                fontWeight: 600,
                color: 'rgba(255, 255, 255, 0.75)',
                lineHeight: 1.8
              }}
            >
              {lyricsData.plainLyrics}
            </div>
          ) : (
            <div
              style={{
                display: 'flex',
                flexDirection: 'column',
                alignItems: 'flex-start',
                justifyContent: 'center',
                height: '100%',
                gap: '12px',
                color: 'rgba(255, 255, 255, 0.5)'
              }}
            >
              <Music2 size={36} strokeWidth={1.5} style={{ color: 'var(--accent-solid, #a855f7)' }} />
              <h3 style={{ fontSize: '1.3rem', margin: 0, color: '#ffffff' }}>Instrumental / No Lyrics Available</h3>
              <p style={{ margin: 0, fontSize: '0.95rem', color: 'rgba(255, 255, 255, 0.55)' }}>
                Enjoy the ambient soundscape and music vibes.
              </p>
            </div>
          )}
        </div>
      </main>

      {/* ─── 4. Sleek Floating Bottom Controls Dock ─── */}
      <footer
        style={{
          width: '100%',
          maxWidth: '780px',
          margin: '0 auto 24px',
          display: 'flex',
          flexDirection: 'column',
          alignItems: 'center',
          gap: '12px',
          padding: '12px 24px',
          borderRadius: '24px',
          backgroundColor: 'rgba(18, 18, 24, 0.65)',
          border: '1px solid rgba(255, 255, 255, 0.1)',
          backdropFilter: 'blur(24px)',
          boxShadow: '0 16px 40px rgba(0, 0, 0, 0.6)',
          zIndex: 10,
          position: 'relative',
          opacity: controlsVisible ? 1 : 0,
          transition: 'opacity 0.35s ease'
        }}
      >
        {/* Scrubber & Timestamps */}
        <div style={{ display: 'flex', alignItems: 'center', gap: '12px', width: '100%' }}>
          <span
            style={{
              fontSize: '0.75rem',
              color: 'rgba(255, 255, 255, 0.65)',
              fontVariantNumeric: 'tabular-nums',
              width: '36px',
              textAlign: 'right'
            }}
          >
            {formatTime(scrubValue)}
          </span>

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
              style={{
                width: '100%',
                height: '4px',
                borderRadius: '9999px',
                appearance: 'none',
                WebkitAppearance: 'none',
                outline: 'none',
                cursor: 'pointer',
                background: `linear-gradient(to right, var(--accent-solid, #a855f7) 0%, var(--accent-solid, #a855f7) ${progressPercent}%, rgba(255, 255, 255, 0.2) ${progressPercent}%, rgba(255, 255, 255, 0.2) 100%)`
              }}
            />
          </div>

          <span
            style={{
              fontSize: '0.75rem',
              color: 'rgba(255, 255, 255, 0.65)',
              fontVariantNumeric: 'tabular-nums',
              width: '36px',
              textAlign: 'left'
            }}
          >
            {formatTime(duration)}
          </span>
        </div>

        {/* Playback Controls & Volume */}
        <div
          style={{
            display: 'flex',
            alignItems: 'center',
            justifyContent: 'space-between',
            width: '100%',
            padding: '0 8px'
          }}
        >
          {/* Shuffle Button */}
          <button
            onClick={toggleShuffle}
            style={{
              color: shuffle ? 'var(--accent-solid, #a855f7)' : 'rgba(255, 255, 255, 0.55)',
              padding: '6px',
              borderRadius: '50%',
              display: 'flex',
              alignItems: 'center',
              cursor: 'pointer',
              position: 'relative'
            }}
            title={shuffle ? 'Shuffle is ON' : 'Shuffle is OFF'}
          >
            <Shuffle size={17} />
          </button>

          {/* Center Track Buttons: Prev, Play/Pause, Next */}
          <div style={{ display: 'flex', alignItems: 'center', gap: '18px' }}>
            <button
              onClick={prevTrack}
              style={{
                color: '#ffffff',
                padding: '8px',
                borderRadius: '50%',
                display: 'flex',
                alignItems: 'center',
                justifyContent: 'center',
                background: 'transparent',
                border: 'none',
                cursor: 'pointer',
                transition: 'transform 0.15s ease'
              }}
              title="Previous Track"
            >
              <SkipBack size={21} fill="#ffffff" color="#ffffff" strokeWidth={0} />
            </button>

            <button
              onClick={togglePlay}
              style={{
                width: '46px',
                height: '46px',
                borderRadius: '50%',
                backgroundColor: '#ffffff',
                color: '#000000',
                display: 'flex',
                alignItems: 'center',
                justifyContent: 'center',
                boxShadow: '0 4px 18px rgba(0, 0, 0, 0.5), 0 0 14px rgba(255, 255, 255, 0.25)',
                border: 'none',
                cursor: 'pointer',
                transition: 'transform 0.15s ease, background-color 0.15s ease'
              }}
              onMouseEnter={(e) => (e.currentTarget.style.transform = 'scale(1.08)')}
              onMouseLeave={(e) => (e.currentTarget.style.transform = 'scale(1)')}
              title={isPlaying ? 'Pause' : 'Play'}
            >
              {isPlaying ? (
                <Pause size={22} fill="#000000" color="#000000" strokeWidth={0} />
              ) : (
                <Play size={22} fill="#000000" color="#000000" strokeWidth={0} style={{ marginLeft: '3px' }} />
              )}
            </button>

            <button
              onClick={nextTrack}
              style={{
                color: '#ffffff',
                padding: '8px',
                borderRadius: '50%',
                display: 'flex',
                alignItems: 'center',
                justifyContent: 'center',
                background: 'transparent',
                border: 'none',
                cursor: 'pointer',
                transition: 'transform 0.15s ease'
              }}
              title="Next Track"
            >
              <SkipForward size={21} fill="#ffffff" color="#ffffff" strokeWidth={0} />
            </button>
          </div>

          {/* Repeat Mode */}
          <button
            onClick={cycleRepeat}
            style={{
              color: repeatMode !== 'off' ? 'var(--accent-solid, #a855f7)' : 'rgba(255, 255, 255, 0.55)',
              padding: '6px',
              borderRadius: '50%',
              display: 'flex',
              alignItems: 'center',
              cursor: 'pointer'
            }}
            title={`Repeat mode: ${repeatMode}`}
          >
            {repeatMode === 'one' ? <Repeat1 size={17} /> : <Repeat size={17} />}
          </button>

          {/* Volume Control */}
          <div
            className="ambient-volume-control"
            style={{ display: 'flex', alignItems: 'center', gap: '8px' }}
          >
            <button
              onClick={toggleMute}
              style={{
                color: 'rgba(255, 255, 255, 0.65)',
                padding: '4px',
                display: 'flex',
                alignItems: 'center',
                cursor: 'pointer'
              }}
              title={isMuted ? 'Unmute' : 'Mute'}
            >
              {isMuted || volume === 0 ? (
                <VolumeX size={16} />
              ) : volume < 50 ? (
                <Volume1 size={16} />
              ) : (
                <Volume2 size={16} />
              )}
            </button>

            <input
              type="range"
              min={0}
              max={100}
              value={isMuted ? 0 : volume}
              onChange={(e) => setVolumeLevel(e.target.value)}
              style={{
                width: '74px',
                height: '3px',
                borderRadius: '9999px',
                appearance: 'none',
                WebkitAppearance: 'none',
                outline: 'none',
                cursor: 'pointer',
                background: `linear-gradient(to right, #ffffff 0%, #ffffff ${isMuted ? 0 : volume}%, rgba(255, 255, 255, 0.25) ${isMuted ? 0 : volume}%, rgba(255, 255, 255, 0.25) 100%)`
              }}
              title={`Volume: ${isMuted ? 0 : volume}%`}
            />
          </div>
        </div>
      </footer>
    </div>
  );
}
