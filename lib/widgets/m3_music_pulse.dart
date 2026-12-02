// lib/widgets/m3_music_pulse.dart
// ══════════════════════════════════════════════════════════════════════════
//  Music-reactive motion, without a microphone and without an audio decoder.
//
//  The 30 s previews are MP3 files. Every MP3 granule (576 samples, ~13 ms)
//  stores a "global_gain" (its quantizer step) in the frame side info. It
//  follows the loudness closely (it is the very field mp3gain edits), so
//  reading it gives the loudness curve of the whole preview in a few ms:
//    • level  — how loud the music is right now (0..1)
//    • tempo  — autocorrelation of the onsets (checked on real previews:
//               Without Me 112, One More Time 123, Lose Yourself 86 = 172/2)
//    • phase  — where the beats fall.
//  While the player runs, [MusicPulse] turns the play position into `level`
//  and `beat` (a kick on every beat that fades out) for the shapes to dance
//  to. Paused / no curve (web: the CDN refuses cross-origin reads) → a slow
//  idle "breathing", so the shapes are never frozen.
// ══════════════════════════════════════════════════════════════════════════

import 'dart:math' as math;
import 'package:flutter/foundation.dart';
import 'package:flutter/scheduler.dart';
import 'package:flutter/widgets.dart';
import '../theme/m3_shapes.dart';

/// Loudness curve + tempo of one preview.
class PulseTrack {
  final Float32List level; // 0..1, one value per granule
  final Float32List onset; // 0..1, how much the loudness jumps there
  final double rate;       // granules per second
  final double bpm;        // 0 = no clear tempo
  final double phase;      // time (s) of a beat
  const PulseTrack(this.level, this.onset, this.rate, this.bpm, this.phase);
}

const _kBr1 = [0, 32, 40, 48, 56, 64, 80, 96, 112, 128, 160, 192, 224, 256, 320];
const _kBr2 = [0, 8, 16, 24, 32, 40, 48, 56, 64, 80, 96, 112, 128, 144, 160];

/// Reads the loudness curve of an MP3 (Layer III) file. Returns null when the
/// bytes are not an MP3 or are too short. Pure Dart: safe in an isolate.
PulseTrack? analyzeMp3Pulse(Uint8List b) {
  var i = 0;
  // ID3v2 tag at the start: skip it (size is a "syncsafe" integer).
  if (b.length > 10 && b[0] == 0x49 && b[1] == 0x44 && b[2] == 0x33) {
    i = 10 + ((b[6] & 0x7f) << 21 | (b[7] & 0x7f) << 14 | (b[8] & 0x7f) << 7 | (b[9] & 0x7f));
    if (b[5] & 0x10 != 0) i += 10;
  }
  final gains = <double>[];
  var sampleRate = 0;
  while (i + 40 < b.length) {
    if (b[i] != 0xFF || (b[i + 1] & 0xE0) != 0xE0) { i++; continue; }
    final ver = (b[i + 1] >> 3) & 3; // 3 = MPEG1, 2 = MPEG2, 0 = MPEG2.5
    final layer = (b[i + 1] >> 1) & 3; // 1 = Layer III
    final prot = b[i + 1] & 1;
    final bri = b[i + 2] >> 4;
    final sri = (b[i + 2] >> 2) & 3;
    final pad = (b[i + 2] >> 1) & 1;
    final mode = b[i + 3] >> 6;
    if (layer != 1 || ver == 1 || bri == 0 || bri == 15 || sri == 3) { i++; continue; }
    final m1 = ver == 3;
    final sr = (ver == 3 ? const [44100, 48000, 32000] : ver == 2 ? const [22050, 24000, 16000] : const [11025, 12000, 8000])[sri];
    final br = (m1 ? _kBr1 : _kBr2)[bri] * 1000;
    final len = (m1 ? 144 : 72) * br ~/ sr + pad;
    if (len < 24) { i++; continue; }
    // A real frame is followed by another one: rejects false syncs in the data.
    final nx = i + len;
    if (nx + 1 < b.length && (b[nx] != 0xFF || (b[nx + 1] & 0xE0) != 0xE0)) { i++; continue; }
    sampleRate = sr;
    final nch = mode == 3 ? 1 : 2;
    var bit = (i + 4 + (prot == 0 ? 2 : 0)) * 8;
    int rd(int n) {
      var v = 0;
      for (var k = 0; k < n; k++) {
        v = (v << 1) | ((b[bit >> 3] >> (7 - (bit & 7))) & 1);
        bit++;
      }
      return v;
    }
    // Side info: header fields, then per granule / channel:
    // part2_3_length(12) big_values(9) global_gain(8) + the rest.
    final int granules, rest;
    if (m1) {
      rd(9); rd(nch == 1 ? 5 : 3); rd(4 * nch);
      granules = 2; rest = 59 - 29;
    } else {
      rd(8); rd(nch == 1 ? 1 : 2);
      granules = 1; rest = 63 - 29;
    }
    for (var g = 0; g < granules; g++) {
      var s = 0;
      for (var c = 0; c < nch; c++) {
        rd(12); rd(9);
        s += rd(8);
        rd(rest);
      }
      gains.add(s / nch);
    }
    i = nx;
  }
  final n = gains.length;
  if (n < 200 || sampleRate == 0) return null; // < ~3 s: not worth it
  final rate = sampleRate / 576;

  // Level: robust min/max (a few silent or clipped granules don't count).
  final sorted = [...gains]..sort();
  final lo = sorted[(n * 0.08).floor()];
  final hi = sorted[(n * 0.97).floor()];
  final span = math.max(4.0, hi - lo);
  final level = Float32List(n);
  for (var k = 0; k < n; k++) {
    final a = gains[math.max(0, k - 1)], c = gains[math.min(n - 1, k + 1)];
    level[k] = (((a + 2 * gains[k] + c) / 4 - lo) / span).clamp(0.0, 1.0).toDouble();
  }

  // Onsets: how far the loudness jumps above the last ~80 ms.
  final od = Float64List(n);
  for (var k = 1; k < n; k++) {
    final from = math.max(0, k - 6);
    var m = 0.0;
    for (var j = from; j < k; j++) { m += gains[j]; }
    od[k] = math.max(0, gains[k] - m / (k - from));
  }
  final ods = [...od]..sort();
  final odHi = math.max(1e-6, ods[(n * 0.97).floor()]);
  final onset = Float32List(n);
  for (var k = 0; k < n; k++) { onset[k] = (od[k] / odHi).clamp(0.0, 1.0).toDouble(); }

  // Tempo: autocorrelation of the (centred) onsets, 70..180 BPM.
  var mu = 0.0;
  for (final v in od) { mu += v; }
  mu /= n;
  final oc = Float64List(n);
  for (var k = 0; k < n; k++) { oc[k] = od[k] - mu; }
  var bestBpm = 0.0, best = -1e18, sum = 0.0, cnt = 0;
  for (var bpm = 70.0; bpm <= 180.0; bpm += 0.5) {
    final lag = rate * 60 / bpm;
    final l0 = lag.floor();
    final fr = lag - l0;
    var s = 0.0;
    for (var k = 0; k + l0 + 1 < n; k++) {
      s += oc[k] * (oc[k + l0] * (1 - fr) + oc[k + l0 + 1] * fr);
    }
    sum += s; cnt++;
    if (s > best) { best = s; bestBpm = bpm; }
  }
  final mean = sum / cnt;
  // No clear peak (ambient, spoken word…): no beat grid, onsets only.
  if (best <= 0 || best < mean.abs() * 1.6) bestBpm = 0;
  // Slow songs: kick on the half beat, it reads better on screen.
  if (bestBpm > 0 && bestBpm < 80) bestBpm *= 2;

  var phase = 0.0;
  if (bestBpm > 0) {
    final lag = rate * 60 / bestBpm;
    var bp = 0.0, bs = -1.0;
    for (var p = 0.0; p < lag; p += 1) {
      var s = 0.0;
      for (var x = p; x < n; x += lag) { s += od[x.round().clamp(0, n - 1)]; }
      if (s > bs) { bs = s; bp = p; }
    }
    phase = bp / rate;
  }
  return PulseTrack(level, onset, rate, bestBpm, phase);
}

/// Live `level` / `beat` values, updated every frame from the play position.
/// Listen to it with an AnimatedBuilder: only the listeners repaint.
class MusicPulse extends ChangeNotifier {
  PulseTrack? _track;
  bool _playing = false;
  double _gain = 1;
  int _posMs = 0;
  int _stampUs = 0;
  final Stopwatch _clock = Stopwatch()..start();
  Ticker? _ticker;
  Duration _last = Duration.zero;

  /// Loudness now, smoothed (0..1).
  double level = 0;
  /// Kick that jumps to ~1 on each beat and fades out (0..1).
  double beat = 0;
  /// Number of the current beat (to alternate effects between shapes).
  int beatIndex = 0;
  /// Running time in seconds (for idle motion).
  double time = 0;

  bool get playing => _playing;
  bool get hasTrack => _track != null;

  void attach(TickerProvider vsync) {
    _ticker ??= vsync.createTicker(_tick)..start();
  }

  /// Off (reduced motion / eco mode): no frame callbacks at all.
  set enabled(bool on) {
    final t = _ticker;
    if (t == null) return;
    if (on && !t.isActive) {
      _last = Duration.zero;
      t.start();
    } else if (!on && t.isActive) {
      // No notify here: this is set from a build method.
      t.stop();
      level = 0;
      beat = 0;
    }
  }

  void setTrack(PulseTrack? t) => _track = t;

  void setPlaying(bool p) {
    if (p == _playing) return;
    _posMs = (_posSec * 1000).round();
    _stampUs = _clock.elapsedMicroseconds;
    _playing = p;
  }

  void setPosition(Duration p) {
    _posMs = p.inMilliseconds;
    _stampUs = _clock.elapsedMicroseconds;
  }

  /// Player volume (fade-in / fade-out), so the shapes calm down with it.
  void setGain(double g) => _gain = g.clamp(0.0, 1.0).toDouble();

  // Position between two player updates: extrapolated (max 1 s ahead).
  double get _posSec {
    var ms = _posMs.toDouble();
    if (_playing) ms += math.min(1000.0, (_clock.elapsedMicroseconds - _stampUs) / 1000);
    return ms / 1000;
  }

  void _tick(Duration el) {
    final dt = _last == Duration.zero ? 1 / 60 : ((el - _last).inMicroseconds / 1e6).clamp(0.0, 0.1).toDouble();
    _last = el;
    time += dt;
    double tl;
    var tb = 0.0;
    final t = _track;
    if (_playing && t != null) {
      final pos = _posSec;
      final x = pos * t.rate;
      final k = x.floor().clamp(0, t.level.length - 1);
      final k2 = math.min(t.level.length - 1, k + 1);
      final f = (x - x.floor()).clamp(0.0, 1.0);
      tl = (t.level[k] * (1 - f) + t.level[k2] * f) * _gain;
      if (t.bpm > 0) {
        final bl = 60 / t.bpm;
        final rel = pos - t.phase;
        final since = ((rel % bl) + bl) % bl;
        beatIndex = (rel / bl).floor();
        // Strong beats kick harder: onset strength around the beat.
        final at = ((pos - since) * t.rate).round();
        var st = 0.0;
        for (var j = at - 3; j <= at + 3; j++) {
          if (j >= 0 && j < t.onset.length && t.onset[j] > st) st = t.onset[j];
        }
        tb = math.exp(-since / 0.12) * (0.45 + 0.55 * st) * _gain;
      } else {
        tb = t.onset[k] * _gain;
        if (tb > 0.7 && beat < 0.4) beatIndex++;
      }
    } else if (_playing) {
      tl = 0.32 + 0.1 * math.sin(time * 2.1); // no curve: soft sway
    } else {
      tl = 0.08 + 0.05 * math.sin(time * 0.9); // paused: breathing
    }
    level += (tl - level) * (1 - math.exp(-dt / (tl > level ? 0.04 : 0.22)));
    beat = tb > beat ? tb : beat + (tb - beat) * (1 - math.exp(-dt / 0.1));
    notifyListeners();
  }

  @override
  void dispose() {
    _ticker?.dispose();
    super.dispose();
  }
}

// ── Shapes that dance ──────────────────────────────────────────────────────

/// One Material shape: a soft cookie/flower (its bumps deepen on the beat,
/// i.e. it morphs), a pill or an arch.
enum PulseShapeKind { cookie, pill, arch }

class PulseShapeSpec {
  final PulseShapeKind kind;
  final int lobes;
  final double amplitude;
  final bool outline;
  const PulseShapeSpec(this.kind, {this.lobes = 8, this.amplitude = 0.08, this.outline = false});
}

/// The cast of shapes floating around the slides (Material 3 Expressive set).
const List<PulseShapeSpec> kPulseShapes = [
  PulseShapeSpec(PulseShapeKind.cookie, lobes: 4, amplitude: 0.22),  // clover
  PulseShapeSpec(PulseShapeKind.pill),
  PulseShapeSpec(PulseShapeKind.cookie, lobes: 12, amplitude: 0.08), // burst
  PulseShapeSpec(PulseShapeKind.arch),
  PulseShapeSpec(PulseShapeKind.cookie, lobes: 6, amplitude: 0.26, outline: true), // flower
  PulseShapeSpec(PulseShapeKind.cookie, lobes: 8, amplitude: 0.07),  // cookie
  PulseShapeSpec(PulseShapeKind.cookie, lobes: 5, amplitude: 0.3),   // star
];

Path pulseShapePath(PulseShapeSpec s, Rect r, {double morph = 0}) {
  switch (s.kind) {
    case PulseShapeKind.pill:
      final h = r.height * 0.46;
      final rr = Rect.fromCenter(center: r.center, width: r.width, height: h);
      return Path()..addRRect(RRect.fromRectAndRadius(rr, Radius.circular(h / 2)));
    case PulseShapeKind.arch:
      final w = r.width * 0.82;
      final rr = Rect.fromCenter(center: r.center, width: w, height: r.height);
      return Path()
        ..addRRect(RRect.fromRectAndCorners(rr,
            topLeft: Radius.circular(w / 2), topRight: Radius.circular(w / 2),
            bottomLeft: Radius.circular(w * 0.16), bottomRight: Radius.circular(w * 0.16)));
    case PulseShapeKind.cookie:
      // The cookie outline costs ~180 trig steps: build it once per (lobes,
      // amplitude rounded to 0.005) in a 100x100 box, then only scale it.
      final amp = (s.amplitude * (1 + morph)).clamp(0.0, 0.45).toDouble();
      final key = s.lobes * 1000 + (amp * 200).round();
      final unit = _cookieCache[key] ??= () {
        if (_cookieCache.length > 400) _cookieCache.clear();
        return M3CookieBorder(lobes: s.lobes, amplitude: (amp * 200).round() / 200)
            .getOuterPath(const Rect.fromLTWH(0, 0, 100, 100));
      }();
      final m = Float64List(16)
        ..[0] = r.width / 100
        ..[5] = r.height / 100
        ..[10] = 1
        ..[12] = r.left
        ..[13] = r.top
        ..[15] = 1;
      return unit.transform(m);
  }
}

final Map<int, Path> _cookieCache = {};

/// Shapes floating along the top and bottom edges of the screen (the middle
/// stays free for the text). They drift, turn, swell with the loudness and
/// kick on the beat; each new [layout] glides them to new places.
class PulseShapeField extends StatefulWidget {
  final MusicPulse pulse;
  final List<Color> colors;
  final int layout;
  final bool calm;     // fewer, softer shapes (busy slides)
  final bool still;    // reduced motion: placed, never moving
  final Color? glow;
  const PulseShapeField({
    super.key,
    required this.pulse,
    required this.colors,
    required this.layout,
    this.calm = false,
    this.still = false,
    this.glow,
  });

  @override
  State<PulseShapeField> createState() => _PulseShapeFieldState();
}

class _Slot {
  final double x, y, size, rot;
  const _Slot(this.x, this.y, this.size, this.rot);
}

_Slot _lerpSlot(_Slot a, _Slot b, double t) => _Slot(
      a.x + (b.x - a.x) * t,
      a.y + (b.y - a.y) * t,
      a.size + (b.size - a.size) * t,
      a.rot + (b.rot - a.rot) * t,
    );

class _PulseShapeFieldState extends State<PulseShapeField> with SingleTickerProviderStateMixin {
  late final AnimationController _move =
      AnimationController(vsync: this, duration: const Duration(milliseconds: 1200), value: 1);
  late List<_Slot> _from = _slots(widget.layout);
  late List<_Slot> _to = _from;

  static List<_Slot> _slots(int seed) {
    final r = math.Random(seed * 7919 + 13);
    double rnd(double a, double b) => a + r.nextDouble() * (b - a);
    final n = kPulseShapes.length;
    final out = <_Slot>[];
    // Top band, bottom band, and one shape peeking from a side.
    for (var i = 0; i < n; i++) {
      final zone = i % 3; // 0 top, 1 bottom, 2 side
      final double x, y;
      switch (zone) {
        case 0:
          x = rnd(-0.08, 1.08);
          y = rnd(-0.04, 0.13);
        case 1:
          x = rnd(-0.08, 1.08);
          y = rnd(0.86, 1.04);
        default:
          x = r.nextBool() ? rnd(-0.12, -0.02) : rnd(1.02, 1.12);
          y = rnd(0.22, 0.78);
      }
      out.add(_Slot(x, y, rnd(0.2, 0.36), rnd(0, math.pi * 2)));
    }
    return out;
  }

  @override
  void didUpdateWidget(PulseShapeField old) {
    super.didUpdateWidget(old);
    if (old.layout != widget.layout) {
      // Start from where the shapes are right now (even mid-move).
      final v = M3Curve.ease(_move.value);
      _from = [for (var i = 0; i < _to.length; i++) _lerpSlot(_from[i], _to[i], v)];
      _to = _slots(widget.layout);
      if (widget.still) {
        _from = _to;
        _move.value = 1;
      } else {
        _move.forward(from: 0);
      }
    }
  }

  @override
  void dispose() {
    _move.dispose();
    super.dispose();
  }

  @override
  Widget build(BuildContext context) {
    return IgnorePointer(
      child: RepaintBoundary(
        child: CustomPaint(
          size: Size.infinite,
          painter: _FieldPainter(
            repaint: Listenable.merge([widget.pulse, _move]),
            pulse: widget.pulse,
            move: _move,
            from: () => _from,
            to: () => _to,
            colors: widget.colors,
            calm: widget.calm,
            still: widget.still,
            glow: widget.glow,
          ),
        ),
      ),
    );
  }
}

/// Spring-like ease with a small overshoot (shapes "land" in place).
class M3Curve {
  static double ease(double t) => const Cubic(0.39, 1.29, 0.35, 0.98).transform(t.clamp(0.0, 1.0));
}

class _FieldPainter extends CustomPainter {
  final MusicPulse pulse;
  final AnimationController move;
  final List<_Slot> Function() from, to;
  final List<Color> colors;
  final bool calm, still;
  final Color? glow;
  _FieldPainter({
    required Listenable repaint,
    required this.pulse,
    required this.move,
    required this.from,
    required this.to,
    required this.colors,
    required this.calm,
    required this.still,
    required this.glow,
  }) : super(repaint: repaint);

  @override
  void paint(Canvas canvas, Size size) {
    final lv = still ? 0.0 : pulse.level;
    final bt = still ? 0.0 : pulse.beat;
    final tm = still ? 0.0 : pulse.time;
    final side = size.shortestSide;

    // Soft colour glows in two corners, breathing with the music.
    if (glow != null) {
      for (final c in [Offset(size.width * 0.1, size.height * 0.02), Offset(size.width * 0.95, size.height * 0.98)]) {
        final r = side * (0.75 + 0.18 * lv + 0.08 * bt);
        canvas.drawCircle(
          c,
          r,
          Paint()
            ..shader = RadialGradient(colors: [
              glow!.withValues(alpha: 0.30 * (0.55 + 0.45 * lv)),
              glow!.withValues(alpha: 0),
            ]).createShader(Rect.fromCircle(center: c, radius: r)),
        );
      }
    }

    final v = M3Curve.ease(move.value);
    final a = from(), b = to();
    final n = calm ? 4 : kPulseShapes.length;
    for (var i = 0; i < n && i < a.length && i < b.length; i++) {
      final s = _lerpSlot(a[i], b[i], v);
      final spec = kPulseShapes[i];
      // Each shape gets the kick on every other beat: call and response.
      final mine = (pulse.beatIndex + i) % 2 == 0;
      final kick = bt * (mine ? 1.0 : 0.45);
      final depth = 0.6 + 0.4 * ((i * 37) % 10) / 10;
      final dim = side * s.size * (1 + 0.10 * lv * depth + 0.14 * kick);
      final drift = Offset(math.sin(tm * 0.35 + i * 1.7) * side * 0.018, math.cos(tm * 0.3 + i * 2.3) * side * 0.022);
      final c = Offset(s.x * size.width, s.y * size.height) + drift;
      final rot = s.rot + tm * (0.08 + 0.05 * (i % 3)) * (i.isEven ? 1 : -1) + lv * 0.35 * (i.isEven ? 1 : -1);
      final col = colors[i % colors.length];
      final path = pulseShapePath(spec, Rect.fromCenter(center: Offset.zero, width: dim, height: dim), morph: kick * 0.9);
      canvas.save();
      canvas.translate(c.dx, c.dy);
      canvas.rotate(rot);
      if (spec.outline) {
        canvas.drawPath(
            path,
            Paint()
              ..style = PaintingStyle.stroke
              ..strokeWidth = dim * 0.07
              ..color = col.withValues(alpha: calm ? 0.45 : 0.8));
      } else {
        canvas.drawPath(path, Paint()..color = col.withValues(alpha: col.a * (calm ? 0.55 : 1)));
      }
      canvas.restore();
    }
  }

  @override
  bool shouldRepaint(covariant _FieldPainter old) =>
      old.colors != colors || old.calm != calm || old.still != still || old.glow != glow;
}

/// A single shape behind a big number: turns slowly, swells with the music,
/// its bumps deepen on each beat.
class PulseBlob extends StatelessWidget {
  final MusicPulse pulse;
  final double size;
  final Color color;
  final PulseShapeSpec spec;
  final bool still;
  /// Set it on neighbouring blobs (0, 1, 2…): they then kick on alternate beats.
  final int? parity;
  final Widget? child;
  const PulseBlob({
    super.key,
    required this.pulse,
    required this.size,
    required this.color,
    this.spec = const PulseShapeSpec(PulseShapeKind.cookie, lobes: 9, amplitude: 0.1),
    this.still = false,
    this.parity,
    this.child,
  });

  @override
  Widget build(BuildContext context) {
    return SizedBox(
      width: size,
      height: size,
      child: Stack(alignment: Alignment.center, clipBehavior: Clip.none, children: [
        Positioned.fill(
          child: IgnorePointer(
            child: RepaintBoundary(
              child: CustomPaint(
                painter: _BlobPainter(pulse, color, spec, still, parity),
              ),
            ),
          ),
        ),
        ?child,
      ]),
    );
  }
}

class _BlobPainter extends CustomPainter {
  final MusicPulse pulse;
  final Color color;
  final PulseShapeSpec spec;
  final bool still;
  final int? parity;
  _BlobPainter(this.pulse, this.color, this.spec, this.still, this.parity) : super(repaint: still ? null : pulse);

  @override
  void paint(Canvas canvas, Size size) {
    final lv = still ? 0.0 : pulse.level;
    final p = parity;
    final bt = still ? 0.0 : pulse.beat * (p == null || (pulse.beatIndex + p) % 2 == 0 ? 1.0 : 0.35);
    final d = size.shortestSide * (0.92 + 0.06 * lv + 0.08 * bt);
    final c = size.center(Offset.zero);
    canvas.save();
    canvas.translate(c.dx, c.dy);
    canvas.rotate(still ? 0 : pulse.time * 0.25 * (p != null && p.isOdd ? -1 : 1));
    final path = pulseShapePath(spec, Rect.fromCenter(center: Offset.zero, width: d, height: d), morph: bt * 1.1);
    canvas.drawPath(path, Paint()..color = color);
    canvas.restore();
  }

  @override
  bool shouldRepaint(covariant _BlobPainter old) => old.color != color || old.spec != spec || old.still != still || old.parity != parity;
}
