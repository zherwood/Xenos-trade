package com.chroniclecaravans.frontier;

import com.chroniclecaravans.CCConfig;
import com.chroniclecaravans.ChronicleCaravans;
import com.chroniclecaravans.platform.Compat;
import com.chroniclecaravans.world.CaravanData;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;

/** The Frontier Handbook: a written book, given once on first join (and by /handbook). */
@EventBusSubscriber(modid = ChronicleCaravans.MODID)
public final class Handbook {
    private Handbook() {}

    private static final int PAGES = 12;

    public static ItemStack book() {
        List<Component> pages = new ArrayList<>();
        for (int i = 1; i <= PAGES; i++) pages.add(Component.translatable("handbook.chroniclecaravans.p" + i));
        return Compat.writtenBook("Frontier Handbook", "The Frontier Guild", pages);
    }

    @SubscribeEvent
    public static void onLogin(PlayerEvent.PlayerLoggedInEvent e) {
        if (!CCConfig.GIVE_HANDBOOK.get() || !(e.getEntity() instanceof ServerPlayer p)) return;
        CaravanData data = CaravanData.get(p.serverLevel());
        CompoundTag given = data.frontier().getCompound("Handbook");
        String id = p.getUUID().toString();
        if (given.contains(id)) return;
        given.putBoolean(id, true);
        data.frontier().put("Handbook", given);
        data.setDirty();
        Villages.give(p, book());
        Frontier.say(p, "handbook");
    }
}
