# Live XP Feed

A RuneLite plugin that POSTs your skill XP to an HTTP endpoint you choose, a few
seconds after each XP drop. Built to drive a Pixoo-64 desk display, but any
receiver works.

## What it sends

`POST <endpoint>` with `Content-Type: application/json`:

```json
{"rsn": "57Milll", "online": true, "world": 330,
 "skills": {"Attack": 5349314, "Defence": 2971991, "...": 0, "Sailing": 1482991}}
```

- Sent at most once per *Minimum interval* (default 2 s) while XP is changing,
  plus a heartbeat every 60 s while logged in.
- Every message is a full snapshot, so a dropped request costs nothing.
- On logout: `{"online": false}`. World hops don't count as logouts.
- If a *Token* is set: `Authorization: Bearer <token>`.

## Settings

| Setting | Default | |
|---|---|---|
| Send XP updates | off | Opt-in, as the Plugin Hub requires |
| Endpoint URL | empty | e.g. `http://192.168.69.20:8080/api/osrs/live` |
| Token | empty | Optional shared secret |
| Minimum interval | 2 s | 1-60 |

## Running it before it's on the Plugin Hub

1. Install a JDK 11+ (Windows: `winget install EclipseAdoptium.Temurin.21.JDK`;
   macOS: `brew install --cask temurin@21`).
2. In this folder run `.\gradlew.bat run` (Windows) or `./gradlew run`
   (macOS/Linux). That builds the plugin and starts a developer RuneLite with
   it loaded.
3. Jagex account: follow
   <https://github.com/runelite/runelite/wiki/Using-Jagex-Accounts> once so the
   dev client can log in.
4. In RuneLite: Configuration, then **Live XP Feed**. Paste the endpoint URL and turn on
   *Send XP updates*.

## Receiver contract (pixoo-dash)

`/api/osrs/live` on pixoo-dash accepts pushes from LAN addresses (or anyone
with `osrs.live_token` set in its config), ignores names other than `osrs.rsn`,
and merges live XP with the hiscores by taking the higher value per skill.
