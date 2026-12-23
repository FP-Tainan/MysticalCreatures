package net.mysticalcreatures.entity.fangs;

import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import org.jspecify.annotations.Nullable;

/** O bloco de gelo em volta de quem está congelado. Só enfeite: segue o preso e some com o efeito; não se grava. */
public class FrozenBox extends Entity {
    private static final EntityDataAccessor<Integer> TARGET = SynchedEntityData.defineId(FrozenBox.class, EntityDataSerializers.INT);

    public FrozenBox(EntityType<? extends FrozenBox> type, Level level) {
        super(type, level);
        this.noPhysics = true;
        this.setNoGravity(true);
    }

    static FrozenBox around(LivingEntity entity) {
        FrozenBox box = new FrozenBox(FangEntities.FROZEN_BOX, entity.level());
        box.entityData.set(TARGET, entity.getId());
        box.setPos(entity.position());
        return box;
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        builder.define(TARGET, -1);
    }

    /** Quem está dentro. */
    public @Nullable LivingEntity target() {
        return this.level().getEntity(this.entityData.get(TARGET)) instanceof LivingEntity living ? living : null;
    }

    @Override
    public void tick() {
        super.tick();
        LivingEntity target = this.target();
        if (target != null) this.setPos(target.position());
        if (!this.level().isClientSide() && (target == null || !target.isAlive() || !target.hasEffect(FangEffects.FROZEN))) this.discard();
    }

    @Override
    public boolean shouldBeSaved() {
        return false;
    }

    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float damage) {
        return false;
    }

    @Override
    protected void readAdditionalSaveData(ValueInput input) {}

    @Override
    protected void addAdditionalSaveData(ValueOutput output) {}
}
