import 'dart:typed_data';
import 'package:flutter_test/flutter_test.dart';
import 'package:laststats_mobile/widgets/m3_music_pulse.dart';

// Builds a fake MPEG1 Layer III mono stream (128 kbps, 44.1 kHz) whose
// granule global_gain jumps on every beat at [bpm]. Only the frame headers and
// side info matter to the analyzer; the audio data is left empty.
Uint8List _fakeMp3({required double bpm, required double seconds}) {
  const frameLen = 417; // 144 * 128000 / 44100
  const rate = 44100 / 576; // granules per second
  final granules = (seconds * rate).round();
  final frames = (granules / 2).ceil();
  final out = Uint8List(frames * frameLen);
  final beatEvery = rate * 60 / bpm;
  void setBits(int byteOffset, int bitOffset, int nBits, int value) {
    for (var k = 0; k < nBits; k++) {
      final bit = (value >> (nBits - 1 - k)) & 1;
      final pos = bitOffset + k;
      final idx = byteOffset + (pos >> 3);
      if (bit == 1) out[idx] |= 1 << (7 - (pos & 7));
    }
  }

  for (var f = 0; f < frames; f++) {
    final o = f * frameLen;
    out[o] = 0xFF;
    out[o + 1] = 0xFB; // MPEG1, Layer III, no CRC
    out[o + 2] = 0x90; // 128 kbps, 44.1 kHz, no padding
    out[o + 3] = 0xC0; // mono
    for (var g = 0; g < 2; g++) {
      final gi = f * 2 + g;
      final phase = gi % beatEvery;
      final gain = phase < 2 ? 205 : 170;
      // mono MPEG1: 18 bits of header fields, 59 bits per granule,
      // global_gain sits 21 bits into the granule.
      setBits(o + 4, 18 + g * 59 + 21, 8, gain);
    }
  }
  return out;
}

void main() {
  test('finds the tempo of a steady beat', () {
    final t = analyzeMp3Pulse(_fakeMp3(bpm: 120, seconds: 30));
    expect(t, isNotNull);
    expect(t!.rate, closeTo(76.6, 0.1));
    expect(t.bpm, closeTo(120, 1.5));
    expect(t.level.length, greaterThan(2000));
  });

  test('slow songs kick on the half beat', () {
    final t = analyzeMp3Pulse(_fakeMp3(bpm: 72, seconds: 30));
    expect(t, isNotNull);
    expect(t!.bpm, closeTo(144, 3));
  });

  test('not an mp3 -> null', () {
    expect(analyzeMp3Pulse(Uint8List.fromList(List.filled(5000, 7))), isNull);
  });

  test('too short -> null', () {
    expect(analyzeMp3Pulse(_fakeMp3(bpm: 120, seconds: 1)), isNull);
  });
}
