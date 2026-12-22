package com.chroniclecaravans.frontier;

import com.chroniclecaravans.CCConfig;
import com.chroniclecaravans.Guild;
import com.chroniclecaravans.platform.Nbt;
import com.chroniclecaravans.world.CaravanData;
import com.chroniclecaravans.world.Logistics;
import com.chroniclecaravans.world.VillageType;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.animal.IronGolem;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.AABB;

/** Claimed villages (passive income, shared by a team) and the registry of Founder Bells. */
public final class Villages {
    private Villages() {}

    public static final int PERIOD = 12000;          // one income period: 10 minutes
    public static final int MAX_PERIODS = 18;        // 3 hours saved up at most
    public static final int MIN_SPACING = 128;
    public static final int MIN_VILLAGERS = 3;
    public static final int SCAN = 40;
    private static final int[] MAX_BY_RANK = {1, 2, 3, 5, 8};
    private static final int[] MILESTONES_FOR_RANK = {0, 1, 3, 6, 10};
    /** Guild level (Chronicle Caravans reputation) that gives settlement rank 0..4. */
    private static final int[] GUILD_FOR_RANK = {0, 2, 4, 7, 10};
    /** [villages in the network, tier] and what each tier pays. */
    private static final int[] TIER_MIN = {1, 2, 4, 6};
    private static final double[] TIER_MULT = {0.5, 1.0, 1.6, 2.4};

    public static final class Village {
        public String dim;
        public BlockPos pos;
        public String owner;
        public String ownerName = "";
        public long last;
        public int pop;
        public VillageType type;
    }

    // ---------------------------------------------------------------- owners

    /** "team:name" for a player on a (vanilla) team, else "p:uuid". */
    public static String ownerKey(ServerPlayer p) {
        String party = Parties.of(CaravanData.get(p.serverLevel()), p.getUUID());
        if (party != null) return "party:" + party;
        return p.getTeam() != null ? "team:" + p.getTeam().getName() : "p:" + p.getUUID();
    }

    public static String ownerName(ServerPlayer p) {
        String party = Parties.of(CaravanData.get(p.serverLevel()), p.getUUID());
        if (party != null) return party;
        return p.getTeam() != null ? p.getTeam().getName() : p.getGameProfile().getName();
    }

    public static boolean sameOwner(String a, String b) {
        return a != null && a.equals(b);
    }

    // ---------------------------------------------------------------- storage

    public static List<Village> all(CaravanData data) {
        List<Village> out = new ArrayList<>();
        ListTag list = Nbt.getList(data.frontier(), "Villages");
        for (int i = 0; i < list.size(); i++) {
            CompoundTag t = Nbt.at(list, i);
            Village v = new Village();
            v.dim = Nbt.getString(t, "Dim");
            v.pos = new BlockPos(Nbt.getInt(t, "X"), Nbt.getInt(t, "Y"), Nbt.getInt(t, "Z"));
            v.owner = Nbt.getString(t, "Owner");
            v.ownerName = Nbt.getString(t, "OwnerName");
            v.last = Nbt.getLong(t, "Last");
            v.pop = Nbt.getInt(t, "Pop");
            v.type = VillageType.byKey(Nbt.getString(t, "Type"));
            out.add(v);
        }
        return out;
    }

    public static void save(CaravanData data, List<Village> list) {
        ListTag out = new ListTag();
        for (Village v : list) {
            CompoundTag t = new CompoundTag();
            t.putString("Dim", v.dim);
            t.putInt("X", v.pos.getX());
            t.putInt("Y", v.pos.getY());
            t.putInt("Z", v.pos.getZ());
            t.putString("Owner", v.owner);
            t.putString("OwnerName", v.ownerName);
            t.putLong("Last", v.last);
            t.putInt("Pop", v.pop);
            if (v.type != null) t.putString("Type", v.type.key());
            out.add(t);
        }
        data.frontier().put("Villages", out);
        data.setDirty();
    }

    public static String dimOf(ServerLevel level) {
        return level.dimension().location().toString();
    }

    public static Village at(List<Village> list, String dim, BlockPos pos) {
        for (Village v : list) if (v.dim.equals(dim) && v.pos.equals(pos)) return v;
        return null;
    }

    /** The claimed village whose bell is within radius (horizontal, in blocks) of x/z. */
    public static Village near(List<Village> list, String dim, double x, double z, int radius) {
        for (Village v : list) {
            if (!v.dim.equals(dim)) continue;
            double dx = v.pos.getX() + 0.5 - x, dz = v.pos.getZ() + 0.5 - z;
            if (dx * dx + dz * dz <= (double) radius * radius) return v;
        }
        return null;
    }

    public static List<Village> ownedBy(List<Village> list, String owner) {
        List<Village> out = new ArrayList<>();
        for (Village v : list) if (sameOwner(v.owner, owner)) out.add(v);
        return out;
    }

    // ---------------------------------------------------------------- founder bells

    public static java.util.List<BlockPos> founders(CaravanData data, String dim) {
        java.util.List<BlockPos> out = new ArrayList<>();
        ListTag list = Nbt.getList(data.frontier(), "Founders");
        for (int i = 0; i < list.size(); i++) {
            CompoundTag t = Nbt.at(list, i);
            if (Nbt.getString(t, "Dim").equals(dim)) out.add(new BlockPos(Nbt.getInt(t, "X"), Nbt.getInt(t, "Y"), Nbt.getInt(t, "Z")));
        }
        return out;
    }

    private static final java.util.Map<VillageType, String[]> JOBS = java.util.Map.of(
            VillageType.FARM, new String[] {"farmer", "shepherd", "butcher"},
            VillageType.HUNT, new String[] {"fletcher", "leatherworker", "butcher"},
            VillageType.MINE, new String[] {"mason", "toolsmith", "armorer"},
            VillageType.MILITARY, new String[] {"armorer", "weaponsmith", "fletcher"},
            VillageType.MERCHANT, new String[] {"librarian", "cartographer", "cleric"},
            VillageType.HARBOR, new String[] {"fisherman", "cartographer", "leatherworker"});

    public static String[] jobsFor(VillageType t) {
        return t == null ? null : JOBS.get(t);
    }

    /** The job a village of this profession gives its villagers: the first of its list most often. */
    public static String pickJob(VillageType t, net.minecraft.util.RandomSource r) {
        String[] jobs = jobsFor(t);
        if (jobs == null) return null;
        int roll = r.nextInt(6);
        return jobs[roll < 3 ? 0 : roll < 5 ? 1 : 2];
    }

    /** Gives a villager a job of its village, with a little experience so that it keeps it. */
    public static void assignJob(net.minecraft.world.entity.npc.Villager v, VillageType t, net.minecraft.util.RandomSource r) {
        String job = pickJob(t, r);
        net.minecraft.resources.ResourceLocation id = job == null ? null : net.minecraft.resources.ResourceLocation.tryParse("minecraft:" + job);
        if (id == null) return;
        var prof = net.minecraft.core.registries.BuiltInRegistries.VILLAGER_PROFESSION.get(id);
        if (prof == null) return;
        v.setVillagerData(v.getVillagerData().setProfession(prof));
        if (v.getVillagerXp() < 1) v.setVillagerXp(1);
    }

    /** A settler arrives, with a job that suits the village (villagers with experience keep their job without a workstation). */
    public static boolean spawnSettler(ServerLevel level, BlockPos at, VillageType type, double dx) {
        net.minecraft.world.entity.npc.Villager v = com.chroniclecaravans.platform.Compat.create(net.minecraft.world.entity.EntityType.VILLAGER, level);
        if (v == null) return false;
        v.moveTo(at.getX() + 0.5 + dx, at.getY() + 1, at.getZ() + 0.5, level.getRandom().nextFloat() * 360F, 0F);
        v.setPersistenceRequired();
        assignJob(v, type, level.getRandom());
        level.addFreshEntity(v);
        return true;
    }

    public static boolean founderAdd(CaravanData data, String dim, BlockPos pos, String owner) {
        ListTag list = Nbt.getList(data.frontier(), "Founders");
        CompoundTag t = new CompoundTag();
        t.putString("Dim", dim);
        t.putInt("X", pos.getX());
        t.putInt("Y", pos.getY());
        t.putInt("Z", pos.getZ());
        t.putString("Owner", owner);
        list.add(t);
        data.frontier().put("Founders", list);
        data.setDirty();
        return true;
    }

    /** The owner key of the Founder Bell at pos, or null for any other bell. */
    public static String founderOwner(CaravanData data, String dim, BlockPos pos) {
        ListTag list = Nbt.getList(data.frontier(), "Founders");
        for (int i = 0; i < list.size(); i++) {
            CompoundTag t = Nbt.at(list, i);
            if (Nbt.getString(t, "Dim").equals(dim) && Nbt.getInt(t, "X") == pos.getX() && Nbt.getInt(t, "Y") == pos.getY() && Nbt.getInt(t, "Z") == pos.getZ()) {
                return Nbt.getString(t, "Owner");
            }
        }
        return null;
    }

    public static void founderRemove(CaravanData data, String dim, BlockPos pos) {
        ListTag list = Nbt.getList(data.frontier(), "Founders");
        ListTag out = new ListTag();
        for (int i = 0; i < list.size(); i++) {
            CompoundTag t = Nbt.at(list, i);
            boolean same = Nbt.getString(t, "Dim").equals(dim) && Nbt.getInt(t, "X") == pos.getX() && Nbt.getInt(t, "Y") == pos.getY() && Nbt.getInt(t, "Z") == pos.getZ();
            if (!same) out.add(t);
        }
        data.frontier().put("Founders", out);
        data.setDirty();
    }

    // ---------------------------------------------------------------- rank, network, income

    /** Settlement rank 0..4 from the milestones the owner (or team) has placed. */
    public static int rank(CaravanData data, ServerPlayer p) {
        int n = 0;
        java.util.Collection<String> mates = p.getTeam() != null ? p.getTeam().getPlayers() : java.util.List.of();
        String party = Parties.of(data, p.getUUID());
        java.util.List<UUID> partners = party != null ? Parties.members(data, party) : java.util.List.of();
        for (CaravanData.Stop s : data.stops()) {
            if (s.village) continue;
            boolean mine = (s.owner != null && (s.owner.equals(p.getUUID()) || partners.contains(s.owner))) || mates.contains(s.ownerName);
            if (mine) n++;
        }
        int r = 0;
        for (int i = 0; i < MILESTONES_FOR_RANK.length; i++) if (n >= MILESTONES_FOR_RANK[i]) r = i;
        // the guild level counts too: whichever gives the higher rank
        int g = data.level(p.getUUID());
        for (int i = 0; i < GUILD_FOR_RANK.length; i++) if (g >= GUILD_FOR_RANK[i]) r = Math.max(r, i);
        return r;
    }

    public static int maxVillages(int rank) {
        return MAX_BY_RANK[Math.max(0, Math.min(rank, MAX_BY_RANK.length - 1))];
    }

    public static VillageType typeOf(ServerLevel level, CaravanData data, BlockPos pos) {
        CaravanData.Stop s = data.stop(pos);
        if (s != null) {
            Logistics.resolveType(level, data, s);
            return s.type;
        }
        return VillageType.weighted(level.getBiome(pos).unwrapKey().map(k -> k.location().getPath()).orElse(""), pos);
    }

    /** Claimed villages of the same owner linked to v by land (or sea, between harbors), v included. */
    public static List<Village> network(List<Village> mine, Village v) {
        double land = CCConfig.LINK_RANGE.get(), sea = CCConfig.SEA_RANGE.get();
        List<Village> seen = new ArrayList<>();
        List<Village> queue = new ArrayList<>();
        seen.add(v);
        queue.add(v);
        while (!queue.isEmpty()) {
            Village u = queue.remove(0);
            for (Village o : mine) {
                if (seen.contains(o) || !o.dim.equals(u.dim)) continue;
                double d = Math.sqrt(o.pos.distSqr(u.pos));
                boolean seaLink = u.type == VillageType.HARBOR && o.type == VillageType.HARBOR && d <= sea;
                if (d <= land || seaLink) {
                    seen.add(o);
                    queue.add(o);
                }
            }
        }
        return seen;
    }

    public static int tierOf(int networkSize) {
        int t = 1;
        for (int i = 0; i < TIER_MIN.length; i++) if (networkSize >= TIER_MIN[i]) t = i + 1;
        return t;
    }

    public static int count(ServerPlayer p, Item item) {
        int n = 0;
        for (ItemStack s : p.getInventory().items) if (s.is(item)) n += s.getCount();
        return n;
    }

    public static void take(ServerPlayer p, Item item, int n) {
        for (ItemStack s : p.getInventory().items) {
            if (n <= 0) return;
            if (!s.is(item)) continue;
            int k = Math.min(n, s.getCount());
            s.shrink(k);
            n -= k;
        }
    }

    public static void give(ServerPlayer p, ItemStack stack) {
        if (stack.isEmpty()) return;
        if (!p.getInventory().add(stack)) p.drop(stack, false);
    }

    public static int villagersNear(ServerLevel level, BlockPos pos) {
        return level.getEntitiesOfClass(Villager.class, new AABB(pos).inflate(SCAN)).size();
    }

    public static int defendersNear(ServerLevel level, BlockPos pos) {
        int n = 0;
        for (Mob m : level.getEntitiesOfClass(Mob.class, new AABB(pos).inflate(SCAN))) {
            if (m instanceof IronGolem) n++;
        }
        return n;
    }

    /** Emeralds per period for v, given the owner's villages. */
    public static double rate(ServerLevel level, CaravanData data, List<Village> mine, Village v, int defenders, ServerPlayer owner) {
        List<Village> net = network(mine, v);
        java.util.Set<VillageType> types = java.util.EnumSet.noneOf(VillageType.class);
        for (Village o : net) if (o.type != null) types.add(o.type);
        int tier = tierOf(net.size());
        double r = (2 + 0.5 * Math.min(v.pop, 12)) * TIER_MULT[tier - 1]
                * (1 + 0.1 * (Math.max(1, types.size()) - 1))
                * (v.type == VillageType.MERCHANT ? 1.25 : 1.0)
                * (1 + 0.05 * Math.min(5, defenders))
                * Professions.incomeMult(Professions.of(data, owner.getUUID()), tier)
                * (1 + 0.03 * Math.min(Guild.MAX_LEVEL, data.level(owner.getUUID())))      // the trader's standing: up to +36%
                * (1 + 0.06 * Math.min(5, roadsIn(data, net)));           // built roads between the linked villages: up to +30%
        return r * CCConfig.INCOME_SCALE.get();
    }

    /** Built roads (named routes the builders finished) that join two villages of the network. */
    public static int roadsIn(CaravanData data, List<Village> net) {
        int n = 0;
        for (CaravanData.Route r : data.routes()) {
            if (!r.built) continue;
            boolean a = false, b = false;
            for (Village v : net) {
                if (v.pos.distSqr(r.a) < 48 * 48) a = true;
                if (v.pos.distSqr(r.b) < 48 * 48) b = true;
            }
            if (a && b) n++;
        }
        return n;
    }

    /** Goods a type sends on top of emeralds, per period at 6 villagers. */
    public static ItemStack goods(VillageType t, int pop, int periods) {
        Item item;
        int base;
        if (t == null) return ItemStack.EMPTY;
        switch (t) {
            case FARM -> { item = Items.BREAD; base = 3; }
            case HUNT -> { item = Items.LEATHER; base = 2; }
            case MINE -> { item = Items.IRON_INGOT; base = 1; }
            case MILITARY -> { item = Items.ARROW; base = 6; }
            case HARBOR -> { item = Items.COD; base = 3; }
            default -> { return ItemStack.EMPTY; }
        }
        int n = (int) Math.floor(base * Math.min(pop, 12) / 6.0 * periods);
        return n > 0 ? new ItemStack(item, Math.min(n, 64 * 4)) : ItemStack.EMPTY;
    }
}
