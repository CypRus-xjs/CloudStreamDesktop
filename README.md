# CloudStream Desktop

> **Work in progress.** This Windows desktop application is under active development. Some features, including provider search, Continue Watching artwork, and high-quality HDR playback, still need further verification. Do not treat current builds as a stable release.

CloudStream Desktop is a Kotlin/Compose Multiplatform Windows application built from and alongside the open-source CloudStream project. It aims to provide a desktop interface for browsing media through user-installed extensions and playing supported streams. The app does not include or endorse any particular streaming source; users are responsible for choosing lawful extensions and content.

This repository currently focuses on Windows. It is not an official release of the upstream CloudStream Android application.

## Current status

- Windows desktop build and MSI packaging are available.
- Extension support, search, playback, and watch history are being developed and tested.
- Provider and stream compatibility can vary. Some codecs, HDR formats, and high-bitrate streams also depend on the user's PC, graphics hardware, display, and network.
- No stable-release or automatic-update promise is made yet.

## Download and install (Windows)

The latest verified build is [CloudStream.msi](https://github.com/CypRus-xjs/CloudStreamDesktop/releases/latest/download/CloudStream.msi) (about 85 MB, currently 1.1.6). It is a development build, not a stable release. Every version is also listed under [Releases](https://github.com/CypRus-xjs/CloudStreamDesktop/releases).

1. Download the MSI from the link above.
2. Optionally verify the download: run `Get-FileHash .\CloudStream.msi -Algorithm SHA256` in PowerShell and compare it with the digest in [CloudStream.msi.sha256](https://github.com/CypRus-xjs/CloudStreamDesktop/releases/latest/download/CloudStream.msi.sha256) (the hash is the part before `*`).
3. Run the MSI. It is not code-signed, so SmartScreen may show "Windows protected your PC" — choose **More info**, then **Run anyway**.
4. The install is per-user and needs no administrator rights. It defaults to `%LOCALAPPDATA%\CloudStream` and lets you choose another folder; it adds Start menu and desktop shortcuts.
5. Launch **CloudStream** from the Start menu, then follow *First run* below.

Installing a newer MSI does not enable automatic updates; install a future build manually.

### First run

1. Open the **Extensions** tab.
2. Add a repository: pick one of the presets (Phisher, Official, MegaRepo) or paste a repo URL or shortcode such as `phisher`. Only add sources you are legally allowed to use; the app ships with none.
3. Install the extensions you want. They download as `.cs3` plugins and show up as providers on the Home screen.
4. Back on **Home**, select a provider, browse or search, open a title, then pick an episode and a stream to start playback.

Keyboard: `Ctrl+K` opens search, `Esc` leaves fullscreen or goes back, and in the player `Space` plays or pauses while `←`/`→` seek by the step set in Settings.

Upgrading keeps your library: settings, watchlist, history, downloads and extensions live in the `CloudStreamData` folder beside the app (`%LOCALAPPDATA%\CloudStream\CloudStreamData` for the default per-user install, or the per-user fallback when the app folder is read-only). The installer carries no recursive install-folder cleanup, so it never removes that folder. Close the app, copy `CloudStreamData` somewhere safe as a rollback point, then run the newer MSI with the same install folder — it upgrades the existing 1.x install in place (same UpgradeCode) instead of adding a second copy.

## Home screen

These screenshots show the running Windows desktop app. The Home screen includes the featured carousel, provider selector, category filters, and poster rails.

<table>
  <tr>
    <td><img src="screenshots/homepage/home-featured-drive.png" alt="CloudStream Desktop Home with the Drive The Pretenders featured carousel" width="480"></td>
    <td><img src="screenshots/homepage/home-featured-dhindora.png" alt="CloudStream Desktop Home with the Dhindora featured carousel" width="480"></td>
  </tr>
  <tr>
    <td><img src="screenshots/homepage/home-featured-baththa.png" alt="CloudStream Desktop Home with the Baththa featured carousel" width="480"></td>
    <td><img src="screenshots/homepage/home-content-rails.png" alt="CloudStream Desktop Home showing the Bollywood and Hollywood content rails" width="480"></td>
  </tr>
</table>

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

This desktop work contains code derived from the CloudStream project. The upstream project and its license notices remain in the source tree. See [LICENSE](LICENSE) and the preserved [upstream Android README](docs/upstream-cloudstream/README.android-upstream.md). Please review upstream and third-party notices before redistributing builds.

## Reporting problems

When reporting a bug, include the app version, Windows version, steps to reproduce, and relevant logs with private information removed. Do not post passwords, API tokens, private stream links, or personal data.

## License

See [LICENSE](LICENSE). Check the licenses of included libraries and assets before redistributing the application.
