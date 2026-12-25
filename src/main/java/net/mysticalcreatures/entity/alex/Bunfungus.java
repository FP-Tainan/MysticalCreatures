package net.mysticalcreatures.entity.alex;

import net.minecraft.core.particles.ItemParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.TagKey;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.animal.rabbit.Rabbit;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemStackTemplate;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;
import net.mysticalcreatures.Kind;
import net.mysticalcreatures.MysticalCreatures;
import net.mysticalcreatures.entity.Creature;
import net.mysticalcreatures.entity.ice.IceLook;
import net.mysticalcreatures.entity.ice.Lean;
import net.mysticalcreatures.entity.mowz.MowzAnim;
import org.jspecify.annotations.Nullable;

/**
 * O bunfungo: o coelho que comeu esporos de mungo e cresceu. Guarda a ilha dos cogumelos: salta em cima dos monstros, dá barrigadas que os
 * atiram longe e defende os mungos. Faz qualquer coisa por uma cenoura, e com uma no estômago fica mais forte.
 */
public final class Bunfungus extends AlexCreature {
    private static final int BEGS = MARK, CARROTED = MARK << 1;
    /** Quantos ticks leva para crescer de coelho a isto, e que tamanho tem no começo. */
    public static final int GROWS = 50;
    private static final float SMALL = 0.3F;
    private static final double SLAP = 2.6, LEAP = 5.0, SCENT = 24.0;
    public static final TagKey<Item> CARROTS = TagKey.create(Registries.ITEM, MysticalCreatures.id("bunfungus_food"));
    private int wait, path;
    private boolean pounced;

    public Bunfungus(EntityType<? extends Creature> type, Level level) {
        super(type, level);
    }

    @Override
    protected void registerGoals() {
        this.goalSelector.addGoal(0, new FloatGoal(this));
        this.goalSelector.addGoal(1, new HoldStill(this));
        this.goalSelector.addGoal(5, new WaterAvoidingRandomStrollGoal(this, 1.0) {
            @Override
            public boolean canUse() {
                return Bunfungus.this.getTarget() == null && !Bunfungus.this.isBegging() && super.canUse();
            }
        });
        this.goalSelector.addGoal(6, new LookAtPlayerGoal(this, Player.class, 15.0F));
        this.goalSelector.addGoal(7, new RandomLookAroundGoal(this));
        this.targetSelector.addGoal(1, new HurtByTargetGoal(this));
        this.targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, LivingEntity.class, 10, true, false, (other, level) -> this.despises(other)));
    }

    /** Todo monstro, menos o creeper e, dentro da água, os que vivem nela. */
    private boolean despises(LivingEntity other) {
        if (!(other instanceof Enemy) || other.getType() == EntityTypes.CREEPER || other.is(beasts("bunfungus_ignores")) || this.isAlliedTo(other)) return false;
        return !other.isInWater() && huntable(other);
    }

    @Override
    protected boolean considersEntityAsAlly(Entity other) {
        return other instanceof Mungus || other instanceof Bunfungus || super.considersEntityAsAlly(other);
    }

    /** O coelho que comeu os esporos some, e no lugar dele cresce isto. */
    public static @Nullable Bunfungus grownFrom(ServerLevel level, Rabbit rabbit) {
        if (!(Kind.byId("bunfungus").type().create(level, EntitySpawnReason.CONVERSION) instanceof Bunfungus grown)) return null;
        grown.snapTo(rabbit.getX(), rabbit.getY(), rabbit.getZ(), rabbit.getYRot(), 0.0F);
        grown.setCustomName(rabbit.getCustomName());
        grown.setPersistenceRequired();
        grown.setStore(GROWS);
        if (!level.addFreshEntity(grown)) return null;
        rabbit.discard();
        grown.voice("bunfungus_jump", 1.0F, 1.6F);
        level.sendParticles(ParticleTypes.WARPED_SPORE, grown.getX(), grown.getY(0.4), grown.getZ(), 60, 0.8, 0.8, 0.8, 0.05);
        return grown;
    }

    public boolean isAsleep() {
        return this.marked(ACTIVE);
    }

    public boolean isBegging() {
        return this.marked(BEGS);
    }

    public boolean isCarroted() {
        return this.marked(CARROTED);
    }

    /** Dormindo ou crescendo, também fica parado. */
    @Override
    protected boolean holds(MowzAnim anim) {
        return this.isAsleep() || this.store() > 0 || super.holds(anim);
    }

    /** O mungo apanhou: contra jogador só o defende quem já ganhou uma cenoura. */
    void defend(LivingEntity foe) {
        if (this.getTarget() != null || this.store() > 0 || !huntable(foe) || this.isAlliedTo(foe) || foe instanceof Player && !this.isCarroted()) return;
        this.sleep(false);
        this.setTarget(foe);
    }

    // ---------------------------------------------------------------- na mão

    @Override
    protected InteractionResult mobInteract(Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (!stack.is(CARROTS) || !this.getMainHandItem().isEmpty() || this.store() > 0) return super.mobInteract(player, hand);
        if (!this.level().isClientSide()) {
            this.setItemSlot(EquipmentSlot.MAINHAND, stack.copyWithCount(1));
            stack.consume(1, player);
            this.sleep(false);
        }
        return InteractionResult.SUCCESS;
    }

    // ---------------------------------------------------------------- a cabeça

    public void sleep(boolean on) {
        if (on == this.isAsleep()) return;
        this.mark(ACTIVE, on);
        if (on) this.navigation.stop();
    }

    @Override
    protected void tickMind(ServerLevel level) {
        super.tickMind(level);
        if (this.store() > 0) {
            this.setStore(this.store() - 1);
            if (this.tickCount % 3 == 0) level.sendParticles(ParticleTypes.WARPED_SPORE, this.getX(), this.getY(0.3), this.getZ(), 6, 0.5, 0.5, 0.5, 0.02);
            return;
        }
        if (this.wait > 0) this.wait--;
        if (this.tickCount % 40 == 0) this.heal(1.0F);
        LivingEntity target = this.getTarget();
        if (target != null && !huntable(target)) this.setTarget(target = null);
        if (target == null) this.doze(level);
        else this.sleep(false);
        if (this.idle() && this.getMainHandItem().is(CARROTS)) {
            this.sleep(false);
            this.navigation.stop();
            this.animate(MowzAnim.BUNFUNGUS_EAT);
        }
        if (target != null) {
            this.mark(BEGS, false);
            this.fight(level, target);
        } else {
            this.pounced = false;
            this.beg(level);
            // de vez em quando pula por pular
            if (this.navigation.isInProgress() && this.onGround() && this.random.nextInt(60) == 0) this.pounce(Vec3.directionFromRotation(0.0F, this.getYRot()), 0.35, 0.5);
        }
    }

    /** De dia, sem ninguém por perto para bater, dorme; a noite o acorda. */
    private void doze(ServerLevel level) {
        if (this.tickCount % 10 != 0) return;
        if (this.isAsleep()) {
            if (!level.isBrightOutside() || this.random.nextInt(300) == 0) this.sleep(false);
        } else if (level.isBrightOutside() && this.idle() && !this.isBegging() && this.onGround() && this.random.nextInt(300) == 0) {
            this.sleep(true);
        }
    }

    /** Vai atrás de quem tem uma cenoura na mão e fica olhando para ela. */
    private void beg(ServerLevel level) {
        Player giver = this.getMainHandItem().isEmpty() && this.idle() ? level.getNearestPlayer(this.getX(), this.getY(), this.getZ(), SCENT, other -> other instanceof Player player && !player.isSpectator() && (player.getMainHandItem().is(CARROTS) || player.getOffhandItem().is(CARROTS))) : null;
        if (giver == null) {
            this.mark(BEGS, false);
            return;
        }
        this.sleep(false);
        this.getLookControl().setLookAt(giver, 30.0F, 30.0F);
        boolean near = this.distanceToSqr(giver) < 12.0;
        this.mark(BEGS, near);
        if (near) this.navigation.stop();
        else if (--this.path <= 0) {
            this.path = 8;
            this.navigation.moveTo(giver, 1.3);
        }
    }

    private void fight(ServerLevel level, LivingEntity target) {
        if (!this.idle()) return;
        this.getLookControl().setLookAt(target, 30.0F, 30.0F);
        float reach = this.reach();
        if (this.pounced) {
            // no ar, cai em cima da presa
            if (this.touches(target, 0.6)) {
                this.wound(level, target, 10.0F);
                this.pounced = false;
            } else if (this.onGround()) this.pounced = false;
            return;
        }
        boolean sees = this.hasLineOfSight(target);
        if (reach < SLAP && sees && this.wait == 0) {
            this.navigation.stop();
            this.animate(this.random.nextBoolean() ? MowzAnim.BUNFUNGUS_SLAM : MowzAnim.BUNFUNGUS_BELLY);
            return;
        }
        if (reach > LEAP && reach < 16.0F && sees && this.wait == 0 && this.onGround() && !this.isInWater()) {
            this.navigation.stop();
            this.face(target, 180.0F);
            this.pounce(target.position().subtract(this.position()), 0.95, 0.6);
            this.pounced = true;
            this.wait = 10;
            return;
        }
        if (--this.path <= 0) {
            this.path = 8;
            this.navigation.moveTo(target, 1.4);
        }
    }

    private void pounce(Vec3 way, double out, double up) {
        Vec3 flat = way.horizontal();
        if (flat.lengthSqr() < 1.0E-6) return;
        flat = flat.normalize().scale(out).add(this.getDeltaMovement().scale(0.5));
        this.setDeltaMovement(flat.x, up, flat.z);
        this.needsSync = true;
        this.voice("bunfungus_jump", 1.0F, 1.0F);
    }

    @Override
    protected void onAnim(ServerLevel level, MowzAnim anim, int tick) {
        LivingEntity target = this.getTarget();
        switch (anim) {
            case BUNFUNGUS_SLAM -> {
                this.face(target, 20.0F);
                if (tick != 5 || target == null || this.reach() > SLAP) return;
                this.voice("bunfungus_attack", 1.0F, 1.0F);
                this.strike(level, target, 1.0F, 1.0F, 0.0F);
            }
            case BUNFUNGUS_BELLY -> {
                this.face(target, 20.0F);
                if (tick == 5) this.bump(level, target);
            }
            case BUNFUNGUS_EAT -> this.eat(level, tick);
            default -> { }
        }
    }

    @Override
    protected void onAnimEnd(ServerLevel level, MowzAnim anim) {
        this.wait = 6 + this.random.nextInt(8);
    }

    /** A barrigada: manda para o alto a presa e os monstros encostados nela. */
    private void bump(ServerLevel level, @Nullable LivingEntity target) {
        this.voice("bunfungus_attack", 1.0F, 0.8F);
        for (LivingEntity other : this.around(2.5, 2.5)) {
            if (other != target && !this.despises(other) || this.isAlliedTo(other)) continue;
            if (this.strike(level, other, 1.0F, 1.0F, 0.0F)) this.fling(other, 0.9 + this.random.nextDouble() * 0.4, 0.6 + this.random.nextDouble() * 0.5);
        }
    }

    private void eat(ServerLevel level, int tick) {
        ItemStack carrot = this.getMainHandItem();
        if (carrot.isEmpty()) return;
        if (tick % 4 == 0) {
            this.playSound(SoundEvents.GENERIC_EAT.value(), 0.8F, 0.8F);
            Vec3 mouth = this.ahead(0.9, 0.0, 1.4);
            level.sendParticles(new ItemParticleOption(ParticleTypes.ITEM, ItemStackTemplate.fromNonEmptyStack(carrot)), mouth.x, mouth.y, mouth.z, 6, 0.15, 0.15, 0.15, 0.03);
        }
        if (tick != 18) return;
        this.setItemSlot(EquipmentSlot.MAINHAND, ItemStack.EMPTY);
        this.mark(CARROTED, true);
        this.heal(8.0F);
        this.addEffect(new MobEffectInstance(MobEffects.STRENGTH, 1000));
        this.addEffect(new MobEffectInstance(MobEffects.REGENERATION, 1000, 1));
        this.hearts(level, 5);
    }

    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float damage) {
        this.sleep(false);
        return super.hurtServer(level, source, damage);
    }

    @Override
    public boolean causeFallDamage(double distance, float multiplier, DamageSource source) {
        return false;
    }

    // ---------------------------------------------------------------- o corpo

    @Override
    protected void tickBody() {
        boolean aloft = !this.onGround() && !this.isInWater(), falls = aloft && this.getY() < this.yo;
        this.leans.toward(Lean.SLEEP, this.isAsleep(), 1.0F, 5.0F);
        this.leans.toward(Lean.JUMP, aloft && !falls, 1.0F, 5.0F);
        this.leans.toward(Lean.FALL, falls, 1.0F, 5.0F);
        this.leans.toward(Lean.BEG, this.isBegging() && this.anim() != MowzAnim.BUNFUNGUS_EAT, 1.0F, 5.0F);
    }

    @Override
    public void look(IceLook look, float partialTick) {
        super.look(look, partialTick);
        look.asleep = this.isAsleep();
        if (this.store() > 0) look.size = 1.0F - (1.0F - SMALL) * Math.max(0.0F, this.store() - partialTick) / GROWS;
    }

    @Override
    protected void addAdditionalSaveData(ValueOutput output) {
        super.addAdditionalSaveData(output);
        output.putBoolean("Carroted", this.isCarroted());
    }

    @Override
    protected void readAdditionalSaveData(ValueInput input) {
        super.readAdditionalSaveData(input);
        this.mark(CARROTED, input.getBooleanOr("Carroted", false));
    }
}
