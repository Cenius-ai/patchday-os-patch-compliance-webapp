# Patchday API

Base URL: `/api`. Every response is JSON. Authentication is a `patchday_session` cookie (HS256 JWT,
`HttpOnly`, `SameSite=Lax`); every endpoint except `POST /api/auth/login` and `GET /api/health`
requires it and answers `401` without a valid session.

## Error envelope

```json
{
  "message": "Fix the highlighted fields and try again.",
  "errors": { "hostname": "A host with that hostname already exists." }
}
```

| Status | When |
|--------|------|
| `400` | Validation failed — `errors` is keyed by request field |
| `401` | No/invalid/revoked session, or bad credentials (single message: `Invalid email or password.`) |
| `404` | The record does not exist |
| `409` | Conflict: duplicate hostname, duplicate advisory id, duplicate assignment, host group still in use |
| `429` | More than 10 sign-in attempts per IP in five minutes |

## Authentication

### `POST /api/auth/login`
```json
{ "email": "cenius@cenius.ai", "password": "cenius" }
```
`200` → `{ "id": 1, "email": "...", "displayName": "Cenius Admin", "role": "ADMIN" }` and a
`Set-Cookie: patchday_session=…; HttpOnly; SameSite=Lax; Path=/; Max-Age=43200`.

### `POST /api/auth/logout`
Revokes the presented token server-side and expires the cookie. `204`.

### `GET /api/auth/me`
The signed-in operator. `200` or `401`.

## Dashboard

### `GET /api/dashboard/summary`
```json
{
  "fleetPercent": 74,
  "totalAssignments": 72,
  "appliedAssignments": 53,
  "pendingAssignments": 19,
  "hostCount": 18,
  "errataCount": 14,
  "groupCount": 4,
  "pendingBySeverity": [{ "severity": "CRITICAL", "count": 3 }],
  "leastCompliantGroups": [{ "groupId": 3, "name": "Application – Staging", "compliancePercent": 56 }],
  "upcomingWindows": [{ "id": 1, "name": "Web tier – monthly security rollup", "state": "UPCOMING" }],
  "worstHosts": [{ "hostId": 1, "hostname": "web01.prod.example.com", "pendingCritical": 2 }]
}
```
Arrays are always present (empty, never `null`). `leastCompliantGroups` is ordered ascending.

## Hosts

| Method | Path | Notes |
|--------|------|-------|
| `GET` | `/api/hosts?q=&groupId=` | `q` matches hostname and OS version (case-insensitive); `groupId` narrows to one group |
| `POST` | `/api/hosts` | `201`; body `{hostname, osFamily, osVersion, environment, hostGroupId}` |
| `GET` | `/api/hosts/{id}` | `200` or `404` |
| `PUT` | `/api/hosts/{id}` | Same body as create |
| `DELETE` | `/api/hosts/{id}` | `204`; deletes its patch assignments first |
| `GET` | `/api/hosts/{id}/patches` | Assignments newest first, with erratum fields |
| `POST` | `/api/hosts/{id}/patches` | `{errataId}` → `201` PENDING assignment, `409` if already assigned |

Host object:
```json
{ "id": 1, "hostname": "web01.prod.example.com", "osFamily": "RHEL", "osVersion": "9.4",
  "environment": "PRODUCTION", "hostGroupId": 1, "hostGroupName": "Web Tier – Production",
  "pendingCount": 2, "appliedCount": 2, "updatedAt": "2026-11-28T13:11:04Z" }
```

`osFamily` ∈ `RHEL | UBUNTU | SLES | DEBIAN`; `environment` ∈ `PRODUCTION | STAGING | LAB`.

## Patch assignments

| Method | Path | Notes |
|--------|------|-------|
| `PATCH` | `/api/patch-assignments/{id}` | `{status: "APPLIED"}` stamps `appliedAt`; `{status: "PENDING"}` clears it |
| `DELETE` | `/api/patch-assignments/{id}` | `204` |

Assignment object:
```json
{ "id": 97, "hostId": 1, "hostname": "...", "errataId": 1, "advisoryId": "RHSA-2025:1487",
  "title": "...", "synopsis": "...", "severity": "CRITICAL", "patchType": "SECURITY",
  "status": "PENDING", "assignedAt": "...", "appliedAt": null }
```

## Errata

| Method | Path | Notes |
|--------|------|-------|
| `GET` | `/api/errata?severity=` | `CRITICAL | IMPORTANT | MODERATE | LOW`; sorted severity then newest |
| `POST` | `/api/errata` | `201`; `409` on a duplicate `advisoryId` |
| `GET` | `/api/errata/{id}` | Includes `hosts: [{hostId, hostname, hostGroupName, status, appliedAt}]` |
| `PUT` | `/api/errata/{id}` | Same body as create |
| `DELETE` | `/api/errata/{id}` | `204`; removes its assignments |

Body: `{advisoryId, title, synopsis, severity, patchType, issuedAt}` where `issuedAt` is
`YYYY-MM-DD` and `patchType` ∈ `SECURITY | BUGFIX | ENHANCEMENT`.

## Host groups and compliance

| Method | Path | Notes |
|--------|------|-------|
| `GET` | `/api/host-groups` | Groups with `hostCount` |
| `POST` | `/api/host-groups` | `{name, description}`; duplicate names are `400` with `errors.name` |
| `PUT` | `/api/host-groups/{id}` | Renames and re-slugs |
| `DELETE` | `/api/host-groups/{id}` | `409` while hosts or maintenance windows reference it |
| `GET` | `/api/compliance/groups` | Fleet percentage plus one row per group |

```json
{ "fleetPercent": 74, "totalAssignments": 72, "appliedAssignments": 53,
  "groups": [{ "groupId": 3, "name": "Application – Staging", "slug": "app-staging",
               "hostCount": 4, "totalAssignments": 16, "appliedAssignments": 9,
               "compliancePercent": 56 }] }
```

`compliancePercent = round(100 × appliedAssignments / totalAssignments)`, and a group with no
assignments reports `0`.

## Maintenance windows

| Method | Path | Notes |
|--------|------|-------|
| `GET` | `/api/maintenance-windows` | Start order, each with a derived `state` |
| `GET` | `/api/maintenance-windows/overlaps?hostGroupId=&startsAt=&endsAt=&excludeId=` | Windows of that group overlapping the proposed interval |
| `POST` | `/api/maintenance-windows` | `{name, hostGroupId, startsAt, endsAt, notes}`; `400` when `endsAt <= startsAt` |
| `PUT` | `/api/maintenance-windows/{id}` | Same body |
| `DELETE` | `/api/maintenance-windows/{id}` | `204`; hosts and errata are untouched |

`startsAt`/`endsAt` are local date-times (`YYYY-MM-DDTHH:MM`). `state` is `UPCOMING` before the
start, `ACTIVE` between start and end, `COMPLETED` after the end.

## Health

`GET /health` → `{ "status": "UP", "service": "patchday" }` (no session required).
