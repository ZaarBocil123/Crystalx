# Nastaropti (Fabric)

One project folder per Minecraft version:

| Folder        | Minecraft | Java | Notes |
|---------------|-----------|------|-------|
| `mc-1.21.4`   | 1.21.4    | 21   | original version (Yarn mappings) |
| `mc-1.21.11`  | 1.21.11   | 21   | Mojang mappings, Loom 1.14 |
| `mc-26.2`     | 26.2      | 25   | unobfuscated, Loom 1.19, Fabric API 0.161.0+26.2 |

The Hub (settings screen) opens with **F9**. This key is hidden: it is not listed in Controls and can't be rebound. The Hub can only be closed with its Done button.

In the Hub you can set Fast Crystal (+ place/hit delay), Fast EXP, Chest ESP, an optional **toggle key** for each of those three (the `[key]` button right of each option: press it once = ON, again = OFF), and the Freecam / Zoom keys (click the key button, then press a key or a middle/side mouse button; Esc cancels, Delete = unbound). Those two keys are not in Minecraft's Controls menu.

- Zoom (default C, hold): scroll wheel while holding = zoom level
- Freecam (default H): WASD, Space up, Shift down, Ctrl faster

Settings are saved to `config/nastaropti.properties`.

Mouse Tweaks can be switched on/off from the Hub (toggle + optional key like the other options; shows N/A if its settings cannot be found).

Bundled: [Mouse Tweaks](https://modrinth.com/mod/mouse-tweaks) by YaLTeR (BSD-3-Clause), included as a nested jar.

CI uses Gradle 8.12 (1.21.4), 9.2.1 (1.21.11) and 9.8.0 (26.2) because Loom requires those minimums.

Build one version: `cd mc-26.2 && gradle build` (needs the Java version from the table). GitHub Actions builds all three on every push.
