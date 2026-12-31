# ZeekCommand v0.1.3 Beta

<img width="4000" height="1716" alt="20261231_202407" src="https://github.com/user-attachments/assets/22c8ac82-b951-4eb9-996c-c11e21b1daa0" />


<img width="4000" height="1716" alt="20261231_202423" src="https://github.com/user-attachments/assets/3c0bbf6d-4455-4c25-bb93-eeca2d97dbdb" />


A sideloadable Android app for the Zeekr 7X head unit that works like Home Assistant automations: pick a **trigger** (WHEN), an optional **condition** (ONLY IF), and an **action** (THEN) from keyword tiles, and the app runs the action whenever the trigger happens.

This is **unofficial, personal-use software**. It is not affiliated with, endorsed by, or supported by Zeekr, Geely, ECARX, or any car maker. It talks to the car through the head unit's own interface (ECARX AdaptAPI), which is undocumented — everything here was found by observation and testing on one car, not from any manufacturer specification.

Everything runs locally on the head unit. Rules are stored in the app's own private storage; nothing is sent anywhere except web addresses you set up yourself (the optional webhook action).

This public build is a restricted release: it has the full rule engine below, but leaves out the diagnostic/signal-probing screen used during development (see [Findings](#findings--what-is-and-is-not-controllable)) — that tooling can read and nudge raw, undocumented car functions, which isn't something to hand out generally. Everything it found is documented here for reference.

## ⚠️ Read before using

- **This app writes to real vehicle systems** (drive mode, energy regeneration, one-pedal driving, windows, sunshade, passenger seat position, tailgate, climate, charge-port auto-unlock, walk-away lock, sentry mode, driver profile) using signals that were reverse-engineered, not documented. Some of the values in this repository's findings are explicitly marked as *inferred* or *untested* — see [Findings](#findings--what-is-and-is-not-controllable) below.
- **Test every new rule while parked**, using the rule editor's **TEST NOW** button, before relying on it.
- The app is built so that anything which changes the car only runs while the gear is in **P**, and a rule's condition fails safe (blocks the action) if a signal cannot be read — but this is a personal project, not an audited safety system. Use at your own risk.
- Tested on one car: a 2026 Zeekr 7X, right-hand drive (New Zealand), head-unit software V2.1.2. Behaviour may differ on other cars, markets, or software versions.

## What it can do

| Triggers (WHEN) | Conditions (ONLY IF) | Actions (THEN) |
| --- | --- | --- |
| Gear: P, D, R (entering or leaving P) | Only if parked | Set drive mode (Comfort, Standard, Sport, Last used) |
| Passenger sits down or leaves | Only between two times of day | Climate from saved settings (passenger, driver, rear, all) |
| Door opens or closes (each door or all) | Door open or closed (each door or all) | Tailgate opening height |
| Window opens or closes | Window open or closed | Windows: any window or all, to a chosen percentage |
| Car locks or unlocks | Car locked or unlocked | Charge-port auto-unlock on or off |
| Charging started, stopped, finished | Passenger in or out | Switch driver profile or sub-profile |
| Camping or pet mode on or off | Driver profile or sub-profile is X | Open an app (optionally a specific screen inside it) |
| Driver profile or sub-profile switched | Charge-port auto-unlock on or off | Set media volume |
| Arriving at, leaving, or parking at a saved place | At most once every N minutes (cooldown) | Show a notification |
| Head-unit start, screen on, power connected | Up to five conditions on one rule (+ ANOTHER ONLY IF) | Call a web address (webhook) |
| Time of day, network connected | Sunshade open or closed | Write a log entry |
| Sunshade opens or closes | Cabin or outside temperature above / below N °C | Sunshade: open to a percentage (0 closes) |
| Cabin or outside temperature rises above / falls below N °C | Sentry mode on or off | Energy regeneration (Standard / Strong) |
| Speed rises above / falls below N km/h (beta, see below) | Another rule is on or off | One-pedal driving on or off |
| | Speed above / below N km/h (beta) | Passenger seat to saved position 1, 2 or 3 |
| | | Walk-away lock on or off |
| | | Sentry mode on or off |
| | | "Close sun blind when closing all windows" on or off |
| | | Turn several picked rules on, off or toggle them |

Every rule can also wait a number of seconds before its action runs, and a "parked at a saved place" rule can have an **ELSE** (same action, different values) for everywhere but that place — for example, tailgate to 85% at home and 100% elsewhere.

## Findings — what is and is not controllable

This is the part the author specifically wanted shared: a record of what was found to work, what looked promising but didn't, and what was tried and ruled out, so nobody else has to redo the same investigation from scratch. All of it comes from testing on the one car above; your results on a different car or software version could differ.

### Confirmed working (shipped as rule triggers/conditions/actions)
Everything in the table above has either been used directly on the car, or — for a few newer additions — built the same way as something already confirmed and is flagged "untested" in the app itself until its first real-car test. The rule editor's **TEST NOW** button is the way to confirm any individual rule.

Added in v0.1.3 (31 Dec 2026):

- **Passenger seat preset** — `SETTING_FUNC_SEAT_SWITCH_MODULE_MEMBER` 0x2d490f00, zone 0x4 (passenger), values 1 / 2 / 3: moves the front passenger seat to one of its three saved positions. Read both ways and written from the app with the car in P. Switching driver profile also recalls that profile's own passenger preset, so a rule may be overridden by a profile change. The preset names you type in the seat menu (for example a person's name) are kept in the seat app's private storage and cannot be read by another app.
- **Speed trigger and condition (beta)** — road speed from the sensor `SENSOR_TYPE_CAR_SPEED` 0x00100100 (`getSensorLatestValue`, reads 0 when parked). A speed trigger fires once when its number is crossed, then waits for one of two things before it can fire again: a **reset limit** in km/h, or the next journey (after the car is locked, or the head unit starts again). For "rises above", the reset limit is 70 % of the set speed or lower: "above 90" fills in 63 km/h, and the field will not take more. For "falls below", it is at least 50 % over the set speed: "below 50" fills in 75 km/h, and a lower number is raised to that. A "falls below" rule never fires just because the car is standing still at start-up. **Not yet confirmed on a drive:** the sensor's unit (km/h or metres per second) is still to be checked, so treat speed rules as untested until a later release says otherwise.
- **One tile per kind of condition:** the temperature, sunshade and sentry conditions each became one choice with a sub-choice (above/below, open/closed, on/off); old rules are converted automatically.
- **New tile look ("Glow")**: frameless tiles where the rule's colour glows in a circle from behind its icon and fades out before it reaches any edge, with a bold name. A tile that is off drops back to a faint grey plate. Follows the dark/light display mode.

Added in v0.1.2, each read both ways and written from the app with the car in P (25 Dec 2026):

| Setting | Function id | Values |
| --- | --- | --- |
| Energy regeneration | `SETTING_FUNC_ENERGY_REGENERATION` 0x20020500 | 0x20020502 Standard, 0x20020503 Strong |
| One-pedal driving | `SETTING_FUNC_E_PEDAL` 0x20180100 | 1 on, 0 off |
| Sunshade position | `SETTING_FUNC_WINDOW_CLOSE_SUNCURTAIN` 0x20080100, zone 0x8 | 1 closed … 26 fully open (same for the physical and the screen button) |
| Walk-away lock | `SETTING_FUNC_AWAY_LOCK` 0x2c010200 | 1 on, 0 off |
| Sentry mode | `SETTING_FUNC_VSTD_MODE_STS` 0x20240100 | 1 on, 0 off |
| Close sun blind when closing all windows | `SETTING_FUNC_SUN_AUT_CLS_SUN_SHD_SET` 0x20322800 | 1 on, 2 off |
| Cabin / outside temperature | sensors 0x00100C00 / 0x00100B00 (`getSensorLatestValue`) | degrees C |

The older sunshade "requests" (`SUN_SHADE_OPEN/CLOSE/PAUSE_REQ`, 0x20322200/300/400) answer "true" but do not move the shade; writing the position does.

**Lesson from the bulk write test:** writing each setting's *own current value* back is **not** harmless. On this car it changed energy regeneration, one-pedal driving and the sound profile, because a few drive-module settings (launch mode, Z-turn, track mode) slipped past its skip list, and it only re-read the setting it wrote, so knock-on changes went unseen. If you investigate your own car, change one setting at a time and watch everything else as well.

### How new car signals get found
During development, a private diagnostic build added a hidden screen with:
- **SCAN** — reads every function/sensor id this head unit lets a third-party app read.
- **SNAPSHOT / COMPARE** — take a snapshot, change one thing in the car, compare: whatever values changed are the signals for that thing. It missed settings that only answer per zone (sunshade, regeneration), so it was later replaced by:
- **WATCH EVERYTHING** — reads every function in every zone (plus Android's settings tables and volume streams) every few seconds and logs whatever changes while you change one thing at a time in the car's own menus.
- **SETTING TEST** — writes one chosen value to one function with the car in P, reads it back and reports. Every v0.1.2 action above passed this before it was built.
- **WRITE TEST** — wrote each readable setting's own current value back, to find out which settings accept a write at all. Used once, then removed (see the lesson above); the candidate list below is what it found.
- **WATCH** buttons — log changes live for a few minutes, for things that only change occasionally (doors, locks, charging, seats).
- **AUDIO STREAMS** and **CAR AUDIO CHECK** — see the audio investigation below for why these existed.

That screen isn't part of this public build — it's how every signal and candidate below was actually found, not a feature meant for general use. If you're investigating a new signal on your own car, the same method applies: a read-everything scan, then snapshot/compare around whatever you change yourself.

### Confirmed *not* controllable from this app
- **Per-stream system volume (voice assistant, navigation, system) from the car's own "Sound Pro" panel.** Investigated three ways, all ruled out on the real car:
  1. The car's own function-id interface: snapshotting before/after moving these sliders showed no function value changing at all.
  2. Plain Android `AudioManager` stream volumes: a sweep of every stream index (0–24) found 12 real streams with genuine state, but changing any of them — including `STREAM_MUSIC`, the same stream this app's own "set media volume" action already uses successfully — moved nothing on the car's panel.
  3. Android Automotive's `CarAudioManager`: a `Car` object genuinely *can* be obtained from this app (`Car.createCar(Context)` succeeds, where an older two-argument overload had failed and looked like a dead end). But `getCarManager("car_audio")` returns nothing, even after requesting `android.car.permission.CAR_CONTROL_AUDIO_VOLUME` in the manifest. On stock Android Automotive that permission is `signature|privileged` — grantable only to an app pre-installed as a privileged system app and allow-listed by the OEM, never to a sideloaded app, no matter what the manifest asks for. This is a confirmed OS-level wall, not a missing permission line.
  4. A later per-zone watch found where the sliders are stored: Android settings `android.car.VOLUME_GROUP/0/5` (voice assistant) and `.../0/2` (navigation), 0–38/39. Those are the car's saved copies, private system settings a sideloaded app cannot write, and not live controls.
  - A fallback (a rule action that just *opens* the native volume screen via `LAUNCH_APP`'s `screen` parameter, so the driver moves the slider by hand) was considered and deliberately not built: it doesn't give hands-free control, which was the whole point.
- **The charge-port plug lock itself.** No signal was found for "release the plug now." The *setting* "Auto-unlock charging port when charging ends" can be switched by a rule (`CHARGE_UNLOCK` action) — that is a toggle for the car's own future behaviour, not a direct, on-demand unlock.
- **`BCM_FUNC_POWER_ONOFF` (21100100).** The write test found this one accepts a write — and it must never be offered as an action. (Noted here so nobody tries it: this is exactly the kind of function id that looks like any other accepted setting in a bulk scan, but isn't one.)
- Safety and driving-dynamics functions (emergency braking, lane keeping, blind spot, cross-traffic, traffic-sign recognition, driver monitoring, suspension, tank turn, launch/track mode, seat movement, one-key-bed, Z-turn) and direct exterior lamp control were deliberately left out of the write test and are not exposed by this app at all.

### Candidates found but not yet built into a rule action
The bulk write test found 377 settings that accept a write (meaning the car didn't refuse the call — not proof the setting actually does anything useful when changed to a *different* value). The most promising, grouped by theme, roughly in order of how useful they'd likely be as rule actions:

1. **Charge limit / current** — `CHARGE_FUNC_CHARGING_SOC` and its min/max/step, charging current and its min/max, max-current adjustment, battery-temperature maintenance.
2. **Locking behaviour** — away-lock, approach-unlock, park-gear-unlock, speed-locking, two-step unlocking, audible locking feedback, private lock, super-lock, lock/unlock feedback settings.
3. **Ambient light** — all-zones on/off, per-zone colour and intensity, theme colour, welcome/goodbye and music light shows, breathing mode.
4. **Battery and cabin preparation** — battery pre-heating (switch and button), HVAC pre-climatisation, overheat protection (two related settings), front/rear defrost, auto-defrost.
5. **Lighting** — bending light, home-safe (follow-me-home), daytime running, approach light, cornering light, adaptive front light, welcome/goodbye light and mode, carpet light.
6. **Screens** — day/night brightness, backlight, auto-brightness, day-mode sync, screensaver, screen-clean mode.
7. **Audio (beyond what's ruled out above)** — headrest audio, navigation/reverse ducking the media volume, theatre mode (and its passenger variant), sound effect, lock/unlock sounds.
8. **Rear screens and child safety** — lock rear-seat display, rear screen on/off and disable, leftover (forgotten occupant) detection. Pairs naturally with the existing rear-seat passenger condition.
9. **Cabin air** — ioniser, air-quality display, auto ion, CO₂ display, fragrance level, "clean smell" mode, eco mode, A/C max/auto, smoking-mode ventilation.
10. **Cameras** — parking-assist activation, top-view, auto-activation on front approach, streaming mirror, dash-cam record time.
11. **Modes** — camping mode, wait mode, power-saving mode, car-locator setting.

A handful of HVAC and seat settings (power, A/C, temperature, fan speed, seat heating/ventilation/massage, blowing mode, drive-mode select, unit settings) were not tried because their value depends on which zone (driver/passenger/rear) is being addressed — those need a zoned write test, one zone at a time, rather than the flat sweep already done.

**Every candidate above needs a real change-and-restore test on the car before it becomes a trusted action** — "accepted the write" only means the car didn't refuse the call, not that it visibly did anything. One live reading (`CHARGE_FUNC_CHARGING_WORK_VOLTAGE`) changed by itself mid-test; that's a measurement, not a setting, and is not a candidate.

## How the screen works

- The main screen shows only rule tiles, 20 to a page (swipe down for the next page, up to go back). Tap a tile to switch its rule on or off. A tile that is on glows in its colour; a tile that is off greys out.
- **Hold a tile, then drag** it to any cell of the page (gaps are allowed; dropping on another tile swaps the two). Letting go without moving opens its editor (while parked); a climate tile instead offers a choice between saving the car's current settings or editing the rule.
- Each rule can have its own **tile colour** (picked in the rule editor); Settings → **TILE COLOURS** switches that on or off for all tiles.
- Swipe in from the left edge (or tap the small tab) to open the side menu: **NEW**, **EDIT**, **RULES**, **LOG**, **SETTINGS**, the display mode (AUTO / LIGHT / DARK), and the service switch.
- **EDIT** freezes the screen: tap any tile to change it. **NEW** goes straight to an empty rule.
- In the editor, WHEN asks for a subject then its condition, ONLY IF is a tile grid, and THEN asks for a category then the specific task.
- The app is landscape only and follows the system's dark/light setting unless you choose otherwise.
- The gear, door, lock, window, charging, and driver-profile triggers all need the car interface, so they're greyed out on a device without one (for example, a phone, when testing the UI outside the car).

## Editing only in P

**NEW**, **EDIT**, saving or deleting a rule, and the settings screen only work while the gear is in **P**. If the car leaves P mid-edit, the screen is covered until you shift back. Turning tiles on and off, and the rules themselves, keep working in any gear. If the car has the interface but the gear cannot be read, editing stays locked — fail-safe rather than fail-open.

## Floating button

A round button stays on top of the head unit's screen, showing the app's logo. Tap it to open the app, drag it anywhere; switch it off or make it see-through in Settings. It needs the Android permission **Display over other apps**.

With **Start with the head unit** on, the service restarts after a boot or an update, and Android also periodically checks that it's still running. Open the app once after installing — Android won't start an app after a restart until it's been opened at least once.

## Using a webhook with Home Assistant

1. In Home Assistant, create an automation with a webhook trigger:

   ```yaml
   automation:
     - alias: Car Rules - start of drive
       triggers:
         - trigger: webhook
           webhook_id: car_rules_start
           allowed_methods: [POST]
           local_only: false
       actions:
         - action: persistent_notification.create
           data:
             message: "Car Rules called in"
   ```

   Replace the action with whatever you want to happen.
2. In the app, add a rule with the action *Call a web address* and the address `https://<your-home-assistant-address>/api/webhook/car_rules_start`.

The head unit has to be able to reach Home Assistant — a home-network-only address won't work over mobile data, so use something reachable from outside (Home Assistant Cloud, a VPN, or a reverse proxy). Treat the webhook ID like a password: anyone who knows it can trigger the automation. The log records only the host name, never the full address.

## Building the APK

This repository has no committed signing key (see below), so CI only builds an unsigned **debug** APK.

1. Open the repository's **Actions** tab, choose **Build APK**, and **Run workflow**.
2. When it finishes, open the run and download the `ZeekCommand-v0.1.3-beta-apk` artifact — it contains `app-debug.apk`.
3. Sideload it the same way as any other APK (App Lab, `adb install`, or similar, depending on how your head unit accepts third-party apps).

Because there's no stable signing key here, **each new build from this repository will have a different debug signature**, so installing a newer build means uninstalling the previous one first — which erases your saved rules. If you want stable, reinstall-over-the-top updates for your own use, generate your own signing key, keep it out of version control (or in a *private* repository with GitHub Actions secrets), and point `signingConfigs` in `app/build.gradle` at it.

You can also build locally with Android Studio or a local Gradle install (`gradle testDebugUnitTest assembleDebug` from the project root).

## Project layout

- `app/src/main/java/app/carrules/core/` — plain Java, no Android dependencies: the rule model, engine, and validation. Covered by unit tests (`app/src/test/`).
- `app/src/main/java/app/carrules/` — the Android side: the automation service, car connection (`CarConnector`, `CarLink`), boot receiver, storage, screens, and the action runner.
- `.github/workflows/build.yml` — builds and tests on GitHub Actions (debug build only, see above).

To add a trigger, condition, or action: add a value to the matching enum under `core/`, then handle it in `AutomationService` (triggers), `RuleEngine` (conditions), or `AndroidActionRunner` (actions). New icons go in `Icons.java`; their trigger/condition/action-to-icon mapping and all tile wording live in `Words.java`.

## Safety notes

- Do not set up rules that could distract the driver or change safety-relevant systems while driving. Use the "only if parked" condition for anything that shouldn't run on the move; a rule depending on it is skipped whenever the gear cannot be read.
- Test every rule while parked, using **TEST NOW**, before trusting it.
- Use at your own risk — this is personal, unaudited, reverse-engineered software, not a product.

## Credits and licence

Built by [**nagy592**](https://github.com/nagy592), who owns and tested the car this was built against — every signal, trigger, and action in this repository was found and verified on their own 2026 Zeekr 7X. Development was done collaboratively with [Claude](https://www.anthropic.com/claude) (Anthropic) as a coding assistant: Claude wrote and iterated the code and the diagnostic tooling under the author's direction, and the author ran every real-car test.

Licensed under the [MIT License](LICENSE) — see that file for the full text. In short: do what you like with this code, including in your own projects, commercial or not, as long as you keep the copyright notice. It comes with no warranty, which matters more than usual here given it talks to a real car.
