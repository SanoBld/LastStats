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


## v5.0.0

### Highlights
- A whole new LastStats: native apps for Android, Windows, macOS, Linux and iPhone
- Material 3 Expressive design with light, dark and pure black (AMOLED) themes
- Last.fm and ListenBrainz together: connect both services, merge their histories and see your friends from both
- A brand new year recap: a story to swipe, collectible card packs, a friend to compare with and 9:16 cards to share
- Home screen widgets

### Design
- Material 3 Expressive everywhere: button groups, rounded shapes that morph when pressed, spring animations and wavy progress lines
- Expressive titles in wide, heavy and rounded Google Sans Flex
- Pure black (AMOLED) theme: the page is black while cards, buttons and menus keep a dark tinted tone
- Colour styles in a bubble menu with a preview of each palette: Dynamic, Expressive, Rainbow, Fruit salad, Content, Grey and more
- Navigation bar with a pill indicator, or a floating tab bar to choose in Appearance
- Large top bars on pages: the big title shrinks into the bar while scrolling
- Pages grow from where they were tapped and shrink back there
- Nothing app icons (black and white, with the red dot) and Nothing fonts (Ndot 57, Ndot 55, NType 82)

### Year recap
- A story to swipe: a "Ready for your year?" screen, your total revealed with rolling digits, questions that turn into their answers, a spinning disc for the song that plays, and the song of each slide chosen from your year
- Slides for your first song of the year, your music status (soul mate, love triangle, explorer or loyal), your #1 artist and song against the world, your hidden gem, your music twin and your friend tree
- Collectible card packs for your top artists, tracks and albums: cut the pack open with a finger, turn the cards, and tap one to see its plays, share of the year, first listen and favourite track or month
- Compare yourself with a friend: their whole year is downloaded and your match score rolls before the comparison
- 9:16 share cards to swipe (summary, profile, top artists, tracks, albums), each with its own background: #1 picture, #1 full screen, mosaic of your covers, gradient, profile picture or none
- Shared pictures speak in the first person ("My year in music", "My top artists") in every language
- Background choice for the slides and an "Artwork colours" option
- The recap opens from December 1st, with a bubble on the Dashboard on January 1st
- Artists written several ways ("GIMS", "Gims") count as one when "merge spellings" is on in the settings, as on the rankings page
- The music stops when you leave the app and plays again when you come back

### Last.fm and ListenBrainz
- Connections page with both services side by side: connect, merge or disconnect each one
- Sign in with Last.fm, ListenBrainz or both, in a few steps; with Last.fm only your username is needed
- Merge: the app compares both histories year by year and adds only the missing listens you choose, in the background, with notifications
- When you switch service with a saved history, choose to send it to ListenBrainz, merge it or start fresh
- Friends from both services in one list, with a tag for each service; a friend can be linked or unlinked by hand
- ListenBrainz mode also shows the facts from Last.fm (listeners, plays, bio, tags)

### Artists, albums and tracks
- Trend card from your own history and events card with concerts from MusicBrainz
- Add, edit and remove your Last.fm tags
- Bios from Wikipedia, then Last.fm, translated into the app language
- Full screen picture with its sources (scrobbles, artwork, audio preview, animated cover) and your play tier with the progress to the next one
- A top bar with the title once the picture has scrolled away

### Stats and friends
- Rankings podium with rounded steps and the first place in the accent colour
- Day, week and month recaps in Material 3 Expressive, with a rolling count and spring bars
- Music compatibility: tap a shared artist, track or album to compare both play counts, with a short takeaway
- Friends on the dashboard take the accent colour while they are listening
- Friend pages with a 3D card and a QR code to share; the app scans QR codes too
- Share cards with a new profile card; on computer the link is copied with the picture
- Achievements in a grid of categories with wavy progress lines

### Widgets
- Today's scrobbles, scrobble count, weekly scrobbles, streak, top artist, week chart, heatmap, loved tracks, year recap and overview, in your own colours

### Settings
- Use your own Last.fm API key, restore a backup and turn on favourites from the first login
- Power saving mode for less powerful devices: fewer animations, no blur, no animated covers, automatic or always on or off
- Animation level setting
- Windows, macOS and Linux: Material You follows the system accent colour
- Android 16 progress notifications
- News with a "Read all" button
- Restoring a backup also downloads what is missing, so your history has no holes
- Formal address in every language

### Website
- Scrobble backup page: download your whole Last.fm and ListenBrainz history (one service or both), for all time or between two dates, as a file for the app, Excel, a web page report or a PDF
- Each listen with its length, player, loved status and links, and optional pictures of artists, tracks and albums
- A new look in Material You blocks, like the app dashboard, with the colour styles applied to the whole site
- A home page with a living logo and the LastStats title in rounded letters
- Download window in Material You with a "Recommended for this device" choice; on phones it is a bottom sheet

### Downloads
- Windows and Linux ARM64 builds
- Windows installer per user, with silent updates that reopen the app
