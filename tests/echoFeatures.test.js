import test from 'node:test';
import assert from 'node:assert/strict';

import { insertPlayNextTrack } from '../src/services/playbackUtils.js';
import { cleanTrackMetadata } from '../src/services/lyricsService.js';
import {
  EQ_FREQUENCIES,
  EQ_PRESETS,
  clampBandGain,
  clampPreampGain,
  normalizeEqSettings,
  getSavedEqSettings,
  saveEqSettings,
  getEqPresetById
} from '../src/services/audioEqualizerService.js';
import {
  setAudioGraphProcessor,
  getAudioGraphStatus
} from '../src/services/ambientAudioVisualizer.js';
import {
  extractTrackCredits,
  fetchSongDna
} from '../src/services/songDnaService.js';
import {
  classifyTrackVibe,
  recordListeningSlice,
  computeListeningSummary,
  clearListeningStats
} from '../src/services/listeningStatsService.js';
import { storage } from '../src/services/storage.js';

const mockValues = new Map();
globalThis.localStorage = {
  getItem: (key) => (mockValues.has(key) ? mockValues.get(key) : null),
  setItem: (key, value) => mockValues.set(key, String(value)),
  removeItem: (key) => mockValues.delete(key)
};

test('insertPlayNextTrack inserts right after current queueIndex and deduplicates cleanly', () => {
  const t1 = { id: '1', title: 'One' };
  const t2 = { id: '2', title: 'Two' };
  const t3 = { id: '3', title: 'Three' };
  const t4 = { id: '4', title: 'Four' };

  // Insert brand new track after index 0
  const r1 = insertPlayNextTrack([t1, t2, t3], 0, t4);
  assert.deepEqual(r1.queue.map(t => t.id), ['1', '4', '2', '3']);
  assert.equal(r1.queueIndex, 0);

  // Move track already later in queue right next to index 0
  const r2 = insertPlayNextTrack([t1, t2, t3], 0, t3);
  assert.deepEqual(r2.queue.map(t => t.id), ['1', '3', '2']);
  assert.equal(r2.queueIndex, 0);

  // Move track that was before current index right after current index and adjust index
  const r3 = insertPlayNextTrack([t1, t2, t3], 1, t1);
  assert.deepEqual(r3.queue.map(t => t.id), ['2', '1', '3']);
  assert.equal(r3.queueIndex, 0);

  // No-op if track is already currently playing
  const r4 = insertPlayNextTrack([t1, t2], 0, t1);
  assert.deepEqual(r4.queue.map(t => t.id), ['1', '2']);
});

test('cleanTrackMetadata removes Echo-style CJK tags, // comments, and #hashtags', () => {
  const cleaned = cleanTrackMetadata('Night Dancer 【Official MV】 // 2024 #jpop', 'imase - Topic');
  assert.equal(cleaned.trackName, 'Night Dancer');
  assert.equal(cleaned.primaryArtist, 'imase');
});

test('Equalizer service clamps gains, persists per user, and wires processor safely', () => {
  assert.equal(EQ_FREQUENCIES.length, 10);
  assert.ok(EQ_PRESETS.some(p => p.id === 'bass_boost'));
  assert.equal(clampBandGain(18), 12);
  assert.equal(clampBandGain(-20), -12);
  assert.equal(clampPreampGain(10), 6);

  const saved = saveEqSettings({ enabled: true, presetId: 'bass_boost', preamp: -1.5, bands: [6, 5, 3] }, 'alice');
  assert.equal(saved.bands.length, 10);
  assert.equal(saved.bands[0], 6);

  const loadedAlice = getSavedEqSettings('alice');
  const loadedBob = getSavedEqSettings('bob');
  assert.equal(loadedAlice.enabled, true);
  assert.equal(loadedAlice.presetId, 'bass_boost');
  assert.equal(loadedBob.enabled, false);
  assert.equal(getEqPresetById('vocal').name, 'Vocal Clarity');

  // Non-browser environment audio graph guard
  assert.equal(setAudioGraphProcessor(null), null);
  assert.equal(getAudioGraphStatus().isConnected, false);
});

test('Listening stats deduplicates plays per session and computes weekly vibe summary', () => {
  clearListeningStats('stats-user');

  const songA = { id: 's1', title: 'Midnight Lofi Chill', artist: 'Artist One', genre: 'Lo-Fi' };
  const songB = { id: 's2', title: 'High Energy Anthem', artist: 'Artist Two', genre: 'EDM' };

  assert.equal(classifyTrackVibe(songA), 'Chill');
  assert.equal(classifyTrackVibe(songB), 'Energetic');

  // Multiple progress slices inside same playback session should count as 1 play
  recordListeningSlice({ userId: 'stats-user', track: songA, deltaMs: 10000, sessionId: 'sess-1', countAsPlay: true });
  recordListeningSlice({ userId: 'stats-user', track: songA, deltaMs: 15000, sessionId: 'sess-1', countAsPlay: true });
  recordListeningSlice({ userId: 'stats-user', track: songB, deltaMs: 5000, sessionId: 'sess-2', countAsPlay: true });

  const summary = computeListeningSummary('stats-user');
  assert.equal(summary.totalPlays, 2);
  assert.equal(summary.totalPlayMs, 30000);
  assert.equal(summary.uniqueSongsCount, 2);
  assert.equal(summary.uniqueArtistsCount, 2);
  assert.equal(summary.dominantVibe, 'Chill');
  assert.equal(summary.topSongs[0].id, 's1');
  assert.equal(summary.topSongs[0].playCount, 1);
});

test('Song DNA service extracts credits and caches Wikipedia artist/story safely', async () => {
  let fetchCount = 0;
  const mockFetch = async (url) => {
    fetchCount += 1;
    if (url.includes('page/summary/Arijit_Singh')) {
      return {
        ok: true,
        json: async () => ({
          title: 'Arijit Singh',
          description: 'Indian playback singer',
          extract: 'Arijit Singh is an Indian playback singer and music composer.'
        })
      };
    }
    if (url.includes('page/summary/Kesariya_(song)')) {
      return {
        ok: true,
        json: async () => ({
          title: 'Kesariya (song)',
          description: '2022 song by Arijit Singh',
          extract: 'Kesariya is a Hindi song from the 2022 soundtrack Brahmastra.'
        })
      };
    }
    return { ok: false };
  };

  const track = {
    id: 'dna-1',
    title: 'Kesariya (From "Brahmastra")',
    artist: 'Arijit Singh, Pritam',
    album: 'Brahmastra',
    year: '2022',
    genre: 'Bollywood',
    source: 'saavn_cdn'
  };

  const credits = extractTrackCredits(track);
  assert.equal(credits.cleanTitle, 'Kesariya');
  assert.equal(credits.primaryArtist, 'Arijit Singh');
  assert.equal(credits.sourceLabel, 'JioSaavn 320 kbps');

  const dna1 = await fetchSongDna(track, mockFetch);
  assert.ok(dna1.artistBio?.extract.includes('playback singer'));
  assert.ok(dna1.songStory?.extract.includes('Brahmastra'));

  const countAfterFirst = fetchCount;
  const dna2 = await fetchSongDna(track, mockFetch);
  assert.equal(fetchCount, countAfterFirst, 'Second call should use cache without duplicate network fetches');
  assert.equal(dna2.artistBio.title, 'Arijit Singh');
});

test('Library backup payload validation protects against corrupted or non-NOIR files', () => {
  const payload = storage.createLibraryBackupPayload({
    likedSongs: [{ id: 't1', title: 'Track 1', artist: 'Artist 1' }],
    playlists: [{ id: 'p1', name: 'My Mix', tracks: [{ id: 't1', title: 'Track 1', artist: 'Artist 1' }] }],
    recentlyPlayed: [{ id: 't1', title: 'Track 1', artist: 'Artist 1' }]
  });

  const validRes = storage.validateLibraryBackupPayload(JSON.stringify(payload));
  assert.equal(validRes.valid, true);
  assert.equal(validRes.data.likedSongs.length, 1);
  assert.equal(validRes.data.playlists.length, 1);

  assert.equal(storage.validateLibraryBackupPayload('{bad json').valid, false);
  assert.equal(storage.validateLibraryBackupPayload({ app: 'OTHER', version: 1, data: {} }).valid, false);
  assert.equal(storage.validateLibraryBackupPayload({ app: 'NOIR', version: 1, data: {} }).valid, false);
});

test('Excluded tracks stay scoped per user account', () => {
  const track = { id: 'ex-1', title: 'Skip Forever', artist: 'Some Artist' };
  storage.addExcludedTrack(track, 'user-a');
  assert.equal(storage.getExcludedTracks('user-a').length, 1);
  assert.equal(storage.getExcludedTracks('user-b').length, 0);

  storage.removeExcludedTrack('ex-1', 'user-a');
  assert.equal(storage.getExcludedTracks('user-a').length, 0);
});
