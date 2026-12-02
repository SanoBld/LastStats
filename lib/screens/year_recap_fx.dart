part of 'home_screen.dart';

// ══════════════════════════════════════════════════════════════════════════
//  Year recap — the "show" slides.
//  Ideas borrowed from the big year-end stories (opening a pack of cards,
//  guessing a number, a blurred cover to recognise, what links you to a
//  friend), drawn with the app's own Material You pieces: tonal colours,
//  cookie / clover / burst shapes, M3 motion curves. Shapes dance to the
//  preview playing (MusicPulse). Everything jumps to its final state while a
//  slide is captured for sharing (_yrInstant).
// ══════════════════════════════════════════════════════════════════════════

// "**bold**" markers in a translated sentence -> bold spans.
TextSpan _yrRich(String text, TextStyle base, TextStyle bold) {
  final parts = text.split('**');
  return TextSpan(style: base, children: [
    for (var i = 0; i < parts.length; i++)
      if (parts[i].isNotEmpty) TextSpan(text: parts[i], style: i.isOdd ? bold : null),
  ]);
}

double _yrIv(double v, double a, double b) => ((v - a) / (b - a)).clamp(0.0, 1.0).toDouble();

// Page swipe: the slide leaving shrinks a little and fades.
class _YrPageFx extends StatelessWidget {
  final PageController controller;
  final int index;
  final Widget child;
  const _YrPageFx({required this.controller, required this.index, required this.child});

  @override
  Widget build(BuildContext context) {
    if (M3Motion.reduced(context)) return child;
    return AnimatedBuilder(
      animation: controller,
      child: child,
      builder: (_, c) {
        var d = 0.0;
        if (controller.hasClients && controller.position.haveDimensions) {
          d = ((controller.page ?? index.toDouble()) - index).clamp(-1.0, 1.0).toDouble();
        }
        // Same widget tree at rest and while moving: changing its shape
        // remounted the slide, which replayed all its animations.
        final a = d.abs();
        return Opacity(
          opacity: (1 - a * 0.6).clamp(0.0, 1.0).toDouble(),
          child: Transform.scale(scale: 1 - 0.12 * a, child: c),
        );
      },
    );
  }
}

// Builds a slide only once it is the settled current page: nothing animates
// (nor shows its numbers) while it is still sliding in. Pages that left the
// screen are disposed by the PageView, so coming back replays them.
class _YrGate extends StatefulWidget {
  final int index;
  final ValueListenable<int> current;
  final Widget child;
  const _YrGate({required this.index, required this.current, required this.child});

  @override
  State<_YrGate> createState() => _YrGateState();
}

class _YrGateState extends State<_YrGate> {
  late bool _on = _yrInstant || widget.current.value == widget.index;

  @override
  void initState() {
    super.initState();
    widget.current.addListener(_check);
  }

  void _check() {
    if (!_on && mounted && widget.current.value == widget.index) setState(() => _on = true);
  }

  @override
  void dispose() {
    widget.current.removeListener(_check);
    super.dispose();
  }

  @override
  Widget build(BuildContext context) => _on ? widget.child : const SizedBox.expand();
}

// The year, one digit per Material shape, each kicking on its own beat.
class _YrYearTiles extends StatelessWidget {
  final String year;
  final ColorScheme s;
  final MusicPulse pulse;
  const _YrYearTiles({required this.year, required this.s, required this.pulse});

  @override
  Widget build(BuildContext context) {
    final specs = [kPulseShapes[0], kPulseShapes[5], kPulseShapes[2], kPulseShapes[6]];
    final bg = [s.primaryContainer, s.tertiaryContainer, s.secondaryContainer, s.primary];
    final fg = [s.onPrimaryContainer, s.onTertiaryContainer, s.onSecondaryContainer, s.onPrimary];
    final digits = year.characters.toList();
    return FittedBox(
      fit: BoxFit.scaleDown,
      child: Row(mainAxisSize: MainAxisSize.min, children: [
        for (var i = 0; i < digits.length; i++)
          Padding(
            padding: const EdgeInsets.symmetric(horizontal: 3),
            child: _YrReveal(
              delayMs: 200 + i * 180,
              pop: true,
              child: Transform.rotate(
                angle: (i.isEven ? -1 : 1) * 0.07,
                child: PulseBlob(
                  pulse: pulse,
                  size: 78,
                  color: bg[i % 4],
                  spec: specs[i % 4],
                  parity: i,
                  still: _yrInstant,
                  child: Text(digits[i],
                      style: TextStyle(color: fg[i % 4], fontSize: 40, fontWeight: FontWeight.w900, height: 1)),
                ),
              ),
            ),
          ),
      ]),
    );
  }
}

// "Swipe up" under the opening: a chevron that keeps nudging upwards.
class _YrSwipeHint extends StatefulWidget {
  final Color color;
  final String label;
  const _YrSwipeHint({required this.color, required this.label});

  @override
  State<_YrSwipeHint> createState() => _YrSwipeHintState();
}

class _YrSwipeHintState extends State<_YrSwipeHint> with SingleTickerProviderStateMixin {
  late final AnimationController _c;

  @override
  void initState() {
    super.initState();
    _c = AnimationController(vsync: this, duration: const Duration(milliseconds: 1400));
    if (!_yrInstant) _c.repeat();
  }

  @override
  void dispose() {
    _c.dispose();
    super.dispose();
  }

  @override
  Widget build(BuildContext context) {
    return Column(mainAxisSize: MainAxisSize.min, children: [
      AnimatedBuilder(
        animation: _c,
        builder: (_, child) {
          final v = Curves.easeInOutCubic.transform(_c.value < 0.5 ? _c.value * 2 : 2 - _c.value * 2);
          return Transform.translate(offset: Offset(0, -8 * v), child: child);
        },
        child: Icon(Icons.keyboard_arrow_up_rounded, color: widget.color, size: 30),
      ),
      Text(widget.label, style: TextStyle(color: widget.color, fontSize: 13, fontWeight: FontWeight.w700)),
    ]);
  }
}

// ── Teaser ─────────────────────────────────────────────────────────────────
// One big sentence, a smaller one under it, a line filling at the bottom;
// moves on by itself (tap to skip).
class _YrTeaser extends StatefulWidget {
  final int index;
  final ValueNotifier<int> current;
  final ColorScheme s;
  final MusicPulse pulse;
  final String title, sub;
  final IconData icon;
  final PulseShapeSpec spec;
  final int ms;
  final VoidCallback onDone;
  const _YrTeaser({
    required this.index,
    required this.current,
    required this.s,
    required this.pulse,
    required this.title,
    required this.sub,
    required this.icon,
    required this.spec,
    required this.onDone,
    this.ms = 4200,
  });

  @override
  State<_YrTeaser> createState() => _YrTeaserState();
}

class _YrTeaserState extends State<_YrTeaser> with SingleTickerProviderStateMixin {
  late final AnimationController _c;
  bool _shown = _yrInstant;

  @override
  void initState() {
    super.initState();
    _c = AnimationController(vsync: this, duration: Duration(milliseconds: widget.ms));
    _c.addStatusListener((st) {
      if (st == AnimationStatus.completed && mounted && widget.current.value == widget.index) widget.onDone();
    });
    widget.current.addListener(_sync);
    _sync();
  }

  void _sync() {
    if (_yrInstant) return;
    if (widget.current.value == widget.index) {
      if (!_shown && mounted) setState(() => _shown = true);
      if (_c.isAnimating) return;
      _c.forward(from: 0);
    } else {
      _c.stop();
    }
  }

  @override
  void dispose() {
    widget.current.removeListener(_sync);
    _c.dispose();
    super.dispose();
  }

  @override
  Widget build(BuildContext context) {
    final s = widget.s;
    final body = !_shown
        ? const SizedBox.shrink()
        : Column(mainAxisSize: MainAxisSize.min, children: [
            _YrReveal(
              pop: true,
              child: PulseBlob(
                pulse: widget.pulse,
                size: 124,
                color: s.primaryContainer,
                spec: widget.spec,
                still: _yrInstant,
                child: Icon(widget.icon, size: 52, color: s.onPrimaryContainer),
              ),
            ),
            const SizedBox(height: 34),
            _YrBlurTitle(widget.title, delayMs: 250,
                style: TextStyle(color: s.onPrimaryContainer, fontSize: 32, fontWeight: FontWeight.w900, height: 1.12)),
            const SizedBox(height: 18),
            _YrReveal(
              delayMs: 1300,
              child: Text(widget.sub,
                  textAlign: TextAlign.center,
                  style: TextStyle(color: s.primary, fontSize: 20, fontWeight: FontWeight.w800, height: 1.25)),
            ),
          ]);
    if (_yrInstant) return _YrSlide(scheme: s, children: [body]);
    return Stack(children: [
      Positioned.fill(child: _YrSlide(scheme: s, children: [body])),
      // Story-like line filling up until the next slide
      Positioned(
        left: 48,
        right: 48,
        bottom: 36,
        child: AnimatedBuilder(
          animation: _c,
          builder: (_, _) => ClipRRect(
            borderRadius: BorderRadius.circular(4),
            child: LinearProgressIndicator(
              value: _c.value,
              minHeight: 4,
              color: s.primary,
              backgroundColor: s.primary.withValues(alpha: 0.16),
            ),
          ),
        ),
      ),
    ]);
  }
}

// ── Suspense -> reveal ─────────────────────────────────────────────────────
// For a moment [before] gets the progress (0..1) to build up (rolling
// digits, a trembling "?"); then [after] lands with a strong haptic.
class _YrSuspense extends StatefulWidget {
  final int index;
  final ValueNotifier<int> current;
  final Widget Function(double t) before;
  final Widget Function() after;
  final int waitMs;
  final bool confetti;
  const _YrSuspense({
    required this.index,
    required this.current,
    required this.before,
    required this.after,
    this.waitMs = 2100,
    this.confetti = false,
  });

  @override
  State<_YrSuspense> createState() => _YrSuspenseState();
}

class _YrSuspenseState extends State<_YrSuspense> with SingleTickerProviderStateMixin {
  late final AnimationController _c;
  bool _hit = _yrInstant;

  @override
  void initState() {
    super.initState();
    _c = AnimationController(vsync: this, duration: Duration(milliseconds: widget.waitMs));
    _c.addStatusListener((st) {
      if (st != AnimationStatus.completed || !mounted || _hit) return;
      HapticFeedback.heavyImpact();
      if (widget.confetti) showM3Confetti(context);
      setState(() => _hit = true);
    });
    widget.current.addListener(_sync);
    // First check after the first frame: _sync reads the motion settings.
    WidgetsBinding.instance.addPostFrameCallback((_) {
      if (mounted) _sync();
    });
  }

  void _sync() {
    if (_hit) return;
    if (widget.current.value == widget.index) {
      if (_c.isAnimating) return;
      if (M3Motion.reduced(context)) {
        _c.value = 1;
        return;
      }
      _c.forward(from: 0);
    } else {
      _c.stop();
      _c.value = 0;
    }
  }

  @override
  void dispose() {
    widget.current.removeListener(_sync);
    _c.dispose();
    super.dispose();
  }

  @override
  Widget build(BuildContext context) {
    if (_yrInstant) return widget.after();
    return AnimatedSwitcher(
      duration: const Duration(milliseconds: 520),
      switchInCurve: M3Motion.emphasizedDecelerate,
      switchOutCurve: M3Motion.emphasizedAccelerate,
      transitionBuilder: (c, a) => FadeTransition(
        opacity: a,
        child: ScaleTransition(
          scale: Tween<double>(begin: c.key == const ValueKey('b') ? 1.35 : 0.7, end: 1).animate(a),
          child: c,
        ),
      ),
      child: _hit
          ? KeyedSubtree(key: const ValueKey('a'), child: widget.after())
          : KeyedSubtree(
              key: const ValueKey('b'),
              child: AnimatedBuilder(animation: _c, builder: (_, _) => widget.before(_c.value)),
            ),
    );
  }
}

// Digits rolling like a slot machine during the suspense: same length
// as the real number, slowing down at the end.
String _yrScramble(int real, double t, String Function(int) fmt) {
  final n = '$real'.length;
  final step = (math.pow(t, 0.6) * 26).floor();
  final r = math.Random(step * 7919 + real);
  var v = 0;
  for (var k = 0; k < n; k++) {
    v = v * 10 + (k == 0 ? 1 + r.nextInt(9) : r.nextInt(10));
  }
  return fmt(v);
}

// ── Pack of collectible cards (top artists / tracks / albums) ─────────────
// Sealed pack with a holographic tonal sheen that sways with the music.
// Tap -> the top tears off, cards #5..#2 are dealt face up one by one, #1
// arrives face down, trembles… and flips. Only then the music and the
// picture behind the slide come in. Afterwards, tapping a small card swaps
// it with the big one (its song plays): each card shows four stats under a
// holographic foil that leans with the music.
class _YrPack extends StatefulWidget {
  final int year;
  final String type; // artists | tracks | albums
  final String title; // printed on the pack
  final String label; // above the cards
  final List<_YrRanked> items;
  final ColorScheme scheme;
  final MusicPulse pulse;
  final bool opened;
  final Color heroFg;
  final List<Shadow> heroShadow;
  final String Function(int) fmt;
  // Four (label, value) pairs shown on the big card
  final List<(String, String)> Function(_YrRanked) stats;
  final int Function(int) shapeOf;
  final VoidCallback onReveal;
  final void Function(_YrRanked) onPick;
  const _YrPack({
    required this.year,
    required this.type,
    required this.title,
    required this.label,
    required this.items,
    required this.scheme,
    required this.pulse,
    required this.opened,
    required this.heroFg,
    required this.heroShadow,
    required this.fmt,
    required this.stats,
    required this.shapeOf,
    required this.onReveal,
    required this.onPick,
  });

  @override
  State<_YrPack> createState() => _YrPackState();
}

class _YrPackState extends State<_YrPack> with TickerProviderStateMixin {
  late final AnimationController _t;
  late final AnimationController _shine;
  late final AnimationController _swap;
  bool _revealed = false;
  int _dealt = 0;
  // Finger cutting along the top of the sealed pack: covered span (pack
  // coordinates) and the last tenth that buzzed.
  double _cutA = -1, _cutB = -1;
  int _cutStep = 0;
  double _cutP(double pw) => _cutA < 0 ? 0 : ((_cutB - _cutA) / (pw * 0.82)).clamp(0.0, 1.0).toDouble();
  // Which item is the big card, which one sits in each small slot; the
  // previous state is kept for the swap animation.
  int _sel = 0, _prevSel = 0;
  late List<int> _order, _prevOrder;

  // Timeline (fractions of _t)
  static const double _tearB = 0.10, _dropA = 0.05, _dropB = 0.22;
  static double _cardA(int k) => 0.17 + k * 0.08;
  static const double _cardLen = 0.12;
  static const double _bigA = 0.50, _bigB = 0.60, _flipA = 0.86, _flipB = 0.95;

  int get _n => math.min(5, widget.items.length);
  int get _small => math.max(0, _n - 1);

  @override
  void initState() {
    super.initState();
    _t = AnimationController(vsync: this, duration: const Duration(milliseconds: 5600));
    _shine = AnimationController(vsync: this, duration: const Duration(milliseconds: 3600));
    _swap = AnimationController(vsync: this, duration: const Duration(milliseconds: 620), value: 1);
    _order = [for (var i = 1; i < _n; i++) i];
    _prevOrder = List.of(_order);
    if (_yrInstant || widget.opened) {
      _t.value = 1;
      _revealed = true;
      _dealt = _small;
    } else {
      _shine.repeat();
    }
    _t.addListener(_onTick);
  }

  void _onTick() {
    final v = _t.value;
    while (_dealt < _small && v >= _cardA(_dealt) + _cardLen * 0.6) {
      _dealt++;
      HapticFeedback.selectionClick();
    }
    if (!_revealed && v >= (_flipA + _flipB) / 2) {
      _revealed = true;
      _shine.stop();
      widget.onReveal();
    }
  }

  void _openPack() {
    if (_t.isAnimating || _t.value > 0) return;
    HapticFeedback.mediumImpact();
    if (M3Motion.reduced(context)) {
      _t.value = 1;
    } else {
      _t.forward();
    }
  }

  // Small card in slot [slot] tapped: it becomes the big card.
  void _pick(int slot) {
    if (!_t.isCompleted || _swap.isAnimating || slot >= _order.length) return;
    final j = _order[slot];
    setState(() {
      _prevSel = _sel;
      _prevOrder = List.of(_order);
      _order[slot] = _sel;
      _sel = j;
    });
    HapticFeedback.selectionClick();
    if (M3Motion.reduced(context)) {
      _swap.value = 1;
    } else {
      _swap.forward(from: 0);
    }
    widget.onPick(widget.items[j]);
  }

  @override
  void dispose() {
    _t.dispose();
    _shine.dispose();
    _swap.dispose();
    super.dispose();
  }

  String _rarity(int rank) => tx(rank == 1 ? 'yr_rar_1' : (rank <= 3 ? 'yr_rar_2' : 'yr_rar_3'));

  // Picture in its Material shape, with a ring of the accent colour.
  Widget _ringed(_YrRanked r, int shape, double size, Color ring, Color gap) => SizedBox(
        width: size,
        height: size,
        child: Stack(alignment: Alignment.center, children: [
          DecoratedBox(
            decoration: ShapeDecoration(color: ring, shape: m3ImageShape(shape, size)),
            child: SizedBox(width: size, height: size),
          ),
          DecoratedBox(
            decoration: ShapeDecoration(color: gap, shape: m3ImageShape(shape, size * 0.93)),
            child: SizedBox(width: size * 0.93, height: size * 0.93),
          ),
          _YrImg(name: r.name, artist: r.artist, type: widget.type, size: size * 0.86, shapeIndex: shape),
        ]),
      );

  // Rank in a small cookie (same badge on the big and the small cards)
  Widget _badge(int rank, double size, ColorScheme s, {bool strong = true}) => Container(
        width: size,
        height: size,
        alignment: Alignment.center,
        decoration: ShapeDecoration(
          color: strong ? s.primary : s.secondaryContainer,
          shape: const M3CookieBorder(lobes: 8, amplitude: 0.1),
        ),
        child: Text('$rank',
            style: TextStyle(
                color: strong ? s.onPrimary : s.onSecondaryContainer, fontSize: size * 0.5, fontWeight: FontWeight.w900, height: 1)),
      );

  // Big card: rank and rarity, picture with its ring, name, then the stats
  // on an inner tonal panel (Material You surfaces, foil on top).
  Widget _bigFace(int idx, double w, double h, Offset tilt) {
    final s = widget.scheme;
    final r = widget.items[idx];
    final rank = idx + 1;
    final fg = s.onSurface;
    final soft = s.onSurfaceVariant;
    final st = widget.stats(r);
    final shape = idx == 0 ? 2 : widget.shapeOf(idx);
    final rad = w * 0.12;
    final pad = w * 0.065;
    Widget stat(String label, String value) => Expanded(
          child: Column(crossAxisAlignment: CrossAxisAlignment.start, mainAxisSize: MainAxisSize.min, children: [
            Text(label,
                maxLines: 1,
                overflow: TextOverflow.ellipsis,
                style: TextStyle(color: soft, fontSize: w * 0.04, fontWeight: FontWeight.w700)),
            SizedBox(height: w * 0.006),
            Text(value,
                maxLines: 1,
                overflow: TextOverflow.ellipsis,
                style: TextStyle(color: fg, fontSize: w * 0.058, fontWeight: FontWeight.w900, height: 1.15)),
          ]),
        );
    return Container(
      width: w,
      height: h,
      decoration: BoxDecoration(
        borderRadius: BorderRadius.circular(rad),
        gradient: LinearGradient(
          begin: Alignment.topCenter,
          end: Alignment.bottomCenter,
          colors: [s.primaryContainer, Color.lerp(s.primaryContainer, s.surfaceContainerHigh, 0.7)!],
        ),
        border: Border.all(color: s.primary.withValues(alpha: rank == 1 ? 0.7 : 0.35), width: 1.5),
        boxShadow: [
          BoxShadow(color: const Color(0x38000000), blurRadius: 24, offset: Offset(-tilt.dx * 10, 10 + tilt.dy * 6)),
          BoxShadow(color: s.primary.withValues(alpha: 0.25), blurRadius: 30, spreadRadius: -6),
        ],
      ),
      child: Stack(children: [
        Padding(
          padding: EdgeInsets.all(pad),
          child: Column(children: [
            Row(children: [
              _badge(rank, w * 0.13, s),
              const Spacer(),
              Container(
                padding: EdgeInsets.symmetric(horizontal: w * 0.04, vertical: w * 0.015),
                decoration: BoxDecoration(color: s.secondaryContainer, borderRadius: BorderRadius.circular(w)),
                child: Text(_rarity(rank),
                    style: TextStyle(color: s.onSecondaryContainer, fontSize: w * 0.042, fontWeight: FontWeight.w800)),
              ),
            ]),
            Expanded(
              child: LayoutBuilder(
                builder: (_, c) {
                  final sz = math.max(10.0, math.min(c.maxHeight * 0.92, w * 0.58));
                  return Center(child: _ringed(r, shape, sz, s.primary, s.primaryContainer));
                },
              ),
            ),
            SizedBox(
              width: double.infinity,
              child: FittedBox(
                fit: BoxFit.scaleDown,
                child: Text(r.name,
                    maxLines: 1,
                    style: TextStyle(color: fg, fontSize: w * 0.1, fontWeight: FontWeight.w900, height: 1.1)),
              ),
            ),
            if (r.artist.isNotEmpty)
              Text(r.artist,
                  maxLines: 1,
                  overflow: TextOverflow.ellipsis,
                  style: TextStyle(color: soft, fontSize: w * 0.055, fontWeight: FontWeight.w700)),
            SizedBox(height: w * 0.04),
            Container(
              padding: EdgeInsets.fromLTRB(w * 0.045, w * 0.035, w * 0.045, w * 0.035),
              decoration: BoxDecoration(
                color: s.surfaceContainerLowest.withValues(alpha: 0.55),
                borderRadius: BorderRadius.circular(w * 0.06),
              ),
              child: Column(mainAxisSize: MainAxisSize.min, children: [
                for (var row = 0; row < 2 && row * 2 < st.length; row++) ...[
                  if (row > 0) SizedBox(height: w * 0.03),
                  Row(children: [
                    stat(st[row * 2].$1, st[row * 2].$2),
                    SizedBox(width: w * 0.04),
                    if (row * 2 + 1 < st.length) stat(st[row * 2 + 1].$1, st[row * 2 + 1].$2) else const Spacer(),
                  ]),
                ],
              ]),
            ),
          ]),
        ),
        // Foil + rim catching the light, leaning with the music
        Positioned.fill(
          child: HoloFoil(
            tilt: tilt,
            strength: rank == 1 ? 0.7 : 0.45,
            twinkle: widget.pulse.time,
            beat: _yrInstant ? 0 : widget.pulse.beat,
            seed: 11 + idx,
            sparkles: rank == 1 ? 14 : 8,
            radius: BorderRadius.circular(rad),
            colors: [s.primary, Colors.white, s.tertiary, s.secondary, Colors.white],
          ),
        ),
        Positioned.fill(child: RimLight(tilt: tilt, radius: rad, width: 1.4)),
      ]),
    );
  }

  // Small card: same family as the big one (tonal surface, rank badge,
  // picture in its shape, name).
  Widget _smallFace(int idx, double w, double h) {
    final s = widget.scheme;
    final r = widget.items[idx];
    final rank = idx + 1;
    return Container(
      width: w,
      height: h,
      padding: EdgeInsets.fromLTRB(w * 0.08, w * 0.08, w * 0.08, w * 0.1),
      decoration: BoxDecoration(
        color: s.surfaceContainerHigh,
        borderRadius: BorderRadius.circular(w * 0.2),
        border: Border.all(color: s.outlineVariant.withValues(alpha: 0.6), width: 1),
        boxShadow: const [BoxShadow(color: Color(0x2A000000), blurRadius: 10, offset: Offset(0, 4))],
      ),
      child: Column(children: [
        Align(alignment: Alignment.centerLeft, child: _badge(rank, w * 0.26, s, strong: rank == 1)),
        Expanded(
          child: LayoutBuilder(
            builder: (_, c) => Center(
              child: _ringed(r, idx == 0 ? 2 : widget.shapeOf(idx), math.max(8.0, math.min(c.maxHeight, w * 0.74)),
                  rank == 1 ? s.primary : s.secondaryContainer, s.surfaceContainerHigh),
            ),
          ),
        ),
        SizedBox(height: w * 0.04),
        SizedBox(
          width: double.infinity,
          child: Text(r.name,
              maxLines: 1,
              overflow: TextOverflow.ellipsis,
              textAlign: TextAlign.center,
              style: TextStyle(color: s.onSurface, fontSize: w * 0.13, fontWeight: FontWeight.w900, height: 1.1)),
        ),
        Text(_rarity(rank),
            maxLines: 1,
            overflow: TextOverflow.ellipsis,
            style: TextStyle(color: s.onSurfaceVariant, fontSize: w * 0.095, fontWeight: FontWeight.w700)),
      ]),
    );
  }

  Widget _back(double w, double h) {
    final s = widget.scheme;
    return Container(
      width: w,
      height: h,
      decoration: BoxDecoration(
        gradient: LinearGradient(colors: [s.primary, s.tertiary], begin: Alignment.topLeft, end: Alignment.bottomRight),
        borderRadius: BorderRadius.circular(w * 0.11),
        border: Border.all(color: s.onPrimary.withValues(alpha: 0.5), width: math.max(1.5, w * 0.02)),
        boxShadow: const [BoxShadow(color: Color(0x33000000), blurRadius: 14, offset: Offset(0, 5))],
      ),
      child: Stack(children: [
        Center(
          child: Container(
            width: w * 0.62,
            height: w * 0.62,
            alignment: Alignment.center,
            decoration: ShapeDecoration(
              color: s.onPrimary.withValues(alpha: 0.18),
              shape: const M3CookieBorder(lobes: 8, amplitude: 0.12),
            ),
            child: AppLogo(size: w * 0.5, color: s.onPrimary),
          ),
        ),
        Positioned.fill(
          child: HoloFoil(
            tilt: Offset(math.sin(widget.pulse.time * 0.9) * 0.6, 0.2),
            strength: 0.5,
            seed: 3,
            sparkles: 8,
            twinkle: widget.pulse.time,
            radius: BorderRadius.circular(w * 0.11),
          ),
        ),
      ]),
    );
  }

  // 3D flip: angle 0 = face up, pi = face down. The face is always built
  // (invisible while the back shows) so its picture is loaded before it turns.
  Widget _flip(double angle, Widget front, Widget back) {
    final showBack = angle > math.pi / 2;
    Matrix4 m(double a) => Matrix4.identity()
      ..setEntry(3, 2, 0.0014)
      ..rotateY(a);
    return Stack(fit: StackFit.expand, children: [
      Opacity(
        opacity: showBack ? 0 : 1,
        child: Transform(alignment: Alignment.center, transform: m(angle), child: front),
      ),
      if (showBack) Transform(alignment: Alignment.center, transform: m(angle - math.pi), child: back),
    ]);
  }

  Widget _packFace(double w, double h) {
    final s = widget.scheme;
    final t = _shine.value;
    final bt = widget.pulse.beat;
    final words = widget.title.split(' ');
    final ink = s.onPrimaryContainer;
    return Container(
      width: w,
      height: h,
      decoration: BoxDecoration(
        borderRadius: BorderRadius.circular(w * 0.05),
        gradient: LinearGradient(
          begin: Alignment(-1.0 + 2 * t, -1),
          end: Alignment(1.0 + 2 * t, 1),
          colors: [s.primaryContainer, s.tertiaryContainer, s.secondaryContainer, s.primaryContainer],
          tileMode: TileMode.mirror,
        ),
        boxShadow: const [BoxShadow(color: Color(0x40000000), blurRadius: 24, offset: Offset(0, 10))],
      ),
      clipBehavior: Clip.antiAlias,
      child: Stack(children: [
        // Rainbow foil + glints sweeping across, brighter on the beat
        Positioned.fill(
          child: HoloFoil(
            tilt: Offset(-1 + 2 * t, math.sin(t * math.pi * 2) * 0.4),
            strength: 0.8,
            beat: bt,
            twinkle: widget.pulse.time,
            seed: 7,
            sparkles: 12,
          ),
        ),
        // Heat-sealed ends + tear line
        Positioned(top: 0, left: 0, right: 0, height: h * 0.045, child: CustomPaint(painter: _YrCrimpPainter(ink.withValues(alpha: 0.2)))),
        Positioned(bottom: 0, left: 0, right: 0, height: h * 0.045, child: CustomPaint(painter: _YrCrimpPainter(ink.withValues(alpha: 0.2)))),
        Positioned(
          top: h * 0.12,
          left: w * 0.05,
          right: w * 0.05,
          height: 2,
          child: CustomPaint(painter: _YrDashPainter(ink.withValues(alpha: 0.35))),
        ),
        Positioned(
          left: w * 0.07,
          top: h * 0.18,
          right: w * 0.24,
          bottom: h * 0.28,
          child: FittedBox(
            fit: BoxFit.scaleDown,
            alignment: Alignment.topLeft,
            child: Text(words.join('\n'),
                style: TextStyle(color: ink, fontSize: w * 0.2, fontWeight: FontWeight.w900, height: 0.95, letterSpacing: -w * 0.006)),
          ),
        ),
        Positioned(
          right: w * 0.035,
          top: h * 0.16,
          bottom: h * 0.08,
          width: w * 0.15,
          child: Column(children: [
            Container(
              width: w * 0.13,
              height: w * 0.13,
              alignment: Alignment.center,
              decoration: ShapeDecoration(color: ink, shape: const M3CookieBorder(lobes: 8, amplitude: 0.1)),
              child: AppLogo(size: w * 0.11, color: s.primaryContainer),
            ),
            SizedBox(height: w * 0.02),
            Expanded(
              child: RotatedBox(
                quarterTurns: 1,
                child: FittedBox(
                  fit: BoxFit.scaleDown,
                  alignment: Alignment.centerLeft,
                  child: Text('LASTSTATS ${widget.year}',
                      style: TextStyle(color: ink, fontSize: w * 0.12, fontWeight: FontWeight.w900, letterSpacing: -0.5)),
                ),
              ),
            ),
          ]),
        ),
        Positioned(
          left: w * 0.07,
          bottom: h * 0.08,
          right: w * 0.4,
          child: Text(tx('yr_pack_cards').toUpperCase(),
              style: TextStyle(color: ink, fontSize: w * 0.048, fontWeight: FontWeight.w900, height: 1.05, letterSpacing: 0.4)),
        ),
        Positioned(
          right: w * 0.21,
          bottom: h * 0.08,
          child: Text('N°1–$_n',
              style: TextStyle(color: ink, fontSize: w * 0.055, fontWeight: FontWeight.w800)),
        ),
      ]),
    );
  }

  @override
  Widget build(BuildContext context) {
    final s = widget.scheme;
    return LayoutBuilder(builder: (context, c) {
      final cw = c.maxWidth.isFinite ? c.maxWidth : 332.0;
      final ch = c.maxHeight.isFinite ? c.maxHeight : 470.0;
      final bottomPad = _yrInstant ? 0.0 : 12.0;
      final avail = math.max(200.0, ch - bottomPad);
      final w = math.min(cw - 40, 360.0);

      // Final layout: label, big card, then the row of the other four
      final small = _small;
      var gap = 12.0;
      var sw = (w - gap * 3) / 4, sh = sw * 1.42;
      var bw = w * 0.66, bh = bw * 1.42;
      const labelH = 40.0;
      const rowGap = 22.0;
      final hintH = small > 0 ? 30.0 : 0.0;
      final need = labelH + bh + (small > 0 ? rowGap + sh + hintH : 0);
      final k = math.min(1.0, avail / need);
      bw *= k; bh *= k; sw *= k; sh *= k; gap *= k;
      final top0 = (avail - need * k) / 2;
      final big = Rect.fromLTWH((cw - bw) / 2, top0 + labelH * k, bw, bh);
      final rowW = small * sw + math.max(0, small - 1) * gap;
      Rect slot(int i) => Rect.fromLTWH((cw - rowW) / 2 + i * (sw + gap), big.bottom + rowGap * k, sw, sh);

      // Sealed pack
      final pw = math.min(w * 0.8, avail * 0.66 / 1.42);
      final ph = pw * 1.42;
      final pc = Offset(cw / 2, avail * 0.45);
      final packRect = Rect.fromCenter(center: pc, width: pw, height: ph);

      final sealed = _t.value == 0;
      double px(Offset p) => (p.dx - packRect.left).clamp(0.0, pw).toDouble();
      return GestureDetector(
        behavior: HitTestBehavior.opaque,
        onTap: sealed ? _openPack : null,
        // Like a booster: slide a finger along the top of the pack to cut it
        // open (a light buzz every tenth, a strong one when it gives way).
        onHorizontalDragStart: sealed
            ? (d) => setState(() { _cutA = _cutB = px(d.localPosition); _cutStep = 0; })
            : null,
        onHorizontalDragUpdate: sealed
            ? (d) {
                if (_cutA < 0 || _t.value > 0) return;
                final x = px(d.localPosition);
                setState(() { _cutA = math.min(_cutA, x); _cutB = math.max(_cutB, x); });
                final p = _cutP(pw);
                final st = (p * 10).floor();
                if (st > _cutStep) { _cutStep = st; HapticFeedback.selectionClick(); }
                if (p >= 1) {
                  HapticFeedback.heavyImpact();
                  _openPack();
                }
              }
            : null,
        onHorizontalDragEnd: sealed
            ? (_) { if (_t.value == 0) setState(() { _cutA = _cutB = -1; _cutStep = 0; }); }
            : null,
        child: SizedBox(
          width: cw,
          height: ch,
          child: AnimatedBuilder(
            animation: Listenable.merge([_t, _shine, _swap, widget.pulse]),
            builder: (_, _) {
              final v = _t.value;
              final bt = widget.pulse.beat;
              final tm = widget.pulse.time;
              final fgLabel = _revealed ? widget.heroFg : _yrSoft(s);
              final kids = <Widget>[];
              // Slow lean of the big card (and its foil), plus a kick on the beat
              final still = _yrInstant || M3Motion.reduced(context);
              final tilt = still
                  ? const Offset(0.35, -0.2)
                  : Offset(math.sin(tm * 0.7) * 0.55 + bt * 0.15, math.cos(tm * 0.53) * 0.4);

              // Label above the cards
              final la = _yrIv(v, 0.15, 0.3);
              if (la > 0) {
                kids.add(Positioned(
                  key: const ValueKey('label'),
                  left: 0,
                  right: 0,
                  top: top0,
                  height: labelH * k,
                  child: Opacity(
                    opacity: la,
                    child: Center(
                      child: Text(widget.label.toUpperCase(),
                          style: TextStyle(
                              color: fgLabel,
                              fontSize: 14,
                              fontWeight: FontWeight.w800,
                              letterSpacing: 2.2,
                              shadows: _revealed ? widget.heroShadow : null)),
                    ),
                  ),
                ));
              }

              // Glow behind the big card, dancing to the music once revealed
              final ga = _yrIv(v, _bigA, _bigB);
              if (ga > 0) {
                final gs = bw * 1.5;
                kids.add(Positioned(
                  key: const ValueKey('glow'),
                  left: big.center.dx - gs / 2,
                  top: big.center.dy - gs / 2,
                  width: gs,
                  height: gs,
                  child: Opacity(
                    opacity: ga * (0.5 + 0.5 * _yrIv(v, _bigB, _flipB)),
                    child: PulseBlob(
                      pulse: widget.pulse,
                      size: gs,
                      color: (_revealed && widget.heroFg == Colors.white ? Colors.white : s.primary).withValues(alpha: 0.22),
                      spec: const PulseShapeSpec(PulseShapeKind.cookie, lobes: 10, amplitude: 0.12),
                      still: _yrInstant,
                    ),
                  ),
                ));
              }

              // The pack (until it has dropped away)
              if (v < _dropB) {
                final tear = Curves.easeInCubic.transform(_yrIv(v, 0, _tearB));
                final drop = Curves.easeInCubic.transform(_yrIv(v, _dropA, _dropB));
                final idle = v == 0 && !_yrInstant;
                final bob = idle ? math.sin(tm * 1.6) * 5 : 0.0;
                final sc = idle ? 1 + 0.018 * bt : 1.0;
                final face = _packFace(pw, ph);
                final cut = ph * 0.12;
                final cp = _t.value > 0 ? 1.0 : _cutP(pw);
                kids.add(Positioned.fromRect(
                  key: const ValueKey('packBody'),
                  rect: packRect,
                  child: Opacity(
                    opacity: 1 - drop,
                    child: Transform.translate(
                      offset: Offset(0, bob + drop * ch * 0.7),
                      child: Transform.scale(
                        scale: sc,
                        child: ClipRect(clipper: _YrRectClip(Rect.fromLTWH(0, cut, pw, ph - cut)), child: face),
                      ),
                    ),
                  ),
                ));
                // Top strip: follows the finger, then tears off
                kids.add(Positioned.fromRect(
                  key: const ValueKey('packTop'),
                  rect: packRect,
                  child: Opacity(
                    opacity: 1 - tear,
                    child: Transform.translate(
                      offset: Offset(tear * pw * 0.25, bob - tear * ch * 0.3 - cp * 5),
                      child: Transform.rotate(
                        angle: -0.4 * tear - 0.05 * cp,
                        alignment: Alignment.topLeft,
                        child: Transform.scale(
                          scale: sc,
                          child: ClipRect(clipper: _YrRectClip(Rect.fromLTWH(0, 0, pw, cut)), child: face),
                        ),
                      ),
                    ),
                  ),
                ));
              }

              // Glowing cut following the finger along the tear line
              if (v == 0 && _cutA >= 0 && _cutB > _cutA) {
                final y = packRect.top + ph * 0.12 + math.sin(tm * 1.6) * 5;
                kids.add(Positioned(
                  key: const ValueKey('cut'),
                  left: packRect.left + _cutA,
                  width: _cutB - _cutA,
                  top: y - 1.5,
                  height: 3,
                  child: DecoratedBox(
                    decoration: BoxDecoration(
                      color: Colors.white,
                      borderRadius: BorderRadius.circular(2),
                      boxShadow: [
                        BoxShadow(color: s.primary.withValues(alpha: 0.9), blurRadius: 10, spreadRadius: 1),
                        const BoxShadow(color: Colors.white, blurRadius: 4),
                      ],
                    ),
                  ),
                ));
              }

              // Hint under the sealed pack
              if (v == 0 && !_yrInstant) {
                kids.add(Positioned(
                  key: const ValueKey('hint'),
                  left: 24,
                  right: 24,
                  top: packRect.bottom + 18,
                  child: Column(children: [
                    Transform.translate(
                      offset: Offset(math.sin(tm * 2.6) * 14, 0),
                      child: Icon(Icons.swipe_right_rounded, color: s.primary, size: 28),
                    ),
                    const SizedBox(height: 4),
                    Text(tx('yr_pack_hint'),
                        textAlign: TextAlign.center,
                        style: TextStyle(color: s.onSurface, fontSize: 15, fontWeight: FontWeight.w700)),
                  ]),
                ));
              }

              final done = _t.isCompleted;
              if (!done) {
                // Cards #5 -> #2, dealt face down and turned face up as they land
                for (var kx = 0; kx < small; kx++) {
                  final p = _yrIv(v, _cardA(kx), _cardA(kx) + _cardLen);
                  if (p <= 0) continue;
                  final idx = small - kx; // 4, 3, 2, 1
                  final dst = slot(idx - 1);
                  final e = Curves.easeOutBack.transform(p);
                  final ctr = Offset.lerp(pc, dst.center, e)!;
                  final scl = 0.6 + 0.4 * Curves.easeOut.transform(p);
                  final ang = math.pi * (1 - Curves.easeInOut.transform(_yrIv(p, 0.35, 1)));
                  kids.add(Positioned(
                    key: ValueKey('card$idx'),
                    left: ctr.dx - sw / 2,
                    top: ctr.dy - sh / 2,
                    width: sw,
                    height: sh,
                    child: Transform.rotate(
                      angle: (1 - p) * 0.5 * (kx.isEven ? 1 : -1),
                      child: Transform.scale(scale: scl, child: _flip(ang, _smallFace(idx, sw, sh), _back(sw, sh))),
                    ),
                  ));
                }

                // #1: arrives face down, trembles, flips
                if (ga > 0 && widget.items.isNotEmpty) {
                  final e = Curves.easeOutCubic.transform(ga);
                  final ctr = Offset.lerp(pc, big.center, e)!;
                  final sus = _yrIv(v, _bigB, _flipA);
                  final fl = _yrIv(v, _flipA, _flipB);
                  final settle = _yrIv(v, _flipB, 1);
                  final shake = math.sin(sus * math.pi * 18) * 0.045 * sus * (1 - fl);
                  final scl = (0.45 + 0.55 * e) * (1 + 0.06 * math.sin(sus * math.pi * 5) * (1 - fl)) *
                      (1 + 0.08 * math.sin(settle * math.pi));
                  final ang = math.pi * (1 - Curves.easeInOutCubic.transform(fl));
                  kids.add(Positioned(
                    key: const ValueKey('card0'),
                    left: ctr.dx - bw / 2,
                    top: ctr.dy - bh / 2,
                    width: bw,
                    height: bh,
                    child: Transform.rotate(
                      angle: shake,
                      child: Transform.scale(
                        scale: scl,
                        child: _flip(ang, _bigFace(0, bw, bh, tilt), _back(bw, bh)),
                      ),
                    ),
                  ));
                }
              } else {
                // Collection laid out: big card + small ones, tap to swap
                final sv = _swap.value;
                final e = M3Motion.reduced(context) ? 1.0 : Curves.easeInOutCubic.transform(sv);
                final half = sv >= 0.5;
                Rect posOf(int j, int sel, List<int> order) => j == sel ? big : slot(order.indexOf(j));
                final beatScale = _revealed && !still ? 0.02 * bt : 0.0;
                // Big card last so it is drawn on top
                final ids = [for (var j = 0; j < _n; j++) if (j != _sel) j, _sel];
                for (final j in ids) {
                  final from = posOf(j, _prevSel, _prevOrder);
                  final to = posOf(j, _sel, _order);
                  final moving = from != to;
                  final rect = Rect.lerp(from, to, e)!;
                  final isBig = moving ? (half ? j == _sel : j == _prevSel) : j == _sel;
                  // Edge-on half way: hides the switch between big / small layouts
                  final turn = moving ? math.sin(sv * math.pi) * (math.pi / 2) * 0.96 : 0.0;
                  final face = isBig
                      ? _bigFace(j, big.width, big.height, tilt)
                      : _smallFace(j, slot(0).width, slot(0).height);
                  final m = Matrix4.identity()
                    ..setEntry(3, 2, 0.0014)
                    ..rotateY(turn + (j == _sel && !moving ? tilt.dx * 0.14 : 0))
                    ..rotateX(j == _sel && !moving ? -tilt.dy * 0.1 : 0);
                  kids.add(Positioned.fromRect(
                    key: ValueKey('card$j'),
                    rect: rect,
                    child: GestureDetector(
                      onTap: j == _sel ? null : () => _pick(_order.indexOf(j)),
                      child: Transform(
                        alignment: Alignment.center,
                        transform: m,
                        child: Transform.scale(
                          scale: j == _sel ? 1 + beatScale : 1,
                          child: FittedBox(
                            fit: BoxFit.fill,
                            child: face,
                          ),
                        ),
                      ),
                    ),
                  ));
                }
                if (small > 0 && !_yrInstant) {
                  kids.add(Positioned(
                    key: const ValueKey('tapHint'),
                    left: 0,
                    right: 0,
                    top: slot(0).bottom + 10 * k,
                    child: Text(tx('yr_card_tap'),
                        textAlign: TextAlign.center,
                        style: TextStyle(
                            color: _revealed ? widget.heroFg.withValues(alpha: 0.85) : _yrSoft(s),
                            fontSize: 12,
                            fontWeight: FontWeight.w700,
                            shadows: _revealed ? widget.heroShadow : null)),
                  ));
                }
              }
              return Stack(clipBehavior: Clip.none, children: kids);
            },
          ),
        ),
      );
    });
  }
}

class _YrRectClip extends CustomClipper<Rect> {
  final Rect r;
  _YrRectClip(this.r);
  @override
  Rect getClip(Size size) => r;
  @override
  bool shouldReclip(covariant _YrRectClip old) => old.r != r;
}

// Fine vertical ridges of a heat-sealed edge.
class _YrCrimpPainter extends CustomPainter {
  final Color color;
  _YrCrimpPainter(this.color);
  @override
  void paint(Canvas canvas, Size size) {
    final p = Paint()..color = color..strokeWidth = 1.2;
    for (var x = 2.0; x < size.width; x += 4) {
      canvas.drawLine(Offset(x, 0), Offset(x, size.height), p);
    }
  }

  @override
  bool shouldRepaint(covariant _YrCrimpPainter old) => old.color != color;
}

class _YrDashPainter extends CustomPainter {
  final Color color;
  _YrDashPainter(this.color);
  @override
  void paint(Canvas canvas, Size size) {
    final p = Paint()..color = color..strokeWidth = size.height..strokeCap = StrokeCap.round;
    for (var x = 0.0; x < size.width; x += 10) {
      canvas.drawLine(Offset(x, size.height / 2), Offset(math.min(size.width, x + 5), size.height / 2), p);
    }
  }

  @override
  bool shouldRepaint(covariant _YrDashPainter old) => old.color != color;
}

// ── What links you (music twin) ────────────────────────────────────────────
// You (top left) and your twin (bottom right), joined by a glowing link that
// draws itself and throbs with the beat; two shared artists in the other
// corners. Then the sentence, with the key words in bold.
class _YrLink extends StatelessWidget {
  final ColorScheme s;
  final MusicPulse pulse;
  final String meUrl, meLabel, twinUrl, twin;
  final List<String> shared;
  final int sharedCount;
  const _YrLink({
    required this.s,
    required this.pulse,
    required this.meUrl,
    required this.meLabel,
    required this.twinUrl,
    required this.twin,
    required this.shared,
    required this.sharedCount,
  });

  Widget _person(String url, String label, int parity) => SizedBox(
        width: 130,
        height: 130,
        child: Stack(alignment: Alignment.center, children: [
          PulseBlob(
            pulse: pulse,
            size: 130,
            color: s.primary.withValues(alpha: 0.35),
            spec: const PulseShapeSpec(PulseShapeKind.cookie, lobes: 10, amplitude: 0.07),
            parity: parity,
            still: _yrInstant,
          ),
          Container(
            width: 108,
            height: 108,
            padding: const EdgeInsets.all(4),
            decoration: BoxDecoration(shape: BoxShape.circle, color: s.surface),
            child: ClipOval(child: _YrAvatar(url: url, label: label, size: 100)),
          ),
        ]),
      );

  @override
  Widget build(BuildContext context) {
    const box = 290.0;
    final base = TextStyle(color: s.onPrimaryContainer, fontSize: 17, fontWeight: FontWeight.w600, height: 1.35);
    final bold = TextStyle(color: s.primary, fontWeight: FontWeight.w900);
    final sentence = shared.length >= 2
        ? tx('yr_link_s', {'a': shared[0], 'b': shared[1], 'n': '$sharedCount'})
        : tx('yr_link_s1', {'a': shared.isEmpty ? twin : shared[0], 'n': '$sharedCount'});
    return Column(mainAxisSize: MainAxisSize.min, children: [
      FittedBox(
        fit: BoxFit.scaleDown,
        child: SizedBox(
          width: box,
          height: box,
          child: Stack(clipBehavior: Clip.none, children: [
            Positioned.fill(child: _YrLinkLine(s: s, pulse: pulse)),
            Positioned(left: 0, top: 0, child: _YrReveal(delayMs: 200, pop: true, child: _person(meUrl, meLabel, 0))),
            Positioned(right: 0, bottom: 0, child: _YrReveal(delayMs: 450, pop: true, child: _person(twinUrl, twin, 1))),
            if (shared.isNotEmpty)
              Positioned(
                right: 12,
                top: 12,
                child: _YrReveal(
                  delayMs: 1500,
                  pop: true,
                  child: Transform.rotate(
                    angle: 0.08,
                    child: _YrImg(name: shared[0], artist: '', type: 'artists', size: 104, shapeIndex: 5),
                  ),
                ),
              ),
            if (shared.length > 1)
              Positioned(
                left: 12,
                bottom: 12,
                child: _YrReveal(
                  delayMs: 1700,
                  pop: true,
                  child: Transform.rotate(
                    angle: -0.08,
                    child: _YrImg(name: shared[1], artist: '', type: 'artists', size: 104, shapeIndex: 3),
                  ),
                ),
              ),
          ]),
        ),
      ),
      const SizedBox(height: 22),
      _YrReveal(
        delayMs: 2100,
        child: Text.rich(_yrRich(sentence, base, bold), textAlign: TextAlign.center),
      ),
      if (shared.length > 2) ...[
        const SizedBox(height: 14),
        Wrap(
          alignment: WrapAlignment.center,
          spacing: 8,
          runSpacing: 8,
          children: [
            for (var i = 2; i < shared.length; i++)
              _YrReveal(
                delayMs: 2500 + (i - 2) * 140,
                child: Chip(
                  label: Text(shared[i], style: TextStyle(fontWeight: FontWeight.w700, color: s.onPrimaryContainer)),
                  backgroundColor: s.primaryContainer,
                  side: BorderSide.none,
                ),
              ),
          ],
        ),
      ],
    ]);
  }
}

// The link itself: draws from you to your twin, then glows on each beat.
class _YrLinkLine extends StatefulWidget {
  final ColorScheme s;
  final MusicPulse pulse;
  const _YrLinkLine({required this.s, required this.pulse});

  @override
  State<_YrLinkLine> createState() => _YrLinkLineState();
}

class _YrLinkLineState extends State<_YrLinkLine> with SingleTickerProviderStateMixin {
  late final AnimationController _c;
  Timer? _t;

  @override
  void initState() {
    super.initState();
    _c = AnimationController(vsync: this, duration: const Duration(milliseconds: 900));
    if (_yrInstant) {
      _c.value = 1;
    } else {
      _t = Timer(const Duration(milliseconds: 650), () {
        if (!mounted) return;
        _c.forward();
      });
    }
  }

  @override
  void dispose() {
    _t?.cancel();
    _c.dispose();
    super.dispose();
  }

  @override
  Widget build(BuildContext context) {
    final s = widget.s;
    return Stack(children: [
      Positioned.fill(
        child: CustomPaint(
          painter: _YrLinkPainter(
            repaint: Listenable.merge([_c, widget.pulse]),
            progress: _c,
            pulse: widget.pulse,
            a: s.primary,
            b: s.tertiary,
          ),
        ),
      ),
      // Node in the middle once the link is complete
      Center(
        child: AnimatedBuilder(
          animation: _c,
          builder: (_, child) => Opacity(
            opacity: _yrIv(_c.value, 0.8, 1),
            child: Transform.scale(scale: Curves.easeOutBack.transform(_yrIv(_c.value, 0.8, 1)), child: child),
          ),
          child: Container(
            width: 46,
            height: 46,
            decoration: ShapeDecoration(color: s.tertiaryContainer, shape: const M3CookieBorder(lobes: 8, amplitude: 0.1)),
            child: Icon(Icons.join_inner_rounded, color: s.onTertiaryContainer, size: 26),
          ),
        ),
      ),
    ]);
  }
}

class _YrLinkPainter extends CustomPainter {
  final Animation<double> progress;
  final MusicPulse pulse;
  final Color a, b;
  _YrLinkPainter({required Listenable repaint, required this.progress, required this.pulse, required this.a, required this.b})
      : super(repaint: repaint);

  @override
  void paint(Canvas canvas, Size size) {
    final p = Curves.easeInOutCubic.transform(progress.value);
    if (p <= 0) return;
    final from = const Offset(65, 65);
    final to = Offset(size.width - 65, size.height - 65);
    final end = Offset.lerp(from, to, p)!;
    final bt = _yrInstant ? 0.0 : pulse.beat;
    final shader = LinearGradient(colors: [a, b]).createShader(Rect.fromPoints(from, to));
    // Glow
    canvas.drawLine(
      from,
      end,
      Paint()
        ..shader = shader
        ..strokeWidth = 34 + 14 * bt
        ..strokeCap = StrokeCap.round
        ..color = a.withValues(alpha: 0.45)
        ..maskFilter = MaskFilter.blur(BlurStyle.normal, 14 + 8 * bt),
    );
    // Core
    canvas.drawLine(
      from,
      end,
      Paint()
        ..shader = shader
        ..strokeWidth = 16 + 6 * bt
        ..strokeCap = StrokeCap.round,
    );
  }

  @override
  bool shouldRepaint(covariant _YrLinkPainter old) => old.a != a || old.b != b;
}

// Cover behind a card pack: not shown while the pack is sealed, fades in
// once #1 is flipped.
class _YrVeil extends StatelessWidget {
  final int kind;
  final bool veiled;
  final Widget child;
  const _YrVeil({required this.kind, required this.veiled, required this.child});

  @override
  Widget build(BuildContext context) {
    return TweenAnimationBuilder<double>(
      tween: Tween(end: veiled && kind != 0 ? 1.0 : 0.0),
      duration: Duration(milliseconds: veiled ? 250 : 900),
      curve: M3Motion.emphasizedDecelerate,
      child: child,
      builder: (_, v, c) => v <= 0.001 ? c! : Opacity(opacity: 1 - v, child: c),
    );
  }
}
