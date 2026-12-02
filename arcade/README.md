# Pocket Arcade

Eight tiny, original one-touch games in one small app. The APK is about 9 MB:
there are no image or sound files, because everything is drawn in code and the
sounds are synthesised on the phone.

| Game | How it plays |
|---|---|
| **Orbit Hop** | Your comet circles a planet. Tap to let go, fly off along the tangent, and catch the next orbit. A catch close to the orbit line counts as perfect; three perfect catches in a row earn a bonus point. Later planets drift sideways. |
| **Flip Dash** | Run a neon corridor. Tap to flip gravity and fall to the ceiling or back to the floor. Dodge the spikes and grab orbs for +25. The speed keeps rising. |
| **Ring Sort** | A calm puzzle: move coloured rings between pegs until each peg holds one colour. Levels are endless, from 3 colours up to 10. Undo and restart are free. |
| **Pulse** | Rings grow toward a circle. Tap the moment one meets it: a perfect tap builds your combo, red rings must be left alone, and three misses end the run. |
| **Glow Glide** | Hold to rise, let go to fall. Fly through a winding cave that slowly closes in, and grab sparks for a bonus. |
| **Lane Catch** | Three lanes and things falling toward you. Tap left or right to switch lanes, catch gems and stars, and dodge bombs. Catching in a row multiplies the score. |
| **Laser Mirrors** | A puzzle: tap mirrors to turn them and bend the laser onto the target. Levels are endless and grow from a 5×7 grid to 8×11, with decoy mirrors and walls. Undo is free and hints come from a video. |
| **Echo** | Nine glowing pads light up in a sequence. Repeat it. Each round adds one step and plays a little faster. |

## The UI

* **Home screen:** eight cards, each showing a live game played by a built-in bot,
  with your best score or puzzle level.
* **Look:** each game has its own neon palette, glow and particles.
* **Feel:** sounds and vibration for every catch, flip, perfect tap and crash. Both
  can be turned off in Settings.
* **Panels:** glassy pause, game-over and solved panels, with a new-best
  celebration and a Share button.

## Fair by design

The core logic is pure Kotlin with tests that play each game with a simple bot:

* **Orbit Hop:** a player who times their release always reaches the next planet.
* **Flip Dash:** the gaps between spikes always leave time to flip, and a careful
  player survives a full minute.
* **Ring Sort:** every level is checked with a solver before you see it, so it can
  always be solved. Following the hints from any level reaches the solution.
* **Pulse:** perfect timing never loses a life.
* **Glow Glide:** the cave never closes below a passable gap and never turns too
  sharply, and a steady pilot flies 90 seconds.
* **Lane Catch:** a bomb never blocks every lane, rows never come too close to dodge,
  and a sharp player survives two minutes.
* **Laser Mirrors:** levels are built from a hidden solution path, so every one can
  be solved; none starts solved, and following the hints solves it.
* **Echo:** a perfect memory keeps going, and one wrong pad ends the run.

## Ads and "Remove ads"

The rules live in `app/src/main/java/com/hamxanadeem/arcade/ads/Ads.kt`.

* **Consent first.** Google's consent form (UMP) is shown where the law requires
  it, before any ad is requested. Settings has an "Ad privacy choices" button
  where required.
* **Videos are always your choice:** "Keep going" once per run after a crash, or a
  hint in Ring Sort and Laser Mirrors.
* **Interstitials** appear only between runs, never while you play. They are never
  shown in your first 3 runs, at most once per 3 runs and per 2.5 minutes, and
  never right after you chose to watch a video.
* **Banners** appear on the home screen only.
* **Remove ads** is a one-time Google Play purchase (`remove_ads`). Play restores
  it after a reinstall.

Debug builds always use Google's test ad units. For release:

1. In AdMob, create the app and three ad units (banner, interstitial, rewarded),
   plus the GDPR and US-states messages under **Privacy & messaging**.
2. Add these repository secrets:
   * `ARCADE_ADMOB_APP_ID`
   * `ARCADE_ADMOB_BANNER_ID`
   * `ARCADE_ADMOB_INTERSTITIAL_ID`
   * `ARCADE_ADMOB_REWARDED_ID`
3. Publish `app-ads.txt` on your developer website.
4. In Play Console:
   * create the in-app product `remove_ads`;
   * answer **Contains ads: Yes**;
   * fill in the Data safety form for the ads SDK.

## Build and test

```bash
./gradlew -p arcade coreTest
./gradlew -p arcade :app:lintDebug :app:assembleDebug
```

CI (`.github/workflows/arcade-ci.yml`) runs everything and uploads a debug APK.

To release, push a tag such as `arcade-v1.0.0`. This needs these secrets:

* `ARCADE_KEYSTORE_BASE64`
* `ARCADE_KEYSTORE_PASSWORD`
* `ARCADE_KEY_ALIAS`
* `ARCADE_KEY_PASSWORD`
* the four `ARCADE_ADMOB_*` IDs
* `PLAY_SERVICE_ACCOUNT_JSON`
