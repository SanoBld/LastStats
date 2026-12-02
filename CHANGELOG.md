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


## v4.6.0

Year recap ("Wrapped") redesigned, still in Material You:
- Story-like: swipe up to go to the next slide, tap left / right also works; each slide only animates once it is fully on screen
- Cleaner screens: no more button bar at the bottom, the other options are in one menu at the top
- Now playing as a small spinning disc with the song's cover at the top left (tap to play / pause)
- Loading screen that fetches every picture, animated cover and song preview first, so nothing pops in late, then "Ready for your year?" with the year to pick
- The interface takes the colours of each slide's picture, with a smooth fade (off in eco mode)
- One picture layout (full screen by default, band or none) for every slide
- Shapes that dance to the song playing: they swell with its loudness and kick on its beat (read from the preview itself, no microphone)
- Opening with the year in dancing shapes
- Teasers that move on by themselves ("So we did the math…"), with time to read them, then the answer lands after a short suspense
- Total of the year revealed with rolling digits and a word for it (Not bad, Impressive, Remarkable, Monumental)
- Your first song of the year, with its date and time
- Top artists, top songs and top albums as packs of collectible cards: swipe across the top of the pack to cut it open (with vibrations), cards #5 to #2 are dealt, #1 trembles and flips
- Each card shows plays, share of the year, first play and favourite song (favourite month for songs), under a holographic foil with sparkles; tap a small card to swap it with the big one and hear it
- Artists and albums play the song you listened to most from them
- New "music status" slide: love triangle, soulmate, explorer or steady listener
- Music twin: a teaser, then what links you, drawn as a glowing link
- Slides fit every screen size without scrolling; layout kept to a phone width on tablets and computers
- New texts in all 10 languages

3D cards (artist, song, album, friend sheets):
- Holographic foil and sparkles that follow the tilt, stronger on rarer tiers
- Rim light catching the light on the edge facing it
- Redesigned back side with Material shapes (fading into the card, no more hard cut) and info pills
