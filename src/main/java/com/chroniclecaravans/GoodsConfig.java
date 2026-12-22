package com.chroniclecaravans;

import java.io.BufferedReader;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;

import com.chroniclecaravans.Region.Good;
import com.chroniclecaravans.platform.Compat;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.TagParser;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.neoforged.fml.loading.FMLPaths;

/**
 * Extra caravan goods read from {@code config/chroniclecaravans-goods.json}, so modpacks can add modded items
 * (with optional NBT) to the stock of the caravans without touching the code. Entries naming an item that is
 * not installed are skipped. The file is read the first time a caravan needs its stock, and again by
 * {@code /caravans reloadgoods}.
 *
 * <p>Pools: {@code goods} (the player pays {@code price} emeralds for {@code count} of the item, unlocked at guild
 * {@code level}), {@code wants} (the player hands over {@code count} of the item and gets {@code price}
 * emeralds), {@code treasures} (rare one-use stock of a region, for players with Hidden Stock) and
 * {@code supplies} (stock every caravan may carry, whatever its region). {@code region} is one of the region keys
 * (dunes, frost, jungle, highlands, coast, marsh, woods, steppe) or {@code any}.
 */
public final class GoodsConfig {
    public enum Pool { GOODS, WANTS, TREASURES, SUPPLIES }

    public static final String FILE_NAME = "chroniclecaravans-goods.json";
    private static final String ANY = "any";

    private static boolean loaded;
    private static boolean replaceDefaults;
    private static final Map<String, List<Good>> EXTRA = new HashMap<>();
    /** Extra conditions of a good: the type of village that stocks it and the size of network it needs. */
    public record Meta(com.chroniclecaravans.world.VillageType type, boolean linked, int net, int roads) {}
    private static final Map<Good, Meta> META = new java.util.IdentityHashMap<>();

    public static synchronized Meta metaOf(Good g) {
        return META.get(g);
    }

    private GoodsConfig() {}

    private static String key(Pool pool, String region) {
        return pool.name() + "/" + region;
    }

    /** Reads the file again; returns the number of extra goods now loaded. */
    public static synchronized int reload() {
        EXTRA.clear();
        META.clear();
        replaceDefaults = false;
        loaded = true;
        Path file = FMLPaths.CONFIGDIR.get().resolve(FILE_NAME);
        if (!Files.exists(file)) return 0;
        int count = 0;
        try (BufferedReader in = Files.newBufferedReader(file, StandardCharsets.UTF_8)) {
            JsonObject root = JsonParser.parseReader(in).getAsJsonObject();
            if (root.has("replace_defaults")) replaceDefaults = root.get("replace_defaults").getAsBoolean();
            JsonArray entries = root.has("entries") ? root.getAsJsonArray("entries") : new JsonArray();
            int n = 0;
            for (JsonElement e : entries) {
                n++;
                try {
                    if (!e.isJsonObject()) continue;
                    count += parse(e.getAsJsonObject(), n) ? 1 : 0;
                } catch (RuntimeException ex) {
                    ChronicleCaravans.LOG.warn("{}: entry {} ignored ({})", FILE_NAME, n, ex.getMessage());
                }
            }
        } catch (IOException | RuntimeException ex) {
            ChronicleCaravans.LOG.warn("{}: could not be read ({})", FILE_NAME, ex.getMessage());
        }
        ChronicleCaravans.LOG.info("{}: {} extra caravan goods loaded", FILE_NAME, count);
        return count;
    }

    private static String str(JsonObject o, String k, String fallback) {
        return o.has(k) ? o.get(k).getAsString() : fallback;
    }

    private static int num(JsonObject o, String k, int fallback, int min, int max) {
        int v = o.has(k) ? o.get(k).getAsInt() : fallback;
        return Math.max(min, Math.min(max, v));
    }

    private static boolean parse(JsonObject o, int n) {
        if (o.has("enabled") && !o.get("enabled").getAsBoolean()) return false;
        Pool pool;
        try {
            pool = Pool.valueOf(str(o, "pool", "goods").toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException ex) {
            ChronicleCaravans.LOG.warn("{}: entry {} has an unknown pool", FILE_NAME, n);
            return false;
        }
        String region = str(o, "region", ANY).toLowerCase(Locale.ROOT);
        if (pool == Pool.SUPPLIES) region = ANY;
        if (!region.equals(ANY)) {
            boolean known = false;
            for (Region r : Region.values()) known |= r.key().equals(region);
            if (!known) {
                ChronicleCaravans.LOG.warn("{}: entry {} has an unknown region '{}'", FILE_NAME, n, region);
                return false;
            }
        }
        ResourceLocation id = ResourceLocation.tryParse(str(o, "item", ""));
        Optional<Item> item = id == null ? Optional.empty() : BuiltInRegistries.ITEM.getOptional(id);
        // A missing mod is normal in a shared file: skip quietly
        if (item.isEmpty() || item.get() == Items.AIR) return false;
        int price = num(o, "price", 8, 1, 64);
        int count = num(o, "count", 1, 1, 64);
        int level = num(o, "level", 0, 0, 9);
        CompoundTag nbt = null;
        if (o.has("nbt")) {
            try {
                nbt = TagParser.parseTag(o.get("nbt").getAsString());
            } catch (Exception ex) {
                ChronicleCaravans.LOG.warn("{}: entry {} has invalid nbt ({})", FILE_NAME, n, ex.getMessage());
                return false;
            }
        }
        Item it = item.get();
        Good g = switch (pool) {
            case WANTS -> new Good(Region.KIND_SELL, 0, it, count, 0, Items.EMERALD, price, null, 0, null);
            case TREASURES -> new Good(Region.KIND_TREASURE, 0, Items.EMERALD, price, 0, it, count, null, 0, nbt);
            default -> new Good(Region.KIND_BUY, level, Items.EMERALD, price, 0, it, count, null, 0, nbt);
        };
        com.chroniclecaravans.world.VillageType vt = com.chroniclecaravans.world.VillageType.byKey(str(o, "type", ""));
        int net = num(o, "net", 0, 0, 6);
        boolean linkedType = o.has("linked") && o.get("linked").getAsBoolean();
        int roads = num(o, "roads", 0, 0, 20);
        if (vt != null || net > 0 || roads > 0) META.put(g, new Meta(vt, linkedType, net, roads));
        EXTRA.computeIfAbsent(key(pool, region), k -> new ArrayList<>()).add(g);
        return true;
    }

    /**
     * The default pool of {@code region} (null for the pool of supplies) plus the extra goods of the file. With
     * {@code replace_defaults}, a pool that has extra goods keeps only those.
     */
    public static synchronized Good[] merge(Region region, Pool pool, Good[] defaults) {
        if (!loaded) reload();
        List<Good> extra = new ArrayList<>();
        if (region != null) extra.addAll(EXTRA.getOrDefault(key(pool, region.key()), List.of()));
        extra.addAll(EXTRA.getOrDefault(key(pool, ANY), List.of()));
        if (extra.isEmpty()) return defaults;
        List<Good> out = new ArrayList<>();
        if (!replaceDefaults) for (Good g : defaults) out.add(g);
        out.addAll(extra);
        return out.toArray(new Good[0]);
    }
}
