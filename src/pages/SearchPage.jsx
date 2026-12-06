import React, { useState, useEffect, useRef, useMemo } from 'react';
import { useSearchParams, useNavigate } from 'react-router-dom';
import { usePlayer } from '../context/PlayerContext';
import { useLibrary } from '../context/LibraryContext';
import { saavnApi, youtubeApi } from '../services/saavnApi';
import { storage } from '../services/storage';
import { createSingleTrackQueue } from '../services/playbackUtils';
import TrackList from '../components/TrackList';
import SearchSuggestions from '../components/SearchSuggestions';
import EchoSectionHeader from '../components/EchoSectionHeader';
import { importAndStreamSpotify, isSpotifyUrl } from '../services/spotifyImport';
import { getTrackFallbackArtwork, handleArtworkError } from '../services/artworkUtils';
import { FEATURED_ARTISTS_POOL } from '../services/homeRecommendations';
import {
  Search,
  Loader2,
  Play,
  Shuffle,
  Music,
  PlusCircle,
  CheckCircle2,
  ArrowLeft,
  X,
  Compass,
  Clock,
  AlertCircle,
  RotateCw
} from 'lucide-react';

// Preserves the existing Browse Genres & Vibes section styling, images, gradients, and layout
const BROWSE_CATEGORIES = [
  { id: 'hits', label: 'Top Hits', query: 'top hindi hits', useTrending: true, subtitle: 'Popular and trending tracks charting right now', gradient: 'linear-gradient(125deg, #d97706 0%, #f59e0b 100%)' },
  { id: 'bollywood', label: 'Bollywood', query: 'bollywood hits', subtitle: 'Iconic & latest Hindi cinema soundtracks', gradient: 'linear-gradient(125deg, #be123c 0%, #f43f5e 100%)' },
  { id: 'punjabi', label: 'Punjabi Party', query: 'punjabi party hits', subtitle: 'High-energy Punjabi club & Bhangra anthems', gradient: 'linear-gradient(125deg, #7c3aed 0%, #a855f7 100%)' },
  { id: 'lofi', label: 'Lo-Fi & Chill', query: 'lofi chill hindi', subtitle: 'Laid-back lo-fi remixes and chill instrumentals', gradient: 'linear-gradient(125deg, #059669 0%, #10b981 100%)' },
  { id: 'hiphop', label: 'Hip-Hop', query: 'hip hop rap hits', subtitle: 'Hard-hitting hip-hop bars, rap & trap tracks', gradient: 'linear-gradient(125deg, #1d4ed8 0%, #3b82f6 100%)' },
  { id: 'pop', label: 'Pop', query: 'english pop hits', subtitle: 'Chart-topping pop hits and global earworms', gradient: 'linear-gradient(125deg, #db2777 0%, #ec4899 100%)' },
  { id: 'romantic', label: 'Romantic', query: 'bollywood romantic songs', subtitle: 'Heartfelt melodies and soulful love songs', gradient: 'linear-gradient(125deg, #9333ea 0%, #ec4899 100%)' },
  { id: 'workout', label: 'Workout', query: 'punjabi workout gym hits', subtitle: 'Upbeat pump-up tracks to power your session', gradient: 'linear-gradient(125deg, #c2410c 0%, #f97316 100%)' }
];

// Session cache for instant state restoration when navigating back from Artist / Album pages
const genreResultsCache = new Map();

export default function SearchPage({ onOpenAddToPlaylist, onOpenSpotifyImport }) {
  const [searchParams, setSearchParams] = useSearchParams();
  const navigate = useNavigate();

  const initialQuery = searchParams.get('q') || '';
  const activeGenreId = searchParams.get('genre') || '';

  const activeCategory = useMemo(
    () => BROWSE_CATEGORIES.find((cat) => cat.id === activeGenreId) || null,
    [activeGenreId]
  );

  const [query, setQuery] = useState(initialQuery);
  const [results, setResults] = useState([]);
  const [loading, setLoading] = useState(false);
  const [searchError, setSearchError] = useState('');
  const [page, setPage] = useState(1);
  const [hasMore, setHasMore] = useState(false);
  const [loadingMore, setLoadingMore] = useState(false);

  const [recentTracks, setRecentTracks] = useState(() => storage.getRecentSearchTracks());
  const [suggestions, setSuggestions] = useState(null);
  const [isDropdownOpen, setIsDropdownOpen] = useState(false);
  const [isSuggestLoading, setIsSuggestLoading] = useState(false);
  const [recentSearches, setRecentSearches] = useState(() => storage.getRecentSearches());

  const { playTrack, currentTrack, isPlaying, togglePlay, toggleShuffle } = usePlayer();
  const { userPreferences, likedSongs, isLiked, toggleLike, importSpotifyPlaylist, setPlaylists, showToast, user } = useLibrary();

  const debounceSuggestTimerRef = useRef(null);
  const suggestRequestIdRef = useRef(0);
  const searchRequestIdRef = useRef(0);

  const effectiveSearchTerm = activeCategory ? activeCategory.query : query.trim();
  const hasActiveView = Boolean(activeCategory || query.trim());

  const handleSpotifyAutoImport = async (rawUrl) => {
    try {
      showToast?.('Detected Spotify link! Importing...', 'info', 3000);
      await importAndStreamSpotify(rawUrl, {
        playTrack,
        importSpotifyPlaylist,
        setPlaylists,
        showToast,
        navigate,
        user
      });
    } catch (err) {
      console.warn('Auto-import failed, opening import modal:', err);
      onOpenSpotifyImport?.(rawUrl);
    }
  };

  useEffect(() => {
    const q = searchParams.get('q') || '';
    setQuery(q);
  }, [searchParams]);

  useEffect(() => {
    if (recentTracks.length === 0) {
      youtubeApi.getTrending().then((trending) => {
        if (Array.isArray(trending) && trending.length > 0) {
          const initial = trending.slice(0, 10);
          setRecentTracks(initial);
          initial.forEach(t => storage.addRecentSearchTrack(t));
        }
      }).catch(() => {});
    }
  }, [recentTracks.length]);

  const personalizeTracks = (tracks, activeQuery = '') => {
    if (!Array.isArray(tracks) || tracks.length === 0) return [];

    const q = (activeQuery || '').trim().toLowerCase();
    const qTokens = q.split(/\s+/).filter(Boolean);

    const prefArtists = (userPreferences?.artists || []).map(a => a.toLowerCase());
    const prefGenres = (userPreferences?.genres || []).map(g => g.toLowerCase().replace(/[^a-z0-9]/g, ''));
    const likedArtistNames = (likedSongs || []).map(t => (t.artist || '').toLowerCase());

    return [...tracks].sort((a, b) => {
      let scoreA = 0;
      let scoreB = 0;

      const artistA = (a.artist || '').toLowerCase();
      const artistB = (b.artist || '').toLowerCase();
      const titleA = (a.title || '').toLowerCase();
      const titleB = (b.title || '').toLowerCase();
      const albumA = (a.album || '').toLowerCase();
      const albumB = (b.album || '').toLowerCase();

      if (q) {
        if (titleA === q) scoreA += 100;
        else if (titleA.startsWith(q)) scoreA += 70;
        else if (titleA.includes(q)) scoreA += 40;

        if (titleB === q) scoreB += 100;
        else if (titleB.startsWith(q)) scoreB += 70;
        else if (titleB.includes(q)) scoreB += 40;

        const primaryArtistA = artistA.split(',')[0].trim();
        const primaryArtistB = artistB.split(',')[0].trim();
        if (artistA === q || primaryArtistA === q) scoreA += 85;
        else if (artistA.startsWith(q)) scoreA += 60;
        else if (artistA.includes(q)) scoreA += 45;

        if (artistB === q || primaryArtistB === q) scoreB += 85;
        else if (artistB.startsWith(q)) scoreB += 60;
        else if (artistB.includes(q)) scoreB += 45;

        if (albumA.includes(q)) scoreA += 15;
        if (albumB.includes(q)) scoreB += 15;

        if (qTokens.length > 1) {
          const matchedA = qTokens.filter(t => titleA.includes(t) || artistA.includes(t)).length;
          const matchedB = qTokens.filter(t => titleB.includes(t) || artistB.includes(t)).length;
          scoreA += (matchedA / qTokens.length) * 25;
          scoreB += (matchedB / qTokens.length) * 25;
        }

        const compilationTerms = ['best of', 'compilation', 'hits of', 'greatest hits', 'collection', 'vol.', 'volume', 'mashup'];
        const isCompA = compilationTerms.some(term => albumA.includes(term));
        const isCompB = compilationTerms.some(term => albumB.includes(term));
        if (isCompA && !isCompB) scoreA -= 20;
        if (isCompB && !isCompA) scoreB -= 20;
      }

      if (prefArtists.some(pa => artistA.includes(pa))) scoreA += 8;
      if (prefArtists.some(pb => artistB.includes(pb))) scoreB += 8;

      if (likedArtistNames.some(la => artistA.includes(la))) scoreA += 5;
      if (likedArtistNames.some(lb => artistB.includes(lb))) scoreB += 5;

      prefGenres.forEach(genre => {
        if (titleA.includes(genre) || albumA.includes(genre)) scoreA += 3;
        if (titleB.includes(genre) || albumB.includes(genre)) scoreB += 3;
      });

      return scoreB - scoreA;
    });
  };

  // Unified fetch helper used for both Browse Genres & Vibes cards and text search
  const executeDiscoveryFetch = async ({ category = null, rawQuery = '', requestedPage = 1, skipCache = false } = {}) => {
    const cacheKey = category ? `genre:${category.id}` : `q:${rawQuery.trim().toLowerCase()}`;
    if (requestedPage === 1 && !skipCache && genreResultsCache.has(cacheKey)) {
      const cached = genreResultsCache.get(cacheKey);
      setResults(cached.results);
      setHasMore(cached.hasMore);
      setPage(1);
      setLoading(false);
      setSearchError('');
      return;
    }

    const reqId = ++searchRequestIdRef.current;
    if (requestedPage === 1) {
      setLoading(true);
      setSearchError('');
      setPage(1);
    }

    try {
      let data = null;
      if (category?.useTrending) {
        data = await saavnApi.getTrending({ page: requestedPage, forceRefresh: skipCache });
        if (!data || !Array.isArray(data.results) || data.results.length === 0) {
          data = await saavnApi.search(category.query, { page: requestedPage, forceRefresh: skipCache });
        }
      } else {
        const term = category ? category.query : rawQuery.trim();
        data = await saavnApi.search(term, { page: requestedPage, forceRefresh: skipCache });
      }

      if (searchRequestIdRef.current !== reqId) return;

      const rawList = Array.isArray(data?.results) ? data.results.filter(t => t && t.title) : [];
      const sorted = category?.useTrending
        ? rawList
        : personalizeTracks(rawList, category ? category.query : rawQuery.trim());

      if (requestedPage === 1) {
        setResults(sorted);
        setHasMore(Boolean(data?.hasMore));
        if (sorted.length > 0) {
          genreResultsCache.set(cacheKey, { results: sorted, hasMore: Boolean(data?.hasMore) });
        }
      } else {
        setResults(prev => {
          const existingIds = new Set(prev.map(t => t.id));
          const uniqueNew = sorted.filter(t => !existingIds.has(t.id));
          return [...prev, ...uniqueNew];
        });
        setPage(requestedPage);
        setHasMore(Boolean(data?.hasMore) && sorted.length > 0);
      }
    } catch (err) {
      if (searchRequestIdRef.current !== reqId) return;
      console.error('Search / Genre discovery error:', err);
      if (requestedPage === 1) {
        setResults([]);
        setSearchError('Unable to load songs right now. Please check your connection and try again.');
      }
      setHasMore(false);
    } finally {
      if (searchRequestIdRef.current === reqId) {
        setLoading(false);
        setLoadingMore(false);
      }
    }
  };

  useEffect(() => {
    // Handles unknown ?genre=<id> gracefully without crashing
    if (activeGenreId && !activeCategory) {
      setResults([]);
      setLoading(false);
      setHasMore(false);
      setSearchError('');
      return;
    }

    if (!activeCategory && !query.trim()) {
      searchRequestIdRef.current += 1;
      setResults([]);
      setLoading(false);
      setHasMore(false);
      setSearchError('');
      setPage(1);
      return;
    }

    if (activeCategory) {
      executeDiscoveryFetch({ category: activeCategory, requestedPage: 1 });
      return undefined;
    }

    const handler = setTimeout(() => {
      executeDiscoveryFetch({ rawQuery: query.trim(), requestedPage: 1 });
    }, 280);

    return () => clearTimeout(handler);
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [activeGenreId, activeCategory, query]);

  const handleLoadMore = () => {
    if (loadingMore || !hasMore || !effectiveSearchTerm) return;
    setLoadingMore(true);
    executeDiscoveryFetch({
      category: activeCategory,
      rawQuery: query.trim(),
      requestedPage: page + 1
    });
  };

  useEffect(() => {
    const trimmed = query.trim();
    if (!trimmed || activeCategory) {
      suggestRequestIdRef.current += 1;
      setSuggestions(null);
      setIsSuggestLoading(false);
      return;
    }

    setIsSuggestLoading(true);
    if (debounceSuggestTimerRef.current) clearTimeout(debounceSuggestTimerRef.current);

    const requestId = ++suggestRequestIdRef.current;

    debounceSuggestTimerRef.current = setTimeout(async () => {
      try {
        const data = await saavnApi.getAutocomplete(trimmed);
        if (suggestRequestIdRef.current === requestId) {
          setSuggestions(data);
        }
      } catch (err) {
        if (suggestRequestIdRef.current === requestId) {
          console.warn('Autocomplete fetch error:', err);
        }
      } finally {
        if (suggestRequestIdRef.current === requestId) {
          setIsSuggestLoading(false);
        }
      }
    }, 200);

    return () => {
      if (debounceSuggestTimerRef.current) clearTimeout(debounceSuggestTimerRef.current);
    };
  }, [query, activeCategory]);

  const handleInputChange = (e) => {
    const val = e.target.value;
    if (isSpotifyUrl(val)) {
      setQuery('');
      setSearchParams({});
      setIsDropdownOpen(false);
      handleSpotifyAutoImport(val.trim());
      return;
    }
    setQuery(val);
    setIsDropdownOpen(true);
    if (val.trim()) {
      setSearchParams({ q: val });
    } else {
      setSearchParams({});
    }
  };

  const handleSuggestionClick = (s) => {
    setQuery(s);
    setSearchParams({ q: s });
    storage.addRecentSearch(s);
    setRecentSearches(storage.getRecentSearches());
    setIsDropdownOpen(false);
  };

  const handleGenreSelect = (category) => {
    if (!category?.id) return;
    setIsDropdownOpen(false);
    setQuery('');
    setSearchParams({ genre: category.id });
  };

  const handleClearToBrowse = () => {
    setQuery('');
    setSearchParams({});
    setResults([]);
    setSearchError('');
    setSuggestions(null);
  };

  const handleSelectSongFromDropdown = async (song) => {
    setIsDropdownOpen(false);
    if (!song) return;

    storage.addRecentSearch(song.title);
    setRecentSearches(storage.getRecentSearches());
    const updated = storage.addRecentSearchTrack(song);
    setRecentTracks(updated);

    if (song.audioUrl) {
      playTrack(song, createSingleTrackQueue(song), { searchQuery: query });
      return;
    }

    try {
      const full = await saavnApi.getSongDetails(song.id);
      if (full && full.audioUrl) {
        storage.addRecentSearchTrack(full);
        playTrack(full, createSingleTrackQueue(full), { searchQuery: query });
        return;
      }
    } catch {
      // Fallback
    }

    setQuery(song.title);
    setSearchParams({ q: song.title });
  };

  const handlePlayRecent = (track) => {
    const updated = storage.addRecentSearchTrack(track);
    setRecentTracks(updated);
    playTrack(track, createSingleTrackQueue(track), { searchQuery: query });
  };

  const handleRemoveRecentTrack = (trackId) => {
    const updated = storage.removeRecentSearchTrack(trackId);
    setRecentTracks(updated);
  };

  const handleClearAllRecents = () => {
    const cleared = storage.clearRecentSearchTracks();
    setRecentTracks(cleared);
  };

  const handlePlayGenreQueue = () => {
    if (results.length > 0) {
      playTrack(results[0], results);
    }
  };

  const handleShuffleGenreQueue = () => {
    if (results.length > 0) {
      const shuffled = [...results].sort(() => Math.random() - 0.5);
      playTrack(shuffled[0], shuffled);
      toggleShuffle();
    }
  };

  const topResult = results[0];
  const isTopPlaying = topResult && currentTrack?.id === topResult.id && isPlaying;
  const activeQueueBuilder = (track) => (
    activeCategory ? results : createSingleTrackQueue(track)
  );

  return (
    <div className="page-container" style={{ gap: '24px' }}>
      {/* 1. Echo Big Bold Search Title + Discovery Link */}
      <div className="echo-page-header">
        <div className="echo-page-title-wrap">
          <span className="echo-page-eyebrow">
            {activeCategory ? 'Genre & Vibe Discovery' : 'Catalog & Spotify Link Import'}
          </span>
          <h1 className="echo-page-title">
            {activeCategory ? activeCategory.label : 'Search'}
          </h1>
        </div>

        <button
          type="button"
          onClick={() => navigate('/explore')}
          className="echo-circle-btn"
          title="Browse Explore"
        >
          <Compass size={18} />
        </button>
      </div>

      {/* 2. Echo Frosted Pill Search Field (search page.png) */}
      <div style={{ display: 'flex', alignItems: 'center', gap: '10px', width: '100%', maxWidth: '720px' }}>
        {hasActiveView && (
          <button
            type="button"
            onClick={handleClearToBrowse}
            className="echo-circle-btn"
            aria-label="Back to Search and Genres"
            title="Back to Browse Genres & Vibes"
          >
            <ArrowLeft size={18} />
          </button>
        )}

        <div style={{ position: 'relative', flex: 1, minWidth: 0 }}>
          <Search
            size={18}
            style={{
              position: 'absolute',
              left: '18px',
              top: '50%',
              transform: 'translateY(-50%)',
              color: 'var(--text-muted)',
              zIndex: 2,
              pointerEvents: 'none'
            }}
          />
          <input
            id="search-input"
            className="search-input"
            type="text"
            value={query}
            onChange={handleInputChange}
            onPaste={(event) => {
              const pastedValue = event.clipboardData?.getData('text')?.trim() || '';
              if (isSpotifyUrl(pastedValue)) {
                event.preventDefault();
                setQuery('');
                setSearchParams({});
                setIsDropdownOpen(false);
                handleSpotifyAutoImport(pastedValue);
              }
            }}
            onClick={() => {
              setIsDropdownOpen(true);
              setRecentSearches(storage.getRecentSearches());
            }}
            onFocus={() => {
              setRecentSearches(storage.getRecentSearches());
              if (query.trim()) setIsDropdownOpen(true);
            }}
            placeholder="Artists, Songs, Lyrics or Spotify link"
            style={{
              width: '100%',
              height: '48px',
              padding: query.trim() ? '0 46px 0 46px' : '0 20px 0 46px',
              borderRadius: 'var(--radius-full)',
              backgroundColor: 'var(--bg-input)',
              border: '1px solid var(--border-medium)',
              color: 'var(--text-primary)',
              fontSize: '0.94rem',
              fontWeight: 500
            }}
          />

          {loading ? (
            <div style={{ position: 'absolute', right: '16px', top: '50%', transform: 'translateY(-50%)', color: 'var(--text-muted)', zIndex: 2 }}>
              <Loader2 size={18} className="brand-logo-spin" />
            </div>
          ) : query.trim() ? (
            <button
              type="button"
              onClick={handleClearToBrowse}
              style={{
                position: 'absolute',
                right: '14px',
                top: '50%',
                transform: 'translateY(-50%)',
                background: 'var(--bg-surface)',
                border: '1px solid var(--border-subtle)',
                borderRadius: 'var(--radius-full)',
                color: 'var(--text-muted)',
                width: '28px',
                height: '28px',
                display: 'flex',
                alignItems: 'center',
                justifyContent: 'center',
                zIndex: 2
              }}
              title="Clear search"
            >
              <X size={15} />
            </button>
          ) : null}

          <SearchSuggestions
            query={query}
            suggestions={suggestions}
            isOpen={isDropdownOpen}
            isLoading={isSuggestLoading}
            onClose={() => setIsDropdownOpen(false)}
            onSelectSong={handleSelectSongFromDropdown}
            onSelectQuery={handleSuggestionClick}
            recentSearches={recentSearches}
            onRemoveRecent={(q) => setRecentSearches(storage.removeRecentSearch(q))}
            onClearRecent={() => setRecentSearches(storage.clearRecentSearches())}
            userInterests={userPreferences}
          />
        </div>
      </div>

      {/* Invalid / unknown genre param handling */}
      {activeGenreId && !activeCategory && (
        <div
          className="echo-settings-group"
          style={{
            padding: '36px 20px',
            textAlign: 'center',
            display: 'flex',
            flexDirection: 'column',
            alignItems: 'center',
            gap: '12px'
          }}
        >
          <Music size={34} style={{ color: 'var(--text-muted)', opacity: 0.6 }} />
          <h3 style={{ margin: 0, fontSize: '1.05rem', fontWeight: 700 }}>
            Genre &ldquo;{activeGenreId}&rdquo; was not found
          </h3>
          <button
            type="button"
            onClick={handleClearToBrowse}
            className="echo-chip active"
          >
            Back to Browse Genres &amp; Vibes
          </button>
        </div>
      )}

      {/* 3. Idle Browse State (Preserves Browse Genres & Vibes exactly) */}
      {!hasActiveView && !(activeGenreId && !activeCategory) && (
        <>
          <section>
            <div className="echo-section-header">
              <div className="echo-section-title-group">
                <div>
                  <span className="echo-section-eyebrow">Quick Discovery</span>
                  <h2 className="echo-section-title">Browse Genres &amp; Vibes</h2>
                </div>
              </div>
            </div>

            <div className="echo-genre-grid">
              {BROWSE_CATEGORIES.map((cat, idx) => {
                const distinctRecent = recentTracks[idx]?.thumbnail;
                const fallbackPoolImg = FEATURED_ARTISTS_POOL[idx % FEATURED_ARTISTS_POOL.length]?.image;
                const tileImg = distinctRecent || fallbackPoolImg;
                return (
                  <button
                    key={cat.id}
                    type="button"
                    onClick={() => handleGenreSelect(cat)}
                    className="echo-genre-tile"
                    style={{ background: cat.gradient }}
                    data-genre-id={cat.id}
                  >
                    {tileImg && (
                      <img
                        src={tileImg}
                        alt=""
                        className="echo-genre-tile-photo"
                        loading="lazy"
                      />
                    )}
                    <span className="echo-genre-tile-label">{cat.label}</span>
                  </button>
                );
              })}
            </div>
          </section>

          <section>
            <div className="echo-section-header">
              <div className="echo-section-title-group">
                <div>
                  <span className="echo-section-eyebrow">Your Search History</span>
                  <h2 className="echo-section-title">Recents</h2>
                </div>
              </div>
              {recentTracks.length > 0 && (
                <button
                  type="button"
                  onClick={handleClearAllRecents}
                  className="echo-chip"
                  style={{ padding: '6px 12px', fontSize: '0.76rem' }}
                >
                  Clear All
                </button>
              )}
            </div>

            {recentTracks.length === 0 ? (
              <div className="echo-settings-group" style={{ padding: '40px 20px', textAlign: 'center', color: 'var(--text-muted)' }}>
                <Clock size={34} style={{ marginBottom: '8px', opacity: 0.45 }} />
                <p style={{ fontSize: '0.9rem', fontWeight: 600, margin: 0 }}>No recent searches yet</p>
              </div>
            ) : (
              <div className="echo-settings-group">
                {recentTracks.map((track) => {
                  const liked = isLiked(track.id);
                  const isCurrent = currentTrack?.id === track.id;

                  return (
                    <div
                      key={track.id}
                      onClick={() => handlePlayRecent(track)}
                      className="echo-settings-row"
                      style={{ cursor: 'pointer' }}
                    >
                      <div style={{ display: 'flex', alignItems: 'center', gap: '12px', minWidth: 0, flex: 1 }}>
                        <img
                          src={track.thumbnail || getTrackFallbackArtwork(track.title, track.artist)}
                          alt={track.title}
                          onError={(e) => handleArtworkError(e, getTrackFallbackArtwork(track.title, track.artist))}
                          style={{
                            width: '46px',
                            height: '46px',
                            borderRadius: 'var(--radius-sm)',
                            objectFit: 'cover',
                            flexShrink: 0
                          }}
                        />
                        <div style={{ minWidth: 0, display: 'flex', flexDirection: 'column', gap: '2px' }}>
                          <div
                            style={{
                              fontSize: '0.92rem',
                              fontWeight: 700,
                              color: isCurrent ? 'var(--echo-accent)' : 'var(--text-primary)',
                              whiteSpace: 'nowrap',
                              overflow: 'hidden',
                              textOverflow: 'ellipsis'
                            }}
                          >
                            {track.title}
                          </div>
                          <div
                            style={{
                              fontSize: '0.76rem',
                              color: 'var(--text-muted)',
                              whiteSpace: 'nowrap',
                              overflow: 'hidden',
                              textOverflow: 'ellipsis'
                            }}
                          >
                            Song • {track.artist}
                          </div>
                        </div>
                      </div>

                      <div
                        style={{ display: 'flex', alignItems: 'center', gap: '8px', flexShrink: 0 }}
                        onClick={(e) => e.stopPropagation()}
                      >
                        <button
                          type="button"
                          onClick={() => toggleLike(track)}
                          style={{
                            color: liked ? 'var(--echo-accent)' : 'var(--text-muted)',
                            padding: '6px',
                            display: 'flex',
                            alignItems: 'center',
                            justifyContent: 'center'
                          }}
                          title={liked ? 'Saved to Liked Songs' : 'Save to Liked Songs'}
                        >
                          {liked ? <CheckCircle2 size={20} fill="currentColor" /> : <PlusCircle size={20} />}
                        </button>

                        <button
                          type="button"
                          onClick={() => handleRemoveRecentTrack(track.id)}
                          className="echo-circle-btn"
                          style={{ width: '30px', height: '30px' }}
                          title="Remove from recents"
                        >
                          <X size={15} />
                        </button>
                      </div>
                    </div>
                  );
                })}
              </div>
            )}
          </section>
        </>
      )}

      {/* 4. Active Genre Discovery or Search Results */}
      {hasActiveView && (
        <div style={{ display: 'flex', flexDirection: 'column', gap: '22px' }}>
          {/* Genre Banner when browsing a Genre card */}
          {activeCategory && (
            <div
              style={{
                borderRadius: 'var(--radius-2xl)',
                background: activeCategory.gradient,
                padding: '22px 24px',
                display: 'flex',
                alignItems: 'center',
                justifyContent: 'space-between',
                flexWrap: 'wrap',
                gap: '16px',
                color: '#ffffff',
                boxShadow: 'var(--shadow-md)',
                border: '1px solid rgba(255, 255, 255, 0.18)'
              }}
            >
              <div style={{ minWidth: 0 }}>
                <span style={{ fontSize: '0.7rem', fontWeight: 700, textTransform: 'uppercase', letterSpacing: '0.1em', opacity: 0.88 }}>
                  Browse Genre
                </span>
                <h2 style={{ fontFamily: 'var(--font-display)', fontSize: 'clamp(1.4rem, 3vw, 2rem)', fontWeight: 800, margin: '4px 0 4px', color: '#ffffff' }}>
                  {activeCategory.label}
                </h2>
                <p style={{ margin: 0, fontSize: '0.86rem', opacity: 0.9 }}>
                  {activeCategory.subtitle}
                </p>
              </div>

              {results.length > 0 && (
                <div style={{ display: 'flex', alignItems: 'center', gap: '8px' }}>
                  <button
                    type="button"
                    onClick={handlePlayGenreQueue}
                    style={{
                      display: 'inline-flex',
                      alignItems: 'center',
                      gap: '7px',
                      padding: '10px 18px',
                      borderRadius: 'var(--radius-full)',
                      backgroundColor: '#ffffff',
                      color: '#09090d',
                      fontSize: '0.84rem',
                      fontWeight: 800
                    }}
                  >
                    <Play size={15} fill="currentColor" />
                    <span>Play All</span>
                  </button>

                  <button
                    type="button"
                    onClick={handleShuffleGenreQueue}
                    style={{
                      display: 'inline-flex',
                      alignItems: 'center',
                      gap: '6px',
                      padding: '10px 16px',
                      borderRadius: 'var(--radius-full)',
                      backgroundColor: 'rgba(255, 255, 255, 0.18)',
                      backdropFilter: 'blur(10px)',
                      border: '1px solid rgba(255, 255, 255, 0.25)',
                      color: '#ffffff',
                      fontSize: '0.82rem',
                      fontWeight: 700
                    }}
                  >
                    <Shuffle size={14} />
                    <span>Shuffle</span>
                  </button>
                </div>
              )}
            </div>
          )}

          {/* Loading State Skeleton */}
          {loading && results.length === 0 ? (
            <div
              className="echo-settings-group"
              aria-label="Loading genre and search songs"
              style={{ padding: '14px', display: 'flex', flexDirection: 'column', gap: '10px' }}
            >
              {Array.from({ length: 6 }).map((_, idx) => (
                <div
                  key={idx}
                  style={{
                    display: 'flex',
                    alignItems: 'center',
                    gap: '12px',
                    padding: '8px 6px'
                  }}
                >
                  <div style={{ width: '42px', height: '42px', borderRadius: 'var(--radius-sm)', backgroundColor: 'var(--bg-surface)', flexShrink: 0 }} />
                  <div style={{ flex: 1, display: 'flex', flexDirection: 'column', gap: '6px' }}>
                    <div className="explore-skeleton-line" style={{ width: '42%', height: '12px' }} />
                    <div className="explore-skeleton-line short" style={{ width: '26%', height: '10px' }} />
                  </div>
                </div>
              ))}
            </div>
          ) : searchError ? (
            /* Error state with safe Retry action */
            <div
              role="alert"
              className="echo-settings-group"
              style={{
                padding: '44px 20px',
                textAlign: 'center',
                display: 'flex',
                flexDirection: 'column',
                alignItems: 'center',
                gap: '12px',
                color: 'var(--text-secondary)'
              }}
            >
              <AlertCircle size={36} style={{ color: '#f87171' }} />
              <h3 style={{ margin: 0, fontSize: '1.08rem', color: 'var(--text-primary)', fontWeight: 700 }}>
                {searchError}
              </h3>
              <button
                type="button"
                onClick={() => executeDiscoveryFetch({ category: activeCategory, rawQuery: query.trim(), requestedPage: 1, skipCache: true })}
                className="echo-chip active"
              >
                <RotateCw size={14} />
                <span>Try Again</span>
              </button>
            </div>
          ) : !loading && results.length === 0 ? (
            /* Empty state */
            <div
              className="echo-settings-group"
              style={{
                padding: '56px 20px',
                textAlign: 'center',
                display: 'flex',
                flexDirection: 'column',
                alignItems: 'center',
                gap: '12px',
                color: 'var(--text-muted)'
              }}
            >
              <Music size={40} strokeWidth={1.5} style={{ opacity: 0.4 }} />
              <h3 style={{ margin: 0, fontSize: '1.15rem', color: 'var(--text-primary)', fontWeight: 700 }}>
                {activeCategory
                  ? `No songs available in ${activeCategory.label} right now`
                  : `No results found for “${query}”`}
              </h3>
              <p style={{ margin: 0, fontSize: '0.86rem', maxWidth: '420px', lineHeight: 1.5 }}>
                {activeCategory
                  ? 'Try refreshing or explore another genre below.'
                  : 'Check your spelling or try an artist, album, mood, or paste a public Spotify link.'}
              </p>
              <button
                type="button"
                onClick={handleClearToBrowse}
                className="echo-chip"
                style={{ color: 'var(--text-primary)' }}
              >
                Back to Browse Genres &amp; Vibes
              </button>
            </div>
          ) : (
            <>
              {/* Top Result Glass Card (shown for text search or genre spotlight) */}
              {topResult && !activeCategory && (
                <section>
                  <EchoSectionHeader eyebrow="Best Match" title="Top Result" />
                  <div
                    className="echo-glass"
                    onClick={() => {
                      const updated = storage.addRecentSearchTrack(topResult);
                      setRecentTracks(updated);
                      if (currentTrack?.id === topResult.id) togglePlay();
                      else playTrack(topResult, createSingleTrackQueue(topResult), { searchQuery: query });
                    }}
                    style={{
                      borderRadius: 'var(--radius-2xl)',
                      padding: '20px',
                      display: 'flex',
                      alignItems: 'center',
                      justifyContent: 'space-between',
                      gap: '16px',
                      cursor: 'pointer',
                      maxWidth: '580px'
                    }}
                  >
                    <div style={{ display: 'flex', alignItems: 'center', gap: '16px', minWidth: 0, flex: 1 }}>
                      <img
                        src={topResult.thumbnail || getTrackFallbackArtwork(topResult.title, topResult.artist)}
                        alt={topResult.title}
                        onError={(e) => handleArtworkError(e, getTrackFallbackArtwork(topResult.title, topResult.artist))}
                        style={{
                          width: '84px',
                          height: '84px',
                          borderRadius: 'var(--radius-lg)',
                          objectFit: 'cover',
                          flexShrink: 0,
                          boxShadow: 'var(--shadow-sm)'
                        }}
                      />

                      <div style={{ minWidth: 0 }}>
                        <h2 style={{ fontFamily: 'var(--font-display)', fontSize: '1.3rem', fontWeight: 800, margin: '0 0 4px', whiteSpace: 'nowrap', overflow: 'hidden', textOverflow: 'ellipsis' }}>
                          {topResult.title}
                        </h2>
                        <div style={{ fontSize: '0.86rem', color: 'var(--text-secondary)', fontWeight: 600 }}>
                          {topResult.artist} • <span style={{ textTransform: 'uppercase', fontSize: '0.68rem', padding: '2px 8px', borderRadius: 'var(--radius-full)', backgroundColor: 'var(--glass-pill)' }}>Song</span>
                        </div>
                      </div>
                    </div>

                    <button
                      type="button"
                      onClick={(e) => {
                        e.stopPropagation();
                        const updated = storage.addRecentSearchTrack(topResult);
                        setRecentTracks(updated);
                        if (currentTrack?.id === topResult.id) togglePlay();
                        else playTrack(topResult, createSingleTrackQueue(topResult), { searchQuery: query });
                      }}
                      style={{
                        width: '48px',
                        height: '48px',
                        borderRadius: '16px',
                        backgroundColor: 'var(--accent-solid)',
                        color: 'var(--accent-text)',
                        display: 'flex',
                        alignItems: 'center',
                        justifyContent: 'center',
                        boxShadow: 'var(--shadow-md)',
                        flexShrink: 0
                      }}
                    >
                      <Play size={20} fill="currentColor" style={{ marginLeft: isTopPlaying ? 0 : '2px' }} />
                    </button>
                  </div>
                </section>
              )}

              {/* Songs Table */}
              <section>
                <EchoSectionHeader
                  eyebrow={activeCategory ? `${results.length} ${activeCategory.label} songs` : `${results.length} matches`}
                  title={activeCategory ? `${activeCategory.label} Tracks` : 'Songs'}
                />

                <TrackList
                  tracks={results}
                  onOpenAddToPlaylist={onOpenAddToPlaylist}
                  onTrackPlay={(track) => {
                    const updated = storage.addRecentSearchTrack(track);
                    setRecentTracks(updated);
                    playTrack(track, activeQueueBuilder(track), { searchQuery: effectiveSearchTerm });
                  }}
                />

                {hasMore && (
                  <div style={{ display: 'flex', justifyContent: 'center', padding: '18px 0 6px' }}>
                    <button
                      type="button"
                      onClick={handleLoadMore}
                      disabled={loadingMore}
                      className="echo-chip"
                      style={{ padding: '10px 24px', color: 'var(--text-primary)' }}
                    >
                      {loadingMore ? (
                        <>
                          <Loader2 size={15} className="brand-logo-spin" />
                          <span>Loading more...</span>
                        </>
                      ) : (
                        <span>Load more songs</span>
                      )}
                    </button>
                  </div>
                )}
              </section>
            </>
          )}
        </div>
      )}
    </div>
  );
}
