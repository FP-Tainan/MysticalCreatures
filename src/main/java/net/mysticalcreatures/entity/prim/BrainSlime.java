package net.mysticalcreatures.entity.prim;

import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.protocol.game.ClientboundSetPassengersPacket;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.EntityTypeTags;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.monster.cubemob.AbstractCubeMob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;
import net.mysticalcreatures.entity.Creature;
import org.jspecify.annotations.Nullable;

/** A gosma-cérebro das praias: salta na cabeça da vítima e suga até ficar cheia; um capacete segura. De barriga cheia, cresce. */
public class BrainSlime extends PrimSlime {
    public static final int FULL = 10, GROWN = 100;
    private static final EntityDataAccessor<Integer> SATURATION = SynchedEntityData.defineId(BrainSlime.class, EntityDataSerializers.INT);
    private int delay;
    private @Nullable LivingEntity victim;
    /** O estica-e-puxa de quando está sugando, no cliente. */
    private float suck, oSuck;

    public BrainSlime(EntityType<? extends Creature> type, Level level) {
        super(type, level);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(SATURATION, 0);
    }

    @Override
    protected void registerGoals() {
        super.registerGoals();
        this.goalSelector.addGoal(2, new Chase(this, () -> this.saturation() < FULL && huntable(this.getTarget()) && !this.hasPassenger(this.getTarget()) && this.distanceTo(this.getTarget()) <= 12.0F));
        this.targetSelector.addGoal(1, new NearestAttackableTargetGoal<>(this, Player.class, true));
    }

    public int saturation() {
        return this.entityData.get(SATURATION);
    }

    public void setSaturation(int saturation) {
        this.entityData.set(SATURATION, saturation);
    }

    @Override
    protected int bornSize(DifficultyInstance difficulty) {
        return this.random.nextInt(3);
    }

    @Override
    protected boolean hurries() {
        return false;
    }

    /** Perseguindo, o pulo já vai na direção da cabeça. */
    @Override
    protected void hop(boolean chasing) {
        LivingEntity target = this.getTarget();
        if (!chasing || target == null || this.saturation() >= FULL) {
            super.hop(chasing);
            return;
        }
        this.cry(primSound("brain_slime_charge"), this.getSoundVolume(), ((this.random.nextFloat() - this.random.nextFloat()) * 0.2F + 1.0F) * 0.8F);
        Vec3 motion = this.getDeltaMovement();
        this.setDeltaMovement(motion.x + (target.getX() - this.getX()) / 8.0, Math.max(0.0, motion.y + (target.getY() - this.getY()) / 8.0) + 0.5, motion.z + (target.getZ() - this.getZ()) / 8.0);
        this.needsSync = true;
    }

    /** Domado, morto-vivo ou outra gosma: nada para sugar ali. */
    public boolean hasBrain(LivingEntity target) {
        if (this.saturation() >= FULL || target instanceof AbstractCubeMob || target instanceof PrimSlime) return false;
        if (target instanceof OwnableEntity pet && pet.getOwnerReference() != null) return false;
        return !target.getType().builtInRegistryHolder().is(EntityTypeTags.UNDEAD);
    }

    /** Senta na cabeça de quem estiver no topo da pilha. */
    void latch(LivingEntity target) {
        Entity top = target;
        while (top.getFirstPassenger() != null) top = top.getFirstPassenger();
        if (top == this || !top.isAlive() || !this.startRiding(top, true, true)) return;
        // o jogo não conta ao próprio jogador quem está em cima dele
        if (top instanceof ServerPlayer player) player.connection.send(new ClientboundSetPassengersPacket(player));
    }

    private void letGo(int wait) {
        Entity mount = this.getVehicle();
        this.victim = null;
        this.delay = wait;
        this.stopRiding();
        if (mount instanceof ServerPlayer player) player.connection.send(new ClientboundSetPassengersPacket(player));
    }

    @Override
    public void tick() {
        if (this.level() instanceof ServerLevel level && !this.isNoAi() && this.isAlive()) this.feed(level);
        this.oSuck = this.suck;
        this.suck = this.isPassenger() ? this.suck + 0.36F : 0.0F;
        super.tick();
    }

    private void feed(ServerLevel level) {
        if (this.saturation() >= FULL) {
            this.setSaturation(this.saturation() + 1);
            if (this.saturation() >= GROWN) {
                this.setSize(this.size() + 1, true);
                this.setSaturation(0);
                this.delay = 50;
                this.puff(ParticleTypes.SMOKE, 10);
            }
        }
        this.delay--;
        if (this.getTarget() != null) this.victim = this.getTarget();
        if (!this.isPassenger()) {
            if (this.victim != null && huntable(this.victim) && this.delay <= 0 && this.saturation() < FULL && this.distanceToSqr(this.victim) < 6.0) {
                this.latch(this.victim);
                this.delay = 5;
            }
            return;
        }
        Entity bottom = this.getRootVehicle();
        if (!(bottom instanceof LivingEntity host) || !huntable(host)) {
            this.letGo(20);
        } else if (this.delay <= 0) {
            if (!this.hasBrain(host)) {
                this.letGo(20);
                return;
            }
            this.suck(level, host);
            this.setSaturation(this.saturation() + 1);
            this.delay = 20;
        }
    }

    /** O capacete leva no lugar da cabeça. */
    private void suck(ServerLevel level, LivingEntity host) {
        ItemStack helmet = host.getItemBySlot(EquipmentSlot.HEAD);
        int damage = (this.size() + 1) / 3;
        if (helmet.isDamageableItem()) {
            helmet.hurtAndBreak(damage, host, EquipmentSlot.HEAD);
        } else if (host.hurtServer(level, this.damageSources().mobAttack(this), Math.max(damage, 6.0F))) {
            this.playSound(SoundEvents.SLIME_ATTACK, 1.0F, (this.random.nextFloat() - this.random.nextFloat()) * 0.2F + 1.0F);
        }
    }

    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float damage) {
        if (this.isPassenger()) this.letGo(10);
        return super.hurtServer(level, source, damage);
    }

    /** Agarrada, a vítima não a derruba nem a leva a remo. */
    @Override
    public boolean isPushable() {
        return !this.isPassenger() && super.isPushable();
    }

    @Override
    protected ParticleOptions droplet() {
        return new DustParticleOptions(0xD1A5BD, 1.0F);
    }

    @Override
    protected void addAdditionalSaveData(ValueOutput output) {
        super.addAdditionalSaveData(output);
        output.putInt("Saturation", this.saturation());
    }

    @Override
    protected void readAdditionalSaveData(ValueInput input) {
        super.readAdditionalSaveData(input);
        this.setSaturation(input.getIntOr("Saturation", 0));
    }

    @Override
    public void look(PrimLook look, float partialTick) {
        super.look(look, partialTick);
        if (this.isPassenger()) look.clock = this.oSuck + (this.suck - this.oSuck) * partialTick;
        // saciada, incha até se dividir; sugando, estica e encolhe
        float grown = this.saturation() < FULL ? 1.0F : 1.0F + (this.saturation() - FULL) / (float) (GROWN - FULL) / this.size();
        look.width *= grown;
        look.tall *= grown;
        if (this.isPassenger()) look.tall += (Mth.sin(look.clock) + 0.5F) * 0.3F;
    }
}
