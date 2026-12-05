// NOIR Song DNA Service (Inspired by Echo Music's SongDnaBottomSheet & Wikipedia provider)
// Fetches track stories, album context, and artist biographies using Wikipedia REST/Search API
// with caching, in-flight deduplication, and clean track metadata extraction.

import { cleanTrackMetadata } from './lyricsService.js';

const dnaCache = new Map();
const inFlightRequests = new Map();
const DNA_CACHE_TTL_MS = 30 * 60 * 1000;
const MAX_DNA_CACHE = 100;

const MUSIC_KEYWORDS = [
  'music', 'singer', 'songwriter', 'composer', 'artist', 'band',
  'song', 'album', 'rapper', 'producer', 'playback', 'soundtrack', 'musician', 'duo'
];

function trimCache() {
  if (dnaCache.size >= MAX_DNA_CACHE) {
    const oldestKey = dnaCache.keys().next().value;
    dnaCache.delete(oldestKey);
  }
}

export async function fetchWikiSummary(title, fetchImpl = fetch) {
  if (!title || !String(title).trim()) return null;
  const slug = encodeURIComponent(String(title).trim().replace(/\s+/g, '_'));
  try {
    const res = await fetchImpl(`https://en.wikipedia.org/api/rest_v1/page/summary/${slug}`, {
      headers: { Accept: 'application/json' }
    });
    if (!res.ok) return null;
    const data = await res.json();
    if (!data?.extract || /may refer to/i.test(data.extract)) return null;
    return {
      title: data.title || title,
      description: data.description || '',
      extract: data.extract,
      thumbnail: data.thumbnail?.source || null,
      url: data.content_urls?.desktop?.page || `https://en.wikipedia.org/wiki/${slug}`
    };
  } catch {
    return null;
  }
}

export async function searchWikiSummary(query, filterKeywords = MUSIC_KEYWORDS, fetchImpl = fetch) {
  if (!query || !String(query).trim()) return null;
  try {
    const url = `https://en.wikipedia.org/w/api.php?action=query&list=search&srsearch=${encodeURIComponent(query.trim())}&utf8=&format=json&origin=*`;
    const res = await fetchImpl(url);
    if (!res.ok) return null;
    const data = await res.json();
    const results = data?.query?.search || [];

    for (const item of results.slice(0, 5)) {
      const hay = `${item.title || ''} ${item.snippet || ''}`.toLowerCase();
      if (filterKeywords.length === 0 || filterKeywords.some(kw => hay.includes(kw))) {
        const summary = await fetchWikiSummary(item.title, fetchImpl);
        if (summary?.extract) return summary;
      }
    }
    return null;
  } catch {
    return null;
  }
}

export async function fetchArtistBio(artistName, fetchImpl = fetch) {
  const clean = String(artistName || '').replace(/\s*-\s*Topic|\s*\([^)]*\)/gi, '').trim();
  if (!clean) return null;

  const direct =
    (await fetchWikiSummary(`${clean} (musician)`, fetchImpl)) ||
    (await fetchWikiSummary(`${clean} (singer)`, fetchImpl)) ||
    (await fetchWikiSummary(`${clean} (composer)`, fetchImpl)) ||
    (await fetchWikiSummary(`${clean} (band)`, fetchImpl));
  if (direct) return direct;

  const plain = await fetchWikiSummary(clean, fetchImpl);
  if (plain) {
    const combined = `${plain.description} ${plain.extract}`.toLowerCase();
    if (MUSIC_KEYWORDS.some(kw => combined.includes(kw))) {
      return plain;
    }
  }

  return searchWikiSummary(clean, MUSIC_KEYWORDS, fetchImpl);
}

export async function fetchSongStory(songTitle, artistName = '', albumTitle = '', fetchImpl = fetch) {
  const { trackName } = cleanTrackMetadata(songTitle, artistName);
  const cleanTitle = (trackName || songTitle || '').trim();
  const primaryArtist = String(artistName || '').split(',')[0].trim();

  if (cleanTitle) {
    const direct =
      (await fetchWikiSummary(`${cleanTitle} (song)`, fetchImpl)) ||
      (primaryArtist ? await fetchWikiSummary(`${cleanTitle} (${primaryArtist} song)`, fetchImpl) : null);
    if (direct) return direct;

    const searchResult = await searchWikiSummary(
      primaryArtist ? `${cleanTitle} ${primaryArtist} song` : `${cleanTitle} song`,
      ['song', 'single', 'track', 'soundtrack', 'music', 'album'],
      fetchImpl
    );
    if (searchResult) return searchResult;
  }

  const cleanAlbum = String(albumTitle || '').trim();
  if (cleanAlbum && !['single', 'unknown album', cleanTitle.toLowerCase()].includes(cleanAlbum.toLowerCase())) {
    const albumDirect =
      (await fetchWikiSummary(`${cleanAlbum} (soundtrack)`, fetchImpl)) ||
      (await fetchWikiSummary(`${cleanAlbum} (album)`, fetchImpl));
    if (albumDirect) return albumDirect;

    return searchWikiSummary(
      `${cleanAlbum} ${primaryArtist || ''} album soundtrack`.trim(),
      ['album', 'soundtrack', 'film', 'music', 'song'],
      fetchImpl
    );
  }

  return null;
}

export function extractTrackCredits(track) {
  if (!track) return {};
  const { trackName, primaryArtist, artistCandidates } = cleanTrackMetadata(track.title, track.artist);
  const rawArtists = Array.isArray(artistCandidates) && artistCandidates.length > 0
    ? artistCandidates
    : String(track.artist || '').split(',').map(s => s.trim()).filter(Boolean);

  return {
    cleanTitle: trackName || track.title || 'Unknown Title',
    primaryArtist: primaryArtist || rawArtists[0] || 'Unknown Artist',
    performers: rawArtists,
    album: track.canonicalAlbum || track.album || '',
    releaseYear: track.year || (track.releaseDate ? String(track.releaseDate).slice(0, 4) : ''),
    genre: track.genre || '',
    language: track.language || '',
    durationFormatted: track.durationFormatted || '',
    sourceLabel: track.source === 'saavn_cdn' ? 'JioSaavn 320 kbps' : 'Catalog Stream'
  };
}

export async function fetchSongDna(track, fetchImpl = fetch) {
  if (!track || !track.title) {
    return { credits: extractTrackCredits(track), artistBio: null, songStory: null };
  }

  const credits = extractTrackCredits(track);
  const cacheKey = `${track.id || credits.cleanTitle.toLowerCase()}__${credits.primaryArtist.toLowerCase()}`;

  const cached = dnaCache.get(cacheKey);
  if (cached && (Date.now() - cached.ts) < DNA_CACHE_TTL_MS) {
    return cached.data;
  }

  if (inFlightRequests.has(cacheKey)) {
    return inFlightRequests.get(cacheKey);
  }

  const promise = Promise.all([
    fetchArtistBio(credits.primaryArtist, fetchImpl),
    fetchSongStory(track.title, credits.primaryArtist, credits.album, fetchImpl)
  ]).then(([artistBio, songStory]) => {
    const data = { credits, artistBio, songStory };
    trimCache();
    dnaCache.set(cacheKey, { data, ts: Date.now() });
    inFlightRequests.delete(cacheKey);
    return data;
  }).catch(() => {
    inFlightRequests.delete(cacheKey);
    return { credits, artistBio: null, songStory: null };
  });

  inFlightRequests.set(cacheKey, promise);
  return promise;
}
