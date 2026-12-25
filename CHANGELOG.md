# Changelog

<!--
  HOW TO USE THIS FILE

  Before triggering a release (pushing a tag OR running the release
  workflow manually), add a new section at the TOP of this file.

  The heading must match the git tag EXACTLY:
    - stable release -> ## v2.8.0
    - beta release   -> ## v2.8.0-beta   (the "-beta" suffix must be included)

  Example:

      ## v2.8.0-beta
      - New weekly stats feature (testing)
      - Fixed an Android display bug

      ## v2.8.0
      - Weekly stats
      - Bug fixes

  The release.yml workflow reads this file, extracts only the text under
  the heading that matches the version being released, and inserts it
  into the GitHub release notes automatically.

  Commit (and push) this file BEFORE creating the tag or running the
  workflow manually — otherwise the workflow won't see the new entry yet
  and will show a fallback message instead.
-->


## v5.1.1

### Highlights
- Import your history from Deezer, Apple Music, YouTube Music, Amazon Music or any CSV, as well as Spotify.
- Year in review over all your years at once, and a soft colour of its own for each year.

### Improvements
- New "Imported history" page: every file is kept, with its years and details, and can be removed on its own.
- Artist and album pages list the songs you listened to.
- Year in review: two new slides, your artist of each month and the comparison with the year before.
- The calendar marks the days and years that have plays.
- Shorter Connections page.

### Fixes
- Plays found only in imported files now count on artist, album and track pages, rankings, the year in review, history, profile, widgets and recommendations.
- Imported years from before your account show in the year in review.

## v5.1.0

### Highlights
- **Lyrics, redone like Metrolist:** they follow the 30-second preview word by word and syllable by syllable, with expressive animations, and on the full screen 3D cover too
- **Wrapped, redesigned:** full screen posters in Metrolist's style, your genres of the year and vibrations that follow the music
- **Charts, much richer:** new charts, tabs and filters, and "Me vs me" to compare two of your years
- **Devices:** link your phone and your computer, and sign in a new device without typing your account
- **Settings, artist pages and About:** all redone

### New

**Lyrics**
- Synced lyrics from BetterLyrics (word by word), with LRCLIB as a fallback. They only show when their timing is certain
- Soft fill, progressive blur, staggered scrolling and effects on held syllables, in the colours of your theme
- A wavy circle animates the long instrumental parts
- On the 3D cover, the picture moves up and the current line shows below it, bouncing on the beat

**Charts and statistics**
- Charts sorted in tabs (Habits, Tops, Genres, Roots, Calendar, all): hide the ones you don't use, pin your favourites
- New charts: discoveries, genres over the years, tags, week hour by hour, artists' origins and decades. All follow the chosen year and can be shared
- New bars for months, hours, weekdays and intensity, a bigger activity calendar (tap a day to read it) and an overview of the period
- "Me vs me": compare two years of your listening
- History statistics by day, week, month or year: comparison with the period before, longest session, peak hour, discoveries, top lists and the same day in other years
- Activity card on the dashboard: your plays over 7 days, 30 days, the month or the year, with three tiles you choose

**Wrapped**
- Posters with their own colours and animated patterns, shaped artworks, stickers and pills, also on the shared pictures
- Your top artists, songs and albums full screen: touch a rank to bring it on stage and play its song
- New pages: genres of the year, genres month by month, biggest day, friends (board, music twin, friend tree, comparison) and a "Thank you Metrolist"
- Pages move on by themselves (hold to pause, can be turned off). Swipe, tap the edges, or use the keyboard and mouse wheel
- Vibrations follow the real tempo of each song when Deezer knows it

**Artists, albums and songs**
- Artist "About" card and page: photo gallery, monthly audience, total views, fans, biography and key facts
- Song credits: writers, producers, musicians, mix and samples. Tap a name to open its page
- More details: release date, label, genre, tempo, origin, featured artists, popularity, track number, format, fans and explicit content
- Latest release, similar artists, number of albums and singles on artist pages
- A "New" badge on tracks you play for the first time

**Devices and people**
- Link phone and computer over Wi-Fi with a 6-digit code or a QR code: same theme, send settings, history or your account
- Sign in a new device by typing a code
- Make a device ring, send it a link or a text, and reconnect forgotten devices
- Meet people around you at a concert or a stadium (Bluetooth and Wi-Fi) and add them as friends

**Elsewhere**
- Spotify import: add your streaming history, even from before Last.fm or ListenBrainz, and choose which service wins on duplicates
- Hour-by-hour widget on the home screen
- Richer friend pages: last 7 days, last 5 plays, genres, tops for any period and "You and them"
- A ninth shortcut in the profile menu: your profile card with its QR code
- Many more greetings on the dashboard

### Changes

**Design (Material 3 Expressive)**
- Buttons side by side are glued in one group, and the pressed one widens
- Same top bar on every page: back and the page's buttons on the left, then the title, in your theme colour
- Biography: the link and translate buttons form one group. Lyrics: round copy button
- Period filters, yes / no dialogs, friend pages, folders and music compatibility use the same pressed effect
- Settings redone in Metrolist's style, and its search finds every sub-page
- Profile menu, profile scanner, About and API pages redone

**Pages**
- Big pictures scroll slower than the page (parallax), and the artwork beats with the preview
- Bigger heart and buttons on the artwork
- Artist and album pages show 3 songs and albums first
- Dashboard cards use your theme colours (can be turned off), and recaps are redone with "Your tags"
- Global trends also use the Deezer and Apple Music charts
- Calmer chart cards, chart categories as shaped icons, hours as bars or as a clock
- Version history lists every release down to v1.2.0

**Comfort and performance**
- Faster start and less memory used
- Battery saver and lite mode also calm the new animations and vibrations
- Draggable scrollbar, scrolling long titles, animated "now playing" bars and full day and month names
- Predictive back on Android, mouse dragging on computers, margins on carousels
- Tapping outside a search field closes the keyboard
- Wavy progress circle on long tasks
- Your own tags come first, and a long press adds a popular one to yours
- Charts and Rankings open on the latest year
- Release notes no longer cut a word in half
- Backups include the new settings
- macOS and Linux install updates from the app, and desktop builds carry complete app details
- iPhone: lighter app and clearer permission requests

### Fixes

**Crashes**
- Android: the app no longer closes right after loading, and shows the error on the next launch if it does
- iPhone: "Save image" no longer closes the app
- Search no longer crashes after a few letters
- A device link error or a very large Spotify export no longer closes the app

**Display**
- Colour transitions no longer jump at the end
- Wrapped: no more cut text, white on white or slides skipping on their own, and swiping works everywhere
- Calendar: one record day no longer makes the others look pale
- The band under the dashboard clock no longer stays at the top
- Computers: scrolling up with a trackpad no longer shows the refresh loader

**Data and accounts**
- History: plays between 11 pm and midnight are at the top of the day
- "Your musical genres" follows the chosen year
- Added and removed tags are saved and shown correctly
- Spotify login works again, and explains why Google, Facebook or Apple sign-in cannot be used
- Devices: the QR code works on a valid Wi-Fi and is easier to scan

### Website
- New look matching the app, with smoother page and theme transitions
- New home page: presentation film, animated logo, live charts and Wrapped clips
- "Your colours, live": try the app's colours and styles on the page
- New screenshot viewer with zoom and keyboard support
- Add your Spotify export to your history from the backup page
- Shazam added to the legal page, lighter pages, and broken icons and screenshot hover fixed
