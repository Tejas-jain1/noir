import React, { useState, useEffect } from 'react';
import { useLibrary } from '../context/LibraryContext';
import {
  Sparkles,
  Check,
  X,
  User,
  Compass,
  ChevronRight
} from 'lucide-react';

const GENRES = [
  { id: 'lofi', name: 'Lo-Fi & Chill', icon: '🎧' },
  { id: 'rap', name: 'Hip-Hop & Rap', icon: '🎤' },
  { id: 'bollywood', name: 'Bollywood Hits', icon: '✨' },
  { id: 'punjabi', name: 'Punjabi & Desi', icon: '🔥' },
  { id: 'pop', name: 'Pop & Chartbusters', icon: '🌟' },
  { id: 'indie', name: 'Indie & Acoustic', icon: '🎸' },
  { id: 'edm', name: 'EDM & Dance', icon: '⚡' },
  { id: 'rnb', name: 'R&B & Soul', icon: '🎷' },
  { id: 'romantic', name: 'Romantic & Love', icon: '💖' },
  { id: 'sad', name: 'Sad & Melancholy', icon: '🌧️' },
  { id: 'rock', name: 'Rock & Metal', icon: '🎸' },
  { id: 'devotional', name: 'Devotional & Sufi', icon: '🪔' }
];

const ARTISTS = [
  { name: 'Arijit Singh', image: 'https://c.saavncdn.com/artists/Arijit_Singh_004_20241118063717_150x150.jpg' },
  { name: 'The Weeknd', image: 'https://c.saavncdn.com/artists/The_Weeknd_002_20241003071400_150x150.jpg' },
  { name: 'Diljit Dosanjh', image: 'https://c.saavncdn.com/artists/Diljit_Dosanjh_005_20231025073054_150x150.jpg' },
  { name: 'AP Dhillon', image: 'https://c.saavncdn.com/artists/AP_Dhillon_004_20251023102150_150x150.jpg' },
  { name: 'Taylor Swift', image: 'https://c.saavncdn.com/artists/Taylor_Swift_003_20200226074119_150x150.jpg' },
  { name: 'Sidhu Moose Wala', image: 'https://c.saavncdn.com/artists/Sidhu_Moose_Wala_004_20250617183705_150x150.jpg' },
  { name: 'Kendrick Lamar', image: 'https://c.saavncdn.com/artists/Kendrick_Lamar_150x150.jpg' },
  { name: 'Drake', image: 'https://c.saavncdn.com/artists/Drake_006_20260520062317_150x150.jpg' },
  { name: 'Shreya Ghoshal', image: 'https://c.saavncdn.com/artists/Shreya_Ghoshal_007_20241101074144_150x150.jpg' },
  { name: 'Pritam', image: 'https://c.saavncdn.com/artists/Pritam_Chakraborty-20170711073326_150x150.jpg' },
  { name: 'Dua Lipa', image: 'https://c.saavncdn.com/artists/Dua_Lipa_004_20231120090922_150x150.jpg' },
  { name: 'Atif Aslam', image: 'https://c.saavncdn.com/artists/Atif_Aslam_150x150.jpg' },
  { name: 'Billie Eilish', image: 'https://c.saavncdn.com/artists/Billie_Eilish_20190211151539_150x150.jpg' },
  { name: 'Anuv Jain', image: 'https://c.saavncdn.com/artists/Anuv_Jain_001_20231206073013_150x150.jpg' },
  { name: 'Coldplay', image: 'https://c.saavncdn.com/artists/Coldplay_002_20241003070447_150x150.jpg' },
  { name: 'Divine', image: 'https://c.saavncdn.com/artists/DIVINE_006_20250911071442_150x150.jpg' }
];

export default function InterestPickerModal({ isOpen, onClose }) {
  const { userPreferences, saveUserPreferences, showToast } = useLibrary();

  const [selectedGenres, setSelectedGenres] = useState([]);
  const [selectedArtists, setSelectedArtists] = useState([]);
  const [activeTab, setActiveTab] = useState('genres');

  useEffect(() => {
    if (userPreferences) {
      if (Array.isArray(userPreferences.genres)) setSelectedGenres(userPreferences.genres);
      if (Array.isArray(userPreferences.artists)) setSelectedArtists(userPreferences.artists);
    }
  }, [userPreferences]);

  if (!isOpen) return null;

  const toggleGenre = (genreName) => {
    setSelectedGenres(prev =>
      prev.includes(genreName) ? prev.filter(g => g !== genreName) : [...prev, genreName]
    );
  };

  const toggleArtist = (artistName) => {
    setSelectedArtists(prev =>
      prev.includes(artistName) ? prev.filter(a => a !== artistName) : [...prev, artistName]
    );
  };

  const totalSelected = selectedGenres.length + selectedArtists.length;

  const handleSave = async () => {
    const updated = {
      genres: selectedGenres,
      artists: selectedArtists,
      onboarding_completed: true,
      updated_at: new Date().toISOString()
    };
    await saveUserPreferences(updated);
    showToast('Your music vibe is saved! Search & recommendations updated.', 'success');
    onClose();
  };

  const handleSkip = async () => {
    const updated = {
      genres: selectedGenres.length > 0 ? selectedGenres : ['Lo-Fi & Chill', 'Bollywood Hits'],
      artists: selectedArtists.length > 0 ? selectedArtists : ['Arijit Singh', 'The Weeknd'],
      onboarding_completed: true,
      updated_at: new Date().toISOString()
    };
    await saveUserPreferences(updated);
    onClose();
  };

  return (
    <div className="settings-modal-overlay" onClick={onClose}>
      <div
        className="settings-modal-card animate-slide-up"
        onClick={(e) => e.stopPropagation()}
        style={{ maxWidth: '560px' }}
      >
        {/* Header */}
        <div className="settings-modal-header">
          <div style={{ display: 'flex', alignItems: 'center', gap: '10px' }}>
            <div
              style={{
                width: '36px',
                height: '36px',
                borderRadius: '12px',
                backgroundColor: 'var(--echo-accent-soft)',
                color: 'var(--echo-accent)',
                display: 'flex',
                alignItems: 'center',
                justifyContent: 'center'
              }}
            >
              <Sparkles size={18} />
            </div>
            <div>
              <h2 style={{ fontFamily: 'var(--font-display)', fontSize: '1.15rem', fontWeight: 800, margin: 0 }}>
                Personalize Your Sound
              </h2>
              <p style={{ fontSize: '0.76rem', color: 'var(--text-secondary)', margin: '2px 0 0' }}>
                Choose genres &amp; artists for tailored mixes
              </p>
            </div>
          </div>

          <button
            type="button"
            onClick={onClose}
            className="echo-circle-btn"
            style={{ width: '34px', height: '34px' }}
          >
            <X size={16} />
          </button>
        </div>

        {/* Echo Segmented Tab Switcher */}
        <div style={{ padding: '14px 20px 0' }}>
          <div className="echo-segmented-control">
            <button
              type="button"
              onClick={() => setActiveTab('genres')}
              className={`echo-segmented-btn ${activeTab === 'genres' ? 'active' : ''}`}
            >
              <Compass size={14} />
              <span>Genres ({selectedGenres.length})</span>
            </button>

            <button
              type="button"
              onClick={() => setActiveTab('artists')}
              className={`echo-segmented-btn ${activeTab === 'artists' ? 'active' : ''}`}
            >
              <User size={14} />
              <span>Artists ({selectedArtists.length})</span>
            </button>
          </div>
        </div>

        {/* Scrollable Selection Grid */}
        <div style={{ flex: 1, overflowY: 'auto', padding: '18px 20px', maxHeight: '380px' }}>
          {activeTab === 'genres' ? (
            <div style={{ display: 'grid', gridTemplateColumns: 'repeat(auto-fill, minmax(145px, 1fr))', gap: '10px' }}>
              {GENRES.map((g) => {
                const isSelected = selectedGenres.includes(g.name);
                return (
                  <button
                    key={g.id}
                    type="button"
                    onClick={() => toggleGenre(g.name)}
                    className={`echo-chip ${isSelected ? 'active' : ''}`}
                    style={{
                      padding: '12px 14px',
                      borderRadius: 'var(--radius-lg)',
                      justifyContent: 'flex-start',
                      width: '100%'
                    }}
                  >
                    <span style={{ fontSize: '1.05rem' }}>{g.icon}</span>
                    <span style={{ flex: 1, whiteSpace: 'nowrap', overflow: 'hidden', textOverflow: 'ellipsis', textAlign: 'left' }}>
                      {g.name}
                    </span>
                    {isSelected && <Check size={14} style={{ flexShrink: 0 }} />}
                  </button>
                );
              })}
            </div>
          ) : (
            <div style={{ display: 'grid', gridTemplateColumns: 'repeat(auto-fill, minmax(136px, 1fr))', gap: '10px' }}>
              {ARTISTS.map((artist) => {
                const isSelected = selectedArtists.includes(artist.name);
                return (
                  <button
                    key={artist.name}
                    type="button"
                    onClick={() => toggleArtist(artist.name)}
                    style={{
                      padding: '10px 12px',
                      borderRadius: 'var(--radius-lg)',
                      backgroundColor: isSelected ? 'var(--echo-accent-soft)' : 'var(--bg-card)',
                      color: 'var(--text-primary)',
                      border: isSelected ? '1.5px solid var(--echo-accent)' : '1px solid var(--border-subtle)',
                      display: 'flex',
                      alignItems: 'center',
                      gap: '10px',
                      fontSize: '0.8rem',
                      fontWeight: 650,
                      cursor: 'pointer',
                      textAlign: 'left',
                      transition: 'all var(--transition-fast)'
                    }}
                  >
                    <div
                      style={{
                        width: '36px',
                        height: '36px',
                        borderRadius: '50%',
                        overflow: 'hidden',
                        flexShrink: 0,
                        backgroundColor: 'var(--bg-surface)',
                        display: 'flex',
                        alignItems: 'center',
                        justifyContent: 'center'
                      }}
                    >
                      <img
                        src={artist.image}
                        alt={artist.name}
                        loading="lazy"
                        style={{ width: '100%', height: '100%', objectFit: 'cover' }}
                        onError={(e) => {
                          e.target.style.display = 'none';
                        }}
                      />
                    </div>

                    <span style={{ flex: 1, whiteSpace: 'nowrap', overflow: 'hidden', textOverflow: 'ellipsis' }}>
                      {artist.name}
                    </span>

                    {isSelected && (
                      <div
                        style={{
                          width: '18px',
                          height: '18px',
                          borderRadius: '50%',
                          backgroundColor: 'var(--echo-accent)',
                          color: '#ffffff',
                          display: 'flex',
                          alignItems: 'center',
                          justifyContent: 'center',
                          flexShrink: 0
                        }}
                      >
                        <Check size={11} />
                      </div>
                    )}
                  </button>
                );
              })}
            </div>
          )}
        </div>

        {/* Footer */}
        <div style={{ padding: '14px 20px', borderTop: '1px solid var(--border-subtle)', display: 'flex', alignItems: 'center', justifyContent: 'space-between', backgroundColor: 'var(--bg-surface)' }}>
          <button
            type="button"
            onClick={handleSkip}
            style={{
              padding: '8px 12px',
              borderRadius: 'var(--radius-full)',
              color: 'var(--text-muted)',
              fontSize: '0.8rem',
              fontWeight: 600
            }}
          >
            Skip for now
          </button>

          <div style={{ display: 'flex', alignItems: 'center', gap: '10px' }}>
            <span style={{ fontSize: '0.76rem', color: 'var(--text-secondary)', fontWeight: 600 }}>
              {totalSelected > 0 ? `${totalSelected} selected` : 'Select at least 1'}
            </span>

            <button
              type="button"
              onClick={handleSave}
              disabled={totalSelected === 0}
              style={{
                display: 'inline-flex',
                alignItems: 'center',
                gap: '6px',
                padding: '9px 20px',
                borderRadius: 'var(--radius-full)',
                backgroundColor: totalSelected > 0 ? 'var(--accent-solid)' : 'var(--bg-surface)',
                color: totalSelected > 0 ? 'var(--accent-text)' : 'var(--text-muted)',
                fontSize: '0.84rem',
                fontWeight: 700,
                cursor: totalSelected > 0 ? 'pointer' : 'not-allowed',
                boxShadow: totalSelected > 0 ? 'var(--shadow-sm)' : 'none'
              }}
            >
              <span>Save &amp; Continue</span>
              <ChevronRight size={15} />
            </button>
          </div>
        </div>
      </div>
    </div>
  );
}
