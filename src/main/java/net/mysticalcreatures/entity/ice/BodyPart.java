package net.mysticalcreatures.entity.ice;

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
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Um pedaço do corpo de uma criatura grande demais para uma caixa só: a cabeça, as asas, a cauda. Não se vê; o golpe e o clique que
 * recebe passam para o dono do corpo. Cada lado o põe no lugar sozinho, a cada tick, a partir do corpo.
 */
public final class BodyPart extends Entity {
    /** Quem tem o corpo em pedaços. */
    public interface Body {
        int partCount();

        /** O pé do pedaço, no mundo. */
        Vec3 partAt(int index);

        EntityDimensions partSize(int index);

        /** Quanto do golpe dado neste pedaço chega ao corpo. */
        float partShare(int index);

        /** O golpe que acertou este pedaço. */
        default boolean hurtPart(ServerLevel level, DamageSource source, float damage, int index) {
            return ((Entity) this).hurtServer(level, source, damage * this.partShare(index));
        }
    }

    private static final EntityDataAccessor<Integer> OWNER = SynchedEntityData.defineId(BodyPart.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> INDEX = SynchedEntityData.defineId(BodyPart.class, EntityDataSerializers.INT);
    private EntityDimensions size = EntityDimensions.scalable(0.5F, 0.5F);

    public BodyPart(EntityType<? extends BodyPart> type, Level level) {
        super(type, level);
        this.setNoGravity(true);
    }

    /** Põe os pedaços que faltam no mundo e tira os que sobram; {@code parts} é onde o dono os guarda. */
    public static <T extends Entity & Body> void attach(ServerLevel level, T body, BodyPart[] parts) {
        for (int i = 0; i < parts.length; i++) {
            if (i >= body.partCount()) {
                if (parts[i] != null) parts[i].discard();
                parts[i] = null;
                continue;
            }
            if (parts[i] != null && !parts[i].isRemoved()) continue;
            BodyPart part = new BodyPart(IceEntities.BODY_PART, level);
            part.entityData.set(OWNER, body.getId());
            part.entityData.set(INDEX, i);
            part.follow(body);
            parts[i] = level.addFreshEntity(part) ? part : null;
        }
    }

    public static void detach(BodyPart[] parts) {
        for (int i = 0; i < parts.length; i++) {
            if (parts[i] != null) parts[i].discard();
            parts[i] = null;
        }
    }

    public @Nullable Entity owner() {
        return this.level().getEntity(this.entityData.get(OWNER));
    }

    public int index() {
        return this.entityData.get(INDEX);
    }

    private void follow(Body body) {
        int index = this.index();
        if (index >= body.partCount()) return;
        EntityDimensions size = body.partSize(index);
        if (size.width() != this.size.width() || size.height() != this.size.height()) {
            this.size = size;
            this.refreshDimensions();
        }
        this.setPos(body.partAt(index));
    }

    @Override
    public void tick() {
        this.setOldPosAndRot();
        if (this.owner() instanceof Body body && !((Entity) body).isRemoved()) this.follow(body);
        else if (!this.level().isClientSide()) this.discard();
    }

    @Override
    public EntityDimensions getDimensions(Pose pose) {
        return this.size == null ? super.getDimensions(pose) : this.size;
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        builder.define(OWNER, 0);
        builder.define(INDEX, 0);
    }

    @Override
    public Entity getGraphRoot() {
        Entity owner = this.owner();
        return owner == null ? super.getGraphRoot() : owner.getGraphRoot();
    }

    /** Quem está montado não esbarra a mira no próprio dragão. */
    @Override
    public boolean isPickable() {
        Entity owner = this.owner();
        return owner != null && !(this.level().isClientSide() && owner.hasPassenger(rider -> rider instanceof Player player && player.isLocalPlayer()));
    }

    @Override
    public boolean canBeHitByProjectile() {
        Entity owner = this.owner();
        return owner != null && owner.getControllingPassenger() == null && super.canBeHitByProjectile();
    }

    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float damage) {
        Entity owner = this.owner();
        return owner instanceof Body body && source.getEntity() != owner && this.index() < body.partCount() && body.hurtPart(level, source, damage, this.index());
    }

    @Override
    public InteractionResult interact(Player player, InteractionHand hand, Vec3 at) {
        Entity owner = this.owner();
        if (owner == null) return InteractionResult.PASS;
        InteractionResult result = owner.interact(player, hand, at);
        ItemStack stack = player.getItemInHand(hand);
        // o item que age sobre a criatura também vale no pedaço
        return result.consumesAction() || stack.isEmpty() || !(owner instanceof LivingEntity living) ? result : stack.interactLivingEntity(player, living, hand);
    }

    @Override
    public @Nullable ItemStack getPickResult() {
        Entity owner = this.owner();
        return owner == null ? null : owner.getPickResult();
    }

    @Override
    public boolean shouldBeSaved() {
        return false;
    }

    @Override
    protected void readAdditionalSaveData(ValueInput input) {}

    @Override
    protected void addAdditionalSaveData(ValueOutput output) {}
}
