package com.nastaropti;

import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;

import java.util.HashMap;
import java.util.Map;

/** Maps the keys picked in the Block ESP list (BlockEspList) to real blocks + their ESP colour. Cached until the pick changes. */
final class BlockEsp {
    private static String cachedFor = null;
    private static Map<Block, Integer> cached = Map.of();

    private BlockEsp() {}

    static Map<Block, Integer> active() {
        String cur = Config.blockEspSet;
        if (!cur.equals(cachedFor)) {
            Map<Block, Integer> m = new HashMap<>();
            for (BlockEspList.Entry e : BlockEspList.ALL) {
                if (!BlockEspList.isOn(e.key())) continue;
                for (Block b : blocksFor(e.key())) m.put(b, e.color());
            }
            cached = m;
            cachedFor = cur;
        }
        return cached;
    }

    private static Block[] blocksFor(String key) {
        return switch (key) {
            case "diamond" -> new Block[]{Blocks.DIAMOND_ORE, Blocks.DEEPSLATE_DIAMOND_ORE};
            case "debris" -> new Block[]{Blocks.ANCIENT_DEBRIS};
            case "emerald" -> new Block[]{Blocks.EMERALD_ORE, Blocks.DEEPSLATE_EMERALD_ORE};
            case "gold" -> new Block[]{Blocks.GOLD_ORE, Blocks.DEEPSLATE_GOLD_ORE, Blocks.NETHER_GOLD_ORE};
            case "iron" -> new Block[]{Blocks.IRON_ORE, Blocks.DEEPSLATE_IRON_ORE};
            case "coal" -> new Block[]{Blocks.COAL_ORE, Blocks.DEEPSLATE_COAL_ORE};
            case "redstone" -> new Block[]{Blocks.REDSTONE_ORE, Blocks.DEEPSLATE_REDSTONE_ORE};
            case "lapis" -> new Block[]{Blocks.LAPIS_ORE, Blocks.DEEPSLATE_LAPIS_ORE};
            case "copper" -> new Block[]{Blocks.COPPER_ORE, Blocks.DEEPSLATE_COPPER_ORE};
            case "quartz" -> new Block[]{Blocks.NETHER_QUARTZ_ORE};
            case "spawner" -> new Block[]{Blocks.SPAWNER};
            case "anchor" -> new Block[]{Blocks.RESPAWN_ANCHOR};
            case "obsidian" -> new Block[]{Blocks.OBSIDIAN};
            case "cryobs" -> new Block[]{Blocks.CRYING_OBSIDIAN};
            case "portal" -> new Block[]{Blocks.END_PORTAL_FRAME};
            case "beacon" -> new Block[]{Blocks.BEACON};
            default -> new Block[0];
        };
    }
}
