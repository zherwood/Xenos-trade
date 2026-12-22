package com.chroniclecaravans.frontier;

import com.chroniclecaravans.CCConfig;
import com.chroniclecaravans.ChronicleCaravans;
import com.chroniclecaravans.frontier.Villages.Village;
import com.chroniclecaravans.platform.Compat;
import com.chroniclecaravans.world.CaravanData;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.item.Items;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.RegisterCommandsEvent;

/** /foundbell, /villages and (operators) /bellcheck. */
@EventBusSubscriber(modid = ChronicleCaravans.MODID)
public final class FrontierCommands {
    private FrontierCommands() {}

    @SubscribeEvent
    public static void register(RegisterCommandsEvent e) {
        e.getDispatcher().register(Commands.literal("foundbell").executes(FrontierCommands::foundBell));
        e.getDispatcher().register(Commands.literal("villages").executes(FrontierCommands::villages));
        e.getDispatcher().register(Commands.literal("party")
                .executes(c -> Parties.info(c.getSource().getPlayerOrException()))
                .then(Commands.literal("create").then(Commands.argument("name", com.mojang.brigadier.arguments.StringArgumentType.word())
                        .executes(c -> Parties.create(c.getSource().getPlayerOrException(), com.mojang.brigadier.arguments.StringArgumentType.getString(c, "name")))))
                .then(Commands.literal("invite").then(Commands.argument("player", net.minecraft.commands.arguments.EntityArgument.player())
                        .executes(c -> Parties.invite(c.getSource().getPlayerOrException(), net.minecraft.commands.arguments.EntityArgument.getPlayer(c, "player")))))
                .then(Commands.literal("join").then(Commands.argument("name", com.mojang.brigadier.arguments.StringArgumentType.word())
                        .executes(c -> Parties.join(c.getSource().getPlayerOrException(), com.mojang.brigadier.arguments.StringArgumentType.getString(c, "name")))))
                .then(Commands.literal("leave").executes(c -> Parties.leave(c.getSource().getPlayerOrException()))));
        e.getDispatcher().register(Commands.literal("caravanride")
                .executes(c -> Caravanserai.list(c.getSource().getPlayerOrException()))
                .then(Commands.argument("x", com.mojang.brigadier.arguments.IntegerArgumentType.integer())
                        .then(Commands.argument("z", com.mojang.brigadier.arguments.IntegerArgumentType.integer())
                                .executes(c -> Caravanserai.ride(c.getSource().getPlayerOrException(),
                                        com.mojang.brigadier.arguments.IntegerArgumentType.getInteger(c, "x"),
                                        com.mojang.brigadier.arguments.IntegerArgumentType.getInteger(c, "z"))))));
        e.getDispatcher().register(Commands.literal("caravanguard")
                .executes(c -> Caravanserai.guard(c.getSource().getPlayerOrException())));
        e.getDispatcher().register(Commands.literal("caravanorder")
                .executes(c -> Orders.list(c.getSource().getPlayerOrException()))
                .then(Commands.argument("book", com.mojang.brigadier.arguments.StringArgumentType.word())
                        .suggests((c, b) -> net.minecraft.commands.SharedSuggestionProvider.suggest(Catalog.keys(), b))
                        .executes(c -> Orders.place(c.getSource().getPlayerOrException(),
                                com.mojang.brigadier.arguments.StringArgumentType.getString(c, "book")))));
        e.getDispatcher().register(Commands.literal("handbook").executes(c -> {
            Villages.give(c.getSource().getPlayerOrException(), Handbook.book());
            return 1;
        }));
        com.mojang.brigadier.builder.LiteralArgumentBuilder<CommandSourceStack> prof = Commands.literal("profession")
                .executes(c -> { Professions.menu(c.getSource().getPlayerOrException()); return 1; });
        com.mojang.brigadier.builder.LiteralArgumentBuilder<CommandSourceStack> join = Commands.literal("join");
        com.mojang.brigadier.builder.LiteralArgumentBuilder<CommandSourceStack> swap = Commands.literal("swap");
        for (Professions.Prof a : Professions.Prof.values()) {
            join.then(Commands.literal(a.key()).executes(c -> Professions.join(c.getSource().getPlayerOrException(), a)));
            com.mojang.brigadier.builder.LiteralArgumentBuilder<CommandSourceStack> from = Commands.literal(a.key());
            for (Professions.Prof b : Professions.Prof.values()) {
                if (a != b) from.then(Commands.literal(b.key()).executes(c -> Professions.swap(c.getSource().getPlayerOrException(), a, b)));
            }
            swap.then(from);
        }
        e.getDispatcher().register(prof.then(join).then(swap));
        e.getDispatcher().register(Commands.literal("professionreset").requires(s -> s.hasPermission(2))
                .executes(c -> { Professions.reset(c.getSource().getPlayerOrException()); return 1; })
                .then(Commands.argument("target", net.minecraft.commands.arguments.EntityArgument.player()).executes(c -> {
                    Professions.reset(net.minecraft.commands.arguments.EntityArgument.getPlayer(c, "target"));
                    return 1;
                })));
        e.getDispatcher().register(Commands.literal("bellcheck").requires(s -> s.hasPermission(2)).executes(FrontierCommands::bellCheck));
    }

    private static int foundBell(CommandContext<CommandSourceStack> c) throws CommandSyntaxException {
        ServerPlayer p = c.getSource().getPlayerOrException();
        int cost = CCConfig.FOUNDER_COST.get();
        if (Villages.count(p, Items.EMERALD) < cost) { Frontier.warn(p, "founder_cost", cost); return 0; }
        Villages.take(p, Items.EMERALD, cost);
        Villages.give(p, Frontier.founderBell());
        Frontier.say(p, "founder_bought");
        return 1;
    }

    private static int villages(CommandContext<CommandSourceStack> c) throws CommandSyntaxException {
        ServerPlayer p = c.getSource().getPlayerOrException();
        ServerLevel level = p.serverLevel();
        CaravanData data = CaravanData.get(level);
        List<Village> all = Villages.all(data);
        List<Village> mine = Villages.ownedBy(all, Villages.ownerKey(p));
        if (mine.isEmpty()) { Frontier.say(p, "villages_none"); return 0; }
        for (Village v : mine) {
            if (v.type == null) v.type = Villages.typeOf(level, data, v.pos);
            int tier = Villages.tierOf(Villages.network(mine, v).size());
            double rate = Villages.rate(level, data, mine, v, 0, p);
            long waiting = Math.min(Villages.MAX_PERIODS, (level.getGameTime() - v.last) / Villages.PERIOD);
            p.sendSystemMessage(Component.translatable("msg.chroniclecaravans.villages_line", Frontier.typeName(v.type), v.pos.getX(), v.pos.getZ(), tier,
                    String.format("%.1f", rate), waiting).withStyle(ChatFormatting.GOLD));
        }
        return mine.size();
    }

    private static int bellCheck(CommandContext<CommandSourceStack> c) throws CommandSyntaxException {
        ServerPlayer p = c.getSource().getPlayerOrException();
        ServerLevel level = p.serverLevel();
        int n = 0;
        for (Villager v : level.getEntitiesOfClass(Villager.class, p.getBoundingBox().inflate(6))) {
            n++;
            var b = Frontier.bellOf(level, v);
            String line = net.minecraft.world.entity.EntityType.getKey(v.getType()) + " age=" + v.getAge() + " bell="
                    + (b == null ? "none" : b.getX() + "," + b.getY() + "," + b.getZ() + " dist=" + Math.round(Math.sqrt(v.distanceToSqr(b.getX() + 0.5, v.getY(), b.getZ() + 0.5))));
            p.sendSystemMessage(Component.literal(line).withStyle(ChatFormatting.AQUA));
        }
        if (n == 0) p.sendSystemMessage(Component.literal("No villager within 6 blocks.").withStyle(ChatFormatting.AQUA));
        return n;
    }

    /** /caravanorder: the books caravans can bring, and ordering one at the nearest stop. */
    private static final class Orders {
        static int list(ServerPlayer p) {
            Frontier.say(p, "order_head", String.format("%.1f", com.chroniclecaravans.CCConfig.ORDER_MARKUP.get()));
            StringBuilder sb = new StringBuilder();
            int n = 0;
            for (Catalog.Entry e : Catalog.BOOKS) {
                sb.append(e.key()).append(' ').append(e.price()).append("/").append(Catalog.orderPrice(e)).append(", ");
                if (++n % 6 == 0) {
                    p.sendSystemMessage(Component.literal(sb.toString()).withStyle(ChatFormatting.GRAY));
                    sb.setLength(0);
                }
            }
            if (sb.length() > 0) p.sendSystemMessage(Component.literal(sb.toString()).withStyle(ChatFormatting.GRAY));
            return 1;
        }

        static int place(ServerPlayer p, String book) {
            Catalog.Entry e = Catalog.byKey(book);
            if (e == null) { Frontier.warn(p, "order_unknown"); return 0; }
            ServerLevel level = p.serverLevel();
            CaravanData data = CaravanData.get(level);
            CaravanData.Stop stop = data.nearestStop(p.blockPosition(), 64, null);
            if (stop == null) { Frontier.warn(p, "order_nostop"); return 0; }
            java.util.List<String> have = Catalog.orders(data, stop.pos, level.getGameTime());
            if (have.contains(book)) { Frontier.warn(p, "order_dup"); return 0; }
            if (have.size() >= 3) { Frontier.warn(p, "order_max"); return 0; }
            Catalog.addOrder(data, stop.pos, book, level.getGameTime());
            Frontier.say(p, "order_ok", Component.translatable("enchantment.minecraft." + book), stop.displayName(), Catalog.orderPrice(e), e.price());
            return 1;
        }
    }
}
