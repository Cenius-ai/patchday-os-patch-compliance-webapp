# Patchday OS Patch Compliance — complete Full-stack app monitoring dashboard example app

**Patchday OS Patch Compliance** is Apache-2.0-licensed and fully open-source: a monitoring dashboard written in Full-stack app that you can run, modify, and ship commercially without restrictions. Patchday OS Patch Compliance is a self-contained, open-source patch-compliance console for sysadmins: it tracks hosts with their operating system and pending patches, an errata catalog grouped by severity, maintenance…. Grab Patchday OS Patch Compliance from this repo and self-host it, or [remix it on cenius.ai](https://cenius.ai/marketplace/p/patchday-os-patch-compliance?ref=gh&utm_campaign=patchday-os-patch-compliance-webapp) — the platform grants full rebrand rights on every change.


[![License: Apache 2.0](https://img.shields.io/badge/License-Apache%202.0-blue.svg)](LICENSE) ![Stack](https://img.shields.io/badge/Stack-Full--stack%20app-3b82f6) [![Built with cenius.ai](https://img.shields.io/badge/Built%20with-cenius.ai-8b5cf6)](https://cenius.ai)

[![Open in cenius.ai](https://img.shields.io/badge/▶%20Open%20%26%20edit%20in-cenius.ai-8b5cf6?style=for-the-badge)](https://cenius.ai/marketplace/p/patchday-os-patch-compliance?ref=gh&utm_campaign=patchday-os-patch-compliance-webapp)

> **▶ [Open & edit in cenius.ai](https://cenius.ai/marketplace/p/patchday-os-patch-compliance?ref=gh&utm_campaign=patchday-os-patch-compliance-webapp)** — one click to an editable workspace: describe changes in plain English, get an instant preview, one-click deploy and host. Modifications made on the platform come with full rebrand & relicense rights.

_Local clone? See [Quick start](#quick-start) below. cenius.ai is the zero-setup path._

## Demo

![Patchday OS Patch Compliance — monitoring dashboard](.github/media/poster.png)

![Patchday OS Patch Compliance demo — monitoring dashboard built with Full-stack app](.github/media/hero_flagship.gif)

▶ **[See it in action](https://cenius.ai/marketplace/p/patchday-os-patch-compliance?ref=gh&utm_campaign=patchday-os-patch-compliance-webapp)** — full demo on the project page · [MP4](.github/media/demo.mp4)

## Screenshots

<img src=".github/media/shot-1.png" width="32%" alt="Patchday OS Patch Compliance monitoring dashboard screenshot 1"/> <img src=".github/media/shot-2.png" width="32%" alt="Patchday OS Patch Compliance monitoring dashboard screenshot 2"/> <img src=".github/media/shot-3.png" width="32%" alt="Patchday OS Patch Compliance monitoring dashboard screenshot 3"/>

## Quick start

```bash
./install.sh   # installs dependencies + seeds demo data
```

See [`INSTALL.md`](INSTALL.md) for full setup and usage instructions.

## Features

- Email and password sign-in
- Host inventory with OS and pending patches
- Errata catalog grouped by severity
- Maintenance windows for patching
- Compliance percentage per host group
- Dashboard overview
- Seeded demo workspace and README

## Architecture

`install.sh` wires up dependencies and loads seed records; after it runs the app has real data to show. The Full-stack app codebase (239 files) is self-contained — no external services needed to evaluate it. Top-level layout: `data/`, `docs/`, `libs/`, `scripts/`, `src/`. Installation walkthrough: [`INSTALL.md`](INSTALL.md).

## Usage guide

### Overview

This is **patchday** — an importable library / package. This document covers the surface area you can use, with copy-pasteable examples for each entry point. For setup, see `INSTALL.md`.

### Quickstart

```
## See the source files listed above for the public API surface.
```

### Public API

**34** public symbols were detected at the library surface.

_Full guide: [`USAGE.md`](USAGE.md)_

## FAQ

### How do I run Patchday OS Patch Compliance on my own server?

It runs entirely on your own machine. Clone, run `./install.sh`, and follow [`INSTALL.md`](INSTALL.md) — the whole stack is in this repo, no external dependencies required.

### How do I make Patchday OS Patch Compliance my own brand?

Yes. The MIT license lets you remove the original branding and ship under your own name. For a guided approach, [remix it on cenius.ai](https://cenius.ai/marketplace/p/patchday-os-patch-compliance?ref=gh&utm_campaign=patchday-os-patch-compliance-webapp): you get a fresh build with full rebrand and relicense rights.

### Is it OK to ship Patchday OS Patch Compliance as part of a product?

Yes. The code is Apache-2.0-licensed — use it, modify it, and ship it commercially. See [LICENSE](LICENSE).

### How is Patchday OS Patch Compliance built technically?

Powered by Full-stack app. This repo is the real thing — full source, seed data, and all — ready to clone and start up. Highlights include dashboard overview.

### Is there a no-code way to modify Patchday OS Patch Compliance?

Open it on [cenius.ai](https://cenius.ai/marketplace/p/patchday-os-patch-compliance?ref=gh&utm_campaign=patchday-os-patch-compliance-webapp) and describe the changes you want in plain English — the platform modifies the app and gives you a new, downloadable build.

## License & rebranding

Released under the [Apache License 2.0](LICENSE) (© 2026 Cenius AI) — free for personal and commercial use. The Cenius name/logo are trademarks (see NOTICE).

**Need a customized version?** [Remix this app on cenius.ai](https://cenius.ai/marketplace/p/patchday-os-patch-compliance?ref=gh&utm_campaign=patchday-os-patch-compliance-webapp) — modifications made on the platform come with **full rebrand & relicense rights** over your derivative.

## Built with cenius.ai

This entire application — code, design, seeded demo data — was generated on **[cenius.ai](https://cenius.ai)** from a plain-English description.

- 🚀 [Build your own app on cenius.ai](https://cenius.ai)
- 🎛️ [Remix Patchday OS Patch Compliance on the marketplace](https://cenius.ai/marketplace/p/patchday-os-patch-compliance?ref=gh&utm_campaign=patchday-os-patch-compliance-webapp) — open it in a workspace, prompt for changes, and ship your own version.

More open-source apps: [the Cenius-ai catalog](https://github.com/Cenius-ai) · [showcase index](https://github.com/Cenius-ai/showcase)
