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


## v5.2.0

### Highlights
- Sonosphere and teal.fm join Last.fm and ListenBrainz: use one, or merge several.
- Concerts: dates of your artists and around your town, on a map, with no key.
- Your devices: link them by QR code and pick what to send, or sync through your own WebDAV server.
- Artist pages, albums and tracks can show their own logo.

### Improvements
- New sign-in screen with the four services, for phones and large screens.
- Settings reorganised: clearer names, Devices up front, long values no longer cut.
- Smoother: pages and sections open into place, numbers change without blinking, texts unfold in one motion.
- Lighter: optimised Android build, less memory on modest phones, less work in the background.
- New "Connected" navigation bar style, and pages stay beside the navigation on large screens.
- Better fit on small phones and large screens.
- Scrobble progression: the monthly curve is back next to the bars.
- Tags sit on one line you can slide.
- 3D card: logo on the back, button for the level outline, share in the artist's style.
- New switches for logos and for the lyrics during an extract.
- Backups are a zip with separate files, and a CSV that opens anywhere.
- The fifth tab is now "Share"; the illustrated help covers the whole app.
- Google Drive sync is removed: automatic backup and WebDAV replace it.
- Without a shared network, sending to a new device goes encrypted through the public relay ntfy.sh.

### Fixes
- An artist named like a common word (Future, for example) gets their own biography.
- QR code linking works more often, and a new device no longer replaces your theme.
- The theme backup keeps every appearance setting.
- Rotating the phone no longer puts buttons under the status bar.
- Long titles, dates and button labels are no longer cut.
- With ListenBrainz, album and track pages show your play count again.
- Service buttons are clearer and no longer touch each other.
- Animated covers are found more reliably, and items without a picture still open.
- Some greetings and settings showed a code name or stayed in English.
- Restored favourite folders show without restarting.

### Website
- New "Share" page: pictures of your artists, albums, tracks or top 5 from your backup.
- New videos, screenshots, concert and device blocks, and a step-by-step help with examples (10 languages).
- One "Appearance" button for theme, colours and language.
- The backup page handles Sonosphere and teal.fm, and makes the same zip as the app.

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
- Charts, rankings and history statistics count imported files too.
- Missing source logos added, and each source is listed once on artist, album and track pages.
- Year in review: song extracts stay on the device for 30 days, so opening it again no longer downloads them. They can be cleared in Settings.
- Vibrations during song extracts now follow the real sound: the kick, the beat or the accents, chosen for each song.
- Clearer vibrations in the app: switches, success and errors each feel different.
- Much faster with a long imported history, especially when opening artist and album pages.

### Fixes
- Plays found only in imported files now count on artist, album and track pages, rankings, the year in review, history, profile, widgets and recommendations.
- Imported years from before your account show in the year in review.
- Removing an imported file no longer removes plays your scrobbler also had.
- No more double counts with Apple Music daily files, date-only CSVs or two exports of the same period.
- Battery saver, light mode and reduced animations now also stop animated covers, the card tilt and the About page spin.

### Website
- Backup page: add your listening history from Deezer, Apple Music, YouTube Music, Amazon Music or any CSV, not only Spotify.
- Backup page: step-by-step instructions for each platform, and the imports show up in all four files.
- Help centre: the import guide covers every platform.
