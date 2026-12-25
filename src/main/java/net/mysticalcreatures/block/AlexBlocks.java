package net.mysticalcreatures.block;

import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.ColorRGBA;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SandBlock;
import net.minecraft.world.level.block.sounds.BlockSoundSets;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.NoteBlockInstrument;
import net.minecraft.world.level.material.MapColor;
import org.jspecify.annotations.Nullable;

/** O círculo riscado na areia com um graveto: quem está em cima dele o urso-do-mar não toca. */
public final class AlexBlocks {
    public static Block SAND_CIRCLE, RED_SAND_CIRCLE;

    private AlexBlocks() {}

    public static void register() {
        SAND_CIRCLE = circle("sand_circle", 14406560, MapColor.SAND);
        RED_SAND_CIRCLE = circle("red_sand_circle", 11098145, MapColor.COLOR_ORANGE);
        UseBlockCallback.EVENT.register((player, level, hand, hit) -> {
            BlockPos pos = hit.getBlockPos();
            if (player.isSpectator() || !player.getAbilities().mayBuild || !player.getItemInHand(hand).is(Items.STICK) || hit.getDirection() != Direction.UP) return InteractionResult.PASS;
            BlockState drawn = drawn(level.getBlockState(pos));
            if (drawn == null || !level.getBlockState(pos.above()).getCollisionShape(level, pos.above()).isEmpty()) return InteractionResult.PASS;
            if (!level.isClientSide()) {
                level.setBlockAndUpdate(pos, drawn);
                level.playSound(null, pos, SoundEvents.BRUSH_SAND, SoundSource.BLOCKS, 1.0F, 1.0F);
            }
            return InteractionResult.SUCCESS;
        });
    }

    private static @Nullable BlockState drawn(BlockState sand) {
        return sand.is(Blocks.SAND) ? SAND_CIRCLE.defaultBlockState() : sand.is(Blocks.RED_SAND) ? RED_SAND_CIRCLE.defaultBlockState() : null;
    }

    public static boolean isCircle(BlockState state) {
        return state.is(SAND_CIRCLE) || state.is(RED_SAND_CIRCLE);
    }

    private static Block circle(String id, int dust, MapColor color) {
        return ModBlocks.registerWithItem(id, properties -> new SandBlock(new ColorRGBA(dust), properties),
                BlockBehaviour.Properties.of().mapColor(color).instrument(NoteBlockInstrument.SNARE).strength(0.5F).sound(BlockSoundSets.SAND), new Item.Properties());
    }
}
