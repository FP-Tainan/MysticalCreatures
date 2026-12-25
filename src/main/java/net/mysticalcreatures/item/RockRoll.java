package net.mysticalcreatures.item;

import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentSyncPredicate;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import net.mysticalcreatures.MysticalCreatures;

/**
 * O rolar do peitoral rochoso: quem o veste e corre vira uma bola de pedra por um segundo e meio, e segue rolando enquanto correr. Agachar
 * para na hora. O servidor diz até quando ele rola, e cada cliente move o próprio jogador.
 */
public final class RockRoll {
    public static final int ROLLS = 30;
    private static final int REST = 20;
    /** O instante do mundo em que o giro acaba, para todos verem. */
    private static AttachmentType<Long> UNTIL;

    private RockRoll() {}

    static void register() {
        UNTIL = AttachmentRegistry.<Long>builder().syncWith(ByteBufCodecs.VAR_LONG.cast(), AttachmentSyncPredicate.all()).buildAndRegister(MysticalCreatures.id("rock_roll"));
    }

    private static boolean wears(LivingEntity entity) {
        return entity.getItemBySlot(EquipmentSlot.CHEST).is(AlexItems.ROCKY_CHESTPLATE);
    }

    private static long left(LivingEntity entity) {
        return entity.getAttachedOrElse(UNTIL, Long.MIN_VALUE / 2) - entity.level().getGameTime();
    }

    public static boolean isRolling(LivingEntity entity) {
        return UNTIL != null && entity instanceof Player && left(entity) > 0 && wears(entity);
    }

    private static boolean may(Player player) {
        return !player.isShiftKeyDown() && !player.getAbilities().flying && !player.isPassenger() && !player.isSpectator() && !player.isFallFlying();
    }

    /** Nos dois lados, a cada tick. */
    public static void tick(LivingEntity entity) {
        if (!(entity instanceof Player player) || UNTIL == null) return;
        long left = left(player);
        if (player.level() instanceof ServerLevel level) {
            boolean ready = wears(player) && may(player);
            if (left > 0) {
                if (!ready) player.setAttached(UNTIL, level.getGameTime());
                else if (left <= 2 && player.isSprinting()) player.setAttached(UNTIL, level.getGameTime() + 10);
            } else if (ready && player.isSprinting() && left <= -REST) {
                player.setAttached(UNTIL, level.getGameTime() + ROLLS);
            }
        }
        if (!isRolling(player)) return;
        if (player.level() instanceof ServerLevel level) crush(level, player);
        if (player.isLocalInstanceAuthoritative()) push(player);
    }

    private static void crush(ServerLevel level, Player player) {
        for (LivingEntity other : level.getEntitiesOfClass(LivingEntity.class, player.getBoundingBox().inflate(1.0), other -> other != player && other.isAlive() && !player.isAlliedTo(other) && !other.isAlliedTo(player))) {
            if (other instanceof Player rival && !player.canHarmPlayer(rival)) continue;
            other.hurtServer(level, level.damageSources().mobAttack(player), 2.0F + player.getRandom().nextFloat());
        }
        if (player.fallDistance > 3.0) player.fallDistance -= 0.5;
    }

    private static void push(Player player) {
        boolean wet = player.isInWater();
        Vec3 pace = player.getDeltaMovement();
        if (!player.onGround()) pace = pace.multiply(0.9, 1.0, 0.9);
        float yaw = player.getYRot() * Mth.DEG_TO_RAD, power = wet ? 0.05F : 0.15F;
        double up = wet ? pace.y - 0.015 : left(player) >= ROLLS && player.onGround() ? 0.27 : pace.y;
        player.setDeltaMovement(pace.x - Mth.sin(yaw) * power, up, pace.z + Mth.cos(yaw) * power);
    }
}
