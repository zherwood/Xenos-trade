package com.chroniclecaravans.world;

import java.util.Locale;

/** What a stop is known for. Caravans bring and want different goods depending on it. */
public enum VillageType {
    FARM, HUNT, MINE, MILITARY, MERCHANT, HARBOR;

    public String key() {
        return name().toLowerCase(Locale.ROOT);
    }

    public static VillageType byKey(String s) {
        if (s == null) return null;
        for (VillageType t : values()) if (t.key().equals(s.toLowerCase(Locale.ROOT))) return t;
        return null;
    }

    /** Land types a stop away from the coast is given by its position. */
    public static VillageType fromPos(net.minecraft.core.BlockPos pos) {
        VillageType[] land = {FARM, HUNT, MINE, MILITARY, MERCHANT};
        long h = pos.asLong() * 0x9E3779B97F4A7C15L;
        return land[(int) ((h >>> 33) % land.length)];
    }

    private static boolean has(String biome, String... words) {
        for (String w : words) if (biome.contains(w)) return true;
        return false;
    }

    /**
     * The village's profession, rolled by dice weighted by biome (never absolute: a mountain village is
     * mostly a mining one). Fixed for a given bell position. Weights: farm, hunt, mine, military, merchant, harbor.
     */
    public static VillageType weighted(String biome, net.minecraft.core.BlockPos pos) {
        int[] w;
        if (has(biome, "mountain", "peak", "hills", "stony", "windswept", "grove", "jagged")) w = new int[] {1, 2, 6, 2, 1, 0};
        else if (has(biome, "ocean", "beach", "river", "shore")) w = new int[] {1, 1, 0, 1, 2, 6};
        else if (has(biome, "desert", "badlands", "mesa")) w = new int[] {1, 1, 3, 1, 3, 0};
        else if (has(biome, "forest", "taiga", "jungle", "swamp")) w = new int[] {1, 6, 2, 1, 1, 0};
        else if (has(biome, "plains", "meadow", "savanna")) w = new int[] {6, 1, 1, 1, 2, 0};
        else w = new int[] {2, 2, 2, 1, 2, 0};
        int total = 0;
        for (int x : w) total += x;
        long h = pos.asLong() * 0x9E3779B97F4A7C15L;
        int roll = (int) ((h >>> 33) % total);
        VillageType[] all = values();
        for (int i = 0; i < w.length; i++) {
            if (roll < w[i]) return all[i];
            roll -= w[i];
        }
        return FARM;
    }
}
