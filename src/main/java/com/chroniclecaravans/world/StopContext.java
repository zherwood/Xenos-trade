package com.chroniclecaravans.world;

import java.util.EnumSet;
import java.util.Set;

/** The trading standing of a stop: its own type and the types of every linked stop of the same owner. */
public record StopContext(VillageType type, Set<VillageType> network, int linked, int roads) {
    public static final StopContext NONE = new StopContext(null, EnumSet.noneOf(VillageType.class), 0, 0);

    /** Number of distinct types in the network, the stop's own included. */
    public int size() {
        return network.size();
    }
}
