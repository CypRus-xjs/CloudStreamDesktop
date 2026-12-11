<p align="center">
  <img src="screenshots/banner.png" alt="OrionStream: a Windows desktop app for movies, series and anime" width="100%">
</p>

<h3 align="center">Movies, series and anime on Windows, with the extensions you choose.</h3>

<p align="center">
  <a href="https://github.com/CypRus-xjs/CloudStreamDesktop/releases/latest"><img alt="Latest release" src="https://img.shields.io/github/v/release/CypRus-xjs/CloudStreamDesktop?color=e53935&label=latest%20build"></a>
  <img alt="Platform" src="https://img.shields.io/badge/platform-Windows%2010%20%7C%2011-0078D4">
  <img alt="Built with Kotlin and Compose Multiplatform" src="https://img.shields.io/badge/Kotlin%20%2B%20Compose%20Multiplatform-7F52FF">
  <a href="LICENSE"><img alt="License" src="https://img.shields.io/github/license/CypRus-xjs/CloudStreamDesktop?color=3fb950"></a>
</p>

<p align="center">
  <a href="https://github.com/CypRus-xjs/CloudStreamDesktop/releases/latest/download/OrionStream.msi"><img alt="Download the Windows installer" src="https://img.shields.io/badge/Download%20for%20Windows-OrionStream.msi-e53935?style=for-the-badge&logo=windows11&logoColor=white"></a>
  &nbsp;
  <a href="https://github.com/CypRus-xjs/CloudStreamDesktop/releases/latest/download/OrionStream.msi.sha256"><img alt="SHA-256 checksum" src="https://img.shields.io/badge/SHA--256-checksum-2b2d42?style=for-the-badge"></a>
</p>

> **Work in progress.** This Windows desktop application is under active development. Some features, including provider search, Continue Watching artwork, and high-quality HDR playback, still need further verification. Do not treat current builds as a stable release.

OrionStream is a Kotlin/Compose Multiplatform Windows application for watching movies, series and anime through user-installed extensions. It was inspired by the open-source CloudStream Android app and shares its extension format, but it is a separate project with its own name, icon and interface. The app ships with no sources: you add the extensions you are allowed to use. This repository focuses on Windows and is not an official release of the upstream CloudStream Android application.

## Features

- **Your own extensions** — add a repository by preset, URL or shortcode, then install `.cs3` plugins. Each one becomes a provider on Home.
- **Browse and search** — a featured carousel, provider selector, category filters and poster rails, plus search across every installed provider.
- **A player made for the desktop** — keyboard shortcuts, adjustable seek step, playback speed, resize mode, and audio and subtitle track pickers.
- **Episode list beside the video** — a sidebar with episode thumbnails, so you can jump to any episode without leaving playback.
- **Pick your source** — see every stream a provider returns, with its quality, and switch to another source mid-playback.
- **Keeps your place** — Continue Watching, watchlist, history and downloads stay in one local folder that survives upgrades.
- **Autoplay with a countdown** — when an episode ends, the next one starts after 5 seconds unless you cancel.

## Screenshots

<p align="center">
  <img src="screenshots/home.png" alt="OrionStream Home screen with the featured carousel and Continue Watching row" width="100%">
</p>

<table>
  <tr>
    <td width="50%">
      <img src="screenshots/home-rails.png" alt="Home screen with poster rails and ratings" width="100%">
    </td>
    <td width="50%">
      <img src="screenshots/details.png" alt="Title details with ratings, synopsis, season tabs and episode thumbnails" width="100%">
    </td>
  </tr>
  <tr>
    <td><sub><b>Rails for every tab</b> — posters, ratings and hover actions</sub></td>
    <td><sub><b>Details</b> — ratings, synopsis, season tabs and episodes</sub></td>
  </tr>
  <tr>
    <td>
      <img src="screenshots/player.png" alt="Player with the transport bar and keyboard shortcuts" width="100%">
    </td>
    <td>
      <img src="screenshots/player-episodes.png" alt="Player with the episode sidebar open" width="100%">
    </td>
  </tr>
  <tr>
    <td><sub><b>Player</b> — transport bar, seek step and track pickers</sub></td>
    <td><sub><b>Episode sidebar</b> — thumbnails and the current episode highlighted</sub></td>
  </tr>
  <tr>
    <td>
      <img src="screenshots/streams.png" alt="Stream picker listing mirrors with quality, size, Play and Download" width="100%">
    </td>
    <td>
      <img src="screenshots/extensions.png" alt="Extensions marketplace with repository tabs and install buttons" width="100%">
    </td>
  </tr>
  <tr>
    <td><sub><b>Stream picker</b> — every mirror with quality, size and Play or Download</sub></td>
    <td><sub><b>Extensions</b> — repositories, language filters, one-click install</sub></td>
  </tr>
</table>

<p align="center">
  <img src="screenshots/settings.png" alt="Settings screen with playback, appearance and download options" width="100%">
</p>

## Download and install (Windows)

The latest verified build is [OrionStream.msi](https://github.com/CypRus-xjs/CloudStreamDesktop/releases/latest/download/OrionStream.msi) (about 85 MB, currently 1.2.0). It is a development build, not a stable release. Every version is also listed under [Releases](https://github.com/CypRus-xjs/CloudStreamDesktop/releases).

1. Download the MSI from the link above.
2. Optionally verify the download: run `Get-FileHash .\OrionStream.msi -Algorithm SHA256` in PowerShell and compare it with the digest in [OrionStream.msi.sha256](https://github.com/CypRus-xjs/CloudStreamDesktop/releases/latest/download/OrionStream.msi.sha256) (the hash is the part before `*`).
3. Run the MSI. It is not code-signed, so SmartScreen may show "Windows protected your PC" — choose **More info**, then **Run anyway**.
4. The install is per-user and needs no administrator rights. It defaults to `%LOCALAPPDATA%\OrionStream` and lets you choose another folder; it adds Start menu and desktop shortcuts.
5. Launch **OrionStream** from the Start menu, then follow *First run* below.

Installing a newer MSI does not enable automatic updates; install a future build manually. Version 1.2.0 uses the new name, so it installs beside an older CloudStream Desktop build instead of upgrading it. To keep your settings and extensions, copy the old `CloudStreamData` folder into the new install folder before the first launch, then remove the old app.

### First run

1. Open the **Extensions** tab.
2. Add a repository: pick one of the presets (Phisher, Official, MegaRepo) or paste a repo URL or shortcode such as `phisher`. Only add sources you are legally allowed to use; the app ships with none.
3. Install the extensions you want. They download as `.cs3` plugins and show up as providers on the Home screen.
4. Back on **Home**, select a provider, browse or search, open a title, then pick an episode and a stream to start playback.

### Your data and upgrades

Settings, watchlist, history, downloads and extensions live in the `CloudStreamData` folder beside the app (`%LOCALAPPDATA%\OrionStream\CloudStreamData` for the default per-user install, or the per-user fallback when the app folder is read-only). The folder keeps its original name so data from earlier builds still loads. The installer carries no recursive install-folder cleanup, so it never removes that folder. Close the app, copy `CloudStreamData` somewhere safe as a rollback point, then run a newer MSI with the same install folder — it upgrades the existing 1.2.x install in place instead of adding a second copy.

### Keyboard

| Key | Action |
| --- | --- |
| `Ctrl+K` | Open search |
| `Esc` | Leave fullscreen, or go back |
| `Space` | Play or pause in the player |
| `←` / `→` | Seek by the step set in Settings |

## Build on Windows

Requirements: Git, JDK 17, and the included Gradle wrapper. Set `JAVA_HOME` to your JDK 17 folder, then run these commands from the repository root in PowerShell:

```powershell
$env:JAVA_HOME = "C:\Path\To\JDK17"
.\gradlew.bat :desktopApp:compileKotlinJvm
.\gradlew.bat :desktopApp:createDistributable :desktopApp:packageMsi
```

The MSI is generated under `desktopApp\build\compose\binaries\main\msi\`.

### Dependency updates

Every configuration is locked (`dependencyLocking { lockAllConfigurations() }`), so a version bump alone will not build: the lockfiles must be regenerated in the same commit.

```powershell
.\gradlew.bat --write-locks :desktopApp:compileKotlinJvm
```

Regenerate for a module only after its dependencies actually change, and include every affected `gradle.lockfile` (including `buildscript-gradle.lockfile`) in the commit. Dependency-bot PRs that touch `gradle/libs.versions.toml` without the lockfiles fail the build and must be completed locally first.

## Project history and upstream attribution

This desktop work contains code derived from the CloudStream project, and its extension format comes from that project. The upstream project and its license notices remain in the source tree. See [LICENSE](LICENSE) and the preserved [upstream Android README](docs/upstream-cloudstream/README.android-upstream.md). Please review upstream and third-party notices before redistributing builds.

## Reporting problems and security

When reporting a bug, include the app version, Windows version, steps to reproduce, and relevant logs with private information removed. Do not post passwords, API tokens, private stream links, or personal data. For security issues, follow [SECURITY.md](SECURITY.md) and report privately instead of opening a public issue.

## License

See [LICENSE](LICENSE). Check the licenses of included libraries and assets before redistributing the application.
