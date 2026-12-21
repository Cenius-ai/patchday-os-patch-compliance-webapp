# Using patchday

## Overview

This is **patchday** — an importable library / package. This document covers the surface area you can use, with copy-pasteable examples for each entry point. For setup, see `INSTALL.md`.

## Quickstart

```
# See the source files listed above for the public API surface.
```

## Public API

**34** public symbols were detected at the library surface.

| Symbol | Source |
|--------|--------|
| `ApiError` | `src/main/resources/public/lib/api.js` |
| `api` | `src/main/resources/public/lib/api.js` |
| `onUnauthorized` | `src/main/resources/public/lib/api.js` |
| `append` | `src/main/resources/public/lib/dom.js` |
| `applyFieldErrors` | `src/main/resources/public/lib/dom.js` |
| `band` | `src/main/resources/public/lib/dom.js` |
| `clear` | `src/main/resources/public/lib/dom.js` |
| `createDialog` | `src/main/resources/public/lib/dom.js` |
| `createField` | `src/main/resources/public/lib/dom.js` |
| `el` | `src/main/resources/public/lib/dom.js` |
| `emptyState` | `src/main/resources/public/lib/dom.js` |
| `errorBanner` | `src/main/resources/public/lib/dom.js` |
| `fmtDate` | `src/main/resources/public/lib/dom.js` |
| `fmtDateTime` | `src/main/resources/public/lib/dom.js` |
| `infoBanner` | `src/main/resources/public/lib/dom.js` |
| `meter` | `src/main/resources/public/lib/dom.js` |
| `mount` | `src/main/resources/public/lib/dom.js` |
| `plural` | `src/main/resources/public/lib/dom.js` |
| `relativeTime` | `src/main/resources/public/lib/dom.js` |
| `severityBadge` | `src/main/resources/public/lib/dom.js` |
| `skeletonRows` | `src/main/resources/public/lib/dom.js` |
| `statusBadge` | `src/main/resources/public/lib/dom.js` |
| `toast` | `src/main/resources/public/lib/dom.js` |
| `warnBanner` | `src/main/resources/public/lib/dom.js` |
| `createRouter` | `src/main/resources/public/lib/router.js` |
| `matchRoute` | `src/main/resources/public/lib/router.js` |
| `render` | `src/main/resources/public/pages/dashboard.js` |
| `render` | `src/main/resources/public/pages/errata.js` |
| `render` | `src/main/resources/public/pages/groups.js` |
| `render` | `src/main/resources/public/pages/host-detail.js` |

_… and 4 more (truncated)._

### Import examples

```
# See the source files listed above for the public API surface.
```

## Worked example

1. Install: `pip install patchday` (Python) / `npm install patchday` (Node) — see the Import examples section above for the right command for your language.
2. Import + call the public surface in your own code.
3. Run your test suite to verify the integration before shipping.

## Reference

### Entry points

_No explicit entry points declared in this project's manifests._

### Surface index (auto-extracted)

| Kind | Title | Source file |
|------|-------|-------------|
| function | `ApiError` | `src/main/resources/public/lib/api.js` |
| function | `api` | `src/main/resources/public/lib/api.js` |
| function | `onUnauthorized` | `src/main/resources/public/lib/api.js` |
| function | `append` | `src/main/resources/public/lib/dom.js` |
| function | `applyFieldErrors` | `src/main/resources/public/lib/dom.js` |
| function | `band` | `src/main/resources/public/lib/dom.js` |
| function | `clear` | `src/main/resources/public/lib/dom.js` |
| function | `createDialog` | `src/main/resources/public/lib/dom.js` |
| function | `createField` | `src/main/resources/public/lib/dom.js` |
| function | `el` | `src/main/resources/public/lib/dom.js` |
| function | `emptyState` | `src/main/resources/public/lib/dom.js` |
| function | `errorBanner` | `src/main/resources/public/lib/dom.js` |
| function | `fmtDate` | `src/main/resources/public/lib/dom.js` |
| function | `fmtDateTime` | `src/main/resources/public/lib/dom.js` |
| function | `infoBanner` | `src/main/resources/public/lib/dom.js` |
| function | `meter` | `src/main/resources/public/lib/dom.js` |
| function | `mount` | `src/main/resources/public/lib/dom.js` |
| function | `plural` | `src/main/resources/public/lib/dom.js` |
| function | `relativeTime` | `src/main/resources/public/lib/dom.js` |
| function | `severityBadge` | `src/main/resources/public/lib/dom.js` |
| function | `skeletonRows` | `src/main/resources/public/lib/dom.js` |
| function | `statusBadge` | `src/main/resources/public/lib/dom.js` |
| function | `toast` | `src/main/resources/public/lib/dom.js` |
| function | `warnBanner` | `src/main/resources/public/lib/dom.js` |
| function | `createRouter` | `src/main/resources/public/lib/router.js` |
| function | `matchRoute` | `src/main/resources/public/lib/router.js` |
| function | `render` | `src/main/resources/public/pages/dashboard.js` |
| function | `render` | `src/main/resources/public/pages/errata.js` |
| function | `render` | `src/main/resources/public/pages/groups.js` |
| function | `render` | `src/main/resources/public/pages/host-detail.js` |
| function | `openHostForm` | `src/main/resources/public/pages/host-form.js` |
| function | `render` | `src/main/resources/public/pages/hosts.js` |
| function | `render` | `src/main/resources/public/pages/login.js` |
| function | `render` | `src/main/resources/public/pages/windows.js` |

## Next steps

- Read [INSTALL.md](./INSTALL.md) if anything in the Quickstart didn't work.
- Inspect `.env.example` for the full list of environment variables this project understands.
- See [README.md](./README.md) for the architecture diagram + feature list.
