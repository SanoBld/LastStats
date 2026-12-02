part of 'home_screen.dart';

// Average track length used for the "hours of music" estimate (Last.fm does
// not give durations in scrobble history), clearly labelled as an estimate.
const double _kYrAvgTrackMinutes = 3.5;

// Accent-tinted soft text colour (instead of a neutral grey), works in light and dark
Color _yrSoft(ColorScheme s) => Color.lerp(s.onPrimaryContainer, s.primary, 0.55)!;

// True while a slide is rendered for sharing: animations jump to their final state
// TEST ONLY: set to true to also open the current (unfinished) year.
const bool _kYearRecapAllowCurrent = false;
bool _yrInstant = false;

// Cover image behind the slides (not the #1 ones, which are always full screen).
enum _YrBg { full, band, none }

class _YrRanked {
  final String name;
  final String artist; // empty for artists
  final int count;
  const _YrRanked(this.name, this.artist, this.count);
}

class _YrData {
  int total = 0;
  int activeDays = 0;
  int daysInRange = 0;
  int longestStreak = 0;
  String? busiestDay; // YYYY-MM-DD
  int busiestDayCount = 0;
  List<int> monthly = List.filled(12, 0);
  List<int> hourly = List.filled(24, 0);
  List<int> weekday = List.filled(7, 0); // Mon..Sun
  List<_YrRanked> artists = [];
  List<_YrRanked> tracks = [];
  List<_YrRanked> albums = [];
  int uniqueArtists = 0;
  int uniqueTracks = 0;
  int? newArtists; // null = unknown (older years not cached)
  List<String> topArtistNames = []; // top 50, lower-case, for taste matching
  List<_YrRanked> artistsWide = []; // top 20, for the share donut
  Map<String, int> calendar = {}; // YYYY-MM-DD -> scrobbles
  Map<String, int> cumulative = {}; // YYYY-MM -> running total
  Map<int, int> hourlyMap = {};
  Map<int, int> weekdayMap = {}; // 1 (Mon) .. 7 (Sun)
  List<_YrRanked> tracksAll = [];
  _YrRanked? busiestTrack, peakTrack, streakTrack, randomTrack, dayRecord;
  // Most played track of a chart's context (best month, top artist, discoveries)
  _YrRanked? monthTrack, artistTrack, discTrack;
  String dayRecordDate = '';
  // First scrobble of the year
  _YrRanked? firstTrack;
  int firstTs = 0;
  // Top 5 artists: first play of the year (YYYY-MM-DD) and most played title
  Map<String, ({String first, String track, int trackCount})> artistInfo = {};
}

class _YrIn {
  final List<ScrobbleRecord> records;
  final int year, reg;
  final Set<String> known;
  final bool splitOn, mergeOn;
  final List<List<ScrobbleRecord>>? prior; // null = an earlier year is not cached
  const _YrIn(this.records, this.year, this.reg, this.known, this.splitOn, this.mergeOn, this.prior);
}

_YrData _yrCompute(_YrIn a) {
    // Isolates have their own static state: copy the two settings here.
    splitCollabsNotifier.value = a.splitOn;
    mergeVersionsNotifier.value = a.mergeOn;
    final records = a.records;
    final year = a.year;
    final d = _YrData();
    d.total = records.length;
    if (records.isEmpty) return d;

    final known = a.known;
    final artistCount = <String, int>{};
    final trackCount = <String, int>{};
    final trackRep = <String, ScrobbleRecord>{};
    final albumCount = <String, int>{};
    final albumRep = <String, ScrobbleRecord>{};
    final dayCount = <String, int>{};

    // Dates are built once and reused by every pass below.
    final dts = List<DateTime>.generate(
        records.length, (i) => DateTime.fromMillisecondsSinceEpoch(records[i].ts * 1000));
    // Day keys: one string per distinct day, one small int per scrobble.
    final dayStrs = <String>[];
    final dayCounts = <int>[];
    final dayIdMemo = <int, int>{};
    int dayOf(DateTime t) => dayIdMemo[t.year * 512 + t.month * 32 + t.day] ??= () {
          dayStrs.add('${t.year}-${t.month.toString().padLeft(2, '0')}-${t.day.toString().padLeft(2, '0')}');
          dayCounts.add(0);
          return dayStrs.length - 1;
        }();
    String dk(DateTime t) => dayStrs[dayOf(t)];
    // Same artist / same title always gives the same keys: compute them once.
    final partsMemo = <String, List<String>>{};
    final tKeyMemo = <String, Map<String, String>>{};
    // Every distinct "artist — title" gets one int id (pairId = -1 when the
    // artist or the title is empty), so later passes never build strings.
    final pairIds = <String, int>{};
    final pairStrs = <String>[];
    final pairMemo = <String, Map<String, int>>{};
    final pairId = List<int>.filled(records.length, -1);
    final dayIdOf = List<int>.filled(records.length, 0);
    for (var i = 0; i < records.length; i++) {
      final r = records[i];
      final dt = dts[i];
      d.monthly[dt.month - 1]++;
      d.hourly[dt.hour]++;
      d.weekday[dt.weekday - 1]++;
      final di = dayOf(dt);
      dayIdOf[i] = di;
      dayCounts[di]++;

      if (r.artist.isEmpty) continue;
      if (r.track.isNotEmpty) {
        pairId[i] = (pairMemo[r.artist] ??= {})[r.track] ??= pairIds.putIfAbsent(
            '${r.artist} — ${r.track}', () {
          pairStrs.add('${r.artist} — ${r.track}');
          return pairStrs.length - 1;
        });
      }
      final parts = LibraryMerge.splitOn
          ? (partsMemo[r.artist] ??=
              LibraryMerge.artistParts(r.artist, known, ambiguous: true))
          : [r.artist];
      for (final a in parts) {
        artistCount[a] = (artistCount[a] ?? 0) + 1;
      }
      final tKey = LibraryMerge.mergeOn
          ? ((tKeyMemo[r.artist] ??= {})[r.track] ??=
              LibraryMerge.trackKey(r.track, r.artist, known))
          : (pairId[i] >= 0 ? pairStrs[pairId[i]] : '${r.artist} — ${r.track}');
      trackCount[tKey] = (trackCount[tKey] ?? 0) + 1;
      trackRep.putIfAbsent(tKey, () => r);
      if (r.album.isNotEmpty) {
        final aKey = '${r.artist} — ${r.album}';
        albumCount[aKey] = (albumCount[aKey] ?? 0) + 1;
        albumRep.putIfAbsent(aKey, () => r);
      }
    }
    // Same order as before: days in order of first appearance.
    for (var k = 0; k < dayStrs.length; k++) {
      dayCount[dayStrs[k]] = dayCounts[k];
    }

    List<T> top<T>(Map<String, int> m, T Function(String, int) build) {
      final e = m.entries.toList()..sort((a, b) => b.value.compareTo(a.value));
      return e.take(5).map((x) => build(x.key, x.value)).toList();
    }

    d.artists = top(artistCount, (k, c) => _YrRanked(k, '', c));
    d.artistsWide = (artistCount.entries.toList()..sort((a, b) => b.value.compareTo(a.value)))
        .take(20).map((e) => _YrRanked(e.key, '', e.value)).toList();
    d.calendar = dayCount;
    d.cumulative = AllScrobblesService.computeYearCumulative(records, year);
    d.hourlyMap = {for (var h = 0; h < 24; h++) h: d.hourly[h]};
    d.weekdayMap = {for (var w = 0; w < 7; w++) w + 1: d.weekday[w]};
    d.tracks = top(trackCount, (k, c) => _YrRanked(trackRep[k]!.track, trackRep[k]!.artist, c));
    d.tracksAll = (trackCount.entries.toList()..sort((a, b) => b.value.compareTo(a.value)))
        .take(300).map((e) => _YrRanked(trackRep[e.key]!.track, trackRep[e.key]!.artist, e.value)).toList();
    d.albums = top(albumCount, (k, c) => _YrRanked(albumRep[k]!.album, albumRep[k]!.artist, c));
    final ranked = artistCount.entries.toList()..sort((a, b) => b.value.compareTo(a.value));
    d.topArtistNames = ranked.take(50).map((e) => e.key).toList();
    d.uniqueArtists = artistCount.length;
    d.uniqueTracks = trackCount.length;

    // Active days, busiest day, longest streak (consecutive calendar days).
    d.activeDays = dayCount.length;
    final days = dayCount.keys.toList()..sort();
    var streak = 0, best = 0;
    DateTime? prev;
    for (final k in days) {
      final p = k.split('-');
      final day = DateTime(int.parse(p[0]), int.parse(p[1]), int.parse(p[2]));
      streak = (prev != null && day.difference(prev).inHours <= 36) ? streak + 1 : 1;
      if (streak > best) best = streak;
      prev = day;
      final c = dayCount[k]!;
      if (c > d.busiestDayCount) {
        d.busiestDayCount = c;
        d.busiestDay = k;
      }
    }
    d.longestStreak = best;
    final now = DateTime.now();
    final end = year == now.year ? now : DateTime(year, 12, 31);
    d.daysInRange = end.difference(DateTime(year, 1, 1)).inDays + 1;

    // Tracks tied to specific slides (busiest day, main listening period, longest streak, random)
    String bucketOf(int h) => (h < 5 || h >= 22) ? 'night' : h < 12 ? 'morning' : h < 18 ? 'day' : 'evening';
    final bk = <String, int>{};
    for (var h = 0; h < 24; h++) { bk[bucketOf(h)] = (bk[bucketOf(h)] ?? 0) + d.hourly[h]; }
    final persona = bk.entries.reduce((a, b) => b.value > a.value ? b : a).key;
    final streakDays = <String>{};
    {
      var st = 0; DateTime? pv;
      for (var i = 0; i < days.length; i++) {
        final q = days[i].split('-');
        final dd = DateTime(int.parse(q[0]), int.parse(q[1]), int.parse(q[2]));
        st = (pv != null && dd.difference(pv).inHours <= 36) ? st + 1 : 1;
        pv = dd;
        if (st == best && streakDays.isEmpty) streakDays.addAll(days.sublist(i - best + 1, i + 1));
      }
    }
    _YrRanked? topOf(bool Function(DateTime) test) {
      final c = <int, int>{};
      final rp = <int, int>{};
      for (var i = 0; i < records.length; i++) {
        final id = pairId[i];
        if (id < 0) continue;
        if (!test(dts[i])) continue;
        c[id] = (c[id] ?? 0) + 1;
        rp.putIfAbsent(id, () => i);
      }
      if (c.isEmpty) return null;
      final b = c.entries.reduce((a, x) => x.value > a.value ? x : a);
      final r = records[rp[b.key]!];
      return _YrRanked(r.track, r.artist, b.value);
    }
    _YrRanked? topOfRec(bool Function(ScrobbleRecord) test) {
      final c = <int, int>{};
      final rp = <int, int>{};
      for (var i = 0; i < records.length; i++) {
        final id = pairId[i];
        if (id < 0 || !test(records[i])) continue;
        c[id] = (c[id] ?? 0) + 1;
        rp.putIfAbsent(id, () => i);
      }
      if (c.isEmpty) return null;
      final b = c.entries.reduce((a, x) => x.value > a.value ? x : a);
      final r = records[rp[b.key]!];
      return _YrRanked(r.track, r.artist, b.value);
    }
    final bestMonthIdx = d.monthly.indexOf(d.monthly.fold<int>(0, (m, v) => v > m ? v : m));
    d.monthTrack = topOf((t) => t.month == bestMonthIdx + 1);
    if (d.artists.isNotEmpty) {
      final top = d.artists.first.name.toLowerCase();
      d.artistTrack = topOfRec((r) => r.artist.toLowerCase().contains(top));
    }
    d.busiestTrack = topOf((t) => dk(t) == d.busiestDay);
    d.peakTrack = topOf((t) => bucketOf(t.hour) == persona);
    d.streakTrack = topOf((t) => streakDays.contains(dk(t)));
    {
      final m = pairStrs.length + 1;
      final c = <int, int>{};
      final rp = <int, int>{};
      for (var i = 0; i < records.length; i++) {
        final id = pairId[i];
        if (id < 0) continue;
        final k = dayIdOf[i] * m + id;
        c[k] = (c[k] ?? 0) + 1;
        rp.putIfAbsent(k, () => i);
      }
      if (c.isNotEmpty) {
        final b = c.entries.reduce((a, x) => x.value > a.value ? x : a);
        final r = records[rp[b.key]!];
        d.dayRecord = _YrRanked(r.track, r.artist, b.value);
        final q = dayStrs[b.key ~/ m].split('-');
        d.dayRecordDate = '${q[2]}/${q[1]}/${q[0]}';
      }
    }
    final withTrack = <int>[
      for (var i = 0; i < records.length; i++)
        if (pairId[i] >= 0) i
    ];
    if (withTrack.isNotEmpty) {
      final r = records[withTrack[math.Random(year).nextInt(withTrack.length)]];
      d.randomTrack = _YrRanked(r.track, r.artist, 1);
    }

    // First scrobble of the year
    {
      var bi = -1;
      for (var i = 0; i < records.length; i++) {
        if (pairId[i] >= 0 && (bi < 0 || records[i].ts < records[bi].ts)) bi = i;
      }
      if (bi >= 0) {
        d.firstTrack = _YrRanked(records[bi].track, records[bi].artist, 1);
        d.firstTs = records[bi].ts;
      }
    }

    // Collectible cards: first day + favourite title of each top-5 artist
    {
      final top5 = {for (final x in d.artists.take(5)) x.name};
      final firstOf = <String, int>{};
      final tc = <String, Map<String, int>>{};
      for (var i = 0; i < records.length; i++) {
        final r = records[i];
        if (r.artist.isEmpty) continue;
        final parts = LibraryMerge.splitOn ? (partsMemo[r.artist] ?? [r.artist]) : [r.artist];
        for (final x in parts) {
          if (!top5.contains(x)) continue;
          final f = firstOf[x];
          if (f == null || r.ts < f) firstOf[x] = r.ts;
          if (r.track.isNotEmpty) {
            final m = tc[x] ??= {};
            m[r.track] = (m[r.track] ?? 0) + 1;
          }
        }
      }
      for (final x in top5) {
        final f = firstOf[x];
        final m = tc[x];
        final best = (m == null || m.isEmpty) ? null : m.entries.reduce((p, q) => q.value > p.value ? q : p);
        final t = f == null ? null : DateTime.fromMillisecondsSinceEpoch(f * 1000);
        d.artistInfo[x] = (
          first: t == null ? '' : '${t.year}-${t.month.toString().padLeft(2, '0')}-${t.day.toString().padLeft(2, '0')}',
          track: best?.key ?? '',
          trackCount: best?.value ?? 0,
        );
      }
    }

    // Discoveries: artists never scrobbled in any earlier year. Only computed
    // when every earlier year since registration is in the local cache.
    final reg = a.reg;
    if (a.prior != null && year > reg) {
      final before = <String>{};
      for (final rs in a.prior!) {
        for (final r in rs) {
          before.add(r.artist);
        }
      }
      d.newArtists = artistCount.keys.where((x) => !before.contains(x)).length;
      d.discTrack = topOfRec((r) => !before.contains(r.artist));
    }
    return d;
  }

// What to play on a slide (type: tracks / artists / albums).
class _PvReq {
  final String type, name, artist;
  const _PvReq(this.type, this.name, this.artist);
  _PvReq.of(String type, _YrRanked r) : this(type, r.name, r.artist);
}

class _PvRes {
  final String url, title;
  const _PvRes(this.url, this.title);
}

class _YrFriend {
  final String name;
  final int total;
  final String image;
  const _YrFriend(this.name, this.total, [this.image = '']);
}

class _YrFriends {
  final List<_YrFriend> board; // friends with scrobbles this year
  final String? twin;           // friend with the most artists in common
  final List<String> shared;    // shared artists (display names, my rank order)
  final int sharedCount;
  final Map<String, String> images; // friend name -> avatar url
  final String myImage;
  const _YrFriends(this.board, this.twin, this.shared, this.sharedCount, this.images, this.myImage);
}

class YearRecapPage extends StatefulWidget {
  final LastFmService service;
  final String username;
  const YearRecapPage({super.key, required this.service, required this.username});

  @override
  State<YearRecapPage> createState() => _YearRecapPageState();
}

class _YearRecapPageState extends State<YearRecapPage> with TickerProviderStateMixin {
  // Only finished years are available (the current year is not over yet).
  late int _year = _kYearRecapAllowCurrent ? DateTime.now().year : DateTime.now().year - 1;
  _YrData? _data;
  bool _loading = true;
  bool _error = false;
  double _progress = 0;
  int _slide = 0;
  final PageController _pages = PageController();
  final GlobalKey _shareKey = GlobalKey();
  // Hidden 9:16 frame used for single-slide sharing
  final GlobalKey _frameKey = GlobalKey();
  final ValueNotifier<int?> _frameIdx = ValueNotifier(null);
  bool _sharing = false;
  // Profile picture url used as the share card background ('' = none)
  final ValueNotifier<Uint8List?> _photo = ValueNotifier(null);
  bool _photoDark = false; // true = dark picture, so the header text is white
  final ValueNotifier<bool> _profileOn = ValueNotifier(true);
  final ValueNotifier<bool> _sharingN = ValueNotifier(false);
  _YrFriends? _friendsData;
  int _token = 0;

  // Shapes that dance to the preview playing (loudness + beat of the MP3)
  final MusicPulse _pulse = MusicPulse();
  final Map<String, PulseTrack?> _pulseCache = {};
  // Suspense: indexes of the slides whose answer was revealed, current slide
  final ValueNotifier<Set<int>> _opened = ValueNotifier(<int>{});
  final ValueNotifier<int> _curN = ValueNotifier(0);
  List<int> _veilList = const []; // 0 none, 1 blurred cover (mystery), 2 hidden cover (card pack)
  List<bool> _interList = const []; // slides with their own gestures: no tap zones
  String _curKey = ''; // preview playing now (same song across slides = no restart)
  int _veilOf(int i) => i >= 0 && i < _veilList.length ? _veilList[i] : 0;
  bool _isInter(int i) => i >= 0 && i < _interList.length && _interList[i];
  bool _veiled(int i) => _veilOf(i) != 0 && !_opened.value.contains(i);

  void _open(int i) {
    if (_opened.value.contains(i)) return;
    _opened.value = {..._opened.value, i};
    HapticFeedback.mediumImpact();
    if (mounted) setState(() {});
  }

  // Card picked in the pack after it was opened (null = #1)
  _YrRanked? _packPick;

  // Teasers move on by themselves, only if they are still the current slide.
  void _autoNext(int i) {
    if (!mounted || _slide != i || !_pages.hasClients) return;
    _next();
  }

  // Preview turned down while a drum roll / riser plays, then back up.
  Timer? _duckTimer;
  void _duck(int ms) {
    if (!_playing.value) return;
    _duckTimer?.cancel();
    _fadeTimer?.cancel();
    _audio.setVolume(0.3);
    _duckTimer = Timer(Duration(milliseconds: ms), () {
      var v = 0.3;
      _duckTimer = Timer.periodic(const Duration(milliseconds: 60), (t) {
        v = math.min(1.0, v + 0.07);
        _audio.setVolume(v);
        if (v >= 1) t.cancel();
      });
    });
  }

  // "≈ 1 234 h of music" + the small note in brackets on its own line.
  Widget _hoursLine(ColorScheme s, int hours) {
    final raw = tx('yr_hours', {'h': _fmt(hours)});
    final m = RegExp(r'\s*[\(（]([^\)）]*)[\)）]').firstMatch(raw);
    final main = m == null ? raw : raw.replaceFirst(m.group(0)!, '');
    return Column(mainAxisSize: MainAxisSize.min, children: [
      Text(main, textAlign: TextAlign.center, style: TextStyle(color: _yrSoft(s), fontSize: 14)),
      if (m != null)
        Text(m.group(1)!, textAlign: TextAlign.center,
            style: TextStyle(color: _yrSoft(s).withValues(alpha: 0.6), fontSize: 10, fontStyle: FontStyle.italic)),
    ]);
  }

  Future<void> _toggleSound() async {
    final on = !_YrSfx.i.on.value;
    _YrSfx.i.on.value = on;
    HapticFeedback.selectionClick();
    try {
      final p = await SharedPreferences.getInstance();
      await p.setBool('ls_year_sound', on);
    } catch (_) {}
  }

  // #1 card flipped: its picture comes in behind, the music starts, confetti.
  void _revealPack(int i, _YrRanked top) {
    _open(i);
    HapticFeedback.heavyImpact();
    if (!mounted) return;
    showM3Confetti(context);
    if (_curN.value == i) _playReq(_PvReq.of('artists', top));
  }

  // ── Deezer preview (auto-play on top slides, with fade-in) ──
  final AudioPlayer _audio = AudioPlayer();
  final Map<String, _PvRes?> _previewCache = {};
  Timer? _fadeTimer;
  int _playToken = 0;

  List<_PvReq?> _pvList = const [];
  List<bool> _heroList = const []; // slides whose #1 cover is the full-bleed background
  List<_PvReq?> _bgList = const []; // cover used as the background of each slide
  _YrBg _heroBg = _YrBg.full; // #1 slides: own choice, full screen by default
  Color _hFg = Colors.white; // text colour of the #1 slides (white on image, theme colour otherwise)
  List<Shadow> get _hSh => _hFg == Colors.white ? const [Shadow(blurRadius: 18, color: Color(0x99000000))] : const [];
  bool _isHero(int i) => i >= 0 && i < _heroList.length && _heroList[i];
  _YrBg _modeOf(int i) => _isHero(i) ? _heroBg : _bgMode;
  _YrBg _bgMode = _YrBg.band; // other slides: full screen / top band / none (also drives the share)
  final ValueNotifier<String> _sumBg = ValueNotifier('cover'); // summary card: cover / profile / none
  _YrRanked? _twinTrack;
  final ValueNotifier<bool> _playing = ValueNotifier(false);
  final ValueNotifier<String> _nowTitle = ValueNotifier('');
  bool _userPaused = false;

  // Temporary look for the share image: restored when the recap is closed
  Map<String, Object?>? _styleBackup;
  void _backupStyle() {
    _styleBackup ??= {
      'accent': accentNotifier.value, 'dyn': useDynamicColorNotifier.value, 'np': useNowPlayingColorNotifier.value,
      'art': artworkColorThemeNotifier.value, 'dn': useDayNightAccentNotifier.value,
      'mode': themeModeNotifier.value, 'font': appFontNotifier.value,
      'harm': colorHarmonyNotifier.value, 'shape': imageShapeNotifier.value,
    };
  }

  void _restoreStyle() {
    final b = _styleBackup;
    if (b == null) return;
    _styleBackup = null;
    accentNotifier.value = b['accent'] as Color;
    useDynamicColorNotifier.value = b['dyn'] as bool;
    useNowPlayingColorNotifier.value = b['np'] as bool;
    artworkColorThemeNotifier.value = b['art'] as bool;
    useDayNightAccentNotifier.value = b['dn'] as bool;
    themeModeNotifier.value = b['mode'] as ThemeMode;
    appFontNotifier.value = b['font'] as String;
    colorHarmonyNotifier.value = b['harm'] as String;
    imageShapeNotifier.value = b['shape'] as String;
  }

  void _openStyle() {
    showModalBottomSheet<void>(
      context: context,
      sheetAnimationStyle: kM3SheetAnimation,
      isScrollControlled: true,
      useSafeArea: true,
      showDragHandle: true,
      barrierColor: Colors.black26,
      builder: (ctx) {
        final sc = Theme.of(ctx).colorScheme;
        const colors = [0xFF7C3AED, 0xFF6366F1, 0xFF1D4ED8, 0xFF0EA5E9, 0xFF14B8A6, 0xFF16A34A, 0xFFEAB308, 0xFFF97316, 0xFFE11D48, 0xFFEC4899];
        const fonts = [
          ('', 'Auto'), ('Inter', 'Inter'), ('SpaceGrotesk', 'Space Grotesk'), ('GoogleSansFlex', 'Google Sans Flex'),
          ('OpenSans', 'Open Sans'), ('Roboto', 'Roboto'), ('RobotoSlab', 'Roboto Slab'), ('DancingScript', 'Dancing Script'),
          ('Spirax', 'Spirax'), ('Mynerve', 'Mynerve'), ('SingleDay', 'Single Day'), ('BetaniaPatmosGDL', 'Betania Patmos GDL'),
          ('Ndot57', 'Nothing Ndot 57'), ('Ndot55', 'Nothing Ndot 55'), ('Ndot77', 'Nothing Ndot 77'), ('NType82', 'Nothing NType 82'),
        ];
        const harmonies = ['mono', 'tinted', 'classic', 'vivid', 'soft'];
        Widget title(String t) => Padding(
              padding: const EdgeInsets.only(top: 18, bottom: 10),
              child: Text(t, style: TextStyle(color: sc.onSurface, fontSize: 14, fontWeight: FontWeight.w800)),
            );
        return DraggableScrollableSheet(
          expand: false,
          initialChildSize: 0.6,
          minChildSize: 0.35,
          maxChildSize: 0.95,
          builder: (_, scroll) => ListView(
            controller: scroll,
            padding: const EdgeInsets.fromLTRB(20, 0, 20, 28),
            children: [
              Text(tx('yr_style'), style: TextStyle(color: sc.onSurface, fontSize: 18, fontWeight: FontWeight.w900)),
              const SizedBox(height: 12),
              ValueListenableBuilder<Color>(
                valueListenable: accentNotifier,
                builder: (_, cur, _) => Wrap(spacing: 10, runSpacing: 10, children: [
                  for (final c in colors)
                    GestureDetector(
                      onTap: () {
                        _backupStyle();
                        useDynamicColorNotifier.value = false;
                        useNowPlayingColorNotifier.value = false;
                        artworkColorThemeNotifier.value = false;
                        useDayNightAccentNotifier.value = false;
                        accentNotifier.value = Color(c);
                      },
                      child: Container(
                        width: 40, height: 40,
                        decoration: BoxDecoration(
                          color: Color(c), shape: BoxShape.circle,
                          border: Border.all(color: cur.toARGB32() == c ? sc.onSurface : Colors.transparent, width: 3),
                        ),
                      ),
                    ),
                ]),
              ),
              title(tx('ap_harmony_title')),
              ValueListenableBuilder<String>(
                valueListenable: colorHarmonyNotifier,
                builder: (_, h, _) => Wrap(spacing: 8, runSpacing: 4, children: [
                  for (final k in harmonies)
                    ChoiceChip(
                      label: Text(tx('ap_harmony_$k')),
                      selected: h == k,
                      onSelected: (_) { _backupStyle(); colorHarmonyNotifier.value = k; },
                    ),
                ]),
              ),
              const SizedBox(height: 18),
              ValueListenableBuilder<ThemeMode>(
                valueListenable: themeModeNotifier,
                builder: (_, m, _) => SegmentedButton<ThemeMode>(
                  showSelectedIcon: false,
                  segments: const [
                    ButtonSegment(value: ThemeMode.light, icon: Icon(Icons.light_mode_rounded)),
                    ButtonSegment(value: ThemeMode.dark, icon: Icon(Icons.dark_mode_rounded)),
                  ],
                  selected: {m == ThemeMode.light ? ThemeMode.light : ThemeMode.dark},
                  onSelectionChanged: (v) { _backupStyle(); themeModeNotifier.value = v.first; },
                ),
              ),
              title(tx('shape_title')),
              ValueListenableBuilder<String>(
                valueListenable: imageShapeNotifier,
                builder: (_, mode, _) => Wrap(spacing: 10, runSpacing: 10, crossAxisAlignment: WrapCrossAlignment.center, children: [
                  for (final m in ['mix', for (var i = 0; i < kM3ImageShapeCount; i++) 'shape:$i'])
                    GestureDetector(
                      onTap: () { _backupStyle(); imageShapeNotifier.value = m; },
                      child: Container(
                        width: 44, height: 44,
                        alignment: Alignment.center,
                        decoration: ShapeDecoration(
                          color: mode == m ? sc.primary : sc.secondaryContainer,
                          shape: m == 'mix' ? const CircleBorder() : m3ImageShape(int.parse(m.substring(6)), 44),
                        ),
                        child: m == 'mix'
                            ? Icon(Icons.auto_awesome_rounded, size: 20, color: mode == m ? sc.onPrimary : sc.onSecondaryContainer)
                            : null,
                      ),
                    ),
                ]),
              ),
              title(tx('txt_font')),
              ValueListenableBuilder<String>(
                valueListenable: appFontNotifier,
                builder: (_, f, _) => Wrap(spacing: 8, runSpacing: 4, children: [
                  for (final ft in fonts)
                    ChoiceChip(
                      label: Text(ft.$1.isEmpty ? tx('txt_font_def') : ft.$2, style: ft.$1.isEmpty ? null : TextStyle(fontFamily: ft.$1)),
                      selected: f == ft.$1,
                      onSelected: (_) { _backupStyle(); appFontNotifier.value = ft.$1; },
                    ),
                ]),
              ),
            ],
          ),
        );
      },
    );
  }
  StreamSubscription? _stateSub, _posSub, _durSub;
  Duration _dur = Duration.zero;
  final ValueNotifier<double> _prog = ValueNotifier(0);

  Future<void> _loadTwinTrack(String user) async {
    try {
      final l = await widget.service.getTopTracks(user: user, period: '12month', limit: 1);
      if (l.isEmpty || !mounted) return;
      final t = l.first as Map;
      final a = t['artist'];
      final an = a is Map ? (a['name'] ?? a['#text'] ?? '') : '$a';
      setState(() => _twinTrack = _YrRanked('${t['name']}', '$an', 1));
    } catch (_) {}
  }

  bool _same(String a, String b) => a.toLowerCase().trim() == b.toLowerCase().trim();

  Future<_PvRes?> _deezerPreview(_PvReq q) async {
    final key = '${q.type}|${q.artist}|${q.name}';
    if (_previewCache.containsKey(key)) return _previewCache[key];
    _PvRes? res;
    try {
      Future<Map<String, dynamic>?> get(Uri u) async {
        final r = await ApiHttp.get(u).timeout(const Duration(seconds: 6));
        return r.statusCode == 200 ? jsonDecode(r.body) as Map<String, dynamic> : null;
      }
      List<Map<String, dynamic>> list(Map<String, dynamic>? j) =>
          (j?['data'] as List?)?.cast<Map<String, dynamic>>() ?? const [];
      _PvRes? pick(List<Map<String, dynamic>> l, {String? artist}) {
        Map<String, dynamic>? best;
        for (final t in l) {
          if (((t['preview'] as String?) ?? '').isEmpty) continue;
          final an = '${(t['artist'] as Map?)?['name'] ?? ''}';
          if (artist == null || artist.isEmpty || _same(an, artist)) { best = t; break; }
        }
        if (best == null) return null;
        return _PvRes(best['preview'] as String, '${best['title']} — ${(best['artist'] as Map?)?['name'] ?? ''}');
      }
      if (q.type == 'tracks') {
        res = pick(list(await get(Uri.https('api.deezer.com', '/search', {'q': 'artist:"${q.artist}" track:"${q.name}"', 'limit': '5'}))), artist: q.artist);
        if (res == null) {
          final l2 = list(await get(Uri.https('api.deezer.com', '/search', {'q': '${q.artist} ${q.name}', 'limit': '8'})));
          res = pick(l2, artist: q.artist);
        }
      } else if (q.type == 'artists') {
        final arts = list(await get(Uri.https('api.deezer.com', '/search/artist', {'q': q.name, 'limit': '5'})));
        Map<String, dynamic>? a;
        for (final x in arts) { if (_same('${x['name']}', q.name)) { a = x; break; } }
        if (a != null) res = pick(list(await get(Uri.https('api.deezer.com', '/artist/${a['id']}/top', {'limit': '10'}))));
      } else {
        final als = list(await get(Uri.https('api.deezer.com', '/search/album', {'q': '${q.artist} ${q.name}', 'limit': '3'})));
        Map<String, dynamic>? a;
        for (final x in als) { if (_same('${(x['artist'] as Map?)?['name']}', q.artist)) { a = x; break; } }
        if (a != null) {
          final tr = list(await get(Uri.https('api.deezer.com', '/album/${a['id']}/tracks', {'limit': '10'})));
          // album track endpoint has no artist field: fall back to the album artist
          for (final t in tr) {
            final u = (t['preview'] as String?) ?? '';
            if (u.isNotEmpty) { res = _PvRes(u, '${t['title']} — ${q.artist}'); break; }
          }
        }
      }
    } catch (_) {}
    _previewCache[key] = res;
    return res;
  }

  Future<void> _stopPreview() async {
    _playToken++;
    _fadeTimer?.cancel();
    _duckTimer?.cancel();
    _nowTitle.value = '';
    _prog.value = 0;
    _curKey = '';
    _pulse.setTrack(null);
    _pulse.setPosition(Duration.zero);
    try { await _audio.stop(); } catch (_) {}
  }

  Future<void> _playForSlide(int i) => _playReq(i >= 0 && i < _pvList.length ? _pvList[i] : null);

  Future<void> _playReq(_PvReq? q) async {
    final key = q == null ? '' : '${q.type}|${q.artist}|${q.name}';
    // Next slide plays the same song: let it run instead of restarting it
    if (key.isNotEmpty && key == _curKey) return;
    await _stopPreview();
    if (q == null) return;
    _curKey = key;
    final tok = _playToken;
    final r = await _deezerPreview(q);
    if (r == null || !mounted || tok != _playToken) return;
    _nowTitle.value = r.title;
    _loadPulse(r.url, tok);
    if (_userPaused) { _pendingUrl = r.url; return; }
    await _startUrl(r.url, tok);
  }

  // Loudness curve + tempo of the preview (read from the MP3 frames, see
  // m3_music_pulse.dart). No curve (web CORS, timeout): the shapes just sway.
  Future<void> _loadPulse(String url, int tok) async {
    if (!_pulseCache.containsKey(url)) {
      PulseTrack? t;
      try {
        final r = await ApiHttp.get(Uri.parse(url), api: 'cdn').timeout(const Duration(seconds: 10));
        if (r.statusCode == 200 && r.bodyBytes.length > 4096) t = await compute(analyzeMp3Pulse, r.bodyBytes);
      } catch (_) {}
      _pulseCache[url] = t;
    }
    if (mounted && tok == _playToken) _pulse.setTrack(_pulseCache[url]);
  }

  String? _pendingUrl;

  Future<void> _startUrl(String url, int tok) async {
    try {
      await _audio.setReleaseMode(ReleaseMode.stop);
      await _audio.setVolume(0);
      _pulse.setGain(0);
      await _audio.play(UrlSource(url));
    } catch (_) { return; }
    if (tok != _playToken) return;
    var step = 0;
    _fadeTimer?.cancel();
    _fadeTimer = Timer.periodic(const Duration(milliseconds: 100), (t) {
      step++;
      final v = (step / 15).clamp(0.0, 1.0);
      _audio.setVolume(v);
      _pulse.setGain(v);
      if (v >= 1.0) t.cancel();
    });
  }

  Future<void> _togglePlay() async {
    if (_playing.value) {
      _userPaused = true;
      _fadeTimer?.cancel();
      await _audio.pause();
    } else {
      _userPaused = false;
      if (_pendingUrl != null) {
        final u = _pendingUrl!; _pendingUrl = null;
        await _startUrl(u, _playToken);
      } else {
        await _audio.resume();
        _audio.setVolume(1);
        _pulse.setGain(1);
      }
    }
  }

  @override
  void initState() {
    super.initState();
    _pulse.attach(this);
    _YrSfx.i.onDuck = _duck;
    _YrSfx.i.init();
    _durSub = _audio.onDurationChanged.listen((x) => _dur = x);
    _posSub = _audio.onPositionChanged.listen((pos) {
      _pulse.setPosition(pos);
      final t = _dur.inMilliseconds;
      if (t <= 0) return;
      _prog.value = (pos.inMilliseconds / t).clamp(0.0, 1.0);
      final rem = t - pos.inMilliseconds;
      if (rem <= 2500) { // fade-out
        final g = (rem / 2500).clamp(0.0, 1.0);
        _audio.setVolume(g);
        _pulse.setGain(g);
      }
    });
    _stateSub = _audio.onPlayerStateChanged.listen((st) {
      _pulse.setPlaying(st == PlayerState.playing);
      if (mounted) _playing.value = st == PlayerState.playing;
    });
    _load();
    _loadProfile();
  }

  Future<void> _loadProfile() async {
    try {
      final p = await SharedPreferences.getInstance();
      _profileOn.value = p.getBool('ls_year_share_profile') ?? true;
      _YrSfx.i.on.value = p.getBool('ls_year_sound') ?? true;
      _sumBg.value = p.getString('ls_year_sum_bg') ?? 'cover';
      final savedBg = p.getString('ls_year_bg');
      final savedHero = p.getString('ls_year_hero_bg');
      for (final m in _YrBg.values) {
        if (m.name == savedBg && mounted) setState(() => _bgMode = m);
        if (m.name == savedHero && mounted) setState(() => _heroBg = m);
      }
      final me = await widget.service.getUserInfo();
      final imgs = me?['image'];
      var url = '';
      if (imgs is List && imgs.isNotEmpty) {
        final e = imgs.lastWhere((i) => i is Map && i['size'] == 'extralarge', orElse: () => imgs.last);
        url = (e is Map ? e['#text'] ?? '' : '').toString();
      }
      // Empty or default Last.fm picture: keep the theme gradient
      if (url.isEmpty || url.contains('2a96cbd8b46e442fc41c2b86b821562f')) return;
      // Average brightness of the picture decides white or black header text
      Uint8List? bytes;
      try {
        final r = await OfflineImageCache.responseFor(url).timeout(const Duration(seconds: 8));
        if (r.statusCode == 200 && r.bodyBytes.isNotEmpty) {
          bytes = r.bodyBytes;
          final codec = await ui.instantiateImageCodec(r.bodyBytes, targetWidth: 32, targetHeight: 32);
          final frame = await codec.getNextFrame();
          final raw = await frame.image.toByteData(format: ui.ImageByteFormat.rawRgba);
          frame.image.dispose();
          if (raw != null) {
            final px = raw.buffer.asUint8List();
            var sum = 0.0, n = 0;
            for (var i = 0; i + 3 < px.length; i += 4) {
              if (px[i + 3] < 200) continue;
              sum += 0.299 * px[i] + 0.587 * px[i + 1] + 0.114 * px[i + 2];
              n++;
            }
            if (n > 0) _photoDark = sum / n < 140;
          }
        }
      } catch (_) {}
      if (mounted && bytes != null) _photo.value = bytes;
    } catch (_) {}
  }

  @override
  void dispose() {
    _sharingN.dispose();
    _photo.dispose();
    _frameIdx.dispose();
    _profileOn.dispose();
    _sumBg.dispose();
    scheduleMicrotask(_restoreStyle);
    _stateSub?.cancel();
    _posSub?.cancel();
    _durSub?.cancel();
    _prog.dispose();
    _playing.dispose();
    _nowTitle.dispose();
    _fadeTimer?.cancel();
    _duckTimer?.cancel();
    _YrSfx.i.dispose();
    _audio.stop();
    _audio.dispose();
    _pages.dispose();
    _pulse.dispose();
    _opened.dispose();
    _curN.dispose();
    super.dispose();
  }

  List<int> get _years {
    final now = DateTime.now().year;
    final last = _kYearRecapAllowCurrent ? now : now - 1;
    final first = AllScrobblesService.getRegistrationYear().clamp(2002, now).toInt();
    return [for (var y = last; y >= first; y--) y];
  }

  final GlobalKey _yearKey = GlobalKey();

  // Year picker: a small card anchored under the year chip, made of the
  // app's own M3Chip pills (same look as every other chip selector).
  Future<void> _pickYear(ColorScheme scheme) async {
    final box = _yearKey.currentContext?.findRenderObject() as RenderBox?;
    if (box == null) return;
    final pos = box.localToGlobal(Offset.zero);
    final size = box.size;
    final screen = MediaQuery.sizeOf(context);
    final base = Theme.of(context);
    final y = await showGeneralDialog<int>(
      context: context,
      barrierDismissible: true,
      barrierLabel: '$_year',
      barrierColor: Colors.transparent,
      transitionDuration: const Duration(milliseconds: 220),
      transitionBuilder: (c, a, a2, child) => FadeTransition(
        opacity: a,
        child: ScaleTransition(
          alignment: Alignment.topRight,
          scale: Tween<double>(begin: 0.85, end: 1).animate(
              CurvedAnimation(parent: a, curve: M3Motion.emphasizedDecelerate)),
          child: child,
        ),
      ),
      pageBuilder: (ctx, a1, a2) => Theme(
        data: base.copyWith(colorScheme: scheme),
        child: Stack(children: [
          Positioned(
            top: pos.dy + size.height + 6,
            right: (screen.width - (pos.dx + size.width)).clamp(8.0, screen.width),
            child: ConstrainedBox(
              constraints: BoxConstraints(
                maxWidth: screen.width < 340 ? screen.width - 16 : 320,
                maxHeight: screen.height - (pos.dy + size.height) - 24,
              ),
              child: Material(
                color: scheme.surfaceContainerHigh,
                elevation: 3,
                shape: RoundedRectangleBorder(borderRadius: BorderRadius.circular(22)),
                clipBehavior: Clip.antiAlias,
                child: SingleChildScrollView(
                  padding: const EdgeInsets.all(12),
                  child: Wrap(
                    spacing: 8,
                    runSpacing: 8,
                    children: [
                      for (final yr in _years)
                        M3Chip(
                          selected: yr == _year,
                          label: Text('$yr'),
                          onSelected: (_) => Navigator.pop(ctx, yr),
                        ),
                    ],
                  ),
                ),
              ),
            ),
          ),
        ]),
      ),
    );
    if (y != null && y != _year) {
      _year = y;
      _load();
    }
  }

  Future<void> _load() async {
    final token = ++_token;
    setState(() {
      _friendsData = null;
      _twinTrack = null;
      _loading = true;
      _error = false;
      _progress = 0;
      _data = null;
      _slide = 0;
    });
    _opened.value = <int>{};
    _packPick = null;
    _curN.value = 0;
    if (_pages.hasClients) _pages.jumpToPage(0);
    try {
      final records = await AllScrobblesService.loadYear(
        _year,
        widget.service,
        onProgress: (loaded, total) {
          if (mounted && total > 0) setState(() => _progress = loaded / total);
        },
      );
      if (!mounted) return;
      final reg = AllScrobblesService.getRegistrationYear();
      List<List<ScrobbleRecord>>? prior = [];
      for (var y = reg; y < _year; y++) {
        final rs = AllScrobblesService.isYearCached(y) ? AllScrobblesService.getRecordsForYear(y) : null;
        if (rs == null) { prior = null; break; }
        prior!.add(rs);
      }
      final data = await compute(_yrCompute, _YrIn(
        records, _year, reg, LibraryMerge.knownSync(widget.service.username),
        LibraryMerge.splitOn, LibraryMerge.mergeOn, prior));
      if (!mounted || token != _token) return;
      setState(() {
        _data = data;
        _loading = false;
      });
      if (data.total > 0) _loadFriends(_year, data, token);
      WidgetsBinding.instance.addPostFrameCallback((_) { if (mounted && token == _token) _playForSlide(_slide); });
    } catch (_) {
      if (!mounted) return;
      setState(() {
        _loading = false;
        _error = true;
      });
    }
  }

  // ── Aggregation ──────────────────────────────────────────────────────────

  // ── Friends ──────────────────────────────────────────────────────────────
  // Yearly totals: one cheap call per friend (limit 1 -> only the total).
  // Taste twin: overlap between your top artists of the year and the friend
  // libraries already synced by FriendsLibraryService (no extra requests).
  Future<void> _loadFriends(int year, _YrData d, int token) async {
    try {
      final raw = await widget.service.getFriends(limit: 30, withRecentTrack: false);
      String bestImg(dynamic imgs) {
        if (imgs is! List || imgs.isEmpty) return '';
        final e = imgs.lastWhere((i) => i is Map && i['size'] == 'extralarge', orElse: () => imgs.last);
        return (e is Map ? e['#text'] ?? '' : '').toString();
      }

      final images = <String, String>{};
      final names = <String>[];
      for (final f in raw) {
        if (f is Map && (f['name'] ?? '').toString().isNotEmpty) {
          final n = f['name'].toString();
          names.add(n);
          images[n] = bestImg(f['image']);
        }
      }
      if (names.length > 20) names.removeRange(20, names.length);
      var myImage = '';
      try {
        final me = await widget.service.getUserInfo();
        myImage = bestImg(me?['image']);
      } catch (_) {}
      if (names.isEmpty) return;
      final now = DateTime.now();
      final from = DateTime(year, 1, 1).millisecondsSinceEpoch ~/ 1000;
      final to = (year == now.year ? now.add(const Duration(minutes: 1)) : DateTime(year + 1, 1, 1))
              .millisecondsSinceEpoch ~/ 1000;

      final board = <_YrFriend>[];
      for (var i = 0; i < names.length; i += 5) {
        final batch = names.skip(i).take(5);
        final res = await Future.wait(batch.map((n) async {
          try {
            final r = await widget.service.getRecentTracks(user: n, from: from, to: to, limit: 1);
            final t = int.tryParse((r['@attr']?['total'] ?? '0').toString()) ?? 0;
            return _YrFriend(n, t, images[n] ?? '');
          } catch (_) {
            return _YrFriend(n, 0); // private profile / error: skipped below
          }
        }));
        board.addAll(res.where((r) => r.total > 0));
        if (!mounted || token != _token) return;
      }

      String? twin;
      var shared = <String>[];
      var best = 0;
      final mine = d.topArtistNames;
      for (final n in names) {
        final lib = FriendsLibraryService.get(n);
        if (lib == null) continue;
        final theirs = lib.artists.take(150).map((a) => (a['name'] ?? '').toString().toLowerCase()).toSet();
        final common = mine.where((a) => theirs.contains(a.toLowerCase())).toList();
        if (common.length > best) {
          best = common.length;
          twin = n;
          shared = common;
        }
      }
      if (!mounted || token != _token) return;
      setState(() => _friendsData = _YrFriends(board, twin, shared.take(6).toList(), best, images, myImage));
      if (twin != null) _loadTwinTrack(twin);
    } catch (_) {
      // Friends are a bonus: no friends / network error -> no friend slides.
    }
  }

  // ── Helpers ──────────────────────────────────────────────────────────────
  String _fmt(int n) {
    final s = n.toString();
    final b = StringBuffer();
    for (var i = 0; i < s.length; i++) {
      if (i > 0 && (s.length - i) % 3 == 0) b.write('\u202f');
      b.write(s[i]);
    }
    return b.toString();
  }

  List<String> get _months => tx('yr_months').split(',');

  List<String> get _monthsFull => tx('yr_months_full').split(',');
  List<String> get _monthsGen => tx('yr_months_gen').split(',');
  List<String> get _weekdaysFull => tx('yr_weekdays_full').split(',');

  // "13 octobre" / "October 13" / "10月13日" depending on the language.
  String _dayLabel(String key) {
    final p = key.split('-');
    final m = int.parse(p[1]);
    final names = _monthsGen;
    return tx('yr_day_fmt', {
      'd': '${int.parse(p[2])}',
      'm': m - 1 < names.length ? names[m - 1] : p[1],
    });
  }

  Future<void> _share() async {
    if (_sharing) return;
    // Only the button listens to this: rebuilding the page here would reset
    // the card's image loaders to their placeholder right before the capture.
    _sharing = true;
    _sharingN.value = true;
    try {
      final top = (_sumBg.value == 'cover' && _data?.artists.isNotEmpty == true) ? _data!.artists.first : null;
      if (top != null) {
        try {
          final url = await _yrResolveUrl('artists', top.name, '').timeout(const Duration(seconds: 6));
          if (url.isNotEmpty) await ImageService.prefetchBytes(url).timeout(const Duration(seconds: 8));
        } catch (_) {}
      }
      await Future.delayed(const Duration(milliseconds: 300));
      await WidgetsBinding.instance.endOfFrame;
      final rb = _shareKey.currentContext?.findRenderObject() as RenderRepaintBoundary?;
      if (rb == null) throw StateError('no boundary');
      final img = await rb.toImage(pixelRatio: 3.0);
      final bytes = await img.toByteData(format: ui.ImageByteFormat.png);
      img.dispose();
      if (bytes == null) throw StateError('no bytes');
      await AppShare.shareBytes('laststats_year_${widget.username}_$_year.png', bytes.buffer.asUint8List());
    } catch (_) {
      if (mounted) {
        ScaffoldMessenger.of(context).showSnackBar(SnackBar(content: Text(tx('yr_share_err'))));
      }
    } finally {
      _sharing = false;
      if (mounted) _sharingN.value = false;
    }
  }

  // Share the slide currently shown, inside the same themed 9:16 card as the final recap.
  // The slide is rebuilt off-screen at a fixed phone size with all animations finished.
  Future<void> _shareSlide() async {
    if (_sharing || _data == null) return;
    _sharing = true;
    _sharingN.value = true;
    try {
      // Download the cover first, so the poster never gets captured with an empty background
      final req = (_modeOf(_slide) != _YrBg.none && _slide < _bgList.length) ? _bgList[_slide] : null;
      if (req != null) {
        try {
          final url = await _yrResolveUrl(req.type, req.name, req.artist).timeout(const Duration(seconds: 6));
          if (url.isNotEmpty) await ImageService.prefetchBytes(url).timeout(const Duration(seconds: 8));
        } catch (_) {}
      }
      _yrInstant = true;
      _frameIdx.value = _slide;
      // Let the frame (and the pictures) build and load before the capture
      await Future.delayed(const Duration(milliseconds: 1600));
      await WidgetsBinding.instance.endOfFrame;
      await WidgetsBinding.instance.endOfFrame;
      final fb = _frameKey.currentContext?.findRenderObject() as RenderRepaintBoundary?;
      if (fb == null) throw StateError('no frame');
      final img = await fb.toImage(pixelRatio: 3.0);
      final bytes = await img.toByteData(format: ui.ImageByteFormat.png);
      img.dispose();
      if (bytes == null) throw StateError('no bytes');
      await AppShare.shareBytes('laststats_year_${widget.username}_${_year}_${_slide + 1}.png', bytes.buffer.asUint8List());
    } catch (_) {
      if (mounted) {
        ScaffoldMessenger.of(context).showSnackBar(SnackBar(content: Text(tx('yr_share_err'))));
      }
    } finally {
      _frameIdx.value = null;
      _yrInstant = false;
      _sharing = false;
      if (mounted) _sharingN.value = false;
    }
  }

  // Image behind the slides: full screen -> top band -> none (saved, also used by the share)
  Future<void> _cycleBg() async {
    final hero = _isHero(_slide);
    final next = _YrBg.values[(_modeOf(_slide).index + 1) % _YrBg.values.length];
    setState(() { if (hero) { _heroBg = next; } else { _bgMode = next; } });
    final p = await SharedPreferences.getInstance();
    await p.setString(hero ? 'ls_year_hero_bg' : 'ls_year_bg', next.name);
  }

  // Colours of the slide texts when a full-screen image sits behind them
  ColorScheme _onImageScheme(ColorScheme b) => b.copyWith(
        primary: Color.lerp(b.primary, Colors.white, 0.55),
        onPrimaryContainer: Colors.white,
        primaryContainer: const Color(0x61000000),
        onSurface: Colors.white,
      );

  void _next() {
    if (_data == null) return;
    if (_veilOf(_slide) == 1 && _veiled(_slide)) {
      _open(_slide);
      return;
    }
    if (_slide < _slideCount - 1) {
      _pages.nextPage(duration: M3Motion.spatialFastDuration, curve: M3Motion.spatialFast);
    }
  }

  void _prev() {
    if (_slide > 0) {
      _pages.previousPage(duration: M3Motion.spatialFastDuration, curve: M3Motion.spatialFast);
    }
  }

  // Slide count of the last build (rebuilding every slide just to count them
  // on each tap was wasteful).
  int _nSlides = 0;
  int get _slideCount => _nSlides;

  // Same prev/next button as the week/month recap
  Widget _navBtn(ColorScheme scheme, IconData icon, bool enabled, VoidCallback onTap) {
    return M3TonalButton(
      width: 72,
      height: 52,
      padding: EdgeInsets.zero,
      color: scheme.primaryContainer,
      radius: BorderRadius.circular(26),
      onTap: enabled ? onTap : null,
      child: Icon(icon, color: scheme.onPrimaryContainer, size: 28),
    );
  }

  // ── Build ────────────────────────────────────────────────────────────────
  @override
  Widget build(BuildContext context) {
    final scheme = Theme.of(context).colorScheme;
    final d = _data;
    final ready = d != null && d.total > 0;
    final slides = ready ? _buildSlides(scheme) : const <Widget>[];
    _nSlides = slides.length;
    // Image behind the page (also behind the status bar, top bar and buttons)
    final lastSlide = ready && _slide >= slides.length - 1;
    final bgMode = _modeOf(_slide);
    final bgReq = (ready && !lastSlide && bgMode != _YrBg.none && _slide < _bgList.length) ? _bgList[_slide] : null;
    // Card pack still closed: its cover is hidden, the page keeps the theme colours
    final hidden = ready && _veilOf(_slide) == 2 && _veiled(_slide);
    final bgFull = bgReq != null && bgMode == _YrBg.full && !hidden;
    final bgBand = bgReq != null && bgMode == _YrBg.band && !hidden;
    final still = M3Motion.reduced(context);
    _pulse.enabled = !still;
    final onImg = bgFull || bgBand; // the top bar sits on the image
    final topFg = onImg ? Colors.white : scheme.onSurface;
    final softFg = bgFull ? Colors.white.withValues(alpha: 0.85) : _yrSoft(scheme);

    return AnnotatedRegion<SystemUiOverlayStyle>(
      value: ((onImg || Theme.of(context).brightness == Brightness.dark) ? SystemUiOverlayStyle.light : SystemUiOverlayStyle.dark)
          .copyWith(statusBarColor: Colors.transparent),
      child: Scaffold(
      backgroundColor: scheme.surface,
      body: Stack(clipBehavior: Clip.none, children: [Positioned.fill(child: DecoratedBox(
        decoration: BoxDecoration(
          gradient: LinearGradient(
            colors: [scheme.primaryContainer.withValues(alpha: 0.6), scheme.surface],
            begin: Alignment.topCenter,
            end: Alignment.bottomCenter,
            stops: const [0, 0.4],
          ),
        ),
        child: Stack(children: [
          Positioned.fill(
            child: _YrVeil(
              kind: ready ? _veilOf(_slide) : 0,
              veiled: ready && _veiled(_slide),
              child: AnimatedSwitcher(
                duration: const Duration(milliseconds: 450),
                child: bgReq == null
                    ? const SizedBox.shrink(key: ValueKey('nobg'))
                    : _YrBackdrop(
                        key: ValueKey('${bgReq.type}|${bgReq.name}|${bgReq.artist}|${bgMode == _YrBg.band}'),
                        type: bgReq.type,
                        name: bgReq.name,
                        artist: bgReq.artist,
                        band: bgMode == _YrBg.band,
                      ),
              ),
            ),
          ),
          // Material shapes floating along the edges, dancing to the preview
          Positioned.fill(
            child: PulseShapeField(
              pulse: _pulse,
              layout: ready ? _slide : -1,
              still: still,
              calm: lastSlide || bgFull,
              glow: bgFull ? null : scheme.primary,
              colors: bgFull
                  ? [for (final a in const [0.16, 0.10, 0.14, 0.12, 0.5, 0.1, 0.14]) Colors.white.withValues(alpha: a)]
                  : [
                      scheme.primaryContainer,
                      scheme.tertiaryContainer,
                      scheme.secondaryContainer,
                      scheme.primary.withValues(alpha: 0.55),
                      scheme.tertiary,
                      scheme.primaryContainer.withValues(alpha: 0.8),
                      scheme.secondary.withValues(alpha: 0.5),
                    ],
            ),
          ),
          SafeArea(
          child: Column(children: [
            if (ready)
              Padding(
                padding: const EdgeInsets.fromLTRB(16, 8, 16, 0),
                child: Row(
                  children: List.generate(slides.length, (i) {
                    return Expanded(
                      child: GestureDetector(
                        behavior: HitTestBehavior.opaque,
                        onTap: () { if (_pages.hasClients && i != _slide) _pages.jumpToPage(i); },
                        child: AnimatedContainer(
                          duration: M3Motion.spatialFastDuration,
                          curve: M3Motion.spatialFast,
                          margin: const EdgeInsets.symmetric(horizontal: 2, vertical: 6),
                          height: 4,
                          decoration: BoxDecoration(
                            color: i <= _slide ? (onImg ? Colors.white : scheme.primary) : (onImg ? Colors.white.withValues(alpha: 0.3) : scheme.primary.withValues(alpha: 0.22)),
                            borderRadius: BorderRadius.circular(4),
                          ),
                        ),
                      ),
                    );
                  }),
                ),
              ),
            Padding(
              padding: const EdgeInsets.fromLTRB(8, 4, 8, 4),
              child: Row(children: [
                IconButton.filledTonal(
                  icon: const Icon(Icons.close_rounded),
                  onPressed: () => Navigator.of(context).pop(),
                ),
                const SizedBox(width: 8),
                Expanded(
                  child: Text(tx('yr_title'), style: AppText.title.copyWith(color: topFg)),
                ),
                // Suspense sounds on / off
                ValueListenableBuilder<bool>(
                  valueListenable: _YrSfx.i.on,
                  builder: (_, on, _) => IconButton(
                    tooltip: tx(on ? 'yr_sound_off' : 'yr_sound_on'),
                    onPressed: _toggleSound,
                    icon: Icon(on ? Icons.volume_up_rounded : Icons.volume_off_rounded, color: topFg),
                  ),
                ),
                const SizedBox(width: 4),
                M3Chip(
                  key: _yearKey,
                  selected: false,
                  avatar: const Icon(Icons.expand_more_rounded),
                  label: Text('$_year', style: const TextStyle(fontWeight: FontWeight.w800)),
                  onSelected: (_) => _pickYear(scheme),
                ),
                const SizedBox(width: 8),
              ]),
            ),
            Expanded(child: _content(scheme, slides)),
            if (ready)
              Padding(
                padding: const EdgeInsets.fromLTRB(20, 4, 20, 10),
                child: Row(children: [
                  _navBtn(scheme, Icons.chevron_left_rounded, _slide > 0, _prev),
                  Expanded(
                    child: Row(mainAxisAlignment: MainAxisAlignment.center, children: [
                      Text('${_slide + 1} / ${slides.length}',
                          style: TextStyle(color: softFg, fontSize: 13, fontWeight: FontWeight.w800)),
                      // Share this slide alone (the last slide has its own share button)
                      if (_slide < slides.length - 1) ...[
                        const SizedBox(width: 10),
                        ValueListenableBuilder<bool>(
                          valueListenable: _sharingN,
                          builder: (_, busy, _) => IconButton.filledTonal(
                            visualDensity: VisualDensity.compact,
                            tooltip: L.commonShare,
                            onPressed: busy ? null : _shareSlide,
                            icon: busy ? SizedBox(width: 18, height: 18, child: M3Spinner(color: scheme.primary)) : const Icon(Icons.ios_share_rounded, size: 20),
                          ),
                        ),
                        // Cover behind the slide: full screen / top band / none (also changes the share)
                        ...[
                          const SizedBox(width: 6),
                          IconButton.filledTonal(
                            visualDensity: VisualDensity.compact,
                            tooltip: tx('yr_bg_${bgMode.name}'),
                            onPressed: _cycleBg,
                            icon: Icon(switch (bgMode) {
                              _YrBg.full => Icons.fullscreen_rounded,
                              _YrBg.band => Icons.crop_landscape_rounded,
                              _YrBg.none => Icons.hide_image_outlined,
                            }, size: 20),
                          ),
                        ],
                      ],
                    ]),
                  ),
                  _navBtn(scheme, Icons.chevron_right_rounded, _slide < slides.length - 1, _next),
                ]),
              ),
          ]),
          ),
        ]),
        ),
      ),
        // Hidden (off-screen) 9:16 frame, only built while a single slide is being shared
        Positioned(
          left: -5000,
          top: 0,
          width: 360,
          height: 640,
          child: ValueListenableBuilder<int?>(
            valueListenable: _frameIdx,
            builder: (_, idx, _) => (idx == null || d == null)
                ? const SizedBox.shrink()
                : ValueListenableBuilder<Uint8List?>(
                    valueListenable: _photo,
                    builder: (_, photo, _) => ValueListenableBuilder<bool>(
                      valueListenable: _profileOn,
                      builder: (_, on, _) {
                        // The slide's own cover replaces the profile picture
                        final mode = _modeOf(idx);
                        final cover = (mode != _YrBg.none && idx < _bgList.length) ? _bgList[idx] : null;
                        final hero = cover != null && mode == _YrBg.full;
                        return RepaintBoundary(
                          key: _frameKey,
                          child: _YrShareCard(
                            scheme: scheme,
                            year: _year,
                            username: widget.username,
                            data: d,
                            hours: (d.total * _kYrAvgTrackMinutes / 60).round(),
                            fmt: _fmt,
                            photo: null,
                            photoDark: _photoDark,
                            cover: cover,
                            heroCover: hero,
                            slide: () {
                              final all = _buildSlides(scheme, frame: true);
                              return idx < all.length ? all[idx] : const SizedBox();
                            }(),
                          ),
                        );
                      },
                    ),
                  ),
          ),
        ),
      ]),
      ),
    );
  }

  Widget _content(ColorScheme scheme, List<Widget> slides) {
    if (_loading) {
      return Center(
        child: Column(mainAxisSize: MainAxisSize.min, children: [
          SizedBox(width: 160, child: M3WavyProgress(value: _progress.clamp(0.0, 1.0).toDouble())),
          const SizedBox(height: 16),
          Text(tx('yr_loading'), style: TextStyle(color: _yrSoft(scheme))),
        ]),
      );
    }
    if (_error || _data == null || _data!.total == 0) {
      return Center(
        child: Padding(
          padding: const EdgeInsets.all(32),
          child: Column(mainAxisSize: MainAxisSize.min, children: [
            Icon(_error ? Icons.cloud_off_rounded : Icons.music_off_rounded, size: 48, color: _yrSoft(scheme)),
            const SizedBox(height: 12),
            Text(
              _error ? tx('yr_error') : tx('yr_empty', {'year': '$_year'}),
              textAlign: TextAlign.center,
              style: TextStyle(color: _yrSoft(scheme), fontSize: 15),
            ),
            if (_error) ...[
              const SizedBox(height: 16),
              FilledButton.tonal(onPressed: _load, child: Text(tx('yr_retry'))),
            ],
          ]),
        ),
      );
    }
    return Stack(children: [
      PageView(
        controller: _pages,
        onPageChanged: (i) {
          setState(() => _slide = i);
          _curN.value = i;
          _playForSlide(i);
          if (i == slides.length - 1 && slides.length > 1) showM3Confetti(context);
        },
        children: [
          for (var i = 0; i < slides.length; i++)
            _YrPageFx(
              controller: _pages,
              index: i,
              child: Center(
                child: ConstrainedBox(constraints: const BoxConstraints(maxWidth: 560), child: slides[i]),
              ),
            ),
        ],
      ),
      // Tap zones (left third = back, right two thirds = next), like a story.
      // Not on the last slide nor on the slides with their own gestures
      // (card pack, guess): they would swallow those taps.
      if (_slide < _slideCount - 1 && !_isInter(_slide))
      Positioned.fill(
        child: Row(children: [
          Expanded(
            flex: 1,
            child: GestureDetector(behavior: HitTestBehavior.translucent, onTap: _prev),
          ),
          Expanded(
            flex: 2,
            child: GestureDetector(behavior: HitTestBehavior.translucent, onTap: _next),
          ),
        ]),
      ),
      if (!_sharing)
        Positioned(
          left: 16, right: 16, bottom: 14,
          child: ValueListenableBuilder<String>(
            valueListenable: _nowTitle,
            builder: (_, title, _) => AnimatedSwitcher(
              duration: const Duration(milliseconds: 320),
              switchInCurve: Curves.easeOutCubic,
              switchOutCurve: Curves.easeInCubic,
              transitionBuilder: (c, a) => FadeTransition(
                opacity: a,
                child: SlideTransition(position: Tween<Offset>(begin: const Offset(0, 0.5), end: Offset.zero).animate(a), child: c),
              ),
              child: title.isEmpty
                  ? const SizedBox.shrink(key: ValueKey('off'))
                  : ValueListenableBuilder<bool>(
                      key: ValueKey(_slide >= _slideCount - 1),
                      valueListenable: _playing,
                      builder: (_, on, _) => _slide >= _slideCount - 1
                          ? Align(
                              alignment: Alignment.centerRight,
                              child: Material(
                                color: scheme.primaryContainer.withValues(alpha: 0.92),
                                shape: const CircleBorder(),
                                child: IconButton(
                                  onPressed: _togglePlay,
                                  icon: Icon(on ? Icons.pause_rounded : Icons.play_arrow_rounded, color: scheme.primary),
                                ),
                              ),
                            )
                          : Material(
                              color: scheme.primaryContainer.withValues(alpha: 0.92),
                              borderRadius: BorderRadius.circular(28),
                              child: Row(children: [
                                IconButton(
                                  onPressed: _togglePlay,
                                  icon: Icon(on ? Icons.pause_rounded : Icons.play_arrow_rounded, color: scheme.primary),
                                ),
                                Expanded(
                                  child: Padding(
                                    padding: const EdgeInsets.symmetric(vertical: 6),
                                    child: Column(mainAxisSize: MainAxisSize.min, crossAxisAlignment: CrossAxisAlignment.start, children: [
                                      // Hidden while the slide asks "recognise this tune?"
                                      ValueListenableBuilder<Set<int>>(
                                        valueListenable: _opened,
                                        builder: (_, _, _) => Text(_veiled(_slide) ? tx('yr_myst_np') : title,
                                            maxLines: 1, overflow: TextOverflow.ellipsis,
                                            style: TextStyle(color: scheme.onPrimaryContainer, fontSize: 13, fontWeight: FontWeight.w700)),
                                      ),
                                      const SizedBox(height: 4),
                                      ValueListenableBuilder<double>(
                                        valueListenable: _prog,
                                        builder: (_, v, _) => M3WavyProgress(
                                          value: v, height: 10, stroke: 3,
                                          color: scheme.primary,
                                          trackColor: scheme.primary.withValues(alpha: 0.18),
                                        ),
                                      ),
                                    ]),
                                  ),
                                ),
                                const SizedBox(width: 16),
                              ]),
                            ),
                    ),
            ),
          ),
        ),
    ]);
  }

  // ── Slides ───────────────────────────────────────────────────────────────
  List<Widget> _buildSlides(ColorScheme base, {bool frame = false}) {
    final d = _data;
    if (d == null || d.total == 0) return const [];
    // Full-screen image behind the slides: their texts turn white
    final s = _bgMode == _YrBg.full ? _onImageScheme(base) : base;
    _hFg = _heroBg == _YrBg.full ? Colors.white : base.onSurface;
    final bgFallback = d.tracks.isNotEmpty
        ? _PvReq.of('tracks', d.tracks.first)
        : (d.artists.isNotEmpty ? _PvReq.of('artists', d.artists.first) : null);
    final bgs = <_PvReq?>[];
    final hours = (d.total * _kYrAvgTrackMinutes / 60).round();
    final out = <Widget>[];
    final pv = <_PvReq?>[];
    _PvReq? cur;
    final heroes = <bool>[];
    final veils = <int>[];
    final inters = <bool>[];
    void add(Widget w, {bool hero = false, int veil = 0, bool inter = false, _PvReq? bg}) {
      out.add(w);
      pv.add(cur);
      heroes.add(hero);
      veils.add(veil);
      inters.add(inter);
      bgs.add(bg ?? cur ?? bgFallback);
      cur = null;
    }
    final used = <String>{};
    String kk(_YrRanked r) => '${r.artist}|${r.name}'.toLowerCase();
    final reserved = <String>{
      if (d.tracks.isNotEmpty) kk(d.tracks.first),
      if (d.streakTrack != null) kk(d.streakTrack!),
      if (d.dayRecord != null) kk(d.dayRecord!),
    };
    _PvReq? uniqT(_YrRanked? r) {
      if (r != null && !used.contains(kk(r)) && !reserved.contains(kk(r))) { used.add(kk(r)); return _PvReq.of('tracks', r); }
      for (final c in d.tracksAll) {
        if (!used.contains(kk(c)) && !reserved.contains(kk(c))) { used.add(kk(c)); return _PvReq.of('tracks', c); }
      }
      return r == null ? null : _PvReq.of('tracks', r);
    }
    final mq = MediaQuery.of(context);
    final cardW = (frame ? 316.0 : math.min(mq.size.width - 56, 320.0)).clamp(180.0, 320.0).toDouble();

    // 1. Opening: the year in dancing shapes, a teasing headline
    if (d.tracksAll.length > 5) cur = uniqT(d.tracksAll[2 + math.Random(_year + 1).nextInt(math.min(20, d.tracksAll.length - 2))]);
    final introSong = cur;
    add(_YrSlide(
      scheme: s,
      children: [
        _YrYearTiles(year: '$_year', s: s, pulse: _pulse),
        const SizedBox(height: 34),
        _YrBlurTitle(tx('yr_open_h', {'year': '$_year'}), delayMs: 1000,
            style: TextStyle(color: s.onPrimaryContainer, fontSize: 30, fontWeight: FontWeight.w900, height: 1.1)),
        const SizedBox(height: 16),
        _YrReveal(
          delayMs: 2600,
          child: Text(tx('yr_open_s'),
              textAlign: TextAlign.center, style: TextStyle(color: _yrSoft(s), fontSize: 18, fontWeight: FontWeight.w600)),
        ),
      ],
    ));

    // 2. Teaser, then the total lands after a drum roll (same song keeps playing)
    void teaser(String title, String sub, IconData icon, PulseShapeSpec spec, {String? sfx, int ms = 4200}) {
      final idx = out.length;
      add(_YrTeaser(
        index: idx,
        current: _curN,
        s: s,
        pulse: _pulse,
        title: title,
        sub: sub,
        icon: icon,
        spec: spec,
        sfx: frame ? null : sfx,
        ms: ms,
        onDone: () => _autoNext(idx),
      ));
    }
    cur = introSong;
    teaser(tx('yr_total_t'), tx('yr_total_s'), Icons.calculate_rounded, kPulseShapes[0], sfx: 'riser');
    {
      final idx = out.length;
      final tier = d.total < 2000 ? 1 : d.total < 10000 ? 2 : d.total < 30000 ? 3 : 4;
      Widget blob(Widget child, double t) => PulseBlob(
            pulse: _pulse,
            size: 250,
            color: s.primaryContainer,
            spec: const PulseShapeSpec(PulseShapeKind.cookie, lobes: 12, amplitude: 0.08),
            still: _yrInstant,
            child: Padding(padding: const EdgeInsets.all(36), child: FittedBox(fit: BoxFit.scaleDown, child: child)),
          );
      cur = introSong;
      add(_YrSlide(scheme: s, children: [
        _label(s, tx('yr_total_h', {'year': '$_year'})),
        const SizedBox(height: 18),
        _YrDrumReveal(
          index: idx,
          current: _curN,
          waitMs: 2100,
          before: (t) => Column(mainAxisSize: MainAxisSize.min, children: [
            SizedBox(height: 46, child: Center(child: Text('…', style: TextStyle(color: _yrSoft(s), fontSize: 34, fontWeight: FontWeight.w900)))),
            const SizedBox(height: 10),
            Transform.rotate(
              angle: math.sin(t * 70) * 0.035 * t,
              child: Transform.scale(
                scale: 0.92 + 0.1 * t,
                child: blob(
                    Text(_yrScramble(d.total, t, _fmt),
                        style: TextStyle(color: s.primary.withValues(alpha: 0.45 + 0.5 * t), fontSize: 64, fontWeight: FontWeight.w900, height: 1)),
                    t),
              ),
            ),
          ]),
          after: () => Column(mainAxisSize: MainAxisSize.min, children: [
            SizedBox(
              height: 46,
              child: Center(
                child: _YrBlurTitle(tx('yr_tier_$tier'),
                    style: TextStyle(color: s.primary, fontSize: 34, fontWeight: FontWeight.w900, height: 1)),
              ),
            ),
            const SizedBox(height: 10),
            blob(
                Column(mainAxisSize: MainAxisSize.min, children: [
                  _YrCountUp(value: d.total, fmt: _fmt, durationMs: 650,
                      style: TextStyle(color: s.primary, fontSize: 64, fontWeight: FontWeight.w900, height: 1)),
                  const SizedBox(height: 4),
                  Text(tx('yr_scrobbles'), style: TextStyle(color: _yrSoft(s), fontSize: 16, fontWeight: FontWeight.w800)),
                ]),
                1),
            const SizedBox(height: 14),
            _YrReveal(delayMs: 700, child: _hoursLine(s, hours)),
          ]),
        ),
      ]));
    }

    // 3. The very first song of the year, with its date and time
    if (d.firstTrack != null && d.firstTs > 0) {
      final f = d.firstTrack!;
      final t = DateTime.fromMillisecondsSinceEpoch(d.firstTs * 1000);
      final key = '${t.year}-${t.month.toString().padLeft(2, '0')}-${t.day.toString().padLeft(2, '0')}';
      final hm = '${t.hour.toString().padLeft(2, '0')}:${t.minute.toString().padLeft(2, '0')}';
      cur = _PvReq.of('tracks', f);
      used.add(kk(f));
      add(_YrHeroSlide(
        type: 'tracks',
        name: f.name,
        artist: f.artist,
        center: [
          _heroLabel(tx('yr_first_h', {'year': '$_year'})),
          const SizedBox(height: 16),
          _heroName(f.name),
          _heroArtist(f.artist),
          const SizedBox(height: 20),
          _YrReveal(
            delayMs: 1100,
            child: Container(
              padding: const EdgeInsets.fromLTRB(8, 8, 18, 8),
              decoration: BoxDecoration(
                color: (_hFg == Colors.white ? Colors.white : s.primary).withValues(alpha: 0.16),
                borderRadius: BorderRadius.circular(24),
              ),
              child: Row(mainAxisSize: MainAxisSize.min, children: [
                Container(
                  width: 32,
                  height: 32,
                  decoration: ShapeDecoration(
                    color: (_hFg == Colors.white ? Colors.white : s.primary).withValues(alpha: 0.22),
                    shape: const M3CookieBorder(lobes: 8, amplitude: 0.1),
                  ),
                  child: Icon(Icons.event_rounded, size: 18, color: _hFg),
                ),
                const SizedBox(width: 10),
                Flexible(
                  child: Text(tx('yr_first_s', {'d': _dayLabel(key), 't': hm}),
                      style: TextStyle(color: _hFg, fontSize: 15, fontWeight: FontWeight.w800, shadows: _hSh)),
                ),
              ]),
            ),
          ),
        ],
      ), hero: true);
    }

    // 4. How many different artists? (nobody knows this one by heart)
    if (d.artists.isNotEmpty && d.uniqueArtists > 1) {
      final (opts, ok) = _yrNumberOptions(d.uniqueArtists, _year + 11);
      cur = uniqT(d.tracksAll.length > 3 ? d.tracksAll[1 + math.Random(_year + 5).nextInt(math.min(15, d.tracksAll.length - 1))] : null);
      add(_YrSlide(scheme: s, children: [
        _YrQuiz(
          s: s,
          seed: _year + 11,
          question: tx('yr_q_artists', {'year': '$_year'}),
          options: [for (final o in opts) d.uniqueArtists >= 100 ? '≈ ${_fmt(o)}' : '$o'],
          correct: ok,
          result: () => Column(mainAxisSize: MainAxisSize.min, children: [
            _YrReveal(
              pop: true,
              child: PulseBlob(
                pulse: _pulse,
                size: 210,
                color: s.primaryContainer,
                spec: kPulseShapes[2],
                still: _yrInstant,
                child: Padding(
                  padding: const EdgeInsets.all(34),
                  child: FittedBox(
                    fit: BoxFit.scaleDown,
                    child: Column(mainAxisSize: MainAxisSize.min, children: [
                      _YrCountUp(value: d.uniqueArtists, fmt: _fmt, delayMs: 200, durationMs: 1300,
                          style: TextStyle(color: s.primary, fontSize: 58, fontWeight: FontWeight.w900, height: 1)),
                      const SizedBox(height: 4),
                      Text(tx('yr_q_artists_r'), style: TextStyle(color: _yrSoft(s), fontSize: 15, fontWeight: FontWeight.w800)),
                    ]),
                  ),
                ),
              ),
            ),
            const SizedBox(height: 18),
            _YrReveal(
              delayMs: 1500,
              child: Text(tx('yr_pack_intro'),
                  textAlign: TextAlign.center,
                  style: TextStyle(color: s.onPrimaryContainer, fontSize: 18, fontWeight: FontWeight.w800, height: 1.25)),
            ),
            const SizedBox(height: 16),
            // The pack peeking: swipe on to open it
            _YrReveal(
              delayMs: 2100,
              child: Transform.rotate(
                angle: -0.07,
                child: Container(
                  width: 92,
                  height: 64,
                  alignment: Alignment.center,
                  decoration: BoxDecoration(
                    borderRadius: const BorderRadius.vertical(top: Radius.circular(14)),
                    gradient: LinearGradient(colors: [s.primaryContainer, s.tertiaryContainer, s.secondaryContainer]),
                    boxShadow: const [BoxShadow(color: Color(0x33000000), blurRadius: 12, offset: Offset(0, 4))],
                  ),
                  child: AppLogo(size: 34, color: s.onPrimaryContainer),
                ),
              ),
            ),
          ]),
        ),
      ]), inter: true);
    }

    // 5. Top artists: the pack of cards. Silent and without the picture
    // until #1 is flipped; then tap a small card to swap it in.
    if (d.artists.isNotEmpty) {
      final idx = out.length;
      final top = d.artists.first;
      final pick = _packPick ?? top;
      final open = _opened.value.contains(idx);
      cur = open ? _PvReq.of('artists', pick) : null;
      add(
        _YrPack(
          year: _year,
          items: d.artists,
          scheme: base,
          pulse: _pulse,
          opened: open,
          heroFg: _hFg,
          heroShadow: _hSh,
          fmt: _fmt,
          day: _dayLabel,
          total: d.total,
          info: d.artistInfo,
          shapeOf: (i) => _listShape('artists', i),
          onReveal: () => _revealPack(idx, top),
          onPick: (r) {
            setState(() => _packPick = r);
            if (_curN.value == idx) _playReq(_PvReq.of('artists', r));
          },
        ),
        hero: true,
        veil: 2,
        inter: true,
        bg: _PvReq.of('artists', pick),
      );
    }
    void mystery(List<_YrRanked> items, String type, String label, String hint) {
      if (items.isEmpty) return;
      final idx = out.length;
      cur = _PvReq.of(type, items.first);
      add(
        _YrMystery(
          index: idx,
          opened: _opened,
          current: _curN,
          onOpen: () => _open(idx),
          label: label,
          hint: hint,
          sub: tx('yr_plays', {'n': _fmt(items.first.count)}),
          fg: _hFg,
          shadows: _hSh,
          pulse: _pulse,
          builder: () => _topSlide(s, items, type, label),
        ),
        hero: true,
        veil: 1,
      );
    }
    mystery(d.tracks, 'tracks', tx('yr_top_track'), tx('yr_myst_track'));
    mystery(d.albums, 'albums', tx('yr_top_album'), tx('yr_myst_album'));

    // 6. Month by month: first guess the busiest one
    final maxM = d.monthly.fold<int>(0, (m, v) => v > m ? v : m);
    final bestMonth = d.monthly.indexOf(maxM);
    final monthSong = d.monthTrack != null ? _PvReq.of('tracks', d.monthTrack!) : uniqT(d.busiestTrack);
    final mf = _monthsFull;
    if (maxM > 0 && mf.length == 12) {
      final rnd = math.Random(_year + 3);
      final byCount = [for (var i = 0; i < 12; i++) i]..sort((x, y) => d.monthly[y].compareTo(d.monthly[x]));
      final pool = [for (final i in byCount) if (i != bestMonth) i];
      final picks = <int>{bestMonth, pool.first};
      final rest = pool.skip(1).toList()..shuffle(rnd);
      picks.addAll(rest.take(2));
      final opts = picks.toList()..shuffle(rnd);
      String cap(String x) => x.isEmpty ? x : x[0].toUpperCase() + x.substring(1);
      cur = monthSong;
      add(_YrSlide(scheme: s, children: [
        _YrQuiz(
          s: s,
          seed: _year + 3,
          question: tx('yr_q_month'),
          options: [for (final o in opts) cap(mf[o])],
          correct: opts.indexOf(bestMonth),
          result: () => Column(mainAxisSize: MainAxisSize.min, children: [
            _YrReveal(
              pop: true,
              child: PulseBlob(
                pulse: _pulse,
                size: 220,
                color: s.primaryContainer,
                spec: kPulseShapes[5],
                still: _yrInstant,
                child: Padding(
                  padding: const EdgeInsets.all(36),
                  child: FittedBox(
                    fit: BoxFit.scaleDown,
                    child: Column(mainAxisSize: MainAxisSize.min, children: [
                      Text(cap(mf[bestMonth]), style: TextStyle(color: s.primary, fontSize: 44, fontWeight: FontWeight.w900, height: 1)),
                      const SizedBox(height: 6),
                      _YrCountUp(value: maxM, fmt: (n) => tx('yr_plays', {'n': _fmt(n)}), delayMs: 300, durationMs: 1100,
                          style: TextStyle(color: _yrSoft(s), fontSize: 18, fontWeight: FontWeight.w800)),
                    ]),
                  ),
                ),
              ),
            ),
            const SizedBox(height: 16),
            _YrReveal(
              delayMs: 1200,
              child: Text(tx('yr_q_month_r'),
                  textAlign: TextAlign.center,
                  style: TextStyle(color: s.onPrimaryContainer, fontSize: 17, fontWeight: FontWeight.w800)),
            ),
          ]),
        ),
      ]), inter: true);
    }
    cur = monthSong;
    add(_YrSlide(
      scheme: s,
      children: [
        _label(s, tx('yr_months_h')),
        const SizedBox(height: 22),
        SizedBox(
          height: 170,
          child: Row(
            crossAxisAlignment: CrossAxisAlignment.end,
            children: List.generate(12, (i) {
              final f = maxM == 0 ? 0.0 : d.monthly[i] / maxM;
              return Expanded(
                child: Padding(
                  padding: const EdgeInsets.symmetric(horizontal: 2),
                  child: Column(mainAxisAlignment: MainAxisAlignment.end, children: [
                    Expanded(
                      child: Align(
                        alignment: Alignment.bottomCenter,
                        child: TweenAnimationBuilder<double>(
                          tween: Tween(begin: 0, end: f),
                          duration: _yrInstant ? Duration.zero : Duration(milliseconds: 500 + i * 80),
                          curve: Curves.easeOutCubic,
                          builder: (_, v, _) => FractionallySizedBox(
                            heightFactor: v.clamp(0.02, 1.0),
                            child: Container(
                              decoration: BoxDecoration(
                                color: i == bestMonth ? s.primary : s.primary.withValues(alpha: 0.35),
                                borderRadius: BorderRadius.circular(6),
                              ),
                            ),
                          ),
                        ),
                      ),
                    ),
                    const SizedBox(height: 4),
                    Text(i < _months.length ? _months[i].characters.first : '',
                        style: TextStyle(color: _yrSoft(s), fontSize: 10, fontWeight: FontWeight.w700)),
                  ]),
                ),
              );
            }),
          ),
        ),
        const SizedBox(height: 22),
        Text(tx('yr_best_month', {'m': bestMonth < _monthsFull.length ? _monthsFull[bestMonth] : '', 'n': _fmt(maxM)}),
            textAlign: TextAlign.center, style: TextStyle(color: s.onPrimaryContainer, fontSize: 16, fontWeight: FontWeight.w800)),
        if (d.busiestDay != null) ...[
          const SizedBox(height: 8),
          Text(tx('yr_best_day', {'d': _dayLabel(d.busiestDay!), 'n': _fmt(d.busiestDayCount)}),
              textAlign: TextAlign.center, style: TextStyle(color: _yrSoft(s), fontSize: 14)),
        ],
        if (d.monthTrack != null)
          _ctxTrack(s, tx('yr_ctx_month', {'m': bestMonth < _monthsFull.length ? _monthsFull[bestMonth] : ''}), d.monthTrack!),
      ],
    ));

    // 6. When you listen
    cur = d.peakTrack != null ? _PvReq.of('tracks', d.peakTrack!) : uniqT(d.peakTrack);
    final buckets = <String, int>{
      'night': [for (var h = 0; h < 24; h++) if (h < 5 || h >= 22) d.hourly[h]].fold(0, (a, b) => a + b),
      'morning': [for (var h = 5; h < 12; h++) d.hourly[h]].fold(0, (a, b) => a + b),
      'day': [for (var h = 12; h < 18; h++) d.hourly[h]].fold(0, (a, b) => a + b),
      'evening': [for (var h = 18; h < 22; h++) d.hourly[h]].fold(0, (a, b) => a + b),
    };
    final persona = buckets.entries.reduce((a, b) => b.value > a.value ? b : a).key;
    final maxH = d.hourly.fold<int>(0, (m, v) => v > m ? v : m);
    final peakHour = d.hourly.indexOf(maxH);
    final maxW = d.weekday.fold<int>(0, (m, v) => v > m ? v : m);
    final favDay = d.weekday.indexOf(maxW);
    final wd = _weekdaysFull;
    add(_YrSlide(
      scheme: s,
      children: [
        _label(s, tx('yr_when_h')),
        const SizedBox(height: 14),
        _YrBlurTitle(tx('yr_p_$persona'), delayMs: 150,
            style: TextStyle(color: s.primary, fontSize: 28, fontWeight: FontWeight.w900)),
        const SizedBox(height: 22),
        SizedBox(
          height: 110,
          child: Row(
            crossAxisAlignment: CrossAxisAlignment.end,
            children: List.generate(24, (h) {
              final f = maxH == 0 ? 0.0 : d.hourly[h] / maxH;
              return Expanded(
                child: Padding(
                  padding: const EdgeInsets.symmetric(horizontal: 1),
                  child: TweenAnimationBuilder<double>(
                    tween: Tween(begin: 0, end: f),
                    duration: _yrInstant ? Duration.zero : Duration(milliseconds: 600 + h * 40),
                    curve: M3Motion.emphasizedDecelerate,
                    builder: (_, v, _) => FractionallySizedBox(
                      heightFactor: v.clamp(0.03, 1.0),
                      alignment: Alignment.bottomCenter,
                      child: Container(
                        decoration: BoxDecoration(
                          color: h == peakHour ? s.primary : s.primary.withValues(alpha: 0.35),
                          borderRadius: BorderRadius.circular(3),
                        ),
                      ),
                    ),
                  ),
                ),
              );
            }),
          ),
        ),
        Padding(
          padding: const EdgeInsets.only(top: 4),
          child: Row(mainAxisAlignment: MainAxisAlignment.spaceBetween, children: [
            for (final t in const ['0h', '6h', '12h', '18h', '23h'])
              Text(t, style: TextStyle(color: _yrSoft(s), fontSize: 10)),
          ]),
        ),
        const SizedBox(height: 22),
        Text(tx('yr_peak', {'h': '$peakHour', 'd': favDay < wd.length ? wd[favDay] : ''}),
            textAlign: TextAlign.center, style: TextStyle(color: s.onPrimaryContainer, fontSize: 16, fontWeight: FontWeight.w800)),
        if (d.peakTrack != null) _ctxTrack(s, tx('yr_ctx_peak'), d.peakTrack!),
      ],
    ));

    // 7. Consistency
    cur = uniqT(d.tracksAll.length > 8 ? d.tracksAll[4 + math.Random(_year + 7).nextInt(math.min(25, d.tracksAll.length - 4))] : null);
    add(_YrSlide(
      scheme: s,
      children: [
        _label(s, tx('yr_streak_h')),
        const SizedBox(height: 22),
        _bigNumber(s, d.longestStreak, kPulseShapes[0]),
        const SizedBox(height: 6),
        Text(tx('yr_streak', {'n': '${d.longestStreak}'}),
            textAlign: TextAlign.center, style: TextStyle(color: s.onPrimaryContainer, fontSize: 16, fontWeight: FontWeight.w800)),
        const SizedBox(height: 18),
        Text(tx('yr_active', {'n': '${d.activeDays}', 't': '${d.daysInRange}'}),
            textAlign: TextAlign.center, style: TextStyle(color: _yrSoft(s), fontSize: 14)),
      ],
    ));

    // 7a. Streak song + biggest single-day song
    if (d.streakTrack != null && d.longestStreak > 1) {
      cur = _PvReq.of('tracks', d.streakTrack!);
      add(_trackSlide(s, tx('yr_flame_h'), d.streakTrack!, 6, d.streakTrack!.count, tx('yr_flame_s', {'n': '${d.longestStreak}'})), hero: true);
    }
    if (d.dayRecord != null && d.dayRecord!.count >= 2) {
      cur = _PvReq.of('tracks', d.dayRecord!);
      add(_trackSlide(s, tx('yr_day_h'), d.dayRecord!, 7, d.dayRecord!.count, tx('yr_day_s', {'d': d.dayRecordDate})), hero: true);
    }

    // 7b. Where the plays go (Charts tab donut)
    if (d.artistsWide.length > 1) {
      cur = d.artistTrack != null
          ? _PvReq.of('tracks', d.artistTrack!)
          : _PvReq.of('artists', d.artistsWide.firstWhere((a) => d.artists.isEmpty || a.name != d.artists.first.name, orElse: () => d.artistsWide.first));
      add(_YrSlide(
        scheme: s,
        children: [
          _label(s, tx('yr_share_h')),
          const SizedBox(height: 16),
          _ShareDonut(
            textColor: s.onPrimaryContainer,
            items: d.artistsWide,
            getLabel: (e) => (e as _YrRanked).name,
            getPlays: (e) => (e as _YrRanked).count,
          ),
          if (d.artistTrack != null && d.artists.isNotEmpty)
            _ctxTrack(s, tx('yr_ctx_artist', {'a': d.artists.first.name}), d.artistTrack!),
        ],
      ));
    }

    // 7c. Music status: a teaser, a drum roll, then the verdict
    if (d.artists.isNotEmpty) {
      final a1 = d.artists.first;
      final a2 = d.artists.length > 1 ? d.artists[1] : null;
      int pct(Iterable<_YrRanked> l) => d.total <= 0 ? 0 : (l.fold<int>(0, (x, r) => x + r.count) * 100 / d.total).round();
      final top10 = pct(d.artistsWide.take(10));
      final String kind;
      if (a2 != null && a1.count >= 10 && a2.count >= a1.count * 0.88) {
        kind = 'tri';
      } else if (a1.count / math.max(1, d.total) >= 0.12) {
        kind = 'soul';
      } else if (top10 < 25) {
        kind = 'exp';
      } else {
        kind = 'loyal';
      }
      final desc = switch (kind) {
        'tri' => tx('yr_st_tri_s', {'a': a1.name, 'b': a2!.name, 'n': _fmt(a1.count - a2.count)}),
        'soul' => tx('yr_st_soul_s', {'a': a1.name, 'p': '${pct([a1])}'}),
        'exp' => tx('yr_st_exp_s', {'p': '$top10'}),
        _ => tx('yr_st_loyal_s', {'p': '${pct(d.artists.take(5))}'}),
      };
      final song = _PvReq.of('artists', kind == 'tri' && a2 != null ? a2 : a1);
      cur = song;
      teaser(tx('yr_st_t'), tx('yr_st_s'), Icons.auto_awesome_rounded, kPulseShapes[6], sfx: 'riser');
      final idx = out.length;
      Widget heart(double sz) => Container(
            width: sz,
            height: sz,
            decoration: ShapeDecoration(color: s.primary, shape: const M3CookieBorder(lobes: 8, amplitude: 0.12)),
            child: Icon(Icons.favorite_rounded, color: s.onPrimary, size: sz * 0.5),
          );
      Widget art() => switch (kind) {
            'tri' => SizedBox(
                width: 250,
                height: 150,
                child: Stack(alignment: Alignment.center, children: [
                  Positioned(left: 0, child: Transform.rotate(angle: -0.08, child: _YrImg(name: a1.name, artist: '', type: 'artists', size: 140, shapeIndex: 2))),
                  Positioned(right: 0, child: Transform.rotate(angle: 0.08, child: _YrImg(name: a2!.name, artist: '', type: 'artists', size: 140, shapeIndex: 5))),
                  _YrReveal(delayMs: 500, pop: true, child: heart(56)),
                ]),
              ),
            'soul' => SizedBox(
                width: 190,
                height: 170,
                child: Stack(alignment: Alignment.center, children: [
                  _YrImg(name: a1.name, artist: '', type: 'artists', size: 160, shapeIndex: 2),
                  Positioned(right: 0, bottom: 0, child: _YrReveal(delayMs: 500, pop: true, child: heart(58))),
                ]),
              ),
            _ => PulseBlob(
                pulse: _pulse,
                size: 170,
                color: s.primaryContainer,
                spec: kind == 'exp' ? kPulseShapes[2] : kPulseShapes[0],
                still: _yrInstant,
                child: Icon(kind == 'exp' ? Icons.explore_rounded : Icons.all_inclusive_rounded, size: 76, color: s.onPrimaryContainer),
              ),
          };
      cur = song;
      add(_YrSlide(scheme: s, children: [
        _label(s, tx('yr_st_h')),
        const SizedBox(height: 22),
        _YrDrumReveal(
          index: idx,
          current: _curN,
          confetti: true,
          waitMs: 2300,
          before: (t) => Transform.rotate(
            angle: math.sin(t * 60) * 0.05 * t,
            child: Transform.scale(
              scale: 0.9 + 0.15 * t,
              child: PulseBlob(
                pulse: _pulse,
                size: 170,
                color: s.primaryContainer,
                spec: const PulseShapeSpec(PulseShapeKind.cookie, lobes: 12, amplitude: 0.1),
                still: _yrInstant,
                child: Text('?', style: TextStyle(color: s.primary, fontSize: 88, fontWeight: FontWeight.w900, height: 1)),
              ),
            ),
          ),
          after: () => Column(mainAxisSize: MainAxisSize.min, children: [
            art(),
            const SizedBox(height: 26),
            _YrBlurTitle(tx('yr_st_$kind'),
                style: TextStyle(color: s.primary, fontSize: 34, fontWeight: FontWeight.w900, height: 1.1)),
            const SizedBox(height: 12),
            _YrReveal(
              delayMs: 900,
              child: Text.rich(
                _yrRich(desc, TextStyle(color: s.onPrimaryContainer, fontSize: 17, fontWeight: FontWeight.w600, height: 1.35),
                    TextStyle(color: s.primary, fontWeight: FontWeight.w900)),
                textAlign: TextAlign.center,
              ),
            ),
          ]),
        ),
      ]));
    }

    // 8. Discoveries
    cur = d.discTrack != null ? _PvReq.of('tracks', d.discTrack!) : uniqT(d.randomTrack);
    add(_YrSlide(
      scheme: s,
      children: [
        _label(s, tx('yr_disc_h')),
        const SizedBox(height: 22),
        if (d.newArtists != null) ...[
          _bigNumber(s, d.newArtists!, kPulseShapes[6]),
          const SizedBox(height: 6),
          Text(tx('yr_new'), textAlign: TextAlign.center, style: TextStyle(color: s.onPrimaryContainer, fontSize: 16, fontWeight: FontWeight.w800)),
          const SizedBox(height: 18),
        ],
        Text(tx('yr_unique', {'a': _fmt(d.uniqueArtists), 't': _fmt(d.uniqueTracks)}),
            textAlign: TextAlign.center,
            style: TextStyle(
                color: d.newArtists != null ? _yrSoft(s) : s.onPrimaryContainer,
                fontSize: d.newArtists != null ? 14 : 20,
                fontWeight: d.newArtists != null ? FontWeight.w600 : FontWeight.w800)),
        if (d.discTrack != null) _ctxTrack(s, tx('yr_ctx_disc'), d.discTrack!),
      ],
    ));

    // 9. Friends: yearly leaderboard
    final fr = _friendsData;
    String? rankLine;
    if (fr != null && fr.board.isNotEmpty) {
      final rows = [...fr.board, _YrFriend('', d.total, fr.myImage)]..sort((a, b) => b.total.compareTo(a.total));
      final myRank = rows.indexWhere((r) => r.name.isEmpty) + 1;
      rankLine = tx('yr_rank', {'r': '$myRank', 'n': '${rows.length}'});
      final shown = rows.take(6).toList();
      if (!shown.any((r) => r.name.isEmpty)) shown[shown.length - 1] = rows[myRank - 1];
      final maxT = rows.first.total;
      if (d.tracksAll.isNotEmpty) cur = uniqT(d.tracksAll[(myRank - 1).clamp(0, d.tracksAll.length - 1)]);
      add(_YrSlide(
        scheme: s,
        children: [
          _label(s, tx('yr_friends_h')),
          const SizedBox(height: 10),
          _YrBlurTitle(rankLine, delayMs: 1500 + shown.length * 180,
              style: TextStyle(color: s.primary, fontSize: 28, fontWeight: FontWeight.w900)),
          const SizedBox(height: 20),
          for (var i = 0; i < shown.length; i++)
            _YrReveal(
              delayMs: 700 + i * 180,
              child: _friendBar(s, shown[i], maxT, 900 + i * 180, rows.indexOf(shown[i]) + 1),
            ),
        ],
      ));
    }

    // 10. Friends: what links you to your music twin
    if (fr != null && fr.twin != null) {
      final twinSong = uniqT(_twinTrack);
      cur = twinSong;
      teaser(tx('yr_twinq_t'), tx('yr_twinq_s'), Icons.people_alt_rounded, kPulseShapes[5], sfx: 'whoosh', ms: 3600);
      cur = twinSong;
      add(_YrSlide(
        scheme: s,
        children: [
          _YrBlurTitle(tx('yr_link_h'), delayMs: 100,
              style: TextStyle(color: s.primary, fontSize: 30, fontWeight: FontWeight.w900)),
          const SizedBox(height: 4),
          _YrReveal(
            delayMs: 300,
            child: Text(fr.twin!,
                textAlign: TextAlign.center, style: TextStyle(color: _yrSoft(s), fontSize: 14, fontWeight: FontWeight.w700)),
          ),
          const SizedBox(height: 18),
          _YrLink(
            s: s,
            pulse: _pulse,
            meUrl: fr.myImage,
            meLabel: tx('yr_you'),
            twinUrl: fr.images[fr.twin!] ?? '',
            twin: fr.twin!,
            shared: fr.shared,
            sharedCount: fr.sharedCount,
          ),
        ],
      ));
    }

    // 11. Summary + share
    if (d.tracks.isNotEmpty) cur = _PvReq.of('tracks', d.tracks.first);
    add(_YrSlide(
      scheme: base,
      children: [
        SizedBox(
          width: cardW,
          child: FittedBox(
            fit: BoxFit.fitWidth,
            child: ValueListenableBuilder<Uint8List?>(
              valueListenable: _photo,
              builder: (_, photo, _) => ValueListenableBuilder<String>(
                valueListenable: _sumBg,
                builder: (_, bg, _) => RepaintBoundary(
                  key: _shareKey,
                  child: _YrShareCard(
                    scheme: base,
                    year: _year,
                    username: widget.username,
                    data: d,
                    hours: hours,
                    fmt: _fmt,
                    rankLine: rankLine,
                    photo: bg == 'profile' ? photo : null,
                    photoDark: _photoDark,
                    cover: bg == 'cover' && d.artists.isNotEmpty ? _PvReq.of('artists', d.artists.first) : null,
                  ),
                ),
              ),
            ),
          ),
        ),
        // Picture of the card: top 1 cover, profile picture, or nothing
        ValueListenableBuilder<Uint8List?>(
          valueListenable: _photo,
          builder: (_, photo, _) => ValueListenableBuilder<String>(
            valueListenable: _sumBg,
            builder: (_, bg, _) => Padding(
              padding: const EdgeInsets.fromLTRB(16, 12, 16, 12),
              child: M3SegmentedButton<String>(
                segments: [
                  ButtonSegment(value: 'cover', label: Text(tx('yr_sum_cover'), maxLines: 1, overflow: TextOverflow.ellipsis)),
                  if (photo != null) ButtonSegment(value: 'profile', label: Text(tx('yr_sum_profile'), maxLines: 1, overflow: TextOverflow.ellipsis)),
                  ButtonSegment(value: 'none', label: Text(tx('yr_sum_none'), maxLines: 1, overflow: TextOverflow.ellipsis)),
                ],
                selected: {bg == 'profile' && photo == null ? 'cover' : bg},
                onSelectionChanged: (v) async {
                  _sumBg.value = v.first;
                  final p = await SharedPreferences.getInstance();
                  await p.setString('ls_year_sum_bg', v.first);
                },
              ),
            ),
          ),
        ),
        Row(mainAxisAlignment: MainAxisAlignment.center, children: [
          ValueListenableBuilder<bool>(
            valueListenable: _sharingN,
            builder: (_, busy, _) => FilledButton.icon(
              onPressed: busy ? null : _share,
              icon: busy
                  ? SizedBox(width: 18, height: 18, child: M3Spinner(color: base.onPrimary))
                  : const Icon(Icons.ios_share_rounded),
              label: Text(L.commonShare),
            ),
          ),
          const SizedBox(width: 10),
          IconButton.filledTonal(onPressed: _openStyle, tooltip: tx('yr_style'), icon: const Icon(Icons.palette_rounded)),
        ]),
      ],
    ));
    if (!frame) { _pvList = pv; _heroList = heroes; _bgList = bgs; _veilList = veils; _interList = inters; }
    return out;
  }

  // Big #1 (artwork, name, plays counting up) followed by ranks 2..5.
  // Shapes for ranks 2+: never the hero's shape (nor its look-alike)
  int _listShape(String type, int i) {
    final hero = _heroShape(type);
    final pool = [for (var k = 0; k < 8; k++) if (k != hero && !((hero == 0 || hero == 4) && (k == 0 || k == 4))) k];
    return pool[(i - 1 + (type == 'artists' ? 0 : type == 'tracks' ? 2 : 4)) % pool.length];
  }

  // #1 never uses the circle: clover / burst / cookie
  int _heroShape(String type) => type == 'artists' ? 2 : (type == 'tracks' ? 4 : 0);

  // ── Hero slides: the cover fills the slide, the name is big in the middle ──
  // Texts are always white: they sit on the dark veil over the cover.

  double _heroFont(String name) {
    final n = name.length;
    return n <= 12 ? 54 : n <= 22 ? 44 : n <= 36 ? 36 : 28;
  }

  Widget _heroLabel(String t) => Text(t.toUpperCase(),
      textAlign: TextAlign.center,
      style: TextStyle(color: _hFg.withValues(alpha: 0.88), fontSize: 14, fontWeight: FontWeight.w800, letterSpacing: 2.2, shadows: _hSh));

  Widget _heroName(String t) => _YrReveal(
        delayMs: 350,
        child: Text(t,
            textAlign: TextAlign.center,
            maxLines: 4,
            overflow: TextOverflow.ellipsis,
            style: TextStyle(color: _hFg, fontSize: _heroFont(t), fontWeight: FontWeight.w900, height: 1.05, shadows: _hSh)),
      );

  Widget _heroArtist(String t) => t.isEmpty
      ? const SizedBox.shrink()
      : Padding(
          padding: const EdgeInsets.only(top: 8),
          child: _YrReveal(
            delayMs: 650,
            child: Text(t,
                textAlign: TextAlign.center,
                maxLines: 2,
                overflow: TextOverflow.ellipsis,
                style: TextStyle(color: _hFg.withValues(alpha: 0.92), fontSize: 20, fontWeight: FontWeight.w700, shadows: _hSh)),
          ),
        );

  Widget _trackSlide(ColorScheme s, String label, _YrRanked r, int shape, int bigN, String sub) => _YrHeroSlide(
        type: 'tracks',
        name: r.name,
        artist: r.artist,
        center: [
          _heroLabel(label),
          const SizedBox(height: 16),
          _heroName(r.name),
          _heroArtist(r.artist),
          const SizedBox(height: 18),
          Row(mainAxisAlignment: MainAxisAlignment.center, mainAxisSize: MainAxisSize.min, children: [
            _YrCountUp(value: bigN, fmt: _fmt, delayMs: 300, durationMs: 1400,
                style: TextStyle(color: _hFg, fontSize: 56, fontWeight: FontWeight.w900, height: 1, shadows: _hSh)),
            Text('×', style: TextStyle(color: _hFg, fontSize: 56, fontWeight: FontWeight.w900, height: 1, shadows: _hSh)),
          ]),
          const SizedBox(height: 8),
          _YrReveal(delayMs: 900, child: Text(sub, textAlign: TextAlign.center,
              style: TextStyle(color: _hFg.withValues(alpha: 0.9), fontSize: 15, fontWeight: FontWeight.w600, shadows: _hSh))),
        ],
      );

  Widget _topSlide(ColorScheme s, List<_YrRanked> items, String type, String label) {
    final first = items.first;
    final rest = items.skip(1).take(4).toList();
    return _YrHeroSlide(
      type: type,
      name: first.name,
      artist: first.artist,
      center: [
        _heroLabel(label),
        const SizedBox(height: 16),
        _heroName(first.name),
        _heroArtist(first.artist),
        const SizedBox(height: 10),
        _YrCountUp(
            value: first.count,
            fmt: (n) => tx('yr_plays', {'n': _fmt(n)}),
            delayMs: 900,
            durationMs: 1000,
            style: TextStyle(color: _hFg, fontSize: 22, fontWeight: FontWeight.w900, shadows: _hSh)),
      ],
      bottom: rest.isEmpty ? null : _rankList(s, rest, type, startAt: 2, baseDelay: 1300, onImage: true),
    );
  }

  // Title of the most played track in the context of a chart (best month,
  // main listening period, top artist, discoveries).
  Widget _ctxTrack(ColorScheme s, String label, _YrRanked r) => _YrReveal(
        delayMs: 1500,
        child: Container(
          margin: const EdgeInsets.only(top: 20),
          padding: const EdgeInsets.fromLTRB(10, 10, 18, 10),
          decoration: BoxDecoration(
            color: s.primaryContainer.withValues(alpha: 0.55),
            borderRadius: BorderRadius.circular(24),
          ),
          child: Row(mainAxisSize: MainAxisSize.min, children: [
            _YrImg(name: r.name, artist: r.artist, type: 'tracks', size: 52),
            const SizedBox(width: 12),
            Flexible(
              child: Column(crossAxisAlignment: CrossAxisAlignment.start, mainAxisSize: MainAxisSize.min, children: [
                Text(label, maxLines: 2, overflow: TextOverflow.ellipsis,
                    style: TextStyle(color: _yrSoft(s), fontSize: 11.5, fontWeight: FontWeight.w700)),
                const SizedBox(height: 2),
                Text(r.name, maxLines: 1, overflow: TextOverflow.ellipsis,
                    style: TextStyle(color: s.onPrimaryContainer, fontSize: 15, fontWeight: FontWeight.w900)),
                Text(r.artist.isEmpty ? tx('yr_plays', {'n': _fmt(r.count)}) : '${r.artist} · ${tx('yr_plays', {'n': _fmt(r.count)})}',
                    maxLines: 1, overflow: TextOverflow.ellipsis,
                    style: TextStyle(color: _yrSoft(s), fontSize: 12, fontWeight: FontWeight.w600)),
              ]),
            ),
          ]),
        ),
      );

  // Big count inside a Material shape that swells with the music.
  Widget _bigNumber(ColorScheme s, int n, PulseShapeSpec spec) => _YrReveal(
        pop: true,
        delayMs: 150,
        child: PulseBlob(
          pulse: _pulse,
          size: 190,
          color: s.primaryContainer,
          spec: spec,
          still: _yrInstant,
          child: Padding(
            padding: const EdgeInsets.all(38),
            child: FittedBox(
              fit: BoxFit.scaleDown,
              child: _YrCountUp(value: n, fmt: _fmt, delayMs: 350, durationMs: 1400,
                  style: TextStyle(color: s.primary, fontSize: 72, fontWeight: FontWeight.w900, height: 1)),
            ),
          ),
        ),
      );

  Widget _label(ColorScheme s, String t) => Text(t.toUpperCase(),
      textAlign: TextAlign.center,
      style: TextStyle(color: _yrSoft(s), fontSize: 13, fontWeight: FontWeight.w800, letterSpacing: 1.4));

  Widget _friendBar(ColorScheme s, _YrFriend r, int maxT, int delayMs, int rank) {
    final me = r.name.isEmpty;
    final f = maxT == 0 ? 0.0 : r.total / maxT;
    return Padding(
      padding: const EdgeInsets.symmetric(vertical: 6),
      child: Column(crossAxisAlignment: CrossAxisAlignment.start, children: [
        Row(children: [
          SizedBox(width: 26, child: Text('$rank', style: TextStyle(color: me ? s.primary : _yrSoft(s), fontSize: 15, fontWeight: FontWeight.w900))),
          _YrAvatar(url: r.image, label: me ? tx('yr_you') : r.name, size: 32),
          const SizedBox(width: 10),
          Expanded(
            child: Text(me ? tx('yr_you') : r.name,
                maxLines: 1,
                overflow: TextOverflow.ellipsis,
                style: TextStyle(color: s.onPrimaryContainer, fontSize: 14, fontWeight: me ? FontWeight.w900 : FontWeight.w700)),
          ),
          _YrCountUp(value: r.total, fmt: _fmt, delayMs: delayMs, durationMs: 1100,
              style: TextStyle(color: me ? s.primary : _yrSoft(s), fontSize: 14, fontWeight: FontWeight.w800)),
        ]),
        const SizedBox(height: 4),
        Padding(
          padding: const EdgeInsets.only(left: 68),
          child: TweenAnimationBuilder<double>(
            tween: Tween(begin: 0, end: f),
            duration: _yrInstant ? Duration.zero : Duration(milliseconds: 900 + (delayMs ~/ 4)),
            curve: Curves.easeOutCubic,
            builder: (_, v, _) => ClipRRect(
              borderRadius: BorderRadius.circular(6),
              child: M3LinearProgress(
                value: v.clamp(0.02, 1.0),
                minHeight: 10,
                backgroundColor: s.primary.withValues(alpha: 0.12),
                color: me ? s.primary : s.primary.withValues(alpha: 0.4),
              ),
            ),
          ),
        ),
      ]),
    );
  }

  // Rows are revealed from the last to the first, so #1 lands last.
  Widget _rankList(ColorScheme s, List<_YrRanked> items, String type, {int startAt = 1, int baseDelay = 300, bool onImage = false}) {
    final cNum = onImage ? _hFg.withValues(alpha: 0.78) : _yrSoft(s);
    final cMain = onImage ? _hFg : s.onPrimaryContainer;
    final cSub = onImage ? _hFg.withValues(alpha: 0.78) : _yrSoft(s);
    final cPlays = onImage ? _hFg : s.primary;
    return Column(
      children: [
        for (var i = 0; i < items.length; i++)
          _YrReveal(
            delayMs: baseDelay + (items.length - 1 - i) * 240,
            pop: i == 0 && startAt == 1,
            child: Padding(
            padding: EdgeInsets.symmetric(vertical: _yrInstant ? 3 : 5),
            child: Row(children: [
              SizedBox(
                width: 28,
                child: Text('${startAt + i}',
                    style: TextStyle(color: i == 0 && startAt == 1 && !onImage ? s.primary : cNum, fontSize: 18, fontWeight: FontWeight.w900)),
              ),
              _YrImg(name: items[i].name, artist: items[i].artist, type: type, size: 46, shapeIndex: _listShape(type, i)),
              const SizedBox(width: 12),
              Expanded(
                child: Column(crossAxisAlignment: CrossAxisAlignment.start, children: [
                  Text(items[i].name, maxLines: 1, overflow: TextOverflow.ellipsis, style: AppText.itemTitle.copyWith(color: cMain)),
                  if (items[i].artist.isNotEmpty)
                    Text(items[i].artist, maxLines: 1, overflow: TextOverflow.ellipsis, style: AppText.label.copyWith(color: cSub)),
                ]),
              ),
              const SizedBox(width: 8),
              Text(tx('yr_plays', {'n': _fmt(items[i].count)}), style: AppText.badge.copyWith(color: cPlays)),
            ]),
          ),
          ),
      ],
    );
  }
}

// Round profile picture (same ImageService loader as the rest of the app),
// with a coloured initial while loading / when the user has no picture.
class _YrAvatar extends StatelessWidget {
  final String url, label;
  final double size;
  const _YrAvatar({required this.url, required this.label, required this.size});

  @override
  Widget build(BuildContext context) {
    final s = Theme.of(context).colorScheme;
    final fallback = Container(
      width: size,
      height: size,
      alignment: Alignment.center,
      color: s.primaryContainer,
      child: Text(label.isEmpty ? '?' : label.characters.first.toUpperCase(),
          style: TextStyle(color: s.onPrimaryContainer, fontSize: size * 0.42, fontWeight: FontWeight.w900)),
    );
    // Shape follows the app setting (cookie, circle, square, mix)
    return M3ShapedBox(
      size: size,
      seed: label,
      child: url.isEmpty
          ? fallback
          : ImageService.widgetImage(url: url, width: size, height: size, fit: BoxFit.cover, errorWidget: fallback),
    );
  }
}

// Fade + slide + scale-in after a delay. [pop] adds an overshoot (the reveal
// of a #1). Replays each time its slide is built, i.e. each time it is shown.
class _YrReveal extends StatefulWidget {
  final Widget child;
  final int delayMs;
  final bool pop;
  const _YrReveal({required this.child, this.delayMs = 0, this.pop = false});

  @override
  State<_YrReveal> createState() => _YrRevealState();
}

class _YrRevealState extends State<_YrReveal> with SingleTickerProviderStateMixin {
  late final AnimationController _c;
  Timer? _t;

  @override
  void initState() {
    super.initState();
    _c = AnimationController(vsync: this, duration: Duration(milliseconds: widget.pop ? 750 : 520));
    if (_yrInstant) {
      _c.value = 1;
      return;
    }
    _t = Timer(Duration(milliseconds: widget.delayMs), () {
      if (mounted) _c.forward();
    });
  }

  @override
  void dispose() {
    _t?.cancel();
    _c.dispose();
    super.dispose();
  }

  @override
  Widget build(BuildContext context) {
    final fade = CurvedAnimation(parent: _c, curve: const Interval(0, 0.6, curve: Curves.easeOut));
    final scale = Tween<double>(begin: widget.pop ? 0.5 : 0.94, end: 1)
        .animate(CurvedAnimation(parent: _c, curve: widget.pop ? Curves.easeOutBack : Curves.easeOutCubic));
    final slide = Tween<Offset>(begin: const Offset(0, 0.25), end: Offset.zero)
        .animate(CurvedAnimation(parent: _c, curve: Curves.easeOutCubic));
    final body = FadeTransition(
      opacity: fade,
      child: SlideTransition(position: slide, child: ScaleTransition(scale: scale, child: widget.child)),
    );
    if (!M3Motion.blurOn) return body;
    // Soft blur that sharpens as the block arrives (setting + eco aware).
    return AnimatedBuilder(
      animation: _c,
      child: body,
      builder: (_, c) {
        final sg = _c.value >= 1 ? 0.0 : 8.0 * (1 - _c.value);
        return ImageFiltered(
          enabled: sg > 0.3,
          imageFilter: ImageFilter.blur(sigmaX: sg, sigmaY: sg, tileMode: TileMode.decal),
          child: c,
        );
      },
    );
  }
}

// Headline that appears letter by letter, each letter sharpening from a blur.
class _YrBlurTitle extends StatefulWidget {
  final String text;
  final TextStyle style;
  final int delayMs;
  const _YrBlurTitle(this.text, {required this.style, this.delayMs = 0});

  @override
  State<_YrBlurTitle> createState() => _YrBlurTitleState();
}

class _YrBlurTitleState extends State<_YrBlurTitle> with SingleTickerProviderStateMixin {
  late final AnimationController _c;
  Timer? _t;

  @override
  void initState() {
    super.initState();
    _c = AnimationController(vsync: this, duration: Duration(milliseconds: 500 + widget.text.length.clamp(1, 40) * 28));
    if (_yrInstant) {
      _c.value = 1;
      return;
    }
    _t = Timer(Duration(milliseconds: widget.delayMs), () {
      if (mounted) _c.forward();
    });
  }

  @override
  void dispose() {
    _t?.cancel();
    _c.dispose();
    super.dispose();
  }

  @override
  Widget build(BuildContext context) =>
      M3BlurText(widget.text, t: _c, style: widget.style);
}

// Number that counts up from 0 after a delay.
class _YrCountUp extends StatefulWidget {
  final int value;
  final String Function(int) fmt;
  final TextStyle style;
  final int delayMs;
  final int durationMs;
  const _YrCountUp({required this.value, required this.fmt, required this.style, this.delayMs = 0, this.durationMs = 1200});

  @override
  State<_YrCountUp> createState() => _YrCountUpState();
}

class _YrCountUpState extends State<_YrCountUp> with SingleTickerProviderStateMixin {
  late final AnimationController _c;
  Timer? _t;

  @override
  void initState() {
    super.initState();
    _c = AnimationController(vsync: this, duration: Duration(milliseconds: widget.durationMs));
    if (_yrInstant) {
      _c.value = 1;
      return;
    }
    _t = Timer(Duration(milliseconds: widget.delayMs), () {
      if (mounted) _c.forward();
    });
  }

  @override
  void dispose() {
    _t?.cancel();
    _c.dispose();
    super.dispose();
  }

  @override
  Widget build(BuildContext context) {
    return AnimatedBuilder(
      animation: _c,
      builder: (_, _) {
        final v = Curves.easeOutCubic.transform(_c.value);
        return Text(widget.fmt((widget.value * v).round()), textAlign: TextAlign.center, style: widget.style);
      },
    );
  }
}

// One story slide: centred column that fades/slides in when first shown.
class _YrSlide extends StatelessWidget {
  final ColorScheme scheme;
  final List<Widget> children;
  final bool compact;
  const _YrSlide({required this.scheme, required this.children, this.compact = false});

  @override
  Widget build(BuildContext context) {
    // Share frame: natural height (the card scales it), small side margins
    if (_yrInstant) {
      return Padding(
        padding: EdgeInsets.fromLTRB(8, compact ? 36 : 66, 8, 0),
        child: Column(mainAxisSize: MainAxisSize.min, children: children),
      );
    }
    return TweenAnimationBuilder<double>(
      tween: Tween(begin: 0, end: 1),
      duration: _yrInstant ? Duration.zero : const Duration(milliseconds: 450),
      curve: Curves.easeOutCubic,
      builder: (_, v, child) {
        final sg = M3Motion.blurOn ? 6.0 * (1 - v) : 0.0;
        return Opacity(
          opacity: v,
          child: ImageFiltered(
            enabled: sg > 0.3,
            imageFilter: ImageFilter.blur(sigmaX: sg, sigmaY: sg, tileMode: TileMode.decal),
            child: Transform.translate(offset: Offset(0, 24 * (1 - v)), child: child),
          ),
        );
      },
      child: LayoutBuilder(
        builder: (context, c) => SingleChildScrollView(
          physics: const ClampingScrollPhysics(),
          padding: const EdgeInsets.fromLTRB(28, 12, 28, 28),
          child: ConstrainedBox(
            constraints: BoxConstraints(minHeight: c.maxHeight - 40),
            child: Column(mainAxisAlignment: MainAxisAlignment.center, children: children),
          ),
        ),
      ),
    );
  }
}

// Artwork resolved through the same ImageService chain as the rest of the app.
class _YrImg extends StatefulWidget {
  final String name, artist, type; // type: artists | tracks | albums
  final double size;
  final bool round;
  final int? shapeIndex;
  final ValueNotifier<bool>? spin;
  const _YrImg({required this.name, required this.artist, required this.type, required this.size, this.round = false, this.shapeIndex, this.spin});

  @override
  State<_YrImg> createState() => _YrImgState();
}

class _YrImgState extends State<_YrImg> {
  late final Future<String> _future = switch (widget.type) {
    'artists' => ImageService.resolveArtist(widget.name),
    'albums' => ImageService.resolveAlbum(widget.name, widget.artist),
    _ => ImageService.resolveTrack(widget.name, widget.artist),
  };

  @override
  Widget build(BuildContext context) {
    final s = Theme.of(context).colorScheme;
    final fallback = Container(
      width: widget.size,
      height: widget.size,
      color: s.primaryContainer,
      child: Icon(
        widget.type == 'artists' ? Icons.person_rounded : (widget.type == 'albums' ? Icons.album_rounded : Icons.music_note_rounded),
        color: _yrSoft(s),
        size: widget.size * 0.5,
      ),
    );
    if (widget.shapeIndex != null) {
      // Static image, only the shape turns (image oversized so no corner shows)
      final big = widget.size * 1.45;
      return _YrSpinClip(
        size: widget.size,
        shapeIndex: widget.shapeIndex!,
        spin: widget.spin,
        child: FutureBuilder<String>(
          future: _future,
          builder: (_, snap) {
            final url = snap.data ?? '';
            if (url.isEmpty) {
              return SizedBox(width: big, height: big, child: ColoredBox(color: s.primaryContainer, child: Icon(
                widget.type == 'artists' ? Icons.person_rounded : (widget.type == 'albums' ? Icons.album_rounded : Icons.music_note_rounded),
                color: _yrSoft(s), size: widget.size * 0.5)));
            }
            return ImageService.widgetImage(url: url, width: big, height: big, fit: BoxFit.cover, errorWidget: fallback);
          },
        ),
      );
    }
    // Shape follows the app setting, same seed rule as the recap tabs
    return M3ShapedBox(
      size: widget.size,
      seed: widget.name,
      child: FutureBuilder<String>(
        future: _future,
        builder: (_, snap) {
          final url = snap.data ?? '';
          if (url.isEmpty) return fallback;
          return ImageService.widgetImage(url: url, width: widget.size, height: widget.size, fit: BoxFit.cover, errorWidget: fallback);
        },
      ),
    );
  }
}

// Artwork URL of an item, through the same chain as the rest of the app.
Future<String> _yrResolveUrl(String type, String name, String artist) => switch (type) {
      'artists' => ImageService.resolveArtist(name),
      'albums' => ImageService.resolveAlbum(name, artist),
      _ => ImageService.resolveTrack(name, artist),
    };

// Cover picture drawn with BoxFit.cover at its natural aspect ratio: it fills
// the whole area and gets cropped, never stretched or shrunk to fit.
class _YrCover extends StatefulWidget {
  final String url;
  final double? width, height;
  final Widget fallback;
  const _YrCover({required this.url, this.width, this.height, required this.fallback});

  @override
  State<_YrCover> createState() => _YrCoverState();
}

class _YrCoverState extends State<_YrCover> {
  late final Future<ImageProvider> _provider = OfflineImageCache.imageProvider(widget.url);

  @override
  Widget build(BuildContext context) => FutureBuilder<ImageProvider>(
        future: _provider,
        builder: (_, snap) {
          final p = snap.data;
          if (p == null) return widget.fallback;
          return Image(
            image: p,
            width: widget.width ?? double.infinity,
            height: widget.height ?? double.infinity,
            fit: BoxFit.cover,
            alignment: Alignment.center,
            gaplessPlayback: true,
            errorBuilder: (_, _, _) => widget.fallback,
          );
        },
      );
}

// Cover behind the whole page: full screen (with a dark veil, and the animated
// cover on top when enabled in Settings > Appearance) or a band at the top
// that fades out. The still cover is always the fallback.
class _YrBackdrop extends StatefulWidget {
  final String type, name, artist;
  final bool band;
  const _YrBackdrop({super.key, required this.type, required this.name, required this.artist, this.band = false});

  @override
  State<_YrBackdrop> createState() => _YrBackdropState();
}

class _YrBackdropState extends State<_YrBackdrop> {
  late final Future<String> _future = _yrResolveUrl(widget.type, widget.name, widget.artist);
  String? _video;
  bool _videoFailed = false;

  // Never while a slide is being captured for sharing (a video cannot be captured).
  bool get _motionWanted =>
      !widget.band &&
      !_yrInstant &&
      motionArtworkNotifier.value &&
      !ecoModeActiveNotifier.value &&
      MotionArtworkService.supported;

  @override
  void initState() {
    super.initState();
    _loadMotion();
  }

  Future<void> _loadMotion() async {
    if (!_motionWanted) return;
    try {
      final String? url;
      if (widget.type == 'artists') {
        url = await MotionArtworkService.findArtist(widget.name);
      } else if (widget.artist.isEmpty) {
        url = null;
      } else {
        url = await MotionArtworkService.find(
          artist: widget.artist,
          album: widget.type == 'albums' ? widget.name : '',
          track: widget.type == 'tracks' ? widget.name : '',
        );
      }
      if (mounted && url != null) setState(() => _video = url);
    } catch (_) {}
  }

  @override
  Widget build(BuildContext context) {
    final s = Theme.of(context).colorScheme;
    final fallback = widget.band
        ? const SizedBox.shrink()
        : ColoredBox(
            color: s.primaryContainer,
            child: Center(
              child: Icon(
                widget.type == 'artists' ? Icons.person_rounded : (widget.type == 'albums' ? Icons.album_rounded : Icons.music_note_rounded),
                size: 96,
                color: _yrSoft(s),
              ),
            ),
          );
    final cover = FutureBuilder<String>(
      future: _future,
      builder: (_, snap) {
        final url = snap.data ?? '';
        if (url.isEmpty) return fallback;
        return TweenAnimationBuilder<double>(
          tween: Tween(begin: 0, end: 1),
          duration: const Duration(milliseconds: 500),
          builder: (_, v, child) => Opacity(opacity: v, child: child),
          child: _YrCover(url: url, fallback: fallback),
        );
      },
    );
    if (widget.band) {
      final h = MediaQuery.of(context).padding.top + 210;
      return Align(
        alignment: Alignment.topCenter,
        child: SizedBox(
          height: h,
          width: double.infinity,
          child: Stack(fit: StackFit.expand, children: [
            ShaderMask(
              blendMode: BlendMode.dstIn,
              shaderCallback: (r) => const LinearGradient(
                begin: Alignment.topCenter,
                end: Alignment.bottomCenter,
                colors: [Color(0xF2000000), Color(0x00000000)],
              ).createShader(r),
              child: cover,
            ),
            const DecoratedBox(
              decoration: BoxDecoration(
                gradient: LinearGradient(
                  begin: Alignment.topCenter,
                  end: Alignment.bottomCenter,
                  colors: [Color(0x80000000), Color(0x00000000)],
                ),
              ),
            ),
          ]),
        ),
      );
    }
    return Stack(fit: StackFit.expand, children: [
      const ColoredBox(color: Colors.black),
      cover,
      if (_video != null && !_videoFailed && _motionWanted)
        MotionArtworkVideo(
          key: ValueKey(_video),
          url: _video!,
          onFailed: () {
            if (mounted) setState(() => _videoFailed = true);
          },
        ),
      const DecoratedBox(
        decoration: BoxDecoration(
          gradient: LinearGradient(
            begin: Alignment.topCenter,
            end: Alignment.bottomCenter,
            colors: [Color(0x73000000), Color(0x8C000000), Color(0xD6000000)],
            stops: [0, 0.5, 1],
          ),
        ),
      ),
    ]);
  }
}

// Content of a #1 slide (the page draws its cover behind it): name big in the
// middle, optional list at the bottom.
class _YrHeroSlide extends StatelessWidget {
  final String type, name, artist;
  final List<Widget> center;
  final Widget? bottom;
  const _YrHeroSlide({required this.type, required this.name, required this.artist, required this.center, this.bottom});

  @override
  Widget build(BuildContext context) {
    if (_yrInstant) {
      return Padding(
        padding: const EdgeInsets.fromLTRB(8, 24, 8, 0),
        child: Column(mainAxisSize: MainAxisSize.min, children: [
          ...center,
          if (bottom != null) ...[const SizedBox(height: 26), bottom!],
        ]),
      );
    }
    return Column(children: [
      Expanded(
        child: Center(
          child: SingleChildScrollView(
            physics: const ClampingScrollPhysics(),
            padding: const EdgeInsets.symmetric(horizontal: 26, vertical: 8),
            child: Column(mainAxisSize: MainAxisSize.min, children: center),
          ),
        ),
      ),
      // Room for the mini player at the bottom
      Padding(
        padding: const EdgeInsets.fromLTRB(22, 0, 22, 78),
        child: bottom ?? const SizedBox(height: 0),
      ),
    ]);
  }
}

// Cover painted by the share card: full-bleed or as a band at the top that
// fades into the card colour. Same no-stretch rule as the page.
class _YrCardCover extends StatefulWidget {
  final _PvReq req;
  final bool full;
  const _YrCardCover({required this.req, required this.full});

  @override
  State<_YrCardCover> createState() => _YrCardCoverState();
}

class _YrCardCoverState extends State<_YrCardCover> {
  late final Future<String> _future = _yrResolveUrl(widget.req.type, widget.req.name, widget.req.artist);

  @override
  Widget build(BuildContext context) {
    return FutureBuilder<String>(
      future: _future,
      builder: (_, snap) {
        final url = snap.data ?? '';
        if (url.isEmpty) return const SizedBox.shrink();
        final img = _YrCover(
          url: url,
          width: 360,
          height: widget.full ? 640 : 360,
          fallback: const SizedBox.shrink(),
        );
        if (widget.full) {
          return Stack(fit: StackFit.expand, children: [
            img,
            const DecoratedBox(
              decoration: BoxDecoration(
                gradient: LinearGradient(
                  begin: Alignment.topCenter,
                  end: Alignment.bottomCenter,
                  colors: [Color(0x66000000), Color(0x8C000000), Color(0xD6000000)],
                  stops: [0, 0.5, 1],
                ),
              ),
            ),
          ]);
        }
        return Stack(fit: StackFit.expand, children: [
          ShaderMask(
            blendMode: BlendMode.dstIn,
            shaderCallback: (r) => const LinearGradient(
              begin: Alignment.topCenter,
              end: Alignment.bottomCenter,
              colors: [Color(0xE6000000), Color(0x00000000)],
            ).createShader(r),
            child: ClipRect(
              child: OverflowBox(
                minWidth: 360,
                maxWidth: 360,
                minHeight: 360,
                maxHeight: 360,
                alignment: Alignment.center,
                child: img,
              ),
            ),
          ),
          const DecoratedBox(
            decoration: BoxDecoration(
              gradient: LinearGradient(
                begin: Alignment.topCenter,
                end: Alignment.bottomCenter,
                colors: [Color(0x73000000), Color(0x00000000)],
              ),
            ),
          ),
        ]);
      },
    );
  }
}

// Fixed-size portrait card, exported as a PNG by the share button.
class _YrShareCard extends StatelessWidget {
  final ColorScheme scheme;
  final int year;
  final String username;
  final _YrData data;
  final int hours;
  final String Function(int) fmt;
  final String? rankLine; // friends ranking, when known
  final bool photoDark; // dark picture -> white header text
  final Widget? slide; // single-slide share: this slide is shown instead of the lists
  final Uint8List? photo; // profile picture bytes shown as background (null = theme gradient)
  final _PvReq? cover; // single-slide share: the slide's own cover replaces the profile picture
  final bool heroCover; // cover fills the whole poster (hero slides) instead of a top band
  const _YrShareCard({required this.scheme, required this.year, required this.username, required this.data, required this.hours, required this.fmt, this.rankLine, this.photo, this.photoDark = false, this.slide, this.cover, this.heroCover = false});

  Widget _list(String title, List<_YrRanked> items, String type) {
    return Column(crossAxisAlignment: CrossAxisAlignment.start, children: [
      ShareLabel(title),
      const SizedBox(height: 4),
      for (var i = 0; i < items.length && i < 3; i++)
        Padding(
          padding: const EdgeInsets.symmetric(vertical: 2),
          child: Row(children: [
            ShareRank(n: i + 1, size: 22),
            const SizedBox(width: 8),
            _YrImg(name: items[i].name, artist: items[i].artist, type: type, size: 34, round: type == 'artists'),
            const SizedBox(width: 10),
            Expanded(
              child: Column(crossAxisAlignment: CrossAxisAlignment.start, children: [
                Text(items[i].name, maxLines: 1, overflow: TextOverflow.ellipsis, style: TextStyle(color: scheme.onSurface, fontSize: 13, fontWeight: FontWeight.w800)),
                // Artist (tracks/albums) + play count
                Text(
                  [if (items[i].artist.isNotEmpty) items[i].artist, tx('yr_plays', {'n': fmt(items[i].count)})].join(' · '),
                  maxLines: 1,
                  overflow: TextOverflow.ellipsis,
                  style: TextStyle(color: _yrSoft(scheme), fontSize: 10.5, fontWeight: FontWeight.w600),
                ),
              ]),
            ),
          ]),
        ),
    ]);
  }

  @override
  Widget build(BuildContext context) {
    return Material(
      color: ShareCardFrame.solidColor(scheme),
      borderRadius: BorderRadius.circular(28),
      clipBehavior: Clip.antiAlias,
      child: Stack(children: [
        // The slide's cover (instead of the profile picture) as background
        if (cover != null)
          Positioned(
            top: 0,
            left: 0,
            right: 0,
            height: heroCover ? 640 : (slide != null ? 170 : 118),
            child: _YrCardCover(req: cover!, full: heroCover),
          ),
        // Profile picture as background, fading into the card colour
        if (photo != null)
          Positioned(
            top: 0,
            left: 0,
            right: 0,
            height: slide != null ? 170 : 118, // full recap: ends in the middle of the stat tiles
            child: ShaderMask(
              blendMode: BlendMode.dstIn,
              shaderCallback: (r) => const LinearGradient(
                begin: Alignment.topCenter,
                end: Alignment.bottomCenter,
                colors: [Color(0xE6000000), Color(0x00000000)],
              ).createShader(r),
              // Full square picture, cropped to the top band (never stretched)
              child: ClipRect(
                child: OverflowBox(
                  minWidth: 360,
                  maxWidth: 360,
                  minHeight: 360,
                  maxHeight: 360,
                  alignment: Alignment.center,
                  child: Image.memory(photo!, width: 360, height: 360, fit: BoxFit.cover, gaplessPlayback: true, errorBuilder: (_, _, _) => const SizedBox()),
                ),
              ),
            ),
          ),
        if (photo != null)
          Positioned(
            top: 0,
            left: 0,
            right: 0,
            height: slide != null ? 170 : 118,
            child: DecoratedBox(
              decoration: const BoxDecoration(
                gradient: LinearGradient(
                  begin: Alignment.topCenter,
                  end: Alignment.bottomCenter,
                  colors: [Color(0x73000000), Color(0x00000000)],
                ),
              ),
            ),
          ),
        if (photo == null && !heroCover) ...[
          Positioned(top: -60, right: -60, child: ShareBlob(size: 200, color: scheme.primary.withValues(alpha: 0.10))),
          Positioned(bottom: 90, left: -80, child: ShareBlob(size: 170, lobes: 12, color: scheme.tertiary.withValues(alpha: 0.08))),
        ],
        // Extra background shapes (varied sizes / lobes) so the empty areas
        // of the poster, mostly on the single-slide shares, don't look bare.
        if (!heroCover) ...[
          Positioned(top: 250, right: -75, child: ShareBlob(size: 190, lobes: 6, amplitude: 0.14, color: scheme.secondary.withValues(alpha: 0.09))),
          Positioned(bottom: -80, right: -55, child: ShareBlob(size: 240, lobes: 10, amplitude: 0.09, color: scheme.primary.withValues(alpha: 0.08))),
        ],
        if (slide != null && !heroCover) ...[
          Positioned(top: 205, left: -45, child: ShareBlob(size: 125, lobes: 8, amplitude: 0.10, color: scheme.primary.withValues(alpha: 0.07))),
          Positioned(top: 430, left: 150, child: ShareBlob(size: 90, lobes: 5, amplitude: 0.20, color: scheme.tertiary.withValues(alpha: 0.07))),
          Positioned(top: 120, left: 110, child: ShareBlob(size: 60, lobes: 7, amplitude: 0.16, color: scheme.secondary.withValues(alpha: 0.07))),
        ],
        Container(
        width: 360,
        height: 640, // 9:16 (story format), exported at 3x = 1080x1920
        padding: EdgeInsets.fromLTRB(14, slide != null ? 22 : 30, 14, slide != null ? 12 : 8),
        child: slide != null
          // FittedBox shrinks the content if it is ever taller than the card
          ? FittedBox(fit: BoxFit.scaleDown, alignment: Alignment.topCenter, child: SizedBox(width: 332, child: Column(crossAxisAlignment: CrossAxisAlignment.start, mainAxisSize: MainAxisSize.min, children: [
          const SizedBox(height: 28),
          _header(false),
          const SizedBox(height: 10),
            SizedBox(
              height: 452,
              width: 332,
              child: FittedBox(
                fit: BoxFit.scaleDown,
                alignment: (slide is _YrSlide && (slide as _YrSlide).compact) ? Alignment.topCenter : Alignment.center,
                child: SizedBox(width: 332, child: slide),
              ),
            ),
          const SizedBox(height: 14),
          Align(
            alignment: Alignment.bottomRight,
            child: ShareMark(color: heroCover ? Colors.white.withValues(alpha: 0.8) : _yrSoft(scheme).withValues(alpha: 0.7)),
          ),
        ])))
          // Full recap: uses the whole height. The picture ends in the middle
          // of the three stat tiles; the lists are spread over the free space.
          : SizedBox(width: 332, child: Column(crossAxisAlignment: CrossAxisAlignment.start, children: [
          _header(true),
          // Tiles + lists share the free space evenly, so the tiles sit exactly
          // halfway between the title and "Top artists".
          Expanded(
            child: Column(mainAxisAlignment: MainAxisAlignment.spaceEvenly, crossAxisAlignment: CrossAxisAlignment.start, children: [
              SizedBox(
                height: 60,
                child: Row(crossAxisAlignment: CrossAxisAlignment.stretch, children: [
                  Expanded(child: ShareTile(label: tx('yr_scrobbles'), value: fmt(data.total), k: 1.0)),
                  const SizedBox(width: 8),
                  Expanded(child: ShareTile(label: tx('yr_card_hours').replaceAll(RegExp(r'\s*[\(（][^\)）]*[\)）]'), ''), value: fmt(hours), k: 1.0)),
                  const SizedBox(width: 8),
                  Expanded(child: ShareTile(label: tx('yr_card_streak'), value: '${data.longestStreak}', k: 1.0)),
                ]),
              ),
              _list(tx('yr_top_artists'), data.artists, 'artists'),
              _list(tx('yr_top_tracks'), data.tracks, 'tracks'),
              _list(tx('yr_top_albums'), data.albums, 'albums'),
            ]),
          ),
          Align(
            alignment: Alignment.bottomRight,
            child: ShareMark(color: _yrSoft(scheme).withValues(alpha: 0.7)),
          ),
        ])),
      ),
      ]),
    );
  }

  // Name + title. The title is forced on one line so the stat tiles always
  // start at the same height (needed to centre the picture edge on them).
  Widget _header(bool full) {
    final onCover = cover != null; // cover band/background is always veiled dark: white text
    final c1 = onCover ? Colors.white : (photo == null ? _yrSoft(scheme) : (photoDark ? Colors.white : const Color(0xFF111111)));
    final c2 = onCover ? Colors.white : (photo == null ? scheme.onSurface : (photoDark ? Colors.white : const Color(0xFF111111)));
    final name = displayNameNotifier.value.trim().isNotEmpty ? displayNameNotifier.value.trim() : username;
    final t = Text(tx('yr_intro_h', {'year': '$year'}), maxLines: 1, style: TextStyle(color: c2, fontSize: full ? 23 : 22, fontWeight: FontWeight.w900, height: 1.1));
    return Column(crossAxisAlignment: CrossAxisAlignment.start, children: [
      Text(name, style: TextStyle(color: c1, fontSize: 12, fontWeight: FontWeight.w700)),
      const SizedBox(height: 4),
      // one line, scaled down when the translation is long (the single-slide cards used to cut it)
      SizedBox(height: 26, child: FittedBox(fit: BoxFit.scaleDown, alignment: Alignment.centerLeft, child: t)),
    ]);
  }
}


// Clips a static child with a shape that rotates while [spin] is true.
class _YrSpinClip extends StatefulWidget {
  final double size;
  final int shapeIndex;
  final ValueNotifier<bool>? spin;
  final Widget child;
  const _YrSpinClip({required this.size, required this.shapeIndex, required this.child, this.spin});

  @override
  State<_YrSpinClip> createState() => _YrSpinClipState();
}

class _YrSpinClipState extends State<_YrSpinClip> with SingleTickerProviderStateMixin {
  late final AnimationController _c;

  void _sync() {
    if (widget.spin?.value == true) {
      if (!_c.isAnimating) _c.repeat();
    } else {
      _c.stop();
    }
  }

  @override
  void initState() {
    super.initState();
    _c = AnimationController(vsync: this, duration: const Duration(seconds: 10));
    widget.spin?.addListener(_sync);
    _sync();
  }

  @override
  void dispose() {
    widget.spin?.removeListener(_sync);
    _c.dispose();
    super.dispose();
  }

  @override
  Widget build(BuildContext context) {
    final sz = widget.size;
    // When it turns, the shape is drawn smaller so it never leaves its box (no overlap with the text)
    final inner = widget.spin != null ? sz * 0.74 : sz;
    return SizedBox(
      width: sz, height: sz,
      child: Center(
        child: ClipPath(
          clipper: _YrRotClipper(m3ImageShape(widget.shapeIndex, inner), _c),
          child: SizedBox(
            width: inner, height: inner,
            child: OverflowBox(minWidth: 0, minHeight: 0, maxWidth: sz * 1.45, maxHeight: sz * 1.45, child: widget.child),
          ),
        ),
      ),
    );
  }
}

class _YrRotClipper extends CustomClipper<Path> {
  final ShapeBorder shape;
  final Animation<double> anim;
  _YrRotClipper(this.shape, this.anim) : super(reclip: anim);

  @override
  Path getClip(Size size) {
    final path = shape.getOuterPath(Offset.zero & size);
    final c = size.center(Offset.zero);
    final m = Matrix4.identity()
      ..translateByDouble(c.dx, c.dy, 0, 1)
      ..rotateZ(anim.value * 2 * math.pi)
      ..translateByDouble(-c.dx, -c.dy, 0, 1);
    return path.transform(m.storage);
  }

  @override
  bool shouldReclip(covariant _YrRotClipper old) => old.shape != shape;
}
