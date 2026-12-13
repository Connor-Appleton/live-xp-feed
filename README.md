# Live XP Feed

[![Buy Me a Coffee](https://img.shields.io/badge/Buy%20me%20a%20coffee-support-FFDD00?logo=buymeacoffee&logoColor=black)](https://buymeacoffee.com/connorappleton)

A RuneLite plugin that sends your skill XP to an HTTP endpoint you choose,
within a few seconds of each XP drop.

The OSRS hiscores only update when you log out or hop worlds. Live XP Feed
sends your XP straight from the client while you play, so anything you
connect to it (a desk display, a stream overlay, a Discord bot, a home
dashboard) stays current without logging out.

It was built to drive a Divoom Pixoo-64 desk display, but it works with any
receiver that accepts a JSON POST.

## Setup

1. In RuneLite, open the **Plugin Hub**, search for **Live XP Feed**, and
   install it.
2. Open the plugin's settings (Configuration, the wrench icon, then
   **Live XP Feed**).
3. Set **Endpoint URL** to your receiver's address, for example
   `http://192.168.1.50:8080/xp`.
4. Turn on **Send XP updates**. RuneLite shows a warning, because the plugin
   sends data to a server that RuneLite doesn't control. Here that server is
   whatever you put in **Endpoint URL**.

Nothing is sent until steps 3 and 4 are done.

## Settings

| Setting | Default | Description |
|---|---|---|
| Send XP updates | Off | Turns sending on and off. |
| Endpoint URL | (empty) | Where updates are sent (HTTP POST). |
| Token | (empty) | Optional shared secret, sent as `Authorization: Bearer <token>`. |
| Include net worth | Off | Also send the Grand Exchange value of your bank, inventory and equipment (see below). |
| Include time played | Off | Also send your account's total time played, in minutes (see below). |
| Minimum interval | 2 seconds | The most often an update is sent (1–60 s). XP drops in between are combined into one update. |

## What gets sent, and when

Each update is a JSON `POST` to your endpoint:

```json
{
  "rsn": "Zezima",
  "online": true,
  "world": 330,
  "skills": {
    "Attack": 1210421,
    "Defence": 737627,
    "...": 0,
    "Sailing": 101333
  }
}
```

- `skills` always contains every skill, with total XP for each. Overall is not
  included; add the skills up if you need it.
- An update is sent after your XP changes, at most once per
  **Minimum interval**.
- While you're logged in, an update is also sent every 30 seconds even if your
  XP hasn't changed, so the receiver can tell you're still online.
- When you log out, the plugin sends `{"online": false}`. World hops don't
  count as logging out.
- Every update is a complete snapshot, so a missed request costs nothing: the
  next one has everything.

### Net worth

With **Include net worth** on, each update also has a `wealth` object, with
values in coins:

```json
"wealth": {
  "bank": 412000000,
  "inventory": 3100000,
  "equipment": 88000000,
  "total": 503100000,
  "bankCheckedAt": 1765500000000
}
```

- Values use RuneLite's Grand Exchange prices, the same ones the Bank plugin
  shows. Coins and platinum tokens count at face value. Items that can't be
  traded count as 0.
- `inventory` and `equipment` are live. Changes to them trigger an update.
- The game only sends your bank's contents while it's open, so `bank` is the
  value from your last bank visit, remembered between sessions for each
  account. `bankCheckedAt` is when that was, in milliseconds since the Unix
  epoch. Both are left out of the update until you've opened your bank once
  with the setting on.
- `total` is bank + inventory + equipment. It doesn't include GE offers,
  the seed vault, looting bag, rune pouch contents or your POH.

### Time played

With **Include time played** on, each update also has:

```json
"timePlayedMinutes": 245310,
"timePlayedSeconds": 14718630
```

- It's the same total as "Time played" in the in-game Character Summary tab.
  `timePlayedMinutes` is whole minutes. `timePlayedSeconds` includes the
  current partial minute, which is better for a running timer.
- **To start, open the Character Summary tab once on each account.** The game
  only provides the value when that tab loads. After that, the plugin keeps
  counting on its own, across logouts, client restarts and reboots, for each
  account separately.
- The plugin counts game ticks while you're logged in (100 ticks = 1 minute),
  so time spent logged out is never counted.
- Whenever the game provides its value again, the plugin re-syncs, but never
  moves the total backwards over the rounding to whole minutes: the timer only
  goes forward.
- Both fields are left out of the update until the plugin has a value for
  that account.

## Privacy

The plugin sends only the fields shown above: your display name, world number
and skill XP, plus net worth and time played if you turn those on. They go only to
the endpoint you configure, and nowhere else, including the plugin's author.
As with any web request, the receiver can see your IP address.

## Writing a receiver

Any server that accepts a JSON POST works. A minimal Python receiver, using only
the standard library, is in [`examples/receiver.py`](examples/receiver.py):

```
python receiver.py --port 8080
```

Then set **Endpoint URL** to `http://<that computer's IP>:8080/` and watch
updates print as you play.

Tips:

- XP never goes down, so keep the highest value you've seen for each skill.
  That makes missed or out-of-order requests harmless, and lets you combine
  live data with the official hiscores while the player is offline.
- Treat the player as offline after `{"online": false}`, or when no update
  has arrived for a couple of minutes.
- If your receiver can be reached from outside your home network, set a
  **Token** and check the `Authorization` header.

## Building from source

Requires JDK 11 or newer.

```
./gradlew run        # macOS/Linux
.\gradlew.bat run    # Windows
```

That starts RuneLite in developer mode with the plugin loaded. To log in with
a Jagex account, use the **Jagex account** panel in the sidebar (see
[Using Jagex Accounts](https://github.com/runelite/runelite/wiki/Using-Jagex-Accounts)).

## Support

Live XP Feed is free and open source. If it made your setup better, you can
[buy me a coffee](https://buymeacoffee.com/connorappleton). It helps keep the
plugin up to date with game updates.

Bug reports and feature requests are welcome in
[Issues](https://github.com/Connor-Appleton/live-xp-feed/issues).

## License

BSD 2-Clause. See [LICENSE](LICENSE).

Live XP Feed is a community plugin. It is not affiliated with or endorsed by
RuneLite or Jagex.
