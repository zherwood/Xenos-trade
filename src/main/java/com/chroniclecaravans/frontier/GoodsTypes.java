package com.chroniclecaravans.frontier;

import com.chroniclecaravans.world.VillageType;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.AxeItem;
import net.minecraft.world.item.BoatItem;
import net.minecraft.world.item.BowItem;
import net.minecraft.world.item.CrossbowItem;
import net.minecraft.world.item.FishingRodItem;
import net.minecraft.world.item.HoeItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.PickaxeItem;
import net.minecraft.world.item.ShieldItem;
import net.minecraft.world.item.ShovelItem;
import net.minecraft.world.item.SwordItem;
import net.minecraft.world.item.TridentItem;

/**
 * Which village profession a good belongs to, from the item alone (no tags, so it works for items of any mod).
 * null = a general good any caravan may carry.
 */
public final class GoodsTypes {
    private GoodsTypes() {}

    private static boolean has(String path, String... words) {
        for (String w : words) if (path.contains(w)) return true;
        return false;
    }

    public static VillageType of(Item item) {
        String path = BuiltInRegistries.ITEM.getKey(item).getPath();
        // tools and weapons by class first (works for modded items)
        if (item instanceof BowItem || item instanceof CrossbowItem) return VillageType.HUNT;
        if (item instanceof SwordItem || item instanceof ShieldItem || item instanceof ArmorItem || item instanceof TridentItem) return VillageType.MILITARY;
        if (item instanceof PickaxeItem || item instanceof ShovelItem || item instanceof AxeItem) return VillageType.MINE;
        if (item instanceof HoeItem) return VillageType.FARM;
        if (item instanceof FishingRodItem || item instanceof BoatItem) return VillageType.HARBOR;
        // then by name
        if (has(path, "cod", "salmon", "kelp", "prismarine", "nautilus", "sea_", "ink_sac", "lily_pad", "coral", "sponge", "turtle", "tropical_fish", "pufferfish", "boat", "heart_of_the_sea", "trident"))
            return VillageType.HARBOR;
        if (has(path, "arrow", "leather", "feather", "beef", "porkchop", "mutton", "chicken", "rabbit", "bone", "string", "wool", "saddle", "lead", "horse_armor", "fletch", "flint", "spider_eye", "bow"))
            return VillageType.HUNT;
        if (has(path, "ore", "ingot", "nugget", "coal", "redstone", "lapis", "diamond", "quartz", "amethyst", "raw_", "stone", "deepslate", "brick", "copper", "netherite", "obsidian", "tnt", "gravel", "sand", "glass", "dripstone", "basalt", "blackstone", "tuff", "granite", "diorite", "andesite", "anvil", "lantern", "torch"))
            return VillageType.MINE;
        if (has(path, "gunpowder", "sword", "helmet", "chestplate", "leggings", "boots", "shield", "banner", "totem", "smithing_template", "armor_trim", "crossbow", "fire_charge"))
            return VillageType.MILITARY;
        if (has(path, "wheat", "bread", "carrot", "potato", "beetroot", "seeds", "hay", "apple", "cake", "cookie", "pie", "pumpkin", "melon", "honey", "egg", "sugar", "cocoa", "sapling", "flower", "bone_meal", "milk", "stew", "berries", "bucket", "farmland", "composter", "bee", "log", "planks", "sapling", "mushroom", "dye", "rose", "tulip", "dandelion"))
            return VillageType.FARM;
        if (has(path, "emerald", "book", "paper", "map", "compass", "clock", "spyglass", "gold", "name_tag", "enchant", "experience", "ender", "bell", "firework", "music_disc", "potion", "painting", "item_frame", "chest", "barrel", "bundle", "candle", "carpet", "bed", "lectern", "brewing", "cauldron"))
            return VillageType.MERCHANT;
        return null;
    }
}
