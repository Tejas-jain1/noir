import React, { useState, useEffect } from 'react';
import { useParams, useNavigate } from 'react-router-dom';
import { usePlayer } from '../context/PlayerContext';
import { useLibrary } from '../context/LibraryContext';
import { saavnApi } from '../services/saavnApi';
import { FEATURED_ARTISTS_POOL } from '../services/homeRecommendations';
import { MOCK_TRACKS } from '../services/mockCatalog';
import TrackList from '../components/TrackList';
import { Play, Shuffle, CheckCircle, Users, ChevronLeft } from 'lucide-react';
import { getArtistFallbackAvatar, handleArtworkError } from '../services/artworkUtils';

export default function ArtistPage({ onOpenAddToPlaylist }) {
  const { name } = useParams();
  const navigate = useNavigate();
  const { playTrack, toggleShuffle } = usePlayer();
  const { showToast } = useLibrary();

  const decodedName = decodeURIComponent(name || '').trim();
  const [isFollowing, setIsFollowing] = useState(false);
  const [artistTracks, setArtistTracks] = useState([]);
  const [artistMeta, setArtistMeta] = useState(null);
  const [loading, setLoading] = useState(true);

  useEffect(() => {
    let isMounted = true;
    async function loadArtistData() {
      setLoading(true);
      try {
        const poolMatch = FEATURED_ARTISTS_POOL.find(
          a => a.name.toLowerCase() === decodedName.toLowerCase()
        );

        const details = await saavnApi.getArtistDetails(decodedName);
        if (isMounted && details) {
          setArtistMeta({
            id: details.id,
            name: details.name,
            image: details.image || poolMatch?.image || getArtistFallbackAvatar(details.name),
            monthlyListeners: details.monthlyListeners || poolMatch?.monthlyListeners || 'Verified Artist',
            genre: details.genre || poolMatch?.genre || 'Contemporary',
            bio: details.bio || ''
          });

          if (Array.isArray(details.tracks) && details.tracks.length > 0) {
            setArtistTracks(details.tracks);
          } else {
            const songRes = await saavnApi.search(`${decodedName} songs`);
            if (isMounted) setArtistTracks(songRes?.results || []);
          }
          return;
        }

        const catalogMatches = MOCK_TRACKS.filter(t =>
          t.artist.toLowerCase().includes(decodedName.toLowerCase())
        );

        if (isMounted) {
          setArtistMeta({
            id: `artist-${decodedName.toLowerCase().replace(/[^a-z0-9]+/g, '-')}`,
            name: decodedName,
            image: poolMatch?.image || getArtistFallbackAvatar(decodedName),
            monthlyListeners: poolMatch?.monthlyListeners || 'Verified Artist',
            genre: poolMatch?.genre || 'Contemporary'
          });
          setArtistTracks(catalogMatches);
        }
      } catch (err) {
        console.warn('Failed to load artist details:', decodedName, err);
        if (isMounted) {
          setArtistMeta({
            id: `artist-${decodedName.toLowerCase().replace(/[^a-z0-9]+/g, '-')}`,
            name: decodedName,
            image: getArtistFallbackAvatar(decodedName),
            monthlyListeners: 'Verified Artist',
            genre: 'Contemporary'
          });
          setArtistTracks([]);
        }
      } finally {
        if (isMounted) setLoading(false);
      }
    }

    loadArtistData();
    return () => { isMounted = false; };
  }, [decodedName]);

  const artistName = artistMeta?.name || decodedName;
  const artistPortrait = artistMeta?.image || getArtistFallbackAvatar(artistName);

  const handlePlayAll = () => {
    if (artistTracks.length > 0) {
      playTrack(artistTracks[0], artistTracks);
    }
  };

  const handleShuffleAll = () => {
    if (artistTracks.length > 0) {
      const shuffled = [...artistTracks].sort(() => Math.random() - 0.5);
      playTrack(shuffled[0], shuffled);
      toggleShuffle();
    }
  };

  const handleFollowToggle = () => {
    setIsFollowing(!isFollowing);
    showToast(isFollowing ? `Unfollowed ${artistName}` : `Following ${artistName}`, 'info');
  };

  return (
    <div className="page-container" style={{ gap: '24px' }}>
      <div>
        <button
          type="button"
          onClick={() => navigate(-1)}
          className="echo-chip"
          style={{ padding: '7px 14px' }}
        >
          <ChevronLeft size={15} />
          <span>Back</span>
        </button>
      </div>

      {/* Echo Blurred Artwork Backdrop Hero Banner */}
      <section
        className="playlist-header-banner"
        style={{
          position: 'relative',
          overflow: 'hidden',
          borderRadius: 'var(--radius-2xl)',
          backgroundColor: '#121218',
          border: '1px solid var(--border-medium)',
          padding: '32px',
          display: 'flex',
          alignItems: 'center',
          gap: '24px',
          boxShadow: 'var(--shadow-md)',
          color: '#ffffff'
        }}
      >
        <img
          src={artistPortrait}
          alt=""
          aria-hidden="true"
          style={{
            position: 'absolute',
            inset: 0,
            width: '100%',
            height: '100%',
            objectFit: 'cover',
            filter: 'blur(46px) saturate(145%) brightness(0.42)',
            transform: 'scale(1.2)',
            pointerEvents: 'none'
          }}
        />
        <div
          aria-hidden="true"
          style={{
            position: 'absolute',
            inset: 0,
            background: 'linear-gradient(125deg, rgba(10,10,16,0.55) 0%, rgba(10,10,16,0.86) 100%)',
            pointerEvents: 'none'
          }}
        />

        <div
          className="playlist-header-artwork"
          style={{
            position: 'relative',
            zIndex: 2,
            width: '132px',
            height: '132px',
            borderRadius: '50%',
            overflow: 'hidden',
            flexShrink: 0,
            boxShadow: '0 14px 32px rgba(0, 0, 0, 0.45)',
            border: '2px solid rgba(255, 255, 255, 0.24)',
            backgroundColor: 'rgba(255, 255, 255, 0.08)'
          }}
        >
          <img
            src={artistPortrait}
            alt={artistName}
            style={{ width: '100%', height: '100%', objectFit: 'cover' }}
            onError={(e) => handleArtworkError(e, getArtistFallbackAvatar(artistName))}
          />
        </div>

        <div className="playlist-header-content" style={{ position: 'relative', zIndex: 2, display: 'flex', flexDirection: 'column', gap: '8px' }}>
          <div style={{ display: 'inline-flex', alignItems: 'center', gap: '6px', padding: '4px 10px', borderRadius: '9999px', backgroundColor: 'rgba(255,255,255,0.12)', width: 'fit-content' }}>
            <CheckCircle size={13} style={{ color: '#ed5564' }} />
            <span style={{ fontSize: '0.7rem', fontWeight: 700, textTransform: 'uppercase', letterSpacing: '0.08em', color: '#ffffff' }}>
              Verified Artist
            </span>
          </div>

          <h1 style={{ fontFamily: 'var(--font-display)', fontSize: 'clamp(1.75rem, 4vw, 2.9rem)', fontWeight: 800, margin: 0, lineHeight: 1.08, color: '#ffffff' }}>
            {artistName}
          </h1>

          <div style={{ display: 'flex', alignItems: 'center', gap: '8px', fontSize: '0.85rem', color: 'rgba(255, 255, 255, 0.78)', flexWrap: 'wrap' }}>
            <Users size={14} />
            <span>{artistMeta?.monthlyListeners || 'Verified Artist'}</span>
            <span>•</span>
            <span>{artistMeta?.genre || 'Contemporary'}</span>
          </div>
        </div>
      </section>

      {/* Echo Pill Action Row */}
      <div style={{ display: 'flex', alignItems: 'center', gap: '10px', flexWrap: 'wrap' }}>
        <button
          type="button"
          onClick={handlePlayAll}
          disabled={artistTracks.length === 0}
          style={{
            display: 'inline-flex',
            alignItems: 'center',
            gap: '8px',
            padding: '11px 22px',
            borderRadius: 'var(--radius-full)',
            backgroundColor: 'var(--accent-solid)',
            color: 'var(--accent-text)',
            fontSize: '0.86rem',
            fontWeight: 700,
            boxShadow: 'var(--shadow-sm)',
            opacity: artistTracks.length === 0 ? 0.5 : 1,
            cursor: artistTracks.length === 0 ? 'not-allowed' : 'pointer'
          }}
        >
          <Play size={16} fill="currentColor" />
          <span>Play Top Tracks</span>
        </button>

        <button
          type="button"
          onClick={handleShuffleAll}
          disabled={artistTracks.length === 0}
          className="echo-chip"
          style={{ padding: '10px 18px', color: 'var(--text-primary)' }}
        >
          <Shuffle size={15} />
          <span>Shuffle</span>
        </button>

        <button
          type="button"
          onClick={handleFollowToggle}
          className={`echo-chip ${isFollowing ? 'active' : ''}`}
          style={{ padding: '10px 18px' }}
        >
          <span>{isFollowing ? 'Following' : 'Follow'}</span>
        </button>
      </div>

      {/* Top Tracks Section */}
      <section>
        <div className="echo-section-header">
          <div className="echo-section-title-group">
            <div>
              <span className="echo-section-eyebrow">Catalog Highlights</span>
              <h2 className="echo-section-title">Popular Releases</h2>
            </div>
          </div>
        </div>

        <TrackList
          tracks={artistTracks}
          onOpenAddToPlaylist={onOpenAddToPlaylist}
          emptyMessage={loading ? 'Loading artist catalog...' : `No tracks found for ${artistName}.`}
        />
      </section>

      {/* Similar Artists */}
      <section>
        <div className="echo-section-header">
          <div className="echo-section-title-group">
            <div>
              <span className="echo-section-eyebrow">More To Discover</span>
              <h2 className="echo-section-title">Similar Soundscapes</h2>
            </div>
          </div>
        </div>

        <div className="artists-grid" style={{ display: 'grid', gridTemplateColumns: 'repeat(auto-fill, minmax(134px, 1fr))', gap: '12px' }}>
          {FEATURED_ARTISTS_POOL.filter(a => a.name.toLowerCase() !== decodedName.toLowerCase()).slice(0, 6).map((a) => (
            <div
              key={a.id}
              className="artist-card"
              onClick={() => navigate(`/artist/${encodeURIComponent(a.name)}`)}
              style={{
                backgroundColor: 'var(--bg-card)',
                borderRadius: 'var(--radius-xl)',
                padding: '14px 12px',
                border: '1px solid var(--border-subtle)',
                display: 'flex',
                flexDirection: 'column',
                alignItems: 'center',
                textAlign: 'center',
                cursor: 'pointer'
              }}
            >
              <img
                src={a.image}
                alt={a.name}
                onError={(e) => handleArtworkError(e, getArtistFallbackAvatar(a.name))}
                style={{ width: '80px', height: '80px', borderRadius: '50%', objectFit: 'cover', marginBottom: '10px' }}
              />
              <h4 style={{ fontSize: '0.85rem', fontWeight: 700, margin: '0 0 2px' }}>{a.name}</h4>
              <span style={{ fontSize: '0.7rem', color: 'var(--text-muted)' }}>{a.monthlyListeners}</span>
            </div>
          ))}
        </div>
      </section>
    </div>
  );
}
