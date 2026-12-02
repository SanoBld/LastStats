// ignore_for_file: unused_import
part of 'home_screen.dart';

// ── Renders text with any http(s) URL as a tappable link ───────────────────
final RegExp _bioUrlRegex = RegExp(r'(https?:\/\/[^\s]+)', caseSensitive: false);

Future<void> _openBioUrl(String rawUrl) async {
  final cleaned = rawUrl.replaceAll(RegExp(r'[)\].,;!?]+$'), '');
  final uri = Uri.tryParse(cleaned);
  if (uri == null) return;
  if (await canLaunchUrl(uri)) await launchUrl(uri, mode: LaunchMode.externalApplication);
}

Widget _linkifiedText(String body, TextStyle? style, Color linkColor) {
  // Safety net: strip any leftover raw HTML tags (e.g. stray <a> links)
  final clean = body.replaceAll(RegExp(r'<[^>]+>'), '');
  final matches = _bioUrlRegex.allMatches(clean).toList();
  if (matches.isEmpty) return Text(clean, style: style);

  final spans = <InlineSpan>[];
  int cursor = 0;
  for (final m in matches) {
    if (m.start > cursor) spans.add(TextSpan(text: clean.substring(cursor, m.start)));
    final rawUrl = m.group(0)!;
    spans.add(WidgetSpan(
      alignment: PlaceholderAlignment.baseline,
      baseline:  TextBaseline.alphabetic,
      child: GestureDetector(
        onTap: () => _openBioUrl(rawUrl),
        child: Text(rawUrl, style: style?.copyWith(
          color: linkColor, fontWeight: FontWeight.w600,
          decoration: TextDecoration.underline, decorationColor: linkColor,
        )),
      ),
    ));
    cursor = m.end;
  }
  if (cursor < clean.length) spans.add(TextSpan(text: clean.substring(cursor)));
  return Text.rich(TextSpan(style: style, children: spans));
}

// ── Simple fade-in wrapper for content that pops in after loading ──────────
/// PC only: centres [child] in a column of at most [maxWidth] dp — same
/// layout as the profile page. Phones: returns [child] untouched.
Widget _pcColumn(BuildContext ctx, Widget child, {double maxWidth = 980}) {
  if (!_isDesktopLayout(ctx)) return child;
  return Center(
    child: ConstrainedBox(
      constraints: BoxConstraints(maxWidth: maxWidth),
      child: child,
    ),
  );
}

// Content that arrives late (bio, lyrics, stats): fades in, sharpens from a
// blur (when blur is enabled) and grows to its height smoothly, so nothing
// ever pops into the layout.
class _FadeIn extends StatelessWidget {
  final Widget child;
  const _FadeIn({required this.child});
  @override
  Widget build(BuildContext context) => TweenAnimationBuilder<double>(
        tween: Tween(begin: 0, end: 1),
        duration: const Duration(milliseconds: 520),
        curve: Curves.easeOutCubic,
        builder: (_, v, c) {
          final sigma = (!M3Motion.blurOn || v >= 1) ? 0.0 : 10.0 * (1 - v);
          return ClipRect(
            child: Align(
              alignment: Alignment.topCenter,
              heightFactor: v.clamp(0.0, 1.0),
              child: Opacity(
                opacity: Curves.easeOut.transform(v.clamp(0.0, 1.0)),
                child: ImageFiltered(
                  enabled: sigma > 0.3,
                  imageFilter: ImageFilter.blur(
                      sigmaX: sigma, sigmaY: sigma, tileMode: TileMode.decal),
                  child: c,
                ),
              ),
            ),
          );
        },
        child: child,
      );
}

// Swaps content (loader -> text, original -> translation, number updates)
// with a blur cross-fade and a smooth height change. Give each state a Key.
class _BlurSwap extends StatelessWidget {
  final Widget child;
  const _BlurSwap({required this.child});
  @override
  Widget build(BuildContext context) => AnimatedSize(
        duration: const Duration(milliseconds: 380),
        curve: Curves.easeInOutCubic,
        alignment: Alignment.topCenter,
        child: AnimatedSwitcher(
          duration: const Duration(milliseconds: 420),
          switchInCurve: Curves.easeOut,
          switchOutCurve: Curves.easeIn,
          layoutBuilder: (cur, prev) => Stack(
            alignment: Alignment.topCenter,
            children: [...prev, if (cur != null) cur],
          ),
          transitionBuilder: (c, a) => AnimatedBuilder(
            animation: a,
            child: c,
            builder: (_, ch) {
              final sigma = (!M3Motion.blurOn || a.value >= 1)
                  ? 0.0 : 8.0 * (1 - a.value);
              return Opacity(
                opacity: a.value.clamp(0.0, 1.0),
                child: ImageFiltered(
                  enabled: sigma > 0.3,
                  imageFilter: ImageFilter.blur(
                      sigmaX: sigma, sigmaY: sigma, tileMode: TileMode.decal),
                  child: ch,
                ),
              );
            },
          ),
          child: child,
        ),
      );
}

// Compact number: 12345 -> "12.3k", 4200000 -> "4.2M".
String _compactNum(int n) {
  if (n >= 1000000) return '${(n / 1000000).toStringAsFixed(1)}M';
  if (n >= 1000)    return '${(n / 1000).toStringAsFixed(1)}k';
  return '$n';
}

// ── Fullscreen image helper (used by detail sheet and profile sheet) ──────────

String _achvCategoryLabel(AchvCategory c) => switch (c) {
  AchvCategory.listening => L.achvCatListening,
  AchvCategory.artists   => L.achvCatArtists,
  AchvCategory.albums    => L.achvCatAlbums,
  AchvCategory.tracks    => L.achvCatTracks,
  AchvCategory.loyalty   => L.achvCatLoyalty,
  AchvCategory.pace      => L.achvCatPace,
  AchvCategory.streak    => L.achvCatStreak,
  AchvCategory.marathon  => L.achvCatMarathon,
  AchvCategory.social       => L.achvCatSocial,
  AchvCategory.comparisons  => L.achvCatComparisons,
};

void _pushFullscreen(BuildContext ctx, String url,
    {String title = '', String subtitle = '', String source = 'Last.fm',
     String releaseDate = '', List<(IconData, String)> extra = const [],
     CardTier tier = CardTier.none, int myPlaycount = 0,
     String previewTrackName = '', String previewArtistName = '',
     String? qrData, String? profileUsername,
     String motionArtist = '', String motionAlbum = '', String motionTrack = '',
     bool motionIsArtist = false}) {
  Navigator.of(ctx).push(PageRouteBuilder(
    opaque: false,
    // Transparent: the viewer paints its own themed backdrop, so no black
    // frame shows around it while it fades in or out.
    barrierColor: Colors.transparent,
    barrierDismissible: true,
    pageBuilder: (_, _, _) => _FullscreenImageViewer(
        url: url, title: title, subtitle: subtitle, source: source,
        releaseDate: releaseDate, extra: extra, tier: tier,
        myPlaycount: myPlaycount,
        previewTrackName: previewTrackName, previewArtistName: previewArtistName,
        qrData: qrData, profileUsername: profileUsername,
        motionArtist: motionArtist, motionAlbum: motionAlbum, motionTrack: motionTrack,
        motionIsArtist: motionIsArtist),
    transitionsBuilder: (_, anim, _, child) =>
        FadeTransition(opacity: anim, child: child),
    transitionDuration: const Duration(milliseconds: 220),
  ));
}

// Text side of the fullscreen card. Background = dominant artwork color,
// text color adapts (white on dark art, dark on light art).
class _CardBack extends StatelessWidget {
  final String title, subtitle, source, releaseDate;
  final Color? dominant;
  final List<(IconData, String)> extra;
  final String? qrData; // profile cards only — deep link encoded as QR
  const _CardBack({
    required this.title, required this.subtitle, required this.source,
    this.releaseDate = '', this.dominant, this.extra = const [], this.qrData,
  });

  @override
  Widget build(BuildContext context) {
    final bg = dominant ?? const Color(0xFF171717);
    final light = ThemeData.estimateBrightnessForColor(bg) == Brightness.light;
    final fg     = light ? Colors.black87 : Colors.white;
    final fgDim  = light ? Colors.black54 : Colors.white70;
    final fgWeak = light ? Colors.black38 : Colors.white38;

    // One info line: icon in a small cookie, text beside it, on a tonal pill.
    Widget pill(IconData icon, String text) => Container(
          margin: const EdgeInsets.only(top: 8),
          padding: const EdgeInsets.fromLTRB(6, 6, 14, 6),
          decoration: BoxDecoration(
            color: fg.withValues(alpha: 0.08),
            borderRadius: BorderRadius.circular(18),
          ),
          child: Row(mainAxisSize: MainAxisSize.min, children: [
            Container(
              width: 26, height: 26,
              decoration: ShapeDecoration(
                color: fg.withValues(alpha: 0.12),
                shape: const M3CookieBorder(lobes: 8, amplitude: 0.1),
              ),
              child: Icon(icon, color: fgDim, size: 14),
            ),
            const SizedBox(width: 8),
            Flexible(
              child: Text(text, maxLines: 2, overflow: TextOverflow.ellipsis,
                  style: TextStyle(color: fg, fontSize: 13, fontWeight: FontWeight.w600)),
            ),
          ]),
        );
    return Container(
      decoration: BoxDecoration(
        gradient: LinearGradient(
          begin: Alignment.topLeft,
          end: Alignment.bottomRight,
          colors: [Color.lerp(bg, fg, 0.06)!, bg, Color.lerp(bg, Colors.black, 0.18)!],
        ),
      ),
      child: Stack(
        fit: StackFit.expand,
        children: [
          // Soft Material shapes bleeding off two corners (card back pattern).
          // Drawn on the card itself, outside the padding, so only the card's
          // rounded edge cuts them (no straight cut line inside the card);
          // a radial fade melts them into the background.
          Positioned(
            right: -90, top: -80,
            child: _CardBackShape(size: 260, color: fg, alpha: 0.07, lobes: 9, angle: 0.2),
          ),
          Positioned(
            left: -70, bottom: -90,
            child: _CardBackShape(size: 200, color: fg, alpha: 0.045, lobes: 7, angle: -0.35),
          ),
          Padding(
            padding: const EdgeInsets.all(22),
            child: Stack(
              children: [
          Column(
            crossAxisAlignment: CrossAxisAlignment.start,
            mainAxisAlignment: MainAxisAlignment.center,
            children: [
              if (title.isNotEmpty)
                Text(title, maxLines: 3, overflow: TextOverflow.ellipsis,
                    style: TextStyle(color: fg, fontSize: 24, fontWeight: FontWeight.w900, height: 1.1)),
              if (subtitle.isNotEmpty) ...[
                const SizedBox(height: 6),
                Text(subtitle, style: TextStyle(color: fgDim, fontSize: 15, fontWeight: FontWeight.w600)),
              ],
              const SizedBox(height: 10),
              Container(height: 2, width: 44,
                  decoration: BoxDecoration(color: fg.withValues(alpha: 0.35), borderRadius: BorderRadius.circular(2))),
              const SizedBox(height: 6),
              if (releaseDate.isNotEmpty) pill(Icons.calendar_today_rounded, releaseDate),
              for (final e in extra) pill(e.$1, e.$2),
              const SizedBox(height: 18),
              Row(children: [
                Icon(Icons.info_outline_rounded, color: fgWeak, size: 16),
                const SizedBox(width: 6),
                Text(tx('ui_source', {'source': source}), style: TextStyle(color: fgWeak, fontSize: 13)),
              ]),
            ],
          ),
          // Watermark, bottom-left. left:0/bottom:0 here line up with the
          // Container's own 22px padding (Positioned is relative to the
          // already-padded area), so it lines up with the text column above.
          Positioned(
            left: 0, bottom: 0,
            child: Text('LastStats', style: AppText.label.copyWith(color: Colors.white38, letterSpacing: 0.5)),
          ),
          // QR, pinned to the bottom-right corner, same 0/0 inset as the
          // watermark so both sit flush with the card's padded edge.
          if (qrData != null && qrData!.isNotEmpty)
            Positioned(
              right: 0, bottom: 0,
              child: QrImageView(
                data: qrData!, version: QrVersions.auto,
                size: 88, gapless: true,
                dataModuleStyle: QrDataModuleStyle(color: fg, dataModuleShape: QrDataModuleShape.square),
                eyeStyle: QrEyeStyle(color: fg, eyeShape: QrEyeShape.square),
                backgroundColor: Colors.transparent,
              ),
            ),
              ],
            ),
          ),
        ],
      ),
    );
  }
}

// Decorative cookie shape of the card back, fading out towards its far side
// so it blends into the card instead of ending on a hard edge.
class _CardBackShape extends StatelessWidget {
  final double size, alpha, angle;
  final Color color;
  final int lobes;
  const _CardBackShape({required this.size, required this.color, required this.alpha, required this.lobes, this.angle = 0});

  @override
  Widget build(BuildContext context) {
    return IgnorePointer(
      child: Transform.rotate(
        angle: angle,
        child: Container(
          width: size,
          height: size,
          decoration: ShapeDecoration(
            shape: M3CookieBorder(lobes: lobes, amplitude: 0.09),
            gradient: RadialGradient(
              radius: 0.75,
              colors: [color.withValues(alpha: alpha * 1.6), color.withValues(alpha: alpha), color.withValues(alpha: 0)],
              stops: const [0, 0.55, 1],
            ),
          ),
        ),
      ),
    );
  }
}


// ── Artwork color theme ──────────────────────────────────────────────
// Builds the fully artwork-themed variant of [base]. We only need the two
// endpoints (base vs. themed) — AnimatedTheme cross-fades between them on
// its own, so no manual interpolation is needed here.
// Covers outline/outlineVariant too (not just primary/secondary): those
// drive FilterChip's unselected border and card outlines, and leaving them
// on the old theme is what made the previous accent look unfinished.
({ColorScheme scheme, Color surface}) _artworkScheme(
  ColorScheme base, Color artworkColor,
) {
  final harmony = colorHarmonyNotifier.value;
  final seeded = buildAppScheme(artworkColor, base.brightness, harmony);
  final scheme = applyColorHarmony(base.copyWith(
    tertiary:                seeded.tertiary,
    onTertiary:              seeded.onTertiary,
    tertiaryContainer:       seeded.tertiaryContainer,
    onTertiaryContainer:     seeded.onTertiaryContainer,
    primary:                 seeded.primary,
    onPrimary:               seeded.onPrimary,
    primaryContainer:        seeded.primaryContainer,
    onPrimaryContainer:      seeded.onPrimaryContainer,
    secondary:               seeded.secondary,
    onSecondary:             seeded.onSecondary,
    secondaryContainer:      seeded.secondaryContainer,
    onSecondaryContainer:    seeded.onSecondaryContainer,
    outline:                 seeded.outline,
    outlineVariant:          seeded.outlineVariant,
    surfaceContainerHighest: seeded.surfaceContainerHighest,
    // Was missing: every "tonal" block (period filter chips, the stats
    // bubble, the plain M3Pill/M3TonalButton fill) reads this role, so
    // leaving it out meant they kept the app's flat neutral colour
    // instead of the poster's own tint even with the option on.
    surfaceContainerHigh:    Color.lerp(seeded.surfaceContainerHigh, seeded.primaryContainer, 0.35)!,
    onSurfaceVariant:        seeded.onSurfaceVariant,
  ), harmony);
  // Tint the page with the poster scheme's own soft accent (not the raw
  // artwork colour, which gave a flat grey when the cover was dull).
  final surface = Color.lerp(base.surface, scheme.primaryContainer, 0.38)!;
  return (scheme: scheme, surface: surface);
}

// ── Dominant color extraction ───────────────────────────────────────────────
// PaletteGenerator.fromImageProvider quantizes colors with a heavy algorithm
// that freezes the UI (flutter/flutter#140325). This replacement decodes at
// a tiny 48×48 target (a true decode-time downscale, unlike palette_generator's
// `size` hint) and buckets pixels into a histogram, favoring saturated tones
// over washed-out ones — cheap enough to run inline without jank.
// Note: this can NOT be moved into compute() — dart:ui's image codec isn't
// available in background isolates ("Failed to access the internal image
// decoder registry on this isolate", flutter/flutter#109701/#95311).
Future<int?> _extractDominantColorArgb(Uint8List bytes) async {
  try {
    final codec = await ui.instantiateImageCodec(
      bytes, targetWidth: 48, targetHeight: 48,
    );
    final frame = await codec.getNextFrame();
    final raw = await frame.image.toByteData(format: ui.ImageByteFormat.rawRgba);
    frame.image.dispose();
    if (raw == null) return null;

    final pixels = raw.buffer.asUint8List();

    int? dominant(bool saturatedOnly) {
      final counts = <int, int>{};
      for (int i = 0; i < pixels.length; i += 4) {
        if (pixels[i + 3] < 200) continue; // skip near-transparent pixels
        final r = pixels[i], g = pixels[i + 1], b = pixels[i + 2];
        final maxc = r > g ? (r > b ? r : b) : (g > b ? g : b);
        final minc = r < g ? (r < b ? r : b) : (g < b ? g : b);
        final sat  = maxc == 0 ? 0.0 : (maxc - minc) / maxc;
        // First pass: skip near-grey and near-black pixels so a vivid
        // foreground color wins over a uniform background even when
        // outnumbered by a ratio of many-to-one.
        if (saturatedOnly && (sat < 0.20 || maxc < 40)) continue;
        // Group close colors (5 bits/channel) and weight saturated pixels
        // higher so a vibrant accent wins over a dull/grey background.
        // Increased multiplier (6 vs old 4) for a stronger saturation bias.
        final key    = ((r >> 3) << 10) | ((g >> 3) << 5) | (b >> 3);
        final weight = saturatedOnly ? 1 + (sat * 6).round() : 1;
        counts[key]  = (counts[key] ?? 0) + weight;
      }
      if (counts.isEmpty) return null;
      final best = counts.entries.reduce((a, b) => a.value >= b.value ? a : b).key;
      final r = ((best >> 10) & 0x1F) << 3;
      final g = ((best >> 5)  & 0x1F) << 3;
      final b = (best & 0x1F) << 3;
      return 0xFF000000 | (r << 16) | (g << 8) | b;
    }

    // Prefer the saturated-only pass; fall back to unfiltered for
    // monochrome or very desaturated images (album art in B&W, etc.).
    return dominant(true) ?? dominant(false);
  } catch (_) {
    return null;
  }
}

// ── Pull-down-to-dismiss wrapper ───────────────────────────────────────────
// Tracks accumulated overscroll instead of raw scroll pixels, since
// ClampingScrollPhysics keeps pixels at 0 at the boundary (unlike the iOS
// bounce, which reports negative pixels during overscroll).
class _DismissOnOverscroll extends StatefulWidget {
  final Widget       child;
  final VoidCallback onDismiss;
  const _DismissOnOverscroll({required this.child, required this.onDismiss});

  @override
  State<_DismissOnOverscroll> createState() => _DismissOnOverscrollState();
}

class _DismissOnOverscrollState extends State<_DismissOnOverscroll> {
  double _pulled    = 0;
  bool   _dismissed = false; // guards against popping more than once per pull

  @override
  Widget build(BuildContext context) => NotificationListener<ScrollNotification>(
    onNotification: (n) {
      if (n is ScrollStartNotification || n is ScrollEndNotification) {
        _pulled = 0;
      } else if (n is OverscrollNotification && n.overscroll < 0) {
        _pulled += n.overscroll;
        // Every overscroll tick past -60 used to call onDismiss() again,
        // so a single sustained pull could call Navigator.pop() several
        // times on a route already mid-close — that's what produced the
        // black screen. Firing it once per gesture fixes it for good.
        if (_pulled < -60 && !_dismissed) {
          _dismissed = true;
          _haptic(_HapticImpact.medium);
          widget.onDismiss();
        }
      }
      return false;
    },
    child: widget.child,
  );
}

void showDetailSheet(
  BuildContext context,
  Map<String, dynamic> item,
  String type,          // 'artists' | 'albums' | 'tracks'
  LastFmService service,
) {
  Navigator.of(context).push(_detailRoute(
    context,
    (_) => _ItemDetailSheet(item: item, type: type, service: service),
  ));
}

// Detail pages rise in (growing from the tapped item when known) and settle
// back the same way (see m3RiseTransition).
Route<void> _detailRoute(BuildContext context, WidgetBuilder builder) =>
    M3RiseRoute<void>(builder: builder, origin: M3Motion.originOf(context));


class _ItemDetailSheet extends StatefulWidget {
  final Map<String, dynamic> item;
  final String               type;   // 'artists' | 'albums' | 'tracks'
  final LastFmService        service;

  const _ItemDetailSheet({
    required this.item,
    required this.type,
    required this.service,
  });

  @override
  State<_ItemDetailSheet> createState() => _ItemDetailSheetState();
}

class _ItemDetailSheetState extends State<_ItemDetailSheet> {

  bool   _loadingUser  = true;
  bool   _bioExpanded  = false;
  String _period       = 'overall';

  String _resolvedImage = '';
  Color? _artworkColor;  // dominant color extracted from artwork

  Map<String, dynamic>? _info;
  List<dynamic>         _topTracks = [];
  List<dynamic>         _topAlbums = [];
  List<dynamic>         _tracklist = [];

  int _userPlays = 0;
  int _userRank  = -1;

  bool _isLoved  = false;
  bool _loveBusy = false;

  bool   _translating    = false;
  bool   _showTranslated = false;
  String _translatedBio  = '';
  String _translatedLang = '';

  bool   _loadingLyrics  = false;
  String _lyrics         = '';
  bool   _lyricsExpanded = false;

  // Deezer 30s preview player
  String?      _previewUrl;
  bool         _previewLoading = false;
  bool         _isPlaying      = false;
  double       _previewPos     = 0.0;   // 0.0 → 1.0
  Duration     _previewDur     = const Duration(seconds: 30);
  AudioPlayer? _audioPlayer;

  String get _name   => (widget.item['name']            ?? '').toString();
  String get _artist {
    final a = widget.item['artist'];
    if (a is Map) return (a['name'] ?? a['#text'] ?? '').toString();
    return (a ?? '').toString();
  }

  // Apple Music motion artwork shown in the header (albums and tracks).
  String? _motionUrl;
  bool    _motionChecked = false;
  bool    _showMotion    = true;
  bool    _statusBarOn   = false; // solid status bar visible after scrolling

  bool get _motionWanted =>
      motionArtworkNotifier.value &&
      !ecoModeActiveNotifier.value &&
      MotionArtworkService.supported;

  String get _motionAlbum => widget.type == 'albums'
      ? _name
      : (_info?['album']?['title'] ?? '').toString();

  Future<void> _loadMotion() async {
    if (!_motionWanted) return;
    // Artists: the lookup uses the artist's own name.
    final url = widget.type == 'artists'
        ? (_name.isEmpty ? null : await MotionArtworkService.findArtist(_name))
        : _artist.isEmpty
            ? null
            : await MotionArtworkService.find(
                artist: _artist,
                album: _motionAlbum,
                track: widget.type == 'tracks' ? _name : '',
              );
    if (mounted) setState(() { _motionUrl = url; _motionChecked = true; });
  }

  @override
  void initState() {
    super.initState();
    _fetchAll();
    if (widget.type == 'tracks') _fetchDeezerPreview();
  }

  @override
  void dispose() {
    _audioPlayer?.stop();
    _audioPlayer?.dispose();
    super.dispose();
  }

  Future<void> _fetchAll() async {
    _resolveImage();
    await Future.wait([_fetchMeta(), _fetchUserStats()]);
    // Track info (album title) is loaded now, so the lookup can use it.
    _loadMotion();
  }

  Future<void> _resolveImage() async {
    final raw = _extractImage(widget.item['image'], large: true);
    final String url;
    switch (widget.type) {
      case 'artists':
        url = await ImageService.resolveArtist(_name, lastfmUrl: raw.isNotEmpty ? raw : null);
      case 'albums':
        url = await ImageService.resolveAlbum(_name, _artist, lastfmUrl: raw.isNotEmpty ? raw : null);
      default:
        url = await ImageService.resolveTrack(_name, _artist, lastfmUrl: raw.isNotEmpty ? raw : null);
    }
    if (!mounted) return;
    setState(() => _resolvedImage = url);
    // Extract dominant color when the option is enabled
    if (url.isNotEmpty && artworkColorThemeNotifier.value) {
      _extractArtworkColor(url);
    }
  }

  // Downloads the bytes ourselves (instead of handing the URL straight to an
  // ImageProvider) so every failure — network, timeout, decode — stays
  // inside this try/catch. _extractDominantColorArgb decodes a tiny 48×48
  // version and runs a cheap histogram, fast enough to stay on the main
  // isolate (PaletteGenerator's heavier quantization is what froze the UI).
  Future<void> _extractArtworkColor(String url) async {
    try {
      final response = await OfflineImageCache.responseFor(url).timeout(const Duration(seconds: 8));
      if (!mounted || response.statusCode != 200 || response.bodyBytes.isEmpty) return;

      final argb = await _extractDominantColorArgb(response.bodyBytes);
      if (argb != null && mounted) setState(() => _artworkColor = Color(argb));
    } catch (_) {
      // Network error, timeout, or decode failure: skip the tint silently.
    }
  }

  Future<void> _fetchMeta() async {
    try {
      switch (widget.type) {
        case 'artists':
          final results = await Future.wait([
            widget.service.getArtistInfo(_name),
            widget.service.getArtistTopTracks(_name, limit: 10),
            widget.service.getArtistTopAlbums(_name, limit: 8),
          ]);
          if (mounted) {
            setState(() {
              _info      = results[0] as Map<String, dynamic>?;
              _topTracks = results[1] as List<dynamic>;
              _topAlbums = results[2] as List<dynamic>;
            });
          }
          ArtistTracksService.recent(_name).then((r) {
            if (mounted) setState(() => _recentTracks = r);
          });
          // Auto-translate bio for all types
          if (_bio().isNotEmpty) { _translateTo(localeNotifier.value); } else { _wikiFallback(); }

        case 'albums':
          final info = await widget.service.getAlbumInfo(_name, _artist);
          if (mounted) {
            setState(() {
              _info      = info;
              _tracklist = _asList(info?['tracks']?['track']);
            });
          }
          if (_bio().isNotEmpty) { _translateTo(localeNotifier.value); } else { _wikiFallback(); }

        case 'tracks':
          final info = await widget.service.getTrackInfo(_name, _artist);
          if (mounted) {
            setState(() {
              _info    = info;
              _isLoved = info?['userloved']?.toString() == '1';
            });
          }
          if (_bio().isNotEmpty) { _translateTo(localeNotifier.value); } else { _wikiFallback(); }
          _fetchLyrics();
      }
    } catch (_) {}
  }

  Future<void> _toggleLove() async {
    if (!favoritesEnabled || _loveBusy) return;
    final was = _isLoved;
    setState(() { _isLoved = !was; _loveBusy = true; });
    _haptic(_HapticImpact.light);

    final svc = LastFmService(
      apiKey:     widget.service.apiKey,
      username:   widget.service.username,
      secret:     secretKeyNotifier.value,
      sessionKey: sessionKeyNotifier.value,
    );
    try {
      if (was) {
        await svc.unloveTrack(_name, _artist);
      } else {
        await svc.loveTrack(_name, _artist);
      }
      await DataCache.invalidate(DataCache.keyLovedTracks());
      final key    = lovedKey(_artist, _name);
      final newSet = Set<String>.from(lovedTrackKeysNotifier.value);
      was ? newSet.remove(key) : newSet.add(key);
      lovedTrackKeysNotifier.value = newSet;
    } catch (_) {
      if (mounted) setState(() => _isLoved = was);
    } finally {
      if (mounted) setState(() => _loveBusy = false);
    }
  }

  Future<void> _fetchUserStats() async {
    try {
      final stats = await widget.service.getUserItemStats(
        type: widget.type, name: _name, artistName: _artist, period: _period,
      );
      if (mounted) {
        setState(() {
          _userPlays   = stats.plays;
          _userRank    = stats.rank;
          _loadingUser = false;
        });
      }
    } catch (_) {
      if (mounted) setState(() => _loadingUser = false);
    }
  }

  Future<void> _changePeriod(String p) async {
    if (p == _period) return;
    _haptic(_HapticImpact.selection);
    setState(() { _period = p; _loadingUser = true; _userPlays = 0; _userRank = -1; });
    await _fetchUserStats();
  }

  Future<void> _fetchLyrics() async {
    setState(() => _loadingLyrics = true);
    final lyrics = await LyricsService.getLyrics(_artist, _name);
    if (mounted) setState(() { _lyrics = lyrics; _loadingLyrics = false; });
  }

  Future<void> _toggleTranslate() async {
    if (_showTranslated) { setState(() => _showTranslated = false); return; }
    await _translateTo(localeNotifier.value);
  }

  Future<void> _translateTo(String lang) async {
    if (_showTranslated && _translatedLang == lang && _translatedBio.isNotEmpty) return;
    setState(() => _translating = true);
    final result = await TranslationService.translate(_bio(), lang);
    if (mounted) {
      setState(() {
        _translating = false;
        if (result.isNotEmpty) {
          _translatedBio  = result;
          _translatedLang = lang;
          _showTranslated = true;
        }
      });
    }
  }

  void _pickTranslationLanguage() {
    final langs = kTranslationLangNames;
    showModalBottomSheet(
    sheetAnimationStyle: kM3SheetAnimation,
      context: context,
      showDragHandle: true,
      isScrollControlled: true,
      builder: (ctx) => SafeArea(
        child: ConstrainedBox(
          // Bounded height so the list scrolls instead of being clipped
          // on screens too short to fit every language.
          constraints:
              BoxConstraints(maxHeight: MediaQuery.of(ctx).size.height * 0.6),
          child: ListView(
            shrinkWrap: true,
            children: langs.entries.map((e) => ListTile(
              title: Text(e.value),
              trailing: _translatedLang == e.key && _showTranslated
                  ? const Icon(Icons.check_rounded) : null,
              onTap: () { Navigator.pop(ctx); _translateTo(e.key); },
            )).toList(),
          ),
        ),
      ),
    );
  }

  static List<dynamic> _asList(dynamic v) =>
      v == null ? [] : (v is List ? v : [v]);

  // Last.fm album date format: "26 Feb, 2015, 00:00" — drop the time part.
  String _releaseDate() {
    final raw = (_info?['wiki']?['published'] ?? '').toString().trim();
    if (raw.isEmpty) return '';
    final idx = raw.lastIndexOf(',');
    return idx > 0 ? raw.substring(0, idx).trim() : raw;
  }

  // Which source actually provided the currently-shown artwork.
  // Falls back to "Last.fm" if unresolved (matches the old default).
  String _currentImageSource() {
    final name = switch (widget.type) {
      'artists' => ImageService.sourceName('artist', _name),
      'albums'  => ImageService.sourceName('album', _artist, album: _name),
      _         => ImageService.sourceName('track', _artist, track: _name),
    };
    return name.isNotEmpty ? name : (DataSource.lb ? 'ListenBrainz' : 'Last.fm');
  }

  // User's own play count for this item (not the global Last.fm count).
  // Artists keep it nested under stats; albums/tracks have it top-level.
  int _myPlaycount() {
    final v = widget.type == 'artists'
        ? (_info?['stats']?['userplaycount'] ?? 0)
        : (_info?['userplaycount'] ?? 0);
    return int.tryParse(v.toString()) ?? 0;
  }

  // What the "your plays" chip should show: the top-200-based count for
  // the selected period, or the exact uncapped count for "overall" when
  // the top-200 lookup came back empty.
  int get _displayUserPlays =>
      (_userPlays == 0 && _period == 'overall') ? _myPlaycount() : _userPlays;

  // Small extra stat lines shown on the back of the fullscreen card.
  List<(IconData, String)> _cardExtraInfo() {
    // Own scrobbles for this exact item — shown on every type.
    final mine = _myPlaycount();
    switch (widget.type) {
      case 'artists':
        final l = _globalListeners();
        return [
          if (mine > 0) (Icons.play_circle_outline_rounded, '$mine scrobbles'),
          if (l > 0) (Icons.headphones_rounded, '${_compactNum(l)} auditeurs'),
        ];
      case 'albums':
        final n = _tracklist.length;
        return [
          if (mine > 0) (Icons.play_circle_outline_rounded, '$mine scrobbles'),
          if (n > 0) (Icons.queue_music_rounded, '$n titres'),
        ];
      default:
        final album = (_info?['album']?['title'] ?? '').toString();
        return [
          if (mine > 0) (Icons.play_circle_outline_rounded, '$mine scrobbles'),
          if (album.isNotEmpty) (Icons.album_rounded, album),
        ];
    }
  }

  // Wikipedia text used when Last.fm has no bio.
  WikiBio? _wiki;

  bool get _bioFromWiki => _lfmBio().isEmpty && _wiki != null;

  Future<void> _wikiFallback() async {
    if (_lfmBio().isNotEmpty || _wiki != null) return;
    final w = await WikiBioService.find(
        type: widget.type, name: _name, artist: _artist, lang: localeNotifier.value);
    if (w == null || !mounted) return;
    setState(() => _wiki = w);
    _translateTo(localeNotifier.value);
  }

  String _bio() {
    final l = _lfmBio();
    return l.isNotEmpty ? l : (_wiki?.text ?? '');
  }

  String _lfmBio() {
    final raw = (_info?['bio']?['content'] ?? _info?['wiki']?['content'] ?? '').toString();
    if (raw.isEmpty) return '';
    final idx = raw.indexOf(RegExp(r'<a href="https?://www\.last\.fm'));
    return idx > 0 ? raw.substring(0, idx).trim() : raw.trim();
  }

  int _globalListeners() =>
      int.tryParse((_info?['stats']?['listeners'] ?? _info?['listeners'] ?? '0').toString()) ?? 0;

  int _globalPlaycount() =>
      int.tryParse((_info?['stats']?['playcount'] ?? _info?['playcount'] ?? '0').toString()) ?? 0;

  List<Map<String, dynamic>> _tags() {
    final tagsField = _info?['tags'] ?? _info?['toptags'];
    if (tagsField == null) return [];
    dynamic raw;
    if (tagsField is List)     { raw = tagsField; }
    else if (tagsField is Map) { raw = tagsField['tag']; }
    else                       { return []; }
    if (raw == null || raw is String) return [];
    final list = raw is List ? raw : [raw];
    return list.whereType<Map>().take(5)
        .map((t) => Map<String, dynamic>.from(t)).toList();
  }

  // ── Build ──────────────────────────────────────────────────────────────────

  @override
  Widget build(BuildContext context) {
    final baseTheme  = Theme.of(context);
    final baseScheme = baseTheme.colorScheme;
    final artworkOn  = artworkColorThemeNotifier.value && _artworkColor != null;

    final targetTheme = artworkOn
        ? () {
            final themed = _artworkScheme(baseScheme, _artworkColor!);
            return baseTheme.copyWith(
              colorScheme:             themed.scheme,
              scaffoldBackgroundColor: themed.surface,
            );
          }()
        : baseTheme.copyWith(scaffoldBackgroundColor: baseScheme.surface);

    // Status icons stay white over the image; once the solid bar is showing
    // they follow that bar's brightness so they remain readable.
    final barLight = _statusBarOn &&
        ThemeData.estimateBrightnessForColor(
            targetTheme.scaffoldBackgroundColor) == Brightness.light;
    return AnnotatedRegion<SystemUiOverlayStyle>(
      value: barLight ? SystemUiOverlayStyle.dark : SystemUiOverlayStyle.light,
      // AnimatedTheme cross-fades ThemeData on its own — far safer than a
      // hand-rolled TweenAnimationBuilder that rebuilds Theme+Scaffold every
      // frame, which could show a blank/black frame during page transitions.
      child: AnimatedTheme(
        duration: const Duration(milliseconds: 450),
        curve: M3Motion.emphasizedDecelerate,
        data: targetTheme,
        child: Builder(builder: (innerContext) {
          final scheme  = Theme.of(innerContext).colorScheme;
          final surface = Theme.of(innerContext).scaffoldBackgroundColor;
          return Scaffold(
            body: _buildContent(innerContext, scheme, surface),
          );
        }),
      ),
    );
  }

  Widget _buildContent(BuildContext ctx, ColorScheme scheme, Color surface) {
    final mediaH   = MediaQuery.of(ctx).size.height;
    final topPad   = MediaQuery.of(ctx).padding.top;
    final imgH     = _isDesktopLayout(ctx) ? math.min(mediaH * 0.44, 320.0) : mediaH * 0.44;
    final hasImage = _resolvedImage.isNotEmpty;

    return Stack(
      children: [

        // Plain surface behind everything; the hero image fades into it.
        Positioned.fill(child: ColoredBox(color: surface)),

        // Hero image (or motion artwork): full width, taller crop so more of
        // the cover shows horizontally, then a long alpha fade into the
        // surface colour so there is no visible edge (dark or light theme).
        Positioned(
          top: 0, left: 0, right: 0,
          height: imgH + 200,
          child: ShaderMask(
            blendMode: BlendMode.dstIn,
            shaderCallback: (r) => const LinearGradient(
              begin: Alignment.topCenter,
              end:   Alignment.bottomCenter,
              // Many stops on an ease curve: the image melts into the
              // background instead of showing a visible edge.
              stops: [0.0, 0.30, 0.42, 0.54, 0.65, 0.76, 0.86, 0.94, 1.0],
              colors: [
                Colors.black,
                Color(0xF2000000), Color(0xD9000000), Color(0xB0000000),
                Color(0x80000000), Color(0x52000000), Color(0x2B000000),
                Color(0x0F000000), Colors.transparent,
              ],
            ).createShader(r),
            child: Stack(
              fit: StackFit.expand,
              children: [
                AnimatedSwitcher(
                  duration: const Duration(milliseconds: 500),
                  transitionBuilder: (child, anim) =>
                      FadeTransition(opacity: anim, child: child),
                  child: hasImage
                      ? _BlurFadeImage(
                          key: ValueKey(_resolvedImage),
                          url: _resolvedImage,
                          fallback: _DetailGradientBg(scheme: scheme),
                        )
                      : _DetailGradientBg(key: const ValueKey('fallback'), scheme: scheme),
                ),
                if (hasImage && _showMotion && _motionUrl != null)
                  MotionArtworkVideo(
                    key: ValueKey(_motionUrl),
                    url: _motionUrl!,
                    onFailed: () { if (mounted) setState(() => _motionUrl = null); }),
                // No darkening scrim any more — the photo shows as-is.
                // Legibility now comes from the title's own shaped
                // background instead of a scrim over the whole image.
              ],
            ),
          ),
        ),

        // Scrollable body — pull-down overscroll dismisses the sheet.
        // ClampingScrollPhysics lets the native Android stretch overscroll
        // show through instead of forcing the iOS-style bounce.
        // Image tap is inline in the scroll so the hitbox follows content
        // and never overlaps underlying items when the user scrolls down.
        Positioned.fill(child: ScrollStatusBarHost(
          // Only once the background image has scrolled out completely.
          threshold: imgH + 170,
          // Album-tinted bar (follows the artwork theme when enabled).
          color: Color.alphaBlend(scheme.primary.withValues(alpha: 0.16), surface),
          onVisibleChanged: (v) => setState(() => _statusBarOn = v),
          child: _DismissOnOverscroll(
          onDismiss: () => Navigator.pop(ctx),
          child: SingleChildScrollView(
            physics: const ClampingScrollPhysics(
                parent: AlwaysScrollableScrollPhysics()),
            child: Column(
              crossAxisAlignment: CrossAxisAlignment.start,
              children: [
                // Tappable image zone — moves with scroll, no hitbox drift
                GestureDetector(
                  behavior: HitTestBehavior.opaque,
                  onTap: hasImage ? () => _pushFullscreen(ctx, _resolvedImage,
                      title: _name, subtitle: _artist,
                      releaseDate: _releaseDate(),
                      extra: _cardExtraInfo(),
                      tier: tierForPlays(_myPlaycount()),
                      myPlaycount: _myPlaycount(),
                      previewTrackName: widget.type == 'tracks' ? _name : '',
                      previewArtistName: widget.type == 'tracks' ? _artist : '',
                      motionArtist: widget.type == 'artists' ? _name : _artist,
                      motionIsArtist: widget.type == 'artists',
                      motionAlbum: widget.type == 'albums'
                          ? _name
                          : widget.type == 'tracks'
                              ? (_info?['album']?['title'] ?? '').toString()
                              : '',
                      motionTrack: widget.type == 'tracks' ? _name : '',
                      source: '${tx(switch (widget.type) { 'artists' => 'ds_type_artist', 'albums' => 'ds_type_album', _ => 'ds_type_track' })} · ${_currentImageSource()}') : null,
                  child: SizedBox(height: imgH + 66, width: double.infinity),
                ),
                _pcColumn(ctx, _buildHeader(ctx, scheme, imgH, hasImage)),
                // Soft blend from the image into the body panel — tall and
                // gradual on purpose so it reads as a fade, not a hard
                // white line cutting across the photo.
                Container(
                  height: 30,
                  decoration: BoxDecoration(
                    gradient: LinearGradient(
                      begin: Alignment.topCenter,
                      end:   Alignment.bottomCenter,
                      stops: const [0.0, 0.7, 1.0],
                      colors: [
                        surface.withValues(alpha: 0),
                        surface.withValues(alpha: 0.35),
                        surface,
                      ],
                    ),
                  ),
                ),
                Container(
                  color: surface,
                  width: double.infinity,
                  child: _pcColumn(ctx, Column(
                    crossAxisAlignment: CrossAxisAlignment.start,
                    children: [
                      _buildPeriodSelector(scheme),
                      Divider(height: 1,
                          color: scheme.outlineVariant.withValues(alpha: 0.4)),
                      _buildStatsRow(scheme),
                      _buildMusicLinks(
                        scheme,
                        leading: widget.type == 'tracks' && !_hasPlay && favoritesEnabled
                            ? _buildLoveButton(scheme)
                            : null,
                      ),
                      // Heart + play — above the genre tags. Only when there
                      // is a preview to play; otherwise the heart moves onto
                      // the links row above (see leading:, just above).
                      if (widget.type == 'tracks' && _hasPlay) _buildActionRow(scheme),
                      if (_tags().isNotEmpty) _buildTags(scheme),
                      if (widget.type == 'tracks') _buildPreviewPlayer(scheme),
                      if (_bio().isNotEmpty)  _FadeIn(child: _buildBio(scheme)),
                      if (widget.type == 'artists' && _topTracks.isNotEmpty)
                        _buildTopTracks(scheme),
                      if (widget.type == 'artists' && _topAlbums.isNotEmpty)
                        _buildTopAlbums(scheme),
                      if (widget.type == 'albums' && _tracklist.isNotEmpty)
                        _buildTracklist(scheme),
                      if (widget.type == 'tracks') _buildTrackExtra(scheme),
                      if (widget.type == 'tracks') _FadeIn(child: _buildLyrics(scheme)),
                      Padding(
                        padding: const EdgeInsets.symmetric(horizontal: 20),
                        child: Center(
                          child: ImageSourceLabel(
                            type: switch (widget.type) {
                              'artists' => 'artist',
                              'albums'  => 'album',
                              _         => 'track',
                            },
                            artist: widget.type == 'artists' ? _name : _artist,
                            album: widget.type == 'albums' ? _name : '',
                            track: widget.type == 'tracks' ? _name : '',
                          ),
                        ),
                      ),
                      // Last.fm discussion: always the last thing on the page
                      _FadeIn(child: _buildShoutbox(scheme)),
                      const SizedBox(height: 48),
                    ],
                  )),
                ),
              ],
            ),
          ),
        ))),

        // Back (+ photo/video switch when there's motion art): one glued
        // Material You group, top-left — same connected-pill treatment as
        // the fullscreen 3D card's button group.
        Positioned(
          top: topPad + 8, left: 12,
          child: _headerButtonGroup(
            ctx, scheme,
            showToggle: hasImage && _motionWanted && _motionChecked && _motionUrl != null,
          ),
        ),

      ],
    );
  }

  // Back button, plus the photo/video switch glued right next to it when
  // there's motion art — big outer corners, small inner ones, same
  // connected-pill language as the share/close group on the 3D card.
  Widget _headerButtonGroup(BuildContext ctx, ColorScheme scheme, {required bool showToggle}) {
    BorderRadius r(bool first, bool last) => BorderRadius.horizontal(
        left:  Radius.circular(first ? 22 : 6),
        right: Radius.circular(last  ? 22 : 6));
    Widget btn(Widget icon, VoidCallback? onTap, BorderRadius radius) => M3TonalButton(
        width: 44, height: 44,
        radius: radius,
        padding: EdgeInsets.zero,
        color: scheme.secondaryContainer,
        onTap: onTap,
        child: icon,
      );
    // Easter egg: songs from Cars / How to Train Your Dragon / WALL·E.
    final eggAlbum = widget.item['album'];
    final egg = widget.type == 'tracks'
        ? movieEasterEgg(
            title: _name, artist: _artist,
            album: eggAlbum is Map
                ? (eggAlbum['title'] ?? eggAlbum['#text'] ?? eggAlbum['name'] ?? '').toString()
                : (eggAlbum ?? '').toString())
        : null;
    return Row(mainAxisSize: MainAxisSize.min, children: [
      btn(egg != null
              ? Text(egg, style: const TextStyle(fontSize: 22, height: 1))
              : Icon(Icons.arrow_back_rounded, color: scheme.onSecondaryContainer, size: 22),
          () => Navigator.pop(ctx), r(true, !showToggle)),
      AnimatedSize(
        duration: const Duration(milliseconds: 320),
        curve: M3Motion.emphasizedDecelerate,
        alignment: Alignment.centerLeft,
        child: showToggle
            ? Padding(
                padding: const EdgeInsets.only(left: 3),
                child: _FadeIn(child: btn(
                  Icon(_showMotion ? Icons.photo_rounded : Icons.videocam_rounded,
                      color: scheme.onSecondaryContainer, size: 22),
                  () => setState(() => _showMotion = !_showMotion),
                  r(false, true),
                )),
              )
            : const SizedBox.shrink(),
      ),
    ]);
  }

  // ── Header ─────────────────────────────────────────────────────────────────

  Widget _buildHeader(BuildContext ctx, ColorScheme scheme, double imgH, bool hasImage) {
    final text = Theme.of(ctx).textTheme;
    // Title is always white over the artwork, in every theme, for all
    // three item types (artist/album/track). Falls back to the normal
    // text colour only when there is no image to sit on top of.
    final onImg = true;
    return Padding(
      padding: const EdgeInsets.fromLTRB(20, 0, 20, 0),
      child: Column(
        crossAxisAlignment: CrossAxisAlignment.start,
        children: [
          Container(
            padding: const EdgeInsets.symmetric(horizontal: 10, vertical: 3),
            decoration: BoxDecoration(
              color: scheme.primary,
              borderRadius: AppRadius.xlR,
            ),
            child: Text(
              switch (widget.type) {
                'artists' => 'Artiste',
                'albums'  => 'Album',
                _         => 'Titre',
              },
              style: TextStyle(
                color: scheme.onPrimary, fontSize: 11,
                fontWeight: FontWeight.w700, letterSpacing: 0.8,
              ),
            ),
          ),
          const SizedBox(height: 14),
          _TitleBubble(
            text: _name,
            subtitle: widget.type != 'artists' ? _artist : null,
            onArtistTap: widget.type != 'artists'
                ? (artist) => showDetailSheet(ctx, {'name': artist}, 'artists', widget.service)
                : null,
            subtitleStyle: text.bodyLarge?.copyWith(
              color:      hasImage && onImg
                  ? Colors.white.withValues(alpha: 0.85)
                  : scheme.onSurfaceVariant,
              fontWeight: FontWeight.w500,
              shadows: hasImage && onImg
                  ? [Shadow(blurRadius: 6, color: Colors.black.withValues(alpha: 0.5))]
                  : null,
            ),
            scheme: scheme,
            style: text.headlineMedium?.copyWith(fontWeight: FontWeight.w900) ??
                const TextStyle(fontWeight: FontWeight.w900, fontSize: 28),
            maxWidth: MediaQuery.of(ctx).size.width - 40,
          ),
          const SizedBox(height: 4),
        ],
      ),
    );
  }

  // Heart (round, accent) + play (wide pill). Tracks only.
  bool get _hasPlay => _previewUrl != null || _previewLoading;

  Widget _buildLoveButton(ColorScheme scheme) => Builder(
        builder: (btnCtx) => M3CircleButton(
          icon: _isLoved ? Icons.favorite_rounded : Icons.favorite_border_rounded,
          busy: _loveBusy,
          active: _isLoved,
          onTap: _toggleLove,
          // btnCtx = the button itself, so the bubble opens next to it
          onLongPress: () => showTrackMenu(btnCtx, name: _name, artist: _artist,
              onAddToFolder: () => showFolderAssignSheet(
                  context, name: _name, artist: _artist, image: _resolvedImage)),
          tooltip: tx('tip_love'),
        ),
      );

  // Heart + play, only shown together when there IS a preview to play;
  // otherwise the heart is placed on the music-links row instead (see
  // _buildMusicLinks's `leading` parameter).
  Widget _buildActionRow(ColorScheme scheme) {
    if (!favoritesEnabled && !_hasPlay) return const SizedBox.shrink();
    return Padding(
      padding: const EdgeInsets.fromLTRB(16, 16, 16, 0),
      child: M3ActionRow(
        circle: favoritesEnabled ? _buildLoveButton(scheme) : null,
        pill: _hasPlay
            ? M3PillButton(
                icon: _isPlaying
                    ? Icons.pause_rounded
                    : Icons.play_arrow_rounded,
                busy: _previewLoading,
                active: _isPlaying,
                progress: _previewPos,
                onTap: _togglePreview,
                tooltip: tx('ui_play_preview'),
              )
            : null,
      ),
    );
  }

  // ── Music app links ─────────────────────────────────────────────────────────

  Widget _buildMusicLinks(ColorScheme scheme, {Widget? leading}) {
    final encodedName   = Uri.encodeComponent(_name);
    final encodedArtist = Uri.encodeComponent(_artist);

    final mbType = switch (widget.type) {
      'artists' => 'artist', 'albums' => 'release_group', _ => 'recording' };
    final lfmUrl0 = switch (widget.type) {
      'artists' => 'https://www.last.fm/music/$encodedName',
      'albums'  => 'https://www.last.fm/music/$encodedArtist/$encodedName',
      _         => 'https://www.last.fm/music/$encodedArtist/_/$encodedName',
    };
    final q       = widget.type == 'artists' ? _name : '$_name $_artist';
    final encoded = Uri.encodeComponent(q);
    final lfmUrl = DataSource.lb
        ? 'https://musicbrainz.org/search?type=$mbType&query=$encoded'
        : lfmUrl0;

    final buttons = [
      (label: DataSource.lb ? 'MusicBrainz' : 'Last.fm',  color: DataSource.lb ? const Color(0xFFBA478F) : const Color(0xFFD51007), icon: DataSource.lb ? Icons.album_rounded : Icons.bar_chart_rounded, asset: DataSource.lb ? 'assets/icons/musicbrainz.svg' : 'assets/icons/lastfm.svg',  url: lfmUrl),
      (label: 'Spotify',  color: const Color(0xFF1DB954), icon: Icons.spatial_audio_off_rounded,  asset: 'assets/icons/spotify.svg', url: 'https://open.spotify.com/search/$encoded'),
      (label: 'YT Music', color: const Color(0xFFFF0033), icon: Icons.music_video_rounded,        asset: 'assets/icons/ytmusic.svg', url: 'https://music.youtube.com/search?q=$encoded'),
      (label: 'Web',      color: Colors.white.withValues(alpha: 0.85), icon: Icons.language_rounded, asset: null, url: 'https://www.google.com/search?q=${Uri.encodeComponent('$q music')}'),
    ].where((b) {
      // Filters which pills show up, based on the platform(s) chosen at
      // onboarding (or in Startup settings, now multi-select). Last.fm
      // and Web always show — they're the app's own source of truth and
      // a universal fallback.
      if (platformLinksShowAll()) return true;
      if (b.label == 'Spotify')  return platformLinkEnabled('spotify');
      if (b.label == 'YT Music') return platformLinkEnabled('ytmusic');
      return true; // Last.fm / Web
    }).toList();

    // Full-width row of logo-only Material You buttons (monochrome, themed).
    return Padding(
      padding: const EdgeInsets.fromLTRB(16, 14, 16, 4),
      child: ValueListenableBuilder<String>(
        valueListenable: imageShapeNotifier,
        builder: (_, mode, _) => Row(children: [
          if (leading != null) ...[leading, const SizedBox(width: 10)],
          for (var i = 0; i < buttons.length; i++) ...[
            if (i > 0) const SizedBox(width: 10),
            Expanded(
              child: _PlatformLinkButton(
                label: buttons[i].label,
                asset: buttons[i].asset,
                fallbackIcon: buttons[i].icon,
                url: buttons[i].url,
                shape: _linkShape(mode, i),
              ),
            ),
          ],
        ]),
      ),
    );
  }

  // Wide-button shape that follows the "image shape" setting.
  ShapeBorder _linkShape(String mode, int i) {
    const h = 60.0;
    if (mode == 'square') {
      return RoundedRectangleBorder(borderRadius: BorderRadius.circular(h * 0.2));
    }
    if (mode == 'circle') return const StadiumBorder();
    final idx = mode.startsWith('shape:')
        ? (int.tryParse(mode.substring(6)) ?? i)
        : i;
    return switch (idx % 3) {
      0 => RoundedRectangleBorder(borderRadius: BorderRadius.circular(h * 0.36)),
      1 => RoundedRectangleBorder(
          borderRadius: BorderRadius.only(
              topLeft: Radius.circular(h * 0.5), bottomRight: Radius.circular(h * 0.5),
              topRight: Radius.circular(h * 0.16), bottomLeft: Radius.circular(h * 0.16))),
      _ => const StadiumBorder(),
    };
  }

  // ── Period selector ─────────────────────────────────────────────────────────

  Widget _buildPeriodSelector(ColorScheme scheme) {
    return SizedBox(
      height: 52,
      child: ListView(
        scrollDirection: Axis.horizontal,
        padding: const EdgeInsets.symmetric(horizontal: 16, vertical: 6),
        children: _localizedPeriods().map((p) => Padding(
          padding: const EdgeInsets.only(right: 8),
          child: M3Chip(
            label: Text(p.$2),
            selected: p.$1 == _period,
            showCheckmark: false,
            onSelected: (_) => _changePeriod(p.$1),
          ),
        )).toList(),
      ),
    );
  }

  // ── Stats row — fills full width with equal-width segments ─────────────────

  Widget _buildStatsRow(ColorScheme scheme) {
    final gl = _globalListeners();
    final gp = _globalPlaycount();

    // Build list of stat widgets so we can lay them out in a full-width row
    final stats = <Widget>[];

    if (widget.type == 'artists' && gl > 0) {
      stats.add(_FadeIn(child: _StatChip(
        icon: Icons.people_rounded, value: _fmt(gl),
        label: L.detailGlobalListeners, scheme: scheme,
      )));
    }
    if (gp > 0) {
      stats.add(_FadeIn(child: _StatChip(
        icon: Icons.play_circle_rounded, value: _fmt(gp),
        label: L.detailGlobalPlays, scheme: scheme,
      )));
    }

    stats.add(M3Switcher(
      duration: const Duration(milliseconds: 300),
      child: _loadingUser
          ? Center(
              key: const ValueKey('loading'),
              child: SizedBox(
                width: 20, height: 20,
                child: M3Spinner(color: scheme.primary),
              ),
            )
          : _StatChip(
              key: const ValueKey('loaded'),
              icon: Icons.headphones_rounded,
              // getUserItemStats only searches the user's top-200 for the
              // period, so it reports 0 for real scrobbles outside that
              // top-200 (the exact count from *.getInfo does not have this
              // cap, matching what the 3D map shows).
              value: _displayUserPlays > 0 ? _fmt(_displayUserPlays) : '—',
              label: L.detailUserPlays, scheme: scheme, highlight: true,
            ),
    ));

    if (!_loadingUser && _userRank > 0 && _userRank <= 200) {
      stats.add(_StatChip(
        icon: Icons.leaderboard_rounded, value: '#$_userRank',
        label: L.detailUserRank, scheme: scheme, highlight: true,
      ));
    }

    if (stats.isEmpty) return const SizedBox.shrink();

    // Build row with separators
    final rowChildren = <Widget>[];
    for (var i = 0; i < stats.length; i++) {
      rowChildren.add(Expanded(child: stats[i]));
      if (i < stats.length - 1) {
        rowChildren.add(VerticalDivider(
          width: 1, thickness: 1,
          color: scheme.outlineVariant.withValues(alpha: 0.5),
        ));
      }
    }

    // Global plays and your plays share one Material You bubble.
    return Padding(
      padding: const EdgeInsets.fromLTRB(16, 8, 16, 8),
      child: Container(
        padding: const EdgeInsets.symmetric(vertical: 6),
        decoration: BoxDecoration(
          color: scheme.primaryContainer.withValues(alpha: 0.55),
          borderRadius: const BorderRadius.only(topLeft: Radius.circular(32), bottomRight: Radius.circular(32), topRight: Radius.circular(14), bottomLeft: Radius.circular(14)),
        ),
        child: IntrinsicHeight(
          child: Row(children: rowChildren),
        ),
      ),
    );
  }

  // ── Tags ────────────────────────────────────────────────────────────────────

  Widget _buildTags(ColorScheme scheme) {
    final tags = _tags();
    return Padding(
      padding: const EdgeInsets.fromLTRB(16, 10, 16, 10),
      child: Wrap(
        spacing: 8, runSpacing: 8,
        children: tags.map((t) {
          final name = (t['name'] ?? '').toString();
          // Reuses the app's real M3 chip (shape-morph + state layer);
          // "selected" just picks its rounder, tonal look — it isn't
          // interactive here since there is nothing to toggle.
          return M3Chip(
            label: Text(name, style: const TextStyle(fontSize: 12, fontWeight: FontWeight.w700)),
            selected: true,
            visualDensity: VisualDensity.compact,
          );
        }).toList(),
      ),
    );
  }

  // ── Bio ─────────────────────────────────────────────────────────────────────

  // Fetch a 30s Deezer preview URL for the current track.
  Future<void> _fetchDeezerPreview() async {
    if (_name.isEmpty) return;
    if (mounted) setState(() => _previewLoading = true);
    try {
      final q   = Uri.encodeComponent('$_name $_artist');
      final uri = Uri.parse('https://api.deezer.com/search?q=$q&limit=5');
      final res = await ApiHttp.get(uri).timeout(const Duration(seconds: 6));
      if (res.statusCode == 200) {
        final data   = jsonDecode(res.body) as Map<String, dynamic>;
        final tracks = (data['data'] as List?)?.cast<Map<String, dynamic>>();
        if (tracks != null) {
          for (final t in tracks) {
            final url = t['preview'] as String? ?? '';
            if (url.isNotEmpty) {
              if (mounted) setState(() { _previewUrl = url; _previewLoading = false; });
              return;
            }
          }
        }
      }
    } catch (_) {}
    if (mounted) setState(() => _previewLoading = false);
  }


  // Toggle play / pause for the Deezer 30s preview clip.
  Future<void> _togglePreview() async {
    if (_previewUrl == null) return;
    _haptic(_HapticImpact.medium);

    if (_isPlaying) {
      await _audioPlayer?.pause();
      if (mounted) setState(() => _isPlaying = false);
      return;
    }

    // Create player once, reuse afterwards.
    if (_audioPlayer == null) {
      _audioPlayer = AudioPlayer();

      _audioPlayer!.onDurationChanged.listen((d) {
        if (mounted) setState(() => _previewDur = d);
      });
      _audioPlayer!.onPositionChanged.listen((pos) {
        if (mounted) {
          setState(() {
          final total = _previewDur.inMilliseconds;
          _previewPos = total > 0 ? pos.inMilliseconds / total : 0.0;
        });
        }
      });
      _audioPlayer!.onPlayerComplete.listen((_) {
        if (mounted) setState(() { _isPlaying = false; });
      });
    }

    await _audioPlayer!.play(UrlSource(_previewUrl!));
    if (mounted) setState(() => _isPlaying = true);
  }

  // In-app 30s preview player — shown just above the biography for tracks.
  Widget _buildPreviewPlayer(ColorScheme scheme) => const SizedBox.shrink();

  String _bioUrl() => _bioFromWiki ? _wiki!.url : _lfmBioUrl();

  String _lfmBioUrl() {
    final n = Uri.encodeComponent(_name), a = Uri.encodeComponent(_artist);
    return switch (widget.type) {
      'artists' => 'https://www.last.fm/music/$n',
      'albums'  => 'https://www.last.fm/music/$a/$n',
      _         => 'https://www.last.fm/music/$a/_/$n',
    };
  }

  Widget _buildBio(ColorScheme scheme) {
    final text = Theme.of(context).textTheme;
    final bio  = _showTranslated && _translatedBio.isNotEmpty ? _translatedBio : _bio();
    const maxChars  = 280;

    return Padding(
      padding: const EdgeInsets.fromLTRB(16, 16, 16, 0),
      child: _AccentCard(scheme: scheme, shape: 0, child: Column(
        crossAxisAlignment: CrossAxisAlignment.start,
        children: [
          Row(
            mainAxisAlignment: MainAxisAlignment.spaceBetween,
            children: [
              Text(L.detailBiography,
                  style: text.titleMedium?.copyWith(fontWeight: FontWeight.w800, color: scheme.onPrimaryContainer)),
              Row(mainAxisSize: MainAxisSize.min, children: [
                M3TonalButton(
                  height: 36,
                  radius: BorderRadius.circular(18),
                  color: scheme.primary,
                  padding: const EdgeInsets.symmetric(horizontal: 10),
                  onTap: () => _openBioUrl(_bioUrl()),
                  child: Icon(Icons.open_in_new_rounded,
                      size: 18, color: scheme.onPrimary),
                ),
                const SizedBox(width: 8),
              _translating
                  ? const SizedBox(width: 28, height: 28, child: M3Spinner())
                  : GestureDetector(
                      onLongPress: _pickTranslationLanguage,
                      child: M3TonalButton(
                        height: 36,
                        radius: BorderRadius.circular(18),
                        // translated = vivid accent, original = calm color
                        color: scheme.primary,
                        padding: const EdgeInsets.symmetric(horizontal: 14),
                        onTap: _toggleTranslate,
                        child: M3Switcher(
                          duration: M3Motion.effectsDefaultDuration,
                          child: Row(
                            key: ValueKey(_showTranslated),
                            mainAxisSize: MainAxisSize.min,
                            children: [
                              Icon(
                                _showTranslated
                                    ? Icons.undo_rounded
                                    : Icons.translate_rounded,
                                size: 16,
                                color: scheme.onPrimary,
                              ),
                              const SizedBox(width: 6),
                              Text(
                                _showTranslated
                                    ? L.detailShowOriginal
                                    : L.detailTranslate,
                                style: TextStyle(
                                  fontSize: 12,
                                  fontWeight: FontWeight.w700,
                                  color: scheme.onPrimary,
                                ),
                              ),
                            ],
                          ),
                        ),
                      ),
                    ),
              ]),
            ],
          ),
          const SizedBox(height: 8),

          // Animated expand/collapse (blur cross-fade when the text changes)
          _BlurSwap(child: KeyedSubtree(
            key: ValueKey('bio-${_showTranslated && _translatedBio.isNotEmpty}-${bio.hashCode}'),
            child: AnimatedCrossFade(
            duration: const Duration(milliseconds: 320),
            sizeCurve: Curves.easeInOutCubic,
            alignment: Alignment.topCenter,
            crossFadeState: _bioExpanded ? CrossFadeState.showSecond : CrossFadeState.showFirst,
            firstChild: SizedBox(width: double.infinity, child: _linkifiedText(
              bio.length > maxChars ? '${bio.substring(0, maxChars)}…' : bio,
              text.bodyMedium?.copyWith(color: scheme.onPrimaryContainer, height: 1.55),
              scheme.primary,
            )),
            secondChild: SizedBox(width: double.infinity, child: _linkifiedText(
              bio,
              text.bodyMedium?.copyWith(color: scheme.onPrimaryContainer, height: 1.55),
              scheme.primary,
            )),
          ))),
          const SizedBox(height: 10),
          Wrap(
            spacing: 8, runSpacing: 8,
            children: [
              if (bio.length > maxChars)
                _M3Pill(
                  scheme: scheme,
                  strong: true,
                  icon: _bioExpanded ? Icons.expand_less_rounded : Icons.expand_more_rounded,
                  label: _bioExpanded ? L.detailBioReadLess : L.detailBioReadMore,
                  onTap: () => setState(() => _bioExpanded = !_bioExpanded),
                ),
            ],
          ),
          const SizedBox(height: 4),
          Text(
            _bioFromWiki
                ? (_showTranslated ? tx('bio_src_wiki_orig') : tx('bio_src_wiki'))
                : (_showTranslated
                    ? tx('ui_original_text_last_fm_')
                    : tx('ui_source_last_fm')),
            style: text.bodySmall?.copyWith(
              color: scheme.onPrimaryContainer.withValues(alpha: 0.7),
              fontSize: 11,
            ),
          ),
          const SizedBox(height: 4),
        ],
      )),
    );
  }

  // ── Top tracks (artist view) ────────────────────────────────────────────────

  // Artist tracks: swipe left / right between "popular" and "recent".
  List<RecentTrack> _recentTracks = [];
  int _trkTab = 0;

  void _setTrkTab(int i) {
    if (i == _trkTab || i < 0 || i > 1) return;
    HapticFeedback.selectionClick();
    setState(() => _trkTab = i);
  }

  Widget _trackTile(ColorScheme scheme, int i, {
    required String name, required String sub, required String trailing,
    required String image, double? frac, required VoidCallback onTap,
    required Future<String> Function() resolver,
  }) {
    final text = Theme.of(context).textTheme;
    return _FadeSlideIn(
      delay: Duration(milliseconds: i * 45),
      child: Padding(
        padding: const EdgeInsets.only(bottom: 8),
        child: Material(
          color: scheme.surface.withValues(alpha: 0.55),
          shape: RoundedRectangleBorder(borderRadius: BorderRadius.circular(20)),
          clipBehavior: Clip.antiAlias,
          child: M3InkWell(
            onTap: onTap,
            child: Padding(
              padding: const EdgeInsets.fromLTRB(10, 8, 12, 8),
              child: Row(children: [
                SizedBox(
                  width: 22,
                  child: Text('${i + 1}', textAlign: TextAlign.center,
                      style: text.labelLarge?.copyWith(
                          color: scheme.primary, fontWeight: FontWeight.w800)),
                ),
                const SizedBox(width: 8),
                _SmartImage(size: 48, borderRadius: 14, initialUrl: image, resolver: resolver),
                const SizedBox(width: 12),
                Expanded(
                  child: Column(crossAxisAlignment: CrossAxisAlignment.start, children: [
                    Text(name, maxLines: 1, overflow: TextOverflow.ellipsis,
                        style: text.bodyMedium?.copyWith(fontWeight: FontWeight.w700)),
                    if (sub.isNotEmpty)
                      Text(sub, maxLines: 1, overflow: TextOverflow.ellipsis,
                          style: text.bodySmall?.copyWith(color: scheme.onSurfaceVariant)),
                    if (frac != null) ...[
                      const SizedBox(height: 5),
                      ClipRRect(
                        borderRadius: BorderRadius.circular(3),
                        child: TweenAnimationBuilder<double>(
                          tween: Tween(begin: 0, end: frac.clamp(0.0, 1.0)),
                          duration: Duration(milliseconds: 700 + i * 70),
                          curve: Curves.easeOutCubic,
                          builder: (_, v, _) => M3LinearProgress(
                            value: v, minHeight: 4,
                            color: scheme.primary,
                            backgroundColor: scheme.primary.withValues(alpha: 0.15),
                          ),
                        ),
                      ),
                    ],
                  ]),
                ),
                const SizedBox(width: 10),
                Text(trailing, style: text.labelMedium?.copyWith(
                    color: scheme.primary, fontWeight: FontWeight.w800)),
              ]),
            ),
          ),
        ),
      ),
    );
  }

  Widget _buildTopTracks(ColorScheme scheme) {
    final text = Theme.of(context).textTheme;

    // Popular: strictly by play count, highest first.
    int plays(dynamic t) =>
        int.tryParse((t['playcount'] ?? t['listeners'] ?? '0').toString()) ?? 0;
    final popular = [..._topTracks]..sort((a, b) => plays(b).compareTo(plays(a)));
    final maxPlay = popular.isEmpty ? 0 : plays(popular.first);

    final tiles = <Widget>[];
    if (_trkTab == 0) {
      for (final (i, t) in popular.take(10).indexed) {
        final tName = (t['name'] ?? '').toString();
        final raw   = _extractImage(t['image']);
        tiles.add(_trackTile(scheme, i,
          name: tName,
          sub: _name,
          trailing: _fmt(plays(t)),
          image: raw,
          frac: maxPlay > 0 ? plays(t) / maxPlay : 0,
          resolver: () => ImageService.resolveTrack(tName, _name,
              lastfmUrl: raw.isNotEmpty ? raw : null),
          onTap: () {
            final item = Map<String, dynamic>.from(t as Map);
            item['artist'] ??= {'name': _name};
            Navigator.pop(context);
            showDetailSheet(context, item, 'tracks', widget.service);
          },
        ));
      }
    } else {
      for (final (i, t) in _recentTracks.indexed) {
        tiles.add(_trackTile(scheme, i,
          name: t.name,
          sub: t.album,
          trailing: t.date,
          image: t.image,
          resolver: () async => t.image,
          onTap: () {
            Navigator.pop(context);
            showDetailSheet(context, {
              'name': t.name, 'artist': {'name': _name}, 'album': {'title': t.album},
            }, 'tracks', widget.service);
          },
        ));
      }
    }
    if (tiles.isEmpty) {
      tiles.add(Padding(
        padding: const EdgeInsets.symmetric(vertical: 18),
        child: Center(
          child: _trkTab == 1 && _recentTracks.isEmpty && _topTracks.isNotEmpty
              ? const M3LoadingIndicator(size: 36)
              : Text('—', style: text.bodyMedium?.copyWith(color: scheme.onSurfaceVariant)),
        ),
      ));
    }

    return Padding(
      padding: const EdgeInsets.fromLTRB(16, 16, 16, 0),
      child: _AccentCard(
        scheme: scheme, soft: true, shape: 2,
        child: GestureDetector(
          behavior: HitTestBehavior.opaque,
          onHorizontalDragEnd: (d) {
            final v = d.primaryVelocity ?? 0;
            if (v < -250) _setTrkTab(1);   // swipe left  -> recent
            if (v >  250) _setTrkTab(0);   // swipe right -> popular
          },
          child: Column(crossAxisAlignment: CrossAxisAlignment.start, children: [
            Text(L.detailTopTracks,
                style: text.titleMedium?.copyWith(fontWeight: FontWeight.w800)),
            const SizedBox(height: 12),
            // Same Material You switch as the other tabs of the app.
            M3SegmentedButton<int>(
              segments: [
                ButtonSegment<int>(value: 0, label: Text(tx('art_popular'))),
                ButtonSegment<int>(value: 1, label: Text(tx('art_recent'))),
              ],
              selected: {_trkTab},
              onSelectionChanged: (v) => _setTrkTab(v.first),
            ),
            const SizedBox(height: 14),
            AnimatedSize(
              duration: const Duration(milliseconds: 250),
              curve: Curves.easeOutCubic,
              alignment: Alignment.topCenter,
              child: AnimatedSwitcher(
                duration: const Duration(milliseconds: 260),
                layoutBuilder: (cur, prev) => Stack(
                  alignment: Alignment.topCenter,
                  children: [
                    for (final p in prev) Positioned(top: 0, left: 0, right: 0, child: p),
                    ?cur,
                  ],
                ),
                transitionBuilder: (c, a) => FadeTransition(
                  opacity: a,
                  child: SlideTransition(
                    position: Tween<Offset>(
                      begin: Offset(_trkTab == 1 ? 0.12 : -0.12, 0),
                      end: Offset.zero,
                    ).animate(a),
                    child: c,
                  ),
                ),
                child: Column(
                  key: ValueKey('trk_$_trkTab${_recentTracks.length}'),
                  children: tiles,
                ),
              ),
            ),
          ]),
        ),
      ),
    );
  }

  Widget _buildTopAlbums(ColorScheme scheme) {
    final text   = Theme.of(context).textTheme;

    return Padding(
      padding: const EdgeInsets.fromLTRB(16, 16, 16, 0),
      child: _AccentCard(scheme: scheme, soft: true, shape: 0, child: Column(
        crossAxisAlignment: CrossAxisAlignment.start,
        children: [
          Text(L.detailTopAlbums,
              style: text.titleMedium?.copyWith(fontWeight: FontWeight.w800)),
          const SizedBox(height: 12),
          LayoutBuilder(builder: (ctx, box) {
            final cols = (box.maxWidth / 110).floor().clamp(4, 8);
            final albums = _topAlbums.take(cols * 2).toList();
            return GridView.builder(
              shrinkWrap: true,
              physics: const NeverScrollableScrollPhysics(),
              gridDelegate: SliverGridDelegateWithFixedCrossAxisCount(
                crossAxisCount: cols, mainAxisSpacing: 10,
                crossAxisSpacing: 10, childAspectRatio: 0.75,
              ),
              itemCount: albums.length,
              itemBuilder: (_, i) {
              final a      = albums[i];
              final aName  = (a['name'] ?? '').toString();
              final imgUrl = _extractImage(a['image']);

              return _FadeSlideIn(
                delay: Duration(milliseconds: i * 40),
                child: GestureDetector(
                  onTap: () {
                    final item = Map<String, dynamic>.from(a);
                    item['artist'] ??= {'name': _name};
                    Navigator.pop(context);
                    showDetailSheet(context, item, 'albums', widget.service);
                  },
                  child: Column(
                    crossAxisAlignment: CrossAxisAlignment.start,
                    children: [
                      ClipRRect(
                        borderRadius: AppRadius.smR,
                        child: AspectRatio(
                          aspectRatio: 1,
                          child: _SmartImage(
                            size: 80, borderRadius: 8, initialUrl: imgUrl,
                            resolver: () => ImageService.resolveAlbum(
                              aName, _name,
                              lastfmUrl: imgUrl.isNotEmpty ? imgUrl : null),
                          ),
                        ),
                      ),
                      const SizedBox(height: 4),
                      Text(aName, maxLines: 2, overflow: TextOverflow.ellipsis,
                          style: text.labelSmall?.copyWith(fontWeight: FontWeight.w600)),
                    ],
                  ),
                ),
              );
            },
              );
          }),
          const SizedBox(height: 16),
        ],
      )),
    );
  }

  // ── Album tracklist ─────────────────────────────────────────────────────────

  Widget _buildTracklist(ColorScheme scheme) {
    final text   = Theme.of(context).textTheme;
    final tracks = _tracklist;

    return Padding(
      padding: const EdgeInsets.fromLTRB(16, 16, 16, 0),
      child: _AccentCard(scheme: scheme, soft: true, shape: 1, child: Column(
        crossAxisAlignment: CrossAxisAlignment.start,
        children: [
          Text(L.detailTracklist,
              style: text.titleMedium?.copyWith(fontWeight: FontWeight.w800)),
          const SizedBox(height: 8),
          ...tracks.asMap().entries.map((e) {
            final i      = e.key;
            final t      = e.value;
            final tName  = (t['name'] ?? '').toString();
            final dur    = int.tryParse((t['duration'] ?? '0').toString()) ?? 0;
            final durStr = dur > 0
                ? '${dur ~/ 60}:${(dur % 60).toString().padLeft(2, '0')}' : '';

            return _FadeSlideIn(
              delay: Duration(milliseconds: i * 40),
              child: ListTile(
                contentPadding: EdgeInsets.zero,
                leading: SizedBox(
                  width: 28,
                  child: Text('${i + 1}', textAlign: TextAlign.center,
                      style: text.bodySmall?.copyWith(color: scheme.onSurfaceVariant)),
                ),
                title: Text(tName, maxLines: 1, overflow: TextOverflow.ellipsis,
                    style: text.bodyMedium?.copyWith(fontWeight: FontWeight.w500)),
                trailing: Text(durStr,
                    style: text.bodySmall?.copyWith(color: scheme.onSurfaceVariant)),
                dense: true,
                onTap: () {
                  final trackItem = Map<String, dynamic>.from(t);
                  trackItem['artist'] ??= {'name': _name};
                  Navigator.pop(context);
                  showDetailSheet(context, trackItem, 'tracks', widget.service);
                },
              ),
            );
          }),
          const SizedBox(height: 8),
        ],
      )),
    );
  }

  // ── Track extra info ────────────────────────────────────────────────────────

  // Opens the album's own detail sheet (same page as tapping it anywhere
  // else in the app) — not the fullscreen 3D card, not the Last.fm page.
  void _openAlbumPoster(String album) {
    _haptic(_HapticImpact.light);
    showDetailSheet(context, {
      'name':   album,
      'artist': {'name': _artist, '#text': _artist},
    }, 'albums', widget.service);
  }

  Widget _buildTrackExtra(ColorScheme scheme) {
    final text   = Theme.of(context).textTheme;
    final album  = (_info?['album']?['title'] ?? '').toString();
    final dur    = int.tryParse((_info?['duration'] ?? '0').toString()) ?? 0;
    final durStr = dur > 0
        ? '${dur ~/ 60000}:${((dur % 60000) ~/ 1000).toString().padLeft(2, '0')}' : '';

    if (album.isEmpty && durStr.isEmpty) return const SizedBox.shrink();

    Widget cell(String label, String value, {VoidCallback? onTap}) => Expanded(
      child: M3InkWell(
        onTap: onTap,
        borderRadius: AppRadius.xlR,
        child: Padding(
          padding: const EdgeInsets.symmetric(horizontal: 16, vertical: 10),
          child: Column(
            crossAxisAlignment: CrossAxisAlignment.start,
            mainAxisSize: MainAxisSize.min,
            children: [
              Text(label, style: text.labelMedium?.copyWith(color: scheme.onPrimaryContainer.withValues(alpha: 0.8))),
              const SizedBox(height: 2),
              Row(mainAxisSize: MainAxisSize.min, children: [
                Flexible(child: Text(value, overflow: TextOverflow.ellipsis,
                    style: text.titleSmall?.copyWith(
                        fontWeight: FontWeight.w700,
                        color: scheme.primary))),
                if (onTap != null) ...[
                  const SizedBox(width: 4),
                  Icon(Icons.chevron_right_rounded, size: 16, color: scheme.primary),
                ],
              ]),
            ],
          ),
        ),
      ),
    );

    return Padding(
      padding: const EdgeInsets.fromLTRB(16, 12, 16, 0),
      child: Container(
        decoration: BoxDecoration(
          color: scheme.primaryContainer.withValues(alpha: 0.55),
          borderRadius: const BorderRadius.only(topLeft: Radius.circular(14), bottomRight: Radius.circular(14), topRight: Radius.circular(32), bottomLeft: Radius.circular(32)),
        ),
        child: IntrinsicHeight(
          child: Row(children: [
            if (album.isNotEmpty)
              cell(L.detailAlbumLabel, album, onTap: () => _openAlbumPoster(album)),
            if (album.isNotEmpty && durStr.isNotEmpty)
              VerticalDivider(width: 1, thickness: 1,
                  color: scheme.outlineVariant.withValues(alpha: 0.5)),
            if (durStr.isNotEmpty) cell(L.detailDuration, durStr),
          ]),
        ),
      ),
    );
  }

  // ── Shoutbox ───────────────────────────────────────────────────────────────
  // Last.fm's shoutbox (comments under a track/artist/album). The public
  // API only exposes a READ method (*.getShouts) — there is no official
  // way to post a comment through the API, so "reply" opens the real
  // Last.fm page in the browser instead of posting in-app.
  Future<void> _openShoutbox() async {
    final uri = Uri.tryParse(_shoutboxUrl());
    if (uri == null) return;
    if (await canLaunchUrl(uri)) await launchUrl(uri, mode: LaunchMode.externalApplication);
  }

  // Builds the real Last.fm URL for this item's shoutbox. Last.fm removed
  // every shoutbox API method (read AND write) in their 2016 relaunch, so
  // this card can't show the actual comments in-app — it just opens the
  // real page where the person can read/post them.
  String _shoutboxUrl() {
    String enc(String s) => Uri.encodeComponent(s).replaceAll('%20', '+');
    switch (widget.type) {
      case 'artists':
        return 'https://www.last.fm/music/${enc(_name)}/+shoutbox';
      case 'albums':
        return 'https://www.last.fm/music/${enc(_artist)}/${enc(_name)}/+shoutbox';
      case 'tracks':
      default:
        return 'https://www.last.fm/music/${enc(_artist)}/_/${enc(_name)}/+shoutbox';
    }
  }

  Widget _buildShoutbox(ColorScheme scheme) {
    final text = Theme.of(context).textTheme;
    return Container(
      margin: const EdgeInsets.fromLTRB(20, 8, 20, 0),
      padding: const EdgeInsets.all(16),
      decoration: BoxDecoration(
        color: scheme.primaryContainer.withValues(alpha: 0.55),
        borderRadius: const BorderRadius.only(topLeft: Radius.circular(32), bottomRight: Radius.circular(32), topRight: Radius.circular(14), bottomLeft: Radius.circular(14)),
      ),
      child: Row(
        children: [
          Icon(Icons.forum_rounded, size: 20, color: scheme.primary),
          const SizedBox(width: 12),
          Expanded(
            child: Text(L.detailShoutbox,
                style: text.titleSmall?.copyWith(fontWeight: FontWeight.w700)),
          ),
          _M3Pill(
            scheme: scheme,
            filled: true,
            icon: Icons.open_in_new_rounded,
            label: L.detailShoutboxReply,
            onTap: _openShoutbox,
          ),
        ],
      ),
    );
  }



  // ── Lyrics ──────────────────────────────────────────────────────────────────
  Widget _buildLyrics(ColorScheme scheme) {
    final text     = Theme.of(context).textTheme;
    const maxChars = 320;

    return Padding(
      padding: const EdgeInsets.fromLTRB(16, 16, 16, 0),
      child: _AccentCard(scheme: scheme, shape: 1, child: Column(
        crossAxisAlignment: CrossAxisAlignment.start,
        children: [
          Row(
            mainAxisAlignment: MainAxisAlignment.spaceBetween,
            children: [
              Text(L.detailLyrics,
                  style: text.titleMedium?.copyWith(fontWeight: FontWeight.w800, color: scheme.onPrimaryContainer)),
              if (_lyrics.isNotEmpty)
                IconButton(
                  icon: Icon(Icons.copy_rounded, size: 18, color: scheme.onPrimaryContainer),
                  tooltip: L.detailCopyLyrics,
                  visualDensity: VisualDensity.compact,
                  onPressed: () {
                    Clipboard.setData(ClipboardData(text: _lyrics));
                    showAppSnackBar(context, 
                      SnackBar(content: Text(L.detailLyricsCopied)),
                    );
                  },
                ),
            ],
          ),
          const SizedBox(height: 8),
          _BlurSwap(child: _loadingLyrics
            ? const Center(key: ValueKey('ly-load'), child: Padding(
                padding: EdgeInsets.symmetric(vertical: 16),
                child: M3Spinner(),
              ))
            : _lyrics.isEmpty
              ? Text(L.detailLyricsNotFound, key: const ValueKey('ly-none'),
                  style: text.bodyMedium?.copyWith(color: scheme.onPrimaryContainer))
              : Column(key: const ValueKey('ly-text'),
                  crossAxisAlignment: CrossAxisAlignment.start,
                  children: [
            AnimatedCrossFade(
              duration: const Duration(milliseconds: 320),
              sizeCurve: Curves.easeInOutCubic,
              alignment: Alignment.topCenter,
              crossFadeState: _lyricsExpanded ? CrossFadeState.showSecond : CrossFadeState.showFirst,
              firstChild: SizedBox(width: double.infinity, child: Text(
                  _lyrics.length > maxChars ? '${_lyrics.substring(0, maxChars)}…' : _lyrics,
                  style: text.bodyMedium?.copyWith(color: scheme.onPrimaryContainer, height: 1.6))),
              secondChild: SizedBox(width: double.infinity, child: Text(_lyrics,
                  style: text.bodyMedium?.copyWith(color: scheme.onPrimaryContainer, height: 1.6))),
            ),
            if (_lyrics.length > maxChars) ...[
              const SizedBox(height: 10),
              _M3Pill(
                scheme: scheme,
                strong: true,
                icon: _lyricsExpanded ? Icons.expand_less_rounded : Icons.expand_more_rounded,
                label: _lyricsExpanded ? L.detailBioReadLess : L.detailBioReadMore,
                onTap: () => setState(() => _lyricsExpanded = !_lyricsExpanded),
              ),
            ],
          ]),
          ),
          const SizedBox(height: 4),
        ],
      )),
    );
  }
}

// ── Background image with blur-to-clear fade-in ───────────────────────────────

class _BlurFadeImage extends StatefulWidget {
  final String url;
  final Widget fallback;
  const _BlurFadeImage({super.key, required this.url, required this.fallback});

  @override
  State<_BlurFadeImage> createState() => _BlurFadeImageState();
}

class _BlurFadeImageState extends State<_BlurFadeImage>
    with SingleTickerProviderStateMixin {
  late final AnimationController _ctrl;
  late final Animation<double>   _blur;
  bool _imageLoaded = false;

  @override
  void initState() {
    super.initState();
    // Skip animation if already in Flutter's image cache
    final cached = PaintingBinding.instance.imageCache
        .containsKey(NetworkImage(widget.url));
    _imageLoaded = cached;
    _ctrl = AnimationController(vsync: this, duration: const Duration(milliseconds: 600));
    _blur = Tween<double>(begin: cached ? 0.0 : 16.0, end: 0.0)
        .animate(CurvedAnimation(parent: _ctrl, curve: M3Motion.emphasizedDecelerate));
    if (cached) _ctrl.value = 1.0;
  }

  @override
  void dispose() { _ctrl.dispose(); super.dispose(); }

  void _onLoaded() {
    if (!mounted || _imageLoaded) return;
    setState(() => _imageLoaded = true);
    _ctrl.forward();
  }

  @override
  Widget build(BuildContext context) => SizedBox.expand(
    child: Stack(
      fit: StackFit.expand,
      children: [
        widget.fallback,
        // Loader while the poster loads (upper part of the screen)
        Align(
          alignment: const Alignment(0, -0.55),
          child: IgnorePointer(
            child: AnimatedOpacity(
              opacity: _imageLoaded ? 0.0 : 1.0,
              duration: M3Motion.effectsDefaultDuration,
              child: const M3LoadingIndicator(),
            ),
          ),
        ),
        AnimatedBuilder(
          animation: _blur,
          builder: (_, child) => ImageFiltered(
            imageFilter: ImageFilter.blur(
              sigmaX: _blur.value, sigmaY: _blur.value,
              // mirror avoids edge clipping (dezoom visual bug)
              tileMode: TileMode.mirror,
            ),
            child: child,
          ),
          child: AnimatedOpacity(
            opacity:  _imageLoaded ? 1.0 : 0.0,
            duration: const Duration(milliseconds: 300),
            child: Image.network(
              widget.url,
              fit: BoxFit.cover,
              width:  double.infinity,
              height: double.infinity,
              // loadingBuilder: image stays hidden until fully loaded,
              // preventing the intrinsic-size → BoxFit.cover jump
              loadingBuilder: (_, child, progress) {
                if (progress == null) {
                  WidgetsBinding.instance.addPostFrameCallback((_) => _onLoaded());
                }
                return child;
              },
              errorBuilder: (_, _, _) => const SizedBox.shrink(),
            ),
          ),
        ),
      ],
    ),
  );
}

// ── Fullscreen image viewer ───────────────────────────────────────────────────

// Fullscreen artwork viewer — fixed-size 3D tilt card, drag/tilt/flip.
class _FullscreenImageViewer extends StatefulWidget {
  final String url;
  final String title;
  final String subtitle;
  final String source;
  final String releaseDate;
  final List<(IconData, String)> extra;
  final CardTier tier;
  final int myPlaycount;
  final String previewTrackName;
  final String previewArtistName;
  final String? qrData;         // set only for profile cards
  final String? profileUsername; // set only for profile cards
  // Used to look up Apple Music motion artwork (albums and tracks only).
  final String motionArtist, motionAlbum, motionTrack;
  final bool motionIsArtist; // true: look up the artist's own video
  const _FullscreenImageViewer({
    required this.url,
    this.title = '',
    this.subtitle = '',
    this.source = 'Last.fm',
    this.releaseDate = '',
    this.extra = const [],
    this.tier = CardTier.none,
    this.myPlaycount = 0,
    this.previewTrackName = '',
    this.previewArtistName = '',
    this.qrData,
    this.profileUsername,
    this.motionArtist = '',
    this.motionAlbum = '',
    this.motionTrack = '',
    this.motionIsArtist = false,
  });

  bool get isProfileCard => profileUsername != null && profileUsername!.isNotEmpty;

  @override
  State<_FullscreenImageViewer> createState() => _FullscreenImageViewerState();
}

class _FullscreenImageViewerState extends State<_FullscreenImageViewer>
    with TickerProviderStateMixin {
  Color? _dominant;
  bool   _sharing = false;
  final  _shareKey = GlobalKey();

  // Soft pulsing glow behind the card while a preview is playing — subtle,
  // just enough to notice something's happening.
  late final AnimationController _glowCtrl =
      AnimationController(vsync: this, duration: const Duration(milliseconds: 1400))
        ..repeat(reverse: true);

  // Lightweight 30s preview player, own instance (this viewer has no link
  // back to the detail sheet's player state).
  String?      _previewUrl;
  bool         _previewLoading = false;
  bool         _isPlaying = false;
  AudioPlayer? _player;

  // null = still checking, true/false = checked. The play button only
  // renders once we know a preview actually exists for this track.
  bool? _previewAvailable;

  bool get _canPlay => widget.previewTrackName.isNotEmpty;

  // Colours for every control on the poster: always the artwork's own
  // accent when we have one, so every button on a poster carries a bit of
  // its colour — independent of the app-wide "artwork colour theme" toggle,
  // which only affects the rest of the app.
  ColorScheme _cardScheme(ColorScheme base) =>
      _dominant != null
          ? _artworkScheme(base, _dominant!).scheme
          : ColorScheme.fromSeed(
              seedColor: Colors.blueGrey, brightness: Brightness.dark);

  // Share + close (+ photo/video switch when a video exists) glued together,
  // like the grouped settings items: big outer corners, small inner ones.
  Widget _viewerGroup(ColorScheme s, bool showToggle) {
    final fg = s.onSecondaryContainer;
    BorderRadius r(bool first, bool last) => BorderRadius.horizontal(
        left:  Radius.circular(first ? 22 : 6),
        right: Radius.circular(last  ? 22 : 6));
    Widget btn(Widget icon, VoidCallback? onTap, BorderRadius radius) =>
        M3TonalButton(
          width: 44, height: 44,
          radius: radius,
          padding: EdgeInsets.zero,
          color: s.secondaryContainer,
          colorDuration: const Duration(milliseconds: 600),
          onTap: onTap,
          child: icon,
        );
    return Row(mainAxisSize: MainAxisSize.min, children: [
      btn(Icon(Icons.close_rounded, size: 22, color: fg),
          () => Navigator.pop(context), r(true, false)),
      const SizedBox(width: 3),
      btn(
        _sharing
            ? SizedBox(width: 18, height: 18, child: M3Spinner(color: fg))
            : Icon(Icons.ios_share_rounded, size: 21, color: fg),
        _sharing ? null : _shareCard,
        r(false, !showToggle),
      ),
      AnimatedSize(
        duration: const Duration(milliseconds: 320),
        curve: M3Motion.emphasizedDecelerate,
        alignment: Alignment.centerLeft,
        child: showToggle
            ? Padding(
                padding: const EdgeInsets.only(left: 3),
                child: _FadeIn(
                  child: btn(
                    Icon(_showMotion ? Icons.photo_rounded : Icons.videocam_rounded,
                        color: fg, size: 22),
                    () => setState(() => _showMotion = !_showMotion),
                    r(false, true),
                  ),
                ),
              )
            : const SizedBox.shrink(),
      ),
    ]);
  }

  Widget _viewerBtn(ColorScheme s, Widget icon, VoidCallback? onTap) =>
      M3TonalButton(
        width: 44, height: 44,
        radius: BorderRadius.circular(16),
        padding: EdgeInsets.zero,
        color: s.secondaryContainer,
        colorDuration: const Duration(milliseconds: 600),
        onTap: onTap,
        child: icon,
      );

  // Slow rotation of the play button while music plays.
  late final AnimationController _spinCtrl =
      AnimationController(vsync: this, duration: const Duration(seconds: 9));

  // Material You play button: a circle that morphs into a rotating star
  // (scalloped cookie shape) while the preview plays. Uses the artwork's
  // colour when the "artwork colour theme" option is on.
  Widget _buildPlayButton(ColorScheme base) {
    final s = _cardScheme(base);
    final playing = _isPlaying;
    if (playing && !_spinCtrl.isAnimating) {
      _spinCtrl.repeat();
    } else if (!playing && _spinCtrl.isAnimating) {
      _spinCtrl.stop();
    }
    return GestureDetector(
      onTap: _previewLoading ? null : _togglePlay,
      child: SizedBox(
        width: 84, height: 84,
        child: Stack(alignment: Alignment.center, children: [
          AnimatedBuilder(
            animation: _spinCtrl,
            builder: (_, child) => Transform.rotate(
              angle: _spinCtrl.value * 2 * math.pi, child: child),
            child: AnimatedContainer(
              duration: const Duration(milliseconds: 500),
              curve: Curves.easeInOutCubicEmphasized,
              width: 76, height: 76,
              decoration: ShapeDecoration(
                color: s.primaryContainer,
                shape: M3CookieBorder(lobes: 8, amplitude: playing ? 0.22 : 0.0),
                shadows: [
                  BoxShadow(
                    color: Colors.black.withValues(alpha: 0.35),
                    blurRadius: 14,
                  ),
                ],
              ),
            ),
          ),
          _previewLoading
              ? SizedBox(
                  width: 26, height: 26,
                  child: M3Spinner(color: s.onPrimaryContainer))
              : AnimatedSwitcher(
                  duration: const Duration(milliseconds: 200),
                  child: Icon(
                    playing ? Icons.pause_rounded : Icons.play_arrow_rounded,
                    key: ValueKey(playing),
                    color: s.onPrimaryContainer, size: 34,
                  ),
                ),
        ]),
      ),
    );
  }

  // Apple Music motion artwork (HLS video), null until found.
  String? _motionUrl;
  bool    _motionChecked = false;
  bool    _showMotion    = true;

  bool get _motionWanted =>
      motionArtworkNotifier.value &&
      !ecoModeActiveNotifier.value &&
      MotionArtworkService.supported &&
      widget.motionArtist.isNotEmpty &&
      (widget.motionIsArtist ||
          widget.motionAlbum.isNotEmpty ||
          widget.motionTrack.isNotEmpty);

  Future<void> _loadMotion() async {
    if (!_motionWanted) return;
    final url = widget.motionIsArtist
        ? await MotionArtworkService.findArtist(widget.motionArtist)
        : await MotionArtworkService.find(
            artist: widget.motionArtist,
            album: widget.motionAlbum,
            track: widget.motionTrack,
          );
    if (mounted) setState(() { _motionUrl = url; _motionChecked = true; });
  }

  @override
  void initState() {
    super.initState();
    _loadDominantColor();
    _loadMotion();
    if (_canPlay) _checkPreviewAvailable();
  }

  @override
  void dispose() {
    _player?.dispose();
    _spinCtrl.dispose();
    _glowCtrl.dispose();
    super.dispose();
  }

  // Silent lookup, run once on open, so the play button only shows up when
  // there's actually something to play (no dead button for obscure tracks).
  Future<void> _checkPreviewAvailable() async {
    final url = await _fetchDeezerPreviewUrl();
    if (!mounted) return;
    setState(() { _previewUrl = url; _previewAvailable = url != null; });
  }

  Future<String?> _fetchDeezerPreviewUrl() async {
    try {
      final q   = Uri.encodeComponent('${widget.previewTrackName} ${widget.previewArtistName}');
      final uri = Uri.parse('https://api.deezer.com/search?q=$q&limit=5');
      final res = await ApiHttp.get(uri).timeout(const Duration(seconds: 6));
      if (res.statusCode == 200) {
        final data   = jsonDecode(res.body) as Map<String, dynamic>;
        final tracks = (data['data'] as List?)?.cast<Map<String, dynamic>>() ?? [];
        for (final t in tracks) {
          final u = (t['preview'] as String?) ?? '';
          if (u.isNotEmpty) return u;
        }
      }
    } catch (_) {}
    return null;
  }

  // Same cheap histogram extractor used for the artwork theme; run again
  // here so the card back always gets a color, even if that setting is off.
  Future<void> _loadDominantColor() async {
    try {
      final response = await OfflineImageCache.responseFor(widget.url).timeout(const Duration(seconds: 8));
      if (!mounted || response.statusCode != 200 || response.bodyBytes.isEmpty) return;
      final argb = await _extractDominantColorArgb(response.bodyBytes);
      if (argb != null && mounted) setState(() => _dominant = Color(argb));
    } catch (_) {}
  }

  Future<void> _togglePlay() async {
    if (_previewAvailable != true) return;
    _haptic(_HapticImpact.medium);

    if (_isPlaying) {
      await _player?.pause();
      if (mounted) setState(() => _isPlaying = false);
      return;
    }

    if (_previewUrl == null) {
      if (mounted) setState(() => _previewLoading = true);
      final url = await _fetchDeezerPreviewUrl();
      if (mounted) setState(() { _previewUrl = url; _previewLoading = false; });
      if (_previewUrl == null) return;
    }

    _player ??= AudioPlayer()
      ..onPlayerComplete.listen((_) {
        if (mounted) setState(() { _isPlaying = false; });
      });

    await _player!.play(UrlSource(_previewUrl!));
    if (mounted) setState(() => _isPlaying = true);
  }

  // Shows what tier this item is at and how far to the next one.
  void _showTierInfo() {
    final next = nextPlayThreshold(widget.myPlaycount);
    showModalBottomSheet(
    sheetAnimationStyle: kM3SheetAnimation,
      context: context,
      backgroundColor: Theme.of(context).colorScheme.surfaceContainerHigh,
      shape: const RoundedRectangleBorder(
          borderRadius: BorderRadius.vertical(top: Radius.circular(20))),
      builder: (ctx) => Padding(
        padding: const EdgeInsets.fromLTRB(20, 20, 20, 32),
        child: Column(
          mainAxisSize: MainAxisSize.min,
          crossAxisAlignment: CrossAxisAlignment.start,
          children: [
            ..._sourceRows(ctx),
            if (achievementsEnabledNotifier.value) ...[
            const SizedBox(height: 16),
            Row(children: [
              _AchvTierBadge(tier: widget.tier, size: 48),
              const SizedBox(width: 12),
              Expanded(
                child: Column(
                  crossAxisAlignment: CrossAxisAlignment.start,
                  children: [
                    Text(widget.tier == CardTier.none ? tx('tier_none') : tierLabel(widget.tier),
                        style: const TextStyle(fontSize: 18, fontWeight: FontWeight.w800)),
                    Text('${widget.myPlaycount} ${L.dashScrobbles}',
                        style: TextStyle(color: Theme.of(ctx).colorScheme.onSurfaceVariant, fontSize: 13)),
                  ],
                ),
              ),
            ]),
            if (next != null) ...[
              const SizedBox(height: 16),
              ClipRRect(
                borderRadius: BorderRadius.circular(4),
                child: M3LinearProgress(
                  value: (widget.myPlaycount / next).clamp(0.0, 1.0), minHeight: 6,
                  backgroundColor: Theme.of(ctx).colorScheme.surfaceContainerHighest,
                ),
              ),
              const SizedBox(height: 6),
              Text(tx('ds_tier_next', {'n': '${widget.myPlaycount}', 'next': '$next'}),
                  style: TextStyle(color: Theme.of(ctx).colorScheme.onSurfaceVariant, fontSize: 12)),
            ] else if (widget.tier != CardTier.none) ...[
              const SizedBox(height: 12),
              Text(tx('ds_tier_max'), style: TextStyle(fontWeight: FontWeight.w600)),
            ] else ...[
              const SizedBox(height: 12),
              Text(tx('ds_tier_first', {'n': '${kPlayTierThresholds.first}'}),
                  style: TextStyle(color: Theme.of(ctx).colorScheme.onSurfaceVariant, fontSize: 12)),
            ],
            ],
          ],
        ),
      ),
    );
  }

  // Real platform logo (assets/icons) for each source; sources without a
  // bundled logo (TheAudioDB, MusicBrainz, Wikipedia) keep a generic icon.
  Widget _sourceLogo(String name, Color color) {
    final (asset, fallback) = switch (name) {
      'Last.fm'       => ('assets/icons/lastfm.svg',     Icons.bar_chart_rounded),
      'ListenBrainz'  => ('assets/icons/listenbrainz.svg', Icons.favorite_rounded),
      'MusicBrainz'   => ('assets/icons/musicbrainz.svg', Icons.album_rounded),
      'YouTube Music' => ('assets/icons/ytmusic.svg',    Icons.music_video_rounded),
      'Apple Music' || 'iTunes'
                      => ('assets/icons/applemusic.svg', Icons.music_note_rounded),
      'Spotify'       => ('assets/icons/spotify.svg',    Icons.graphic_eq_rounded),
      'Deezer'        => ('assets/icons/deezer.svg',     Icons.play_circle_outline_rounded),
      _               => ('',                            Icons.image_rounded),
    };
    if (asset.isEmpty) return Icon(fallback, size: 20, color: color);
    return BrandIcon(asset, fallback, size: 20, color: color);
  }

  List<Widget> _sourceRows(BuildContext ctx) {
    final cs = Theme.of(ctx).colorScheme;
    final parts = widget.source.split(' · ');
    final mu = _motionUrl ?? '';
    // The animated cover can come from three places (see MotionArtworkService):
    // YouTube (googlevideo), Spotify Canvas (canvaz.scdn.co) or Apple Music.
    final motionSource = mu.contains('canvaz') || mu.contains('scdn.co')
        ? 'Spotify'
        : (mu.contains('google') || mu.contains('youtube') ? 'YouTube Music' : 'Apple Music');
    final items = <(String, String, String)>[
      (DataSource.lb ? 'ListenBrainz' : 'Last.fm', DataSource.lb ? 'ListenBrainz' : 'Last.fm', tx('src_scrobbles_meta')),
      (parts.last, parts.last, tx('src_artwork')),
      if (_previewAvailable == true)
        ('Deezer', 'Deezer', tx('src_audio_preview')),
      if (mu.isNotEmpty)
        (motionSource, motionSource, tx('src_video_artwork')),
    ];
    return [
      Text(tx('src_title'), style: const TextStyle(fontSize: 18, fontWeight: FontWeight.w800)),
      const SizedBox(height: 8),
      for (final i in items)
        Padding(
          padding: const EdgeInsets.symmetric(vertical: 4),
          child: Row(children: [
            _sourceLogo(i.$1, cs.primary),
            const SizedBox(width: 12),
            Expanded(child: Text(i.$2, style: const TextStyle(fontWeight: FontWeight.w600))),
            Text(i.$3, style: TextStyle(color: cs.onSurfaceVariant, fontSize: 12)),
          ]),
        ),
    ];
  }

  // Renders a clean, non-tilted share card (off-screen) and exports it as
  // a PNG so the image, title, and details stay crisp and readable.
  String? _shareQrPayload; // set only during a profile share, read by the
                            // off-screen _ShareCardArt before capture.

  Future<void> _shareCard() async {
    if (_sharing) return;

    String? qrPayload;
    if (widget.isProfileCard) {
      final choice = await showDialog<String>(
    animationStyle: kM3DialogAnimation,
        context: context,
        builder: (ctx) => AlertDialog(
          title: Text(tx('ui_qr_code')),
          content: Text(tx('ui_add_a_qr_code_to_the_s')),
          actions: [
            TextButton(onPressed: () => Navigator.pop(ctx, 'none'),
                child: Text(tx('ui_no_qr'))),
            TextButton(onPressed: () => Navigator.pop(ctx, 'app'),
                child: Text(tx('ui_to_the_app'))),
            TextButton(onPressed: () => Navigator.pop(ctx, 'web'),
                child: Text(DataSource.lb ? tx('ui_to_last_fm').replaceAll('Last.fm', 'ListenBrainz') : tx('ui_to_last_fm'))),
          ],
        ),
      );
      if (choice == null) return; // dialog dismissed — cancel the share
      if (choice == 'app') qrPayload = QrLinkService.appLink(widget.profileUsername!);
      if (choice == 'web') qrPayload = QrLinkService.webLink(widget.profileUsername!);
    }

    if (!mounted) return;
    setState(() { _sharing = true; _shareQrPayload = qrPayload; });
    try {
      if (!mounted) return;
      await precacheImage(NetworkImage(widget.url), context);
      // Extra frame so the off-screen card re-renders with the QR choice
      // before we capture it.
      await Future.delayed(const Duration(milliseconds: 100));
      final rb = _shareKey.currentContext?.findRenderObject() as RenderRepaintBoundary?;
      if (rb == null) return;
      final img   = await rb.toImage(pixelRatio: 3.0);
      final bytes = await img.toByteData(format: ui.ImageByteFormat.png);
      img.dispose();
      if (bytes == null) return;
      final safe = widget.title.isEmpty
          ? 'artwork' : widget.title.replaceAll(RegExp(r'[^\w]+'), '_');
      if (mounted) _haptic(_HapticImpact.light);
      await AppShare.shareBytes('laststats_$safe.png', bytes.buffer.asUint8List());
    } catch (_) {
      // Network or render failure: fail silently, nothing to share.
    } finally {
      if (mounted) setState(() => _sharing = false);
    }
  }

  @override
  Widget build(BuildContext context) {
    final topPad = MediaQuery.of(context).padding.top;
    final size   = MediaQuery.of(context).size;
    final cardW  = math.min(size.width * 0.8, 340.0);
    final cardH  = math.min(size.height * 0.62, cardW * 1.35);
    final isDark = Theme.of(context).brightness == Brightness.dark;
    final cs     = Theme.of(context).colorScheme;
    // Themed edge colour (tinted surface) instead of pure black / white.
    final edge   = isDark ? Color.lerp(cs.surface, Colors.black, 0.6)! : cs.surface;

    return Scaffold(
      backgroundColor: edge,
      body: Stack(
        fit: StackFit.expand,
        children: [
          // Blurred artwork background, faded to dark or light depending
          // on the app theme, instead of a flat black backdrop.
          Positioned.fill(
            child: ImageFiltered(
              imageFilter: ImageFilter.blur(sigmaX: 50, sigmaY: 50, tileMode: TileMode.mirror),
              child: Image.network(
                widget.url, fit: BoxFit.cover,
                errorBuilder: (_, _, _) => ColoredBox(color: edge),
              ),
            ),
          ),
          Positioned.fill(
            child: DecoratedBox(
              decoration: BoxDecoration(
                gradient: RadialGradient(
                  radius: 1.2,
                  colors: [Colors.transparent, edge.withValues(alpha: 0.93)],
                ),
              ),
            ),
          ),
          GestureDetector(
            onTap: () => Navigator.pop(context),
            behavior: HitTestBehavior.opaque,
            child: Center(
              child: Stack(alignment: Alignment.center, children: [
                // Soft pulsing glow behind the card, only while playing.
                AnimatedBuilder(
                  animation: _glowCtrl,
                  builder: (context, _) {
                    final pulse = 0.85 + _glowCtrl.value * 0.15;
                    return AnimatedOpacity(
                      opacity: _isPlaying ? 1.0 : 0.0,
                      duration: const Duration(milliseconds: 300),
                      child: Transform.scale(
                        scale: pulse,
                        child: Container(
                          width: cardW * 0.9, height: cardH * 0.9,
                          decoration: BoxDecoration(
                            shape: BoxShape.circle,
                            boxShadow: [
                              BoxShadow(
                                color: (_dominant ?? Colors.white).withValues(alpha: 0.35),
                                blurRadius: 60, spreadRadius: 10,
                              ),
                            ],
                          ),
                        ),
                      ),
                    );
                  },
                ),
                // Stop taps on the card itself from bubbling to the
                // dismiss-on-tap background behind it.
                GestureDetector(
                  onTap: () {},
                  child: Tilt3DCard(
                    showTierChip: false,
                    width: cardW,
                    height: cardH,
                    tier: widget.tier,
                    front: Stack(
                      fit: StackFit.expand,
                      children: [
                        Image.network(
                          widget.url, fit: BoxFit.cover,
                          errorBuilder: (_, _, _) => const ColoredBox(
                            color: Colors.black26,
                            child: Icon(Icons.broken_image_rounded,
                                color: Colors.white54, size: 64),
                          ),
                        ),
                        // Animated cover fades in over the static one.
                        if (_motionUrl != null && _showMotion)
                          MotionArtworkVideo(
                            url: _motionUrl!,
                            onFailed: () { if (mounted) setState(() => _motionUrl = null); }),
                      ],
                    ),
                    back: _CardBack(
                      title: widget.title,
                      subtitle: widget.subtitle,
                      source: widget.source,
                      releaseDate: widget.releaseDate,
                      extra: widget.extra,
                      dominant: _dominant,
                      qrData: widget.qrData,
                    ),
                  ),
                ),
              ]),
            ),
          ),

          // Off-screen clean render used for the share export — positioned
          // way outside the viewport so it still lays out and paints
          // (needed for RepaintBoundary.toImage) without ever being seen.
          Positioned(
            left: -9999, top: -9999,
            child: RepaintBoundary(
              key: _shareKey,
              child: _ShareCardArt(
                url: widget.url, title: widget.title, subtitle: widget.subtitle,
                releaseDate: widget.releaseDate, source: widget.source,
                extra: widget.extra, qrData: _shareQrPayload,
              ),
            ),
          ),

          // Share / close (+ video switch): connected Material You group.
          Positioned(
            top: topPad + 8, left: 12,
            child: _viewerGroup(
              _cardScheme(Theme.of(context).colorScheme),
              _motionWanted && _motionChecked && _motionUrl != null,
            ),
          ),

          Positioned(
            top: topPad + 8, right: 12,
            child: _viewerBtn(
              _cardScheme(Theme.of(context).colorScheme),
              Icon(Icons.info_outline_rounded, size: 22,
                  color: _cardScheme(Theme.of(context).colorScheme).onSecondaryContainer),
              _showTierInfo,
            ),
          ),

          // Play button — bottom center, only once a preview is confirmed
          // available. A thick progress ring wraps around it (same idea as
          // before, just heavier stroke) instead of a separate bar.
          if (_previewAvailable == true)
            Positioned(
              left: 0, right: 0,
              bottom: MediaQuery.of(context).padding.bottom + 24,
              child: Center(
                child: _buildPlayButton(Theme.of(context).colorScheme),
              ),
            ),
        ],
      ),
    );
  }
}

// Clean, flat, non-tilted card used only for the share export image.
class _ShareCardArt extends StatefulWidget {
  final String url, title, subtitle, releaseDate, source;
  final List<(IconData, String)> extra;
  final String? qrData; // when set, the card is taller and shows a QR block
  const _ShareCardArt({
    required this.url, required this.title, required this.subtitle,
    required this.releaseDate, required this.source, required this.extra,
    this.qrData,
  });

  @override
  State<_ShareCardArt> createState() => _ShareCardArtState();
}

class _ShareCardArtState extends State<_ShareCardArt> {
  Color _tint = const Color(0xFF222222); // cover's dominant color, once known

  @override
  void initState() {
    super.initState();
    _loadTint();
  }

  @override
  void didUpdateWidget(covariant _ShareCardArt old) {
    super.didUpdateWidget(old);
    if (old.url != widget.url) _loadTint();
  }

  Future<void> _loadTint() async {
    if (widget.url.isEmpty) return;
    try {
      final res = await OfflineImageCache.responseFor(widget.url).timeout(const Duration(seconds: 8));
      if (res.statusCode != 200 || res.bodyBytes.isEmpty) return;
      final argb = await _extractDominantColorArgb(res.bodyBytes);
      if (argb != null && mounted) setState(() => _tint = Color(argb));
    } catch (_) {}
  }

  @override
  Widget build(BuildContext context) {
    final url = widget.url, title = widget.title, subtitle = widget.subtitle;
    final releaseDate = widget.releaseDate, source = widget.source, extra = widget.extra;
    final qrData = widget.qrData;
    final hasQr = qrData != null && qrData.isNotEmpty;

    // Text goes black or white depending on the gradient color behind it.
    final light = _tint.computeLuminance() > 0.5;
    final fg   = light ? Colors.black87 : Colors.white;
    final fg2  = light ? Colors.black.withValues(alpha: 0.72) : Colors.white70;
    final fg3  = light ? Colors.black.withValues(alpha: 0.55) : Colors.white60;

    // No leading icon: every line starts at the same left edge.
    Widget tag(IconData icon, String text) =>
        Text(text, style: TextStyle(color: fg2, fontSize: 15, fontWeight: FontWeight.w600));

    // The user's own font (and not the default one) on the exported image.
    final font = appFontNotifier.value;

    return DefaultTextStyle.merge(
      style: TextStyle(fontFamily: font.isEmpty ? null : font),
      child: ClipRRect(
      borderRadius: BorderRadius.circular(28),
      child: SizedBox(
        width: 360, height: 640, // 9:16
        child: Stack(
          fit: StackFit.expand,
          children: [
            // Solid dominant color behind everything, so text always reads well.
            ColoredBox(color: _tint),
            Positioned(
              top: -60, right: -60,
              child: ShareBlob(size: 200, color: fg.withValues(alpha: 0.08)),
            ),
            // Cover in a Material shape (follows the image-shape setting).
            Positioned(
              top: 64, left: 0, right: 0,
              child: Center(
                child: M3ShapedBox(
                  size: 280,
                  seed: title,
                  child: SizedBox(
                    width: 280, height: 280,
                    child: Image.network(url, fit: BoxFit.cover,
                        errorBuilder: (_, _, _) => const ColoredBox(color: Color(0xFF222222))),
                  ),
                ),
              ),
            ),
            Positioned(
              left: 28, right: 28, bottom: 36,
              child: Row(
                crossAxisAlignment: CrossAxisAlignment.end,
                children: [
                  Expanded(
                    child: Column(
                      crossAxisAlignment: CrossAxisAlignment.start,
                      mainAxisSize: MainAxisSize.min,
                      children: [
                        if (title.isNotEmpty)
                          Text(title, maxLines: 2, overflow: TextOverflow.ellipsis,
                              style: TextStyle(color: fg,
                                  fontSize: 22, fontWeight: FontWeight.w800)),
                        if (subtitle.isNotEmpty) ...[
                          const SizedBox(height: 4),
                          Text(subtitle, maxLines: 1, overflow: TextOverflow.ellipsis,
                              style: TextStyle(color: fg2, fontSize: 15)),
                        ],
                        if (releaseDate.isNotEmpty || extra.isNotEmpty) ...[
                          const SizedBox(height: 10),
                          Wrap(spacing: 14, runSpacing: 4, children: [
                            if (releaseDate.isNotEmpty) tag(Icons.calendar_today_rounded, releaseDate),
                            for (final e in extra) tag(e.$1, e.$2),
                          ]),
                        ],
                        const SizedBox(height: 14),
                        // Brand bottom-left. Without a QR the source goes
                        // on the right of the same line.
                        Row(children: [
                          ShareMark(color: fg2, k: 1.15),
                          if (!hasQr) ...[
                            const Spacer(),
                            Text(source,
                                style: TextStyle(color: fg3, fontSize: 11)),
                          ],
                        ]),
                      ],
                    ),
                  ),
                  if (hasQr) ...[
                    const SizedBox(width: 14),
                    // Source sits just above its QR code.
                    Column(
                      mainAxisSize: MainAxisSize.min,
                      crossAxisAlignment: CrossAxisAlignment.center,
                      children: [
                        Text(source, textAlign: TextAlign.center,
                            style: TextStyle(color: fg3, fontSize: 11)),
                        const SizedBox(height: 6),
                        QrImageView(
                      data: qrData, version: QrVersions.auto, size: 84, gapless: true,
                      dataModuleStyle: QrDataModuleStyle(
                          color: fg, dataModuleShape: QrDataModuleShape.square),
                      eyeStyle: QrEyeStyle(
                          color: fg, eyeShape: QrEyeShape.square),
                      backgroundColor: Colors.transparent,
                    ),
                      ],
                    ),
                  ],
                ],
              ),
            ),
          ],
        ),
      ),
    ));
  }
}

// ── Expressive title bubble ─────────────────────────────────────────────────
// The item's title, in a Material You blob shape sized to fit it — never
// wider than the text needs, sized to fit the title, capped at the full
// header width for very long titles (where it ellipsizes).
class _TitleBubble extends StatelessWidget {
  final String      text;
  final String?     subtitle;      // artist / real name — sits on the same line
  final TextStyle   style;
  final TextStyle?  subtitleStyle;
  final ColorScheme scheme;
  final double      maxWidth; // full width available in the header
  const _TitleBubble({
    required this.text, this.subtitle, required this.style,
    this.subtitleStyle, required this.scheme, required this.maxWidth,
    this.onArtistTap,
  });

  // Tapping one of the (possibly several, independent) artist names in
  // [subtitle] opens that artist's own poster.
  final void Function(String artist)? onArtistTap;

  static const _h = 52.0;
  static const _hPad = 20.0;

  // Splits "Artist A, Artist B", "Artist A feat. Artist B", "A & B", "A / B"
  // etc into separate names — each one is its own independent tap target,
  // the joining word/punctuation in between stays plain, non-clickable text.
  static final RegExp _artistSep = RegExp(
    r'\s*,\s*|\s*&\s*|\s+feat\.?\s+|\s+ft\.?\s+|\s+with\s+|\s+x\s+|\s+vs\.?\s+|\s*/\s*',
    caseSensitive: false,
  );

  List<InlineSpan> _artistSpans(String raw, TextStyle style, Color dim) {
    final onTap = onArtistTap;
    InlineSpan nameSpan(String name) => TextSpan(
      text: name,
      style: style,
      recognizer: (onTap != null && name.isNotEmpty)
          ? (TapGestureRecognizer()..onTap = () => onTap(name)) : null,
    );

    final spans = <InlineSpan>[];
    var last = 0;
    for (final m in _artistSep.allMatches(raw)) {
      final name = raw.substring(last, m.start).trim();
      if (name.isNotEmpty) spans.add(nameSpan(name));
      spans.add(TextSpan(text: raw.substring(m.start, m.end), style: style.copyWith(color: dim)));
      last = m.end;
    }
    final tail = raw.substring(last).trim();
    if (tail.isNotEmpty) spans.add(nameSpan(tail));
    return spans;
  }

  // A handful of shapes that stay clean at any aspect ratio — corner
  // radii are pinned to the bubble's fixed height, so stretching the
  // width (to fit longer titles) never distorts them.
  // The cookie/scallop shape used to be in this rotation too, but it's
  // drawn from the *shortest* side, so on a wide bubble it just sits as a
  // circle in the middle instead of stretching to fill the pill — dropped.
  ShapeBorder _shapeFor(int seed) {
    switch (seed % 4) {
      case 0: return const StadiumBorder();
      case 1: return RoundedRectangleBorder(
          borderRadius: BorderRadius.circular(_h * 0.32)); // squircle
      case 2: return RoundedRectangleBorder(               // leaf
          borderRadius: BorderRadius.only(
              topLeft: Radius.circular(_h * 0.85), bottomRight: Radius.circular(_h * 0.85),
              topRight: Radius.circular(_h * 0.18), bottomLeft: Radius.circular(_h * 0.18)));
      default: return RoundedRectangleBorder(              // arch
          borderRadius: BorderRadius.only(
              topLeft: Radius.circular(_h * 0.55), topRight: Radius.circular(_h * 0.55),
              bottomLeft: Radius.circular(_h * 0.14), bottomRight: Radius.circular(_h * 0.14)));
    }
  }

  @override
  Widget build(BuildContext context) {
    final hasSubtitle = subtitle != null && subtitle!.isNotEmpty;
    final onColor     = scheme.onPrimaryContainer;
    final dimColor    = onColor.withValues(alpha: 0.75);

    // Title + artist(s) are built as one rich run of text — that way,
    // when it's too long, they scroll together inside the same shape
    // instead of the artist being split off outside it. Each artist name
    // is its own tap target — no underline, just a slightly dimmer tone
    // than the rest of the subtitle so it doesn't look like a plain label.
    final subtitleTextStyle = (subtitleStyle ?? style).copyWith(
        color: dimColor, fontWeight: FontWeight.w600);
    final span = TextSpan(children: [
      TextSpan(text: text, style: style.copyWith(color: onColor)),
      if (hasSubtitle) TextSpan(text: '  •  ', style: subtitleTextStyle),
      if (hasSubtitle) ..._artistSpans(subtitle!, subtitleTextStyle, dimColor),
    ]);

    final tp = TextPainter(
      text: span, textDirection: Directionality.of(context), maxLines: 1,
    )..layout();

    final natural     = tp.width + _hPad * 2;
    final bubbleWidth = math.min(natural, maxWidth);
    // When even the full width isn't enough, it no longer gets cut off
    // with "…" — the shape scrolls horizontally so the whole title (and
    // the artist riding along with it) can be swiped into view without
    // ever spilling past the shape's own edges.
    final overflows = natural > bubbleWidth + 0.5;
    final shape     = _shapeFor(m3ShapeIndex(text));

    return AnimatedContainer(
      duration: const Duration(milliseconds: 380),
      curve:    M3Motion.emphasized,
      width:    bubbleWidth,
      height:   _h,
      alignment: Alignment.center,
      decoration: ShapeDecoration(color: scheme.primaryContainer, shape: shape),
      child: overflows
          ? ClipPath(
              clipper: ShapeBorderClipper(shape: shape),
              child: SingleChildScrollView(
                scrollDirection: Axis.horizontal,
                padding: const EdgeInsets.symmetric(horizontal: _hPad),
                child: Text.rich(span, maxLines: 1, softWrap: false),
              ),
            )
          : Padding(
              padding: const EdgeInsets.symmetric(horizontal: _hPad),
              child: Text.rich(span, maxLines: 1, softWrap: false),
            ),
    );
  }
}

// ── Ring outline in a Material You shape (star burst / circle) ─────────────
// Used for the "now playing" ring around a friend's avatar so it always
// matches the avatar's own shape (star when favourited, circle otherwise).
class _ShapeRingPainter extends CustomPainter {
  final ShapeBorder shape;
  final Color       color;
  final double      width;
  const _ShapeRingPainter({required this.shape, required this.color, required this.width});

  @override
  void paint(Canvas canvas, Size size) {
    final rect = (Offset.zero & size).deflate(width / 2);
    final path = shape.getOuterPath(rect);
    canvas.drawPath(path, Paint()
      ..style = PaintingStyle.stroke
      ..strokeWidth = width
      ..color = color);
  }

  @override
  bool shouldRepaint(_ShapeRingPainter old) =>
      old.shape != shape || old.color != color || old.width != width;
}

// ── Small Material You pill button, used for "read more", "view on
// Last.fm" and similar inline actions. Built on the app's own M3TonalButton
// (real state-layer ripple + press shape-morph) instead of a hand-rolled
// animation, so it matches every other button in the app.
class _M3Pill extends StatelessWidget {
  final IconData      icon;
  final String        label;
  final VoidCallback  onTap;
  final ColorScheme   scheme;
  final bool          filled; // filled = primaryContainer, else surface tonal
  final bool          strong; // strong = solid dark accent (main actions)
  const _M3Pill({
    required this.icon, required this.label, required this.onTap,
    required this.scheme, this.filled = false, this.strong = false,
  });

  @override
  Widget build(BuildContext context) {
    final bg = strong
        ? scheme.primary
        : (filled ? scheme.primaryContainer : scheme.surfaceContainerHigh);
    final fg = strong
        ? scheme.onPrimary
        : (filled ? scheme.onPrimaryContainer : scheme.primary);
    return M3TonalButton(
      height: 36,
      radius: BorderRadius.circular(18),
      pressedRadius: BorderRadius.circular(12),
      color: bg,
      padding: const EdgeInsets.symmetric(horizontal: 14),
      onTap: onTap,
      child: AnimatedSize(
        duration: M3Motion.spatialFastDuration,
        curve: M3Motion.spatialFast,
        alignment: Alignment.center,
        child: AnimatedSwitcher(
          duration: M3Motion.spatialFastDuration,
          switchInCurve: M3Motion.spatialFast,
          transitionBuilder: (c, a) => FadeTransition(opacity: a, child: c),
          layoutBuilder: (cur, prev) => Stack(alignment: Alignment.center, children: [...prev, ?cur]),
          child: Row(
            key: ValueKey(label),
            mainAxisSize: MainAxisSize.min,
            children: [
              Icon(icon, size: 16, color: fg),
              const SizedBox(width: 6),
              Text(label, style: TextStyle(color: fg, fontWeight: FontWeight.w700, fontSize: 12.5)),
            ],
          ),
        ),
      ),
    );
  }
}

// Text block (bio, lyrics...) inside a rounded accent card instead of
// sitting straight on the page background.
class _AccentCard extends StatelessWidget {
  final ColorScheme scheme;
  final Widget      child;
  final int         shape; // 0 leaf, 1 arch, 2 squircle
  final bool        soft;  // soft = light accent tint, text keeps its colours
  const _AccentCard({
    required this.scheme, required this.child, this.shape = 2, this.soft = false,
  });

  BorderRadius get _radius {
    switch (shape % 3) {
      case 0: return const BorderRadius.only(
          topLeft: Radius.circular(40), bottomRight: Radius.circular(40),
          topRight: Radius.circular(16), bottomLeft: Radius.circular(16));
      case 1: return const BorderRadius.only(
          topLeft: Radius.circular(40), topRight: Radius.circular(40),
          bottomLeft: Radius.circular(16), bottomRight: Radius.circular(16));
      default: return BorderRadius.circular(28);
    }
  }

  @override
  Widget build(BuildContext context) => Container(
        width: double.infinity,
        padding: const EdgeInsets.all(18),
        decoration: BoxDecoration(
          // Slightly toned down so big cards never look flashy.
          color: soft
              ? scheme.primaryContainer.withValues(alpha: 0.42)
              : Color.lerp(scheme.primaryContainer, scheme.surface, 0.3),
          borderRadius: _radius,
        ),
        child: soft
            ? child
            : DefaultTextStyle.merge(
                style: TextStyle(color: scheme.onPrimaryContainer),
                child: child),
      );
}

// ── Gradient fallback when no image is available ──────────────────────────────

class _DetailGradientBg extends StatelessWidget {
  final ColorScheme scheme;
  const _DetailGradientBg({super.key, required this.scheme});

  @override
  Widget build(BuildContext context) => Container(
    color: scheme.surfaceContainerHighest,
    child: Center(
      child: Icon(Icons.music_note_rounded, size: 96,
          color: scheme.onSurfaceVariant.withValues(alpha: 0.35)),
    ),
  );
}

// ── Stat chip ─────────────────────────────────────────────────────────────────

class _StatChip extends StatelessWidget {
  final IconData    icon;
  final String      value;
  final String      label;
  final ColorScheme scheme;
  final bool        highlight;

  const _StatChip({
    super.key,
    required this.icon, required this.value,
    required this.label, required this.scheme,
    this.highlight = false,
  });

  @override
  Widget build(BuildContext context) {
    final text = Theme.of(context).textTheme;
    final fg   = scheme.onPrimaryContainer;

    return Padding(
      padding: const EdgeInsets.symmetric(vertical: 12, horizontal: 8),
      child: Column(
        mainAxisSize: MainAxisSize.min,
        crossAxisAlignment: CrossAxisAlignment.center,
        children: [
          // One line, centered: big numbers shrink instead of wrapping.
          FittedBox(
            fit: BoxFit.scaleDown,
            child: Row(mainAxisSize: MainAxisSize.min, children: [
              Icon(icon, size: 15, color: scheme.primary),
              const SizedBox(width: 5),
              Text(value, maxLines: 1, softWrap: false,
                  style: text.titleSmall?.copyWith(
                      fontWeight: FontWeight.w800,
                      color: scheme.primary)),
            ]),
          ),
          const SizedBox(height: 2),
          FittedBox(
            fit: BoxFit.scaleDown,
            child: Text(label, maxLines: 1, softWrap: false,
                textAlign: TextAlign.center,
                style: text.labelSmall?.copyWith(
                    color: fg.withValues(alpha: 0.75), fontSize: 10)),
          ),
        ],
      ),
    );
  }
}
// ══════════════════════════════════════════════════════════════════════════════
//  showProfileSheet — open a user profile from any screen
// ══════════════════════════════════════════════════════════════════════════════

void showProfileSheet(
  BuildContext context,
  String username,
  LastFmService service, {
  bool isFav = false,
  VoidCallback? onToggleFav,
}) {
  Navigator.of(context).push(_detailRoute(
    context,
    (_) => _FullProfileSheet(
      username:    username,
      service:     service,
      isFav:       isFav,
      onToggleFav: onToggleFav ?? () {},
    ),
  ));
}

// ══════════════════════════════════════════════════════════════════════════════
//  Full profile sheet
// ══════════════════════════════════════════════════════════════════════════════

class _FullProfileSheet extends StatefulWidget {
  final String        username;
  final LastFmService service;
  final bool          isFav;
  final VoidCallback  onToggleFav;

  const _FullProfileSheet({
    required this.username, required this.service,
    required this.isFav,    required this.onToggleFav,
  });

  @override
  State<_FullProfileSheet> createState() => _FullProfileSheetState();
}

class _FullProfileSheetState extends State<_FullProfileSheet> {

  Map<String, dynamic>? _info;
  List<dynamic> _topArtists = [];
  List<dynamic> _topAlbums  = [];
  List<dynamic> _recent     = [];

  bool      _loading      = true;
  bool      _isNowPlaying = false;
  String    _bannerUrl    = '';
  Color?    _artworkColor;  // dominant color extracted from banner image
  late bool _localIsFav;

  // Apple Music motion artwork (HLS video) for the now-playing track —
  // same feature as the artist/album/track posters, gated by the same
  // Settings toggle (and eco mode).
  String? _motionUrl;
  bool    _motionChecked = false;
  bool    _showMotion    = true;

  bool get _motionWanted =>
      motionArtworkNotifier.value &&
      !ecoModeActiveNotifier.value &&
      MotionArtworkService.supported &&
      _isNowPlaying;

  @override
  void initState() {
    super.initState();
    _localIsFav = widget.isFav;
    _load();
    // Kick off a background library sync so the comparator (and the
    // "syncing…" indicator above) can upgrade past the top-200 fallback.
    FriendsLibraryService.syncFriendIfStale(widget.username, widget.service);
  }

  Future<void> _load() async {
    try {
      final res = await Future.wait([
        widget.service.getUserInfo(user: widget.username),
        widget.service.getTopArtists(user: widget.username, period: 'overall', limit: 6),
        widget.service.getTopAlbums( user: widget.username, period: 'overall', limit: 6),
        widget.service.getRecentTracks(user: widget.username, limit: 8),
      ]);

      final recentRaw  = (res[3] as Map<String, dynamic>)['track'];
      final recentList = recentRaw is List ? recentRaw
          : (recentRaw != null ? [recentRaw] : <dynamic>[]);
      final firstTrack = recentList.isNotEmpty ? recentList.first as Map : null;
      final isNp = firstTrack?['@attr']?['nowplaying'] == 'true';

      if (mounted) {
        setState(() {
          _info         = res[0] as Map<String, dynamic>?;
          _topArtists   = res[1] as List<dynamic>;
          _topAlbums    = res[2] as List<dynamic>;
          _recent       = recentList;
          _isNowPlaying = isNp;
          _loading      = false;
        });
        _resolveBannerUrl(recentList, isNp);
      }
    } catch (_) {
      if (mounted) setState(() => _loading = false);
    }
  }

  Future<void> _resolveBannerUrl(List<dynamic> recentList, bool isNp) async {
    try {
      String url = '';

      if (isNp && recentList.isNotEmpty) {
        final t      = recentList.first as Map;
        final track  = (t['name'] ?? '').toString();
        final ar     = t['artist'];
        final artist = (ar is Map ? (ar['name'] ?? ar['#text'] ?? '') : (ar ?? '')).toString();

        // 1. High-quality lookup (MusicBrainz / Fanart.tv)
        url = await ImageService.resolveTrack(track, artist);

        // 2. Last.fm image embedded in the recent-tracks response
        if (url.isEmpty) url = _extractImage(t['image']);

        // Apple Music motion artwork for the currently-playing track.
        if (artist.isNotEmpty) _loadMotion(artist: artist, track: track);

        // When live, stop here — don't replace with the top-artist image.
      }

      // Not live (or no track image found): use the top artist as banner.
      if (url.isEmpty && !isNp && _topArtists.isNotEmpty) {
        final a = _topArtists[0] as Map;
        url = await ImageService.resolveArtist(
            (a['name'] ?? '').toString(),
            lastfmUrl: _extractImage(a['image']));
      }

      if (mounted && url.isNotEmpty) {
        setState(() => _bannerUrl = url);
        if (artworkColorThemeNotifier.value) _extractArtworkColor(url);
      }
    } catch (_) {}
  }

  // Same approach as _ItemDetailSheetState: fetch bytes ourselves, then run
  // the cheap histogram-based color extraction (see _extractDominantColorArgb).
  Future<void> _extractArtworkColor(String url) async {
    try {
      final response = await OfflineImageCache.responseFor(url).timeout(const Duration(seconds: 8));
      if (!mounted || response.statusCode != 200 || response.bodyBytes.isEmpty) return;

      final argb = await _extractDominantColorArgb(response.bodyBytes);
      if (argb != null && mounted) setState(() => _artworkColor = Color(argb));
    } catch (_) {
      // Network error, timeout, or decode failure: skip the tint silently.
    }
  }

  Future<void> _loadMotion({required String artist, required String track}) async {
    if (!_motionWanted) return;
    final url = await MotionArtworkService.find(
      artist: artist,
      album: '',
      track: track,
    );
    if (mounted) setState(() { _motionUrl = url; _motionChecked = true; });
  }

  int _total() => int.tryParse((_info?['playcount'] ?? '0').toString()) ?? 0;

  int _days() {
    final raw = _info?['registered'];
    if (raw == null) return 0;
    int ts = 0;
    if (raw is Map) {
      ts = int.tryParse((raw['#text'] ?? raw['unixtime'] ?? '0').toString()) ?? 0;
    } else {
      ts = int.tryParse(raw.toString()) ?? 0;
    }
    if (ts <= 0) return 0;
    return ((DateTime.now().millisecondsSinceEpoch / 1000 - ts) / 86400).floor();
  }

  double _avg() {
    final d = _days();
    return d > 0 ? _total() / d : 0;
  }

  // Achievements are computed straight from user.getInfo — same stats we
  // already fetch for the header, no full scrobble history needed.
  // This profile sheet is used for friends (never the logged-in account —
  // that goes through the dashboard's own showAchievementsSheet(isSelf:true)
  // path), so streak/marathon are always excluded: we have no raw scrobble
  // history for anyone but ourselves.
  List<AchievementProgress> _achievements() {
    final days   = _days();
    final weekly = days > 0 ? ((_total() / days) * 7).round() : 0;
    return computeAchievements(
      totalScrobbles: _total(),
      artistCount: int.tryParse((_info?['artist_count'] ?? '0').toString()) ?? 0,
      albumCount:  int.tryParse((_info?['album_count']  ?? '0').toString()) ?? 0,
      trackCount:  int.tryParse((_info?['track_count']  ?? '0').toString()) ?? 0,
      yearsRegistered: (days / 365).floor(),
      weeklyAvg: weekly,
    ).where((a) =>
        a.def.category != AchvCategory.streak &&
        a.def.category != AchvCategory.marathon &&
        a.def.category != AchvCategory.social &&
        a.def.category != AchvCategory.comparisons).toList();
  }

  CardTier _profileCardTier() =>
      profileTier(_achievements().where((a) => a.unlocked).length);

  bool _hasAvatar(String url) => url.isNotEmpty && !url.contains(_ph);

  String _timeAgo(Map t) {
    final raw = t['date']?['uts'] ?? '';
    final ts  = int.tryParse(raw.toString()) ?? 0;
    if (ts == 0) return '';
    final diff = DateTime.now()
        .difference(DateTime.fromMillisecondsSinceEpoch(ts * 1000));
    if (diff.inMinutes < 60) return '${diff.inMinutes}min';
    if (diff.inHours   < 24) return '${diff.inHours}h';
    if (diff.inDays    < 30) return '${diff.inDays}d';
    return '${diff.inDays ~/ 30}mo';
  }

  @override
  Widget build(BuildContext context) {
    final baseTheme  = Theme.of(context);
    final baseScheme = baseTheme.colorScheme;
    final artworkOn  = artworkColorThemeNotifier.value && _artworkColor != null;

    final targetTheme = artworkOn
        ? () {
            final themed = _artworkScheme(baseScheme, _artworkColor!);
            return baseTheme.copyWith(
              colorScheme:             themed.scheme,
              scaffoldBackgroundColor: themed.surface,
            );
          }()
        : baseTheme.copyWith(scaffoldBackgroundColor: baseScheme.surface);

    return AnnotatedRegion<SystemUiOverlayStyle>(
      value: SystemUiOverlayStyle.light,
      child: AnimatedTheme(
        duration: const Duration(milliseconds: 450),
        curve: M3Motion.emphasizedDecelerate,
        data: targetTheme,
        child: Builder(builder: (innerContext) {
          final scheme  = Theme.of(innerContext).colorScheme;
          final surface = Theme.of(innerContext).scaffoldBackgroundColor;
          return Scaffold(
            body: M3Switcher(
              duration: const Duration(milliseconds: 450),
              child: _loading
                  ? const M3Loader(key: ValueKey('profile_loading'))
                  : KeyedSubtree(
                      key: const ValueKey('profile_loaded'),
                      child: _buildContent(innerContext, scheme, surface)),
            ),
          );
        }),
      ),
    );
  }

  // Full-screen layout matching _ItemDetailSheet: blurred banner + scroll
  Widget _buildContent(BuildContext ctx, ColorScheme scheme, Color surface) {
    final mediaH    = MediaQuery.of(ctx).size.height;
    final topPad    = MediaQuery.of(ctx).padding.top;
    final desktop   = _isDesktopLayout(ctx);
    final imgH      = desktop ? math.min(mediaH * 0.44, 320.0) : mediaH * 0.44;
    final hasImage  = _bannerUrl.isNotEmpty;
    final info      = _info ?? {};
    final avatarUrl = _extractImage(info['image']);
    final hasAv     = _hasAvatar(avatarUrl);

    return Stack(
      children: [
        // Plain surface behind everything; the banner fades into it —
        // exact same technique as the artist/album/track poster's hero.
        Positioned.fill(child: ColoredBox(color: surface)),

        Positioned(
          top: 0, left: 0, right: 0,
          height: imgH + 200,
          child: ShaderMask(
            blendMode: BlendMode.dstIn,
            shaderCallback: (r) => const LinearGradient(
              begin: Alignment.topCenter,
              end:   Alignment.bottomCenter,
              stops: [0.0, 0.30, 0.42, 0.54, 0.65, 0.76, 0.86, 0.94, 1.0],
              colors: [
                Colors.black,
                Color(0xF2000000), Color(0xD9000000), Color(0xB0000000),
                Color(0x80000000), Color(0x52000000), Color(0x2B000000),
                Color(0x0F000000), Colors.transparent,
              ],
            ).createShader(r),
            child: Stack(
              fit: StackFit.expand,
              children: [
                AnimatedSwitcher(
                  duration: const Duration(milliseconds: 500),
                  transitionBuilder: (child, anim) =>
                      FadeTransition(opacity: anim, child: child),
                  child: hasImage
                      ? _BlurFadeImage(
                          key: ValueKey(_bannerUrl),
                          url: _bannerUrl,
                          fallback: _DetailGradientBg(scheme: scheme),
                        )
                      : _DetailGradientBg(
                          key: const ValueKey('fallback'), scheme: scheme),
                ),
                if (hasImage && _showMotion && _motionUrl != null)
                  MotionArtworkVideo(
                    key: ValueKey(_motionUrl),
                    url: _motionUrl!,
                    onFailed: () { if (mounted) setState(() => _motionUrl = null); }),
              ],
            ),
          ),
        ),

        // Scrollable content — pull-down-to-dismiss via overscroll.
        // ClampingScrollPhysics lets the native Android stretch overscroll
        // show through instead of forcing the iOS-style bounce.
        // Same as the artist/album/track poster: the system status bar only
        // gets a solid backing once the banner has scrolled past it.
        Positioned.fill(child: ScrollStatusBarHost(
          // Same threshold as the artist/album/track poster so the status
          // bar solidifies at the same scroll point on every poster type.
          threshold: imgH + 170,
          color: Color.alphaBlend(scheme.primary.withValues(alpha: 0.16), surface),
          child: _DismissOnOverscroll(
          onDismiss: () => Navigator.pop(ctx),
          child: SingleChildScrollView(
            physics: const ClampingScrollPhysics(
                parent: AlwaysScrollableScrollPhysics()),
            child: Column(
              crossAxisAlignment: CrossAxisAlignment.start,
              children: [
                // Avatar tap zone — inline so hitbox moves with scroll.
                // Same height as the artist/album/track poster's image tap
                // zone so the same amount of photo shows above the header.
                GestureDetector(
                  behavior: HitTestBehavior.opaque,
                  onTap: hasAv ? () {
                    // Full name if we have one, else fall back to username.
                    final realName = ((_info ?? {})['realname'] ?? '').toString();
                    final fullName = realName.isNotEmpty ? realName : widget.username;
                    _pushFullscreen(ctx, avatarUrl,
                        title: fullName, subtitle: '@${widget.username}',
                        tier: _profileCardTier(),
                        extra: [(Icons.headphones_rounded, '${_total()} scrobbles')],
                        qrData: QrLinkService.appLink(widget.username),
                        profileUsername: widget.username,
                        source: DataSource.lb ? 'ListenBrainz' : 'Last.fm');
                  } : null,
                  child: SizedBox(height: imgH + 66, width: double.infinity),
                ),
                _desktopColumn(ctx, _buildProfileHeader(ctx, scheme, hasAv, avatarUrl)),
                Container(
                  color: surface,
                  child: _desktopColumn(ctx, Column(
                    crossAxisAlignment: CrossAxisAlignment.start,
                    children: [
                      _buildStatsRow(scheme),
                      _buildCompareButton(ctx),
                      _buildFriendSyncStatus(scheme),
                      if (achievementsEnabledNotifier.value)
                        _buildAchievementsPreview(ctx, scheme),
                      if (_isNowPlaying) _buildNowPlayingCard(scheme),
                      if (_topArtists.isNotEmpty) ...[
                        _sectionHeader(L.commonTopArtists, scheme, icon: Icons.mic_external_on_rounded),
                        ..._topArtists.asMap().entries.map(
                            (e) => _buildArtistRow(ctx, e.value, e.key, scheme)),
                      ],
                      if (_topAlbums.isNotEmpty) ...[
                        _sectionHeader(L.commonAlbums, scheme, icon: Icons.album_rounded),
                        _buildAlbumsGrid(ctx, scheme),
                      ],
                      if (_recent.isNotEmpty) ...[
                        _sectionHeader(L.commonRecentTracks, scheme, icon: Icons.history_rounded),
                        ..._recent.map((r) => _buildRecentRow(r, scheme)),
                      ],
                      const SizedBox(height: 48),
                    ],
                  )),
                ),
              ],
            ),
          ),
        ))),

        // Back + favourite: one glued Material You group, top-left — same
        // connected-pill treatment as the artist/album/track poster's
        // back+motion-toggle group, instead of a floating black circle.
        Positioned(
          top: topPad + 8, left: 12,
          child: _headerButtonGroup(
            ctx, scheme,
            showToggle: hasImage && _motionWanted && _motionChecked && _motionUrl != null,
          ),
        ),
      ],
    );
  }

  // Back button, the favourite star, and (when there's motion art for the
  // now-playing track) the photo/video switch — all one glued Material You
  // group, same connected-pill language as the artist/album/track poster's
  // header group.
  Widget _headerButtonGroup(BuildContext ctx, ColorScheme scheme, {required bool showToggle}) {
    BorderRadius r(bool first, bool last) => BorderRadius.horizontal(
        left:  Radius.circular(first ? 22 : 6),
        right: Radius.circular(last  ? 22 : 6));
    Widget btn(Widget icon, VoidCallback? onTap, BorderRadius radius) => M3TonalButton(
        width: 44, height: 44,
        radius: radius,
        padding: EdgeInsets.zero,
        color: scheme.secondaryContainer,
        onTap: onTap,
        child: icon,
      );
    return Row(mainAxisSize: MainAxisSize.min, children: [
      btn(Icon(Icons.arrow_back_rounded, color: scheme.onSecondaryContainer, size: 22),
          () => Navigator.pop(ctx), r(true, false)),
      if (widget.username.toLowerCase() != widget.service.username.toLowerCase())
      Padding(
        padding: const EdgeInsets.only(left: 3),
        child: btn(
          Icon(
            _localIsFav ? Icons.star_rounded : Icons.star_outline_rounded,
            color: _localIsFav ? scheme.primary : scheme.onSecondaryContainer,
            size: 22,
          ),
          () {
            _haptic(_HapticImpact.heavy);
            setState(() => _localIsFav = !_localIsFav);
            widget.onToggleFav();
          },
          r(false, !showToggle),
        ),
      ),
      AnimatedSize(
        duration: const Duration(milliseconds: 320),
        curve: M3Motion.emphasizedDecelerate,
        alignment: Alignment.centerLeft,
        child: showToggle
            ? Padding(
                padding: const EdgeInsets.only(left: 3),
                child: _FadeIn(child: btn(
                  Icon(_showMotion ? Icons.photo_rounded : Icons.videocam_rounded,
                      color: scheme.onSecondaryContainer, size: 22),
                  () => setState(() => _showMotion = !_showMotion),
                  r(false, true),
                )),
              )
            : const SizedBox.shrink(),
      ),
    ]);
  }

  // Profile header (replaces _buildBanner) — same layout as _buildHeader
  // in _ItemDetailSheet: badge chip + avatar + username + meta
  Widget _buildProfileHeader(
      BuildContext ctx, ColorScheme scheme, bool hasAv, String avatarUrl) {
    final info     = _info ?? {};
    final name     = (info['name']     ?? widget.username).toString();
    final realName = (info['realname'] ?? '').toString();
    final country  = (info['country']  ?? '').toString();
    final text     = Theme.of(ctx).textTheme;

    String since = '';
    final rawReg = info['registered'];
    if (rawReg != null) {
      int ts = 0;
      if (rawReg is Map) {
        ts = int.tryParse(
                (rawReg['#text'] ?? rawReg['unixtime'] ?? '0').toString()) ?? 0;
      } else {
        ts = int.tryParse(rawReg.toString()) ?? 0;
      }
      if (ts > 0) {
        since = '${DateTime.fromMillisecondsSinceEpoch(ts * 1000).year}';
      }
    }

    // Text block: badge, username, realname, now-playing chip, meta —
    // all left-aligned, same as the artist/album/track header.
    final textColumn = Column(
      crossAxisAlignment: CrossAxisAlignment.start,
      mainAxisSize: MainAxisSize.min,
      children: [
        Container(
          padding: const EdgeInsets.symmetric(horizontal: 10, vertical: 3),
          decoration: BoxDecoration(
            color: scheme.primary,
            borderRadius: AppRadius.xlR,
          ),
          child: Text(
            'Profil',
            style: TextStyle(
              color: scheme.onPrimary, fontSize: 11,
              fontWeight: FontWeight.w700, letterSpacing: 0.8,
            ),
          ),
        ),
        const SizedBox(height: 14),

        _TitleBubble(
          text: name,
          subtitle: realName.isNotEmpty ? realName : null,
          subtitleStyle: text.bodyLarge?.copyWith(
              color: Colors.white.withValues(alpha: 0.85),
              fontWeight: FontWeight.w500,
              shadows: [Shadow(blurRadius: 6,
                  color: Colors.black.withValues(alpha: 0.5))]),
          scheme: scheme,
          style: text.headlineMedium?.copyWith(fontWeight: FontWeight.w900) ??
              const TextStyle(fontWeight: FontWeight.w900, fontSize: 28),
          // Room actually left in the row once the 20px side padding, the
          // 84px avatar and the 14px gap are taken out — using the full
          // screen width here (as before) hid the overflow, so the pseudo
          // never scrolled even when too long to fit.
          maxWidth: MediaQuery.of(ctx).size.width - 40 - 84 - 14,
        ),
        const SizedBox(height: 4),

        if (country.isNotEmpty || since.isNotEmpty) ...[
          const SizedBox(height: 8),
          Container(
            padding: const EdgeInsets.symmetric(horizontal: 12, vertical: 6),
            // Solid, same as the "Profil" badge above — no more see-through
            // black pill.
            decoration: BoxDecoration(
              color: scheme.primary,
              borderRadius: AppRadius.xlR,
            ),
            child: Row(mainAxisSize: MainAxisSize.min, children: [
              if (country.isNotEmpty && country != 'None')
                _BannerMeta(icon: Icons.location_on_outlined, label: country, scheme: scheme),
              if (country.isNotEmpty && country != 'None' && since.isNotEmpty)
                Padding(
                  padding: const EdgeInsets.symmetric(horizontal: 10),
                  child: Container(
                    width: 1, height: 12,
                    color: scheme.onPrimary.withValues(alpha: 0.4),
                  ),
                ),
              if (since.isNotEmpty)
                _BannerMeta(
                    icon: Icons.calendar_today_outlined,
                    label: L.memberSince(since),
                    scheme: scheme),
            ]),
          ),
        ],
      ],
    );

    // Avatar — anchored bottom-right, next to the text block. Shape follows
    // favourite status: a Material You star burst for favourite friends,
    // a plain circle otherwise — same shape language as the rest of the
    // poster's Material You blocks. The green ring itself is now the only
    // "online" indicator on this poster (star-shaped when the friend is a
    // favourite, plain circle otherwise) — no separate dot or "En écoute"
    // pill any more.
    final avatarShape = _localIsFav
        ? const M3CookieBorder(lobes: 10, amplitude: 0.20)
        : const CircleBorder();
    final avatar = Stack(alignment: Alignment.center, children: [
      if (_isNowPlaying)
        SizedBox(
          width: 96, height: 96,
          child: CustomPaint(
            painter: _ShapeRingPainter(
              shape: avatarShape,
              color: Colors.greenAccent.shade400,
              width: 3,
            ),
          ),
        ),
      ClipPath(
        clipper: ShapeBorderClipper(shape: avatarShape),
        child: SizedBox(
          width: 84, height: 84,
          child: hasAv
              ? Image.network(avatarUrl, fit: BoxFit.cover)
              : ColoredBox(
                  color: scheme.primaryContainer,
                  child: Center(
                    child: Text(
                      name.isNotEmpty ? name[0].toUpperCase() : '?',
                      style: const TextStyle(
                          color: Colors.white, fontSize: 32, fontWeight: FontWeight.w900),
                    ),
                  ),
                ),
        ),
      ),
    ]);

    return Padding(
      padding: const EdgeInsets.fromLTRB(20, 0, 20, 0),
      child: Column(
        crossAxisAlignment: CrossAxisAlignment.start,
        children: [
          Row(
            crossAxisAlignment: CrossAxisAlignment.end,
            children: [
              Expanded(child: textColumn),
              const SizedBox(width: 14),
              avatar,
            ],
          ),
          const SizedBox(height: 20),
        ],
      ),
    );
  }


  // Same card as the artist/album/track poster's stats row: one rounded
  // surfaceContainerHigh bubble, segments divided by a hairline, instead
  // of three separate boxed tiles — keeps every poster on the same
  // Material You language.
  Widget _buildStatsRow(ColorScheme scheme) {
    final total = _total();
    final avg   = _avg();
    final days  = _days();

    final stats = [
      _StatChip(icon: Icons.headphones_rounded, value: _fmtLarge(total),
          label: L.dashScrobbles, scheme: scheme, highlight: true),
      _StatChip(icon: Icons.trending_up_rounded, value: '~${_fmt(avg.round())}',
          label: L.perDay, scheme: scheme),
      _StatChip(icon: Icons.calendar_month_rounded, value: _fmt(days),
          label: L.activityDays, scheme: scheme),
    ];

    final rowChildren = <Widget>[];
    for (var i = 0; i < stats.length; i++) {
      rowChildren.add(Expanded(child: stats[i]));
      if (i < stats.length - 1) {
        rowChildren.add(VerticalDivider(
          width: 1, thickness: 1,
          color: scheme.outlineVariant.withValues(alpha: 0.5),
        ));
      }
    }

    return Padding(
      padding: const EdgeInsets.fromLTRB(16, 16, 16, 8),
      child: Container(
        padding: const EdgeInsets.symmetric(vertical: 6),
        decoration: BoxDecoration(
          color:        scheme.surfaceContainerHigh,
          borderRadius: AppRadius.xlR,
        ),
        child: IntrinsicHeight(child: Row(children: rowChildren)),
      ),
    );
  }

  // Same wide Material You pill used for "read more" / music-link actions
  // elsewhere, instead of a raw FilledButton.tonal.
  Widget _buildCompareButton(BuildContext ctx) {
    final scheme = Theme.of(ctx).colorScheme;
    return Padding(
      padding: const EdgeInsets.fromLTRB(16, 0, 16, 8),
      child: SizedBox(
        width: double.infinity,
        child: M3TonalButton(
          height: 46,
          radius: AppRadius.lgR,
          color: scheme.secondaryContainer,
          onTap: () => showTasteCompareSheet(ctx, widget.username, widget.service),
          child: Row(
            mainAxisAlignment: MainAxisAlignment.center,
            children: [
              Icon(Icons.graphic_eq_rounded, size: 16, color: scheme.onSecondaryContainer),
              const SizedBox(width: 8),
              Text(
                tx('ui_compare_music_taste'),
                style: TextStyle(
                    fontWeight: FontWeight.w700, color: scheme.onSecondaryContainer),
              ),
            ],
          ),
        ),
      ),
    );
  }

  // Top 4 unlocked achievements (highest tier first) + a link to the full
  // list. Computed from user.getInfo — no full scrobble sync needed here.
  // Small "syncing…" hint while this friend's full library downloads in
  // the background — the comparator still works meanwhile (top-200 fallback).
  Widget _buildFriendSyncStatus(ColorScheme scheme) {
    return ValueListenableBuilder<Set<String>>(
      valueListenable: FriendsLibraryService.syncingNotifier,
      builder: (context, syncing, _) {
        if (!syncing.contains(widget.username.toLowerCase())) return const SizedBox.shrink();
        return Padding(
          padding: const EdgeInsets.fromLTRB(16, 0, 16, 8),
          child: Container(
            padding: const EdgeInsets.symmetric(horizontal: 12, vertical: 8),
            decoration: BoxDecoration(
              color: scheme.surfaceContainerHigh,
              borderRadius: AppRadius.lgR,
            ),
            child: Row(mainAxisSize: MainAxisSize.min, children: [
              SizedBox(width: 12, height: 12,
                  child: M3Spinner(color: scheme.onSurfaceVariant)),
              const SizedBox(width: 8),
              Text(tx('ui_syncing_full_library'),
                  style: TextStyle(fontSize: 12, color: scheme.onSurfaceVariant)),
            ]),
          ),
        );
      },
    );
  }

  Widget _buildAchievementsPreview(BuildContext ctx, ColorScheme scheme) {
    final list = _achievements();
    final unlockedList = list.where((a) => a.unlocked).toList()
      ..sort((a, b) => CardTier.values.indexOf(b.def.tier)
          .compareTo(CardTier.values.indexOf(a.def.tier)));
    final preview = unlockedList.take(4).toList();

    return Padding(
      padding: const EdgeInsets.fromLTRB(16, 4, 16, 12),
      child: Column(
        crossAxisAlignment: CrossAxisAlignment.start,
        children: [
          Row(
            mainAxisAlignment: MainAxisAlignment.spaceBetween,
            children: [
              Text(L.achvTitle, style: const TextStyle(fontWeight: FontWeight.w700, fontSize: 15)),
              _M3Pill(
                icon: Icons.chevron_right_rounded,
                label: tx('ui_see_more'),
                scheme: scheme,
                onTap: () => showAchievementsSheet(ctx, _info),
              ),
            ],
          ),
          const SizedBox(height: 8),
          if (preview.isEmpty)
            Text(tx('ui_no_achievements_unlock'),
                style: TextStyle(color: scheme.onSurfaceVariant, fontSize: 13))
          else
            Row(
              mainAxisAlignment: MainAxisAlignment.spaceEvenly,
              children: [
                for (final a in preview)
                  Column(mainAxisSize: MainAxisSize.min, children: [
                    _AchvTierBadge(tier: a.def.tier, size: 50, icon: a.def.icon),
                    const SizedBox(height: 4),
                    Text(_achvCategoryLabel(a.def.category),
                        style: const TextStyle(fontSize: 10)),
                  ]),
              ],
            ),
        ],
      ),
    );
  }

  Widget _buildNowPlayingCard(ColorScheme scheme) {
    final np = _recent.isNotEmpty ? _recent.first as Map<String, dynamic> : null;
    if (np == null) return const SizedBox.shrink();
    final track  = (np['name'] ?? '').toString();
    final artist = (np['artist']?['#text'] ?? np['artist']?['name'] ?? '').toString();
    final rawUrl = _extractImage(np['image']);
    final hasImg = rawUrl.isNotEmpty && !rawUrl.contains(_ph);

    return GestureDetector(
      onTap: () {
        final item = Map<String, dynamic>.from(np);
        item['artist'] = {'name': artist};
        showDetailSheet(context, item, 'tracks', widget.service);
      },
      child: Padding(
        padding: const EdgeInsets.fromLTRB(16, 0, 16, 8),
        child: Container(
          padding: const EdgeInsets.all(12),
          decoration: BoxDecoration(
            color:  Colors.greenAccent.shade400.withValues(alpha: 0.08),
            borderRadius: BorderRadius.circular(16),
            border: Border.all(
                color: Colors.greenAccent.shade400.withValues(alpha: 0.5)),
          ),
          child: Row(children: [
            SizedBox(
              width: 46, height: 46,
              child: hasImg
                  ? M3NetImage(url: rawUrl, size: 46, fallback: _artBox(46, scheme))
                  : M3ShapedBox(size: 46, seed: rawUrl, child: _artBox(46, scheme)),
            ),
            const SizedBox(width: 12),
            Expanded(child: Column(crossAxisAlignment: CrossAxisAlignment.start, children: [
              Row(children: [
                Icon(Icons.graphic_eq_rounded, size: 12,
                    color: Colors.greenAccent.shade700),
                const SizedBox(width: 4),
                Text(L.commonNowPlayingBadge,
                  style: TextStyle(
                      color: Colors.greenAccent.shade700,
                      fontSize: 10, fontWeight: FontWeight.w800)),
              ]),
              const SizedBox(height: 3),
              Text(track, maxLines: 1, overflow: TextOverflow.ellipsis,
                style: Theme.of(context).textTheme.bodyMedium
                    ?.copyWith(fontWeight: FontWeight.w700)),
              Text(artist, maxLines: 1, overflow: TextOverflow.ellipsis,
                style: Theme.of(context).textTheme.bodySmall
                    ?.copyWith(color: scheme.onSurfaceVariant)),
            ])),
          ]),
        ),
      ),
    );
  }

  // Same look as the Dashboard / Charts headers: cookie badge + big title in
  // the accent colour (dark accent in light theme, light accent in dark).
  Widget _sectionHeader(String title, ColorScheme scheme,
      {IconData? icon, int? count}) {
    final text = Theme.of(context).textTheme;
    return Padding(
      padding: const EdgeInsets.fromLTRB(20, 24, 20, 10),
      child: Row(children: [
        if (icon != null) ...[
          M3CookieBadge(
            color: scheme.primaryContainer, size: 40,
            child: Icon(icon, size: 20, color: scheme.primary),
          ),
          const SizedBox(width: 12),
        ],
        Expanded(
          child: Text(title, maxLines: 1, overflow: TextOverflow.ellipsis,
              style: text.titleLarge?.copyWith(
                  fontWeight: FontWeight.w800, color: scheme.primary)),
        ),
        if (count != null)
          Container(
            padding: const EdgeInsets.symmetric(horizontal: 12, vertical: 6),
            decoration: ShapeDecoration(
              shape: const StadiumBorder(),
              color: scheme.secondaryContainer,
            ),
            child: Text('$count',
                style: text.labelLarge?.copyWith(
                    color: scheme.onSecondaryContainer,
                    fontWeight: FontWeight.w800)),
          ),
      ]),
    );
  }

  Widget _buildArtistRow(
      BuildContext ctx, dynamic raw, int idx, ColorScheme scheme) {
    final a      = raw as Map<String, dynamic>;
    final name   = (a['name']      ?? '').toString();
    final plays  = int.tryParse((a['playcount'] ?? '0').toString()) ?? 0;
    final imgUrl = _extractImage(a['image']);

    final top = _topArtists.isEmpty ? 1 : (int.tryParse(
        ((_topArtists.first as Map)['playcount'] ?? '1').toString()) ?? 1);
    final frac = top <= 0 ? 0.0 : plays / top;
    final text = Theme.of(context).textTheme;

    return _FadeSlideIn(
      delay: Duration(milliseconds: idx * 45),
      child: Padding(
        padding: const EdgeInsets.fromLTRB(16, 0, 16, 8),
        child: Material(
          color: scheme.surface.withValues(alpha: 0.55),
          shape: RoundedRectangleBorder(borderRadius: BorderRadius.circular(20)),
          clipBehavior: Clip.antiAlias,
          child: M3InkWell(
            onTap: () => showDetailSheet(ctx, a, 'artists', widget.service),
            child: Padding(
              padding: const EdgeInsets.fromLTRB(10, 8, 12, 8),
              child: Row(children: [
                SizedBox(
                  width: 22,
                  child: Text('${idx + 1}', textAlign: TextAlign.center,
                      style: text.labelLarge?.copyWith(
                          color: scheme.primary, fontWeight: FontWeight.w800)),
                ),
                const SizedBox(width: 8),
                _SmartImage(
                  size: 48, borderRadius: 14, initialUrl: imgUrl,
                  resolver: () => ImageService.resolveArtist(name,
                      lastfmUrl: imgUrl.isNotEmpty ? imgUrl : null),
                ),
                const SizedBox(width: 12),
                Expanded(child: Column(crossAxisAlignment: CrossAxisAlignment.start, children: [
                  Text(name, maxLines: 1, overflow: TextOverflow.ellipsis,
                      style: text.bodyMedium?.copyWith(fontWeight: FontWeight.w700)),
                  const SizedBox(height: 5),
                  ClipRRect(
                    borderRadius: BorderRadius.circular(3),
                    child: TweenAnimationBuilder<double>(
                      tween: Tween(begin: 0, end: frac.clamp(0.0, 1.0)),
                      duration: Duration(milliseconds: 700 + idx * 70),
                      curve: Curves.easeOutCubic,
                      builder: (_, v, _) => M3LinearProgress(
                        value: v, minHeight: 4,
                        color: scheme.primary,
                        backgroundColor: scheme.primary.withValues(alpha: 0.15),
                      ),
                    ),
                  ),
                ])),
                const SizedBox(width: 10),
                Text(_fmt(plays), style: text.labelMedium?.copyWith(
                    color: scheme.primary, fontWeight: FontWeight.w800)),
              ]),
            ),
          ),
        ),
      ),
    );
  }

  /// On PC the profile is a centred column (max 980 dp) instead of a phone
  /// layout stretched over the whole window. Phones: unchanged.
  Widget _desktopColumn(BuildContext ctx, Widget child) {
    if (!_isDesktopLayout(ctx)) return child;
    return Center(
      child: ConstrainedBox(
        constraints: const BoxConstraints(maxWidth: 980),
        child: child,
      ),
    );
  }

  Widget _buildAlbumsGrid(BuildContext ctx, ColorScheme scheme) {
    final albums  = _topAlbums.take(6).toList();
    final desktop = _isDesktopLayout(ctx);

    return Padding(
      padding: const EdgeInsets.symmetric(horizontal: 16),
      child: GridView.builder(
        shrinkWrap: true,
        physics: const NeverScrollableScrollPhysics(),
        // Phone: 3 columns. PC: as many ~150 dp covers as fit (the 6 albums
        // sit on a single row instead of two huge rows).
        gridDelegate: desktop
            ? const SliverGridDelegateWithMaxCrossAxisExtent(
                maxCrossAxisExtent: 150, mainAxisSpacing: 14,
                crossAxisSpacing: 14, childAspectRatio: 0.72,
              )
            : const SliverGridDelegateWithFixedCrossAxisCount(
                crossAxisCount: 3, mainAxisSpacing: 10,
                crossAxisSpacing: 10, childAspectRatio: 0.72,
              ),
        itemCount: albums.length,
        itemBuilder: (_, i) {
          final al      = albums[i] as Map<String, dynamic>;
          final name    = (al['name'] ?? '').toString();
          final plays   = int.tryParse((al['playcount'] ?? '0').toString()) ?? 0;
          final imgUrl  = _extractImage(al['image']);
          final artName = (al['artist']?['name'] ?? '').toString();

          return _FadeSlideIn(
            delay: Duration(milliseconds: i * 45),
            child: Material(
              color: scheme.surface.withValues(alpha: 0.55),
              shape: RoundedRectangleBorder(borderRadius: BorderRadius.circular(20)),
              clipBehavior: Clip.antiAlias,
              child: M3InkWell(
                onTap: () => showDetailSheet(ctx, al, 'albums', widget.service),
                child: Padding(
                  padding: const EdgeInsets.all(8),
                  child: Column(crossAxisAlignment: CrossAxisAlignment.start, children: [
                    Expanded(
                      child: AspectRatio(
                        aspectRatio: 1,
                        child: _SmartImage(
                          size: 100, borderRadius: 14, initialUrl: imgUrl,
                          resolver: () => ImageService.resolveAlbum(name, artName,
                              lastfmUrl: imgUrl.isNotEmpty ? imgUrl : null),
                        ),
                      ),
                    ),
                    const SizedBox(height: 6),
                    Text(name, maxLines: 1, overflow: TextOverflow.ellipsis,
                      style: Theme.of(context).textTheme.labelMedium
                          ?.copyWith(fontWeight: FontWeight.w700)),
                    Text('${_fmt(plays)} ${L.commonPlays}',
                      style: Theme.of(context).textTheme.labelSmall?.copyWith(
                          color: scheme.primary, fontWeight: FontWeight.w800)),
                  ]),
                ),
              ),
            ),
          );
        },
      ),
    );
  }

  Widget _buildRecentRow(dynamic raw, ColorScheme scheme) {
    final t      = raw as Map<String, dynamic>;
    final isNp   = t['@attr']?['nowplaying'] == 'true';
    final track  = (t['name'] ?? '').toString();
    final artist = (t['artist']?['#text'] ?? t['artist']?['name'] ?? '').toString();
    final rawUrl = _extractImage(t['image']);
    final hasImg = rawUrl.isNotEmpty && !rawUrl.contains(_ph);

    return _FadeSlideIn(
      delay: const Duration(milliseconds: 40),
      child: Padding(
        padding: const EdgeInsets.fromLTRB(16, 0, 16, 8),
        child: Material(
          color: scheme.surface.withValues(alpha: 0.55),
          shape: RoundedRectangleBorder(borderRadius: BorderRadius.circular(20)),
          clipBehavior: Clip.antiAlias,
          child: M3InkWell(
            onTap: () {
              final item = Map<String, dynamic>.from(t);
              item['artist'] = {'name': artist};
              showDetailSheet(context, item, 'tracks', widget.service);
            },
            child: Padding(
              padding: const EdgeInsets.fromLTRB(10, 8, 12, 8),
              child: Row(children: [
                Stack(children: [
                  ClipRRect(
                    borderRadius: BorderRadius.circular(14),
                    child: SizedBox(
                      width: 48, height: 48,
                      child: hasImg
                          ? M3NetImage(url: rawUrl, size: 48, fallback: _artBox(48, scheme))
                          : _artBox(48, scheme),
                    ),
                  ),
                  if (isNp)
                    Positioned(right: 0, bottom: 0,
                      child: Container(
                        width: 12, height: 12,
                        decoration: BoxDecoration(
                          color: Colors.greenAccent.shade400,
                          shape: BoxShape.circle,
                          border: Border.all(color: scheme.surface, width: 2),
                        ),
                      )),
                ]),
                const SizedBox(width: 12),
                Expanded(child: Column(crossAxisAlignment: CrossAxisAlignment.start, children: [
                  Text(track, maxLines: 1, overflow: TextOverflow.ellipsis,
                    style: Theme.of(context).textTheme.bodyMedium
                        ?.copyWith(fontWeight: FontWeight.w700)),
                  Text(artist, maxLines: 1, overflow: TextOverflow.ellipsis,
                    style: Theme.of(context).textTheme.bodySmall
                        ?.copyWith(color: scheme.onSurfaceVariant)),
                ])),
                const SizedBox(width: 10),
                isNp
                    ? Text(L.commonNowPlayingBadge,
                        style: TextStyle(
                            color: Colors.greenAccent.shade700,
                            fontSize: 11, fontWeight: FontWeight.w800))
                    : Text(_timeAgo(t),
                        style: Theme.of(context).textTheme.labelMedium?.copyWith(
                            color: scheme.primary, fontWeight: FontWeight.w800)),
              ]),
            ),
          ),
        ),
      ),
    );
  }

  Widget _artBox(double size, ColorScheme scheme) => Container(
    width: size, height: size,
    color: scheme.surfaceContainerHighest,
    child: Icon(Icons.music_note_rounded,
      size: size * 0.45,
      color: scheme.onSurfaceVariant.withValues(alpha: 0.5)),
  );
}

// ── Banner meta row ───────────────────────────────────────────────────────────

class _BannerMeta extends StatelessWidget {
  final IconData    icon;
  final String      label;
  final ColorScheme scheme;
  const _BannerMeta({required this.icon, required this.label, required this.scheme});

  @override
  Widget build(BuildContext context) => Row(mainAxisSize: MainAxisSize.min, children: [
    // Plain icon, no ring — sits directly on the solid pill like the
    // "Profil" badge above it.
    Icon(icon, size: 13, color: scheme.onPrimary),
    const SizedBox(width: 6),
    Text(label,
      style: TextStyle(
          color: scheme.onPrimary, fontSize: 12, fontWeight: FontWeight.w600)),
  ]);
}

// ── Profile stat card ─────────────────────────────────────────────────────────

// ── Compact large-number formatter ────────────────────────────────────────────

String _fmtLarge(int n) {
  if (n >= 1000000) return '${(n / 1000000).toStringAsFixed(1)}M';
  if (n >= 1000)    return '${(n / 1000).toStringAsFixed(1)}k';
  return '$n';
}
// ── Platform glyph: real brand SVG if the asset exists, else a Material
//    icon fallback so the app still builds/runs if you haven't added the
//    official logo files yet (see assets/icons/ — lastfm.svg, spotify.svg,
//    ytmusic.svg, each downloaded from the brand's own press kit).
class _PlatformGlyph extends StatelessWidget {
  final String? asset;
  final IconData fallbackIcon;
  final double size;
  final Color color;

  const _PlatformGlyph({
    required this.asset,
    required this.fallbackIcon,
    required this.size,
    required this.color,
  });

  static final Map<String, bool> _existsCache = {};

  Future<bool> _exists(String path) async {
    if (_existsCache.containsKey(path)) return _existsCache[path]!;
    try {
      await rootBundle.load(path);
      return _existsCache[path] = true;
    } catch (_) {
      return _existsCache[path] = false;
    }
  }

  @override
  Widget build(BuildContext context) {
    final iconFallback = Icon(fallbackIcon, size: size, color: color);
    if (asset == null) return iconFallback;
    return FutureBuilder<bool>(
      future: _exists(asset!),
      builder: (_, snap) {
        if (snap.data != true) return iconFallback;
        return SvgPicture.asset(
          asset!,
          width: size,
          height: size,
          colorFilter: ColorFilter.mode(color, BlendMode.srcIn),
        );
      },
    );
  }
}

// ── Logo-only platform button (Material You tonal, expressive shape) ──────
class _PlatformLinkButton extends StatefulWidget {
  final String label, url;
  final String? asset;
  final IconData fallbackIcon;
  final ShapeBorder shape;

  const _PlatformLinkButton({
    required this.label,
    required this.url,
    required this.asset,
    required this.fallbackIcon,
    required this.shape,
  });

  @override
  State<_PlatformLinkButton> createState() => _PlatformLinkButtonState();
}

class _PlatformLinkButtonState extends State<_PlatformLinkButton> {
  bool _down = false;

  Future<void> _open() async {
    final uri = Uri.parse(widget.url);
    try { await launchUrl(uri, mode: LaunchMode.externalApplication); }
    catch (_) { await launchUrl(uri, mode: LaunchMode.platformDefault); }
  }

  @override
  Widget build(BuildContext context) {
    final scheme = Theme.of(context).colorScheme;
    final down = _down && !M3Motion.reduced(context);
    return Tooltip(
      message: widget.label,
      child: AnimatedScale(
        scale: down ? 0.92 : 1.0,
        duration: M3Motion.spatialFastDuration,
        curve: M3Motion.spatialFast,
        child: Material(
          color: scheme.secondaryContainer,
          shape: widget.shape,
          clipBehavior: Clip.antiAlias,
          child: M3InkWell(
            customBorder: widget.shape,
            onTap: _open,
            onHighlightChanged: (v) => setState(() => _down = v),
            child: SizedBox(
              height: 60,
              child: Center(
                child: _PlatformGlyph(
                  asset: widget.asset,
                  fallbackIcon: widget.fallbackIcon,
                  size: 28,
                  color: scheme.onSecondaryContainer,
                ),
              ),
            ),
          ),
        ),
      ),
    );
  }
}
