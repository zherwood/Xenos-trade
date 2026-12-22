package com.chroniclecaravans.frontier;

import com.chroniclecaravans.Region;
import com.chroniclecaravans.platform.Compat;
import com.chroniclecaravans.platform.Nbt;
import com.chroniclecaravans.world.CaravanData;
import com.chroniclecaravans.world.Logistics;
import com.chroniclecaravans.world.StopContext;
import com.chroniclecaravans.world.VillageType;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.trading.MerchantOffer;

/**
 * Caravans sell maps to the villages they know: one per profession that the village they are bound for is not
 * linked to. A map's price grows with the distance.
 */
public final class VillageMaps {
    private VillageMaps() {}

    private static final int MAX_DISTANCE = 3000;
    private static final int MAX_MAPS = 3;

    public static List<MerchantOffer> offers(ServerLevel level, BlockPos from, StopContext ctx) {
        List<MerchantOffer> out = new ArrayList<>();
        if (from == null || ctx == null) return out;
        CaravanData data = CaravanData.get(level);
        for (VillageType t : VillageType.values()) {
            if (out.size() >= MAX_MAPS) break;
            if (ctx.network().contains(t)) continue;
            CaravanData.Stop best = null;
            double bd = (double) MAX_DISTANCE * MAX_DISTANCE;
            for (CaravanData.Stop s : data.stops()) {
                if (s.pos.equals(from)) continue;
                Logistics.resolveType(level, data, s);
                if (s.type != t) continue;
                double d = s.pos.distSqr(from);
                if (d < bd) { bd = d; best = s; }
            }
            if (best == null) continue;
            int cost = Math.min(40, 8 + (int) (Math.sqrt(bd) / 150));
            ItemStack map = cached(level, data, best.pos, t);
            if (map.isEmpty()) continue;
            out.add(Compat.offer(Items.EMERALD, cost, map, 1, Region.meta(Region.KIND_BUY, 2)));
        }
        return out;
    }

    /** One map per target, made once and copied after that (each new map costs a map id and a saved file). */
    private static ItemStack cached(ServerLevel level, CaravanData data, BlockPos pos, VillageType t) {
        CompoundTag all = data.frontier().getCompound("Maps");
        String key = pos.getX() + "," + pos.getZ();
        if (all.contains(key)) {
            ItemStack s = Compat.loadStack(level, Nbt.getCompound(all, key));
            if (!s.isEmpty()) return s;
        }
        ItemStack map = Compat.villageMap(level, pos, Component.translatable("item.chroniclecaravans.village_map", Frontier.typeName(t)));
        all.put(key, Compat.saveStack(level, map));
        data.frontier().put("Maps", all);
        data.setDirty();
        return map;
    }
}
