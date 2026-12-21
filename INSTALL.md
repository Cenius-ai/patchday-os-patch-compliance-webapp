# Installing and running Patchday

Patchday is a single Micronaut process with an embedded H2 database. There is no external database,
queue, cache or identity provider to install, and no outbound network access at runtime.

## Prerequisites

| Requirement | Version | Notes |
|-------------|---------|-------|
| JDK | 21 (17 works) | `java -version` must succeed. |
| Gradle | 8.x | `gradle -v`. The repo's `gradlew` forwards to it — see the note below. |
| Disk | ~250 MB | The vendored `libs/` jars, build output and the H2 file. |

Every dependency (compile, runtime, annotation processors and tests) is vendored under `libs/`, so the
build resolves nothing remotely: no Maven Central, no plugin portal, no wrapper download. It builds on a
completely air-gapped machine with only the JDK and Gradle present.

`gradlew` is a thin shim that forwards to the Gradle on your PATH (it never downloads a distribution);
`gradle build`, `sh gradlew build` and `sh install.sh` therefore behave identically.

## Step 1 — Install (build) the application

```bash
sh install.sh
```

This copies `.env.example` to `.env` when no `.env` exists, creates `./data`, and builds the runnable
jar with the Gradle wrapper (`sh ./gradlew build -x test`). It never starts a server and never
touches system packages. To do the same thing by hand:

```bash
sh ./gradlew build -x test      # produces build/libs/patchday-1.0.0-all.jar
```

## Step 2 — Seed the demo workspace

**Automatic.** The seeder runs on the normal boot path (`SeedDataLoader`, on Micronaut's startup
event) and is idempotent: it inserts the demo workspace only for rows that do not exist yet, so
restarting never duplicates data or overwrites your edits. It creates:

- 2 operators — `cenius@cenius.ai` / `cenius` and `dana.okafor@patchday.dev` / `patchday`
- 4 host groups, 18 hosts (`RHEL`, `Ubuntu`, `SLES`, `Debian`)
- 14 errata spanning Critical, Important, Moderate and Low
- 72 patch assignments in mixed PENDING/APPLIED states
- 4 maintenance windows (one completed, one active, two upcoming)

To reseed from scratch, stop the app and delete the database:

```bash
rm -rf data/
```

If you want to run without demo data, start with `--patchday.seed-demo-data=false` after the first
boot (it only affects the startup seeder).

## Step 3 — Run

```bash
sh start.sh
```

The server binds `0.0.0.0` on `$PORT` (default `8080`) and logs the bound address:

```
Startup completed in 3.4s. Server Running: http://0.0.0.0:8080
```

Open <http://localhost:8080> and sign in with `cenius@cenius.ai` / `cenius`.

Alternatives:

```bash
./gradlew run                                  # dev loop
java -jar build/libs/patchday-1.0.0-all.jar    # the built artifact directly
PORT=9000 sh start.sh                          # a different port
```

## Step 4 — Verify

```bash
curl -s http://localhost:8080/health           # {"status":"UP","service":"patchday"}
curl -s -o /dev/null -w '%{http_code}\n' http://localhost:8080/      # 200
sh scripts/smoke.sh                            # full login → assign → apply → compliance flow
```

## Step 5 — Test

```bash
./gradlew test
```

Tests run against an in-memory H2 database and need no running server.

## Configuration

Every setting has a working development default; `.env` is optional (it is sourced by `start.sh`).

| Variable | Default | Meaning |
|----------|---------|---------|
| `PORT` | `8080` | HTTP port, bound on `0.0.0.0` |
| `PATCHDAY_JWT_SECRET` | generated | Session signing key. When unset, a random key is generated once and stored in `data/.session-secret`. Set it (≥16 characters) when running several instances. |
| `PATCHDAY_COOKIE_SECURE` | `false` | Set `true` when Patchday is served over HTTPS. |

Files:

- `./data/patchday.mv.db` — the H2 database (git-ignored, recreated and reseeded if deleted)
- `./data/.session-secret` — the generated signing key (git-ignored)

## Troubleshooting

| Symptom | Fix |
|---------|-----|
| `java: command not found` | Install JDK 21 and re-run `sh install.sh`. |
| `Port 8080 already in use` | Start with `PORT=8081 sh start.sh`, or stop the other process. |
| The sign-in screen says the API is unreachable | The jar is running but the API filter blocks nothing — check the terminal log; the process must stay in the foreground. |
| You forgot the demo password | It is printed on the sign-in card: `cenius@cenius.ai` / `cenius`. |
| Nothing but an empty console | Delete `data/` and restart; the seeder refills the workspace. |
