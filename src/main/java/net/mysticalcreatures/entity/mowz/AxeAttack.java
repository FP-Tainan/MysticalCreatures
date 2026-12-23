package net.mysticalcreatures.entity.mowz;

import net.minecraft.core.BlockPos;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;

/** O golpe do Machado de Mil Metais na mão de um jogador: o arco largo, ou a pancada no chão que abre uma onda à frente. */
public class AxeAttack extends MagicEffect {
    public static final int SWING = 24, SLAM = 30;
    private static final double SPREAD = 1.0995574;
    private static final EntityDataAccessor<Boolean> VERTICAL = SynchedEntityData.defineId(AxeAttack.class, EntityDataSerializers.BOOLEAN);
    private ItemStack axe = ItemStack.EMPTY;
    private float quakeYaw;
    private double ground;

    public AxeAttack(EntityType<? extends AxeAttack> type, Level level) {
        super(type, level);
    }

    public static void swing(ServerLevel level, Player player, ItemStack axe, boolean vertical) {
        AxeAttack attack = new AxeAttack(MowzEntities.AXE_ATTACK, level);
        attack.setCaster(player);
        attack.axe = axe.copy();
        attack.entityData.set(VERTICAL, vertical);
        attack.follow(player);
        level.addFreshEntity(attack);
    }

    public boolean isVertical() {
        return this.entityData.get(VERTICAL);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(VERTICAL, false);
    }

    private void follow(LivingEntity caster) {
        this.setPos(caster.getX(), caster.getEyeY(), caster.getZ());
        this.setYRot(caster.getYRot());
        this.setXRot(caster.getXRot());
    }

    @Override
    public void tick() {
        super.tick();
        LivingEntity caster = this.caster();
        if (caster != null) this.follow(caster);
        if (!(this.level() instanceof ServerLevel level)) return;
        if (!(caster instanceof Player player) || !player.isAlive() || this.tickCount > (this.isVertical() ? SLAM : SWING)) {
            this.discard();
            return;
        }
        if (this.tickCount == 7) this.sound("wroughtnaut.whoosh", 0.7F, 1.1F);
        if (!this.isVertical()) {
            if (this.tickCount == SWING / 2 - 1) this.chop(level, player, 7.0F / 9.0F, 4.0, 160.0F);
            return;
        }
        if (this.tickCount == SLAM / 2 - 1) {
            this.chop(level, player, 1.0F, 4.5, 40.0F);
            this.quakeYaw = this.getYRot();
            this.ground = player.getY();
            this.sound("wroughtnaut.axe_land", 0.3F, 0.5F);
            this.playSound(SoundEvents.GENERIC_EXPLODE.value(), 2.0F, 0.9F + this.random.nextFloat() * 0.1F);
        } else if (this.tickCount == SLAM / 2 + 1) {
            Shake.send(level, this.position(), 10.0F, 0.05F, 0, 10);
        }
        if (this.tickCount >= SLAM / 2) this.quake(level, player, this.tickCount - 15);
    }

    private void chop(ServerLevel level, Player player, float power, double range, float arc) {
        boolean any = false;
        for (Entity other : level.getEntities(player, this.getBoundingBox().inflate(range, 2.0, range), Entity::isAttackable)) {
            if (other instanceof MagicEffect || other.isPassengerOfSameVehicle(player) || !other.isAlive()) continue;
            double dx = other.getX() - this.getX(), dz = other.getZ() - this.getZ();
            float off = Mth.wrapDegrees((float) Math.toDegrees(Mth.atan2(dz, dx)) - 90.0F - this.getYRot());
            if (Math.sqrt(dx * dx + dz * dz) - other.getBbWidth() / 2.0F > range || Math.abs(off) > arc / 2.0F || !this.reaches(other)) continue;
            DamageSource source = this.damageSources().playerAttack(player);
            float damage = EnchantmentHelper.modifyDamage(level, this.axe, other, source, (float) player.getAttributeValue(Attributes.ATTACK_DAMAGE) * power);
            if (other.hurtServer(level, source, damage)) {
                EnchantmentHelper.doPostAttackEffects(level, other, source);
                if (other instanceof LivingEntity living) player.setLastHurtMob(living);
            }
            any = true;
        }
        if (any) this.sound("wroughtnaut.axe_hit", 0.3F, 0.5F);
    }

    /** A onda anda um bloco por tick, puxa quem está no chão para perto e levanta os blocos. */
    private void quake(ServerLevel level, Player player, int distance) {
        double facing = Math.toRadians(this.quakeYaw + 90.0F);
        int points = Mth.ceil(distance * SPREAD);
        float factor = 1.0F - distance / 16.0F;
        for (int i = 0; i < points; i++) {
            double angle = (points == 1 ? 0.0 : i / (points - 1.0) - 0.5) * SPREAD + facing, vx = Math.cos(angle), vz = Math.sin(angle), x = this.getX() + vx * distance, z = this.getZ() + vz * distance;
            for (LivingEntity other : level.getEntitiesOfClass(LivingEntity.class, new AABB(x - 1.5, this.ground - 0.2, z - 1.5, x + 1.5, this.ground + 1.0, z + 1.5), other -> other != player && other.onGround())) {
                if (!this.reaches(other) || !other.hurtServer(level, this.damageSources().playerAttack(player), factor * 5.0F + 1.0F)) continue;
                double hold = 1.0 - other.getAttributeValue(Attributes.KNOCKBACK_RESISTANCE), pull = -4.0 * (1.0F - factor) * hold;
                other.setDeltaMovement(other.getDeltaMovement().add(vx * pull, 0.15 * hold, vz * pull));
                other.needsSync = true;
            }
            if (this.random.nextBoolean()) PopBlock.hop(level, BlockPos.containing(x, this.ground - 0.5, z), 0.3F);
        }
    }
}
