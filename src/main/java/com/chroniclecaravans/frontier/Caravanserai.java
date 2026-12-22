package com.chroniclecaravans.frontier;

import com.chroniclecaravans.CCConfig;
import com.chroniclecaravans.entity.CaravanMaster;
import com.chroniclecaravans.world.CaravanData;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.levelgen.Heightmap;

/**
 * Services of a caravan: passage to a linked stop for a fare, and a stint as its guard (walk with it to the next
 * stop for a wage and guild reputation). Guard stints are not saved: a restart simply ends them.
 */
public final class Caravanserai {
    private Caravanserai() {}

    private static final double NEAR = 8, ESCORT = 48;
    private static final int AWAY_LIMIT = 600;

    private static final class Stint {
        final UUID caravan;
        final BlockPos dest, from;
        int away;

        Stint(UUID caravan, BlockPos dest, BlockPos from) {
            this.caravan = caravan;
            this.dest = dest;
            this.from = from;
        }
    }

    private static final Map<UUID, Stint> STINTS = new HashMap<>();

    private static CaravanMaster caravanNear(ServerPlayer p, double r) {
        CaravanMaster best = null;
        double bd = Double.MAX_VALUE;
        for (CaravanMaster m : p.serverLevel().getEntitiesOfClass(CaravanMaster.class, p.getBoundingBox().inflate(r))) {
            double d = m.distanceToSqr(p);
            if (d < bd) { bd = d; best = m; }
        }
        return best;
    }

    // ---------------------------------------------------------------- passage

    /** Stops linked, directly or through other stops, to {@code from}, closest first. */
    private static List<CaravanData.Stop> reachable(CaravanData data, BlockPos from) {
        Set<BlockPos> seen = new HashSet<>();
        Deque<BlockPos> queue = new ArrayDeque<>();
        List<CaravanData.Stop> out = new ArrayList<>();
        seen.add(from);
        queue.add(from);
        while (!queue.isEmpty()) {
            BlockPos u = queue.poll();
            for (CaravanData.Stop s : data.linked(u)) {
                if (!seen.add(s.pos)) continue;
                out.add(s);
                queue.add(s.pos);
            }
        }
        out.sort((a, b) -> Double.compare(a.pos.distSqr(from), b.pos.distSqr(from)));
        return out;
    }

    // ---------------------------------------------------------------- free passages

    /** Free passages of a player that have not run out: [count, game time they expire at]. */
    private static long[] passes(CaravanData data, UUID id, long now) {
        net.minecraft.nbt.CompoundTag all = data.frontier().getCompound("Passes");
        net.minecraft.nbt.CompoundTag t = all.getCompound(id.toString());
        long n = t.getInt("N"), until = t.getLong("Until");
        if (n <= 0 || now > until) return new long[] {0, 0};
        return new long[] {n, until};
    }

    private static void setPasses(CaravanData data, UUID id, long n, long until) {
        net.minecraft.nbt.CompoundTag all = data.frontier().getCompound("Passes");
        net.minecraft.nbt.CompoundTag t = new net.minecraft.nbt.CompoundTag();
        t.putInt("N", (int) n);
        t.putLong("Until", until);
        if (n > 0) all.put(id.toString(), t); else all.remove(id.toString());
        data.frontier().put("Passes", all);
        data.setDirty();
    }

    /** Stops a player has escorted a caravan to: the fare there is free for good. */
    private static boolean escorted(CaravanData data, UUID id, BlockPos stop) {
        return data.frontier().getCompound("Escorted").getCompound(id.toString()).contains(Long.toString(stop.asLong()));
    }

    private static void addEscorted(CaravanData data, UUID id, BlockPos stop) {
        net.minecraft.nbt.CompoundTag all = data.frontier().getCompound("Escorted");
        net.minecraft.nbt.CompoundTag mine = all.getCompound(id.toString());
        mine.putBoolean(Long.toString(stop.asLong()), true);
        all.put(id.toString(), mine);
        data.frontier().put("Escorted", all);
        data.setDirty();
    }

    private static int fare(BlockPos a, BlockPos b) {
        double d = Math.sqrt(a.distSqr(b));
        return Math.min(64, CCConfig.FARE_BASE.get() + (int) (d / 100.0 * CCConfig.FARE_PER_100.get()));
    }

    private static CaravanData.Stop origin(ServerPlayer p, CaravanData data, CaravanMaster m) {
        CaravanData.Stop s = data.nearestStop(p.blockPosition(), 96, null);
        return s != null ? s : data.nearestStop(m.blockPosition(), 96, null);
    }

    /** A stop the nearby caravan can take the player to. kind: 0 fare, 1 free passage, 2 free for good. */
    public record Dest(CaravanData.Stop stop, int fare, int kind) {}

    /** The destinations on offer, or null when no caravan stands near (empty: nowhere linked). */
    public static List<Dest> destinations(ServerPlayer p) {
        if (!CCConfig.RIDE.get()) return null;
        CaravanMaster m = caravanNear(p, NEAR);
        if (m == null) return null;
        CaravanData data = CaravanData.get(p.serverLevel());
        CaravanData.Stop from = origin(p, data, m);
        if (from == null) return null;
        long[] pass = passes(data, p.getUUID(), p.serverLevel().getGameTime());
        List<Dest> out = new ArrayList<>();
        for (CaravanData.Stop s : reachable(data, from.pos)) {
            out.add(new Dest(s, fare(from.pos, s.pos), escorted(data, p.getUUID(), s.pos) ? 2 : pass[0] > 0 ? 1 : 0));
        }
        return out;
    }

    public static long passCount(ServerPlayer p) {
        return passes(CaravanData.get(p.serverLevel()), p.getUUID(), p.serverLevel().getGameTime())[0];
    }

    public static int list(ServerPlayer p) {
        if (!CCConfig.RIDE.get()) { Frontier.warn(p, "ride_off"); return 0; }
        CaravanMaster m = caravanNear(p, NEAR);
        if (m == null) { Frontier.warn(p, "ride_nocaravan"); return 0; }
        CaravanData data = CaravanData.get(p.serverLevel());
        CaravanData.Stop from = origin(p, data, m);
        if (from == null) { Frontier.warn(p, "ride_nostop"); return 0; }
        List<CaravanData.Stop> to = reachable(data, from.pos);
        if (to.isEmpty()) { Frontier.warn(p, "ride_none"); return 0; }
        long[] pass = passes(data, p.getUUID(), p.serverLevel().getGameTime());
        Frontier.say(p, "ride_head", m.label());
        if (pass[0] > 0) Frontier.say(p, "ride_passes", pass[0], Math.max(1, (pass[1] - p.serverLevel().getGameTime()) / 24000L));
        for (int i = 0; i < Math.min(12, to.size()); i++) {
            CaravanData.Stop s = to.get(i);
            String cmd = "/caravanride " + s.pos.getX() + " " + s.pos.getZ();
            Component line = Component.literal("[").append(s.displayName()).append("] ").withStyle(st -> st.withColor(ChatFormatting.AQUA)
                    .withClickEvent(new ClickEvent(ClickEvent.Action.RUN_COMMAND, cmd)))
                    .append(escorted(data, p.getUUID(), s.pos) ? Component.translatable("msg.chroniclecaravans.ride_free_forever").withStyle(ChatFormatting.GREEN)
                            : pass[0] > 0 ? Component.translatable("msg.chroniclecaravans.ride_free").withStyle(ChatFormatting.GREEN)
                            : Component.literal(fare(from.pos, s.pos) + " emeralds").withStyle(ChatFormatting.GRAY));
            p.sendSystemMessage(line);
        }
        return 1;
    }

    public static int ride(ServerPlayer p, int x, int z) {
        if (!CCConfig.RIDE.get()) { Frontier.warn(p, "ride_off"); return 0; }
        ServerLevel level = p.serverLevel();
        CaravanMaster m = caravanNear(p, NEAR);
        if (m == null) { Frontier.warn(p, "ride_nocaravan"); return 0; }
        CaravanData data = CaravanData.get(level);
        CaravanData.Stop from = origin(p, data, m);
        if (from == null) { Frontier.warn(p, "ride_nostop"); return 0; }
        CaravanData.Stop dest = null;
        for (CaravanData.Stop s : reachable(data, from.pos)) if (s.pos.getX() == x && s.pos.getZ() == z) dest = s;
        if (dest == null) { Frontier.warn(p, "ride_bad"); return 0; }
        long now = level.getGameTime();
        long[] pass = passes(data, p.getUUID(), now);
        boolean known = escorted(data, p.getUUID(), dest.pos);
        boolean free = !known && pass[0] > 0;
        int fare = known || free ? 0 : fare(from.pos, dest.pos);
        if (Villages.count(p, Items.EMERALD) < fare) { Frontier.warn(p, "ride_pay", fare); return 0; }
        int tx = dest.pos.getX() + 2, tz = dest.pos.getZ();
        level.getChunk(tx >> 4, tz >> 4);
        int ty = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, tx, tz);
        if (ty <= level.getMinBuildHeight()) { Frontier.warn(p, "ride_bad"); return 0; }
        if (free) setPasses(data, p.getUUID(), pass[0] - 1, pass[1]);
        else Villages.take(p, Items.EMERALD, fare);
        STINTS.remove(p.getUUID());
        p.connection.teleport(tx + 0.5, ty, tz + 0.5, p.getYRot(), p.getXRot());
        if (known) Frontier.say(p, "ride_ok_known", dest.displayName());
        else if (free) Frontier.say(p, "ride_ok_free", dest.displayName(), pass[0] - 1);
        else Frontier.say(p, "ride_ok", dest.displayName(), fare);
        return 1;
    }

    // ---------------------------------------------------------------- guard duty

    public static int guard(ServerPlayer p) {
        if (!CCConfig.GUARD.get()) { Frontier.warn(p, "guard_off"); return 0; }
        CaravanMaster m = caravanNear(p, NEAR);
        if (m == null) { Frontier.warn(p, "ride_nocaravan"); return 0; }
        if (STINTS.containsKey(p.getUUID())) { Frontier.warn(p, "guard_have"); return 0; }
        if (m.state() != CaravanMaster.State.TRAVELING || m.target() == null) { Frontier.warn(p, "guard_notravel"); return 0; }
        for (Stint s : STINTS.values()) if (s.caravan.equals(m.getUUID())) { Frontier.warn(p, "guard_taken"); return 0; }
        STINTS.put(p.getUUID(), new Stint(m.getUUID(), m.target(), m.blockPosition()));
        CaravanData.Stop dest = CaravanData.get(p.serverLevel()).stop(m.target());
        Frontier.say(p, "guard_ok", dest != null ? dest.displayName() : Component.literal("?"), (int) ESCORT);
        return 1;
    }

    public static void tick(ServerLevel level) {
        if (STINTS.isEmpty() || level.getGameTime() % 20 != 0) return;
        Iterator<Map.Entry<UUID, Stint>> it = STINTS.entrySet().iterator();
        while (it.hasNext()) {
            Map.Entry<UUID, Stint> en = it.next();
            ServerPlayer p = level.getServer().getPlayerList().getPlayer(en.getKey());
            if (p == null) { it.remove(); continue; }
            if (p.serverLevel() != level) continue;
            Stint st = en.getValue();
            Entity e = level.getEntity(st.caravan);
            CaravanMaster m = e instanceof CaravanMaster cm && cm.isAlive() ? cm : null;
            boolean near = m != null && m.distanceToSqr(p) <= ESCORT * ESCORT;
            if (near && m.state() == CaravanMaster.State.HALTED && st.dest.equals(m.target())) {
                reward(p, st);
                it.remove();
                continue;
            }
            if (m == null && e != null) { Frontier.warn(p, "guard_lost"); it.remove(); continue; }
            st.away = near ? 0 : st.away + 20;
            if (st.away >= AWAY_LIMIT) { Frontier.warn(p, "guard_left"); it.remove(); }
        }
    }

    private static void reward(ServerPlayer p, Stint st) {
        double d = Math.sqrt(st.from.distSqr(st.dest));
        int wage = (int) Math.max(2, Math.min(16, 2 + d / 120));
        int xp = (int) Math.max(4, Math.min(20, 4 + d / 150));
        Villages.give(p, new ItemStack(Items.EMERALD, wage));
        CaravanData.get(p.serverLevel()).addXp(p, xp, "reason.chroniclecaravans.guard");
        CaravanData.Stop town = CaravanData.get(p.serverLevel()).stop(st.dest);
        if (town != null) {
            addEscorted(CaravanData.get(p.serverLevel()), p.getUUID(), st.dest);
            Frontier.say(p, "guard_unlock", town.displayName());
        }
        int days = CCConfig.PASS_DAYS.get();
        if (days > 0) {
            CaravanData data = CaravanData.get(p.serverLevel());
            long now = p.serverLevel().getGameTime();
            long[] have = passes(data, p.getUUID(), now);
            int add = (int) Math.max(1, Math.min(3, d / 500));
            setPasses(data, p.getUUID(), Math.min(10, have[0] + add), now + days * 24000L);
            Frontier.say(p, "guard_done_pass", wage, xp, add, days);
            return;
        }
        Frontier.say(p, "guard_done", wage, xp);
    }
}
