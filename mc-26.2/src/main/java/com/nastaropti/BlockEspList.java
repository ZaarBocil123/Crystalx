package com.nastaropti;

/**
 * The blocks that can be picked in the Block ESP list. Pure data (no Minecraft classes) so the Hub can use it.
 * The actual Block objects for each key live in BlockEsp.
 */
public final class BlockEspList {
    public record Entry(String key, String label, int color) {}

    public static final Entry[] ALL = {
            new Entry("diamond", "Diamond Ore", 0x33EBFF),
            new Entry("debris", "Ancient Debris", 0xC8763C),
            new Entry("emerald", "Emerald Ore", 0x22DD55),
            new Entry("gold", "Gold Ore", 0xFFD700),
            new Entry("iron", "Iron Ore", 0xD8AF93),
            new Entry("coal", "Coal Ore", 0x9A9A9A),
            new Entry("redstone", "Redstone Ore", 0xFF2222),
            new Entry("lapis", "Lapis Ore", 0x3355FF),
            new Entry("copper", "Copper Ore", 0xE07040),
            new Entry("quartz", "Nether Quartz", 0xEEEEEE),
            new Entry("spawner", "Spawner", 0x8822FF),
            new Entry("anchor", "Respawn Anchor", 0xFF66FF),
            new Entry("obsidian", "Obsidian", 0x7744CC),
            new Entry("cryobs", "Crying Obsidian", 0xAA33FF),
            new Entry("portal", "End Portal Frame", 0x88FFAA),
            new Entry("beacon", "Beacon", 0x66FFFF),
    };

    private BlockEspList() {}

    public static boolean isOn(String key) {
        for (String s : Config.blockEspSet.split(",")) {
            if (s.trim().equals(key)) return true;
        }
        return false;
    }

    public static void toggle(String key) {
        StringBuilder sb = new StringBuilder();
        boolean was = isOn(key);
        for (String s : Config.blockEspSet.split(",")) {
            s = s.trim();
            if (s.isEmpty() || s.equals(key)) continue;
            if (sb.length() > 0) sb.append(',');
            sb.append(s);
        }
        if (!was) {
            if (sb.length() > 0) sb.append(',');
            sb.append(key);
        }
        Config.blockEspSet = sb.toString();
    }
}
