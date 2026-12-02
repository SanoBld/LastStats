import 'dart:math' as math;
import 'package:flutter/material.dart';

// Holographic foil laid over a collectible card: a band of tonal rainbow that
// slides with the tilt, a soft glare where the light hits, and small
// four-point sparkles that light up when the card faces them.
// [tilt] is the card's lean (-1..1 on both axes), [strength] 0..1 (higher
// tiers shine more), [twinkle] a running time in seconds (sparkles blink),
// [beat] 0..1 (music kick: the foil flashes a little).
class HoloFoil extends StatelessWidget {
  final Offset tilt;
  final double strength;
  final double twinkle;
  final double beat;
  final int seed;
  final int sparkles;
  final List<Color>? colors;
  final BorderRadius radius;
  const HoloFoil({
    super.key,
    required this.tilt,
    this.strength = 1,
    this.twinkle = 0,
    this.beat = 0,
    this.seed = 1,
    this.sparkles = 14,
    this.colors,
    this.radius = BorderRadius.zero,
  });

  @override
  Widget build(BuildContext context) {
    if (strength <= 0.01) return const SizedBox.expand();
    return IgnorePointer(
      child: ClipRRect(
        borderRadius: radius,
        child: CustomPaint(
          size: Size.infinite,
          painter: _HoloPainter(tilt, strength, twinkle, beat, seed, sparkles, colors),
        ),
      ),
    );
  }
}

class _HoloPainter extends CustomPainter {
  final Offset tilt;
  final double strength, twinkle, beat;
  final int seed, sparkles;
  final List<Color>? colors;
  _HoloPainter(this.tilt, this.strength, this.twinkle, this.beat, this.seed, this.sparkles, this.colors);

  // Same sparkle layout for a given seed, computed once.
  static final Map<int, List<(double, double, double, double)>> _layouts = {};
  static List<(double, double, double, double)> _layout(int seed, int n) =>
      _layouts.putIfAbsent(seed * 1000 + n, () {
        final r = math.Random(seed);
        return [for (var i = 0; i < n; i++) (r.nextDouble(), r.nextDouble(), 0.5 + r.nextDouble(), r.nextDouble() * math.pi * 2)];
      });

  @override
  void paint(Canvas canvas, Size size) {
    final rect = Offset.zero & size;
    final k = strength.clamp(0.0, 1.0);
    final tx = tilt.dx.clamp(-1.0, 1.0), ty = tilt.dy.clamp(-1.0, 1.0);

    // 1. Rainbow band: a diagonal gradient whose position follows the tilt.
    final cs = colors ??
        const [Color(0xFFFF8AD8), Color(0xFF8AB4FF), Color(0xFF7CFFCB), Color(0xFFFFF27A), Color(0xFFFF9E7A)];
    final shift = (tx * 0.9 + ty * 0.6);
    final band = LinearGradient(
      begin: Alignment(-1.6 + shift, -1.2),
      end: Alignment(0.4 + shift, 1.2),
      colors: [
        for (var i = 0; i < cs.length * 2; i++) cs[i % cs.length].withValues(alpha: (0.16 + 0.08 * beat) * k),
      ],
      tileMode: TileMode.mirror,
    );
    canvas.drawRect(rect, Paint()..shader = band.createShader(rect)..blendMode = BlendMode.plus);

    // 2. Glare: where the (fixed) light hits the leaning card.
    final gc = Offset(size.width * (0.5 - tx * 0.6), size.height * (0.32 - ty * 0.5));
    final gr = size.longestSide * 0.62;
    canvas.drawCircle(
      gc,
      gr,
      Paint()
        ..shader = RadialGradient(colors: [
          Colors.white.withValues(alpha: (0.24 + 0.1 * beat) * k),
          Colors.white.withValues(alpha: 0),
        ]).createShader(Rect.fromCircle(center: gc, radius: gr)),
    );

    // 3. Sparkles: each faces its own direction and lights up when the tilt
    // points at it; they also blink slowly.
    if (sparkles <= 0) return;
    final p = Paint()..color = Colors.white;
    for (final (x, y, sz, ph) in _layout(seed, sparkles)) {
      final face = math.cos(ph + tx * 2.4 - ty * 1.8);
      final blink = 0.5 + 0.5 * math.sin(twinkle * (1.2 + sz) + ph * 3);
      final a = (face * 0.7 + blink * 0.5 - 0.35 + beat * 0.3).clamp(0.0, 1.0) * k;
      if (a < 0.04) continue;
      final c = Offset(x * size.width, y * size.height);
      final r = size.shortestSide * 0.028 * sz * (0.7 + 0.5 * a);
      p.color = Colors.white.withValues(alpha: a);
      final path = Path()
        ..moveTo(c.dx, c.dy - r)
        ..quadraticBezierTo(c.dx, c.dy, c.dx + r, c.dy)
        ..quadraticBezierTo(c.dx, c.dy, c.dx, c.dy + r)
        ..quadraticBezierTo(c.dx, c.dy, c.dx - r, c.dy)
        ..quadraticBezierTo(c.dx, c.dy, c.dx, c.dy - r)
        ..close();
      canvas.drawPath(path, p);
      canvas.drawCircle(c, r * 0.9, Paint()..color = Colors.white.withValues(alpha: a * 0.25)..maskFilter = const MaskFilter.blur(BlurStyle.normal, 3));
    }
  }

  @override
  bool shouldRepaint(covariant _HoloPainter o) =>
      o.tilt != tilt || o.strength != strength || o.twinkle != twinkle || o.beat != beat || o.seed != seed || o.sparkles != sparkles;
}

// Thin light line around the card's edge, brightest on the side facing the
// light (follows the tilt): reads as a real rim catching the light.
class RimLight extends StatelessWidget {
  final Offset tilt;
  final double radius;
  final double width;
  final Color color;
  const RimLight({super.key, required this.tilt, required this.radius, this.width = 1.6, this.color = Colors.white});

  @override
  Widget build(BuildContext context) => IgnorePointer(
        child: CustomPaint(size: Size.infinite, painter: _RimPainter(tilt, radius, width, color)),
      );
}

class _RimPainter extends CustomPainter {
  final Offset tilt;
  final double radius, width;
  final Color color;
  _RimPainter(this.tilt, this.radius, this.width, this.color);

  @override
  void paint(Canvas canvas, Size size) {
    final r = RRect.fromRectAndRadius((Offset.zero & size).deflate(width / 2), Radius.circular(radius));
    final ax = (-tilt.dx).clamp(-1.0, 1.0), ay = (-tilt.dy * 0.8 - 0.4).clamp(-1.0, 1.0);
    canvas.drawRRect(
      r,
      Paint()
        ..style = PaintingStyle.stroke
        ..strokeWidth = width
        ..shader = LinearGradient(
          begin: Alignment(ax, ay),
          end: Alignment(-ax, -ay),
          colors: [color.withValues(alpha: 0.75), color.withValues(alpha: 0.08), color.withValues(alpha: 0.3)],
          stops: const [0, 0.6, 1],
        ).createShader(Offset.zero & size),
    );
  }

  @override
  bool shouldRepaint(covariant _RimPainter o) => o.tilt != tilt || o.radius != radius || o.color != color || o.width != width;
}
