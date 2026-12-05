import React, { useState, useEffect } from 'react';
import { useParams, useNavigate } from 'react-router-dom';
import { usePlayer } from '../context/PlayerContext';
import { saavnApi } from '../services/saavnApi';
import { MOCK_TRACKS } from '../services/mockCatalog';
import TrackList from '../components/TrackList';
import { Play, Shuffle, ChevronLeft, Disc } from 'lucide-react';
import { getTrackFallbackArtwork, handleArtworkError } from '../services/artworkUtils';

export default function AlbumPage({ onOpenAddToPlaylist }) {
  const { id } = useParams();
  const navigate = useNavigate();
  const { playTrack, toggleShuffle } = usePlayer();

  const decodedId = decodeURIComponent(id || '').trim();
  const [albumMeta, setAlbumMeta] = useState(null);
  const [albumTracks, setAlbumTracks] = useState([]);
  const [loading, setLoading] = useState(true);

  useEffect(() => {
    let isMounted = true;
    async function loadAlbumData() {
      setLoading(true);
      try {
        const details = await saavnApi.getAlbumDetails(decodedId);
        if (isMounted && details && Array.isArray(details.tracks) && details.tracks.length > 0) {
          setAlbumMeta({
            id: details.id,
            title: details.title,
            artist: details.artist,
            artwork: details.image,
            year: details.year
          });
          setAlbumTracks(details.tracks);
          return;
        }

        const cleanLower = decodedId.toLowerCase().replace(/[-_]+/g, ' ');
        const mockMatches = MOCK_TRACKS.filter(t =>
          (t.album && t.album.toLowerCase().includes(cleanLower)) ||
          t.title.toLowerCase().includes(cleanLower) ||
          t.id === decodedId
        );

        if (isMounted) {
          if (mockMatches.length > 0) {
            const first = mockMatches[0];
            setAlbumMeta({
              id: decodedId,
              title: first.album || decodedId,
              artist: first.artist || 'Featured Artist',
              artwork: first.thumbnail,
              year: first.releaseYear || ''
            });
            setAlbumTracks(mockMatches);
          } else {
            setAlbumMeta({
              id: decodedId,
              title: decodedId.replace(/[-_]+/g, ' '),
              artist: 'Featured Artist',
              artwork: '',
              year: ''
            });
            setAlbumTracks([]);
          }
        }
      } catch (err) {
        console.warn('Failed to load album data for:', decodedId, err);
        if (isMounted) {
          setAlbumMeta({
            id: decodedId,
            title: decodedId.replace(/[-_]+/g, ' '),
            artist: 'Featured Artist',
            artwork: '',
            year: ''
          });
          setAlbumTracks([]);
        }
      } finally {
        if (isMounted) setLoading(false);
      }
    }

    loadAlbumData();
    return () => { isMounted = false; };
  }, [decodedId]);

  const albumTitle = albumMeta?.title || decodedId.replace(/[-_]+/g, ' ') || 'Album';
  const albumArtist = albumMeta?.artist || 'Featured Artist';
  const albumArtwork = albumMeta?.artwork || getTrackFallbackArtwork(albumTitle, albumArtist);

  const totalDuration = albumTracks.reduce((acc, t) => acc + (t.duration || 200), 0);
  const totalMinutes = Math.floor(totalDuration / 60);

  const handlePlayAll = () => {
    if (albumTracks.length > 0) {
      playTrack(albumTracks[0], albumTracks);
    }
  };

  const handleShuffleAll = () => {
    if (albumTracks.length > 0) {
      const shuffled = [...albumTracks].sort(() => Math.random() - 0.5);
      playTrack(shuffled[0], shuffled);
      toggleShuffle();
    }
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

      {/* Echo Blurred Artwork Hero Banner */}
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
          src={albumArtwork}
          alt=""
          aria-hidden="true"
          style={{
            position: 'absolute',
            inset: 0,
            width: '100%',
            height: '100%',
            objectFit: 'cover',
            filter: 'blur(48px) saturate(145%) brightness(0.42)',
            transform: 'scale(1.2)',
            pointerEvents: 'none'
          }}
        />
        <div
          aria-hidden="true"
          style={{
            position: 'absolute',
            inset: 0,
            background: 'linear-gradient(125deg, rgba(10,10,16,0.52) 0%, rgba(10,10,16,0.88) 100%)',
            pointerEvents: 'none'
          }}
        />

        <div
          className="playlist-header-artwork"
          style={{
            position: 'relative',
            zIndex: 2,
            width: '140px',
            height: '140px',
            borderRadius: 'var(--radius-xl)',
            overflow: 'hidden',
            flexShrink: 0,
            boxShadow: '0 14px 32px rgba(0, 0, 0, 0.5)',
            border: '1px solid rgba(255, 255, 255, 0.22)',
            backgroundColor: 'rgba(255, 255, 255, 0.08)'
          }}
        >
          <img
            src={albumArtwork}
            alt={albumTitle}
            style={{ width: '100%', height: '100%', objectFit: 'cover' }}
            onError={(e) => handleArtworkError(e, getTrackFallbackArtwork(albumTitle, albumArtist))}
          />
        </div>

        <div className="playlist-header-content" style={{ position: 'relative', zIndex: 2, display: 'flex', flexDirection: 'column', gap: '8px' }}>
          <div style={{ display: 'inline-flex', alignItems: 'center', gap: '6px', padding: '4px 10px', borderRadius: '9999px', backgroundColor: 'rgba(255,255,255,0.12)', width: 'fit-content' }}>
            <Disc size={13} />
            <span style={{ fontSize: '0.7rem', fontWeight: 700, textTransform: 'uppercase', letterSpacing: '0.08em', color: '#ffffff' }}>
              Studio Album
            </span>
          </div>

          <h1 style={{ fontFamily: 'var(--font-display)', fontSize: 'clamp(1.65rem, 4vw, 2.8rem)', fontWeight: 800, margin: 0, lineHeight: 1.08, color: '#ffffff' }}>
            {albumTitle}
          </h1>

          <div style={{ display: 'flex', alignItems: 'center', gap: '8px', fontSize: '0.86rem', color: 'rgba(255, 255, 255, 0.78)', flexWrap: 'wrap' }}>
            <button
              type="button"
              onClick={() => navigate(`/artist/${encodeURIComponent(albumArtist)}`)}
              className="hover-underline"
              style={{ fontWeight: 700, color: '#ffffff' }}
            >
              {albumArtist}
            </button>
            {albumTracks.length > 0 && (
              <>
                <span>•</span>
                <span>{albumTracks.length} {albumTracks.length === 1 ? 'track' : 'tracks'}</span>
              </>
            )}
            {totalMinutes > 0 && (
              <>
                <span>•</span>
                <span>{totalMinutes} min</span>
              </>
            )}
            {albumMeta?.year && (
              <>
                <span>•</span>
                <span>{albumMeta.year}</span>
              </>
            )}
          </div>
        </div>
      </section>

      {/* Action Controls */}
      <div style={{ display: 'flex', alignItems: 'center', gap: '10px', flexWrap: 'wrap' }}>
        <button
          type="button"
          onClick={handlePlayAll}
          disabled={albumTracks.length === 0}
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
            opacity: albumTracks.length === 0 ? 0.5 : 1,
            cursor: albumTracks.length === 0 ? 'not-allowed' : 'pointer'
          }}
        >
          <Play size={16} fill="currentColor" />
          <span>Play Album</span>
        </button>

        <button
          type="button"
          onClick={handleShuffleAll}
          disabled={albumTracks.length === 0}
          className="echo-chip"
          style={{ padding: '10px 18px', color: 'var(--text-primary)' }}
        >
          <Shuffle size={15} />
          <span>Shuffle</span>
        </button>
      </div>

      {/* Album Tracks */}
      <TrackList
        tracks={albumTracks}
        onOpenAddToPlaylist={onOpenAddToPlaylist}
        emptyMessage={loading ? 'Loading album tracks...' : `No tracks found for ${albumTitle}.`}
      />
    </div>
  );
}
