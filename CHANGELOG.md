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
- **Artist pages, redone:** an "About" card with a big photo opens a full page: photo gallery, monthly audience, total views, fans, biography, key facts
- **Song credits:** who wrote, produced, mixed and played the song, and the songs it samples. Tap a name to open its page
- **Lyrics that follow the preview:** play the 30-second preview of a song and its lyrics scroll under the button, line by line, like in Metrolist. They only show when their timing is certain
- **Period filters:** a connected group where the pressed filter widens and its neighbours make room, even on a quick tap (Charts, artist/album/track pages, Search, Discover, What's new, version history)
- **Charts:** new bar charts for months, hours, weekdays and intensity, a bigger activity calendar where you tap a day to read it, and an overview of the period
- **Wrapped, redesigned:** the card packs are gone. Your top artists, songs and albums are now full-screen posters: touch a rank to bring it on stage and play its song
- **History statistics by day, week, month or year:** plays against the period before, longest session, peak hour, discoveries, charts, top lists with pictures, and the same day in other years
- **Richer friend pages:** their last 7 days, favourite genres and time of day, top artists, albums and tracks for any period, and "You and them": your shared favourite, what to discover thanks to them and what to share with them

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
- Every page has the same top bar as Settings: back and the page's buttons in one group on the left, then the title
- A lone button (back, close) also widens when pressed, and the close and share buttons of an achievement moved to the left
- Profile scanner redone: an animated viewfinder in your theme colours, and you can also type a name
- Version history lists every release down to v1.2.0, betas included, and each version opens on its own page with its whole changelog
- About redone: the app on a turning Material shape, the version in a pill, and Share, GitHub, Discord and the website as one button group
- API page: glued stat tiles, one group per category and the status in a coloured pill
- Many more greetings on the dashboard: lunch, Monday, Friday, rainy autumn, hot chocolate, Music Day, Halloween, a round number of scrobbles coming up…
- Artist and album pages show the first 3 songs and albums, with a button to see the rest
- Artist pages: latest release, similar artists, number of albums and singles, style and label
- Song pages: featured artists, popularity, track number and explicit content
- Album pages: format, fans and explicit content
- Charts: categories are now icons in a shape that turns into a cookie when picked
- Charts: hours of the day as bars or as the clock, your choice is remembered
- Calendar colours: one record day no longer makes all the others look pale
- Filters and charts can be dragged with the mouse on a computer
- Wrapped: swipe sideways, tap the edges, or use the arrow keys and mouse wheel on a computer
- Wrapped: pages move on by themselves, hold to pause. Can be turned off in the menu
- Wrapped: new page for your biggest day, and every page now follows the same poster style
- Wrapped: the pictures to share open from the last page, and the buttons are grouped on the left
- Wrapped: your friends as posters: the friends board, your music twin, the friend tree and "Compare yourself with a friend" take the same Metrolist look as the other pages
- Wrapped: your genres month by month, as flowing bands instead of the radar. Touch a genre to follow it
- Wrapped: a "Thank you Metrolist" on the last page
- History: tracks you play for the first time ever carry a "New" badge
- Friend pages show the last 5 plays and when they last listened
- iPhone: a lighter app, and the texts iOS asks for before saving a picture to Photos or finding your devices on the Wi-Fi

### Fixes
- Colours fade from one to the next all the way, instead of jumping at the end
- History: plays between 11 pm and midnight are at the top of the day instead of the bottom
- iPhone: "Save image" in the share sheet no longer closes the app
- Wrapped: text no longer runs off the sides or gets cut on small screens
- Dashboard: the band under the clock no longer stays when you are back at the top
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
- New look, the same as the app: floating tab bar, connected buttons that grow when pressed, page titles in the accent colour
- Pages slide and fade into each other, and colours, styles and light/dark now cross-fade
- New home page: the presentation film with sound, animated logo, live charts and Wrapped clips, phone screens on coloured blocks
- "Your colours, live": pick a colour and a style of the app right on the page
- Legal page: Shazam added to the services the app contacts
- Lighter, faster pages
- New screenshot viewer with zoom and keyboard support
- The backup page can add your Spotify export to your history, right in your browser
