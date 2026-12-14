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

### Nothing style
- New Nothing interface style, next to Material You: black and white with a red accent, the Nothing dot font for big numbers, NType 82 for text and round covers. In Appearance and in the first setup
- The widgets follow the Nothing style too: black and white cards, circles and dot numbers
- The website gets the same choice in its colour menu (Material You or Nothing)

### Widgets
- Widgets on iOS (iOS 17 and later): Scrobbles, This week, Loved, Today, Streak, Now playing, Top artist, Counters, Recap and Calendar, in Material You or Nothing, set up with your Last.fm username
- The Recap, Calendar and Week chart widgets on Android are redrawn as Material cards in the app colours, with a real preview, and join the widget gallery of the app
- The Scrobbles, This week and Loved widgets, and the four counters widget, now show a second value inside their Material shape: plays added today, days with music this week, days in a row, and plays per day
- Top artists widget: the photos of your three top artists inside the Material shapes, with their rank, names and plays
- Artist of the week widget: the artist photo inside the clover
- Your profile picture in the Scrobbles, This week and Loved widgets, and the cover of the last song in the Today widget
- New option to show or hide the photos in the widgets

### App
- The first setup uses the same selectors as the rest of the app (connected buttons, search field, buttons)
- A Settings button on every error screen (Dashboard, Rankings, Charts, History, Search), so a service or API key problem can always be fixed from the app
- Settings: the big groups open on their own pages, no more long scrolling (Appearance: covers and shapes, interface, widgets; Dashboard: header and animations, Discover; Sync: friends; Backup: crash log; Account: API keys)
- The notification for regular syncs is off by default (the full history download still shows its progress)

### Updates
- The update download ripples with the wavy line of the app
- On Android 16, the download shows as a live update, with the percent in the status bar
- An install that failed can be tried again at once for 30 minutes, without downloading the update again

