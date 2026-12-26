<h1 align="center">
  <picture>
    <source media="(prefers-color-scheme: dark)" srcset="docs/design/logo/vn-launcher-logo-dark.svg">
    <img alt="VN Launcher" src="docs/design/logo/vn-launcher-logo-light.svg" height="96">
  </picture>
</h1>

<p align="center">
  <a href="https://github.com/JulioInAction/vn-launcher/releases/latest">
    <img src="https://img.shields.io/github/v/release/JulioInAction/vn-launcher?label=latest%20version&color=F2A0B5" alt="Latest version">
  </a>
  <a href="https://github.com/JulioInAction/vn-launcher/releases">
    <img src="https://img.shields.io/github/downloads/JulioInAction/vn-launcher/total?label=downloads" alt="Downloads">
  </a>
  <img src="https://img.shields.io/badge/platform-Windows-0078D4" alt="Platform: Windows">
  <img src="https://img.shields.io/badge/Java-26-ED8B00" alt="Java 26">
  <a href="LICENSE">
    <img src="https://img.shields.io/github/license/JulioInAction/vn-launcher?label=license" alt="License">
  </a>
</p>

<p align="center">
  A library, launcher and playtime tracker for visual novels, powered by data from
  <a href="https://vndb.org">VNDB</a>. Built with Java and JavaFX.
</p>

![The VN Launcher library](docs/screenshots/library.png)

![A visual novel's page, with its screenshots and routes](docs/screenshots/vn-detail.png)

## What it is

VN Launcher brings all your visual novels together in one place, no matter where you bought them.
Many of them aren't on Steam, so they end up scattered across folders, Japanese stores and external
drives, and it's hard to remember which one you were playing or which routes you had left.

You search for the novel on VNDB, add it to your library, tell the app where its `.exe` is, and from
then on you open it from there. The app tracks how long you play, keeps a record of the routes you've
finished and, if needed, launches the game with Locale Emulator so Japanese text doesn't come out garbled.

## Features

- Search for novels on VNDB and check their page before adding them
- Cover grid library, with a search box, filters by status and tag, and several sorting options
- Sorting by title groups series together (official sequels and prequels) and puts them in reading order
- Adjustable cover size with a slider or Ctrl + mouse wheel
- Automatic statuses based on what you play (Playing, Pending, Completed), or set by hand, including On hold and Dropped
- Custom shelves with colours, so you can organise things your way
- Scans a games folder and suggests which novel each one is, so you can add them all at once with their executables
- A page for each novel with its description, tags, screenshots and main characters
- Heroine routes in whatever order you like, marking the ones in progress and the ones you've finished
- Launches games directly, with Locale Emulator if they need it, and opens their configuration tool
- Counts play sessions and total playtime for each novel
- You can swap the cover for one from another edition or for your own image
- Light and dark themes, or follow the system setting
- Available in Spanish and English, with novel titles in romaji, in their original language or as the official English title
- Stores covers and VNDB data locally, so your library looks the same offline
- Automatic backups, plus export or import of your whole profile as a `.zip`
- Notifies you when a new version is out, then downloads and installs it from within the app

## Platforms

- **Windows 10 and 11 (64-bit).** This is what it's designed for, and the only platform with an installer.
- **Linux:** you can run it from source, but launching Windows games doesn't work yet, since it
  doesn't use Wine or Proton.

## Installation

### Windows

1. Download `VN-Launcher-x.y.z.exe` from the [latest release](https://github.com/JulioInAction/vn-launcher/releases/latest) and open it.
2. The installer isn't signed, so Windows SmartScreen will warn you the first time: click
   "More info" and then "Run anyway".

It installs for your user only, without asking for administrator rights, and ships with its own Java,
so you don't need to install anything else. To update, just install the new version over the old one:
your data stays where it was.

### Locale Emulator (optional)

Some Japanese novels only work properly with a Japanese system locale. If that's your case, install
[Locale Emulator](https://github.com/xupefei/Locale-Emulator), point the app to `LEProc.exe` in
Settings and enable it in the options of each game that needs it.

## Building from source

### Requirements

- JDK 26
- Maven 3.9 or later
- To build the Windows installer, you also need WiX Toolset 3:

```bash
winget install --id WiXToolset.WiXToolset
```

### Build

```bash
# Run the tests
mvn test

# Start the application
mvn javafx:run

# Build the installer (output in target/instalador)
mvn clean package -P instalador

# Without WiX: portable version, a folder containing "VN Launcher.exe"
mvn clean package -P instalador -Djpackage.options=src/packaging/windows/portable.txt
```

## Where data is stored

On Windows, in `%LOCALAPPDATA%\VNLauncher` (on Linux, in `~/.vnlauncher`):

```
VNLauncher/
├── library.db    # library, routes, playtime and settings (SQLite)
├── images/       # covers and screenshots downloaded from VNDB (can be cleared from Settings)
├── covers/       # covers you choose yourself
├── backups/      # automatic backups (the last 5 are kept)
└── logs/         # error logs
```

Uninstalling the app doesn't delete this folder.

## Coming soon

- Discord Rich Presence, so your profile shows what you're playing
- Syncing with your VNDB list
- A Steam Deck version, someday

## Tech stack

- Java 26 and JavaFX 26
- SQLite (with `sqlite-jdbc`) and custom migrations
- Jackson to read the [VNDB API](https://api.vndb.org/kana)
- `jlink` and `jpackage` (with WiX) for the installer

## Documentation

These documents are in Spanish.

- [`CHANGELOG.md`](CHANGELOG.md): changes in each version
- [`docs/development.md`](docs/development.md): how it works under the hood (playtime, backups, profiles, search…)
- [`docs/design.md`](docs/design.md): the visual guide, with colours, typography and components

## License

VN Launcher is free software under the [MIT](LICENSE) license.

Visual novel data and images come from [VNDB](https://vndb.org) and are subject to its terms of use;
this project has no official affiliation with VNDB. Locale Emulator (LGPL-3.0) isn't bundled: you
install it yourself and the app just runs it. The Inter and Zen Kaku Gothic New fonts are licensed
under the SIL Open Font License 1.1. The remaining licenses for bundled components are listed in
[`docs/development.md`](docs/development.md#licencias).
