# Contributing to LastStats

Thanks for helping! A few simple rules keep the project tidy.

## Before you start

- **Bug or idea?** Open an [issue](https://github.com/SanoBld/LastStats/issues) first, unless it is a very small fix.
- **Question?** Ask on [Discord](https://discord.gg/JjqmkQgZBs).
- **Security problem?** Never in a public issue: use [Report a vulnerability](https://github.com/SanoBld/LastStats/security/advisories/new).

## Commit messages

One commit = one change. Start the message with its type:

| Type | Use it for | Example |
|---|---|---|
| `feat:` | something new | `feat: add chart filters` |
| `fix:` | a bug fix | `fix: crash when opening the app on Android` |
| `style:` | look only, same behavior | `style: align the profile buttons` |
| `refactor:` | code cleanup, same behavior | `refactor: split the settings page` |
| `docs:` | README, changelog, guides | `docs: update the install steps` |
| `chore:` | build, versions, workflows | `chore: update Gradle` |

Keep the first line short (about 70 characters) and say what changes. Avoid messages like `test`, `update` or `Return`.

Add `[skip ci]` at the end only when the commit must not start a build.

## Pull requests

1. Fork the repository and create a branch from `master`.
2. Check that the app builds (see "Build from source" in the [README](README.md)).
3. Open the pull request to `master`, with a screenshot if something visible changes.

Pull requests are merged as a single commit. The title becomes the commit message, so use the same format as above.

## Never commit

- API keys, passwords, tokens or `local.properties`.
- Build files (`build/`, APK, IPA, installers).

## License

LastStats is under [GPL-3.0](LICENSE). By contributing, you agree that your code is under the same license. If you reuse code from another project, check that its license is compatible and add the credit to `NOTICE.md`.
