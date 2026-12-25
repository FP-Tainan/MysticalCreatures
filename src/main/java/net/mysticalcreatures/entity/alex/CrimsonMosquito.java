package net.mysticalcreatures.entity.alex;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;
import net.mysticalcreatures.entity.Creature;
import net.mysticalcreatures.entity.ice.IceLook;
import net.mysticalcreatures.entity.ice.Lean;
import net.mysticalcreatures.item.AlexItems;
import org.jspecify.annotations.Nullable;

/**
 * O mosquito carmesim: agarra-se à frente da presa e bebe; cheio, foge e cospe o sangue nela. O sangue distorcido o adoece: ele incha,
 * fica azul e oito segundos depois é um {@link WarpedMosco}.
 */
public final class CrimsonMosquito extends AlexCreature {
    private static final EntityDataAccessor<Integer> GRIP = SynchedEntityData.defineId(CrimsonMosquito.class, EntityDataSerializers.INT);
    private static final int SICK = OWN;
    public static final int FULL = 4, ENOUGH = 3, SICKENS = 160;
    private static final int LONGEST_DRINK = 81;
    private static final double LURE = 30.0;
    private int drink, aloft, rest, spit, flee, sick, shown;
    private @Nullable Vec3 course;
    private @Nullable Laviathan smoke;

    public CrimsonMosquito(EntityType<? extends Creature> type, Level level) {
        super(type, level);
    }

    @Override
    protected void registerGoals() {
        this.goalSelector.addGoal(0, new FloatGoal(this));
        this.goalSelector.addGoal(6, new WaterAvoidingRandomStrollGoal(this, 0.9) {
            @Override
            public boolean canUse() {
                return !CrimsonMosquito.this.isAloft() && super.canUse();
            }
        });
        this.goalSelector.addGoal(7, new LookAtPlayerGoal(this, Player.class, 8.0F));
        this.goalSelector.addGoal(8, new RandomLookAroundGoal(this));
        this.targetSelector.addGoal(1, new HurtByTargetGoal(this, CrimsonMosquito.class, WarpedMosco.class));
        this.targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, 10, true, false, (other, level) -> this.thirsts()));
        this.targetSelector.addGoal(3, new NearestAttackableTargetGoal<>(this, LivingEntity.class, 50, true, false, (other, level) -> this.thirsts() && other.is(beasts("mosquito_prey"))));
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(GRIP, 0);
    }

    private boolean thirsts() {
        return this.store() == 0 && this.flee == 0 && !this.isSick();
    }

    public boolean isAloft() {
        return this.marked(ACTIVE);
    }

    public boolean isSick() {
        return this.marked(SICK);
    }

    /** Em quem ele está agarrado. */
    public @Nullable LivingEntity prey() {
        return this.entityData.get(GRIP) == 0 ? null : this.level().getEntity(this.entityData.get(GRIP)) instanceof LivingEntity held && held.isAlive() ? held : null;
    }

    private void letGo() {
        this.entityData.set(GRIP, 0);
        this.drink = 0;
    }

    /** O sangue errado: daqui a pouco ele é outra coisa. */
    public void sicken() {
        if (this.isSick()) return;
        this.letGo();
        this.mark(SICK, true);
        this.voice("mosquito_capsid_convert", 1.2F, 1.0F);
    }

    @Override
    protected boolean floats() {
        return this.isAloft() || this.entityData.get(GRIP) != 0;
    }

    @Override
    public boolean causeFallDamage(double distance, float multiplier, DamageSource source) {
        return false;
    }

    @Override
    protected boolean considersEntityAsAlly(Entity other) {
        return other instanceof CrimsonMosquito || other instanceof WarpedMosco || super.considersEntityAsAlly(other);
    }

    @Override
    protected InteractionResult mobInteract(Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (!stack.is(AlexItems.WARPED_MIXTURE) || this.isSick()) return super.mobInteract(player, hand);
        if (!this.level().isClientSide()) {
            this.sicken();
            stack.consume(1, player);
        }
        return InteractionResult.SUCCESS;
    }

    // ---------------------------------------------------------------- a cabeça

    @Override
    protected void tickMind(ServerLevel level) {
        super.tickMind(level);
        LivingEntity target = this.getTarget();
        if (target != null && !huntable(target)) this.setTarget(target = null);
        if (this.flee > 0) this.flee--;
        if (this.spit > 0) this.spit--;
        if (this.spit < 10) this.mark(SIDE, false);
        if (this.isSick()) {
            this.setDeltaMovement(this.getDeltaMovement().scale(0.5));
            this.mark(ACTIVE, false);
            if (++this.sick % 4 == 0) level.sendParticles(ParticleTypes.WARPED_SPORE, this.getX(), this.getY(0.5), this.getZ(), 3, 0.5, 0.4, 0.5, 0.02);
            if (this.sick >= SICKENS && WarpedMosco.grownFrom(level, this) != null) this.discard();
            return;
        }
        LivingEntity held = this.prey();
        if (held != null) {
            this.sip(level, held);
            return;
        }
        if (this.entityData.get(GRIP) != 0) this.letGo();
        if (target != null) {
            this.lift();
            if (this.store() > 0 || this.flee > 0) this.harass(level, target);
            else this.approach(target);
            return;
        }
        this.wander(level);
    }

    /** Uma dose por segundo, até se fartar. */
    private void sip(ServerLevel level, LivingEntity held) {
        if (!huntable(held) || ++this.drink > LONGEST_DRINK || this.store() >= ENOUGH && this.drink % 20 > 10) {
            this.letGo();
            this.flee = 100;
            Vec3 away = this.position().subtract(held.position()).normalize();
            this.setDeltaMovement(away.x * 0.4, 0.35, away.z * 0.4);
            this.lift();
            return;
        }
        if (this.drink % 20 != 0) return;
        this.wound(level, held, 2.0F);
        this.playSound(SoundEvents.HONEY_DRINK.value(), 0.8F, 1.4F);
        if (this.store() < FULL) this.setStore(this.store() + 1);
        if (held.is(beasts("warps_mosquitoes"))) this.sicken();
    }

    private void approach(LivingEntity target) {
        this.glide(front(target).add(0.0, 0.2, 0.0), 0.42, 0.14, 20.0F);
        if (this.touches(target, 0.35) && target.getBbWidth() > 0.3F) {
            this.entityData.set(GRIP, target.getId());
            this.drink = 0;
        }
    }

    /** Cheio, mantém distância e devolve o sangue em cuspes. */
    private void harass(ServerLevel level, LivingEntity target) {
        Vec3 out = this.position().subtract(target.position()).horizontal();
        out = out.lengthSqr() < 0.01 ? new Vec3(1.0, 0.0, 0.0) : out.normalize();
        Vec3 to = target.position().add(out.x * 8.0 - out.z * 3.0, 4.0 + Math.sin(this.tickCount * 0.1), out.z * 8.0 + out.x * 3.0);
        this.glide(to, 0.35, 0.1, 0.0F);
        this.face(target, 20.0F);
        if (this.store() <= 0 || this.spit > 0 || this.distanceToSqr(target) < 9.0 || !this.isOpen(target.getEyePosition())) return;
        this.spit = 30;
        this.mark(SIDE, true);
        this.setStore(this.store() - 1);
        Vec3 mouth = this.getEyePosition().add(this.getViewVector(1.0F).scale(0.6)), way = target.getEyePosition().subtract(mouth);
        AlexShot.shoot(level, AlexShot.Flavor.BLOOD, this, mouth, way.add(0.0, way.horizontalDistance() * 0.12, 0.0), 1.1, null);
        this.playSound(SoundEvents.LLAMA_SPIT, 1.0F, 1.3F);
    }

    private void wander(ServerLevel level) {
        if (this.tickCount % 40 == 0) this.smoke = level.getEntitiesOfClass(Laviathan.class, this.getBoundingBox().inflate(LURE), other -> other.isAlive() && other.isChilling()).stream().findFirst().orElse(null);
        if (this.smoke != null && this.smoke.isAlive() && this.smoke.isChilling()) {
            // a fumaça do laviatã o chama direto para a boca dele
            this.lift();
            this.glide(this.smoke.headAt(), 0.3, 0.1, 15.0F);
            return;
        }
        if (!this.isAloft()) {
            if (--this.rest <= 0 && this.random.nextInt(60) == 0) this.lift();
            return;
        }
        if (++this.aloft > 200 && this.random.nextInt(100) == 0 || this.aloft > 600) {
            Vec3 way = this.getDeltaMovement();
            this.setDeltaMovement(way.x * 0.8, -0.18, way.z * 0.8);
            this.aloft = Math.max(this.aloft, 601);
            if (!this.onGround()) return;
            this.mark(ACTIVE, false);
            this.rest = 100 + this.random.nextInt(200);
            return;
        }
        if (this.course == null || this.course.distanceToSqr(this.position()) < 2.0 || this.horizontalCollision || this.tickCount % 120 == 0) {
            double height = this.getY() - this.ground(this.position());
            this.course = this.airAround(this.position(), 4.0, 12.0, height > 8.0 ? -5.0 : -1.0, height < 3.0 ? 4.0 : 2.0);
        }
        if (this.course != null) this.glide(this.course, 0.25, 0.08, 12.0F);
    }

    private void lift() {
        if (this.isAloft()) return;
        this.mark(ACTIVE, true);
        this.navigation.stop();
        this.aloft = 0;
        this.setDeltaMovement(this.getDeltaMovement().add(0.0, 0.3, 0.0));
    }

    /** O golpe o arranca da presa. */
    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float damage) {
        boolean hurt = super.hurtServer(level, source, damage);
        if (hurt && this.entityData.get(GRIP) != 0) {
            this.letGo();
            this.flee = 60;
        }
        return hurt;
    }

    // ---------------------------------------------------------------- o corpo

    /** Onde ele se agarra: na frente do peito da presa. */
    private static Vec3 front(LivingEntity target) {
        double yaw = Math.toRadians(target.yBodyRot), out = target.getBbWidth() * 0.5 + 0.35;
        return target.position().add(-Math.sin(yaw) * out, target.getBbHeight() * 0.55, Math.cos(yaw) * out);
    }

    @Override
    protected void tickBody() {
        LivingEntity held = this.prey();
        if (held != null) {
            Vec3 at = front(held);
            this.setPos(at.x, at.y - this.getBbHeight() * 0.4, at.z);
            this.setDeltaMovement(Vec3.ZERO);
            this.setYRot(held.yBodyRot + 180.0F);
            this.yBodyRot = this.yHeadRot = this.getYRot();
        }
        this.leans.toward(Lean.FLY, this.isAloft() && held == null, 1.0F, 5.0F);
        this.leans.toward(Lean.SNAP, this.marked(SIDE), 1.0F, 5.0F);
        this.shown = this.isSick() ? this.shown + 1 : 0;
        if (!this.level().isClientSide() && this.isAloft() && this.tickCount % 20 == 0) this.voice("mosquito_loop", 0.6F, 1.0F);
    }

    @Override
    public void look(IceLook look, float partialTick) {
        super.look(look, partialTick);
        look.flying = this.isAloft();
        look.riding = this.prey() != null;
        look.form = this.isSick() ? 1 : 0;
        // incha até quase o tamanho do que vai virar
        look.size = this.isSick() ? 1.0F + Math.min(1.0F, (this.shown + partialTick) / SICKENS) * 1.2F : 1.0F;
        if (this.isSick()) look.alex.shake = new Vec3(Math.cos((this.tickCount + partialTick) * 7.0) * 0.04, 0.0, Math.sin((this.tickCount + partialTick) * 5.0) * 0.04);
    }

    @Override
    protected void addAdditionalSaveData(ValueOutput output) {
        super.addAdditionalSaveData(output);
        output.putBoolean("Sick", this.isSick());
        output.putInt("SickTicks", this.sick);
    }

    @Override
    protected void readAdditionalSaveData(ValueInput input) {
        super.readAdditionalSaveData(input);
        this.mark(SICK, input.getBooleanOr("Sick", false));
        this.sick = input.getIntOr("SickTicks", 0);
    }

    /** Com sangue dentro, larga a bolsa dele. */
    @Override
    protected @Nullable String lootName() {
        return this.store() > 0 ? "crimson_mosquito_full" : null;
    }

    @Override
    protected @Nullable SoundEvent getAmbientSound() {
        return null;
    }

    @Override
    protected @Nullable SoundEvent getHurtSound(DamageSource source) {
        return alexSound("mosquito_hurt");
    }

    @Override
    protected @Nullable SoundEvent getDeathSound() {
        return alexSound("mosquito_die");
    }
}
