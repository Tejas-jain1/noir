import React, { useState, useEffect, useCallback, useMemo } from 'react';
import { usePlayer } from '../context/PlayerContext';
import { useLibrary } from '../context/LibraryContext';
import { saavnApi } from '../services/saavnApi';
import {
  getHomeRecommendations,
  rotateHomeSession,
  clearHomeFeedCache
} from '../services/homeRecommendations';
import MusicCard from '../components/MusicCard';
import {
  getTrackFallbackArtwork,
  getArtistFallbackAvatar,
  handleArtworkError
} from '../services/artworkUtils';
import {
  Play,
  Pause,
  Sparkles,
  ChevronRight,
  Heart,
  RotateCw,
  AlertCircle
} from 'lucide-react';
import { useNavigate } from 'react-router-dom';

const HOME_MOOD_CHIPS = [
  { id: 'for-you', label: 'For You', query: '' },
  { id: 'workout', label: 'Workout', query: 'workout high energy pump hits' },
  { id: 'relax', label: 'Relax', query: 'lofi chill relaxing acoustic' },
  { id: 'energize', label: 'Energize', query: 'upbeat party dance chartbusters' },
  { id: 'focus', label: 'Focus', query: 'deep focus instrumental lofi beats' },
  { id: 'feel-good', label: 'Feel Good', query: 'happy feel good pop hits' }
];

function EchoSectionHeader({ art, eyebrow, title, actionLabel, onAction }) {
  return (
    <div className="echo-section-header">
      <div className="echo-section-title-group">
        {art && (
          <img
            src={art}
            alt=""
            className="echo-section-micro-art"
            loading="lazy"
          />
        )}
        <div style={{ minWidth: 0 }}>
          {eyebrow && <span className="echo-section-eyebrow">{eyebrow}</span>}
          <h2 className="echo-section-title">{title}</h2>
        </div>
      </div>

      {actionLabel && onAction && (
        <button
          type="button"
          onClick={onAction}
          className="echo-chip"
          style={{ padding: '6px 12px', fontSize: '0.76rem' }}
        >
          <span>{actionLabel}</span>
          <ChevronRight size={14} />
        </button>
      )}
    </div>
  );
}

export default function Home({ onOpenAddToPlaylist }) {
  const { playTrack, currentTrack, isPlaying, togglePlay } = usePlayer();
  const {
    user,
    isLiked,
    toggleLike,
    userPreferences,
    likedSongs,
    recentlyPlayed,
    libraryOwnerId
  } = useLibrary();
  const navigate = useNavigate();

  const [feedData, setFeedData] = useState(null);
  const [loading, setLoading] = useState(true);
  const [isRefreshing, setIsRefreshing] = useState(false);
  const [error, setError] = useState(null);
  const [loadingArtist, setLoadingArtist] = useState(null);

  const [activeMood, setActiveMood] = useState('for-you');
  const [moodTracks, setMoodTracks] = useState([]);
  const [moodLoading, setMoodLoading] = useState(false);

  const activeUserId = user?.id || libraryOwnerId || 'guest';

  const loadHomeFeed = useCallback(async (forceRefresh = false) => {
    try {
      if (forceRefresh) setIsRefreshing(true);
      else setLoading(true);
      setError(null);

      const data = await getHomeRecommendations({
        userId: activeUserId,
        userPreferences,
        likedSongs,
        recentlyPlayed,
        forceRefresh
      });

      setFeedData(data);
    } catch (err) {
      console.warn('Failed to load Home recommendations:', err);
      setError('Unable to load music recommendations. Please check your network.');
    } finally {
      setLoading(false);
      setIsRefreshing(false);
    }
  }, [activeUserId, userPreferences, likedSongs, recentlyPlayed]);

  useEffect(() => {
    loadHomeFeed(false);
  }, [loadHomeFeed]);

  const handleRefresh = useCallback(() => {
    rotateHomeSession();
    clearHomeFeedCache(activeUserId);
    loadHomeFeed(true);
  }, [activeUserId, loadHomeFeed]);

  const handleMoodSelect = async (chip) => {
    setActiveMood(chip.id);
    if (!chip.query) {
      setMoodTracks([]);
      return;
    }
    setMoodLoading(true);
    try {
      const res = await saavnApi.search(chip.query, { page: 1 });
      setMoodTracks((res?.results || []).slice(0, 12));
    } catch {
      setMoodTracks([]);
    } finally {
      setMoodLoading(false);
    }
  };

  const handlePlayArtist = useCallback(async (artist) => {
    if (!artist?.name) return;
    try {
      setLoadingArtist(artist.name);
      const res = await saavnApi.search(`${artist.name} hits`);
      if (res?.results && res.results.length > 0) {
        playTrack(res.results[0], res.results);
      } else {
        navigate(`/artist/${encodeURIComponent(artist.name)}`);
      }
    } catch (err) {
      console.warn('Failed to play artist songs:', err);
      navigate(`/artist/${encodeURIComponent(artist.name)}`);
    } finally {
      setLoadingArtist(null);
    }
  }, [navigate, playTrack]);

  const trendingTracks = feedData?.trendingTracks || [];
  const newReleases = feedData?.newReleases || [];
  const recommendedTracks = feedData?.recommendedTracks || [];
  const popularArtists = feedData?.popularArtists || [];
  const heroTrack = feedData?.heroTrack || recommendedTracks[0] || trendingTracks[0] || null;

  // Build up to 5 showcase hero slides for Echo-style peeking carousel
  const heroSlides = useMemo(() => {
    const pool = [heroTrack, ...recommendedTracks, ...trendingTracks].filter(Boolean);
    const unique = [];
    const seen = new Set();
    for (const item of pool) {
      if (!seen.has(item.id)) {
        seen.add(item.id);
        unique.push(item);
      }
      if (unique.length >= 5) break;
    }
    return unique;
  }, [heroTrack, recommendedTracks, trendingTracks]);

  const recommendationSubtitle = useMemo(() => {
    if (userPreferences?.artists?.length > 0 && userPreferences?.genres?.length > 0) {
      return `${userPreferences.artists[0]} & ${userPreferences.genres[0]}`;
    }
    if (userPreferences?.artists?.length > 0) {
      return `Inspired by ${userPreferences.artists[0]}`;
    }
    if (userPreferences?.genres?.length > 0) {
      return `Tuned to ${userPreferences.genres[0]}`;
    }
    if (likedSongs?.length > 0) {
      return 'Curated from your liked vibe';
    }
    return 'Picked for your listening session';
  }, [userPreferences, likedSongs]);

  const renderCardSkeletons = (count = 5) => (
    <div
      className="mobile-cards-grid"
      style={{
        display: 'grid',
        gridTemplateColumns: 'repeat(auto-fill, minmax(175px, 1fr))',
        gap: '14px'
      }}
    >
      {Array.from({ length: count }).map((_, i) => (
        <div
          key={i}
          style={{
            backgroundColor: 'var(--bg-card)',
            borderRadius: 'var(--radius-xl)',
            padding: '11px',
            border: '1px solid var(--border-subtle)',
            display: 'flex',
            flexDirection: 'column',
            gap: '10px'
          }}
        >
          <div className="explore-skeleton-art" style={{ borderRadius: 'var(--radius-md)' }} />
          <div className="explore-skeleton-line" />
          <div className="explore-skeleton-line short" />
        </div>
      ))}
    </div>
  );

  const activeMoodChip = HOME_MOOD_CHIPS.find((c) => c.id === activeMood);

  return (
    <div className="page-container" style={{ gap: '28px' }}>
      {/* 1. Echo Bold Display Header */}
      <div className="echo-page-header">
        <div className="echo-page-title-wrap">
          <span className="echo-page-eyebrow">
            {user ? `Welcome back, ${user.user_metadata?.display_name || user.email?.split('@')[0]}` : 'NOIR Soundscape'}
          </span>
          <h1 className="echo-page-title">
            {user ? 'Listen Now' : 'Discover Music'}
          </h1>
        </div>

        <button
          type="button"
          onClick={handleRefresh}
          disabled={isRefreshing || loading}
          className="echo-chip"
          style={{ padding: '9px 16px', color: 'var(--text-primary)' }}
          title="Refresh recommendations & rotate feed"
        >
          <RotateCw
            size={14}
            style={{
              animation: isRefreshing ? 'spin 1s linear infinite' : 'none'
            }}
          />
          <span>{isRefreshing ? 'Refreshing...' : 'Discover Fresh'}</span>
        </button>
      </div>

      {/* 2. Echo Mood Filter Chips Strip */}
      <div className="echo-chip-row" aria-label="Mood filters">
        {HOME_MOOD_CHIPS.map((chip) => {
          const selected = activeMood === chip.id;
          return (
            <button
              key={chip.id}
              type="button"
              onClick={() => handleMoodSelect(chip)}
              className={`echo-chip ${selected ? 'active' : ''}`}
            >
              {chip.id === 'for-you' && <Sparkles size={13} />}
              <span>{chip.label}</span>
            </button>
          );
        })}
      </div>

      {/* Error State Banner */}
      {error && (
        <div
          role="alert"
          className="echo-settings-group"
          style={{
            display: 'flex',
            alignItems: 'center',
            justifyContent: 'space-between',
            padding: '14px 18px',
            borderColor: 'rgba(239, 68, 68, 0.3)',
            backgroundColor: 'rgba(239, 68, 68, 0.08)',
            gap: '12px'
          }}
        >
          <div style={{ display: 'flex', alignItems: 'center', gap: '10px' }}>
            <AlertCircle size={18} style={{ color: '#ef4444', flexShrink: 0 }} />
            <span style={{ fontSize: '0.86rem', fontWeight: 500 }}>{error}</span>
          </div>
          <button
            type="button"
            onClick={() => loadHomeFeed(true)}
            className="echo-chip"
          >
            Retry
          </button>
        </div>
      )}

      {/* Optional Active Mood Shelf */}
      {activeMood !== 'for-you' && (
        <section>
          <EchoSectionHeader
            eyebrow="Mood Mix"
            title={`${activeMoodChip?.label || 'Selected'} Picks`}
            actionLabel="Show All"
            onAction={() => handleMoodSelect(HOME_MOOD_CHIPS[0])}
          />
          {moodLoading ? (
            renderCardSkeletons(5)
          ) : moodTracks.length > 0 ? (
            <div
              className="mobile-cards-grid"
              style={{
                display: 'grid',
                gridTemplateColumns: 'repeat(auto-fill, minmax(175px, 1fr))',
                gap: '14px'
              }}
            >
              {moodTracks.slice(0, 10).map((track) => (
                <MusicCard
                  key={`mood-${track.id}`}
                  track={track}
                  playQueue={moodTracks}
                  onOpenAddToPlaylist={onOpenAddToPlaylist}
                />
              ))}
            </div>
          ) : (
            <div className="explore-empty">No tracks found for this mood right now.</div>
          )}
        </section>
      )}

      {/* 3. Echo Hero Spotlight Carousel (matching Home.png peeking hero cards) */}
      {loading && heroSlides.length === 0 ? (
        <div
          style={{
            minHeight: '260px',
            borderRadius: 'var(--radius-2xl)',
            backgroundColor: 'var(--bg-card)',
            border: '1px solid var(--border-subtle)',
            display: 'flex',
            alignItems: 'center',
            justifyContent: 'center',
            gap: '10px',
            color: 'var(--text-muted)'
          }}
        >
          <Sparkles size={20} />
          <span style={{ fontSize: '0.92rem', fontWeight: 600 }}>Loading featured soundscape...</span>
        </div>
      ) : heroSlides.length > 0 ? (
        <section className="echo-hero-carousel" aria-label="Featured spotlight">
          {heroSlides.map((slide, idx) => {
            const slideArt = slide.thumbnail || getTrackFallbackArtwork(slide.title, slide.artist);
            const isSlideCurrent = currentTrack?.id === slide.id;
            const isSlidePlaying = isSlideCurrent && isPlaying;
            const isSlideLiked = isLiked(slide.id);

            return (
              <div
                key={`hero-${slide.id}`}
                className="echo-hero-slide"
                onClick={() => {
                  if (isSlideCurrent) togglePlay();
                  else playTrack(slide, heroSlides);
                }}
              >
                <img
                  src={slideArt}
                  alt={slide.title}
                  className="echo-hero-slide-bg"
                  onError={(e) => handleArtworkError(e, getTrackFallbackArtwork(slide.title, slide.artist))}
                />
                <div className="echo-hero-slide-scrim" />

                {/* Top Badge */}
                <div
                  style={{
                    position: 'relative',
                    zIndex: 2,
                    marginBottom: 'auto',
                    display: 'inline-flex',
                    alignItems: 'center',
                    gap: '6px',
                    padding: '5px 11px',
                    borderRadius: '9999px',
                    backgroundColor: 'rgba(10, 10, 14, 0.52)',
                    backdropFilter: 'blur(12px)',
                    border: '1px solid rgba(255, 255, 255, 0.16)',
                    width: 'fit-content',
                    color: '#ffffff',
                    fontSize: '0.68rem',
                    fontWeight: 700,
                    letterSpacing: '0.07em',
                    textTransform: 'uppercase'
                  }}
                >
                  <Sparkles size={12} style={{ color: '#ed5564' }} />
                  <span>{idx === 0 ? 'Featured Spotlight' : 'Quick Pick'}</span>
                </div>

                {/* Bottom Overlay Title, Artist & Controls */}
                <div className="echo-hero-slide-body">
                  <h2
                    style={{
                      fontFamily: 'var(--font-display)',
                      fontSize: idx === 0 ? 'clamp(1.35rem, 2.8vw, 2rem)' : 'clamp(1.15rem, 2vw, 1.45rem)',
                      fontWeight: 800,
                      margin: 0,
                      lineHeight: 1.12,
                      color: '#ffffff',
                      display: '-webkit-box',
                      WebkitLineClamp: 2,
                      WebkitBoxOrient: 'vertical',
                      overflow: 'hidden'
                    }}
                  >
                    {slide.title}
                  </h2>

                  <p
                    style={{
                      margin: 0,
                      fontSize: '0.88rem',
                      color: 'rgba(255, 255, 255, 0.82)',
                      fontWeight: 600,
                      whiteSpace: 'nowrap',
                      overflow: 'hidden',
                      textOverflow: 'ellipsis'
                    }}
                  >
                    {slide.artist}{slide.album ? ` • ${slide.album}` : ''}
                  </p>

                  <div
                    style={{ display: 'flex', alignItems: 'center', gap: '8px', marginTop: '6px' }}
                    onClick={(e) => e.stopPropagation()}
                  >
                    <button
                      type="button"
                      onClick={() => {
                        if (isSlideCurrent) togglePlay();
                        else {
                          const heroQueue = [slide, ...recommendedTracks, ...trendingTracks].filter(
                            (t, i, arr) => arr.findIndex((x) => x.id === t.id) === i
                          );
                          playTrack(slide, heroQueue);
                        }
                      }}
                      style={{
                        display: 'inline-flex',
                        alignItems: 'center',
                        gap: '7px',
                        padding: '9px 18px',
                        borderRadius: 'var(--radius-full)',
                        backgroundColor: '#ffffff',
                        color: '#09090d',
                        fontWeight: 800,
                        fontSize: '0.82rem',
                        boxShadow: 'var(--shadow-sm)'
                      }}
                    >
                      {isSlidePlaying ? <Pause size={15} fill="currentColor" /> : <Play size={15} fill="currentColor" />}
                      <span>{isSlidePlaying ? 'Pause' : 'Play'}</span>
                    </button>

                    <button
                      type="button"
                      onClick={() => toggleLike(slide)}
                      style={{
                        width: '36px',
                        height: '36px',
                        borderRadius: '50%',
                        backgroundColor: 'rgba(255, 255, 255, 0.18)',
                        backdropFilter: 'blur(10px)',
                        border: '1px solid rgba(255, 255, 255, 0.2)',
                        color: isSlideLiked ? '#ed5564' : '#ffffff',
                        display: 'flex',
                        alignItems: 'center',
                        justifyContent: 'center'
                      }}
                      title={isSlideLiked ? 'Saved' : 'Like'}
                    >
                      <Heart size={16} fill={isSlideLiked ? 'currentColor' : 'none'} />
                    </button>
                  </div>
                </div>
              </div>
            );
          })}
        </section>
      ) : null}

      {/* 4. Trending Now (with Echo Micro-Art Header) */}
      <section>
        <EchoSectionHeader
          art={trendingTracks[0]?.thumbnail}
          eyebrow="Global & Live Charts"
          title="Trending Now"
          actionLabel="Explore All"
          onAction={() => navigate('/explore')}
        />

        {loading && trendingTracks.length === 0 ? (
          renderCardSkeletons(5)
        ) : (
          <div
            className="mobile-cards-grid"
            style={{
              display: 'grid',
              gridTemplateColumns: 'repeat(auto-fill, minmax(175px, 1fr))',
              gap: '14px'
            }}
          >
            {trendingTracks.slice(0, 10).map((track) => (
              <MusicCard
                key={track.id}
                track={track}
                playQueue={trendingTracks}
                onOpenAddToPlaylist={onOpenAddToPlaylist}
              />
            ))}
          </div>
        )}
      </section>

      {/* 5. New Releases */}
      <section>
        <EchoSectionHeader
          art={newReleases[0]?.thumbnail}
          eyebrow="Fresh Drops & Singles"
          title="New Releases"
        />

        {loading && newReleases.length === 0 ? (
          renderCardSkeletons(5)
        ) : (
          <div
            className="mobile-cards-grid"
            style={{
              display: 'grid',
              gridTemplateColumns: 'repeat(auto-fill, minmax(175px, 1fr))',
              gap: '14px'
            }}
          >
            {newReleases.slice(0, 10).map((track) => (
              <MusicCard
                key={track.id}
                track={track}
                playQueue={newReleases}
                onOpenAddToPlaylist={onOpenAddToPlaylist}
              />
            ))}
          </div>
        )}
      </section>

      {/* 6. Recommended For You */}
      <section>
        <EchoSectionHeader
          art={recommendedTracks[0]?.thumbnail}
          eyebrow={recommendationSubtitle}
          title="Recommended For You"
        />

        {loading && recommendedTracks.length === 0 ? (
          renderCardSkeletons(5)
        ) : (
          <div
            className="mobile-cards-grid"
            style={{
              display: 'grid',
              gridTemplateColumns: 'repeat(auto-fill, minmax(175px, 1fr))',
              gap: '14px'
            }}
          >
            {recommendedTracks.slice(0, 10).map((track) => (
              <MusicCard
                key={track.id}
                track={track}
                playQueue={recommendedTracks}
                onOpenAddToPlaylist={onOpenAddToPlaylist}
              />
            ))}
          </div>
        )}
      </section>

      {/* 7. Popular Artists */}
      <section>
        <EchoSectionHeader
          eyebrow="Curated Creators"
          title="Popular Artists"
        />

        {loading && popularArtists.length === 0 ? (
          <div
            className="artists-grid"
            style={{
              display: 'grid',
              gridTemplateColumns: 'repeat(auto-fill, minmax(136px, 1fr))',
              gap: '12px'
            }}
          >
            {Array.from({ length: 8 }).map((_, i) => (
              <div
                key={i}
                style={{
                  backgroundColor: 'var(--bg-card)',
                  borderRadius: 'var(--radius-xl)',
                  padding: '14px',
                  border: '1px solid var(--border-subtle)',
                  display: 'flex',
                  flexDirection: 'column',
                  alignItems: 'center',
                  gap: '8px'
                }}
              >
                <div style={{ width: '82px', height: '82px', borderRadius: '50%', backgroundColor: 'var(--bg-surface)' }} />
                <div style={{ height: '12px', width: '64%', backgroundColor: 'var(--bg-surface)', borderRadius: '4px' }} />
                <div style={{ height: '10px', width: '42%', backgroundColor: 'var(--bg-surface)', borderRadius: '4px' }} />
              </div>
            ))}
          </div>
        ) : (
          <div
            className="artists-grid"
            style={{
              display: 'grid',
              gridTemplateColumns: 'repeat(auto-fill, minmax(136px, 1fr))',
              gap: '12px'
            }}
          >
            {popularArtists.map((artist) => {
              const isThisArtistLoading = loadingArtist === artist.name;
              return (
                <div
                  key={artist.id || artist.name}
                  className="artist-card"
                  onClick={() => navigate(`/artist/${encodeURIComponent(artist.name)}`)}
                  style={{
                    backgroundColor: 'var(--bg-card)',
                    borderRadius: 'var(--radius-xl)',
                    padding: '14px 12px',
                    border: '1px solid var(--border-subtle)',
                    display: 'flex',
                    flexDirection: 'column',
                    alignItems: 'center',
                    textAlign: 'center',
                    cursor: 'pointer',
                    position: 'relative',
                    transition: 'transform var(--transition-fast), border-color var(--transition-fast), background var(--transition-fast)'
                  }}
                >
                  <div style={{ position: 'relative', width: '86px', height: '86px', marginBottom: '10px' }}>
                    <img
                      src={artist.image || getArtistFallbackAvatar(artist.name)}
                      alt={artist.name}
                      onError={(e) => handleArtworkError(e, getArtistFallbackAvatar(artist.name))}
                      style={{
                        width: '86px',
                        height: '86px',
                        borderRadius: '50%',
                        objectFit: 'cover',
                        boxShadow: 'var(--shadow-sm)',
                        border: '1px solid var(--border-subtle)'
                      }}
                    />

                    <button
                      type="button"
                      onClick={(e) => {
                        e.stopPropagation();
                        handlePlayArtist(artist);
                      }}
                      disabled={isThisArtistLoading}
                      title={`Play ${artist.name}`}
                      style={{
                        position: 'absolute',
                        bottom: 0,
                        right: 0,
                        width: '30px',
                        height: '30px',
                        borderRadius: '50%',
                        backgroundColor: 'var(--accent-solid)',
                        color: 'var(--accent-text)',
                        display: 'flex',
                        alignItems: 'center',
                        justifyContent: 'center',
                        boxShadow: 'var(--shadow-sm)',
                        cursor: 'pointer'
                      }}
                    >
                      {isThisArtistLoading ? (
                        <RotateCw size={13} style={{ animation: 'spin 1s linear infinite' }} />
                      ) : (
                        <Play size={13} fill="currentColor" style={{ marginLeft: '1px' }} />
                      )}
                    </button>
                  </div>

                  <h4
                    style={{
                      fontSize: '0.86rem',
                      fontWeight: 700,
                      margin: '0 0 2px',
                      width: '100%',
                      whiteSpace: 'nowrap',
                      overflow: 'hidden',
                      textOverflow: 'ellipsis'
                    }}
                  >
                    {artist.name}
                  </h4>
                  <span style={{ fontSize: '0.72rem', color: 'var(--text-muted)' }}>
                    {artist.monthlyListeners || 'Artist'}
                  </span>
                </div>
              );
            })}
          </div>
        )}
      </section>

      {/* 8. Recently Played */}
      <section>
        <EchoSectionHeader
          art={recentlyPlayed?.[0]?.thumbnail}
          eyebrow="Jump Back In"
          title="Recently Played"
          actionLabel={recentlyPlayed?.length > 0 ? 'View All' : null}
          onAction={() => navigate('/recent')}
        />

        {recentlyPlayed && recentlyPlayed.length > 0 ? (
          <div
            className="mobile-cards-grid"
            style={{
              display: 'grid',
              gridTemplateColumns: 'repeat(auto-fill, minmax(175px, 1fr))',
              gap: '14px'
            }}
          >
            {recentlyPlayed.slice(0, 10).map((track) => (
              <MusicCard
                key={track.id}
                track={track}
                playQueue={recentlyPlayed}
                onOpenAddToPlaylist={onOpenAddToPlaylist}
              />
            ))}
          </div>
        ) : (
          <div
            className="echo-settings-group"
            style={{
              padding: '28px 20px',
              textAlign: 'center',
              color: 'var(--text-muted)',
              fontSize: '0.86rem'
            }}
          >
            No recently played tracks yet. Play any song above to start your history.
          </div>
        )}
      </section>
    </div>
  );
}
