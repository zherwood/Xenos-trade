package com.chroniclecaravans.frontier;

import com.chroniclecaravans.world.CaravanData;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;

/**
 * Parties: a small team system of the mod itself (vanilla /team needs operator rights). Members share villages,
 * settlement rank and income. Anyone can create a party, invite players and leave.
 */
public final class Parties {
    private Parties() {}

    /** invitee -> [party name, expiry game time]. Not saved: invitations are short lived. */
    private static final Map<UUID, Object[]> INVITES = new HashMap<>();

    public static String of(CaravanData data, UUID player) {
        String s = data.frontier().getCompound("Parties").getString(player.toString());
        return s.isEmpty() ? null : s;
    }

    public static List<UUID> members(CaravanData data, String party) {
        List<UUID> out = new ArrayList<>();
        CompoundTag all = data.frontier().getCompound("Parties");
        for (String k : all.getAllKeys()) {
            if (all.getString(k).equals(party)) {
                try { out.add(UUID.fromString(k)); } catch (IllegalArgumentException ignored) { /* skip */ }
            }
        }
        return out;
    }

    private static void put(CaravanData data, UUID player, String party) {
        CompoundTag all = data.frontier().getCompound("Parties");
        if (party == null) all.remove(player.toString());
        else all.putString(player.toString(), party);
        data.frontier().put("Parties", all);
        data.setDirty();
    }

    private static boolean exists(CaravanData data, String name) {
        return !members(data, name).isEmpty();
    }

    public static int create(ServerPlayer p, String name) {
        CaravanData data = CaravanData.get(p.serverLevel());
        if (of(data, p.getUUID()) != null) { Frontier.warn(p, "party_in"); return 0; }
        if (name.length() > 24 || exists(data, name)) { Frontier.warn(p, "party_name"); return 0; }
        put(data, p.getUUID(), name);
        Frontier.say(p, "party_created", name);
        return 1;
    }

    public static int invite(ServerPlayer p, ServerPlayer other) {
        CaravanData data = CaravanData.get(p.serverLevel());
        String party = of(data, p.getUUID());
        if (party == null) { Frontier.warn(p, "party_none"); return 0; }
        if (of(data, other.getUUID()) != null) { Frontier.warn(p, "party_other_in", other.getGameProfile().getName()); return 0; }
        INVITES.put(other.getUUID(), new Object[] {party, p.serverLevel().getGameTime() + 6000});
        Frontier.say(p, "party_invited", other.getGameProfile().getName());
        Frontier.say(other, "party_invite", p.getGameProfile().getName(), party);
        return 1;
    }

    public static int join(ServerPlayer p, String party) {
        CaravanData data = CaravanData.get(p.serverLevel());
        if (of(data, p.getUUID()) != null) { Frontier.warn(p, "party_in"); return 0; }
        Object[] inv = INVITES.get(p.getUUID());
        if (inv == null || !inv[0].equals(party) || p.serverLevel().getGameTime() > (Long) inv[1] || !exists(data, party)) {
            Frontier.warn(p, "party_no_invite", party);
            return 0;
        }
        INVITES.remove(p.getUUID());
        put(data, p.getUUID(), party);
        Frontier.say(p, "party_joined", party);
        return 1;
    }

    public static int leave(ServerPlayer p) {
        CaravanData data = CaravanData.get(p.serverLevel());
        if (of(data, p.getUUID()) == null) { Frontier.warn(p, "party_none"); return 0; }
        put(data, p.getUUID(), null);
        Frontier.say(p, "party_left");
        return 1;
    }

    public static int info(ServerPlayer p) {
        CaravanData data = CaravanData.get(p.serverLevel());
        String party = of(data, p.getUUID());
        if (party == null) { Frontier.say(p, "party_none"); return 0; }
        StringBuilder sb = new StringBuilder();
        for (UUID u : members(data, party)) {
            ServerPlayer o = p.getServer().getPlayerList().getPlayer(u);
            sb.append(sb.length() > 0 ? ", " : "").append(o != null ? o.getGameProfile().getName() : u.toString().substring(0, 8));
        }
        Frontier.say(p, "party_info", party, sb.toString());
        return 1;
    }
}
