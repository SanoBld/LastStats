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

- Settings > API now has two tabs: "Sources" and "All APIs"
- Image sources, video sources and metadata sources are folded cards: tap to unfold
- New: link Last.fm AND ListenBrainz, merge both histories (holes are filled by the other service, the same play within 1 minute is kept once)
- New login choice "Both services", in 3 steps: Last.fm, ListenBrainz, main service + merge option
- Last.fm logo added on the login screen
- Merge can be switched on or off later in Settings > API > Sources

## v4.5.2

- Last.fm API keys are back and available