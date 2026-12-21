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


## v5.1.0

### Highlights
- **Charts in tabs and filters:** Habits, Tops, Genres, Roots, Calendar or everything. Hide the charts you don't use and pin your favourites
- **New charts:** your discoveries, your genres over the years, your tags, your week hour by hour, where your artists come from and the decades you listen to. All follow the year you pick and can be shared as a picture
- **Wrapped: your genres of the year** as a radar (rap, hip-hop, electronic…), shareable like the other slides
- **Vibrations on the beat:** the Wrapped follows the real tempo (BPM) of each song when Deezer knows it. Song pages show the BPM, and their play button booms and vibrates with the music. Each vibration can be turned off
- **Activity card on the dashboard:** your plays over 7 days, 30 days, the month or the year, compared with the period before, with three tiles you choose
- **Me vs me:** compare two years of your own listening (button at the top of Charts)
- **Spotify import:** add your Spotify streaming history, even the years before Last.fm or ListenBrainz, and choose which service wins when two have the same play
- **More about every album, song and artist:** release date, label, genre, tempo, and where the artist comes from
- **Hour-by-hour widget:** your week as a day × hour map on the home screen
- **Devices:** link your phone and computer on the same Wi-Fi (or with a QR code), keep the same theme on both, send settings, history or your account, and sign in a new device without typing anything
- **Meet people around:** at a concert or a stadium, see the Last.fm names of people nearby with the page open (Bluetooth and Wi-Fi) and add them as friends
- **Wrapped redone like Metrolist:** a poster per slide with its own colours and animated patterns (rays, dial, grooves, rings, waves), shaped artworks, stickers and pills, also on the shared pictures
- **Profile menu restyled:** the same card of shortcuts, now in Metrolist's look
- **Devices can be turned off** in Settings › Devices
- **Settings redone** in Metrolist's style: grouped sections, profile at the top, cleaner rows

### Improvements
- Faster start and lighter on memory, especially on modest phones and computers
- Day, week and month recaps redone, with a "Your tags" stream of your genres
- Dashboard cards in the colours of your theme (can be turned off)
- Global trends now also use Deezer and Apple Music charts, not only ListenBrainz
- Long lists get a scrollbar you can drag, long titles scroll, and "now playing" has animated bars
- Full day and month names wherever there is room
- Battery saver and lite mode also calm the new animations, vibrations and heavy charts
- Settings search finds every sub-page, and backups include all the new settings
- Windows, macOS and Linux: complete app details (publisher, version, copyright, category)
- Predictive back on Android, and charts answer a tap with a small animation
- Charts and Rankings open on the latest year
- Your own tags show first on item pages; a long press on a popular tag adds it to yours
- Release notes in the app open on their first lines, without cutting a word in half
- Buttons side by side give room to the one you press, and the others only give way a little (Material 3 Expressive)
- A bigger heart next to "Listen to a preview", and the buttons on the artwork are larger
- The artwork beats with the preview, like the play button
- Tapping outside a search field closes the keyboard
- Carousels keep a margin on both sides instead of touching the screen edges
- Chart cards are calmer: plain surfaces and larger titles
- macOS and Linux: updates install from the app (disk image, .deb or .rpm) instead of opening the browser
- Yes / no dialogs: the two answers are glued in one Material button group that reacts to the press
- Long tasks (Spotify import, backups, merging, source order) show a wavy progress circle with the share done
- Page titles in the colour of your theme, like Settings
- Profile menu: a ninth shortcut, your profile card with its QR code
- Friend pages, music compatibility, folders and the Wrapped friends slide get the pressed-button effect too
- Wrapped: colours fade from one slide to the next, also with battery saver
- Wrapped: every slide fits on one screen (no more scrolling inside a slide), and the remaining slides take Metrolist's sticker and big title style
- Wrapped: over a full screen picture, stickers, pills and charts take the colours of that picture
- Rounded bars in the Wrapped charts
- Wrapped: the band of moving patterns runs from one screen edge to the other at the same height on every slide, and takes the picture's colour over a picture
- Page buttons sit together on the left next to Back, the same distance from the edge on every page
- Buttons side by side are glued in one group (Charts, zoom, filters, Wrapped share)
- Back and the page buttons form one connected group (What's new, folders, widgets, compatibility), with the same gap before the title as Settings
- Artist, album, song and friend pages: the big picture slides up slower than the page as you scroll (parallax)
- Settings search: the list fades in under the field instead of touching it
- Wide screens: the dashboard header picture stays sharp and centred instead of stretched
- Devices: adding one is a button, with a 6-digit code or a QR code; nothing searches in the background anymore
- Devices: sign in a new device by typing a code, and the account, settings and history all come over
- Devices: forgotten devices stay listed, like known Wi-Fi networks, and can be reconnected
- Devices: make a device ring to find it, and send it a link or text

### Fixes
- Computers: scrolling up with a trackpad no longer shows the refresh loader
- Android: if the app closes on an error, the next launch shows that error with a Copy button
- Devices: an error in the link between devices can no longer close the app
- Search no longer crashes after a few letters
- Android: the app no longer closes right after loading
- Wrapped: no more white text on white pills and charts over a full screen picture, and accent colours stay readable on every poster
- Wrapped: a long slide no longer jumps to the next one, and swiping works on every slide
- Devices: the QR code no longer says there is no local network on a working Wi-Fi, and it is black on white so every camera reads it
- A very large Spotify export shows a message instead of closing the app
- Charts: "Your musical genres" now follows the year you pick (it always showed all time)
- Tags you add or remove are saved and shown correctly
- Spotify login works again, and explains why Google, Facebook or Apple sign-in cannot be used inside an app
- Website: icons showed as words, and hovering a screenshot left an empty band

### Website
- Lighter, faster pages
- New screenshot viewer with zoom and keyboard support
- The backup page can add your Spotify export to your history, right in your browser
