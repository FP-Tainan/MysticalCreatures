package net.mysticalcreatures.entity.rift;

import net.fabricmc.fabric.api.tag.convention.v2.ConventionalEntityTypeTags;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Relative;
import net.minecraft.world.level.gameevent.GameEvent;
import net.minecraft.world.level.portal.TeleportTransition;
import net.minecraft.world.phys.Vec3;

/** O que as pérolas, a lâmina, o escudo e a mordida têm em comum: atirar alguém para outro lugar. */
public final class Rifts {
    private Rifts() {}

    /** Os chefes, e o que mais o jogo diz que não sai do lugar. */
    public static boolean isAnchored(Entity entity) {
        return entity.is(ConventionalEntityTypeTags.TELEPORTING_NOT_SUPPORTED) || entity.is(ConventionalEntityTypeTags.BOSSES);
    }

    /** Atira a vítima para um lugar qualquer num quadrado de tantos blocos de lado; o jogador vê um clarão. */
    public static boolean hurl(ServerLevel level, LivingEntity victim, int range) {
        if (isAnchored(victim) || !victim.isAlive()) return false;
        RandomSource random = level.getRandom();
        Vec3 from = victim.position();
        for (int i = 0; i < range; i++) {
            double x = from.x + (random.nextDouble() - 0.5) * range, z = from.z + (random.nextDouble() - 0.5) * range;
            double y = Math.clamp(from.y + random.nextInt(range) - 8.0, level.getMinY(), level.getMinY() + level.getLogicalHeight() - 1.0);
            if (victim.isPassenger()) victim.stopRiding();
            if (!victim.randomTeleport(x, y, z, true, state -> false)) continue;
            level.gameEvent(GameEvent.TELEPORT, from, GameEvent.Context.of(victim));
            level.playSound(null, from.x, from.y, from.z, SoundEvents.CHORUS_FRUIT_TELEPORT, SoundSource.PLAYERS, 1.0F, 1.0F);
            victim.playSound(SoundEvents.CHORUS_FRUIT_TELEPORT, 1.0F, 1.0F);
            if (victim instanceof ServerPlayer player) RiftFlash.send(player);
            return true;
        }
        return false;
    }

    /** Leva quem lançou a pérola até onde ela caiu; falso = já não está lá para ir. */
    static boolean carry(ServerLevel level, Entity thrower, Vec3 to) {
        if (thrower.level() != level || !thrower.isAlive() || thrower instanceof LivingEntity living && living.isSleeping()) return false;
        if (thrower instanceof ServerPlayer player) {
            if (!player.connection.isAcceptingMessages()) return false;
            if (player.isPassenger()) player.stopRiding();
            player.teleport(new TeleportTransition(level, to, Vec3.ZERO, 0.0F, 0.0F, Relative.ROTATION, TeleportTransition.DO_NOTHING));
        } else {
            thrower.teleport(new TeleportTransition(level, to, Vec3.ZERO, thrower.getYRot(), thrower.getXRot(), TeleportTransition.DO_NOTHING));
        }
        thrower.resetFallDistance();
        if (thrower instanceof LivingEntity living) living.resetCurrentImpulseContext();
        return true;
    }

    /** Uma vez em vinte vem um endermite junto. */
    static void mite(ServerLevel level, Entity where) {
        if (level.getRandom().nextFloat() >= 0.05F || !level.isSpawningMonsters() || level.getDifficulty() == Difficulty.PEACEFUL) return;
        Entity mite = EntityTypes.ENDERMITE.create(level, EntitySpawnReason.TRIGGERED);
        if (mite == null) return;
        mite.snapTo(where.getX(), where.getY(), where.getZ(), where.getYRot(), where.getXRot());
        level.addFreshEntity(mite);
    }

    /** A coluna de partículas onde a pérola se quebra. */
    static void burst(ServerLevel level, ParticleOptions particle, Vec3 at) {
        level.sendParticles(particle, at.x, at.y, at.z, 32, 0.1, 0.6, 0.1, 0.4);
    }
}
