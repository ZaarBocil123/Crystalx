# Nastaropti (Fabric)

One project folder per Minecraft version:

| Folder        | Minecraft | Java | Notes |
|---------------|-----------|------|-------|
| `mc-1.21.4`   | 1.21.4    | 21   | original version (Yarn mappings) |
| `mc-1.21.11`  | 1.21.11   | 21   | Mojang mappings, Loom 1.14 |
| `mc-26.2`     | 26.2      | 25   | unobfuscated, Loom 1.19, Fabric API 0.161.0+26.2 |

The Hub (settings screen) opens with **F9**. This key is hidden: it is not listed in Controls and can't be rebound. The Hub can only be closed with its Done button.

In the Hub you can toggle Fast Crystal, Fast Obsidian, Auto Anchor, Fast EXP, Chest ESP, Block ESP and Mouse Tweaks, and set the Freecam / Zoom keys (click the key button, then press a key or a middle/side mouse button; Esc cancels, Delete = unbound). **Right-click Fast Crystal** to show / hide its Place delay and Hit delay sliders (Fast Obsidian uses the Place delay too).

**Auto Anchor**: look at a Respawn Anchor and it puts glowstone in, then uses another item to set it off. **Right-click Auto Anchor** for the macro settings: Charges (1-4), Step delay (ticks between steps), Glowstone slot / Explode slot (auto or hotbar 1-9) and Swap back (return to the slot you were holding).

**Block ESP**: **right-click Block ESP** to pick which blocks are highlighted (ores, ancient debris, spawner, respawn anchor, obsidian, ...). Only one sub-panel is open at a time. Scans up to 8 chunks around you and draws at most 1500 blocks.

- Zoom (default C, hold): scroll wheel while holding = zoom level
- Freecam (default H): WASD, Space up, Shift down, Ctrl faster

Settings are saved to `config/nastaropti.properties`.

Mouse Tweaks can be switched on/off from the Hub (shows N/A if its settings cannot be found).

Bundled: [Mouse Tweaks](https://modrinth.com/mod/mouse-tweaks) by YaLTeR (BSD-3-Clause), included as a nested jar.

CI uses Gradle 8.12 (1.21.4), 9.2.1 (1.21.11) and 9.8.0 (26.2) because Loom requires those minimums.

Build one version: `cd mc-26.2 && gradle build` (needs the Java version from the table). GitHub Actions builds all three on every push.

## PVP section and scrolling

The Hub scrolls with the mouse wheel when it is taller than the screen (a thin scrollbar shows on the right, and it stops at the top / bottom).

PVP toggles (right-click one for its settings):

- **Triggerbot**: attacks the living entity under your crosshair. Settings: Players only, Min charge (0-100%).
- **Auto Mace**: while you fall further than Min fall, the mace is taken out of your hotbar and hits what you look at once charged; swaps back when you stop falling.
- **Expand Hitbox**: makes other living entities easier to hit by adding up to 1.0 block to their pick radius. This only changes your client-side crosshair raytrace; the server still checks the real hitbox and reach.
