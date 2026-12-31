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
- Sync your devices through your own WebDAV server, from anywhere: settings, accounts, favourites and listening history.
- Artist pages show the artist's own logo in place of their name, when they have one.
- Famous albums and tracks that have their own logo show it too.
- When Apple Music has no logo for an artist, the one on Wikimedia is used.
- The name shows first, the logo takes its place without moving the page.
- The logo is also on the back of the 3D card, and you can share the card in the artist's style or the basic one.

### Improvements
- Modest phones: the concert map and the biggest pictures take much less memory.
- Scrobble progression: the monthly curve is back next to the bars.
- Tags sit on one line you can slide, with "Add a tag" always there.
- Parts of a page open into place instead of popping up, and a translated biography fades in.
- History figures and the progression totals are centred.
- Screen sizes: tab names stay whole on small phones, the "In brief" card is easier to read there, and detail pages keep a readable width on large screens.
- Artist, album and track pages: changing the period moves smoothly from one number to the next, without blinking.
- Smoother animations: pictures settle in as they arrive, and the events of an artist page appear one after the other.
- The map of a concert opens wider, so the town is easy to tell.
- The 3D card has a button to hide or show the outline of your play level.
- Device transfer: the Spotify sign-in (Canvas) and the home screen layout are separate choices, progress is shown and the transfer goes on in the background.
- New navigation bar style "Connected", like the buttons of the website: the current tab widens and takes the accent colour (Appearance, Interface).
- Computer and tablet: pages opened from a tab stay beside the left navigation instead of covering the whole window.
- Settings pages have clearer names, and music platform links moved to Connections.
- Towns with the same name show their region, and input fields are ready to type in.
- Smoother app: the Android build is now optimized and its code is prepared when installed, to remove small freezes.
- Tap the current tab again to go back to the top of the page.
- The back button returns to the first tab before leaving the app.
- Concerts: a new ticket button in Search opens the concerts around your town, a search, the concerts of your most played artists and a page for each one. Also on artist pages. No key needed: artist dates worldwide, plus local listings from open data. Your approximate location (asked only there) and a map in the app's colours. Only real concerts are listed, with clearer pictures and a picture card for each date. "My artists" now covers your whole library, by artist or by place, with a date picker, a smoother map with search, and readable descriptions with links.
- After scanning a new device's QR code, sending also works without a shared network, encrypted, through the public relay ntfy.sh. The whole listening history goes with it, plays imported from Spotify, Deezer, Apple Music, YouTube Music, Amazon Music or CSV included.
- Navigation bar at the top on phones and computers, without the app name beside it.
- The fifth tab is now "Share", with backup second, on the Share and Backup pages.
- Help: illustrated tour of the app (13 screens with numbered arrows and the meaning of each icon, 10 languages).
- A new device shows a QR code and a code: scan or type it on your other device, then pick what to send. The exchange is encrypted.
- Google Drive sync is removed: automatic backup and your own WebDAV server cover it.
- The home greetings that showed a raw name such as gr_winter3 are now translated.
- Backup, sync and nearby devices are on one page, and each device picks what it shares.
- Backups are a zip with separate files: one file brings back all your scrobbles, and a CSV opens anywhere.
- More greetings on the home page, some about what you listen to.
- The website makes the same zip backup as the app, and reads one back.
- The error log can be read and copied in the app.
- The welcome tour imports history from any app, not only Spotify.
- The home greeting is chosen when the app opens, stays the same, and is never cut.
- The dimmed background of the profile menu covers the whole screen.
- On large screens, the artist's "About" card and page use the whole width.
- The buttons of every dialog are joined in one group.
- The shared picture of an artist, album or track no longer has a faded copy of the photo at the top.
- A logo seen once is saved and shows right away, also after restarting the app.
- Black or white logos follow the theme, so they stay readable on dark and light pages.
- New switch in Appearance to turn logos off.
- Artists, albums and tracks without a picture show their initials, and their card still opens and can be shared.
- Detail pages open more smoothly.
- New switch in Appearance to show or hide the lyrics during a song extract.
- In battery saver and light mode, those lyrics are simpler and lighter on the phone.

### Fixes
- An artist named like a common word (Future, for example) now gets their own biography.
- On a phone, the History date stays on one line and long button labels are no longer cut.
- Detail pages: a long title in the top bar now moves aside when a button is pressed, and scrolls once to be read in full
- The backup of your theme now keeps every appearance setting: text size, animations, card outline, lyrics, vibrations and the app icon.
- Turning the phone to landscape and back no longer puts buttons under the status bar.
- Connecting a new phone from a computer: the phone can now scan the computer's QR code, with or without a shared network.
- Setting up a new device no longer replaces your theme with its default one.
- With ListenBrainz, some texts said "ListenBrainz or ListenBrainz".
- Translated a few settings that stayed in English in 8 languages.
- The instructions for linking a device now give the real menu path.
- Linking a new device by QR code works more often: the code holds every address of the device and stays right when the app comes back.
- "Scan a profile" on the home page also reads a new device's QR code and asks what to send it. If it can't be reached, the app says why.
- Logos with outlines or textures (Lil Nas X, for example) show their real drawing instead of a solid blot.
- Some greetings showed a code name instead of a sentence.
- Restored favourite folders showed only after restarting the app.
- Animated covers from Apple Music are found more reliably.
- Apple Music stays ahead of Spotify for animated covers: track pages now look for the album's video, and a failed Apple answer is asked again.
- A video is shown even when no picture was found, and a track without a picture takes its album's cover.
- Backup and sync: picture logo, shared card, chart page and year recap colour settings are now filed with appearance and layout.

### Website
- Every app picture and video now has its own colours, theme and navigation bar style
- Year in review clip shows the colours taken from each cover
- Translations: missing links restored, app button names and formal address fixed
- All app pictures and videos redone with the current app, in English and with several themes
- New home page blocks: customisation, concerts and device linking
- Help: new Concerts guide, menu names and screenshots updated to the current app
- Legal page: services used by Concerts and Bluetooth use added
- Every troubleshooting card and FAQ answer now has numbered steps, app screenshots, what you should see and an example.
- The Appearance button in the navigation bar is now round, matching the end of the bar.
- Theme, colours and language now open from one "Appearance" button in the navigation bar, as a bottom sheet on phones.
- Help: every guide now shows where to tap, a real app screenshot and a worked example (10 languages); FAQ answers link to the matching guide.
- New "Share" page: make a picture of an artist, album, track or top 5 from your LastStats backup (or a Spotify, Deezer, Apple Music... export), in the look of the app's share cards.
- Pictures in 9:16, 4:5, 1:1 or 16:9, with your own colour, style, light or dark theme, picture shape and photo.
- Backup page: send the fetched history straight to the Share page.
- Removed the dark fade at the top of the page, behind the navigation bar.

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
