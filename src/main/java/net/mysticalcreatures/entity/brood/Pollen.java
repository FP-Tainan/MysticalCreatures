package net.mysticalcreatures.entity.brood;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.fabricmc.fabric.api.particle.v1.FabricParticleTypes;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Registry;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemUtils;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.mysticalcreatures.MysticalCreatures;
import net.mysticalcreatures.block.BroodBlocks;
import net.mysticalcreatures.item.BroodItems;

/** O pólen da aranha da selva: a poça que ela deixa ao morrer, que um frasco recolhe, e o bambu que engrossa com ele. */
public final class Pollen {
    public static SimpleParticleType SPECK;
    /** Quanto a poça dura, a que distância dela o frasco ainda pega, e de quantos em quantos ticks o bambu engrossa mais um nó. */
    private static final int LIFE = 400, PACE = 5;
    private static final double REACH = 0.8;
    private static final Map<ServerLevel, Work> WORK = new WeakHashMap<>();

    private static final class Puddle {
        final Vec3 at;
        int left = LIFE;

        Puddle(Vec3 at) {
            this.at = at;
        }
    }

    /** Um pé de bambu engrossando do nó tocado para cima e para baixo. */
    private static final class Stalk {
        @org.jspecify.annotations.Nullable BlockPos up, down;
        int wait;

        Stalk(BlockPos from) {
            this.up = from;
            this.down = from.below();
        }
    }

    private static final class Work {
        final List<Puddle> puddles = new ArrayList<>();
        final List<Stalk> stalks = new ArrayList<>();
    }

    private Pollen() {}

    static void register() {
        SPECK = Registry.register(BuiltInRegistries.PARTICLE_TYPE, MysticalCreatures.id("spider_pollen"), FabricParticleTypes.simple());
        ServerTickEvents.END_LEVEL_TICK.register(Pollen::tick);
        // antes do frasco procurar água
        UseBlockCallback.EVENT.register((player, level, hand, hit) -> {
            ItemStack stack = player.getItemInHand(hand);
            if (!stack.is(Items.GLASS_BOTTLE) || player.isSpectator() || !(level instanceof ServerLevel server)) return InteractionResult.PASS;
            BlockPos at = hit.getBlockPos().relative(hit.getDirection());
            if (!take(server, at)) return InteractionResult.PASS;
            level.playSound(null, at, SoundEvents.BOTTLE_FILL, SoundSource.PLAYERS, 1.0F, 1.2F);
            player.setItemInHand(hand, ItemUtils.createFilledResult(stack, player, new ItemStack(BroodItems.BOTTLE_OF_SPIDER_POLLEN)));
            return InteractionResult.SUCCESS;
        });
    }

    private static Work work(ServerLevel level) {
        return WORK.computeIfAbsent(level, key -> new Work());
    }

    static void spill(ServerLevel level, Vec3 at) {
        work(level).puddles.add(new Puddle(at));
        level.sendParticles(SPECK, at.x, at.y + 0.3, at.z, 40, 0.4, 0.1, 0.4, 0.02);
    }

    /** Há pólen neste bloco. */
    public static boolean lies(ServerLevel level, BlockPos pos) {
        return find(level, pos) != null;
    }

    private static @org.jspecify.annotations.Nullable Puddle find(ServerLevel level, BlockPos pos) {
        Vec3 center = Vec3.atBottomCenterOf(pos);
        for (Puddle puddle : work(level).puddles) if (Math.abs(puddle.at.x - center.x) < REACH && Math.abs(puddle.at.z - center.z) < REACH && Math.abs(puddle.at.y - center.y) < 1.5) return puddle;
        return null;
    }

    /** Recolhe a poça deste bloco; {@code false} = não havia nenhuma. */
    private static boolean take(ServerLevel level, BlockPos pos) {
        Puddle puddle = find(level, pos);
        return puddle != null && work(level).puddles.remove(puddle);
    }

    /** O pólen derramado neste nó do bambu. */
    public static void feed(ServerLevel level, BlockPos bamboo) {
        work(level).stalks.add(new Stalk(bamboo.immutable()));
    }

    private static void tick(ServerLevel level) {
        Work work = WORK.get(level);
        if (work == null) return;
        for (Iterator<Puddle> all = work.puddles.iterator(); all.hasNext(); ) {
            Puddle puddle = all.next();
            if (--puddle.left <= 0) all.remove();
            else if (puddle.left % 4 == 0) level.sendParticles(SPECK, puddle.at.x, puddle.at.y + 0.15, puddle.at.z, 1, 0.35, 0.05, 0.35, 0.005);
        }
        work.stalks.removeIf(stalk -> {
            if (stalk.wait-- > 0) return false;
            stalk.wait = PACE - 1;
            stalk.up = thicken(level, stalk.up) ? stalk.up.above() : null;
            stalk.down = thicken(level, stalk.down) ? stalk.down.below() : null;
            return stalk.up == null && stalk.down == null;
        });
    }

    private static boolean thicken(ServerLevel level, @org.jspecify.annotations.Nullable BlockPos pos) {
        if (pos == null || !level.isLoaded(pos) || !level.getBlockState(pos).is(Blocks.BAMBOO)) return false;
        // sem avisar os vizinhos: o nó de cima não pode cair antes da vez dele
        level.setBlock(pos, BroodBlocks.GIANT_BAMBOO_BLOCK.defaultBlockState(), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
        level.playSound(null, pos, SoundEvents.BAMBOO.placeSound().orElseThrow().value(), SoundSource.BLOCKS, 1.0F, 1.0F);
        level.sendParticles(ParticleTypes.HAPPY_VILLAGER, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, 8, 0.4, 0.4, 0.4, 0.0);
        return true;
    }
}
