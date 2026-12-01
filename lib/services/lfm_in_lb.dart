// lib/services/lfm_in_lb.dart
// Last.fm as a backup while the app runs in ListenBrainz mode.
//
// Rule: ListenBrainz / MusicBrainz data always comes first. Last.fm is only
// asked to fill what is missing (images, listener counts, bios, tags...).
// Each category can be switched off in Settings > API. The user's own
// listening data (user.* methods) is NEVER read from Last.fm in this mode.
//
// The Last.fm key is one of the built-in keys (build secrets), so nothing is
// available when the build has no keys (InternalKeys.enabled == false).
import 'dart:async';
import 'package:shared_preferences/shared_preferences.dart';
import 'internal_keys.dart';
import 'lastfm_service.dart';

enum LfmFill { images, meta, charts }

class LfmInLb {
  LfmInLb._();

  static const _zoneKey = #lfmInLbAllowed;

  /// True only inside a request made by this class. ApiHttp and LastFmService
  /// use it to let this one request through the "Last.fm is off" guard.
  static bool get active => Zone.current[_zoneKey] == true;

  /// Runs [f] with the "Last.fm is off" guard lifted (history merge, login check).
  static Future<T> allow<T>(Future<T> Function() f) =>
      runZoned(f, zoneValues: {_zoneKey: true});

  static String _pref(LfmFill f) => switch (f) {
        LfmFill.images => 'ls_lfm_lb_img',
        LfmFill.meta   => 'ls_lfm_lb_meta',
        LfmFill.charts => 'ls_lfm_lb_charts',
      };

  /// Last.fm can be used at all (a built-in key exists in this build).
  static bool get available => InternalKeys.enabled;

  /// Is this category switched on? Default: on, but only if a key exists.
  static Future<bool> isOn(LfmFill f, [SharedPreferences? prefs]) async {
    if (!available) return false;
    final p = prefs ?? await SharedPreferences.getInstance();
    return p.getBool(_pref(f)) ?? true;
  }

  static Future<void> setOn(LfmFill f, bool on) async {
    final p = await SharedPreferences.getInstance();
    await p.setBool(_pref(f), on);
  }

  static const _metaMethods = {
    'artist.getInfo', 'album.getInfo', 'track.getInfo',
    'artist.getTopTags', 'artist.getSimilar',
    'artist.getTopTracks', 'artist.getTopAlbums',
  };
  static const _chartMethods = {
    'chart.getTopArtists', 'chart.getTopTracks', 'geo.getTopTracks',
    'tag.getTopTracks', 'artist.search', 'album.search', 'track.search',
  };

  static LfmFill? _category(String method) {
    if (_metaMethods.contains(method)) return LfmFill.meta;
    if (_chartMethods.contains(method)) return LfmFill.charts;
    return null;
  }

  // Small memory cache: opening the same detail page twice costs one request.
  static final Map<String, ({int ts, dynamic body})> _cache = {};
  static const _ttl = Duration(minutes: 15);

  /// Runs the ListenBrainz call [lb]; then, if allowed, completes it with
  /// Last.fm. Never fails because of Last.fm: if Last.fm fails, the
  /// ListenBrainz answer (or its error) is returned unchanged.
  static Future<dynamic> call(
      Map<String, String> params, Future<dynamic> Function() lb) async {
    final cat = _category(params['method'] ?? '');

    dynamic res;
    Object? err;
    StackTrace? st;
    try { res = await lb(); } catch (e, s) { err = e; st = s; }

    if (cat == null || !await isOn(cat)) {
      if (err != null) Error.throwWithStackTrace(err, st!);
      return res;
    }
    // Charts / search: Last.fm only replaces a failed or empty answer.
    // Metadata: Last.fm always completes the holes.
    if (cat == LfmFill.charts && err == null && !_isEmpty(res)) return res;

    final lfm = await _fetch(params);
    if (lfm == null) {
      if (err != null) Error.throwWithStackTrace(err, st!);
      return res;
    }
    if (err != null || res == null) return lfm;
    return _merge(res, lfm);
  }

  /// Best image URL Last.fm has for this item, or '' (used by ImageService).
  static Future<String> image({
    required String type, // 'artist' | 'album' | 'track'
    required String artist,
    String album = '',
    String track = '',
  }) async {
    if (!await isOn(LfmFill.images)) return '';
    final params = switch (type) {
      'artist' => {'method': 'artist.getInfo', 'artist': artist},
      'album'  => {'method': 'album.getInfo', 'artist': artist, 'album': album},
      _        => {'method': 'track.getInfo', 'artist': artist, 'track': track},
    };
    final body = await _fetch(params);
    if (body is! Map) return '';
    final node = body[type];
    final holder = type == 'track' ? (node is Map ? node['album'] : null) : node;
    return holder is Map ? _bestImage(holder['image']) : '';
  }

  static Future<dynamic> _fetch(Map<String, String> params) async {
    final cacheKey =
        (params.entries.toList()..sort((a, b) => a.key.compareTo(b.key)))
            .map((e) => '${e.key}=${e.value}')
            .join('&');
    final hit = _cache[cacheKey];
    if (hit != null &&
        DateTime.now().millisecondsSinceEpoch - hit.ts < _ttl.inMilliseconds) {
      return hit.body;
    }
    try {
      final key = await InternalKeys.pick();
      if (key.isEmpty) return null;
      final svc = LastFmService(apiKey: key, username: '');
      final body = await runZoned(
        () => svc.directGet(params),
        zoneValues: {_zoneKey: true},
      );
      _cache[cacheKey] =
          (ts: DateTime.now().millisecondsSinceEpoch, body: body);
      return body;
    } catch (_) {
      return null; // Last.fm is optional here: stay silent
    }
  }

  // ListenBrainz values win, Last.fm fills the empty ones.
  static bool _isEmpty(dynamic v) {
    if (v == null) return true;
    if (v is String) return v.trim().isEmpty || v == '0';
    if (v is num) return v == 0;
    if (v is List) return v.isEmpty || v.every(_isEmpty);
    if (v is Map) {
      if (v.containsKey('#text')) return _isEmpty(v['#text']);
      return v.isEmpty || v.values.every(_isEmpty);
    }
    return false;
  }

  static dynamic _merge(dynamic lb, dynamic lfm) {
    if (lb is Map && lfm is Map) {
      final out = <String, dynamic>{...lb.cast<String, dynamic>()};
      lfm.forEach((k, v) {
        final key = k.toString();
        if (!out.containsKey(key) || _isEmpty(out[key])) {
          out[key] = v;
        } else if (out[key] is Map && v is Map) {
          out[key] = _merge(out[key], v);
        }
      });
      return out;
    }
    return _isEmpty(lb) && !_isEmpty(lfm) ? lfm : lb;
  }

  // Last.fm's "no image" placeholder hash (a gray star).
  static const _placeholder = '2a96cbd8b46e442fc41c2b86b821562f';

  static String _bestImage(dynamic images) {
    if (images is! List) return '';
    const sizes = ['mega', 'extralarge', 'large', 'medium', 'small'];
    for (final s in sizes) {
      for (final i in images) {
        if (i is Map && i['size'] == s) {
          final u = (i['#text'] ?? '').toString();
          if (u.isNotEmpty && !u.contains(_placeholder)) return u;
        }
      }
    }
    return '';
  }
}
