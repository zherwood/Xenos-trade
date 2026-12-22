package com.chroniclecaravans.frontier;

import com.chroniclecaravans.CCConfig;
import com.chroniclecaravans.Region;
import com.chroniclecaravans.platform.Nbt;
import com.chroniclecaravans.world.CaravanData;
import com.chroniclecaravans.world.VillageType;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.trading.MerchantOffer;

/**
 * The caravans' book shelf. Every caravan carries a few enchanted books at their base price, a different
 * selection each day (more on a caravan from a merchant village). A book that is not on the shelf can be ordered
 * with /caravanorder at a stop: the next caravan to halt there brings it for a markup (mending 38, or 57 ordered).
 * A good the player wants no longer depends on a lucky villager.
 */
public final class Catalog {
    private Catalog() {}

    public record Entry(String key, int level, int price) {}

    /** Enchanted books at their highest normal level, with their base price in emeralds. */
    public static final List<Entry> BOOKS = List.of(
            e("mending", 1), e("unbreaking", 3), e("efficiency", 5), e("fortune", 3),
            e("silk_touch", 1), e("sharpness", 5), e("smite", 5), e("bane_of_arthropods", 5),
            e("protection", 4), e("fire_protection", 4), e("blast_protection", 4),
            e("projectile_protection", 4), e("feather_falling", 4), e("respiration", 3),
            e("aqua_affinity", 1), e("thorns", 3), e("depth_strider", 3), e("frost_walker", 2),
            e("soul_speed", 3), e("swift_sneak", 3), e("looting", 3), e("fire_aspect", 2),
            e("knockback", 2), e("power", 5), e("punch", 2), e("flame", 1),
            e("infinity", 1), e("luck_of_the_sea", 3), e("lure", 3), e("loyalty", 3),
            e("impaling", 5), e("riptide", 3), e("channeling", 1), e("multishot", 1),
            e("piercing", 4), e("quick_charge", 3));

    /** Treasure enchantments: a villager asks double for them. */
    private static final java.util.Set<String> TREASURE = java.util.Set.of("mending", "frost_walker", "soul_speed", "swift_sneak");

    /** The dearest price a villager can ask for this book: vanilla's 2 + (5 + 10 x level - 1) + 3 x level, doubled for treasure, capped at a stack. */
    private static Entry e(String key, int level) {
        int max = 2 + (5 + 10 * level - 1) + 3 * level;
        if (TREASURE.contains(key)) max *= 2;
        return new Entry(key, level, Math.min(64, max));
    }

    public static Entry byKey(String key) {
        for (Entry e : BOOKS) if (e.key().equals(key)) return e;
        return null;
    }

    public static List<String> keys() {
        List<String> out = new ArrayList<>();
        for (Entry e : BOOKS) out.add(e.key());
        return out;
    }

    public static int orderPrice(Entry e) {
        return Math.min(128, (int) Math.ceil(e.price() * CCConfig.ORDER_MARKUP.get()));
    }

    /** The books on a caravan's shelf today: the same for the same caravan all day. */
    public static List<Entry> shelf(ServerLevel level, UUID caravan, VillageType origin) {
        long day = level.getDayTime() / 24000L;
        RandomSource r = RandomSource.create(caravan.getLeastSignificantBits() * 31L + day * 7919L);
        List<Entry> all = new ArrayList<>(BOOKS);
        Collections.shuffle(all, new java.util.Random(r.nextLong()));
        int n = origin == VillageType.MERCHANT ? 6 : 3;
        return new ArrayList<>(all.subList(0, Math.min(n, all.size())));
    }

    // ---------------------------------------------------------------- orders

    private static String key(BlockPos p) {
        return p.getX() + "," + p.getY() + "," + p.getZ();
    }

    /** Books ordered at a stop that are still waiting (expired ones are dropped). */
    public static List<String> orders(CaravanData data, BlockPos stop, long now) {
        List<String> out = new ArrayList<>();
        CompoundTag all = data.frontier().getCompound("Orders");
        ListTag list = Nbt.getList(all, key(stop));
        ListTag keep = new ListTag();
        long ttl = CCConfig.ORDER_DAYS.get() * 24000L;
        for (int i = 0; i < list.size(); i++) {
            CompoundTag t = Nbt.at(list, i);
            if (now - Nbt.getLong(t, "Time") > ttl) continue;
            keep.add(t);
            out.add(Nbt.getString(t, "Book"));
        }
        if (keep.size() != list.size()) {
            all.put(key(stop), keep);
            data.frontier().put("Orders", all);
            data.setDirty();
        }
        return out;
    }

    public static void addOrder(CaravanData data, BlockPos stop, String book, long now) {
        CompoundTag all = data.frontier().getCompound("Orders");
        ListTag list = Nbt.getList(all, key(stop));
        CompoundTag t = new CompoundTag();
        t.putString("Book", book);
        t.putLong("Time", now);
        list.add(t);
        all.put(key(stop), list);
        data.frontier().put("Orders", all);
        data.setDirty();
    }

    /** Once a caravan has brought the book it leaves the order list. */
    public static void fulfil(CaravanData data, BlockPos stop, String book) {
        CompoundTag all = data.frontier().getCompound("Orders");
        ListTag list = Nbt.getList(all, key(stop));
        ListTag keep = new ListTag();
        boolean removed = false;
        for (int i = 0; i < list.size(); i++) {
            CompoundTag t = Nbt.at(list, i);
            if (!removed && Nbt.getString(t, "Book").equals(book)) { removed = true; continue; }
            keep.add(t);
        }
        all.put(key(stop), keep);
        data.frontier().put("Orders", all);
        data.setDirty();
    }

    // ---------------------------------------------------------------- the caravan's offers

    /** The shelf at base price, plus the books ordered at the stop the caravan is bound for, at the markup. */
    public static List<MerchantOffer> offers(ServerLevel level, UUID caravan, VillageType origin, BlockPos target) {
        List<MerchantOffer> out = new ArrayList<>();
        List<Entry> shelf = shelf(level, caravan, origin);
        for (Entry e : shelf) add(out, level, e, e.price(), 0);
        if (target != null) {
            CaravanData data = CaravanData.get(level);
            for (String book : orders(data, target, level.getGameTime())) {
                Entry e = byKey(book);
                if (e == null || shelf.contains(e)) continue;               // on the shelf: at base price already
                add(out, level, e, orderPrice(e), 2);
                fulfil(data, target, book);                                 // brought: buy it before the caravan leaves
            }
        }
        return out;
    }

    private static void add(List<MerchantOffer> out, ServerLevel level, Entry e, int price, int guildLevel) {
        MerchantOffer o = Region.offerOf(level, new Region.Good(Region.KIND_TREASURE, guildLevel, Items.EMERALD, Math.min(64, price), Math.max(0, Math.min(64, price - 64)), Items.ENCHANTED_BOOK, 1,
                "minecraft:" + e.key(), e.level()));
        if (o != null) out.add(o);
    }
}
