package net.mysticalcreatures.entity.moc;

import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.ServerExplosion;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.gamerules.GameRules;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.mysticalcreatures.MysticalCreatures;

/** A pancada dos ogros no chão: a explosão própria do original, que só leva os blocos fracos e não fere outros ogros. */
public final class MocBlast {
    private MocBlast() {}

    public static void smash(LivingEntity source, ServerLevel level, double x, double y, double z, float strength, boolean fire) {
        RandomSource random = source.getRandom();
        level.playSound(null, x, y, z, MysticalCreatures.sound("moc.destroy"), SoundSource.HOSTILE, 4.0F, (1.0F + (random.nextFloat() - random.nextFloat()) * 0.2F) * 0.7F);
        Set<BlockPos> broken = rays(source, level, x, y, z, strength);
        double reach = strength * 2.0;
        Vec3 center = new Vec3(x, y, z);
        List<LivingEntity> hurt = level.getEntitiesOfClass(LivingEntity.class, new AABB(x - reach - 1, y - reach - 1, z - reach - 1, x + reach + 1, y + reach + 1, z + reach + 1),
                entity -> entity != source && !(entity instanceof Ogre));
        for (LivingEntity entity : hurt) {
            double distance = Math.sqrt(entity.distanceToSqr(center)) / reach;
            if (distance > 1.0) continue;
            Vec3 away = entity.position().subtract(center);
            double length = Math.max(away.length(), 0.01);
            double exposure = (1.0 - distance) * ServerExplosion.getSeenPercent(center, entity);
            entity.hurtServer(level, source.damageSources().mobAttack(source), (int) ((exposure * exposure + exposure) / 2.0 * 3.0 * reach + 1.0));
            entity.setDeltaMovement(entity.getDeltaMovement().add(away.scale(exposure / length)));
            entity.syncVelocity = true;
        }
        level.sendParticles(ParticleTypes.EXPLOSION, x, y, z, 8, strength * 0.5, 0.4, strength * 0.5, 0.0);
        if (!level.getGameRules().get(GameRules.MOB_GRIEFING)) return;
        for (BlockPos pos : broken) {
            BlockState state = level.getBlockState(pos);
            if (state.isAir()) continue;
            if (random.nextFloat() < 0.3F) Block.dropResources(state, level, pos, null, source, net.minecraft.world.item.ItemStack.EMPTY);
            level.setBlock(pos, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
        }
        if (!fire) return;
        for (BlockPos pos : broken) {
            if (level.isEmptyBlock(pos) && level.getBlockState(pos.below()).isSolidRender() && random.nextInt(8) == 0) level.setBlockAndUpdate(pos, Blocks.FIRE.defaultBlockState());
        }
    }

    /** Os raios da explosão do jogo antigo: da casca de um cubo de 16, perdendo força em cada bloco; só levam os de dureza menor que 3. */
    private static Set<BlockPos> rays(LivingEntity source, ServerLevel level, double x, double y, double z, float strength) {
        Set<BlockPos> broken = new HashSet<>();
        for (int i = 0; i < 16; i++) {
            for (int j = 0; j < 16; j++) {
                for (int k = 0; k < 16; k++) {
                    if (i != 0 && i != 15 && j != 0 && j != 15 && k != 0 && k != 15) continue;
                    Vec3 step = new Vec3(i / 15.0F * 2.0F - 1.0F, j / 15.0F * 2.0F - 1.0F, k / 15.0F * 2.0F - 1.0F).normalize().scale(0.3);
                    double px = x, py = y, pz = z;
                    for (float power = strength * (0.7F + source.getRandom().nextFloat() * 0.6F); power > 0.0F; power -= 0.225F) {
                        BlockPos pos = new BlockPos(Mth.floor(px), Mth.floor(py), Mth.floor(pz));
                        BlockState state = level.getBlockState(pos);
                        float hardness = 5.0F;
                        if (!state.isAir()) {
                            hardness = state.getDestroySpeed(level, pos);
                            power -= (state.getBlock().getExplosionResistance() + 0.3F) * 0.03F;
                        }
                        if (power > 0.0F && py > source.getY() && hardness >= 0.0F && hardness < 3.0F) broken.add(pos);
                        px += step.x;
                        py += step.y;
                        pz += step.z;
                    }
                }
            }
        }
        return broken;
    }
}
