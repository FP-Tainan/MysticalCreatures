package net.mysticalcreatures.world;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.portal.TeleportTransition;
import net.minecraft.world.phys.Vec3;
import net.mysticalcreatures.MysticalCreatures;
import net.mysticalcreatures.item.MocItems;

/**
 * O Covil das Serpes: a dimensão de ilhas no céu do Mo'Creatures, onde elas nascem. Só se chega pelo cajado, que leva ao
 * portal de quartzo no centro da primeira ilha; e só dali ele traz de volta.
 */
public final class WyvernLair {
    public static final ResourceKey<Level> LEVEL = ResourceKey.create(Registries.DIMENSION, MysticalCreatures.id("wyvern_lair"));
    public static final ResourceKey<net.minecraft.world.level.biome.Biome> BIOME = ResourceKey.create(Registries.BIOME, MysticalCreatures.id("wyvern_lair"));

    private WyvernLair() {}

    /** De onde o jogador saiu, guardado no cajado. */
    public record Return(ResourceKey<Level> dimension, BlockPos pos) {
        public static final Codec<Return> CODEC = RecordCodecBuilder.create(i -> i.group(
                ResourceKey.codec(Registries.DIMENSION).fieldOf("dimension").forGetter(Return::dimension),
                BlockPos.CODEC.fieldOf("pos").forGetter(Return::pos)).apply(i, Return::new));
    }

    /** Vai ou volta; falso quando não dá (montado, longe do portal ou sem a dimensão). */
    public static boolean travel(ServerPlayer player, ItemStack staff) {
        if (player.isPassenger() || player.isVehicle()) return false;
        ServerLevel level = player.level();
        if (level.dimension() != LEVEL) {
            ServerLevel lair = level.getServer().getLevel(LEVEL);
            if (lair == null) return false;
            staff.set(MocItems.RETURN, new Return(level.dimension(), player.blockPosition()));
            player.teleport(new TeleportTransition(lair, Vec3.atBottomCenterOf(preparePortal(lair).above()), Vec3.ZERO, 0.0F, 0.0F, TeleportTransition.PLAY_PORTAL_SOUND));
            return true;
        }
        if (Math.abs(player.getX()) > 1.5 || Math.abs(player.getZ()) > 2.5) {
            player.sendOverlayMessage(net.minecraft.network.chat.Component.translatable("message.mysticalcreatures.portal_far"));
            return false;
        }
        Return back = staff.get(MocItems.RETURN);
        ServerLevel home = back == null ? null : level.getServer().getLevel(back.dimension());
        if (home != null) {
            player.teleport(new TeleportTransition(home, Vec3.atBottomCenterOf(back.pos()), Vec3.ZERO, player.getYRot(), 0.0F, TeleportTransition.PLAY_PORTAL_SOUND));
        } else {
            player.teleport(player.findRespawnPositionAndUseSpawnBlock(true, TeleportTransition.PLAY_PORTAL_SOUND));
        }
        return true;
    }

    /** O chão do portal, construído na primeira visita: o do original, no primeiro chão firme de 56 para cima no centro da ilha. */
    public static BlockPos preparePortal(ServerLevel lair) {
        lair.getChunk(BlockPos.ZERO);
        lair.getChunk(-1, -1);
        lair.getChunk(-1, 0);
        lair.getChunk(0, -1);
        for (int y = 40; y < 110; y++) {
            BlockPos pos = new BlockPos(0, y, 0);
            if (lair.getBlockState(pos).is(Blocks.QUARTZ_BLOCK)) return pos;
        }
        int y = Math.clamp(lair.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, 0, 0) - 1, 50, 100);
        buildPortal(lair, new BlockPos(0, y, 0));
        return new BlockPos(0, y + 1, 0);
    }

    /** O piso de quartzo de 4 por 4, os degraus dos dois lados e os quatro pilares com as vigas. */
    private static void buildPortal(ServerLevel level, BlockPos ground) {
        int y = ground.getY();
        BlockState chiseled = Blocks.CHISELED_QUARTZ_BLOCK.defaultBlockState(), quartz = Blocks.QUARTZ_BLOCK.defaultBlockState(), pillar = Blocks.QUARTZ_PILLAR.defaultBlockState();
        for (int x = -3; x < 3; x++) {
            for (int z = -3; z < 3; z++) {
                // embaixo, base firme onde a ilha falta; em cima, espaço livre
                if (level.getBlockState(new BlockPos(x, y, z)).getCollisionShape(level, new BlockPos(x, y, z)).isEmpty()) level.setBlock(new BlockPos(x, y, z), quartz, Block.UPDATE_CLIENTS);
                for (int up = 1; up < 7; up++) level.setBlock(new BlockPos(x, y + up, z), Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
            }
        }
        for (int x = -2; x < 2; x++) {
            level.setBlock(new BlockPos(x, y + 1, -3), Blocks.QUARTZ_STAIRS.defaultBlockState().setValue(StairBlock.FACING, Direction.SOUTH), Block.UPDATE_CLIENTS);
            level.setBlock(new BlockPos(x, y + 1, 2), Blocks.QUARTZ_STAIRS.defaultBlockState().setValue(StairBlock.FACING, Direction.NORTH), Block.UPDATE_CLIENTS);
            for (int z = -2; z < 2; z++) {
                boolean center = x >= -1 && x < 1 && z >= -1 && z < 1;
                level.setBlock(new BlockPos(x, y + 1, z), center ? quartz : chiseled, Block.UPDATE_CLIENTS);
            }
        }
        for (int x = -3; x < 3; x += 5) {
            for (int z = -3; z < 3; z++) level.setBlock(new BlockPos(x, y + 6, z), chiseled, Block.UPDATE_CLIENTS);
            for (int z = -3; z < 3; z += 5) {
                for (int up = 0; up < 6; up++) level.setBlock(new BlockPos(x, y + up, z), pillar, Block.UPDATE_CLIENTS);
            }
        }
    }
}
