# LastStats

Copyright (C) 2026 Sano Bld

LastStats is free software: you can redistribute it and/or modify it under the
terms of the GNU General Public License, version 3, as published by the Free
Software Foundation. It is distributed WITHOUT ANY WARRANTY; see the `LICENSE`
file for the full text.

## Licensing history

Versions released before the switch to GPL-3.0 were published under the MIT
License. Copies of those versions remain under the MIT License; all later
versions are under GPL-3.0.

## Third-party work

### Code and design (GPL-3.0)

- [Metrolist](https://github.com/MetrolistGroup/Metrolist) — Copyright (C) 2026 Metrolist Project, GPL-3.0.
  The bubble selection menu (`M3BubbleMenu`, from `ExpressiveSelectionMenu`), the extra colour styles
  (Dynamic, Expressive, Rainbow, Fruit salad, Content, Grey) and the page transitions are adapted from it.
  The now playing bars (`NowPlayingBars`), the list scrollbar (`LazyListScrollbar`), the single pass title
  marquee (`singleLineMarquee`) and the line-based "read more" of the biography (`ExpandableText`) are copied from it.
  The settings home (grouped sections, `SettingsNavigationRow`), the carousel edge margins, the Wrapped poster
  palettes and drifting backdrop (`YearRecapPoster.kt`, from `WrappedPalette` / `WrappedBackdrop`) are adapted from it.
  The Wrapped poster patterns, stickers, pills, shaped artworks and chapters (`YearRecapMetro.kt`,
  `YearRecapMetroSlides.kt`, from `WrappedVisuals` / `WrappedScreen`) and the look of the profile menu (`ProfileMenu.kt`, from
  `AccountMenu`) are adapted from it.
  The period filters (`M3FilterGroup`, from `PeriodButtons`) and the bar charts, activity calendar and summary of the
  Charts page (`MetroCharts.kt`, `MetroChartData.kt`, from `StatisticsCharts` / `StatisticsChartData`) are adapted from it.
  The artist's "About" card and page (`ArtistAbout.kt`, from `ArtistAboutCard` / `AboutArtistContent`) and the reading of the
  Last.fm photo page and YouTube Music audience (`ArtistAboutService.kt`, from `LastFM` / `YouTubeArtistParser`) are adapted from it.
  The Shazam fingerprint (`ShazamSignatureGenerator`) is copied from it, and the synced lyrics of the previews
  (`PreviewLyrics.kt`, from `InlineLyricsLine`) follow its lyrics view. `XmlParser.kt` is copied and `TtmlLyrics.kt` adapted from it.
- [Tomato](https://github.com/nsh07/tomato) — Copyright (C) 2026 Nishant Mishra, GPL-3.0.
  The floating tab bar, the segmented settings rows and the expressive title font settings follow it.
- LastStats (Flutter version) — Copyright (C) 2026 Sano Bld, GPL-3.0. The year recap, its music pulse
  analysis and the general design are ported from it.

Those parts keep their original copyright notices in addition to the one above.

### Libraries

Kotlin, Compose Multiplatform, Jetpack Compose Material 3, Material Icons, androidx.graphics shapes,
kotlinx (coroutines, serialization, datetime), Ktor, OkHttp, Okio, AndroidX (Core, AppCompat, Activity,
Lifecycle, SplashScreen, DocumentFile, WebKit, Palette, Room, SQLite, DataStore, WorkManager), Media3,
CameraX and ZXing are under the Apache License 2.0. MaterialKolor is under the MIT License. JLayer is under
the LGPL-2.1. ML Kit Barcode Scanning is under the ML Kit Terms of Service.
The website's scrobble backup page uses pdf-lib, @pdf-lib/fontkit and wawoff2 (Google's WOFF2 decoder),
all under the MIT License, in site/js/vendor. The website ships Noto Sans fonts (SIL Open Font License 1.1,
in site/assets/fonts/noto) for the alphabets Google Sans Flex lacks.

### Fonts

Google Sans Flex, Inter, Roboto, Roboto Slab, Open Sans, Space Grotesk, Space Mono, Dancing Script, Mynerve,
Single Day, Spirax and Betania Patmos GDL are under the SIL Open Font License 1.1 (Roboto also under Apache-2.0).
The Nothing fonts (Ndot 55, Ndot 57, NType 82) and the Nothing launcher icons are © Nothing Technology Ltd.;
they come from the original LastStats app as they were shipped there.

### Data and pictures

Data, pictures, previews, lyrics and texts come from Last.fm, ListenBrainz / MusicBrainz (CC0 data), Sonosphere, teal.fm,
Cover Art Archive, Deezer, Apple Music / iTunes, Spotify, YouTube Music, TheAudioDB, Wikipedia (texts under
CC BY-SA 4.0), Wikimedia Commons (each file under its own licence), BetterLyrics, LRCLIB, lyrics.ovh, Shazam, Google Translate and GitHub. They belong to their owners and are
used under each service's terms. LastStats is not affiliated with or endorsed by any of them.

The full list, with links, is in the app under Settings, About, Open-source licences.
