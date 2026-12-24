package net.mysticalcreatures.entity.ice;

import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.UUIDUtil;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.EntityTypeTags;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.SpawnGroupData;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.animal.equine.AbstractHorse;
import net.minecraft.world.entity.animal.golem.IronGolem;
import net.minecraft.world.entity.monster.illager.AbstractIllager;
import net.minecraft.world.entity.monster.zombie.Zombie;
import net.minecraft.world.entity.npc.villager.AbstractVillager;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.LevelEvent;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;
import net.mysticalcreatures.Kind;
import net.mysticalcreatures.entity.Creature;
import net.mysticalcreatures.entity.mowz.MowzAnim;
import org.jspecify.annotations.Nullable;

/**
 * Os mortos do pavor: aliados entre si, saem da terra e obedecem a quem os ergueu, o lich ou a rainha. Quem cai pela mão
 * de um seguidor deles levanta do lado de lá.
 */
public abstract class Dread extends IceCreature {
    /** Até quantos seguidores um senhor tem por perto antes de parar de erguer as vítimas. */
    private static final int HOST = 12;
    private static final double CALL = 32.0;
    private @Nullable UUID lord;

    protected Dread(EntityType<? extends Creature> type, Level level) {
        super(type, level);
    }

    /** O que todos eles fazem parados e quem eles atacam; o golpe é de cada um. */
    protected final void roam(int from, double pace) {
        this.goalSelector.addGoal(from, new WaterAvoidingRandomStrollGoal(this, pace));
        this.goalSelector.addGoal(from + 1, new LookAtPlayerGoal(this, Player.class, 8.0F));
        this.goalSelector.addGoal(from + 1, new RandomLookAroundGoal(this));
        this.targetSelector.addGoal(1, new HurtByTargetGoal(this, Dread.class));
        this.targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, true));
        this.targetSelector.addGoal(3, new NearestAttackableTargetGoal<>(this, LivingEntity.class, 10, true, false, (target, level) -> prey(target)));
    }

    /** Os vivos que o pavor caça além do jogador. */
    static boolean prey(LivingEntity target) {
        return target instanceof AbstractVillager || target instanceof IronGolem || target instanceof AbstractIllager || target instanceof Animal && !(target instanceof DreadHorse);
    }

    // ---------------------------------------------------------------- sair da terra

    public final boolean isRising() {
        return this.anim() == MowzAnim.DREAD_SPAWN;
    }

    @Override
    public @Nullable SpawnGroupData finalizeSpawn(ServerLevelAccessor level, DifficultyInstance difficulty, EntitySpawnReason reason, @Nullable SpawnGroupData spawnData) {
        SpawnGroupData data = super.finalizeSpawn(level, difficulty, reason, spawnData);
        // o guarda de uma morada já está de pé quando alguém chega
        if (reason != EntitySpawnReason.STRUCTURE && this.rises()) this.animate(MowzAnim.DREAD_SPAWN);
        return data;
    }

    protected boolean rises() {
        return true;
    }

    /** Sem chão debaixo dos pés ele ainda cai, mas só anda quando acaba de sair da terra. */
    @Override
    public void travel(Vec3 input) {
        if (this.isRising()) {
            this.setDeltaMovement(this.getDeltaMovement().multiply(0.0, 1.0, 0.0));
            input = Vec3.ZERO;
        }
        super.travel(input);
    }

    @Override
    protected void showAnim(MowzAnim anim, int tick) {
        if (anim != MowzAnim.DREAD_SPAWN || tick > 30) return;
        BlockState ground = this.level().getBlockState(BlockPos.containing(this.getX(), this.getY() - 0.2, this.getZ()));
        if (ground.isAir()) return;
        double wide = this.getBbWidth();
        for (int i = 0; i < 5; i++) {
            this.level().addParticle(new BlockParticleOption(ParticleTypes.BLOCK, ground), this.getX() + (this.random.nextDouble() - 0.5) * wide * 2.0, this.getY() + 0.1, this.getZ() + (this.random.nextDouble() - 0.5) * wide * 2.0,
                    this.random.nextGaussian() * 0.02, 0.15, this.random.nextGaussian() * 0.02);
        }
    }

    @Override
    protected void onAnim(ServerLevel level, MowzAnim anim, int tick) {
        if (anim != MowzAnim.DREAD_SPAWN || tick > 25 || tick % 8 != 1) return;
        BlockPos under = BlockPos.containing(this.getX(), this.getY() - 0.2, this.getZ());
        BlockState ground = level.getBlockState(under);
        if (!ground.isAir()) level.levelEvent(LevelEvent.PARTICLES_DESTROY_BLOCK, under, Block.getId(ground));
    }

    @Override
    protected void tickBody() {}

    @Override
    public void look(IceLook look, float partialTick) {
        super.look(look, partialTick);
        look.riding = this.isPassenger();
    }

    // ---------------------------------------------------------------- senhor e seguidores

    public final @Nullable UUID lordId() {
        return this.lord;
    }

    public final void follow(@Nullable Dread lord) {
        this.lord = lord == null ? null : lord.lord != null ? lord.lord : lord.getUUID();
    }

    public final @Nullable Dread lord() {
        return this.lord != null && this.level() instanceof ServerLevel level && level.getEntity(this.lord) instanceof Dread lord && lord.isAlive() ? lord : null;
    }

    /** O lich e a rainha, e quem lhes obedece. */
    protected boolean commands() {
        return this.lord != null;
    }

    /** Quantos obedecem a este senhor por perto. */
    static int host(ServerLevel level, UUID lord, Vec3 at) {
        return level.getEntitiesOfClass(Dread.class, net.minecraft.world.phys.AABB.ofSize(at, CALL * 2.0, CALL, CALL * 2.0), one -> one.isAlive() && lord.equals(one.lord)).size();
    }

    @Override
    protected void tickMind(ServerLevel level) {
        LivingEntity target = this.getTarget();
        if (target != null && this.isAlliedTo(target)) this.setTarget(target = null);
        if (target != null || this.tickCount % 10 != 0) return;
        Dread lord = this.lord();
        if (lord == null) return;
        if (lord.getTarget() != null && lord.getTarget().isAlive()) this.setTarget(lord.getTarget());
        else if (this.distanceToSqr(lord) > 144.0 && this.getNavigation().isDone()) this.getNavigation().moveTo(lord, 1.0);
    }

    @Override
    protected boolean considersEntityAsAlly(Entity other) {
        return other instanceof Dread || other instanceof DreadHorse || super.considersEntityAsAlly(other);
    }

    @Override
    boolean scares(PathfinderMob other) {
        return true;
    }

    // ---------------------------------------------------------------- erguer os caídos

    /** Quem um seguidor derruba levanta como um deles, do tamanho que tinha. */
    @Override
    public boolean killedEntity(ServerLevel level, LivingEntity victim, DamageSource source) {
        boolean leaves = super.killedEntity(level, victim, source);
        if (!this.commands()) return leaves;
        UUID lord = this.lord != null ? this.lord : this.getUUID();
        if (host(level, lord, this.position()) >= HOST) return leaves;
        raise(level, victim, this);
        return leaves;
    }

    /** O que nasce de cada morto; nada, se ele já era do pavor ou não tem corpo que sirva. */
    static @Nullable Mob raise(ServerLevel level, LivingEntity victim, Dread caller) {
        if (victim instanceof Dread || victim instanceof DreadHorse) return null;
        if (victim instanceof AbstractHorse) {
            DreadHorse horse = IceEntities.DREAD_HORSE.create(level, EntitySpawnReason.CONVERSION);
            if (horse == null) return null;
            horse.snapTo(victim.getX(), victim.getY(), victim.getZ(), victim.getYRot(), 0.0F);
            level.addFreshEntity(horse);
            return horse;
        }
        String id = risen(victim);
        if (id == null) return null;
        Dread risen = call(level, id, victim.position(), victim.getYRot(), caller, EntitySpawnReason.CONVERSION);
        if (risen == null) return null;
        if (risen instanceof DreadThrall) {
            for (EquipmentSlot slot : EquipmentSlot.values()) {
                ItemStack worn = victim.getItemBySlot(slot);
                if (worn.isEmpty()) continue;
                // é uma lembrança do que ele usava: a peça de verdade cai com o corpo
                risen.setItemSlot(slot, worn.copy());
                risen.setDropChance(slot, 0.0F);
            }
        } else if (!(risen instanceof DreadGhoul)) risen.resize(Math.clamp(victim.getBbWidth() / risen.getBbWidth() * risen.getScale(), 0.5F, 2.0F));
        if (victim.hasCustomName()) risen.setCustomName(victim.getCustomName());
        return risen;
    }

    private static @Nullable String risen(LivingEntity victim) {
        if (victim.is(EntityTypeTags.ARTHROPOD)) return "dread_scuttler";
        if (victim instanceof Zombie || victim instanceof AbstractVillager || victim instanceof AbstractIllager) return "dread_ghoul";
        if (victim instanceof Player || victim.is(EntityTypeTags.UNDEAD)) return "dread_thrall";
        return victim instanceof Animal ? "dread_beast" : null;
    }

    /** Chama um deles da terra, já a serviço de quem chamou. */
    static @Nullable Dread call(ServerLevel level, String id, Vec3 at, float yaw, @Nullable Dread caller, EntitySpawnReason reason) {
        if (!(Kind.byId(id).type().create(level, reason) instanceof Dread risen)) return null;
        risen.snapTo(at.x, at.y, at.z, yaw, 0.0F);
        risen.yBodyRot = risen.yHeadRot = yaw;
        risen.follow(caller);
        risen.finalizeSpawn(level, level.getCurrentDifficultyAt(risen.blockPosition()), reason, null);
        level.addFreshEntityWithPassengers(risen);
        return risen;
    }

    protected final void resize(float size) {
        this.getAttribute(Attributes.SCALE).setBaseValue(size);
        this.refreshDimensions();
    }

    @Override
    protected void addAdditionalSaveData(ValueOutput output) {
        super.addAdditionalSaveData(output);
        output.storeNullable("Lord", UUIDUtil.CODEC, this.lord);
    }

    @Override
    protected void readAdditionalSaveData(ValueInput input) {
        super.readAdditionalSaveData(input);
        this.lord = input.read("Lord", UUIDUtil.CODEC).orElse(null);
    }
}
