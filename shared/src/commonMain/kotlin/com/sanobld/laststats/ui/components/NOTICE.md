# Notes on the shared UI components

- `BrandPaths.kt` is generated from the logo SVG files of the original app. The logos belong to their owners
  (Last.fm, Spotify, YouTube Music, Apple Music, Deezer, MusicBrainz, ListenBrainz, GitHub, Discord…).
  They are shown only to name the service a link or a button goes to.
- `MotionArtworkVideo` plays real video on Android (Media3 ExoPlayer, with HLS). Computers and iPhone have no video
  player bundled yet, so they keep the still cover and the page hides its video toggle.
- `Tilt3DCard` reads the accelerometer on Android and iPhone. On computers the mouse hover tilts the card.
- `M3OverlayHost()` is placed once in `App()`. The bubble menu, the confetti, the shared snackbar and the update
  install sheet all start from there, without any context.
