package com.example.schemwalk;

import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.block.DispenserBlock;
import net.minecraft.block.LeverBlock;
import net.minecraft.block.enums.BlockFace;
import net.minecraft.block.enums.BlockHalf;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.inventory.SimpleInventory;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.state.property.Properties;
import net.minecraft.text.Text;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;

import java.util.LinkedHashMap;
import java.util.Map;

/** Dropper, lodestone with a lever on its front, dropper: placed in front of you by a Visual switch. */
final class DropperSetup {
    private static final Item[] ITEMS = {
            Items.DIRT, Items.IRON_INGOT, Items.EMERALD, Items.IRON_BLOCK, Items.EMERALD_BLOCK,
            Items.DIAMOND_BLOCK, Items.TRIDENT, Items.MACE, Items.NETHERITE_INGOT};

    // the spots used, with whatever the build had there before (null if nothing)
    private static final Map<BlockPos, BlockState> spots = new LinkedHashMap<>();

    static void sync(MinecraftClient mc, ClientWorld world) {
        if (Settings.droppers()) {
            if (spots.isEmpty() && !Builder.busy()) place(mc, world);
        } else {
            remove(world);
        }
    }

    /** Takes the setup away; if the switch is still on, the next tick puts it in front of you again. */
    static void remove(ClientWorld world) {
        Frames.removeFixed(world);
        spots.forEach((p, before) -> {
            Gadgets.forget(p);
            FakeWorld.revert(world, p, before);
        });
        spots.clear();
    }

    private static void place(MinecraftClient mc, ClientWorld world) {
        Direction ahead = mc.player.getHorizontalFacing();
        BlockPos middle = BlockPos.ofFloored(Walker.feet()).offset(ahead, 2);
        // sit on top of whatever block is there, or drop down to the ground
        for (int i = 0; i < 4 && !world.getBlockState(middle).isReplaceable(); i++) middle = middle.up();
        for (int i = 0; i < 6 && world.getBlockState(middle.down()).isReplaceable(); i++) middle = middle.down();
        BlockPos base = middle; // one block of support, so there is room for a mapart under each part
        middle = middle.up();
        BlockPos left = middle.offset(ahead.rotateYCounterclockwise());
        BlockPos right = middle.offset(ahead.rotateYClockwise());
        BlockState dropper = Blocks.DROPPER.getDefaultState().with(DispenserBlock.FACING, ahead.getOpposite());

        Direction row = ahead.rotateYCounterclockwise();
        BlockPos[] supports = {base.offset(row), base, base.offset(row.getOpposite())};
        for (BlockPos p : supports) set(world, p, Blocks.SMOOTH_STONE.getDefaultState());
        set(world, left, dropper);
        set(world, middle, Blocks.LODESTONE.getDefaultState());
        set(world, right, dropper);
        // on the face of the lodestone that looks at you
        set(world, middle.offset(ahead.getOpposite()), Blocks.LEVER.getDefaultState()
                .with(LeverBlock.FACE, BlockFace.WALL)
                .with(Properties.HORIZONTAL_FACING, ahead.getOpposite()));
        // closed spruce trapdoors: on top, behind and on the outer side of each dropper
        Direction leftSide = ahead.rotateYCounterclockwise();
        for (BlockPos p : new BlockPos[]{left, right}) {
            Direction outer = p.equals(left) ? leftSide : leftSide.getOpposite(); // the other side is the lodestone
            trapdoor(world, p.up(), ahead.getOpposite(), BlockHalf.BOTTOM);
            trapdoor(world, p.offset(ahead), ahead, BlockHalf.TOP);
            trapdoor(world, p.offset(outer), outer, BlockHalf.TOP);
        }
        for (int i = 0; i < 3; i++) {
            Frames.placeMap(world, Maps.item(world, i), supports[i], ahead.getOpposite());
        }
        fill(left, true);
        fill(right, false);
    }

    private static void trapdoor(ClientWorld world, BlockPos p, Direction facing, BlockHalf half) {
        set(world, p, Blocks.SPRUCE_TRAPDOOR.getDefaultState()
                .with(Properties.HORIZONTAL_FACING, facing)
                .with(Properties.BLOCK_HALF, half)
                .with(Properties.OPEN, false));
    }

    private static void set(ClientWorld world, BlockPos p, BlockState state) {
        spots.put(p.toImmutable(), FakeWorld.blocks.get(p));
        FakeWorld.put(world, p.toImmutable(), state);
    }

    /** Names are 1.1 to 9.9 in the first dropper and 1 to 9 in the second. */
    private static void fill(BlockPos p, boolean doubled) {
        Gadgets.forget(p);
        SimpleInventory slots = Gadgets.inventory(p);
        for (int i = 0; i < 9; i++) {
            ItemStack stack = new ItemStack(ITEMS[i]);
            int n = i + 1;
            stack.set(DataComponentTypes.CUSTOM_NAME, Text.literal(doubled ? n + "." + n : String.valueOf(n)));
            slots.setStack(i, stack);
        }
    }

    static void clear() {
        spots.clear();
    }
}
