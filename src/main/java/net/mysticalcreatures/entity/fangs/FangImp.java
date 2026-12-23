package net.mysticalcreatures.entity.fangs;

import net.minecraft.core.BlockPos;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.mysticalcreatures.entity.Creature;
import net.mysticalcreatures.item.FangItems;
import org.jspecify.annotations.Nullable;

/** O imp do forcado: levanta voo ao ver o jogador, roda em volta e investe, deixando uma marca de fogo a cada estocada. */
public class FangImp extends Skirmisher {
    public static final int DASH = 15, LAUNCH = 8, COOLDOWN = 55;
    private static final EntityDataAccessor<Boolean> FLYING = SynchedEntityData.defineId(FangImp.class, EntityDataSerializers.BOOLEAN);
    private int cooldown, flee;
    private @Nullable LivingEntity victim;

    public FangImp(EntityType<? extends Creature> type, Level level) {
        super(type, level);
        this.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(FangItems.FIRE_PITCHFORK));
        this.setDropChance(EquipmentSlot.MAINHAND, 0.0F);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(FLYING, false);
    }

    @Override
    public boolean isFlying() {
        return this.entityData.get(FLYING);
    }

    @Override
    public boolean causeFallDamage(double distance, float multiplier, DamageSource source) {
        return !this.isFlying() && super.causeFallDamage(distance, multiplier, source);
    }

    /** A investida. */
    public void dash(LivingEntity target) {
        this.victim = target;
        this.cooldown = COOLDOWN;
        this.act(Action.DASH, DASH);
    }

    @Override
    protected void onAct(ServerLevel level, Action action, int tick) {
        LivingEntity target = this.victim;
        if (tick < LAUNCH || target == null || !target.isAlive()) return;
        if (tick == LAUNCH) {
            double dx = target.getX() - this.getX(), dz = target.getZ() - this.getZ(), distance = Math.sqrt(dx * dx + dz * dz);
            if (distance > 0.01) this.setDeltaMovement(dx / distance * 0.9, 0.12, dz / distance * 0.9);
            this.getNavigation().stop();
        }
        if (this.getBoundingBox().inflate(0.15).intersects(target.getBoundingBox())) {
            this.victim = null;
            this.strike(level, target);
            // o forcado na mão já marca quem ele acerta
            if (!(this.getMainHandItem().getItem() instanceof FangItems.Pitchfork)) FangEffects.brand(target, this, false);
        }
    }

    @Override
    protected void onActEnd(ServerLevel level, Action action) {
        this.victim = null;
        this.flee = 15;
    }

    @Override
    protected void tickMind(ServerLevel level) {
        if (this.cooldown > 0) this.cooldown--;
        LivingEntity target = this.getTarget();
        boolean fighting = target != null && target.isAlive();
        if (fighting != this.isFlying()) {
            this.entityData.set(FLYING, fighting);
            this.setNoGravity(fighting);
            if (!fighting && this.getDeltaMovement().y < 0.0) this.setDeltaMovement(this.getDeltaMovement().multiply(1.0, 0.0, 1.0));
            this.resetFallDistance();
        }
        if (!fighting) return;
        this.resetFallDistance();
        this.hover();
        if (this.acting()) return;
        if (this.flee > 0) {
            this.flee--;
            this.retreat(target.position(), 0.22, 0.22);
            return;
        }
        double distance = this.distanceTo(target);
        if (this.cooldown == 0 && distance <= 4.0 && distance >= 1.5) {
            this.dash(target);
        } else if (distance > 6.5) {
            this.face(target.position());
            this.steer(target.position(), 0.26, 0.2);
        } else {
            this.orbit(target.position(), 3.5, 0.02, 0.24);
        }
    }

    /** Paira a pouco mais de um bloco do chão, subindo e descendo. */
    private void hover() {
        double ground = this.getY();
        BlockPos base = this.blockPosition();
        for (int i = 0; i <= 10; i++) {
            if (this.level().getBlockState(base.below(i)).isAir()) continue;
            ground = base.getY() - i + 1.0;
            break;
        }
        double lift = (ground + 1.3 + Mth.sin(this.tickCount * 0.08F) * 0.6 - this.getY()) * 0.06 + (this.onGround() ? 0.12 : 0.0);
        Vec3 now = this.getDeltaMovement();
        this.setDeltaMovement(now.x, Math.clamp(now.y + lift, -0.3, 0.3), now.z);
    }

    @Override
    public void look(FangLook look, float partialTick) {
        super.look(look, partialTick);
        if (this.isFlying()) look.pose = this.pace() > RUN ? "fly_fast" : "fly";
        look.items.put("rightItem", this.getMainHandItem());
    }
}
