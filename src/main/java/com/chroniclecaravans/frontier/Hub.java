package com.chroniclecaravans.frontier;

import com.chroniclecaravans.CCConfig;
import com.chroniclecaravans.Guild;
import com.chroniclecaravans.frontier.Professions.Prof;
import com.chroniclecaravans.frontier.Villages.Village;
import com.chroniclecaravans.platform.Compat;
import com.chroniclecaravans.world.CaravanData;
import com.chroniclecaravans.world.CaravanSpawner;
import com.chroniclecaravans.world.VillageType;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Consumer;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/**
 * The menus of the mod: right-click a village bell or a milestone. They are ordinary chest screens filled on the
 * server, so they need nothing on the client and every action is the same code as its command.
 */
public final class Hub {
    private Hub() {}

    // ---------------------------------------------------------------- chest screens

    private static final class Menu extends ChestMenu {
        private final int grid;
        private final Map<Integer, Consumer<ServerPlayer>> actions;

        Menu(int id, Inventory inv, Container c, int rows, Map<Integer, Consumer<ServerPlayer>> actions) {
            super(rows == 3 ? MenuType.GENERIC_9x3 : MenuType.GENERIC_9x6, id, inv, c, rows);
            this.grid = rows * 9;
            this.actions = actions;
        }

        @Override
        public void clicked(int slot, int button, ClickType type, Player player) {
            if (slot >= 0 && slot < grid && type == ClickType.PICKUP && player instanceof ServerPlayer sp) {
                Consumer<ServerPlayer> a = actions.get(slot);
                if (a != null) a.accept(sp);
            }
            if (player instanceof ServerPlayer sp && sp.containerMenu == this) sendAllDataToRemote();
        }

        @Override
        public ItemStack quickMoveStack(Player player, int index) {
            return ItemStack.EMPTY;
        }

        @Override
        public boolean stillValid(Player player) {
            return true;
        }
    }

    private static final class Screen {
        final int rows;
        final Component title;
        final SimpleContainer box;
        final Map<Integer, Consumer<ServerPlayer>> acts = new HashMap<>();

        Screen(int rows, Component title) {
            this.rows = rows;
            this.title = title;
            this.box = new SimpleContainer(rows * 9);
        }

        Screen set(int slot, ItemStack stack, Consumer<ServerPlayer> action) {
            box.setItem(slot, stack);
            if (action != null) acts.put(slot, action);
            return this;
        }

        void open(ServerPlayer p) {
            ItemStack fill = icon(Items.GRAY_STAINED_GLASS_PANE, Component.literal(" "));
            for (int i = 0; i < rows * 9; i++) if (box.getItem(i).isEmpty()) box.setItem(i, fill.copy());
            p.openMenu(new SimpleMenuProvider((id, inv, pl) -> new Menu(id, inv, box, rows, acts), title));
        }
    }

    private static Component plain(Component c) {
        return c.copy().withStyle(s -> s.withItalic(false));
    }

    private static ItemStack icon(Item item, Component name, Component... lore) {
        ItemStack s = new ItemStack(item);
        Compat.setName(s, plain(name));
        if (lore.length > 0) {
            List<Component> lines = new ArrayList<>();
            for (Component l : lore) lines.add(plain(l.copy().withStyle(ChatFormatting.GRAY)));
            Compat.setLore(s, lines);
        }
        return s;
    }

    private static Component t(String key, Object... args) {
        return Component.translatable("ui.chroniclecaravans." + key, args);
    }

    private static ItemStack back(Screen s) {
        return icon(Items.ARROW, t("back"));
    }

    private static Item iconOf(VillageType t) {
        if (t == null) return Items.LANTERN;
        return switch (t) {
            case FARM -> Items.WHEAT;
            case HUNT -> Items.BOW;
            case MINE -> Items.IRON_PICKAXE;
            case MILITARY -> Items.IRON_SWORD;
            case MERCHANT -> Items.EMERALD;
            case HARBOR -> Items.FISHING_ROD;
        };
    }

    // ---------------------------------------------------------------- the hub

    /** The main menu of a village bell ({@code bell}) or a milestone. */
    public static void open(ServerPlayer p, BlockPos pos, boolean bell) {
        ServerLevel level = p.serverLevel();
        CaravanData data = CaravanData.get(level);
        List<Village> list = Villages.all(data);
        Village v = bell ? Villages.at(list, Villages.dimOf(level), pos) : null;
        VillageType type = bell ? Villages.typeOf(level, data, pos) : null;
        CaravanData.Stop stop = bell ? null : data.stop(pos);
        if (!bell && stop == null) return;
        String me = Villages.ownerKey(p);
        int rank = Villages.rank(data, p);
        Screen s = new Screen(3, bell ? t("title_bell") : t("title_stop"));

        List<Component> lore = new ArrayList<>();
        if (bell) {
            lore.add(t("info_type", Frontier.typeName(type)));
            lore.add(v == null ? t("info_unclaimed") : t("info_owner", v.ownerName));
            lore.add(t("info_rank", rank, Villages.maxVillages(rank), Villages.ownedBy(list, me).size()));
        } else {
            if (CaravanSpawner.caravanHeadingTo(level, stop.pos) != null) lore.add(t("info_incoming"));
            else lore.add(t("info_next", (int) Math.max(1, Math.round(Math.max(0, stop.nextVisit - level.getGameTime()) / 1200.0))));
            lore.add(t("info_tier", stop.tier));
            if (CCConfig.REPUTATION_ENABLED.get()) lore.add(t("info_guild", Guild.levelOf(data.xp(p.getUUID()))));
        }
        s.set(10, icon(bell ? Items.BELL : Items.LANTERN, bell ? t("info_bell") : stop.displayName(), lore.toArray(new Component[0])), null);

        if (bell && v == null) {
            int cost = CCConfig.CLAIM_COST.get() * (Villages.ownedBy(list, me).size() + 1);
            s.set(11, icon(Items.EMERALD, t("claim"), t("claim_cost", cost), t("claim_need", Villages.MIN_VILLAGERS)),
                    pl -> { Frontier.claim(level, data, list, pl, pos, type); open(pl, pos, true); });
        } else if (bell && v.owner.equals(me)) {
            int periods = (int) Math.min(Villages.MAX_PERIODS, (level.getGameTime() - v.last) / Villages.PERIOD);
            s.set(11, icon(Items.GOLD_INGOT, t("collect"), t("collect_ready", periods, Villages.MAX_PERIODS)),
                    pl -> { Frontier.collect(level, data, list, v, pl); open(pl, pos, true); });
        } else if (bell) {
            s.set(11, icon(Items.BARRIER, t("taken"), t("info_owner", v.ownerName)), null);
        } else {
            s.set(11, icon(Items.BOOK, t("guild"), t("info_guild", Guild.levelOf(data.xp(p.getUUID())))), null);
        }

        s.set(12, icon(Items.EMERALD_BLOCK, t("call"), t("call_lore")), pl -> {
            ItemStack block = null;
            for (ItemStack st : pl.getInventory().items) if (st.is(Items.EMERALD_BLOCK)) { block = st; break; }
            if (block == null) { Frontier.warn(pl, "hub_need_block"); return; }
            CaravanData.Stop target = bell ? data.nearestStop(pos, 48, null) : data.stop(pos);
            if (target == null && bell && CCConfig.VILLAGE_STOPS.get()) target = data.addVillage(pos, level.getGameTime() + 20);
            pl.closeContainer();
            if (target != null) com.chroniclecaravans.block.MilestoneBlock.hire(block, level, target.pos, pl);
        });
        s.set(13, icon(Items.ENDER_PEARL, t("travel"), t("travel_lore")), pl -> travel(pl, pos, bell));
        s.set(14, icon(Items.ENCHANTED_BOOK, t("books"), t("books_lore")), pl -> books(pl, pos, bell));
        s.set(15, icon(Items.IRON_PICKAXE, t("profs"), t("profs_lore")), pl -> profs(pl, pos, bell));
        s.set(16, icon(Items.WHITE_BANNER, t("party"), t("party_lore")), pl -> party(pl, pos, bell));
        s.set(22, icon(Items.WRITTEN_BOOK, t("handbook"), t("handbook_lore")), pl -> { Villages.give(pl, Handbook.book()); pl.closeContainer(); });
        s.set(26, icon(Items.BARRIER, t("close")), ServerPlayer::closeContainer);
        s.open(p);
    }

    // ---------------------------------------------------------------- travel

    private static void travel(ServerPlayer p, BlockPos pos, boolean bell) {
        Screen s = new Screen(6, t("title_travel"));
        List<Caravanserai.Dest> dests = Caravanserai.destinations(p);
        if (dests == null) {
            s.set(22, icon(Items.BARRIER, t("no_caravan"), t("no_caravan_lore")), null);
        } else if (dests.isEmpty()) {
            s.set(22, icon(Items.BARRIER, t("no_links"), t("no_links_lore")), null);
        }
        if (dests != null) {
            ServerLevel level = p.serverLevel();
            CaravanData data = CaravanData.get(level);
            for (int i = 0; i < Math.min(45, dests.size()); i++) {
                Caravanserai.Dest d = dests.get(i);
                CaravanData.Stop st = d.stop();
                VillageType vt = st.village ? Villages.typeOf(level, data, st.pos) : null;
                Component price = d.kind() == 2 ? t("fare_forever") : d.kind() == 1 ? t("fare_pass") : t("fare", d.fare());
                int dist = (int) Math.sqrt(st.pos.distSqr(p.blockPosition()));
                int x = st.pos.getX(), z = st.pos.getZ();
                s.set(i, icon(iconOf(vt), st.displayName(), price, t("dist", dist)), pl -> { pl.closeContainer(); Caravanserai.ride(pl, x, z); });
            }
            long passes = Caravanserai.passCount(p);
            if (passes > 0) s.set(45, icon(Items.PAPER, t("passes", passes)), null);
            s.set(49, icon(Items.IRON_SWORD, t("guard"), t("guard_lore")), pl -> { pl.closeContainer(); Caravanserai.guard(pl); });
        }
        s.set(53, back(s), pl -> open(pl, pos, bell));
        s.open(p);
    }

    // ---------------------------------------------------------------- books

    private static void books(ServerPlayer p, BlockPos pos, boolean bell) {
        Screen s = new Screen(6, t("title_books"));
        int i = 0;
        for (Catalog.Entry e : Catalog.BOOKS) {
            String key = e.key();
            s.set(i++, icon(Items.ENCHANTED_BOOK, Component.translatable("enchantment.minecraft." + key), t("book_shelf", e.price()), t("book_order", Catalog.orderPrice(e))),
                    pl -> { pl.closeContainer(); FrontierCommands.Orders.place(pl, key); });
        }
        s.set(45, icon(Items.PAPER, t("books_help"), t("books_help2")), null);
        s.set(53, back(s), pl -> open(pl, pos, bell));
        s.open(p);
    }

    // ---------------------------------------------------------------- professions

    private static Item iconOf(Prof pr) {
        return switch (pr) {
            case FARMER -> Items.WHEAT;
            case HUNTER -> Items.BOW;
            case MINER -> Items.IRON_PICKAXE;
            case MILITARY -> Items.IRON_SWORD;
            case MERCHANT -> Items.EMERALD;
            case SEAFARER -> Items.FISHING_ROD;
            case OUTLAW -> Items.BLACK_BANNER;
        };
    }

    private static void profs(ServerPlayer p, BlockPos pos, boolean bell) {
        CaravanData data = CaravanData.get(p.serverLevel());
        List<Prof> held = Professions.of(data, p.getUUID());
        int max = CCConfig.MAX_PROFESSIONS.get();
        Screen s = new Screen(3, t("title_profs", held.size(), max));
        int slot = 10;
        for (Prof pr : Prof.values()) {
            boolean mine = held.contains(pr);
            Component line = mine ? t("prof_yours") : held.size() < max ? t("prof_join") : t("prof_swap", CCConfig.SWAP_COST.get());
            s.set(slot++, icon(iconOf(pr), pr.title(), line), pl -> {
                if (mine) { Frontier.warn(pl, "prof_have", pr.title()); return; }
                if (Professions.of(CaravanData.get(pl.serverLevel()), pl.getUUID()).size() < max) { Professions.join(pl, pr); profs(pl, pos, bell); }
                else swap(pl, pos, bell, pr);
            });
        }
        s.set(22, back(s), pl -> open(pl, pos, bell));
        s.open(p);
    }

    private static void swap(ServerPlayer p, BlockPos pos, boolean bell, Prof now) {
        List<Prof> held = Professions.of(CaravanData.get(p.serverLevel()), p.getUUID());
        Screen s = new Screen(3, t("title_swap", now.title()));
        int slot = 11;
        for (Prof h : held) {
            s.set(slot, icon(iconOf(h), t("swap_out", h.title()), t("swap_cost", CCConfig.SWAP_COST.get())), pl -> { Professions.swap(pl, h, now); profs(pl, pos, bell); });
            slot += 2;
        }
        s.set(22, back(s), pl -> profs(pl, pos, bell));
        s.open(p);
    }

    // ---------------------------------------------------------------- party

    private static void party(ServerPlayer p, BlockPos pos, boolean bell) {
        CaravanData data = CaravanData.get(p.serverLevel());
        String name = Parties.of(data, p.getUUID());
        Screen s = new Screen(3, t("title_party"));
        if (name == null) {
            s.set(11, icon(Items.WHITE_BANNER, t("party_none"), t("party_none_lore")), null);
            s.set(13, icon(Items.EMERALD, t("party_create"), t("party_create_lore", p.getGameProfile().getName())),
                    pl -> { Parties.create(pl, pl.getGameProfile().getName()); party(pl, pos, bell); });
        } else {
            List<Component> members = new ArrayList<>();
            for (UUID u : Parties.members(data, name)) {
                ServerPlayer o = p.getServer().getPlayerList().getPlayer(u);
                members.add(Component.literal(o != null ? o.getGameProfile().getName() : u.toString().substring(0, 8)));
            }
            s.set(11, icon(Items.WHITE_BANNER, Component.literal(name), members.toArray(new Component[0])), null);
            s.set(13, icon(Items.PAPER, t("party_invite"), t("party_invite_lore")), pl -> invite(pl, pos, bell));
            s.set(15, icon(Items.BARRIER, t("party_leave")), pl -> { Parties.leave(pl); party(pl, pos, bell); });
        }
        s.set(22, back(s), pl -> open(pl, pos, bell));
        s.open(p);
    }

    private static void invite(ServerPlayer p, BlockPos pos, boolean bell) {
        CaravanData data = CaravanData.get(p.serverLevel());
        Screen s = new Screen(6, t("title_invite"));
        int i = 0;
        for (ServerPlayer o : p.getServer().getPlayerList().getPlayers()) {
            if (o == p || Parties.of(data, o.getUUID()) != null || i >= 45) continue;
            s.set(i++, icon(Items.PAPER, Component.literal(o.getGameProfile().getName())), pl -> { Parties.invite(pl, o); party(pl, pos, bell); });
        }
        s.set(53, back(s), pl -> party(pl, pos, bell));
        s.open(p);
    }
}
