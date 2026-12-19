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

### New
- **A new activity card on the dashboard:** your plays at a glance, over the period you choose (last 7 days, last 30 days, this month or this year): the total, how it compares with the same stretch of the period before, today's plays and a bar per day or month. Below it, three tiles you pick among eight: listening streak, top artist, track or album of the period (tap to open it), next milestone, daily average, best day and number of different artists. Tap the card to open the matching recap. Period and tiles in Settings › Dashboard, and the card can be hidden
- **Stat cards and recent plays in the colours of your theme:** each card takes a soft accent of the theme with its icon in a tinted square, big coloured numbers and the artwork of the artist, album or track; recent plays form one rounded block, the song playing highlighted. Can be turned off in Settings › Dashboard to keep the plain look
- **Global trends from real worldwide charts:** without a Last.fm key, trends no longer rely on ListenBrainz alone (which kept showing the same things). They now also use Deezer's "Top Worldwide" chart and Apple Music's top charts for your country, both public and keyless
- **Me vs me:** compare two years of your own listening (button at the top of Charts): a similarity ring between the two years, each figure as a duel bar (plays, artists, new artists, weight of your top 10), both top 5s with artist pictures, and who rose or fell in between
- **Import your Spotify history:** add the "Extended streaming history" of your Spotify data export (the zip or its JSON files), even the years before Last.fm or ListenBrainz. Only the plays missing from your history are added, and they stay when a year is downloaded again. No need to download your whole history first: plays of a year not downloaded yet are kept and join it with the download. Imported plays are saved in history backups too. A step-by-step guide shows how to get the file. In Settings › Connections › Spotify, and in the welcome tour. Big exports are read one file at a time, so they no longer risk running out of memory
- **Choose the order of priority** of Last.fm, ListenBrainz and your Spotify import (Settings › Connections › Priority order): when two sources have the same play, the first one's copy is kept and the next ones only fill the gaps. By default: your main service, then the other one, then Spotify. Imported plays can be removed at any time
- Changing the order warns you first, then rebuilds your history in the background with a notification. Only what is not on your device is downloaded again: usually only the other service, year by year. When your main service moves back ahead of a source that used to beat it, its own copies of the shared plays are no longer on the device, so the whole history is downloaded again (the warning says so)
- A Spotify import now keeps the whole export of the chosen years, not only the plays you were missing, so putting Spotify first later really uses Spotify's version of every play
- **Release date, label and genre** of albums and songs on their page, from Deezer's catalogue (found for every album we tested, from big names to small independent labels)
- **Where an artist comes from** on their page: city and country, year formed (or date of birth) and, when it is over, the split, from MusicBrainz. It comes with the concerts lookup, so it costs no extra request
- **Your discoveries** in Charts: artists you played for the first time, month by month (or year by year), with how many artists you played and the share of your top 10. Tap a bar to read it
- **Your genres over the years** in Charts: one bar per year split between your main genres. Tap a genre to follow it from year to year
- **Your week, hour by hour** in Charts, at the end: a day × hour map of when you listen. Tap a square to read it
- The new charts can be shared as a picture, like the others
- The new charts follow the year you pick in Charts: your genres highlight that year, your discoveries and your week cover only that period, and a shared picture shows what is on screen
- **Hour-by-hour widget:** your week as a day × hour map on the home screen, with your peak hour
- **Website:** the backup page can add your Spotify export to your Last.fm and ListenBrainz history, and you choose the order of priority of the services. The zip is opened in your browser, nothing is sent. The file for the app keeps the Spotify plays apart, as the app's own backups do

### App
- **First launch tuned for a new user:** the activity card is on; the stat cards show the all-time tops and the total (no more "last track", which only repeated the recent plays below); the daily recap notification starts off (the weekly one stays on, and both are offered in the welcome tour); the friends section only shows up once you follow someone. The welcome tour now offers the activity card and the theme colours too. Nothing changes for people who already use the app
- **Lighter and faster behind the scenes, especially on modest phones and small computers:** charts, habits, widgets and detail trends read the local time of each play about 3 times faster; a history keeps a single copy of each track, artist and album name in memory instead of one per play; the History page reads only the chosen day instead of going through the whole year at each tap; Charts gathers your whole history once instead of twice when it opens
- "Your week, hour by hour" restyled: three tiles on top (peak hour, most active day, favourite time of day), round cells with a gap every 6 hours and a colour scale
- "Your discoveries" over all time explains that it needs at least two years of history instead of showing a single bar
- The chart picker of the image export is now a grid of tiles with an icon for each chart
- Recap: switching between artists, tracks and albums keeps your place on the page instead of jumping back to the top
- Faster start: the app no longer reads your whole scrobble history when it opens, only this year and the last one. Older years load the first time a screen needs them
- Recaps, widgets, the dashboard and the item pages find the scrobbles of a period much faster
- New notification icon with the current LastStats logo, centred and sharp in the status bar and in the notifications
- Album, song and artist pages: the facts (artist, album, length, release, label, genre, origin…) are now an "At a glance" card of clear tiles with an icon each; tap a tile to open the artist or the album
- "Your discoveries" redrawn: the total in big, the monthly average as a dashed line, the busiest month highlighted, and the artists and top 10 figures side by side
- **Day, week and month recaps redone:** a clearer top card (the dates, the total and how it compares with the period before), four figures with icons (artists, songs, average per day, listening days or peak hour), an Activity card with the busiest day (or time) and the peak hour, a ranking card whose places 4 to 10 show a bar against the number one, and the share of your top artist
- **Your tags** in the recaps: the genres of your artists across the period as a flowing stream graph in the app's colours (hours of the day, days of the week or blocks of the month). Tap a band or a genre to follow it and see when it was highest
- **Your tags in Charts** too: the same stream graph, month by month for the year picked, or year by year for all time. It can be shared as a picture like the other charts
- Day and month names are written in full wherever there is room: "Busiest day: Tuesday 12 November" instead of "Tue 12 Nov", full weekdays in the week chart, "Monday – Friday" on the weekday and weekend card, full months in the calendar, the discoveries, the rankings filter and the recap dates. Short names stay only under the charts' axes, where space is tight. Each language writes its dates its own way
- Page titles use the width they have: a title that fits stays big instead of shrinking as soon as it is a bit long, and only very long titles take two lines
- **Predictive back on Android:** while you swipe back from the edge, the page shrinks and drifts toward your finger and the page below shows through. Let go and it closes, change your mind and it springs back into place
- Charts answer a tap with a small animation instead of a sudden change: the tapped bar, hour, cell or genre pops with a light bounce, the others fade smoothly, and the line under the chart slides to its new text
- Charts and Rankings open on the latest year instead of all time ("All years" stays one tap away)
- Tags on album, song and artist pages: your own tags (saved on your Last.fm account) now show first, highlighted, apart from the most used tags of everybody. A long press on a popular tag adds it to yours
- Small error messages (no network, an image that did not draw, a profile not found…) now come with a light touch of humour, in every language

### Website
- Much lighter pages: only the languages you use are loaded (instead of all ten), and the fonts for other alphabets no longer hold back the first display
- Smoother top of the pages: the mouse light and the glowing grid follow the pointer once per frame, the header's animations pause once it is scrolled away, and a hidden blur behind the menu is gone
- New screenshot and video viewer in the Material You style: a blurred backdrop tinted with the site colours, the picture in a rounded card that springs in, a floating toolbar (zoom in / out, open the original, close) and the hint shown as a chip
- Zoom follows the mouse: click to zoom where you clicked, then move to look around the screenshot (`+` / `-` on the keyboard work too)
- The viewer is easier to use with the keyboard: focus goes to the close button, Tab stays inside the viewer, and focus comes back where it was when it closes
- The viewer buttons and hint are translated in every language of the site

### Fixes
- Tags: a tag you added could vanish when the page was opened again, and removing a tag only hid it, because the page showed everybody's most used tags instead of yours. Each change is now read back from Last.fm, so the page shows what is really saved there
- Website: the icons showed as words ("upload_file", "arrow_upward"…). The site now uses the official Material Symbols icons, about 20 times lighter
- Spotify login: signing in no longer fails with "Oops! Something went wrong". The login page now shows as your phone's browser, and the login finishes as soon as Spotify accepts it
- Spotify login: "Continue with Google / Facebook / Apple" is refused by those services inside an app. LastStats now says so and brings you back to the Spotify form, where you can sign in with your email and a code
- Website: hovering a screenshot in "The app in detail" no longer leaves an empty band under it — the rest of the screenshot shows instead
