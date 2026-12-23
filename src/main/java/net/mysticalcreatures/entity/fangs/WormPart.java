package net.mysticalcreatures.entity.fangs;

import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import org.jspecify.annotations.Nullable;

/** Um pedaço do corpo do verme roxo: não se vê, e o que o fere fere o verme. O verme o põe no lugar a cada tick. */
public class WormPart extends Entity {
    private static final EntityDataAccessor<Integer> INDEX = SynchedEntityData.defineId(WormPart.class, EntityDataSerializers.INT);
    private @Nullable PurpleWorm worm;

    public WormPart(EntityType<? extends WormPart> type, Level level) {
        super(type, level);
        this.noPhysics = true;
    }

    WormPart(PurpleWorm worm, int index) {
        this(FangEntities.WORM_PART, worm.level());
        this.worm = worm;
        this.entityData.set(INDEX, index);
        this.refreshDimensions();
    }

    public @Nullable PurpleWorm worm() {
        return this.worm;
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        builder.define(INDEX, 0);
    }

    @Override
    public void onSyncedDataUpdated(EntityDataAccessor<?> accessor) {
        super.onSyncedDataUpdated(accessor);
        if (INDEX.equals(accessor)) this.refreshDimensions();
    }

    @Override
    public EntityDimensions getDimensions(Pose pose) {
        float size = PurpleWorm.SIZES[Math.clamp(this.entityData.get(INDEX), 0, PurpleWorm.SIZES.length - 1)];
        return EntityDimensions.scalable(size, size);
    }

    @Override
    public void tick() {
        super.tick();
        if (!this.level().isClientSide() && (this.worm == null || this.worm.isRemoved() || !this.worm.isAlive())) this.discard();
    }

    @Override
    public boolean isPickable() {
        return true;
    }

    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float damage) {
        return this.worm != null && this.worm.hurtServer(level, source, damage);
    }

    /** O golpe de um jogador vai inteiro para o verme, com encantamentos e tudo. */
    @Override
    public boolean skipAttackInteraction(Entity source) {
        if (this.worm != null && source instanceof Player player) player.attack(this.worm);
        return true;
    }

    /** Para os projéteis do próprio verme, o pedaço é ele. */
    @Override
    public Entity getGraphRoot() {
        return this.worm != null ? this.worm.getGraphRoot() : super.getGraphRoot();
    }

    @Override
    public boolean isNoGravity() {
        return true;
    }

    @Override
    protected void readAdditionalSaveData(ValueInput input) {}

    @Override
    protected void addAdditionalSaveData(ValueOutput output) {}
}
