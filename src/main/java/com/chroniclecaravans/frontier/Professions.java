package com.chroniclecaravans.frontier;

import com.chroniclecaravans.CCConfig;
import com.chroniclecaravans.ChronicleCaravans;
import com.chroniclecaravans.platform.Nbt;
import com.chroniclecaravans.world.CaravanData;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import net.minecraft.ChatFormatting;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;

/**
 * Professions: what a player does for a living. They pay villages better, give the Hero of the Village discount
 * from villagers of their trade, and come with a starter kit. Stored by player, no stages or other mods needed.
 */
@EventBusSubscriber(modid = ChronicleCaravans.MODID)
public final class Professions {
    private Professions() {}

    public enum Prof {
        FARMER(16, new String[] {"farmer", "shepherd", "butcher"}),
        HUNTER(16, new String[] {"fletcher", "leatherworker", "butcher"}),
        MINER(16, new String[] {"mason", "toolsmith"}),
        MILITARY(20, new String[] {"armorer", "weaponsmith"}),
        MERCHANT(24, new String[] {}),
        SEAFARER(16, new String[] {"fisherman", "cartographer"}),
        OUTLAW(12, new String[] {});

        public final int starterEmeralds;
        public final String[] jobs;

        Prof(int starterEmeralds, String[] jobs) {
            this.starterEmeralds = starterEmeralds;
            this.jobs = jobs;
        }

        public String key() {
            return name().toLowerCase(Locale.ROOT);
        }

        public Component title() {
            return Component.translatable("profession.chroniclecaravans." + key());
        }

        public static Prof byKey(String s) {
            for (Prof p : values()) if (p.key().equals(s)) return p;
            return null;
        }
    }

    // ---------------------------------------------------------------- storage

    public static List<Prof> of(CaravanData data, UUID player) {
        List<Prof> out = new ArrayList<>();
        String s = Nbt.getString(data.frontier().getCompound("Professions"), player.toString());
        if (!s.isEmpty()) for (String k : s.split(",")) { Prof p = Prof.byKey(k); if (p != null) out.add(p); }
        return out;
    }

    public static void set(CaravanData data, UUID player, List<Prof> list) {
        CompoundTag all = data.frontier().getCompound("Professions");
        StringBuilder sb = new StringBuilder();
        for (Prof p : list) sb.append(sb.length() > 0 ? "," : "").append(p.key());
        all.putString(player.toString(), sb.toString());
        data.frontier().put("Professions", all);
        data.setDirty();
    }

    public static boolean has(CaravanData data, UUID player, Prof p) {
        return of(data, player).contains(p);
    }

    // ---------------------------------------------------------------- effects

    /** What a profession multiplies the pay of a village by, at a trade tier. The best of a player's professions counts. */
    public static double incomeMult(List<Prof> profs, int tier) {
        double m = 1;
        for (Prof p : profs) {
            double v = switch (p) {
                case MERCHANT -> 1.75 + 0.25 * (tier - 1);
                case SEAFARER -> 1.5;
                case FARMER, MINER, HUNTER -> 1.25;
                case MILITARY -> 1.0;
                case OUTLAW -> 0.5;
            };
            m = Math.max(m, v);
        }
        if (m == 1 && profs.size() == 1 && profs.get(0) == Prof.OUTLAW) m = 0.5;
        return m;
    }

    private static final java.util.Map<Prof, Object[]> KITS = new java.util.EnumMap<>(Prof.class);
    static {
        KITS.put(Prof.FARMER, new Object[] {Items.WOODEN_HOE, 1, Items.BREAD, 8, Items.WHEAT_SEEDS, 16, Items.CARROT, 8});
        KITS.put(Prof.HUNTER, new Object[] {Items.BOW, 1, Items.ARROW, 32, Items.COOKED_BEEF, 8});
        KITS.put(Prof.MINER, new Object[] {Items.STONE_PICKAXE, 1, Items.TORCH, 32, Items.BREAD, 8});
        KITS.put(Prof.MILITARY, new Object[] {Items.SHIELD, 1, Items.STONE_SWORD, 1, Items.COOKED_MUTTON, 8});
        KITS.put(Prof.MERCHANT, new Object[] {Items.BOOK, 4, Items.PAPER, 16, Items.BREAD, 8});
        KITS.put(Prof.SEAFARER, new Object[] {Items.FISHING_ROD, 1, Items.OAK_BOAT, 1, Items.COOKED_SALMON, 8, Items.STRING, 8});
        KITS.put(Prof.OUTLAW, new Object[] {Items.CROSSBOW, 1, Items.ARROW, 16, Items.FLINT_AND_STEEL, 1, Items.COOKED_RABBIT, 8});
    }

    /** Given once per player and profession. */
    private static void starterKit(CaravanData data, ServerPlayer p, Prof prof) {
        if (!CCConfig.STARTER_KITS.get()) return;
        CompoundTag all = data.frontier().getCompound("Kits");
        String key = p.getUUID().toString();
        String given = Nbt.getString(all, key);
        if (java.util.Arrays.asList(given.split(",")).contains(prof.key())) return;
        all.putString(key, given.isEmpty() ? prof.key() : given + "," + prof.key());
        data.frontier().put("Kits", all);
        data.setDirty();
        Object[] kit = KITS.get(prof);
        for (int i = 0; i < kit.length; i += 2) Villages.give(p, new ItemStack((Item) kit[i], (Integer) kit[i + 1]));
        for (int left = prof.starterEmeralds; left > 0; left -= 64) Villages.give(p, new ItemStack(Items.EMERALD, Math.min(64, left)));
        Frontier.say(p, "kit", prof.title(), prof.starterEmeralds);
    }

    /** A villager of your own trade gives you the Hero of the Village discount (merchants: from every villager). */
    @SubscribeEvent
    public static void onVillagerUse(PlayerInteractEvent.EntityInteract e) {
        if (!CCConfig.PROFESSION_DISCOUNT.get() || !(e.getEntity() instanceof ServerPlayer p) || !(e.getTarget() instanceof Villager v)) return;
        if (e.getHand() != net.minecraft.world.InteractionHand.MAIN_HAND) return;
        List<Prof> profs = of(CaravanData.get(p.serverLevel()), p.getUUID());
        if (profs.isEmpty()) return;
        String job = BuiltInRegistries.VILLAGER_PROFESSION.getKey(v.getVillagerData().getProfession()).getPath();
        if (job.equals("none") || job.equals("nitwit")) return;
        boolean match = profs.contains(Prof.MERCHANT);
        for (Prof pr : profs) for (String j : pr.jobs) if (j.equals(job)) match = true;
        if (match) p.addEffect(new MobEffectInstance(MobEffects.HERO_OF_THE_VILLAGE, 100, 0, false, false));
    }

    // ---------------------------------------------------------------- choosing

    public static void menu(ServerPlayer p) {
        CaravanData data = CaravanData.get(p.serverLevel());
        List<Prof> held = of(data, p.getUUID());
        int max = CCConfig.MAX_PROFESSIONS.get();
        p.sendSystemMessage(Component.translatable("msg.chroniclecaravans.prof_head", held.size(), max).withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD));
        if (!held.isEmpty()) {
            MutableComponent line = Component.translatable("msg.chroniclecaravans.prof_yours").withStyle(ChatFormatting.GRAY);
            for (Prof h : held) line.append(h.title().copy().withStyle(ChatFormatting.WHITE)).append(" ");
            p.sendSystemMessage(line);
        }
        if (held.size() < max) {
            MutableComponent line = Component.translatable("msg.chroniclecaravans.prof_join").withStyle(ChatFormatting.WHITE);
            for (Prof o : Prof.values()) {
                if (held.contains(o)) continue;
                line.append(click(o, "/profession join " + o.key(), ChatFormatting.GREEN));
            }
            p.sendSystemMessage(line);
        }
        if (!held.isEmpty()) {
            for (Prof h : held) {
                MutableComponent line = Component.translatable("msg.chroniclecaravans.prof_swap", h.title(), CCConfig.SWAP_COST.get()).withStyle(ChatFormatting.WHITE);
                for (Prof o : Prof.values()) {
                    if (held.contains(o)) continue;
                    line.append(click(o, "/profession swap " + h.key() + " " + o.key(), ChatFormatting.YELLOW));
                }
                p.sendSystemMessage(line);
            }
        }
    }

    private static Component click(Prof o, String cmd, ChatFormatting color) {
        return Component.literal("[").append(o.title()).append("] ").withStyle(s -> s.withColor(color).withClickEvent(new ClickEvent(ClickEvent.Action.RUN_COMMAND, cmd)));
    }

    public static int join(ServerPlayer p, Prof prof) {
        CaravanData data = CaravanData.get(p.serverLevel());
        List<Prof> held = of(data, p.getUUID());
        if (held.contains(prof)) { Frontier.warn(p, "prof_have", prof.title()); return 0; }
        if (held.size() >= CCConfig.MAX_PROFESSIONS.get()) { Frontier.warn(p, "prof_full", CCConfig.MAX_PROFESSIONS.get()); return 0; }
        held.add(prof);
        set(data, p.getUUID(), held);
        Frontier.say(p, "prof_joined", prof.title());
        starterKit(data, p, prof);
        return 1;
    }

    public static int swap(ServerPlayer p, Prof old, Prof now) {
        CaravanData data = CaravanData.get(p.serverLevel());
        List<Prof> held = of(data, p.getUUID());
        if (!held.contains(old)) { Frontier.warn(p, "prof_not", old.title()); return 0; }
        if (held.contains(now)) { Frontier.warn(p, "prof_have", now.title()); return 0; }
        int cost = CCConfig.SWAP_COST.get();
        if (Villages.count(p, Items.EMERALD) < cost) { Frontier.warn(p, "prof_swap_cost", cost); return 0; }
        Villages.take(p, Items.EMERALD, cost);
        held.set(held.indexOf(old), now);
        set(data, p.getUUID(), held);
        Frontier.say(p, "prof_swapped", old.title(), now.title());
        starterKit(data, p, now);
        return 1;
    }

    public static void reset(ServerPlayer p) {
        set(CaravanData.get(p.serverLevel()), p.getUUID(), new ArrayList<>());
        Frontier.say(p, "prof_reset");
    }
}
