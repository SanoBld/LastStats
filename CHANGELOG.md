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

### App
- Faster start: the app no longer reads your whole scrobble history when it opens, only this year and the last one. Older years load the first time a screen needs them
- Recaps, widgets, the dashboard and the item pages find the scrobbles of a period much faster
- New notification icon with the current LastStats logo, centred and sharp in the status bar and in the notifications

### Website
- New screenshot and video viewer in the Material You style: a blurred backdrop tinted with the site colours, the picture in a rounded card that springs in, a floating toolbar (zoom in / out, open the original, close) and the hint shown as a chip
- Zoom follows the mouse: click to zoom where you clicked, then move to look around the screenshot (`+` / `-` on the keyboard work too)
- The viewer is easier to use with the keyboard: focus goes to the close button, Tab stays inside the viewer, and focus comes back where it was when it closes
- The viewer buttons and hint are translated in every language of the site

### Fixes
- Spotify login: signing in no longer fails with "Oops! Something went wrong". The login page now shows as your phone's browser, and the login finishes as soon as Spotify accepts it
- Spotify login: "Continue with Google / Facebook / Apple" is refused by those services inside an app. LastStats now says so and brings you back to the Spotify form, where you can sign in with your email and a code
- Website: hovering a screenshot in "The app in detail" no longer leaves an empty band under it — the rest of the screenshot shows instead
