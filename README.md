# Aurora Visual Client (Fabric 1.21.11)

A purely visual client mod: animations, sky, HUD, Spotify, floating text and themes.
It has no PvP, combat, movement or advantage features.

## Build

Push this folder to a GitHub repo. The included workflow (`.github/workflows/build.yml`) installs
Java 21 and Gradle 9.2.1, builds the mod, and uploads the jar as an artifact.

Locally: install Java 21 and Gradle 9.x, then run `gradle build` (or `gradle wrapper` once to get `./gradlew`).
The jar ends up in `build/libs/`. Put it in `.minecraft/mods` next to Fabric API.

## Use

* **Right Shift** opens the ClickGUI. You can rebind it under *Settings › Click GUI*.
* Left-click a module to toggle it and right-click it to expand its settings.
* Right-click a slider to reset it. Right-click a text field to clear it. Ctrl+V pastes into text fields.
* **Edit HUD Layout** lets you drag elements, scroll to resize them, right-click to hide them, and click the `+` chips to bring them back.
* **Profiles** (*Settings*) saves and loads complete presets to `config/aurora/profiles/`.

## Spotify setup (one time)

1. Go to https://developer.spotify.com/dashboard and create an app.
2. Add the redirect URI `http://127.0.0.1:8888/callback` and tick **Web API**.
3. Copy the app's **Client ID**. In game, go to *Settings › Spotify Account*, paste the ID and click **Connect Spotify**.
4. Log in using the browser tab that opens. The refresh token is stored in `config/aurora/spotify.json`. No client secret is used (PKCE).

Spotify only exposes "now playing" data to new apps. The visualizer is animated from play/pause state and does not react to the audio.

## Modules in this build

| Category | Module | What it does |
|---|---|---|
| Animations | Slow Swing | Swing duration multiplier or fixed ticks, optionally for other players too |
| Animations | Viewmodel | Per-hand X/Y/Z, rotation and scale, with an option to mirror one hand to the other |
| Sky | Time Changer | Fixed time, presets, animated day cycle, or your real clock |
| Sky | Weather Changer | Clear, rain or thunder with intensity and smooth transitions |
| Effects | Text In Air | Floating multi-line text with gradient, rainbow or wave colours and float, pulse or letter-wave animations |
| HUD | Watermark, FPS, Coordinates, Clock, Keystrokes, Armor, Potions, Spotify | Every element can be moved, scaled and restyled |
| HUD | Crosshair | 8 shapes, size, gap, thickness, colour and outline |
| World | Biome Colors | Custom grass, foliage and water colours, plus presets |
| Interface | Theme, Notifications | 6 theme presets, accent colours, opacity and animation speed; animated toasts |
| Settings | Click GUI, Profiles, Spotify Account | |

## Known limits / not yet built

Text In Air is drawn on the HUD layer, so it shows through walls and only appears in first person.

These parts of the spec are **not built yet**: custom skybox, sun, moon, stars and clouds; particles and enchant glint;
capes and skins; custom fonts; fog and lighting; the main menu, panorama and loading screen; custom chat, tab list
and scoreboard; eating and drinking animations; swing styles.
Most of them need deeper rendering mixins into code that changed a lot in 1.21.9–1.21.11 (new environment
attributes, the new render pipeline). They should be added one at a time with in-game testing.
