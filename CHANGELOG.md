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
- LastStats is now written in Kotlin with Compose Multiplatform: native Android, Windows, macOS, Linux and iPhone apps from one code base
- Material 3 Expressive design with light, dark and pure black (AMOLED) themes
- Last.fm and ListenBrainz together: connect both services, merge their histories and see your friends from both
- Year recap: compare yourself with a friend, your friend tree, your #1 artist and song against the world, collectible card packs and 9:16 share cards
- New home screen widgets

### Design (Material 3 Expressive)
- New floating tab bar, as in Tomato: a vibrant pill with round toggle buttons; the selected tab grows and shows its name
- Pushed pages (settings, achievements, compatibility…) now use the large flexible top app bar: the big title shrinks into the bar while scrolling
- Settings home on phones is a list of connected rows (segmented list), with larger touch targets and no cut titles
- Expressive title font: display and headline texts use wide, heavy and rounded cuts of Google Sans Flex (variable font)
- Pure black (AMOLED) theme: only the page background is black; cards, chips, buttons, sheets and menus keep a dark tinted tone
- Artist, album and track pages: a top bar with the title appears once the picture has scrolled away; the play button is now the filled main action; the selected period chip stays visible
- Rankings podium: rounded steps with the rank number, first place in the accent colour
- Friends on the dashboard: the card takes the accent colour while the friend is listening, with a status dot and "Listening" / "Offline"

### New
- Full screen picture: a Sources sheet (where scrobbles, artwork, audio preview and animated cover come from) and the play tier with the progress to the next one
- Year recap: "Your first song of the year" slide (date and time) and "Your music status" slide (soul mate, love triangle, explorer or loyal)
- Music compatibility: tap a shared artist, track or album to compare both play counts side by side, with a short takeaway
- Switching between Last.fm and ListenBrainz with a saved history now asks what to do with it: send it to ListenBrainz, merge it, or start fresh
- Year recap: collectible card packs for your top artists, tracks and albums; drag the top of the pack to open it, then tap a card to see its plays, share of the year, first listen and favourite track or month
- Sign in: new "Both services" choice, in three steps (Last.fm account, ListenBrainz token, main service and history merge)
- Sign in with Last.fm: only your username is needed, the app uses its built-in API key
- What's new: when the news cannot be loaded, a message and a Retry button are shown
- Year recap rebuilt like the original app: "Ready for your year?" screen with a "Let's go" button, the year in dancing shapes, suspense before the total (rolling digits) and before your music status, a "What links you" slide with your music twin, vertical swipes, a spinning disc for the song that plays, a ⋮ menu (share, background) and Material shapes floating on the edges
- Year recap: the song is chosen like in the original app and never repeats (the top artist, track and album cards no longer play the same song); a sealed pack keeps the previous song until its #1 card turns, then the card's song starts with confetti; tapping another card plays its song
- Year recap: the background choice (full screen, band, none) now applies to every slide; the year recap opens from December 1st; on January 1st at midnight a bubble pops on the Dashboard
- Colour styles: Metrolist's palettes added (Dynamic, Expressive, Rainbow, Fruit salad, Content, Grey) next to the original ones, in a bubble menu with a preview of each palette; settings choices open in the same bouncy bubble menu
- App icon: the two Nothing icons (black and white, with the red dot) are back; Nothing fonts (Ndot 57, Ndot 55, NType 82) are back in the font list
- Buttons groups everywhere (rankings, day/week/month recap, compatibility, artist page): the chosen one grows with its label, the others shrink to their icon
- Achievements redone in Material 3 Expressive: categories in a grid of equal cards that pop in, wavy progress lines that fill with a spring, a header card on each category page
- Pages open like Metrolist: they grow from where they were tapped with a light springy overshoot and shrink back there; the page below shrinks a little instead of sliding away
- Lists (rankings, favourites, folders): rows slide to their new place when the list changes
- Day, week and month recaps restyled in Material 3 Expressive (button groups, rolling count, spring bars)
- Charts: thicker trend line; days intensity shows the record day (also in the shared picture)
- Profile pages look like the artist, album and track pages
- FAQ: new questions (year recap, colours, 3D card) and answers updated for this version
- Year recap card packs redone like the original: shiny sealed pack ("LASTSTATS 2025", "Collectible cards N°1–5"), cut along the top with a finger, cards #5 to #2 dealt face down and turned, #1 trembles then flips (Legendary, Epic, Rare)
- Bottom bar: the classic navigation bar is back (refreshed: tinted bar, pill indicator, small pop on the selected icon); the floating tab bar is now an option in Appearance > Navigation bar
- Shapes: every cover, avatar and badge shape now comes from Google's official Material 3 Expressive shape library (MaterialShapes); press effects morph smoothly from the circle to the cookie
- Page transitions follow the Material shared axis: the old page fades out before the new one fades in, so two pages no longer show on top of each other

### Last.fm + ListenBrainz
- Connections page: both services on the same level, each with its own card (connect, merge, disconnect)
- Merge: the app analyses both histories year by year and adds only the missing listens you choose, in the background, with a progress notification and a "done" notification
- Connecting one service now offers the other one, then the merge; the welcome tour does it in its first step
- Friends from both services in one list, with a tag for the service; the app asks when the same name exists on both, and a friend can be linked or unlinked by hand from their page
- ListenBrainz mode: artist, album and song facts (listeners, plays, bio, tags) also come from Last.fm with the built-in key
- Account page shows the second service's profile; links, friend choices and both logins are saved in backups
- Merge: a song written slightly differently on each service (one character more, less or different, like "Ke$ha" and "Kesha") now counts as one play when both listens are less than a minute apart

### Year recap
- Compare yourself with a friend: pick someone, their whole year is downloaded, the two pictures meet and your match score rolls before the comparison shows up
- "What links you" with your music twin, and a friend tree with your most active friends and the song you share with each
- Your #1 artist and your #1 song against the world (public Last.fm numbers explained in plain words), and your hidden gem
- Questions and answers on the same slide: the question shows first, then turns into its answer (a tap shows it at once)
- Real loading before the story: every picture and song is ready before it starts
- Option "Artwork colours" (⋮), and the hero background choice is kept between visits
- Share: 9:16 cards to swipe (summary, profile, top artists, tracks, albums) with a background per card; the card packs and your photo in the app's image shape appear in the shared picture
- Paper-tear sound when opening a pack, and the song loop now blends into itself
- Readable colours on every slide: slides without a picture behind them (like the sealed top 5 pack) no longer use white text on a light background, and the share page buttons are no longer grey
- A sealed card pack shows the picture of the slide before instead of an empty background; the veil over full screen pictures is darker so lists stay readable
- Share cards: bigger texts everywhere (names, rankings, numbers, labels); the background choice buttons share the screen width and fit large text sizes
- Share cards: new backgrounds, "#1 full screen", "Mosaic" (the covers of your year) and "Gradient", next to "#1 picture", "Profile picture" and "None"; texts and pictures adapt to each one
- Shared pictures speak in the first person ("I listened to...", "My top artists") in every language, while the story on screen still speaks to you
- Shared pictures no longer show the year twice: the title says "My year in music" and the year stays in its badge
- The music of the recap stops when you leave the app and plays again when you come back
- Podiums (rankings, recap): the rank number on the picture is centred in its badge

### Widgets
- New widgets: today's scrobbles, scrobble count, weekly scrobbles, streak, top artist, week chart, heatmap, loved tracks, year recap and overview, each drawn with your own colours

### Artists, albums and tracks
- Trend card (from your own history) and events card (concerts, from MusicBrainz)
- Last.fm tags: add, edit and remove your tags
- Bios: Wikipedia first, then Last.fm, translated into the app language
- Play pill with a light sweep and an expressive loading shape while the song loads

### Friends and sharing
- Friend pages: albums as a list, tap the picture for a 3D card with a QR code, share with a QR code (app, web or none)
- QR codes are made inside the app, and the scanner reads them
- Share cards: one header for all and a new profile card
- Sharing a picture also sends the link as text (clickable); on computer the link is copied to the clipboard

### Settings and comfort
- First login: option to use your own Last.fm API key and secret (the built-in key stays the default), restore a backup, and turn on favourites
- Power saving mode: new "Less powerful device" section with a lite mode (fewer animations, no blur, no animated covers), automatic by default from the device's capabilities, or always on or off
- Animation level setting
- Windows, macOS and Linux: "Material You" follows the system accent colour
- Android 16 native progress notifications, and notifications for the full sync
- News: "Read all" button
- Formal address in every language of the app and the website
- Restoring a backup (from the app or the website) downloads the new scrobbles right after, and the years missing from the file, so the history has no holes; a play is put in the right year even when the file comes from another time zone

### Website
- New scrobble backup page: download your whole Last.fm and ListenBrainz history (one service or both, merged like in the app), for all time or between two dates
- Four files: one for the app (Settings > Backup & restore > Restore a backup), Excel, a web page report (overview, years, months, hours, full rankings, the whole history with search and filters) and a real PDF downloaded directly
- Details for each listen: length, player, loved tracks, Last.fm, MusicBrainz and streaming links
- Optional pictures of artists, tracks and albums from Apple Music, Deezer, MusicBrainz, Wikipedia and Last.fm, in the app's order; in the web page report, the pictures of the other rows load while scrolling
- Wavy progress line like in the app, percentage in the tab title, and an optional notification when the download is done
- Google Sans Flex on the whole site, with Noto Sans for the other alphabets (Cyrillic, Greek, Arabic, Hebrew, Thai, Japanese, Chinese, Korean), stored in the site itself
- Blocks and lists unfold smoothly instead of popping in; buttons no longer move up into the one above on hover
- Download window redone in Material You: an icon above the title, a round back arrow, lists with icons, steps that slide sideways and a window that grows to fit each step; on phones it is a bottom sheet you can pull down to close
- Backup page: the same side margins as the rest of the site on phones
- Home page: the colours of the app logo shift back and forth and a soft light sweeps across it (only the colours change when less motion is asked)
- Home page in Material You blocks, like the app dashboard: the introduction, each screen of "The app in detail" (a grid of coloured blocks, the screen rising from the bottom) and the gallery; text always takes the colour made for its block, in light and dark
- Home page: the LastStats title in rounded letters, in the accent colour, coming in together with the logo
- Project page: the README sits in a block, and it no longer makes the page wider than a phone screen
- Phones: the GitHub numbers of the home page show their full label instead of cutting it

### Downloads
- Windows and Linux ARM64 builds; Windows installer per user, with silent updates that reopen the app
- Release notes list the desktop files
