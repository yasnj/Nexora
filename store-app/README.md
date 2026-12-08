# Nexora Store

A lightweight Android app catalog client for `https://nexorano.xo.je/api/`.

## Features

- Browse published apps and games.
- Search from the header.
- Browse categories on a dedicated screen.
- View app details, screenshots, and changelog.
- Download APK files to `Downloads/NexoraStore` and open Android's package installer.
- Keep a local download list and compare downloaded versions with the current public catalog to show updates.

The app does not silently install APKs. Android's package installer always asks the user to confirm installation.

Minimum SDK is Android 2.3.3 (API 10). Actual runtime compatibility should be verified on a physical legacy device.

APK delivery requires the website's `api/download.php` endpoint to be deployed and reachable on the hosting account.