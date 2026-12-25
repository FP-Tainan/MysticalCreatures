package net.mysticalcreatures.entity.brood;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.gamerules.GameRules;
import net.mysticalcreatures.entity.Creature;

/** A aranha dos cogumelos não faz mal a ninguém enquanto a deixam em paz; morta, planta em volta os cogumelos que trazia. */
public final class MushroomSpider extends WebSpider {
    private static final int SPROUTS = 3;

    public MushroomSpider(EntityType<? extends Creature> type, Level level) {
        super(type, level);
    }

    @Override
    protected boolean hunts() {
        return false;
    }

    @Override
    public void die(DamageSource source) {
        boolean alive = !this.isRemoved() && !this.dead;
        super.die(source);
        if (!alive || !this.dead || !(this.level() instanceof ServerLevel level)) return;
        level.sendParticles(ParticleTypes.CRIMSON_SPORE, this.getX(), this.getY(0.6), this.getZ(), 40, 0.8, 0.5, 0.8, 0.02);
        if (level.getGameRules().get(GameRules.MOB_GRIEFING)) this.sprout(level);
    }

    /** Só onde há terra viva: na grama e no micélio eles pegam mesmo de dia. */
    private void sprout(ServerLevel level) {
        int planted = 0;
        for (int i = 0; i < 24 && planted < SPROUTS; i++) {
            BlockPos at = this.blockPosition().offset(this.random.nextInt(5) - 2, this.random.nextInt(3) - 1, this.random.nextInt(5) - 2);
            BlockState soil = level.getBlockState(at.below());
            if (!level.isEmptyBlock(at) || !soil.is(Blocks.GRASS_BLOCK) && !soil.is(Blocks.MYCELIUM)) continue;
            level.setBlockAndUpdate(at, (this.random.nextBoolean() ? Blocks.RED_MUSHROOM : Blocks.BROWN_MUSHROOM).defaultBlockState());
            planted++;
        }
    }
}
