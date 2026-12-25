package net.mysticalcreatures.entity.alex;

import java.util.Comparator;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Bucketable;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemUtils;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;
import net.mysticalcreatures.entity.Creature;
import net.mysticalcreatures.item.AlexItems;
import org.jspecify.annotations.Nullable;

/**
 * O bacalhau cósmico: nada no ar do End em cardume, girando em volta do mais velho. Quando um se fere, o cardume inteiro some e aparece
 * em outro lugar.
 */
public final class CosmicCod extends AlexCreature implements Bucketable {
    private static final int FROM_BUCKET = MARK;
    /** O cardume: quantos no máximo, até onde um acha o outro, e quantos ticks depois do golpe todos somem. */
    public static final int SCHOOL = 15, VANISH = 5;
    private static final double SIGHT = 16.0;
    private @Nullable CosmicCod leader;
    private int vanish, still, circle;

    public CosmicCod(EntityType<? extends Creature> type, Level level) {
        super(type, level);
    }

    @Override
    protected void registerGoals() {}

    @Override
    protected boolean floats() {
        return true;
    }

    @Override
    public boolean causeFallDamage(double distance, float multiplier, DamageSource source) {
        return false;
    }

    @Override
    protected boolean considersEntityAsAlly(Entity other) {
        return other instanceof CosmicCod || super.considersEntityAsAlly(other);
    }

    /** Os do mesmo cardume, do mais velho ao mais novo, com ele no meio. */
    private List<CosmicCod> school() {
        return this.level().getEntitiesOfClass(CosmicCod.class, this.getBoundingBox().inflate(SIGHT), Entity::isAlive).stream().sorted(Comparator.comparingInt(Entity::getId)).limit(SCHOOL).toList();
    }

    public @Nullable CosmicCod leader() {
        return this.leader;
    }

    @Override
    protected void tickMind(ServerLevel level) {
        super.tickMind(level);
        if (this.vanish > 0 && --this.vanish == 0) this.scatter(level);
        if (this.leader == null || !this.leader.isAlive() || (this.tickCount + this.getId()) % 40 == 0) {
            List<CosmicCod> school = this.school();
            this.leader = school.isEmpty() ? this : school.getFirst();
        }
        if (this.leader == this) {
            // de tempos em tempos o mais velho para, e os outros fecham a bola em volta dele
            if (this.circle > 0) {
                this.circle--;
                this.setDeltaMovement(this.getDeltaMovement().scale(0.8));
            } else {
                this.roam(0.24, 0.08, 0.0F, 3.0, 12.0);
                if (++this.still > 200 && this.random.nextInt(100) == 0) {
                    this.still = 0;
                    this.circle = 200;
                }
            }
        } else {
            CosmicCod head = this.leader;
            double wide = head.circle > 0 ? 1.6 + this.getId() % 3 * 0.5 : 2.2 + this.getId() % 4 * 0.6;
            double angle = this.level().getGameTime() * (head.circle > 0 ? 0.12 : 0.04) + this.getId() * 2.4;
            Vec3 at = head.position().add(Math.cos(angle) * wide, Math.sin(this.getId() * 1.7) * 1.2, Math.sin(angle) * wide);
            this.glide(at, this.distanceToSqr(head) > 64.0 ? 0.5 : 0.32, 0.12, 0.0F);
        }
        this.point(this.getDeltaMovement(), 20.0F, 10.0F);
    }

    /** O golpe em um assusta todos. */
    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float damage) {
        boolean hurt = super.hurtServer(level, source, damage);
        if (hurt && source.getEntity() instanceof LivingEntity) for (CosmicCod other : this.school()) if (other.vanish == 0 && other.isAlive()) {
            other.vanish = VANISH;
            // o que vai na frente escolhe para onde; morto, escolhe o seguinte
            other.leader = null;
        }
        return hurt;
    }

    /** O primeiro que some leva os outros consigo. */
    private void scatter(ServerLevel level) {
        List<CosmicCod> school = this.school().stream().filter(other -> other == this || other.vanish > 0).toList();
        for (int i = 0; i < 12; i++) {
            double angle = this.random.nextDouble() * Math.PI * 2.0, far = 12.0 + this.random.nextDouble() * 20.0;
            Vec3 way = new Vec3(Math.cos(angle) * far, this.random.nextInt(17) - 8, Math.sin(angle) * far);
            BlockPos to = BlockPos.containing(this.position().add(way));
            if (!level.hasChunkAt(to) || to.getY() <= level.getMinY() || !level.isEmptyBlock(to) || !level.isEmptyBlock(to.above())) continue;
            for (CosmicCod other : school) {
                other.vanish = 0;
                level.sendParticles(ParticleTypes.PORTAL, other.getX(), other.getY(0.5), other.getZ(), 8, 0.3, 0.2, 0.3, 0.3);
                Vec3 there = other.position().add(way);
                other.teleportTo(there.x, level.isEmptyBlock(BlockPos.containing(there)) ? there.y : to.getY(), there.z);
                if (!level.noCollision(other)) other.teleportTo(to.getX() + 0.5, to.getY(), to.getZ() + 0.5);
                level.sendParticles(ParticleTypes.PORTAL, other.getX(), other.getY(0.5), other.getZ(), 8, 0.3, 0.2, 0.3, 0.3);
            }
            this.playSound(SoundEvents.ENDERMAN_TELEPORT, 0.8F, 1.6F);
            return;
        }
    }

    // ---------------------------------------------------------------- na mão

    @Override
    protected InteractionResult mobInteract(Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (!stack.is(Items.BUCKET) && !stack.is(Items.WATER_BUCKET) || !this.isAlive()) return super.mobInteract(player, hand);
        this.playSound(this.getPickupSound(), 1.0F, 1.0F);
        if (!this.level().isClientSide()) {
            ItemStack bucket = this.getBucketItemStack();
            this.saveToBucketTag(bucket);
            player.setItemInHand(hand, ItemUtils.createFilledResult(stack, player, bucket, false));
            this.discard();
        }
        return InteractionResult.SUCCESS;
    }

    @Override
    public boolean fromBucket() {
        return this.marked(FROM_BUCKET);
    }

    @Override
    public void setFromBucket(boolean fromBucket) {
        this.mark(FROM_BUCKET, fromBucket);
    }

    @Override
    @SuppressWarnings("deprecation")
    public void saveToBucketTag(ItemStack bucket) {
        Bucketable.saveDefaultDataToBucketTag(this, bucket);
    }

    @Override
    @SuppressWarnings("deprecation")
    public void loadFromBucketTag(CompoundTag tag) {
        Bucketable.loadDefaultDataFromBucketTag(this, tag);
    }

    @Override
    public ItemStack getBucketItemStack() {
        return new ItemStack(AlexItems.COSMIC_COD_BUCKET);
    }

    @Override
    public SoundEvent getPickupSound() {
        return SoundEvents.BUCKET_FILL_FISH;
    }

    @Override
    public boolean removeWhenFarAway(double distSqr) {
        return !this.fromBucket() && !this.hasCustomName() && super.removeWhenFarAway(distSqr);
    }

    @Override
    protected void tickBody() {}

    @Override
    protected void addAdditionalSaveData(ValueOutput output) {
        super.addAdditionalSaveData(output);
        output.putBoolean("FromBucket", this.fromBucket());
    }

    @Override
    protected void readAdditionalSaveData(ValueInput input) {
        super.readAdditionalSaveData(input);
        this.setFromBucket(input.getBooleanOr("FromBucket", false));
    }

    @Override
    protected @Nullable SoundEvent getAmbientSound() {
        return null;
    }
}
