package net.mysticalcreatures.block;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.TallGrassBlock;
import net.minecraft.world.level.block.UntintedParticleLeavesBlock;
import net.minecraft.world.level.block.state.BlockBehaviour;

/** Os blocos do Covil das Serpes: a rocha, a terra, a grama, o capim e a árvore de lá. */
public final class WyvernLairBlocks {
    public static Block STONE, DIRT, GRASS, TALL_GRASS, LOG, LEAVES, PLANKS;

    private WyvernLairBlocks() {}

    public static void register() {
        STONE = ModBlocks.registerWithItem("wyvern_stone", Block::new, copy(net.minecraft.world.level.block.Blocks.STONE), new Item.Properties());
        DIRT = ModBlocks.registerWithItem("wyvern_dirt", Block::new, copy(net.minecraft.world.level.block.Blocks.DIRT), new Item.Properties());
        GRASS = ModBlocks.registerWithItem("wyvern_grass_block", Block::new, copy(net.minecraft.world.level.block.Blocks.GRASS_BLOCK), new Item.Properties());
        TALL_GRASS = ModBlocks.registerWithItem("wyvern_tall_grass", TallGrassBlock::new, copy(net.minecraft.world.level.block.Blocks.SHORT_GRASS), new Item.Properties());
        LOG = ModBlocks.registerWithItem("wyvern_log", RotatedPillarBlock::new, copy(net.minecraft.world.level.block.Blocks.DARK_OAK_LOG), new Item.Properties());
        LEAVES = ModBlocks.registerWithItem("wyvern_leaves", properties -> new UntintedParticleLeavesBlock(0.01F, ParticleTypes.PALE_OAK_LEAVES, java.util.Optional.empty(), properties),
                copy(net.minecraft.world.level.block.Blocks.PALE_OAK_LEAVES), new Item.Properties());
        PLANKS = ModBlocks.registerWithItem("wyvern_planks", Block::new, copy(net.minecraft.world.level.block.Blocks.DARK_OAK_PLANKS), new Item.Properties());
    }

    private static BlockBehaviour.Properties copy(Block block) {
        return BlockBehaviour.Properties.ofFullCopy(block);
    }
}
