import React, { useState, useEffect } from 'react';
import { useNavigate } from 'react-router-dom';
import { usePlayer } from '../context/PlayerContext';
import { useLibrary } from '../context/LibraryContext';
import { formatTime } from '../services/youtubeApi';
import { extractArtworkPalette } from '../services/ambientColorService';
import LyricsPreview from './LyricsPreview';
import AmbientMode from './AmbientMode';
import { getTrackFallbackArtwork, handleArtworkError } from '../services/artworkUtils';
import {
  ChevronDown,
  Play,
  Pause,
  SkipBack,
  SkipForward,
  Shuffle,
  Repeat,
  Repeat1,
  Heart,
  Volume2,
  VolumeX,
  Share2,
  Sparkles,
  Dna,
  SlidersHorizontal,
  Music2,
  AlignLeft,
  Maximize2
} from 'lucide-react';

export default function FullscreenPlayer() {
  const navigate = useNavigate();
  const {
    currentTrack,
    isPlaying,
    currentTime,
    duration,
    volume,
    isMuted,
    shuffle,
    repeatMode,
    autoplayEnabled,
    isRadio,
    radioStation,
    togglePlay,
    seekTo,
    nextTrack,
    prevTrack,
    setVolumeLevel,
    toggleMute,
    toggleShuffle,
    toggleAutoplay,
    cycleRepeat,
    isMobilePlayerOpen,
    setIsMobilePlayerOpen,
    lyricsData,
    lyricsLoading,
    activeLyricIndex,
    openSongDna,
    openAudioEffects,
    eqSettings,
    playbackRate,
    sleepTimerMode
  } = usePlayer();

  const { isLiked, toggleLike, showToast } = useLibrary();
  const [isAmbientOpen, setIsAmbientOpen] = useState(false);
  const [playerTab, setPlayerTab] = useState('song'); // 'song' | 'lyrics'
  const [palette, setPalette] = useState({
    dominantRgb: [45, 22, 32],
    secondaryRgb: [18, 12, 24]
  });

  useEffect(() => {
    let active = true;
    if (!currentTrack) return undefined;
    extractArtworkPalette(currentTrack.thumbnail || '', currentTrack.title || '', currentTrack.artist || '')
      .then((res) => {
        if (active && res) {
          setPalette({
            dominantRgb: res.dominantRgb || [45, 22, 32],
            secondaryRgb: res.secondaryRgb || [18, 12, 24]
          });
        }
      })
      .catch(() => {});
    return () => {
      active = false;
    };
  }, [currentTrack?.id, currentTrack?.thumbnail]);

  if (!isMobilePlayerOpen || !currentTrack) return null;

  const liked = isLiked(currentTrack.id);
  const progressPercent = duration > 0 ? Math.min(100, Math.max(0, (currentTime / duration) * 100)) : 0;
  const artSrc = currentTrack.thumbnail || getTrackFallbackArtwork(currentTrack.title, currentTrack.artist);
  const [dr, dg, db] = palette.dominantRgb;
  const [sr, sg, sb] = palette.secondaryRgb;

  const handleShare = () => {
    if (navigator.clipboard) {
      navigator.clipboard.writeText(`https://www.youtube.com/watch?v=${currentTrack.id}`);
      showToast('Track link copied to clipboard!', 'success');
    }
  };

  const handleNavigateArtist = () => {
    if (!currentTrack.artist) return;
    setIsMobilePlayerOpen(false);
    navigate(`/artist/${encodeURIComponent(currentTrack.artist)}`);
  };

  const audioStatusLabel = [
    eqSettings?.enabled ? `EQ: ${eqSettings.preset || 'Custom'}` : 'HI-FI STREAM',
    Math.abs((playbackRate || 1) - 1) > 0.01 ? `${Number(playbackRate).toFixed(2)}x` : null,
    sleepTimerMode && sleepTimerMode !== 'off' ? 'SLEEP ON' : null
  ]
    .filter(Boolean)
    .join(' • ');

  return (
    <>
      <div
        className="fullscreen-player-modal"
        style={{
          position: 'fixed',
          inset: 0,
          backgroundColor: '#09090d',
          color: '#ffffff',
          zIndex: 2000,
          display: 'flex',
          flexDirection: 'column',
          animation: 'slideUp 0.32s cubic-bezier(0.16, 1, 0.3, 1)',
          overflowY: 'auto',
          WebkitOverflowScrolling: 'touch'
        }}
      >
        {/* Echo Blurred Artwork Backdrop Stage */}
        <div
          aria-hidden="true"
          style={{
            position: 'fixed',
            inset: 0,
            zIndex: 0,
            overflow: 'hidden',
            pointerEvents: 'none'
          }}
        >
          <img
            src={artSrc}
            alt=""
            style={{
              width: '100%',
              height: '100%',
              objectFit: 'cover',
              filter: 'blur(72px) saturate(155%) brightness(0.45)',
              transform: 'scale(1.22)',
              opacity: 0.9,
              transition: 'opacity 0.6s ease'
            }}
          />
          <div
            style={{
              position: 'absolute',
              inset: 0,
              background: `
                radial-gradient(circle at 25% 18%, rgba(${dr}, ${dg}, ${db}, 0.42), transparent 56%),
                radial-gradient(circle at 80% 82%, rgba(${sr}, ${sg}, ${sb}, 0.38), transparent 58%),
                linear-gradient(180deg, rgba(8, 8, 12, 0.42) 0%, rgba(8, 8, 12, 0.72) 55%, rgba(8, 8, 12, 0.94) 100%)
              `
            }}
          />
        </div>

        {/* Top Bar with Echo Segmented Control (Song | Lyrics | Ambient) */}
        <header
          style={{
            position: 'sticky',
            top: 0,
            zIndex: 10,
            display: 'flex',
            alignItems: 'center',
            justifyContent: 'space-between',
            gap: '12px',
            padding: '14px 20px',
            backgroundColor: 'rgba(10, 10, 14, 0.25)',
            backdropFilter: 'blur(14px)',
            WebkitBackdropFilter: 'blur(14px)'
          }}
        >
          <button
            type="button"
            onClick={() => setIsMobilePlayerOpen(false)}
            style={{
              width: '38px',
              height: '38px',
              borderRadius: '50%',
              backgroundColor: 'rgba(255, 255, 255, 0.1)',
              border: '1px solid rgba(255, 255, 255, 0.14)',
              color: '#ffffff',
              display: 'flex',
              alignItems: 'center',
              justifyContent: 'center',
              cursor: 'pointer',
              flexShrink: 0
            }}
            title="Minimize player"
          >
            <ChevronDown size={20} />
          </button>

          {/* Echo Segmented Pill Switcher */}
          <div
            style={{
              display: 'inline-flex',
              alignItems: 'center',
              gap: '4px',
              padding: '4px',
              borderRadius: '9999px',
              backgroundColor: 'rgba(255, 255, 255, 0.1)',
              border: '1px solid rgba(255, 255, 255, 0.14)',
              backdropFilter: 'blur(16px)'
            }}
          >
            <button
              type="button"
              onClick={() => setPlayerTab('song')}
              style={{
                display: 'inline-flex',
                alignItems: 'center',
                gap: '6px',
                padding: '6px 13px',
                borderRadius: '9999px',
                fontSize: '0.78rem',
                fontWeight: 700,
                backgroundColor: playerTab === 'song' ? 'rgba(255, 255, 255, 0.2)' : 'transparent',
                color: playerTab === 'song' ? '#ffffff' : 'rgba(255, 255, 255, 0.72)'
              }}
            >
              <Music2 size={14} />
              <span>Song</span>
            </button>

            <button
              type="button"
              onClick={() => setPlayerTab('lyrics')}
              style={{
                display: 'inline-flex',
                alignItems: 'center',
                gap: '6px',
                padding: '6px 13px',
                borderRadius: '9999px',
                fontSize: '0.78rem',
                fontWeight: 700,
                backgroundColor: playerTab === 'lyrics' ? 'rgba(255, 255, 255, 0.2)' : 'transparent',
                color: playerTab === 'lyrics' ? '#ffffff' : 'rgba(255, 255, 255, 0.72)'
              }}
            >
              <AlignLeft size={14} />
              <span>Lyrics</span>
            </button>

            <button
              type="button"
              onClick={() => setIsAmbientOpen(true)}
              style={{
                display: 'inline-flex',
                alignItems: 'center',
                gap: '6px',
                padding: '6px 13px',
                borderRadius: '9999px',
                fontSize: '0.78rem',
                fontWeight: 700,
                backgroundColor: 'transparent',
                color: 'rgba(255, 255, 255, 0.78)'
              }}
            >
              <Sparkles size={14} />
              <span>Ambient</span>
            </button>
          </div>

          <button
            type="button"
            onClick={handleShare}
            style={{
              width: '38px',
              height: '38px',
              borderRadius: '50%',
              backgroundColor: 'rgba(255, 255, 255, 0.1)',
              border: '1px solid rgba(255, 255, 255, 0.14)',
              color: '#ffffff',
              display: 'flex',
              alignItems: 'center',
              justifyContent: 'center',
              cursor: 'pointer',
              flexShrink: 0
            }}
            title="Share song"
          >
            <Share2 size={17} />
          </button>
        </header>

        {/* Main Player Content */}
        <div
          style={{
            position: 'relative',
            zIndex: 2,
            flex: 1,
            width: '100%',
            maxWidth: playerTab === 'lyrics' ? '720px' : '540px',
            margin: '0 auto',
            padding: '12px 20px 36px',
            display: 'flex',
            flexDirection: 'column',
            justifyContent: 'space-between',
            gap: '20px',
            boxSizing: 'border-box'
          }}
        >
          {playerTab === 'song' ? (
            <>
              {/* Hero Artwork Card (Apple / Material Inspired) */}
              <div
                style={{
                  width: '100%',
                  maxWidth: '370px',
                  aspectRatio: '1/1',
                  margin: '4px auto 0',
                  borderRadius: '26px',
                  overflow: 'hidden',
                  boxShadow: `0 24px 54px rgba(0, 0, 0, 0.62), 0 0 42px rgba(${dr}, ${dg}, ${db}, 0.25)`,
                  position: 'relative',
                  backgroundColor: 'rgba(255, 255, 255, 0.06)',
                  border: '1px solid rgba(255, 255, 255, 0.16)'
                }}
              >
                <img
                  src={artSrc}
                  alt={currentTrack.title}
                  onError={(e) => handleArtworkError(e, getTrackFallbackArtwork(currentTrack.title, currentTrack.artist))}
                  style={{ width: '100%', height: '100%', objectFit: 'cover' }}
                />

                <div
                  style={{
                    position: 'absolute',
                    bottom: '12px',
                    left: '12px',
                    backgroundColor: 'rgba(8, 8, 12, 0.68)',
                    backdropFilter: 'blur(12px)',
                    padding: '6px 11px',
                    borderRadius: '9999px',
                    border: '1px solid rgba(255, 255, 255, 0.14)',
                    display: 'flex',
                    alignItems: 'center',
                    gap: '7px'
                  }}
                >
                  <div className={`audio-visualizer ${isPlaying ? 'is-playing' : ''}`}>
                    <span style={{ backgroundColor: '#ffffff' }} />
                    <span style={{ backgroundColor: '#ffffff' }} />
                    <span style={{ backgroundColor: '#ffffff' }} />
                  </div>
                  <span style={{ fontSize: '0.68rem', fontWeight: 700, letterSpacing: '0.06em', color: '#ffffff' }}>
                    {isRadio ? (radioStation?.title || 'RADIO') : isPlaying ? 'NOW PLAYING' : 'PAUSED'}
                  </span>
                </div>
              </div>

              {/* Title + Artist + Echo Frosted Action Pills */}
              <div style={{ display: 'flex', alignItems: 'center', justifyContent: 'space-between', gap: '14px' }}>
                <div style={{ overflow: 'hidden', flex: 1, minWidth: 0 }}>
                  <h2
                    style={{
                      fontFamily: 'var(--font-display)',
                      fontSize: 'clamp(1.28rem, 3.8vw, 1.65rem)',
                      fontWeight: 800,
                      letterSpacing: '-0.025em',
                      whiteSpace: 'nowrap',
                      overflow: 'hidden',
                      textOverflow: 'ellipsis',
                      margin: '0 0 4px',
                      color: '#ffffff'
                    }}
                    title={currentTrack.title}
                  >
                    {currentTrack.title}
                  </h2>
                  <button
                    type="button"
                    onClick={handleNavigateArtist}
                    className="hover-underline"
                    style={{
                      fontSize: '0.94rem',
                      color: 'rgba(255, 255, 255, 0.78)',
                      fontWeight: 600,
                      whiteSpace: 'nowrap',
                      overflow: 'hidden',
                      textOverflow: 'ellipsis',
                      display: 'block',
                      maxWidth: '100%',
                      textAlign: 'left'
                    }}
                  >
                    {currentTrack.artist}
                  </button>
                </div>

                <div style={{ display: 'flex', alignItems: 'center', gap: '8px', flexShrink: 0 }}>
                  <button
                    type="button"
                    onClick={() => openSongDna(currentTrack)}
                    style={{
                      width: '40px',
                      height: '40px',
                      borderRadius: '14px',
                      backgroundColor: 'rgba(255, 255, 255, 0.12)',
                      border: '1px solid rgba(255, 255, 255, 0.14)',
                      color: '#ffffff',
                      display: 'flex',
                      alignItems: 'center',
                      justifyContent: 'center'
                    }}
                    title="Song DNA"
                  >
                    <Dna size={18} />
                  </button>

                  <button
                    type="button"
                    onClick={() => toggleLike(currentTrack)}
                    style={{
                      width: '40px',
                      height: '40px',
                      borderRadius: '14px',
                      backgroundColor: liked ? '#ffffff' : 'rgba(255, 255, 255, 0.12)',
                      border: '1px solid rgba(255, 255, 255, 0.14)',
                      color: liked ? '#ed5564' : '#ffffff',
                      display: 'flex',
                      alignItems: 'center',
                      justifyContent: 'center'
                    }}
                    title={liked ? 'Remove from Liked' : 'Save to Liked Songs'}
                  >
                    <Heart size={18} fill={liked ? 'currentColor' : 'none'} />
                  </button>
                </div>
              </div>
            </>
          ) : (
            /* Lyrics Mode Header + Expanded View matching Echo Music lyrics.png */
            <div style={{ flex: 1, display: 'flex', flexDirection: 'column', gap: '14px', minHeight: 0 }}>
              <LyricsPreview
                lyricsData={lyricsData}
                lyricsLoading={lyricsLoading}
                activeLyricIndex={activeLyricIndex}
                seekTo={seekTo}
                onOpenAmbient={() => setIsAmbientOpen(true)}
                style={{ minHeight: '340px' }}
              />

              {/* Compact Track Row anchored above scrubber (lyrics.png style) */}
              <div style={{ display: 'flex', alignItems: 'center', justifyContent: 'space-between', gap: '12px', paddingTop: '4px' }}>
                <div style={{ display: 'flex', alignItems: 'center', gap: '12px', minWidth: 0, flex: 1 }}>
                  <img
                    src={artSrc}
                    alt={currentTrack.title}
                    style={{
                      width: '48px',
                      height: '48px',
                      borderRadius: '12px',
                      objectFit: 'cover',
                      flexShrink: 0,
                      border: '1px solid rgba(255, 255, 255, 0.18)'
                    }}
                  />
                  <div style={{ minWidth: 0 }}>
                    <div style={{ fontWeight: 800, fontSize: '1.05rem', color: '#ffffff', whiteSpace: 'nowrap', overflow: 'hidden', textOverflow: 'ellipsis' }}>
                      {currentTrack.title}
                    </div>
                    <div style={{ fontSize: '0.84rem', color: 'rgba(255, 255, 255, 0.72)', whiteSpace: 'nowrap', overflow: 'hidden', textOverflow: 'ellipsis' }}>
                      {currentTrack.artist}
                    </div>
                  </div>
                </div>

                <div style={{ display: 'flex', alignItems: 'center', gap: '8px', flexShrink: 0 }}>
                  <button
                    type="button"
                    onClick={() => setIsAmbientOpen(true)}
                    style={{
                      width: '38px',
                      height: '38px',
                      borderRadius: '50%',
                      backgroundColor: 'rgba(255, 255, 255, 0.14)',
                      color: '#ffffff',
                      display: 'flex',
                      alignItems: 'center',
                      justifyContent: 'center'
                    }}
                    title="Full Ambient Mode"
                  >
                    <Maximize2 size={16} />
                  </button>
                  <button
                    type="button"
                    onClick={() => toggleLike(currentTrack)}
                    style={{
                      width: '38px',
                      height: '38px',
                      borderRadius: '50%',
                      backgroundColor: 'rgba(255, 255, 255, 0.14)',
                      color: liked ? '#ed5564' : '#ffffff',
                      display: 'flex',
                      alignItems: 'center',
                      justifyContent: 'center'
                    }}
                    title={liked ? 'Unlike' : 'Like'}
                  >
                    <Heart size={16} fill={liked ? 'currentColor' : 'none'} />
                  </button>
                </div>
              </div>
            </div>
          )}

          {/* Scrubber + Audio Badge (Echo AAC/EQ Center Pill) */}
          <div style={{ display: 'flex', flexDirection: 'column', gap: '8px' }}>
            <input
              type="range"
              min={0}
              max={duration || 100}
              step={0.5}
              value={currentTime}
              onChange={(e) => seekTo(parseFloat(e.target.value))}
              className="player-seek-slider"
              style={{
                width: '100%',
                height: '6px',
                cursor: 'pointer',
                background: `linear-gradient(to right, #ffffff 0%, #ffffff ${progressPercent}%, rgba(255, 255, 255, 0.22) ${progressPercent}%, rgba(255, 255, 255, 0.22) 100%)`
              }}
            />

            <div
              style={{
                display: 'flex',
                alignItems: 'center',
                justifyContent: 'space-between',
                fontSize: '0.75rem',
                color: 'rgba(255, 255, 255, 0.75)',
                fontVariantNumeric: 'tabular-nums'
              }}
            >
              <span>{formatTime(currentTime)}</span>

              <button
                type="button"
                onClick={openAudioEffects}
                style={{
                  padding: '3px 10px',
                  borderRadius: '9999px',
                  backgroundColor: 'rgba(255, 255, 255, 0.12)',
                  border: '1px solid rgba(255, 255, 255, 0.14)',
                  color: 'rgba(255, 255, 255, 0.9)',
                  fontSize: '0.67rem',
                  fontWeight: 700,
                  letterSpacing: '0.05em',
                  display: 'inline-flex',
                  alignItems: 'center',
                  gap: '5px'
                }}
                title="Open Equalizer, Speed & Sleep Timer"
              >
                <SlidersHorizontal size={11} />
                <span>{audioStatusLabel}</span>
              </button>

              <span>{formatTime(duration)}</span>
            </div>
          </div>

          {/* Sculptural Transport Controls (Material / Apple Inspired) */}
          <div
            className="fullscreen-player-controls"
            style={{
              display: 'flex',
              alignItems: 'center',
              justifyContent: 'space-between',
              padding: '0 4px'
            }}
          >
            <button
              type="button"
              onClick={toggleShuffle}
              style={{
                color: shuffle ? '#ffffff' : 'rgba(255, 255, 255, 0.45)',
                padding: '10px',
                display: 'flex',
                alignItems: 'center'
              }}
              title={shuffle ? 'Disable Shuffle' : 'Enable Shuffle'}
            >
              <Shuffle size={20} />
            </button>

            <button
              type="button"
              onClick={prevTrack}
              style={{
                width: '54px',
                height: '54px',
                borderRadius: '18px',
                backgroundColor: 'rgba(255, 255, 255, 0.1)',
                color: '#ffffff',
                display: 'flex',
                alignItems: 'center',
                justifyContent: 'center'
              }}
              title="Previous Track"
            >
              <SkipBack size={24} fill="currentColor" />
            </button>

            <button
              type="button"
              onClick={togglePlay}
              style={{
                width: '70px',
                height: '70px',
                borderRadius: '24px',
                backgroundColor: '#ffffff',
                color: '#09090d',
                display: 'flex',
                alignItems: 'center',
                justifyContent: 'center',
                boxShadow: '0 12px 30px rgba(0, 0, 0, 0.45)',
                transition: 'transform var(--transition-fast)'
              }}
              title={isPlaying ? 'Pause' : 'Play'}
            >
              {isPlaying ? (
                <Pause size={29} fill="currentColor" />
              ) : (
                <Play size={29} fill="currentColor" style={{ marginLeft: '3px' }} />
              )}
            </button>

            <button
              type="button"
              onClick={nextTrack}
              style={{
                width: '54px',
                height: '54px',
                borderRadius: '18px',
                backgroundColor: 'rgba(255, 255, 255, 0.1)',
                color: '#ffffff',
                display: 'flex',
                alignItems: 'center',
                justifyContent: 'center'
              }}
              title="Next Track"
            >
              <SkipForward size={24} fill="currentColor" />
            </button>

            <button
              type="button"
              onClick={cycleRepeat}
              style={{
                color: repeatMode !== 'off' ? '#ffffff' : 'rgba(255, 255, 255, 0.45)',
                padding: '10px',
                display: 'flex',
                alignItems: 'center'
              }}
              title={`Repeat: ${repeatMode}`}
            >
              {repeatMode === 'one' ? <Repeat1 size={20} /> : <Repeat size={20} />}
            </button>
          </div>

          {/* Bottom Utility Pill & Lyrics Preview in Song Mode */}
          {playerTab === 'song' && (
            <>
              <div
                style={{
                  display: 'flex',
                  alignItems: 'center',
                  justifyContent: 'space-between',
                  padding: '10px 14px',
                  borderRadius: '9999px',
                  backgroundColor: 'rgba(255, 255, 255, 0.08)',
                  border: '1px solid rgba(255, 255, 255, 0.12)',
                  gap: '10px',
                  flexWrap: 'wrap'
                }}
              >
                <div style={{ display: 'flex', alignItems: 'center', gap: '6px' }}>
                  <button
                    type="button"
                    onClick={toggleAutoplay}
                    aria-label={`Autoplay ${autoplayEnabled ? 'on' : 'off'}`}
                    style={{
                      display: 'inline-flex',
                      alignItems: 'center',
                      gap: '5px',
                      color: autoplayEnabled ? '#ffffff' : 'rgba(255, 255, 255, 0.55)',
                      backgroundColor: autoplayEnabled ? 'rgba(255, 255, 255, 0.14)' : 'transparent',
                      fontSize: '0.76rem',
                      fontWeight: 700,
                      padding: '5px 10px',
                      borderRadius: '9999px'
                    }}
                  >
                    <Sparkles size={13} />
                    <span>Autoplay</span>
                  </button>

                  <button
                    type="button"
                    onClick={openAudioEffects}
                    style={{
                      display: 'inline-flex',
                      alignItems: 'center',
                      gap: '5px',
                      color: 'rgba(255, 255, 255, 0.85)',
                      fontSize: '0.76rem',
                      fontWeight: 650,
                      padding: '5px 10px',
                      borderRadius: '9999px'
                    }}
                  >
                    <SlidersHorizontal size={13} />
                    <span>Audio &amp; EQ</span>
                  </button>
                </div>

                <div style={{ display: 'flex', alignItems: 'center', gap: '8px' }}>
                  <button
                    type="button"
                    onClick={toggleMute}
                    style={{ color: 'rgba(255, 255, 255, 0.8)', display: 'flex' }}
                    title={isMuted || volume === 0 ? 'Unmute' : 'Mute'}
                  >
                    {isMuted || volume === 0 ? <VolumeX size={16} /> : <Volume2 size={16} />}
                  </button>
                  <input
                    type="range"
                    min={0}
                    max={100}
                    value={isMuted ? 0 : volume}
                    onChange={(e) => setVolumeLevel(e.target.value)}
                    className="player-volume-slider"
                    style={{
                      width: '76px',
                      cursor: 'pointer',
                      background: `linear-gradient(to right, #ffffff 0%, #ffffff ${isMuted ? 0 : volume}%, rgba(255,255,255,0.22) ${isMuted ? 0 : volume}%, rgba(255,255,255,0.22) 100%)`
                    }}
                  />
                </div>
              </div>

              <LyricsPreview
                lyricsData={lyricsData}
                lyricsLoading={lyricsLoading}
                activeLyricIndex={activeLyricIndex}
                seekTo={seekTo}
                onOpenAmbient={() => setIsAmbientOpen(true)}
              />
            </>
          )}
        </div>
      </div>

      <AmbientMode
        isOpen={isAmbientOpen}
        onClose={() => setIsAmbientOpen(false)}
      />
    </>
  );
}
