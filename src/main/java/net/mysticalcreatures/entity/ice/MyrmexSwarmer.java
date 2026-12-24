package net.mysticalcreatures.entity.ice;

import java.util.UUID;
import net.minecraft.core.UUIDUtil;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;
import net.mysticalcreatures.entity.Creature;
import org.jspecify.annotations.Nullable;

/** A voadora do enxame: miúda, chamada pelo cajado do enxame, briga por quem a chamou e vive um minuto e meio. */
public final class MyrmexSwarmer extends MyrmexRoyal {
    static final int LIFE = 1800;
    private @Nullable UUID summoner;
    private int age;

    public MyrmexSwarmer(EntityType<? extends Creature> type, Level level) {
        super(type, level);
    }

    @Override
    protected int rank() {
        return 0;
    }

    @Override
    protected void registerGoals() {
        this.targetSelector.addGoal(1, new HurtByTargetGoal(this));
    }

    public void setSummoner(LivingEntity summoner) {
        this.summoner = summoner.getUUID();
    }

    private @Nullable LivingEntity summoner() {
        return this.summoner != null && this.level() instanceof ServerLevel level && level.getEntity(this.summoner) instanceof LivingEntity living ? living : null;
    }

    /** Está do lado de quem a chamou, das irmãs de enxame e dos bichos do mesmo dono. */
    @Override
    protected boolean considersEntityAsAlly(Entity other) {
        if (this.summoner == null) return super.considersEntityAsAlly(other);
        if (this.summoner.equals(other.getUUID()) || other instanceof MyrmexSwarmer sister && this.summoner.equals(sister.summoner)) return true;
        return other instanceof OwnableEntity pet && pet.getOwnerReference() != null && this.summoner.equals(pet.getOwnerReference().getUUID()) || super.considersEntityAsAlly(other);
    }

    @Override
    public boolean canAttack(LivingEntity target) {
        return !this.isAlliedTo(target) && super.canAttack(target);
    }

    @Override
    protected void airs(ServerLevel level) {
        if (++this.age > LIFE) {
            level.sendParticles(ParticleTypes.POOF, this.getX(), this.getY(0.5), this.getZ(), 6, 0.2, 0.2, 0.2, 0.02);
            this.discard();
            return;
        }
        if (!this.isFlying()) this.setFlying(true);
        LivingEntity lord = this.summoner();
        LivingEntity target = this.getTarget();
        if (target != null && (!target.isAlive() || this.isAlliedTo(target))) this.setTarget(target = null);
        if (target == null && lord != null) {
            LivingEntity foe = lord.getLastHurtByMob() != null ? lord.getLastHurtByMob() : lord.getLastHurtMob();
            if (foe != null && foe.isAlive() && foe.distanceToSqr(this) < 1024.0 && this.canAttack(foe) && !(foe instanceof Player player && player.hasInfiniteMaterials())) this.setTarget(foe);
        }
        if (this.getTarget() != null || this.course != null && this.tickCount % 30 != 0) return;
        Vec3 around = lord != null ? lord.position() : this.position();
        this.course = around.add(this.random.nextGaussian() * 2.5, 1.5 + this.random.nextDouble() * 2.0, this.random.nextGaussian() * 2.5);
    }

    @Override
    protected @Nullable String lootName() {
        return null;
    }

    @Override
    protected void addAdditionalSaveData(ValueOutput output) {
        super.addAdditionalSaveData(output);
        output.storeNullable("Summoner", UUIDUtil.CODEC, this.summoner);
        output.putInt("Age", this.age);
    }

    @Override
    protected void readAdditionalSaveData(ValueInput input) {
        super.readAdditionalSaveData(input);
        this.summoner = input.read("Summoner", UUIDUtil.CODEC).orElse(null);
        this.age = input.getIntOr("Age", 0);
    }
}
