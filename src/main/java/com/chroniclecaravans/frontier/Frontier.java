package com.chroniclecaravans.frontier;

import com.chroniclecaravans.CCConfig;
import com.chroniclecaravans.ChronicleCaravans;
import com.chroniclecaravans.frontier.Villages.Village;
import com.chroniclecaravans.platform.Compat;
import com.chroniclecaravans.world.CaravanData;
import com.chroniclecaravans.world.VillageType;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.AgeableMob;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.inventory.MerchantMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.event.server.ServerStartedEvent;

/**
 * The frontier rules: village bells set the profession of a village, villagers only trade and breed near their
 * bell, bells are unbreakable (Founder Bells found villages), and claimed villages pay their owners.
 * Everything is configured in chroniclecaravans-common.toml and depends on no other mod.
 */
@EventBusSubscriber(modid = ChronicleCaravans.MODID)
public final class Frontier {
    private Frontier() {}

    public static final String FOUNDER_TAG = "cc_founder";

    // ---------------------------------------------------------------- messages and items

    public static void say(ServerPlayer p, String key, Object... args) {
        p.sendSystemMessage(Component.translatable("msg.chroniclecaravans." + key, args).withStyle(ChatFormatting.GOLD));
    }

    public static void warn(ServerPlayer p, String key, Object... args) {
        p.sendSystemMessage(Component.translatable("msg.chroniclecaravans." + key, args).withStyle(ChatFormatting.RED));
    }

    public static ItemStack founderBell() {
        ItemStack s = new ItemStack(Items.BELL);
        CompoundTag t = new CompoundTag();
        t.putBoolean(FOUNDER_TAG, true);
        Compat.setData(s, t);
        Compat.setName(s, Component.translatable("item.chroniclecaravans.founder_bell").withStyle(ChatFormatting.GOLD));
        Compat.setLore(s, List.of(Component.translatable("item.chroniclecaravans.founder_bell.lore").withStyle(ChatFormatting.GRAY)));
        return s;
    }

    public static boolean isFounder(ItemStack s) {
        if (s == null || s.isEmpty()) return false;
        CompoundTag d = Compat.data(s);
        return d != null && d.contains(FOUNDER_TAG);
    }

    private static boolean creativeOp(ServerPlayer p) {
        return p.isCreative() && Compat.isOp(p);
    }

    public static Component typeName(VillageType t) {
        return Component.translatable("village.chroniclecaravans.type." + t.key());
    }

    // ---------------------------------------------------------------- bells

    @SubscribeEvent
    public static void onBellUse(PlayerInteractEvent.RightClickBlock e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || !(e.getLevel() instanceof ServerLevel level)) return;
        if (e.getHand() != InteractionHand.MAIN_HAND) return;
        BlockPos pos = e.getPos();
        if (!level.getBlockState(pos).is(Blocks.BELL)) return;
        CaravanData data = CaravanData.get(level);
        String dim = Villages.dimOf(level);
        List<Village> list = Villages.all(data);
        Village v = Villages.at(list, dim, pos);
        String me = Villages.ownerKey(p);
        VillageType type = Villages.typeOf(level, data, pos);

        // ringing the bell with an emerald block in hand calls a caravan to the village
        if (p.getMainHandItem().is(Items.EMERALD_BLOCK) && !p.isShiftKeyDown()) {
            CaravanData.Stop st = data.nearestStop(pos, 48, null);
            if (st == null && CCConfig.VILLAGE_STOPS.get()) st = data.addVillage(pos, level.getGameTime() + 20);
            if (st != null) com.chroniclecaravans.block.MilestoneBlock.hire(p.getMainHandItem(), level, st.pos, p);
            e.setCanceled(true);
            e.setCancellationResult(InteractionResult.SUCCESS);
            return;
        }
        if (p.isShiftKeyDown()) {
            if (v != null) {
                say(p, v.owner.equals(me) ? "village_yours" : "village_taken", v.ownerName);
            } else {
                claim(level, data, list, p, pos, type);
            }
            e.setCanceled(true);
            e.setCancellationResult(InteractionResult.SUCCESS);
            return;
        }
        if (CCConfig.MENUS.get()) {
            Hub.open(p, pos, true);
            e.setCanceled(true);
            e.setCancellationResult(InteractionResult.SUCCESS);
            return;
        }
        if (v == null) {
            p.displayClientMessage(Component.translatable("msg.chroniclecaravans.bell_type", typeName(type)).withStyle(ChatFormatting.GOLD), true);
            return;                                                // rings as usual
        }
        if (!v.owner.equals(me)) {
            warn(p, "village_taken", v.ownerName);
            return;
        }
        collect(level, data, list, v, p);
        e.setCanceled(true);
        e.setCancellationResult(InteractionResult.SUCCESS);
    }

    static void claim(ServerLevel level, CaravanData data, List<Village> list, ServerPlayer p, BlockPos pos, VillageType type) {
        String me = Villages.ownerKey(p);
        List<Village> mine = Villages.ownedBy(list, me);
        int max = Villages.maxVillages(Villages.rank(data, p));
        if (mine.size() >= max) { warn(p, "claim_max", max); return; }
        String dim = Villages.dimOf(level);
        for (Village o : mine) {
            if (o.dim.equals(dim) && Math.abs(o.pos.getX() - pos.getX()) + Math.abs(o.pos.getZ() - pos.getZ()) < Villages.MIN_SPACING) { warn(p, "claim_spacing", Villages.MIN_SPACING); return; }
        }
        int pop = Villages.villagersNear(level, pos);
        if (pop < Villages.MIN_VILLAGERS) { warn(p, "claim_pop", Villages.MIN_VILLAGERS); return; }
        int cost = CCConfig.CLAIM_COST.get() * (mine.size() + 1);
        if (Villages.count(p, Items.EMERALD) < cost) { warn(p, "claim_cost", cost); return; }
        Villages.take(p, Items.EMERALD, cost);
        Village v = new Village();
        v.dim = dim;
        v.pos = pos.immutable();
        v.owner = me;
        v.ownerName = Villages.ownerName(p);
        v.last = level.getGameTime();
        v.pop = pop;
        v.type = type;
        list.add(v);
        Villages.save(data, list);
        int tier = Villages.tierOf(Villages.network(Villages.ownedBy(list, me), v).size());
        say(p, "claimed", typeName(type), mine.size() + 1, max, tier);
        data.addXp(p, 10, "reason.chroniclecaravans.village_claim");
    }

    static void collect(ServerLevel level, CaravanData data, List<Village> list, Village v, ServerPlayer p) {
        if (p.isShiftKeyDown()) return;
        long now = level.getGameTime();
        int periods = (int) Math.min(Villages.MAX_PERIODS, (now - v.last) / Villages.PERIOD);
        if (!CCConfig.VILLAGE_INCOME.get()) { say(p, "collect_off"); return; }
        if (periods < 1) { say(p, "collect_none"); return; }
        v.pop = Math.max(Villages.villagersNear(level, v.pos), 0);
        int def = Villages.defendersNear(level, v.pos);
        List<Village> mine = Villages.ownedBy(list, v.owner);
        for (Village o : mine) if (o.type == null) o.type = Villages.typeOf(level, data, o.pos);
        double perPeriod = Villages.rate(level, data, mine, v, def, p);
        double pay = perPeriod * periods;
        ItemStack goods = Villages.goods(v.type, v.pop, periods);
        // bandit raid: the longer you stay away, the likelier; defenders cut both the chance and the loss
        double hours = periods / 6.0;
        double chance = 1 - Math.pow(1 - CCConfig.RAID_CHANCE.get() * (v.type == VillageType.MILITARY ? 0.5 : 1.0), hours);
        chance *= Math.max(0.1, 1 - 0.15 * def);
        boolean raided = CCConfig.RAID_CHANCE.get() > 0 && level.getRandom().nextDouble() < chance;
        if (raided) {
            double loss = 0.4 * Math.max(0.2, 1 - 0.10 * def);
            pay *= 1 - loss;
            if (!goods.isEmpty()) goods.setCount(Math.max(0, (int) (goods.getCount() * (1 - loss))));
        }
        int emeralds = (int) Math.floor(pay);
        v.last = now;
        Villages.save(data, list);
        while (emeralds > 0) {
            int n = Math.min(emeralds, 64);
            Villages.give(p, new ItemStack(Items.EMERALD, n));
            emeralds -= n;
        }
        if (!goods.isEmpty()) Villages.give(p, goods);
        int tier = Villages.tierOf(Villages.network(mine, v).size());
        if (raided) warn(p, "collect_raided", (int) Math.floor(pay), tier);
        else say(p, "collect", (int) Math.floor(pay), tier);
        if (!raided) data.addXp(p, Math.max(1, tier), "reason.chroniclecaravans.village");
    }

    @SubscribeEvent
    public static void onBreak(BlockEvent.BreakEvent e) {
        if (!(e.getPlayer() instanceof ServerPlayer p) || !(e.getLevel() instanceof ServerLevel level)) return;
        BlockPos pos = e.getPos();
        CaravanData data = CaravanData.get(level);
        String dim = Villages.dimOf(level);
        String me = Villages.ownerKey(p);
        boolean op = creativeOp(p);
        if (e.getState().is(Blocks.BELL) && CCConfig.BELL_UNBREAKABLE.get() && !op) {
            String founder = Villages.founderOwner(data, dim, pos);
            if (founder != null && founder.equals(me)) {                      // your own Founder Bell: pick it up
                Villages.founderRemove(data, dim, pos);
                List<Village> list = Villages.all(data);
                Village v = Villages.at(list, dim, pos);
                if (v != null) { list.remove(v); Villages.save(data, list); }
                Villages.give(p, founderBell());
                level.setBlock(pos, Blocks.AIR.defaultBlockState(), 3);          // no second, ordinary bell
                say(p, "founder_taken");
                e.setCanceled(true);
                return;
            }
            warn(p, founder != null ? "bell_other" : "bell_unbreakable");
            e.setCanceled(true);
            return;
        }
        if (CCConfig.PROTECT_RADIUS.get() > 0 && !Compat.isOp(p)) {
            Village v = Villages.near(Villages.all(data), dim, pos.getX() + 0.5, pos.getZ() + 0.5, CCConfig.PROTECT_RADIUS.get());
            if (v != null && !v.owner.equals(me)) {
                warn(p, "protected", v.ownerName);
                e.setCanceled(true);
            }
        }
    }

    @SubscribeEvent
    public static void onPlace(BlockEvent.EntityPlaceEvent e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || !(e.getLevel() instanceof ServerLevel level)) return;
        BlockPos pos = e.getPos();
        CaravanData data = CaravanData.get(level);
        String dim = Villages.dimOf(level);
        if (e.getPlacedBlock().is(Blocks.BELL) && CCConfig.BELL_UNBREAKABLE.get()) {
            boolean founder = isFounder(p.getMainHandItem()) || isFounder(p.getOffhandItem());
            if (!founder) {
                if (creativeOp(p)) return;
                warn(p, "bell_place");
                e.setCanceled(true);
                return;
            }
            Villages.founderAdd(data, dim, pos, Villages.ownerKey(p));
            VillageType ft = Villages.typeOf(level, data, pos);
            say(p, "founded", typeName(ft));
            for (int i = 0; i < CCConfig.FOUNDER_SETTLERS.get(); i++) Villages.spawnSettler(level, pos, ft, i * 0.7 - 0.7);
            if (CCConfig.FOUNDER_SETTLERS.get() > 0) say(p, "settlers", CCConfig.FOUNDER_SETTLERS.get());
            return;
        }
        if (CCConfig.PROTECT_RADIUS.get() > 0 && !Compat.isOp(p)) {
            Village v = Villages.near(Villages.all(data), dim, pos.getX() + 0.5, pos.getZ() + 0.5, CCConfig.PROTECT_RADIUS.get());
            if (v != null && !v.owner.equals(Villages.ownerKey(p))) {
                warn(p, "protected", v.ownerName);
                e.setCanceled(true);
            }
        }
    }

    // ---------------------------------------------------------------- villagers

    private static final Map<UUID, long[]> BELL_CACHE = new HashMap<>();

    /** The bell a villager calls home: its brain's meeting point, else the nearest bell (cached for five minutes). */
    public static BlockPos bellOf(ServerLevel level, Villager v) {
        try {
            var m = v.getBrain().getMemory(MemoryModuleType.MEETING_POINT);
            if (m.isPresent() && m.get().dimension() == level.dimension()) return m.get().pos();
        } catch (RuntimeException ignored) {
            // fall through to the scan
        }
        long now = level.getGameTime();
        long[] c = BELL_CACHE.get(v.getUUID());
        if (c != null && now - c[0] < 6000) return c[4] == 0 ? null : new BlockPos((int) c[1], (int) c[2], (int) c[3]);
        BlockPos b = findBell(level, v.blockPosition(), 56, 12);
        BELL_CACHE.put(v.getUUID(), b == null ? new long[] {now, 0, 0, 0, 0} : new long[] {now, b.getX(), b.getY(), b.getZ(), 1});
        if (BELL_CACHE.size() > 4000) BELL_CACHE.clear();
        return b;
    }

    /** The nearest bell within r blocks (horizontal) and vr (vertical), or null. Only loaded chunks are looked at. */
    public static BlockPos findBell(ServerLevel level, BlockPos c, int r, int vr) {
        BlockPos.MutableBlockPos mp = new BlockPos.MutableBlockPos();
        BlockPos best = null;
        long bd = Long.MAX_VALUE;
        for (int x = c.getX() - r; x <= c.getX() + r; x++) {
            for (int z = c.getZ() - r; z <= c.getZ() + r; z++) {
                mp.set(x, c.getY(), z);
                if (!level.hasChunkAt(mp)) continue;
                for (int y = c.getY() - vr; y <= c.getY() + vr; y++) {
                    mp.set(x, y, z);
                    if (!level.getBlockState(mp).is(Blocks.BELL)) continue;
                    long d = (long) (x - c.getX()) * (x - c.getX()) + (long) (z - c.getZ()) * (z - c.getZ());
                    if (d < bd) { bd = d; best = mp.immutable(); }
                }
            }
        }
        return best;
    }

    /** 0 = may trade, 1 = no bell at all, 2 = too far from its bell. */
    public static int tradeBlock(ServerLevel level, Villager v) {
        BlockPos b = bellOf(level, v);
        if (b == null) return 1;
        double dx = v.getX() - (b.getX() + 0.5), dz = v.getZ() - (b.getZ() + 0.5);
        return Math.sqrt(dx * dx + dz * dz) > CCConfig.TRADE_RADIUS.get() ? 2 : 0;
    }

    /** Adult villagers near players take the jobs of their village: unemployed ones at once, wrong ones until they gain experience. */
    private static void enforceJobs(ServerLevel level) {
        CaravanData data = CaravanData.get(level);
        java.util.Set<UUID> seen = new java.util.HashSet<>();
        for (ServerPlayer p : level.players()) {
            for (Villager v : level.getEntitiesOfClass(Villager.class, p.getBoundingBox().inflate(48))) {
                if (v.isBaby() || !seen.add(v.getUUID())) continue;
                String job = net.minecraft.core.registries.BuiltInRegistries.VILLAGER_PROFESSION.getKey(v.getVillagerData().getProfession()).getPath();
                if (job.equals("nitwit")) continue;
                BlockPos bell = bellOf(level, v);
                if (bell == null) continue;
                VillageType type = Villages.typeOf(level, data, bell);
                String[] allowed = Villages.jobsFor(type);
                if (allowed == null || java.util.Arrays.asList(allowed).contains(job)) continue;
                if (job.equals("none") || v.getVillagerXp() == 0) Villages.assignJob(v, type, level.getRandom());
            }
        }
    }

    public static void tick(ServerLevel level) {
        long now = level.getGameTime();
        Caravanserai.tick(level);
        if (now % 6000 == 0 && CCConfig.FOUNDER_SETTLERS.get() > 0) {
            CaravanData data = CaravanData.get(level);
            for (BlockPos bell : Villages.founders(data, Villages.dimOf(level))) {
                if (!level.isLoaded(bell) || !level.getBlockState(bell).is(Blocks.BELL)) continue;
                if (Villages.villagersNear(level, bell) < CCConfig.FOUNDER_SETTLERS.get()) Villages.spawnSettler(level, bell, Villages.typeOf(level, data, bell), 0);
            }
        }
        if (CCConfig.VILLAGE_JOBS.get() && now % 20 == 0) enforceJobs(level);
        if (!CCConfig.CAP_TRADING.get() || now % 10 != 0) return;
        for (ServerPlayer p : level.players()) {
            if (!(p.containerMenu instanceof MerchantMenu)) continue;
            for (Villager v : level.getEntitiesOfClass(Villager.class, p.getBoundingBox().inflate(8), x -> p.equals(x.getTradingPlayer()))) {
                int block = tradeBlock(level, v);
                if (block == 0) continue;
                p.closeContainer();
                warn(p, block == 1 ? "trade_nobell" : "trade_far", CCConfig.TRADE_RADIUS.get());
                break;
            }
        }
    }

    @SubscribeEvent
    public static void onJoin(EntityJoinLevelEvent e) {
        if (!CCConfig.CAP_BREEDING.get() || e.loadedFromDisk() || !(e.getLevel() instanceof ServerLevel level)) return;
        if (!(e.getEntity() instanceof Villager v) || v.getAge() > -23000) return;      // not a newborn
        if (findBell(level, v.blockPosition(), CCConfig.BREED_RADIUS.get(), 12) == null) {
            ChronicleCaravans.LOG.info("Newborn villager at {} cancelled: no village bell within {} blocks", v.blockPosition(), CCConfig.BREED_RADIUS.get());
            e.setCanceled(true);
        }
    }

    @SubscribeEvent
    public static void onServerStarted(ServerStartedEvent e) {
        if (CCConfig.DISABLE_TRADER.get()) e.getServer().getGameRules().getRule(GameRules.RULE_DO_TRADER_SPAWNING).set(false, e.getServer());
    }
}
