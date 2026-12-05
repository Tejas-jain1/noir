import React, { useState } from 'react';
import { useLibrary } from '../context/LibraryContext';
import { X, PlusCircle, FolderHeart } from 'lucide-react';
import { useNavigate } from 'react-router-dom';

export default function CreatePlaylistModal({ isOpen, onClose }) {
  const { createPlaylist } = useLibrary();
  const navigate = useNavigate();

  const [name, setName] = useState('');
  const [description, setDescription] = useState('');

  if (!isOpen) return null;

  const handleSubmit = (e) => {
    e.preventDefault();
    if (!name.trim()) return;

    const newPl = createPlaylist(name, description);
    setName('');
    setDescription('');
    onClose();
    if (newPl?.id) {
      navigate(`/playlist/${newPl.id}`);
    }
  };

  return (
    <div
      className="settings-modal-overlay"
      style={{ zIndex: 3600 }}
      onClick={onClose}
    >
      <div
        className="settings-modal-card animate-slide-up"
        onClick={(e) => e.stopPropagation()}
        style={{ maxWidth: '440px' }}
      >
        <div className="settings-modal-header">
          <div style={{ display: 'flex', alignItems: 'center', gap: '10px' }}>
            <FolderHeart size={20} style={{ color: 'var(--echo-accent)' }} />
            <h3 style={{ fontFamily: 'var(--font-display)', fontSize: '1.2rem', fontWeight: 800, margin: 0 }}>
              New Playlist
            </h3>
          </div>
          <button
            type="button"
            onClick={onClose}
            className="echo-circle-btn"
            style={{ width: '34px', height: '34px' }}
          >
            <X size={18} />
          </button>
        </div>

        <form onSubmit={handleSubmit} className="settings-modal-body" style={{ gap: '16px' }}>
          <div>
            <label style={{ fontSize: '0.8rem', fontWeight: 700, display: 'block', marginBottom: '6px', color: 'var(--text-secondary)' }}>
              Playlist Name
            </label>
            <input
              type="text"
              required
              autoFocus
              value={name}
              onChange={(e) => setName(e.target.value)}
              placeholder="e.g. Midnight Beats, Driving Anthems..."
              style={{
                width: '100%',
                height: '44px',
                padding: '0 16px',
                borderRadius: 'var(--radius-full)',
                backgroundColor: 'var(--bg-input)',
                border: '1px solid var(--border-medium)',
                color: 'var(--text-primary)',
                fontSize: '0.88rem'
              }}
            />
          </div>

          <div>
            <label style={{ fontSize: '0.8rem', fontWeight: 700, display: 'block', marginBottom: '6px', color: 'var(--text-secondary)' }}>
              Description (Optional)
            </label>
            <textarea
              rows={3}
              value={description}
              onChange={(e) => setDescription(e.target.value)}
              placeholder="Add a vibe or mood description..."
              style={{
                width: '100%',
                padding: '12px 16px',
                borderRadius: 'var(--radius-lg)',
                backgroundColor: 'var(--bg-input)',
                border: '1px solid var(--border-medium)',
                color: 'var(--text-primary)',
                fontSize: '0.88rem',
                resize: 'none'
              }}
            />
          </div>

          <div style={{ display: 'flex', justifyContent: 'flex-end', gap: '10px', marginTop: '6px' }}>
            <button
              type="button"
              onClick={onClose}
              className="echo-chip"
              style={{ padding: '10px 18px', fontSize: '0.85rem' }}
            >
              Cancel
            </button>
            <button
              type="submit"
              style={{
                padding: '10px 22px',
                borderRadius: 'var(--radius-full)',
                backgroundColor: 'var(--accent-solid)',
                color: 'var(--accent-text)',
                fontSize: '0.85rem',
                fontWeight: 700,
                display: 'inline-flex',
                alignItems: 'center',
                gap: '7px',
                boxShadow: 'var(--shadow-sm)'
              }}
            >
              <PlusCircle size={16} />
              <span>Create Playlist</span>
            </button>
          </div>
        </form>
      </div>
    </div>
  );
}
