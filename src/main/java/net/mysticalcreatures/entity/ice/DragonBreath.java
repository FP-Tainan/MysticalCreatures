package net.mysticalcreatures.entity.ice;

import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SpreadingSnowyBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.gamerules.GameRules;
import net.minecraft.world.phys.AABB;
import net.mysticalcreatures.MysticalCreatures;
import net.mysticalcreatures.block.IceBlocks;
import net.mysticalcreatures.entity.fangs.FangEffects;

/** O que o sopro do dragão faz onde chega: queima, congela ou eletrocuta quem está ali, e estraga o chão. */
public final class DragonBreath {
    /** O que dragão nenhum quebra nem transforma, e o que ele quebra sem deixar nada. */
    static final TagKey<Block> UNBREAKABLE = TagKey.create(Registries.BLOCK, MysticalCreatures.id("dragon_block_break_blacklist")), NO_DROPS = TagKey.create(Registries.BLOCK, MysticalCreatures.id("dragon_block_break_no_drops"));

    private DragonBreath() {}

    static DamageSource damage(Dragon dragon) {
        ResourceKey<DamageType> type = ResourceKey.create(Registries.DAMAGE_TYPE, MysticalCreatures.id("dragon_" + dragon.element().id));
        LivingEntity rider = dragon.getControllingPassenger();
        return dragon.damageSources().source(type, dragon, rider == null ? dragon : rider);
    }

    static boolean yields(BlockState state) {
        return state.getBlock().getExplosionResistance() < 1200.0F && !state.is(UNBREAKABLE);
    }

    /** Onde o jato acaba. */
    static void scorch(ServerLevel level, Dragon dragon, BlockPos center) {
        int stage = dragon.stage();
        boolean grief = level.getGameRules().get(GameRules.MOB_GRIEFING);
        double reach = 3.5;
        if (stage <= 3) {
            if (grief) around(center, 1, pos -> { if (dragon.getRandom().nextBoolean()) spoil(level, dragon, pos); });
        } else {
            int radius = stage == 4 ? 2 : 3;
            float wide = radius * 3 * 0.333F + 0.5F, most = wide * wide;
            reach = 2.5 + wide * 1.2;
            if (grief) around(center, radius, pos -> {
                double far = center.distSqr(pos);
                if (far <= most && dragon.getRandom().nextFloat() > far / most) spoil(level, dragon, pos);
            });
        }
        int status = switch (dragon.element()) {
            case FIRE -> 5 + stage * 5;
            case ICE -> 50 * stage;
            case LIGHTNING -> 3;
        };
        strike(level, dragon, new AABB(center).deflate(0.5).inflate(reach), stage * dragon.element().power, status);
    }

    /** Onde a bola estoura: ela também quebra o que não é duro demais. */
    static void burst(ServerLevel level, Dragon dragon, BlockPos center) {
        int stage = dragon.stage(), radius = 2;
        if (level.getGameRules().get(GameRules.MOB_GRIEFING)) {
            if (stage <= 3) {
                around(center, radius, pos -> {
                    if (dragon.getRandom().nextFloat() * 3.0F > center.distSqr(pos) && yields(level.getBlockState(pos))) level.destroyBlock(pos, false, dragon);
                    if (dragon.getRandom().nextBoolean()) spoil(level, dragon, pos);
                });
            } else {
                radius = (stage == 4 ? 2 : 3) + dragon.getRandom().nextInt(2);
                float wide = radius * 3 * 0.333F + 0.5F, most = wide * wide;
                around(center, radius, pos -> {
                    double far = center.distSqr(pos);
                    if (far <= most && dragon.getRandom().nextFloat() * 3.0F > far / most && yields(level.getBlockState(pos))) level.destroyBlock(pos, false, dragon);
                });
                radius++;
                around(center, radius, pos -> { if (center.distSqr(pos) <= most) spoil(level, dragon, pos); });
            }
        }
        int status = switch (dragon.element()) {
            case FIRE -> 15;
            case ICE -> 400;
            case LIGHTNING -> 9;
        };
        strike(level, dragon, new AABB(center).deflate(0.5).inflate(radius), Math.max(1, stage - 1) * 2.0F, status);
    }

    private static void around(BlockPos center, int radius, Consumer<BlockPos> each) {
        for (BlockPos pos : BlockPos.betweenClosed(center.offset(-radius, -radius, -radius), center.offset(radius, radius, radius))) each.accept(pos);
    }

    private static void strike(ServerLevel level, Dragon dragon, AABB box, float damage, int status) {
        DamageSource source = damage(dragon);
        for (LivingEntity victim : level.getEntitiesOfClass(LivingEntity.class, box, victim -> victim != dragon && victim.isAlive() && !dragon.isAlliedTo(victim) && !dragon.hasPassenger(victim) && dragon.hasLineOfSight(victim))) {
            victim.hurtServer(level, source, damage);
            mark(dragon, victim, status);
        }
    }

    /** O que fica em quem foi atingido. */
    private static void mark(Dragon dragon, LivingEntity victim, int status) {
        if (!victim.isAlive()) return;
        switch (dragon.element()) {
            case FIRE -> victim.igniteForSeconds(status);
            case ICE -> {
                if (victim.canFreeze()) FangEffects.freeze(victim, status);
            }
            case LIGHTNING -> victim.knockback(status / 10.0, dragon.getX() - victim.getX(), dragon.getZ() - victim.getZ(), damage(dragon), 0.0F);
        }
    }

    /** Transforma um bloco e, às vezes, deixa fogo ou espetos de gelo em cima dele. */
    private static void spoil(ServerLevel level, Dragon dragon, BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        if (state.isAir() || !yields(state)) return;
        BlockState spoiled = spoiled(dragon.element(), state);
        if (!spoiled.is(state.getBlock())) level.setBlockAndUpdate(pos, spoiled);
        boolean tops = switch (dragon.element()) {
            case FIRE -> dragon.getRandom().nextBoolean();
            case ICE -> dragon.getRandom().nextInt(9) == 0;
            case LIGHTNING -> false;
        };
        if (!tops || !spoiled.isSolid() || !state.canOcclude()) return;
        BlockPos top = pos.above();
        BlockState above = level.getBlockState(top);
        if (!above.getFluidState().isEmpty() || above.canOcclude() || !yields(above)) return;
        level.setBlockAndUpdate(top, (dragon.element() == Element.FIRE ? Blocks.FIRE : IceBlocks.DRAGON_ICE_SPIKES).defaultBlockState());
    }

    /** O que o sopro faz deste bloco; o próprio bloco = nada. */
    public static BlockState spoiled(Element element, BlockState state) {
        IceBlocks.Ground ground = IceBlocks.GROUND.get(element);
        Block block = state.getBlock();
        // o chão que já é de um dragão não muda de novo
        if (IceBlocks.isSpoiled(block)) return state;
        if (block instanceof SpreadingSnowyBlock) return reverting(ground.grass());
        if (state.is(BlockTags.DIRT)) return reverting(ground.dirt());
        if (state.is(Blocks.GRAVEL)) return reverting(ground.gravel());
        if (state.is(Blocks.COBBLESTONE) || state.is(Blocks.MOSSY_COBBLESTONE) || state.is(Blocks.COBBLED_DEEPSLATE)) return reverting(ground.cobblestone());
        if (state.is(BlockTags.BASE_STONE_OVERWORLD)) return reverting(ground.stone());
        if (state.is(Blocks.DIRT_PATH)) return reverting(ground.path());
        if (state.is(BlockTags.LOGS) || state.is(BlockTags.PLANKS)) return (element == Element.ICE ? IceBlocks.FROZEN_SPLINTERS : IceBlocks.ASH).defaultBlockState();
        if (element == Element.ICE && state.is(Blocks.WATER)) return Blocks.ICE.defaultBlockState();
        if (state.is(BlockTags.LEAVES) || state.is(BlockTags.FLOWERS) || state.is(BlockTags.CROPS) || state.is(Blocks.SNOW)) return Blocks.AIR.defaultBlockState();
        return state;
    }

    private static BlockState reverting(Block block) {
        return block.defaultBlockState().setValue(IceBlocks.REVERTS, true);
    }
}
