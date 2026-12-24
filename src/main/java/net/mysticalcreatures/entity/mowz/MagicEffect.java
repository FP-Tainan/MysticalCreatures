package net.mysticalcreatures.entity.mowz;

import java.util.List;
import java.util.function.Predicate;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.mysticalcreatures.MysticalCreatures;
import org.jspecify.annotations.Nullable;

/** A magia solta por alguém: vive poucos segundos, não se grava e sabe quem a soltou nos dois lados. */
public abstract class MagicEffect extends Entity {
    private static final EntityDataAccessor<Integer> CASTER = SynchedEntityData.defineId(MagicEffect.class, EntityDataSerializers.INT);

    private @Nullable LivingEntity caster;

    protected MagicEffect(EntityType<? extends MagicEffect> type, Level level) {
        super(type, level);
    }

    public void setCaster(LivingEntity caster) {
        this.caster = caster;
        this.entityData.set(CASTER, caster.getId());
    }

    public @Nullable LivingEntity caster() {
        if (this.caster != null && !this.caster.isRemoved()) return this.caster;
        return this.level().getEntity(this.entityData.get(CASTER)) instanceof LivingEntity living ? living : null;
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        builder.define(CASTER, -1);
    }

    /** Os que estão a tantos blocos daqui, contados até a borda deles. */
    protected final <T extends Entity> List<T> near(Class<T> kind, double range, Predicate<T> which) {
        return this.level().getEntitiesOfClass(kind, this.getBoundingBox().inflate(range), other -> (Entity) other != this && this.distanceTo(other) <= range + other.getBbWidth() / 2.0F && which.test(other));
    }

    /** Nada sólido entre a magia e alguma altura do alvo. */
    protected final boolean reaches(Entity target) {
        Vec3 from = this.position();
        for (int i = 0; i <= 3; i++) {
            Vec3 to = new Vec3(target.getX(), target.getY(i / 3.0), target.getZ());
            if (this.level().clip(new ClipContext(from, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this)).getType() == HitResult.Type.MISS) return true;
        }
        return false;
    }

    /** O povo do sol, que não se queima nos poderes do chefe dele. */
    protected static boolean tribe(Entity other) {
        return other instanceof Umvuthi || other instanceof Umvuthana;
    }

    protected final boolean burns(@Nullable LivingEntity caster, Entity other) {
        return other != caster && !(caster instanceof Umvuthi && tribe(other));
    }

    /** Duas dores num golpe só: a da magia e a do fogo, sem a pausa entre elas; devolve se o fogo pegou. */
    protected final boolean scorch(ServerLevel level, Entity target, float blow, float fire) {
        boolean first = target.hurtServer(level, this.damageSources().mobProjectile(this, this.caster()), blow);
        if (!(target instanceof LivingEntity living)) return false;
        if (first) living.damageCooldownTime = 0;
        return first && target.hurtServer(level, this.damageSources().onFire(), fire);
    }

    protected final void sound(String event, float volume, float pitch) {
        SoundEvent sound = MysticalCreatures.sound("mowz." + event);
        if (sound != null) this.playSound(sound, volume, pitch);
    }

    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float damage) {
        return false;
    }

    @Override
    public boolean isPickable() {
        return false;
    }

    @Override
    public void push(Entity other) {}

    @Override
    protected void readAdditionalSaveData(ValueInput input) {
        this.discard();
    }

    @Override
    protected void addAdditionalSaveData(ValueOutput output) {}
}
