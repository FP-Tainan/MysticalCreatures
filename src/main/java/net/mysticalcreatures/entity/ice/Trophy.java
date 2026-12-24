package net.mysticalcreatures.entity.ice;

import net.minecraft.core.BlockPos;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;
import net.mysticalcreatures.item.IceItems;

/** A caveira posta no chão ou pendurada na parede, do dragão e das outras criaturas do Ice and Fire. */
public final class Trophy extends Entity {
    /** De quem é. */
    public enum Head {
        FIRE_DRAGON, ICE_DRAGON, LIGHTNING_DRAGON, HIPPOGRYPH, AMPHITHERE, CYCLOPS, COCKATRICE, STYMPHALIAN_BIRD, TROLL, SEA_SERPENT, HYDRA;

        public boolean isDragon() {
            return this.ordinal() < 3;
        }

        public Element element() {
            return Element.values()[Math.min(this.ordinal(), 2)];
        }
    }

    private static final EntityDataAccessor<Integer> HEAD = SynchedEntityData.defineId(Trophy.class, EntityDataSerializers.INT);
    /** A idade do dragão que a tinha. */
    private static final EntityDataAccessor<Integer> DAYS = SynchedEntityData.defineId(Trophy.class, EntityDataSerializers.INT);

    public Trophy(EntityType<? extends Trophy> type, Level level) {
        super(type, level);
        this.setNoGravity(true);
    }

    public static Trophy place(ServerLevel level, BlockPos pos, Head head, int days, float yaw) {
        Trophy trophy = new Trophy(IceEntities.TROPHY, level);
        trophy.entityData.set(HEAD, head.ordinal());
        trophy.entityData.set(DAYS, days);
        trophy.snapTo(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5, yaw, 0.0F);
        level.addFreshEntity(trophy);
        return trophy;
    }

    public Head head() {
        return Head.values()[Math.clamp(this.entityData.get(HEAD), 0, Head.values().length - 1)];
    }

    public int days() {
        return this.entityData.get(DAYS);
    }

    /** Sem chão debaixo, está na parede. */
    public boolean isOnWall() {
        return this.level().isEmptyBlock(this.blockPosition().below());
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        builder.define(HEAD, 0);
        builder.define(DAYS, 75);
    }

    @Override
    public void onSyncedDataUpdated(EntityDataAccessor<?> accessor) {
        super.onSyncedDataUpdated(accessor);
        if (HEAD.equals(accessor) || DAYS.equals(accessor)) this.refreshDimensions();
    }

    /** A do ancião ocupa quase dois blocos e meio. */
    @Override
    public EntityDimensions getDimensions(Pose pose) {
        if (!this.head().isDragon()) return EntityDimensions.scalable(0.85F, 0.85F);
        float size = Math.clamp(Dragon.sizeAt(this.days()) / 12.5F, 0.35F, 2.5F);
        return EntityDimensions.scalable(0.9F * size, 0.65F * size);
    }

    @Override
    public boolean isPickable() {
        return !this.isRemoved();
    }

    @Override
    public ItemStack getPickResult() {
        return this.head().isDragon() ? IceItems.skull(this.head().element(), this.days()) : new ItemStack(IceItems.SKULLS.get(this.head()));
    }

    /** Agachado, o clique a vira para o rumo de quem clica. */
    @Override
    public InteractionResult interact(Player player, InteractionHand hand, Vec3 at) {
        if (!player.isShiftKeyDown()) return super.interact(player, hand, at);
        this.setYRot(player.getYRot());
        return InteractionResult.SUCCESS;
    }

    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float damage) {
        if (this.isRemoved()) return false;
        if (!source.isCreativePlayer()) this.spawnAtLocation(level, this.getPickResult());
        this.discard();
        return true;
    }

    @Override
    protected void addAdditionalSaveData(ValueOutput output) {
        output.putString("Head", this.head().name());
        output.putInt("Days", this.days());
    }

    @Override
    protected void readAdditionalSaveData(ValueInput input) {
        String name = input.getStringOr("Head", Head.FIRE_DRAGON.name());
        for (Head head : Head.values()) {
            if (head.name().equals(name)) this.entityData.set(HEAD, head.ordinal());
        }
        this.entityData.set(DAYS, input.getIntOr("Days", 75));
    }
}
