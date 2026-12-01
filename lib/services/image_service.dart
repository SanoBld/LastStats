// lib/services/image_service.dart
//
// Resolves artwork URLs: Apple Music first, then the ranking in [defaultOrder].
// Downloads and caches image bytes via OfflineImageCache for offline use.
//
// Main entry points:
//   resolveArtist / resolveAlbum / resolveTrack  → URL string (fast, cached)
//   widgetImage(url, ...)                        → offline-capable Widget
//   prefetchBytes(url)                           → background download

import 'data_source.dart';
import 'lfm_in_lb.dart';
import 'dart:convert';
import 'package:flutter/material.dart' show Theme;
import 'package:flutter/widgets.dart';
import 'package:http/http.dart' as http;
import 'package:shared_preferences/shared_preferences.dart';
import 'offline_image_cache.dart';
import 'storage_manager.dart';
import '../l10n/extra_strings.dart';

class ImageService {
  ImageService._();

  static const _placeholder = '2a96cbd8b46e442fc41c2b86b821562f';
  static const _timeout     = Duration(seconds: 6);
  static const _diskPrefix  = 'imgcache_';
  static const _diskTtlMs   = 7 * 24 * 60 * 60 * 1000;
  static const _artistFixFlag = 'artistimgfix_v1';
  static const _titleFixFlag  = 'titleimgfix_v1';
  static const _orderFlag     = 'imgorder_v2';

  // In-memory URL cache (session).
  // BUG FIX: this used to be a plain Map with no size limit. On a long
  // session (lots of scrolling through history/charts/search), every
  // artist/album/track ever looked up stayed in RAM forever — this was
  // one of the causes of the app using more and more memory the longer
  // it stayed open. LinkedHashMap + a hard cap turns it into a simple
  // LRU cache: oldest-used entries are dropped once the cap is hit.
  static final Map<String, String> _mem = {};
  // Which source produced each cache key's URL — for the small attribution
  // label shown under artwork. Keyed by the same `key` used in `_mem`.
  static final Map<String, String> _sourceOf = {};
  // Max entries kept in RAM at once. Disk cache (SharedPreferences) still
  // has everything, so nothing is lost — it just gets re-read from disk
  // instead of staying in memory forever.
  static const int _memCap = 4000;

  // Marks [key] as recently used and trims the cache if it grew past the
  // cap. Call this every time an entry is read or written.
  static void _touch(String key) {
    final url = _mem.remove(key);
    if (url != null) _mem[key] = url; // re-insert = moves to "most recent"
    final src = _sourceOf.remove(key);
    if (src != null) _sourceOf[key] = src;
    while (_mem.length > _memCap) {
      final oldest = _mem.keys.first;
      _mem.remove(oldest);
      _sourceOf.remove(oldest);
    }
  }

  static SharedPreferences? _prefs;
  static bool _diskLoaded = false;

  // ── URL cache (metadata only, not bytes) ──────────────────────────────────

  static Future<void> init() => _ensureDiskCache();

  static Future<void> _ensureDiskCache() async {
    if (_diskLoaded) return;
    _diskLoaded = true;
    try {
      _prefs ??= await SharedPreferences.getInstance();
      // One-time reset for the new source ranking (Apple Music first): drop
      // the saved order and every URL resolved with the previous one.
      if (_prefs!.getBool(_orderFlag) != true) {
        await _prefs!.remove('ls_img_order');
        for (final k in _prefs!.getKeys().toList()) {
          if (k.startsWith(_diskPrefix)) await _prefs!.remove(k);
        }
        await _prefs!.setBool(_orderFlag, true);
      }
      // One-time purge: artist photos resolved with the old, too-loose name
      // matching may be wrong (homonyms, "Drake" -> "Drake Bell"...). Drop
      // every cached artist photo once so they are re-resolved correctly.
      if (_prefs!.getBool(_artistFixFlag) != true) {
        for (final k in _prefs!.getKeys().toList()) {
          if (k.startsWith('${_diskPrefix}artist|')) await _prefs!.remove(k);
        }
        await _prefs!.setBool(_artistFixFlag, true);
      }
      // Same for album and track covers (old matching accepted any title
      // that merely contained the searched one, and never checked the artist).
      if (_prefs!.getBool(_titleFixFlag) != true) {
        for (final k in _prefs!.getKeys().toList()) {
          if (k.startsWith('${_diskPrefix}album|') || k.startsWith('${_diskPrefix}track|')) {
            await _prefs!.remove(k);
          }
        }
        await _prefs!.setBool(_titleFixFlag, true);
      }
      final now = DateTime.now().millisecondsSinceEpoch;
      for (final k in _prefs!.getKeys()) {
        if (!k.startsWith(_diskPrefix)) continue;
        final raw = _prefs!.getString(k);
        if (raw == null) continue;
        try {
          final e   = jsonDecode(raw) as Map<String, dynamic>;
          final ts  = (e['ts'] as num?)?.toInt() ?? 0;
          final url = (e['url'] as String?) ?? '';
          final src = (e['source'] as String?) ?? '';
          // Entries cached before source-tracking existed have no 'source'
          // field — rather than show a guessed/fake source for those, drop
          // them so they get re-resolved (and properly tagged) next time.
          if (url.isEmpty || src.isEmpty || (now - ts) > _diskTtlMs) {
            _prefs!.remove(k).ignore();
            continue;
          }
          _mem[k.substring(_diskPrefix.length)] = url;
          _sourceOf[k.substring(_diskPrefix.length)] = src;
        } catch (_) { _prefs!.remove(k).ignore(); }
      }
    } catch (_) {}
  }

  static String? _getUrl(String key) {
    final url = _mem[key];
    if (url != null) _touch(key); // mark as recently used, keep it in RAM
    return url;
  }

  static Future<String> _persistUrl(String key, String url, [String source = '']) async {
    _mem[key] = url;
    if (source.isNotEmpty) _sourceOf[key] = source;
    _touch(key);
    if (url.isEmpty) return url;
    try {
      _prefs ??= await SharedPreferences.getInstance();
      await _prefs!.setString(
        '$_diskPrefix$key',
        jsonEncode({'url': url, 'ts': DateTime.now().millisecondsSinceEpoch, 'source': source}),
      );
    } catch (_) {}
    // Kick off background byte download.
    _cacheBytes(url);
    return url;
  }

  /// Human-readable, translated name of the source that provided the
  /// artwork currently cached for this artist/album/track — for the small
  /// gray attribution label shown under artwork. Returns '' if unknown.
  static String sourceLabel(String type, String artist, {String album = '', String track = ''}) {
    final key = switch (type) {
      'artist' => 'artist|$artist',
      'album'  => 'album|$artist|$album',
      'track'  => 'track|$artist|$track',
      _ => '',
    };
    final raw = _sourceOf[key];
    if (raw == null || raw.isEmpty) return '';
    return _sourceDisplayNames.containsKey(raw) ? tx('img_src_$raw') : '';
  }

  /// Bare brand name (e.g. "YouTube Music"), no "Source:" prefix — for
  /// composing into a longer label like "Artist · YouTube Music".
  static String sourceName(String type, String artist, {String album = '', String track = ''}) {
    final key = switch (type) {
      'artist' => 'artist|$artist',
      'album'  => 'album|$artist|$album',
      'track'  => 'track|$artist|$track',
      _ => '',
    };
    return _sourceDisplayNames[_sourceOf[key]] ?? '';
  }

  static const Map<String, String> _sourceDisplayNames = {
    'lastfm': 'Last.fm', 'ytmusic': 'YouTube Music', 'itunes': 'Apple Music',
    'deezer': 'Deezer', 'audiodb': 'TheAudioDB', 'musicbrainz': 'MusicBrainz',
    'wikipedia': 'Wikipedia',
  };

  

  static void _cacheBytes(String url) {
    if (url.isEmpty) return;
    OfflineImageCache.imageProvider(url).then((_) {
      StorageManager.enforceQuota().ignore();
    }).ignore();
  }

  // ── Public: resolve URL ───────────────────────────────────────────────────

  // ── Source order (chosen in Settings → API) ───────────────────────────────
  // Ranking used for every image (artists, albums, tracks), best first:
  //   1. apple        Apple Music: official artwork, highest resolution
  //   2. deezer       official, 1000 px, very wide catalog
  //   3. audiodb      curated artwork, smaller catalog
  //   4. ytmusic      wide catalog, but crops artist photos badly
  //   5. musicbrainz  reliable matches, many gaps
  //   6. lastfm       small covers, no artist photos any more
  //   7. wikipedia    plain text search, highest risk of a wrong picture
  static const defaultOrder = [
    'apple', 'deezer', 'audiodb', 'ytmusic', 'musicbrainz', 'lastfm', 'wikipedia',
  ];

  static Future<List<String>> _order() async {
    try {
      final p = await SharedPreferences.getInstance();
      final raw = p.getString('ls_img_order');
      if (raw != null) {
        final l = raw.split(',').where(defaultOrder.contains).toList();
        if (l.isNotEmpty) return l;
      }
    } catch (_) {}
    return defaultOrder;
  }

  // Runs the sources in the user's order; the first one with an image wins.
  static Future<String> _run(String key, String? lastfmUrl,
      Future<String> Function(String id) fetch,
      {Future<String> Function()? lfmInLb}) async {
    for (final id in await _order()) {
      if (id == 'lastfm') {
        if (!DataSource.lb && _ok(lastfmUrl)) {
          _cacheBytes(lastfmUrl!);
          return _persistUrl(key, lastfmUrl, 'lastfm');
        }
        // ListenBrainz mode: Last.fm is asked at its place in the order, only
        // if its "images" switch (Settings > API) is on.
        if (DataSource.lb && lfmInLb != null) {
          var u = '';
          try { u = await lfmInLb(); } catch (_) {}
          if (_ok(u)) {
            _cacheBytes(u);
            return _persistUrl(key, u, 'lastfm');
          }
        }
        continue;
      }
      String url = '';
      try { url = await fetch(id); } catch (_) {}
      if (url.isNotEmpty) {
        return _persistUrl(key, url, id == 'apple' ? 'itunes' : id);
      }
    }
    return _persistUrl(key, '');
  }

  static Future<String> resolveArtist(String artist, {String? lastfmUrl}) async {
    final key = 'artist|$artist';
    await _ensureDiskCache();
    final mem = _getUrl(key);
    if (mem != null) return mem;
    return _run(key, lastfmUrl, (id) async => switch (id) {
          'apple'       => await _appleArtist(artist),
          'ytmusic'     => await _ytMusicSearch(artist, 'artist', expectArtist: artist),
          'deezer'      => await _deezerArtist(artist),
          'audiodb'     => await _audioDbArtist(artist),
          'musicbrainz' => await _mbArtistImage(artist),
          'wikipedia'   => await _wikipediaImage(artist, expectName: artist, artist: true),
          _             => '',
        }, lfmInLb: () => LfmInLb.image(type: 'artist', artist: artist));
  }

  static Future<String> resolveAlbum(String album, String artist, {String? lastfmUrl}) async {
    final key = 'album|$artist|$album';
    await _ensureDiskCache();
    final mem = _getUrl(key);
    if (mem != null) return mem;
    return _run(key, lastfmUrl, (id) async => switch (id) {
          'apple'       => await _itunesSearch('$artist $album', 'album', null, artist, album),
          'ytmusic'     => await _ytMusicSearch('$artist $album', 'album', expectArtist: artist, expectTitle: album),
          'deezer'      => await _deezerAlbum(album, artist),
          'audiodb'     => await _audioDbAlbum(album, artist),
          'musicbrainz' => await _mbAlbum(album, artist),
          'wikipedia'   => await _wikipediaImage('$artist $album album', expectName: album),
          _             => '',
        }, lfmInLb: () => LfmInLb.image(type: 'album', artist: artist, album: album));
  }

  static Future<String> resolveTrack(String track, String artist,
      {String? lastfmUrl, String album = ''}) async {
    final key = 'track|$artist|$track';
    await _ensureDiskCache();
    final mem = _getUrl(key);
    if (mem != null) return mem;
    return _run(key, lastfmUrl, (id) async => switch (id) {
          'apple'       => await _itunesSearch('$artist $track', 'song', null, artist, track),
          'ytmusic'     => await _ytMusicSearch('$artist $track', 'song', expectArtist: artist, expectTitle: track),
          'deezer'      => await _deezerTrack(track, artist),
          'audiodb'     => await _audioDbTrack(track, artist),
          // Reuses the parent album cover when the caller knows it.
          'musicbrainz' => album.isEmpty ? '' : await _mbAlbum(album, artist),
          'wikipedia'   => await _wikipediaImage('$artist $track song', expectName: track),
          _             => '',
        }, lfmInLb: () => LfmInLb.image(type: 'track', artist: artist, track: track));
  }

  // ── Public: widget helper ─────────────────────────────────────────────────

  /// Drop-in replacement for Image.network — uses local cache when offline.
  static Widget widgetImage({
    required String url,
    double? width,
    double? height,
    BoxFit fit = BoxFit.cover,
    Widget? placeholder,
    Widget? errorWidget,
  }) => OfflineImageCache.image(
        url:         url,
        width:       width,
        height:      height,
        fit:         fit,
        placeholder: placeholder,
        errorWidget: errorWidget,
      );

  // ── Public: force byte download ───────────────────────────────────────────

  /// Downloads and caches image bytes; enforces storage quota afterwards.
  static Future<void> prefetchBytes(String url) async {
    if (url.isEmpty) return;
    await OfflineImageCache.imageProvider(url);
    await StorageManager.enforceQuota();
  }

  // ── Cache stats ───────────────────────────────────────────────────────────

  static int  get urlCacheSize => _mem.length;
  static void clearUrlCache()  => _mem.clear();

  static Future<void> clearAllCache() async {
    _mem.clear();
    try {
      _prefs ??= await SharedPreferences.getInstance();
      final keys = _prefs!.getKeys().where((k) => k.startsWith(_diskPrefix)).toList();
      for (final k in keys) {
        await _prefs!.remove(k);
      }
    } catch (_) {}
    await OfflineImageCache.clear();
  }

  static Future<int> pruneExpired() async {
    int removed = 0;
    try {
      _prefs ??= await SharedPreferences.getInstance();
      final now  = DateTime.now().millisecondsSinceEpoch;
      final keys = _prefs!.getKeys().where((k) => k.startsWith(_diskPrefix)).toList();
      for (final k in keys) {
        final raw = _prefs!.getString(k);
        if (raw == null) { await _prefs!.remove(k); removed++; continue; }
        try {
          final e  = jsonDecode(raw) as Map<String, dynamic>;
          final ts = (e['ts'] as num?)?.toInt() ?? 0;
          if ((now - ts) > _diskTtlMs) {
            await _prefs!.remove(k);
            _mem.remove(k.substring(_diskPrefix.length));
            removed++;
          }
        } catch (_) { await _prefs!.remove(k); removed++; }
      }
    } catch (_) {}
    return removed;
  }

  // ── Helpers ───────────────────────────────────────────────────────────────

  static bool _ok(String? url) =>
      url != null && url.isNotEmpty && !url.contains(_placeholder);

  // Normalizes a name for loose comparison: lowercase, strips diacritics,
  // drops a leading "the/a/le/la/les", keeps only letters/digits.
  static String _normalize(String s) {
    var n = s.toLowerCase().trim();
    const accents = 'àâäáãåèêëéìîïíòôöóõùûüúñçÀÂÄÁÃÅÈÊËÉÌÎÏÍÒÔÖÓÕÙÛÜÚÑÇ';
    const plain   = 'aaaaaaeeeeiiiiooooouuuuncAAAAAAEEEEIIIIOOOOOUUUUNC';
    for (var i = 0; i < accents.length; i++) {
      n = n.replaceAll(accents[i], plain[i]);
    }
    n = n.replaceFirst(RegExp(r'^(the|a|le|la|les)\s+'), '');
    return n.replaceAll(RegExp(r'[^\p{L}\p{N}]', unicode: true), '');
  }

  // Album / track titles: equal once edition noise is ignored — "(Deluxe
  // Edition)", "(Remastered 2011)", "- Single", "- EP", "feat. X"... — but
  // NOT merely "contains": "Love" must not match "Love Over Gold".
  static String _titleKey(String s) {
    var t = s.replaceAll(RegExp(r'\s*[\(\[].*?[\)\]]'), '');
    t = t.replaceAll(RegExp(
        r'\s+[-–—]\s+(single|ep|deluxe|remaster\w*|live|mono|stereo|version|edition|bonus|expanded|anniversary|\d{4}).*$',
        caseSensitive: false), '');
    t = t.replaceAll(RegExp(r'\s+(feat\.?|ft\.?|featuring)\s.*$', caseSensitive: false), '');
    final k = _normalize(t);
    return k.isEmpty ? _normalize(s) : k;
  }

  static bool _sameTitle(String expected, String candidate) {
    final a = _titleKey(expected);
    return a.isNotEmpty && a == _titleKey(candidate);
  }

  // Credit line of an album / track ("A", "A & B", "A feat. B"): matches when
  // the whole credit or one of the credited artists is the expected artist.
  // Words of a name without accents/punctuation/qualifiers.
  static Set<String> _words(String s) => s
      .replaceAll(RegExp(r'[\(\[].*?[\)\]]'), ' ')
      .split(RegExp(r'[^\p{L}\p{N}]+', unicode: true))
      .map(_normalize)
      .where((w) => w.isNotEmpty)
      .toSet();

  // "Gims" vs "Maître Gims": every word of the shorter name is in the longer one.
  // Only used for album / track credits, where the title already matches exactly.
  static bool _sharesAllWords(String a, String b) {
    final x = _words(a), y = _words(b);
    if (x.isEmpty || y.isEmpty) return false;
    final small = x.length <= y.length ? x : y;
    final big   = identical(small, x) ? y : x;
    return small.join().length >= 3 && small.every(big.contains);
  }

  static bool _creditMatch(String expected, String candidate) {
    if (_sameArtist(expected, candidate)) return true;
    if (_sharesAllWords(expected, candidate)) return true;
    final parts = candidate.split(RegExp(
        r'\s*(?:,|&|;|/|\bfeat\.?|\bft\.?|\bfeaturing\b|\bwith\b|\bx\b|\band\b)\s*',
        caseSensitive: false));
    return parts.any((p) => p.trim().isNotEmpty && (_sameArtist(expected, p) || _sharesAllWords(expected, p)));
  }

  // Strict match for ARTIST names. The loose [_similar] accepted any name
  // that merely contained the other one (>= 4 letters), so "Drake" matched
  // "Drake Bell", "Queen" matched "Queens of the Stone Age", "Air" ...
  // — which is why some artists got somebody else's photo. Here the names
  // must be the same once case, accents, "&"/"and", "the" and a trailing
  // "(band)" / "[...]" qualifier are ignored.
  static String _artistKey(String s) {
    final noQualifier = s.replaceAll(RegExp(r'\s*[\(\[].*?[\)\]]'), '');
    return _normalize(noQualifier.replaceAll('&', ' and ').replaceAll('+', ' and '));
  }

  static bool _sameArtist(String expected, String candidate) {
    final a = _artistKey(expected);
    return a.isNotEmpty && a == _artistKey(candidate);
  }

  // Searches YouTube Music. No public API exists for this — this hits the
  // same unofficial internal endpoint YouTube Music's own web player uses
  // (the one ytmusicapi/InnerTune/Metrolist rely on). It's not documented
  // or guaranteed by Google, so it can break without warning; iTunes/Deezer/
  // MusicBrainz below stay as solid fallbacks either way.
  //
  // Fixed after checking Metrolist's source: the actual request-building
  // code lives in an external submodule they don't ship in exports, so it
  // couldn't be copied directly — but their *response models* (included)
  // confirmed two real bugs here: missing API key/client headers (which was
  // silently failing every request — no logged error, just an empty
  // result), and only handling list results while an artist search's "top
  // result" comes back as a different JSON shape (a single "card", not a
  // list) that was never checked at all.
  static const _ytmApiKey = 'AIzaSyAO_FJ2SlqU8Q4STEHLGCilw_Y9_11qcW8';
  static const _ytmFilters = {
    'artist': 'EgWKAQIgAWoKEAMQBBAJEAoQBQ%3D%3D',
    'album':  'EgWKAQIYAWoKEAMQBBAJEAoQBQ%3D%3D',
    'song':   'EgWKAQIIAWoKEAMQBBAJEAoQBQ%3D%3D',
  };

  static Future<String> _ytMusicSearch(
    String term,
    String type, {
    String? expectArtist,
    String? expectTitle,
  }) async {
    try {
      final res = await http.post(
        Uri.https('music.youtube.com', '/youtubei/v1/search', {'key': _ytmApiKey}),
        headers: {
          'Content-Type': 'application/json',
          'Origin': 'https://music.youtube.com',
          'Referer': 'https://music.youtube.com/',
          'X-YouTube-Client-Name': '67',
          'X-YouTube-Client-Version': '1.20240101.01.00',
          // Google's edge servers reject requests without a browser-like UA.
          'User-Agent': 'Mozilla/5.0 (Windows NT 10.0; Win64; x64) '
              'AppleWebKit/537.36 (KHTML, like Gecko) Chrome/120.0.0.0 Safari/537.36',
        },
        body: jsonEncode({
          'context': {
            'client': {
              'clientName': 'WEB_REMIX',
              'clientVersion': '1.20240101.01.00',
              'hl': 'en',
              'gl': 'US',
            }
          },
          'query': term,
          'params': _ytmFilters[type],
        }),
      ).timeout(_timeout);
      if (res.statusCode != 200) {
        debugLog('[ytmusic] HTTP ${res.statusCode} for "$term" ($type)');
        return '';
      }

      final data = jsonDecode(utf8.decode(res.bodyBytes)) as Map<String, dynamic>;
      final sections = data['contents']?['tabbedSearchResultsRenderer']?['tabs']?[0]
          ?['tabRenderer']?['content']?['sectionListRenderer']?['contents'] as List?;
      if (sections == null) {
        debugLog('[ytmusic] no sections in response for "$term" — response shape may have changed');
        return '';
      }

      for (final section in sections) {
        // Artist searches usually surface a single "top result" card first —
        // a different shape than the regular list, and it was never checked.
        final card = section['musicCardShelfRenderer'];
        if (card != null) {
          final title = card['title']?['runs']?[0]?['text']?.toString() ?? '';
          final cardRuns = (card['subtitle']?['runs'] as List?) ?? const [];
          final match = expectArtist == null ||
              (type == 'artist'
                  ? _sameArtist(expectArtist, title)
                  : cardRuns.any((r) => _creditMatch(expectArtist, (r['text'] ?? '').toString())));
          if (match && (expectTitle == null || _sameTitle(expectTitle, title))) {
            final url = _bestThumbnail(card['thumbnail']);
            if (url.isNotEmpty) return url;
          }
        }

        final items = section['musicShelfRenderer']?['contents'] as List?;
        if (items == null || items.isEmpty) continue;
        // Look at the first few results, not only the first one.
        for (final entry in items.take(5)) {
          final item = entry['musicResponsiveListItemRenderer'];
          if (item == null) continue;

          // First flex column = title (song/album) or artist name.
          final flexCols = item['flexColumns'] as List?;
          final title = flexCols?[0]?['musicResponsiveListItemFlexColumnRenderer']
              ?['text']?['runs']?[0]?['text']?.toString() ?? '';
          // Second column mixes type / artist / album / year / duration
          // (the order differs between songs and albums), so every run is
          // checked instead of assuming the first one is the artist.
          var subRuns = const <dynamic>[];
          if (flexCols != null && flexCols.length > 1) {
            subRuns = (flexCols[1]['musicResponsiveListItemFlexColumnRenderer']
                ?['text']?['runs'] as List?) ?? const [];
          }

          if (expectArtist != null) {
            final okArtist = type == 'artist'
                ? _sameArtist(expectArtist, title)
                : subRuns.any((r) => _creditMatch(expectArtist, (r['text'] ?? '').toString()));
            if (!okArtist) continue;
          }
          if (expectTitle != null && !_sameTitle(expectTitle, title)) continue;

          final url = _bestThumbnail(item['thumbnail']);
          if (url.isNotEmpty) return url;
        }
      }
      debugLog('[ytmusic] no matching result for "$term" ($type, expectArtist=$expectArtist, expectTitle=$expectTitle)');
      return '';
    } catch (e) {
      debugLog('[ytmusic] exception for "$term": $e');
      return '';
    }
  }

  // Mirrors Metrolist's ThumbnailRenderer.getThumbnailUrl() fallback chain:
  // regular thumbnail → animated thumbnail's backup → cropped-square variant.
  static String _bestThumbnail(dynamic thumbnailRenderer) {
    if (thumbnailRenderer == null) return '';
    final direct = thumbnailRenderer['musicThumbnailRenderer']?['thumbnail']?['thumbnails'] as List?;
    final animated = thumbnailRenderer['musicAnimatedThumbnailRenderer']
        ?['backupRenderer']?['thumbnail']?['thumbnails'] as List?;
    final cropped = thumbnailRenderer['croppedSquareThumbnailRenderer']?['thumbnail']?['thumbnails'] as List?;
    final thumbs = direct ?? animated ?? cropped;
    if (thumbs == null || thumbs.isEmpty) return '';
    final raw = (thumbs.last['url'] ?? '').toString();
    if (raw.isEmpty) return '';
    return _upsizeYtThumbnail(raw);
  }

  // Bumps a YT thumbnail URL's resolution while keeping its original aspect
  // ratio — forcing a fixed w=h square (the old behavior) stretched any
  // non-square source (artist photos, banners) into a distorted square.
  static String _upsizeYtThumbnail(String url) {
    final m = RegExp(r'=w(\d+)-h(\d+)').firstMatch(url);
    if (m == null) return url;
    final w = int.tryParse(m.group(1)!) ?? 0;
    final h = int.tryParse(m.group(2)!) ?? 0;
    if (w <= 0 || h <= 0) return url;
    final scale = 1200 / (w > h ? w : h);
    final newW = (w * scale).round();
    final newH = (h * scale).round();
    return url.replaceFirst(RegExp(r'=w\d+-h\d+.*$'), '=w$newW-h$newH');
  }

  // The iTunes Search API has no picture for artists: it only gives the link
  // of their Apple Music page, whose share image (og:image) is the photo.
  static Future<String> _appleArtist(String artist) async {
    try {
      final res = await http.get(Uri.https('itunes.apple.com', '/search', {
        'term': artist, 'entity': 'musicArtist', 'attribute': 'artistTerm',
        'media': 'music', 'limit': '8',
      })).timeout(_timeout);
      if (res.statusCode != 200) return '';
      final results = (jsonDecode(utf8.decode(res.bodyBytes))['results'] as List?) ?? [];
      // Only the first exact name (Apple's most relevant): trying the next
      // ones would show the photo of a lesser-known homonym.
      for (final r in results) {
        if (r is! Map) continue;
        if (!_sameArtist(artist, (r['artistName'] ?? '').toString())) continue;
        final link = Uri.tryParse((r['artistLinkUrl'] ?? '').toString());
        if (link == null || link.host != 'music.apple.com') return '';
        return await _applePagePhoto(link.replace(query: '')).timeout(_timeout);
      }
      return '';
    } catch (_) { return ''; }
  }

  // Reads the page only until the tag is found (it sits near the top).
  static Future<String> _applePagePhoto(Uri page) async {
    final client = http.Client();
    try {
      final res = await client.send(http.Request('GET', page)).timeout(_timeout);
      if (res.statusCode != 200) return '';
      var html = '';
      final tag = RegExp(r'<meta property="og:image" content="([^"]+)"');
      await for (final chunk in res.stream
          .transform(const Utf8Decoder(allowMalformed: true))
          .timeout(_timeout)) {
        html += chunk;
        final m = tag.firstMatch(html);
        if (m != null) return appleArtistPhotoUrl(m.group(1)!);
        if (html.contains('</head>')) break;
      }
      return '';
    } finally {
      client.close();
    }
  }

  /// Square, large version of an artist page's share image — or '' when it
  /// is not a photo of the artist (Apple then shows an album cover or its
  /// own logo, so the next source is a better choice).
  @visibleForTesting
  static String appleArtistPhotoUrl(String shared) {
    final isPhoto = shared.contains('/AMCArtistImages') ||
        shared.contains('/image/thumb/Features') ||
        shared.contains('/pr_source.');
    if (!isPhoto) return '';
    return shared.replaceFirst(RegExp(r'/\d+x\d+[a-z]*\.\w+$'), '/1500x1500cc.jpg');
  }

  // Searches iTunes and only returns artwork if the result actually matches
  // who/what we asked for (expectArtist / expectTitle) — avoids grabbing the
  // first loosely-related hit when the catalog has an ambiguous match.
  static Future<String> _itunesSearch(
    String term,
    String entity, [
    String? attribute,
    String? expectArtist,
    String? expectTitle,
  ]) async {
    try {
      final params = <String, String>{'term': term, 'entity': entity, 'limit': '8', 'media': 'music'};
      if (attribute != null) params['attribute'] = attribute;
      final res = await http.get(Uri.https('itunes.apple.com', '/search', params)).timeout(_timeout);
      if (res.statusCode != 200) return '';
      final results = (jsonDecode(utf8.decode(res.bodyBytes))['results'] as List?) ?? [];
      // First result that really is the expected artist AND title.
      for (final r in results) {
        if (r is! Map) continue;
        if (expectArtist != null) {
          final nm = (r['artistName'] ?? '').toString();
          if (!(entity == 'musicArtist' ? _sameArtist(expectArtist, nm) : _creditMatch(expectArtist, nm))) continue;
        }
        if (expectTitle != null) {
          final titleField = entity == 'song' ? 'trackName' : 'collectionName';
          if (!_sameTitle(expectTitle, (r[titleField] ?? '').toString())) continue;
        }
        final raw = (r['artworkUrl100'] ?? '').toString();
        if (raw.isEmpty) continue;
        return raw
            .replaceAll('100x100bb', '3000x3000bb')
            .replaceAll('100x100',   '3000x3000');
      }
      return '';
    } catch (_) { return ''; }
  }

  static Future<String> _deezerArtist(String artist) async {
    try {
      final res = await http.get(Uri.https('api.deezer.com', '/search/artist', {'q': artist, 'limit': '10'}))
          .timeout(_timeout);
      if (res.statusCode != 200) return '';
      final items = (jsonDecode(utf8.decode(res.bodyBytes))['data'] as List?) ?? [];
      // Several artists can share a name: keep exact matches only and take
      // the one with the most fans (the one people actually mean).
      Map? best;
      for (final it in items) {
        if (it is! Map) continue;
        if (!_sameArtist(artist, (it['name'] ?? '').toString())) continue;
        final pic = (it['picture_xl'] ?? it['picture_big'] ?? '').toString();
        // Deezer serves a generic grey silhouette when it has no photo.
        if (pic.isEmpty || pic.contains('/images/artist//')) continue;
        if (best == null || ((it['nb_fan'] as num?) ?? 0) > ((best['nb_fan'] as num?) ?? 0)) best = it;
      }
      if (best == null) return '';
      return (best['picture_xl'] ?? best['picture_big'] ?? '').toString();
    } catch (_) { return ''; }
  }

  static Future<String> _deezerAlbum(String album, String artist) async {
    try {
      final res = await http.get(Uri.https('api.deezer.com', '/search/album', {'q': '$artist $album', 'limit': '10'}))
          .timeout(_timeout);
      if (res.statusCode != 200) return '';
      final items = (jsonDecode(utf8.decode(res.bodyBytes))['data'] as List?) ?? [];
      for (final it in items) {
        if (it is! Map) continue;
        if (!_sameTitle(album, (it['title'] ?? '').toString())) continue;
        if (!_creditMatch(artist, (it['artist']?['name'] ?? '').toString())) continue;
        final cover = (it['cover_xl'] ?? it['cover_big'] ?? '').toString();
        if (cover.isNotEmpty && !cover.contains('/images/cover//')) return cover;
      }
      return '';
    } catch (_) { return ''; }
  }

  // Track search response embeds the parent album object with cover URLs.
  static Future<String> _deezerTrack(String track, String artist) async {
    try {
      final res = await http.get(Uri.https('api.deezer.com', '/search/track', {'q': '$artist $track', 'limit': '10'}))
          .timeout(_timeout);
      if (res.statusCode != 200) return '';
      final items = (jsonDecode(utf8.decode(res.bodyBytes))['data'] as List?) ?? [];
      for (final it in items) {
        if (it is! Map) continue;
        if (!_sameTitle(track, (it['title'] ?? '').toString())) continue;
        if (!_creditMatch(artist, (it['artist']?['name'] ?? '').toString())) continue;
        final album = it['album'];
        final cover = (album is Map ? (album['cover_xl'] ?? album['cover_big'] ?? '') : '').toString();
        if (cover.isNotEmpty && !cover.contains('/images/cover//')) return cover;
      }
      return '';
    } catch (_) { return ''; }
  }

  static Future<String> _audioDbAlbum(String album, String artist) async {
    try {
      final res = await http
          .get(Uri.https('www.theaudiodb.com', '/api/v1/json/123/searchalbum.php', {'s': artist, 'a': album}))
          .timeout(_timeout);
      if (res.statusCode != 200) return '';
      final albums = (jsonDecode(utf8.decode(res.bodyBytes))['album'] as List?) ?? [];
      if (albums.isEmpty) return '';
      for (final item in albums) {
        if (item is! Map) continue;
        if (!_sameTitle(album, (item['strAlbum'] ?? '').toString())) continue;
        if (!_creditMatch(artist, (item['strArtist'] ?? '').toString())) continue;
        final img = (item['strAlbumThumb'] ?? '').toString();
        if (img.isNotEmpty) return img;
      }
      return '';
    } catch (_) { return ''; }
  }

  // Track-level art is rare on TheAudioDB (mostly filled for music videos),
  // best-effort only — empty result just falls through to the next source.
  static Future<String> _audioDbTrack(String track, String artist) async {
    try {
      final res = await http
          .get(Uri.https('www.theaudiodb.com', '/api/v1/json/123/searchtrack.php', {'s': artist, 't': track}))
          .timeout(_timeout);
      if (res.statusCode != 200) return '';
      final tracks = (jsonDecode(utf8.decode(res.bodyBytes))['track'] as List?) ?? [];
      if (tracks.isEmpty) return '';
      for (final item in tracks) {
        if (item is! Map) continue;
        if (!_sameTitle(track, (item['strTrack'] ?? '').toString())) continue;
        if (!_creditMatch(artist, (item['strArtist'] ?? '').toString())) continue;
        final img = (item['strTrackThumb'] ?? '').toString();
        if (img.isNotEmpty) return img;
      }
      return '';
    } catch (_) { return ''; }
  }

  // TheAudioDB — keyless public test key. No CORS support, so this only
  // works on native builds (skipped silently on web, caught by try/catch).
  static Future<String> _audioDbArtist(String artist) async {
    try {
      final res = await http
          .get(Uri.https('www.theaudiodb.com', '/api/v1/json/123/search.php', {'s': artist}))
          .timeout(_timeout);
      if (res.statusCode != 200) return '';
      final artists = (jsonDecode(utf8.decode(res.bodyBytes))['artists'] as List?) ?? [];
      if (artists.isEmpty) return '';
      for (final a in artists) {
        if (a is! Map) continue;
        if (!_sameArtist(artist, (a['strArtist'] ?? '').toString())) continue;
        final img = (a['strArtistThumb'] ?? a['strArtistFanart'] ?? '').toString();
        if (img.isNotEmpty) return img;
      }
      return '';
    } catch (_) { return ''; }
  }

  // MusicBrainz curated "image" relation → resolved to a direct file URL via
  // Wikimedia Commons. Freely licensed and CORS-safe (works on web too).
  static Future<String> _mbArtistImage(String artist) async {
    try {
      final searchRes = await http.get(
        Uri.https('musicbrainz.org', '/ws/2/artist/', {
          'query': 'artist:"$artist"', 'limit': '5', 'fmt': 'json',
        }),
        headers: {'User-Agent': 'LastStats/2.0 (contact@laststats.app)'},
      ).timeout(_timeout);
      if (searchRes.statusCode != 200) return '';
      final found = (jsonDecode(utf8.decode(searchRes.bodyBytes))['artists'] as List?) ?? [];
      if (found.isEmpty) return '';
      // Results come sorted by score: first exact name match wins.
      final candidate = found.firstWhere(
          (c) => _sameArtist(artist, (c['name'] ?? '').toString()),
          orElse: () => null);
      if (candidate == null) return '';
      final mbid = (candidate['id'] ?? '').toString();
      if (mbid.isEmpty) return '';

      final relRes = await http.get(
        Uri.https('musicbrainz.org', '/ws/2/artist/$mbid', {'inc': 'url-rels', 'fmt': 'json'}),
        headers: {'User-Agent': 'LastStats/2.0 (contact@laststats.app)'},
      ).timeout(_timeout);
      if (relRes.statusCode != 200) return '';
      final rels = (jsonDecode(utf8.decode(relRes.bodyBytes))['relations'] as List?) ?? [];
      final imgRel = rels.firstWhere((r) => r['type'] == 'image', orElse: () => null);
      final pageUrl = (imgRel?['url']?['resource'] ?? '').toString();
      if (pageUrl.isEmpty) return '';

      // pageUrl is a Commons "File:" page — resolve to the actual image URL.
      final title = Uri.decodeFull(pageUrl.split('/wiki/').last);
      final fileRes = await http.get(Uri.https('commons.wikimedia.org', '/w/api.php', {
        'action': 'query', 'titles': title, 'prop': 'imageinfo',
        'iiprop': 'url', 'format': 'json', 'origin': '*',
      })).timeout(_timeout);
      if (fileRes.statusCode != 200) return '';
      final pages = (jsonDecode(utf8.decode(fileRes.bodyBytes))['query']?['pages'] as Map?) ?? {};
      for (final p in pages.values) {
        final info = (p['imageinfo'] as List?) ?? [];
        if (info.isNotEmpty) return (info.first['url'] ?? '').toString();
      }
      return '';
    } catch (_) { return ''; }
  }

  // Wikipedia full-text search → page thumbnail. Broad coverage but the
  // riskiest source for false positives (a plain text search can land on a
  // totally unrelated page) — validated against the page title and, when
  // available, its short description before the thumbnail is trusted.
  static Future<String> _wikipediaImage(String query, {required String expectName, bool artist = false}) async {
    try {
      final res = await http.get(Uri.https('en.wikipedia.org', '/w/api.php', {
        'action': 'query', 'generator': 'search', 'gsrsearch': query,
        'gsrlimit': '5', 'prop': 'pageimages|pageterms', 'piprop': 'thumbnail',
        'pithumbsize': '600', 'wbptterms': 'description',
        'format': 'json', 'origin': '*',
      })).timeout(_timeout);
      if (res.statusCode != 200) return '';
      final pages = (jsonDecode(utf8.decode(res.bodyBytes))['query']?['pages'] as Map?) ?? {};
      // The pages map is unordered: sort by search relevance first.
      final ordered = pages.values.toList()
        ..sort((x, y) => ((x['index'] as num?) ?? 99).compareTo((y['index'] as num?) ?? 99));
      for (final p in ordered) {
        final thumb = p['thumbnail']?['source'];
        if (thumb == null) continue;

        final title = (p['title'] ?? '').toString();
        if (!(artist ? _sameArtist(expectName, title) : _sameTitle(expectName, title))) continue; // page isn't about what we searched

        final descriptions = (p['terms']?['description'] as List?) ?? [];
        final description  = descriptions.isNotEmpty ? descriptions.first.toString().toLowerCase() : '';
        const musicHints = [
          'singer', 'musician', 'band', 'rapper', 'songwriter', 'composer',
          'dj', 'record producer', 'music group', 'vocalist', 'guitarist',
          'drummer', 'rock band', 'pop group', 'album', 'song by', 'music duo',
          'hip hop group', 'girl group', 'boy band', 'instrumentalist', 'orchestra',
        ];
        if (description.isNotEmpty && !musicHints.any(description.contains)) continue;

        return thumb.toString();
      }
      return '';
    } catch (_) { return ''; }
  }

  static Future<String> _mbAlbum(String album, String artist) async {
    try {
      final searchRes = await http.get(
        Uri.https('musicbrainz.org', '/ws/2/release/', {
          'query': 'release:"$album" AND artist:"$artist"',
          'limit': '6', 'fmt': 'json',
        }),
        headers: {'User-Agent': 'LastStats/2.0 (contact@laststats.app)'},
      ).timeout(_timeout);
      if (searchRes.statusCode != 200) return '';
      final releases = (jsonDecode(utf8.decode(searchRes.bodyBytes))['releases'] as List?) ?? [];
      for (final c in releases) {
        if (c is! Map) continue;
        if (!_sameTitle(album, (c['title'] ?? '').toString())) continue;
        // The release's credited artists must include the expected one.
        final credits = (c['artist-credit'] as List?) ?? const [];
        final okArtist = credits.any((ac) =>
            ac is Map &&
            (_creditMatch(artist, (ac['name'] ?? '').toString()) ||
             _creditMatch(artist, (ac['artist']?['name'] ?? '').toString())));
        if (!okArtist) continue;
        final mbid = (c['id'] ?? '').toString();
        if (mbid.isEmpty) continue;
        // Only trust a cover that actually exists (many releases have none).
        final coverRes = await http.get(Uri.https('coverartarchive.org', '/release/$mbid/front'))
            .timeout(_timeout);
        if (coverRes.statusCode == 200 || coverRes.statusCode == 307) {
          final loc = coverRes.headers['location'];
          if (loc != null && loc.isNotEmpty) return loc;
          return 'https://coverartarchive.org/release/$mbid/front-500';
        }
      }
      return '';
    } catch (_) { return ''; }
  }

  static void debugLog(String msg) {
    assert(() { debugPrint(msg); return true; }());
  }
}

/// Small gray attribution label — "Source: iTunes" etc. — meant to sit at
/// the bottom of an artist/album/track sheet, under the artwork. Shows
/// nothing if the source isn't known yet (e.g. still resolving).
class ImageSourceLabel extends StatelessWidget {
  final String type; // 'artist' | 'album' | 'track'
  final String artist;
  final String album;
  final String track;
  const ImageSourceLabel({
    super.key,
    required this.type,
    required this.artist,
    this.album = '',
    this.track = '',
  });

  @override
  Widget build(BuildContext context) {
    final label = ImageService.sourceLabel(type, artist, album: album, track: track);
    if (label.isEmpty) return const SizedBox.shrink();
    return Padding(
      padding: const EdgeInsets.only(top: 4),
      child: Text(
        label,
        style: Theme.of(context).textTheme.bodySmall?.copyWith(
              color: Theme.of(context).colorScheme.onSurfaceVariant.withValues(alpha: 0.7),
              fontSize: 11,
            ),
      ),
    );
  }
}

void unawaited(Future<void> f) => f.ignore();