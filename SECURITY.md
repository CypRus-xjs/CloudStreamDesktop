# Security policy

## Supported versions

Only the newest Windows MSI published under [Releases](https://github.com/CypRus-xjs/CloudStreamDesktop/releases) receives fixes. Older builds are kept for reference only.

## Reporting a vulnerability

Please report security issues **privately** through GitHub, not in a public issue:

1. Open the [Security tab](https://github.com/CypRus-xjs/CloudStreamDesktop/security) of this repository.
2. Choose **Report a vulnerability** (private vulnerability reporting is enabled).

Include the affected version, Windows version, steps to reproduce, and any logs with personal data removed. Do not paste API tokens, credentials, private stream URLs, or copyrighted media.

Expect an initial reply within about two weeks. This is a spare-time project, so there is no paid support or guaranteed response time.

## Scope

In scope:

- The desktop application and its MSI packaging in this repository.
- Anything that lets a malicious extension or stream escape the app's expectations: arbitrary command execution, file writes outside the app data folder, or installer behaviour that deletes user data.
- Credentials or personal data leaking from the app.

Out of scope:

- Third-party extensions, repositories and streams. They are installed by the user and run third-party code; report problems to their authors. The app ships with no sources and does not endorse any.
- Content legality. See the README.
- Findings that require an attacker to already control the user's machine or their extension list.

## Good practice for users

- Install only from this repository's Releases page, and verify the SHA-256 digest next to the download.
- Install extensions only from repositories you trust; they run inside the app.
- Treat SmartScreen warnings as expected for unsigned builds, but never bypass them for a file from somewhere other than the official release page.
