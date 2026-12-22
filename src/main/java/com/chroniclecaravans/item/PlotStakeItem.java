package com.chroniclecaravans.item;

import com.chroniclecaravans.ChronicleCaravans;
import com.chroniclecaravans.platform.Compat;
import com.chroniclecaravans.platform.Nbt;
import com.chroniclecaravans.world.CaravanData;
import com.chroniclecaravans.world.Town;
import com.chroniclecaravans.world.Towns;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;

/**
 * A plot stake, handed out by the town's ledger for one building. Used on the ground, it marks that building's plot:
 * the door opens where the stake goes, and the building rises behind it, facing the player.
 */
public class PlotStakeItem extends Item {
    public PlotStakeItem(Properties properties) {
        super(properties);
    }

    /** A stake for building {@code index} of the town at {@code town}. */
    public static ItemStack forBuilding(Town t, int index) {
        ItemStack stack = new ItemStack(ChronicleCaravans.PLOT_STAKE.get());
        Town.Building b = t.buildings.get(index);
        CompoundTag tag = new CompoundTag();
        tag.putLong("Town", t.pos.asLong());
        tag.putInt("Building", index);
        tag.putString("Type", b.type.name());
        Compat.setData(stack, tag);
        Compat.setName(stack, Component.translatable("item.chroniclecaravans.plot_stake.for",
                Component.translatable("building.chroniclecaravans." + b.type.key())).withStyle(ChatFormatting.YELLOW));
        return stack;
    }

    /** The building a stake is for, or null if its town or its building is gone. */
    public static Town.Building target(ServerLevel level, ItemStack stack, Town[] town) {
        CompoundTag tag = Compat.data(stack);
        if (tag == null || !tag.contains("Town")) return null;
        Town t = CaravanData.get(level).town(BlockPos.of(Nbt.getLong(tag, "Town")));
        int i = Nbt.getInt(tag, "Building");
        if (t == null || t.level == 0 || i < 0 || i >= t.buildings.size()) return null;
        Town.Building b = t.buildings.get(i);
        if (!b.type.name().equals(Nbt.getString(tag, "Type"))) return null;
        if (town != null) town[0] = t;
        return b;
    }

    @Override
    public InteractionResult useOn(UseOnContext ctx) {
        if (!(ctx.getLevel() instanceof ServerLevel level) || !(ctx.getPlayer() instanceof ServerPlayer p)) return InteractionResult.SUCCESS;
        ItemStack stack = ctx.getItemInHand();
        Town[] town = new Town[1];
        Town.Building b = target(level, stack, town);
        if (b == null) {
            Component msg = Component.translatable("msg.chroniclecaravans.stake_lost").withStyle(ChatFormatting.RED);
            p.displayClientMessage(msg, true);
            return InteractionResult.FAIL;
        }
        if (ctx.getClickedFace() != Direction.UP) {
            Component msg = Component.translatable("msg.chroniclecaravans.stake_ground").withStyle(ChatFormatting.RED);
            p.displayClientMessage(msg, true);
            return InteractionResult.FAIL;
        }
        CaravanData.Stop stop = CaravanData.get(level).stop(town[0].pos);
        if (stop != null && stop.owner != null && !stop.owner.equals(p.getUUID()) && !p.getAbilities().instabuild) {
            Component msg = Component.translatable("gui.chroniclecaravans.town.owner_only").withStyle(ChatFormatting.RED);
            p.displayClientMessage(msg, true);
            return InteractionResult.FAIL;
        }
        BlockPos front = ctx.getClickedPos().above();
        Component why = Towns.markPlot(level, town[0], b, front, ctx.getHorizontalDirection().getOpposite());
        if (why != null) {
            Component msg = why.copy().withStyle(ChatFormatting.RED);
            p.displayClientMessage(msg, true);
            level.playSound(null, front, SoundEvents.VILLAGER_NO, SoundSource.NEUTRAL, 0.6F, 1.0F);
            return InteractionResult.FAIL;
        }
        Component msg = Component.translatable("msg.chroniclecaravans.stake_placed", Component.translatable("building.chroniclecaravans." + b.type.key()))
                .withStyle(ChatFormatting.GREEN);
        p.displayClientMessage(msg, true);
        level.playSound(null, front, SoundEvents.WOOD_PLACE, SoundSource.BLOCKS, 1.0F, 0.9F);
        if (!p.getAbilities().instabuild) stack.shrink(1);
        return InteractionResult.SUCCESS;
    }
}
