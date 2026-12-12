# Live XP Feed

A RuneLite plugin that POSTs your skill XP to an HTTP endpoint you choose, a few
seconds after each XP drop. Built to drive a Pixoo-64 desk display, but any
receiver works.

## What it sends

`POST <endpoint>` with `Content-Type: application/json`:

```json
{"rsn": "Zezima", "online": true, "world": 330,
 "skills": {"Attack": 1210421, "Defence": 737627, "...": 0, "Sailing": 101333}}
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
| Endpoint URL | empty | e.g. `http://192.168.1.50:8080/xp` |
| Token | empty | Optional shared secret |
| Minimum interval | 2 s | 1-60 |

## Running it before it's on the Plugin Hub

1. Install a JDK 11+ (Windows: `winget install EclipseAdoptium.Temurin.21.JDK`;
   macOS: `brew install --cask temurin@21`).
2. In this folder run `.\gradlew.bat run` (Windows) or `./gradlew run`
   (macOS/Linux). That builds the plugin and starts a developer RuneLite with
   it loaded.
3. Log in with the **Jagex account** panel in the sidebar: *Add Jagex Account*,
   pick your character, then *Play Now* (only the first time needs the sign-in).
4. Configuration (wrench icon), then **Live XP Feed**. Paste the endpoint URL and turn on
   *Send XP updates*.

## Writing a receiver

Anything that accepts a JSON POST works. Tips:

- XP only goes up, so merge updates by taking the higher value per skill. That
  makes dropped or out-of-order requests harmless, and lets you combine live
  data with the official hiscores when the player is offline.
- Treat the player as offline after `{"online": false}`, or if no update
  arrives for a couple of minutes (the plugin sends a heartbeat every 60 s).
- If your receiver is reachable beyond your own network, set a token and check
  the `Authorization` header.
