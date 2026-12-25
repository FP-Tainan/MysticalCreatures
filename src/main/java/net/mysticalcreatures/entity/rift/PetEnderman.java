package net.mysticalcreatures.entity.rift;

import java.util.List;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.behavior.BehaviorUtils;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.monster.Creeper;
import net.minecraft.world.entity.monster.Ghast;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.TagValueInput;
import net.minecraft.world.level.storage.TagValueOutput;
import net.mysticalcreatures.Kind;
import net.mysticalcreatures.entity.Creature;
import net.mysticalcreatures.entity.PetGoals;
import net.mysticalcreatures.item.RiftItems;
import org.jspecify.annotations.Nullable;

/**
 * Os três mascotes que saem da pérola antiga. Têm dono desde que nascem, vão atrás dele, brigam por ele e uns pelos outros, e voltam para dentro
 * da pérola com a mão do dono. O que sai do ovo ainda não é de ninguém: fica com o primeiro que encostar nele.
 */
public final class PetEnderman extends RiftEnderman {
    public static final List<String> BREEDS = List.of("pet_enderman", "hammerhead_pet_enderman", "axolotl_pet_enderman");
    private static final double RECALL = 20.0;

    public PetEnderman(EntityType<? extends Creature> type, Level level) {
        super(type, level);
    }

    @Override
    protected void registerGoals() {
        this.goalSelector.addGoal(1, new FloatGoal(this));
        this.goalSelector.addGoal(5, new MeleeAttackGoal(this, 1.0, true));
        this.goalSelector.addGoal(6, new PetGoals.Follow(this, 1.0, 10.0F, 2.0F));
        this.goalSelector.addGoal(8, new WaterAvoidingRandomStrollGoal(this, 1.0));
        this.lookAbout();
        this.targetSelector.addGoal(1, new PetGoals.OwnerHurtBy(this));
        this.targetSelector.addGoal(2, new PetGoals.OwnerHurt(this));
        this.targetSelector.addGoal(3, new HurtByTargetGoal(this));
    }

    @Override
    public boolean followsOwner() {
        return true;
    }

    @Override
    public boolean shouldTryTeleportToOwner() {
        LivingEntity owner = this.getOwner();
        return owner != null && this.distanceToSqr(owner) >= RECALL * RECALL && owner.level() == this.level();
    }

    @Override
    public boolean wantsToAttack(LivingEntity target, LivingEntity owner) {
        return !(target instanceof Creeper) && !(target instanceof Ghast) && super.wantsToAttack(target, owner);
    }

    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float damage) {
        boolean hurt = super.hurtServer(level, source, damage);
        LivingEntity owner = this.getOwner();
        // quem mexe com um mexe com todos os do mesmo dono
        if (hurt && owner != null && source.getEntity() instanceof LivingEntity foe && foe != owner)
            for (PetEnderman other : level.getEntitiesOfClass(PetEnderman.class, this.getBoundingBox().inflate(30.0, 10.0, 30.0), other -> other != this && other.getOwner() == owner && other.getTarget() == null && other.wantsToAttack(foe, owner)))
                other.setTarget(foe);
        return hurt;
    }

    @Override
    protected void tickMind(ServerLevel level) {
        super.tickMind(level);
        if (this.tickCount % 2000 == 0) this.heal(1.0F);
        LivingEntity target = this.getTarget(), owner = this.getOwner();
        if (target != null && owner != null && !this.wantsToAttack(target, owner)) this.setTarget(null);
    }

    // ---------------------------------------------------------------- a pérola

    @Override
    protected InteractionResult mobInteract(Player player, InteractionHand hand) {
        if (hand != InteractionHand.MAIN_HAND) return InteractionResult.PASS;
        if (this.isTame() && !this.isOwnedBy(player)) return InteractionResult.PASS;
        if (!(this.level() instanceof ServerLevel level)) return InteractionResult.SUCCESS;
        if (!this.isTame()) {
            this.tame(player);
            this.hearts(level, 5);
            return InteractionResult.SUCCESS;
        }
        level.sendParticles(ParticleTypes.PORTAL, this.getX(), this.getY(0.5), this.getZ(), 32, this.getBbWidth() * 0.5, this.getBbHeight() * 0.3, this.getBbWidth() * 0.5, 0.6);
        BehaviorUtils.throwItem(this, this.pocket(level), player.position());
        this.playSound(SoundEvents.ENDERMAN_TELEPORT);
        this.discard();
        return InteractionResult.SUCCESS;
    }

    /** A pérola com ele dentro. */
    public ItemStack pocket(ServerLevel level) {
        this.setTarget(null);
        ItemStack pearl = new ItemStack(RiftItems.ANCIENT_PEARL);
        TagValueOutput output = TagValueOutput.createWithContext(ProblemReporter.DISCARDING, level.registryAccess());
        this.saveWithoutId(output);
        CompoundTag tag = output.buildResult();
        tag.putString("Pet", BuiltInRegistries.ENTITY_TYPE.getKey(this.getType()).getPath());
        pearl.set(DataComponents.BUCKET_ENTITY_DATA, CustomData.of(tag));
        RiftItems.describe(pearl);
        return pearl;
    }

    /** O que a pérola guarda; vazia, um dos três ao acaso. O dono passa a ser quem a lançou. */
    public static @Nullable PetEnderman release(ServerLevel level, ItemStack pearl, @Nullable Player thrower) {
        CompoundTag tag = pearl.getOrDefault(DataComponents.BUCKET_ENTITY_DATA, CustomData.EMPTY).copyTag();
        String id = tag.getStringOr("Pet", "");
        if (!BREEDS.contains(id)) id = BREEDS.get(level.getRandom().nextInt(BREEDS.size()));
        Entity made = Kind.byId(id).type().create(level, EntitySpawnReason.TRIGGERED);
        if (!(made instanceof PetEnderman pet)) return null;
        if (!tag.isEmpty()) pet.load(TagValueInput.create(ProblemReporter.DISCARDING, level.registryAccess(), tag));
        if (thrower != null) pet.tame(thrower);
        return pet;
    }
}
