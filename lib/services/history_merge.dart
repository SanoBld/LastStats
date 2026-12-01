// lib/services/history_merge.dart
// Joins the listening history of Last.fm and ListenBrainz.
// The MAIN service keeps all its records. A record of the other service is
// added only if it fills a hole: same track + same artist within +-60 s of a
// main record means "same play" (the clocks of two scrobblers can differ).
// One main record can absorb ONE other record, so a real repeat stays.
import 'dart:async';
import 'internal_keys.dart';
import 'lastfm_service.dart';
import 'lb_adapter.dart';
import 'lfm_in_lb.dart';
import 'library_merge.dart';
import 'data_source.dart';
import 'scrobbles_file_cache.dart';

class HistoryMerge {
  HistoryMerge._();

  static const tolerance = 60; // seconds

  static String _title(String s) => LibraryMerge.alnum(LibraryMerge.cleanTrack(s));
  static String _artist(String s) => LibraryMerge.artistKey(s);
  static bool _sameArtist(String a, String b) =>
      a == b || (a.length >= 3 && b.length >= 3 && (a.contains(b) || b.contains(a)));

  /// The records of [extra] that are NOT already in [base] (sorted by ts).
  static List<ScrobbleRecord> fill(List<ScrobbleRecord> base, List<ScrobbleRecord> extra) {
    final b = List<ScrobbleRecord>.of(base)..sort((x, y) => x.ts.compareTo(y.ts));
    final ts = <String, List<int>>{};
    final art = <String, List<String>>{};
    final used = <String, List<bool>>{};
    for (final r in b) {
      final k = _title(r.track);
      (ts[k] ??= []).add(r.ts);
      (art[k] ??= []).add(_artist(r.artist));
      (used[k] ??= []).add(false);
    }
    final e = List<ScrobbleRecord>.of(extra)..sort((x, y) => x.ts.compareTo(y.ts));
    final out = <ScrobbleRecord>[];
    for (final r in e) {
      final k = _title(r.track);
      final t = ts[k];
      var hit = -1;
      if (t != null) {
        var lo = 0, hi = t.length;
        while (lo < hi) {
          final m = (lo + hi) >> 1;
          if (t[m] < r.ts - tolerance) { lo = m + 1; } else { hi = m; }
        }
        final a = _artist(r.artist);
        var best = 1 << 30;
        for (var i = lo; i < t.length && t[i] <= r.ts + tolerance; i++) {
          if (used[k]![i] || !_sameArtist(art[k]![i], a)) continue;
          final d = (t[i] - r.ts).abs();
          if (d < best) { best = d; hit = i; }
        }
      }
      if (hit >= 0) {
        used[k]![hit] = true;
      } else {
        out.add(r);
      }
    }
    return out;
  }

  static List<ScrobbleRecord> combine(List<ScrobbleRecord> main, List<ScrobbleRecord> other) {
    final all = [...main, ...fill(main, other)]..sort((a, b) => a.ts.compareTo(b.ts));
    return all;
  }

  /// History of the NOT main service. Throws if a page fails.
  static Future<List<ScrobbleRecord>> fetchOther(
      {int? from, int? to, void Function(int loaded)? onProgress}) async {
    final acc = await DataSource.accounts();
    if (!DataSource.lb) {
      // main = Last.fm, other = ListenBrainz
      final r = await LbAdapter.fetchRange(acc.lbUser,
          fromTs: from, toTs: to, onProgress: onProgress);
      return [
        for (final e in r)
          ScrobbleRecord(ts: e.ts, track: e.track, artist: e.artist, album: e.album)
      ];
    }
    // main = ListenBrainz, other = Last.fm
    final key = await InternalKeys.pick();
    if (key.isEmpty) throw Exception('No Last.fm key in this build');
    final svc = LastFmService(apiKey: key, username: acc.lfmUser);
    final out = <ScrobbleRecord>[];
    var page = 1, pages = 1;
    do {
      final d = await LfmInLb.allow(() => svc.directGet({
            'method': 'user.getRecentTracks',
            'user': acc.lfmUser,
            'limit': '200',
            'page': '$page',
            if (from != null) 'from': '$from',
            if (to != null) 'to': '$to',
          }));
      final rt = d is Map ? d['recenttracks'] : null;
      if (rt is! Map) break;
      final attr = rt['@attr'];
      if (attr is Map) pages = int.tryParse('${attr['totalPages'] ?? 1}') ?? 1;
      final raw = rt['track'];
      final list = raw is List ? raw : (raw != null ? [raw] : const []);
      for (final t in list) {
        if (t is! Map) continue;
        if (t['@attr']?['nowplaying'] == 'true') continue;
        final sec = int.tryParse('${t['date']?['uts'] ?? ''}');
        if (sec == null) continue;
        out.add(ScrobbleRecord(
          ts: sec,
          track: '${t['name'] ?? ''}',
          artist: '${t['artist']?['#text'] ?? t['artist']?['name'] ?? ''}',
          album: '${t['album']?['#text'] ?? ''}',
        ));
      }
      onProgress?.call(out.length);
      page++;
      if (page <= pages) await Future.delayed(const Duration(milliseconds: 200));
    } while (page <= pages);
    return out;
  }
}
