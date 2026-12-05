import React, { useState, useEffect, useRef } from 'react';
import { useSearchParams, useNavigate } from 'react-router-dom';
import { usePlayer } from '../context/PlayerContext';
import { useLibrary } from '../context/LibraryContext';
import { saavnApi, youtubeApi } from '../services/saavnApi';
import { storage } from '../services/storage';
import { createSingleTrackQueue } from '../services/playbackUtils';
import TrackList from '../components/TrackList';
import SearchSuggestions from '../components/SearchSuggestions';
import { importAndStreamSpotify, isSpotifyUrl } from '../services/spotifyImport';
import { getTrackFallbackArtwork, handleArtworkError } from '../services/artworkUtils';
import { FEATURED_ARTISTS_POOL } from '../services/homeRecommendations';
import {
  Search,
  Loader2,
  Play,
  Music,
  PlusCircle,
  CheckCircle2,
  ArrowLeft,
  X,
  Compass,
  Clock
} from 'lucide-react';

// Echo Music search page.png inspired vivid gradient browse tiles (using real CDN artwork blends + dynamic queries)
const BROWSE_CATEGORIES = [
  { id: 'hits', label: 'Top Hits', query: 'top trending hits', gradient: 'linear-gradient(125deg, #d97706 0%, #f59e0b 100%)' },
  { id: 'bollywood', label: 'Bollywood', query: 'bollywood blockbuster songs', gradient: 'linear-gradient(125deg, #be123c 0%, #f43f5e 100%)' },
  { id: 'punjabi', label: 'Punjabi Party', query: 'punjabi party hits', gradient: 'linear-gradient(125deg, #7c3aed 0%, #a855f7 100%)' },
  { id: 'lofi', label: 'Lo-Fi & Chill', query: 'lofi chill beats', gradient: 'linear-gradient(125deg, #059669 0%, #10b981 100%)' },
  { id: 'hiphop', label: 'Hip-Hop', query: 'hip hop rap hits', gradient: 'linear-gradient(125deg, #1d4ed8 0%, #3b82f6 100%)' },
  { id: 'pop', label: 'Pop', query: 'english pop hits', gradient: 'linear-gradient(125deg, #db2777 0%, #ec4899 100%)' },
  { id: 'romantic', label: 'Romantic', query: 'romantic love songs', gradient: 'linear-gradient(125deg, #9333ea 0%, #ec4899 100%)' },
  { id: 'workout', label: 'Workout', query: 'gym workout energy', gradient: 'linear-gradient(125deg, #c2410c 0%, #f97316 100%)' }
];

export default function SearchPage({ onOpenAddToPlaylist, onOpenSpotifyImport }) {
  const [searchParams, setSearchParams] = useSearchParams();
  const navigate = useNavigate();
  const initialQuery = searchParams.get('q') || '';

  const [query, setQuery] = useState(initialQuery);
  const [results, setResults] = useState([]);
  const [loading, setLoading] = useState(false);
  const [page, setPage] = useState(1);
  const [hasMore, setHasMore] = useState(false);
  const [loadingMore, setLoadingMore] = useState(false);

  const [recentTracks, setRecentTracks] = useState(() => storage.getRecentSearchTracks());
  const [suggestions, setSuggestions] = useState(null);
  const [isDropdownOpen, setIsDropdownOpen] = useState(false);
  const [isSuggestLoading, setIsSuggestLoading] = useState(false);
  const [recentSearches, setRecentSearches] = useState(() => storage.getRecentSearches());

  const { playTrack, currentTrack, isPlaying, togglePlay } = usePlayer();
  const { userPreferences, likedSongs, isLiked, toggleLike, importSpotifyPlaylist, setPlaylists, showToast, user } = useLibrary();

  const debounceSuggestTimerRef = useRef(null);
  const suggestRequestIdRef = useRef(0);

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

  const personalizeTracks = (tracks, activeQuery = query) => {
    if (!tracks || tracks.length === 0) return tracks;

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

  useEffect(() => {
    if (!query.trim()) {
      setResults([]);
      setLoading(false);
      setHasMore(false);
      setPage(1);
      return;
    }

    setLoading(true);
    setPage(1);
    const handler = setTimeout(async () => {
      try {
        const data = await saavnApi.search(query.trim(), { page: 1 });
        const sorted = personalizeTracks(data.results || [], query.trim());
        setResults(sorted);
        setHasMore(Boolean(data.hasMore));
      } catch (err) {
        console.error('Search error:', err);
      } finally {
        setLoading(false);
      }
    }, 280);

    return () => clearTimeout(handler);
  }, [query, userPreferences, likedSongs]);

  const handleLoadMore = async () => {
    if (loadingMore || !hasMore || !query.trim()) return;
    setLoadingMore(true);
    const nextPage = page + 1;
    try {
      const data = await saavnApi.search(query.trim(), { page: nextPage });
      if (data && Array.isArray(data.results) && data.results.length > 0) {
        const sortedNew = personalizeTracks(data.results, query.trim());
        setResults(prev => {
          const existingIds = new Set(prev.map(t => t.id));
          const uniqueNew = sortedNew.filter(t => !existingIds.has(t.id));
          return [...prev, ...uniqueNew];
        });
        setPage(nextPage);
        setHasMore(Boolean(data.hasMore));
      } else {
        setHasMore(false);
      }
    } catch (err) {
      console.warn('Failed to load more results:', err);
      setHasMore(false);
    } finally {
      setLoadingMore(false);
    }
  };

  useEffect(() => {
    const trimmed = query.trim();
    if (!trimmed) {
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
  }, [query]);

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

  const topResult = results[0];
  const isTopPlaying = topResult && currentTrack?.id === topResult.id && isPlaying;

  return (
    <div className="page-container" style={{ gap: '24px' }}>
      {/* 1. Echo Big Bold Search Title + Discovery Link */}
      <div className="echo-page-header">
        <div className="echo-page-title-wrap">
          <span className="echo-page-eyebrow">Catalog &amp; Spotify Link Import</span>
          <h1 className="echo-page-title">Search</h1>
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
        {query.trim() && (
          <button
            type="button"
            onClick={() => {
              setQuery('');
              setSearchParams({});
              setResults([]);
            }}
            className="echo-circle-btn"
            aria-label="Clear search"
            title="Clear"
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
              onClick={() => {
                setQuery('');
                setSearchParams({});
                setResults([]);
                setSuggestions(null);
              }}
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

      {/* 3. Idle Browse State (Echo search page.png vivid gradient category cards + Recent Searches) */}
      {!query.trim() && (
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
                    onClick={() => handleSuggestionClick(cat.query)}
                    className="echo-genre-tile"
                    style={{ background: cat.gradient }}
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

      {/* 4. Active Search Results */}
      {query.trim() && (
        <div style={{ display: 'flex', flexDirection: 'column', gap: '22px' }}>
          {!loading && results.length === 0 ? (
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
                No results found for &ldquo;{query}&rdquo;
              </h3>
              <p style={{ margin: 0, fontSize: '0.86rem', maxWidth: '420px', lineHeight: 1.5 }}>
                Check your spelling or try an artist, album, mood, or paste a public Spotify link.
              </p>
            </div>
          ) : (
            <>
              {/* Top Result Glass Card */}
              {topResult && (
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
                <EchoSectionHeader eyebrow={`${results.length} matches`} title="Songs" />

                <TrackList
                  tracks={results}
                  onOpenAddToPlaylist={onOpenAddToPlaylist}
                  onTrackPlay={(track) => playTrack(track, createSingleTrackQueue(track), { searchQuery: query })}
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
