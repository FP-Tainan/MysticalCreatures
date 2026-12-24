package net.mysticalcreatures.entity.ice;

import java.util.EnumSet;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.BossEvent;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.SpawnGroupData;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.mysticalcreatures.entity.Creature;
import net.mysticalcreatures.entity.mowz.MowzAnim;
import net.mysticalcreatures.item.DreadItems;
import org.jspecify.annotations.Nullable;

/**
 * A rainha do pavor. No original ela tem corpo e texturas, mas nunca entrou no jogo; a luta é deste mod. No mausoléu ela
 * dorme de pé, intocável, até alguém encostar nela a chave que o lich guardava. Acordada, alterna a espada, os cravos de
 * gelo que correm pelo chão, as caveiras e os reforços; ferida, chama a nevasca, da qual só se escapa atrás de uma parede.
 */
public class DreadQueen extends Dread {
    private static final int ASLEEP = OWN;
    private static final int MOST = 8, STORM_REST = 500;
    private static final float STORM = 14.0F;
    private int rest = 40, stormRest, calm;
    private @Nullable Vec3 throne;
    private Vec3 spikes = Vec3.ZERO, spikesFrom = Vec3.ZERO;
    private MowzAnim last = MowzAnim.NONE;

    public DreadQueen(EntityType<? extends Creature> type, Level level) {
        super(type, level);
    }

    @Override
    protected void registerGoals() {
        this.goalSelector.addGoal(1, new FloatGoal(this));
        this.goalSelector.addGoal(2, new Duel());
        this.roam(6, 0.7);
    }

    @Override
    protected boolean commands() {
        return true;
    }

    @Override
    protected boolean rises() {
        return false;
    }

    @Override
    public @Nullable SpawnGroupData finalizeSpawn(ServerLevelAccessor level, DifficultyInstance difficulty, EntitySpawnReason reason, @Nullable SpawnGroupData spawnData) {
        SpawnGroupData data = super.finalizeSpawn(level, difficulty, reason, spawnData);
        this.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(DreadItems.QUEEN_SWORD));
        this.setItemSlot(EquipmentSlot.OFFHAND, new ItemStack(DreadItems.QUEEN_STAFF));
        this.setDropChance(EquipmentSlot.MAINHAND, 0.0F);
        this.setDropChance(EquipmentSlot.OFFHAND, 0.0F);
        this.throne = this.position();
        if (reason == EntitySpawnReason.STRUCTURE) this.mark(ASLEEP, true);
        return data;
    }

    // ---------------------------------------------------------------- o sono

    public final boolean isAsleep() {
        return this.marked(ASLEEP);
    }

    public final void setAsleep(boolean asleep) {
        this.mark(ASLEEP, asleep);
    }

    /** Dormindo, ela não vê, não anda e não se deixa empurrar. */
    @Override
    public boolean isNoAi() {
        return this.isAsleep() || super.isNoAi();
    }

    @Override
    public boolean isPushable() {
        return !this.isAsleep() && super.isPushable();
    }

    @Override
    public boolean isInvulnerableTo(ServerLevel level, DamageSource source) {
        boolean safe = this.isAsleep() || this.anim() == MowzAnim.DREAD_WAKE;
        return safe && !source.is(DamageTypeTags.BYPASSES_INVULNERABILITY) || super.isInvulnerableTo(level, source);
    }

    @Override
    protected InteractionResult mobInteract(Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (!this.isAsleep()) return super.mobInteract(player, hand);
        if (!stack.is(DreadItems.KEY)) return InteractionResult.PASS;
        if (this.level() instanceof ServerLevel level) {
            stack.consume(1, player);
            this.wake(level, player);
        }
        return InteractionResult.SUCCESS;
    }

    public final void wake(ServerLevel level, @Nullable LivingEntity waker) {
        this.setAsleep(false);
        this.animate(MowzAnim.DREAD_WAKE);
        this.rest = MowzAnim.DREAD_WAKE.ticks + 20;
        this.setTarget(waker instanceof Player player && (player.isCreative() || player.isSpectator()) ? null : waker);
        level.playSound(null, this.getX(), this.getY(), this.getZ(), SoundEvents.WITHER_SPAWN, this.getSoundSource(), 1.5F, 1.3F);
        this.shake(level, 20.0F, 0.12F, 40, 20);
    }

    @Override
    protected BossEvent.@Nullable BossBarColor barColor() {
        return BossEvent.BossBarColor.BLUE;
    }

    @Override
    protected boolean barShown() {
        return !this.isAsleep();
    }

    // ---------------------------------------------------------------- a luta

    public final boolean isWounded() {
        return this.getHealth() < this.getMaxHealth() / 2.0F;
    }

    @Override
    protected void tickMind(ServerLevel level) {
        super.tickMind(level);
        if (this.stormRest > 0) this.stormRest--;
        if (this.rest > 0) this.rest--;
        LivingEntity target = this.getTarget();
        if (target == null || !target.isAlive()) {
            this.recover();
            return;
        }
        this.calm = 0;
        if (!this.idle() || this.rest > 0) return;
        MowzAnim next = this.choose(level, target);
        if (next == MowzAnim.NONE) return;
        this.last = next;
        this.animate(next);
        this.rest = next.ticks + (this.isWounded() ? 12 : 25);
        if (next == MowzAnim.DREAD_STORM) this.stormRest = STORM_REST;
    }

    /** O que cabe agora: a nevasca quando ferida, a espada de perto, o resto de longe; nunca o mesmo truque duas vezes seguidas. */
    private MowzAnim choose(ServerLevel level, LivingEntity target) {
        float reach = this.reach();
        boolean sees = this.getSensing().hasLineOfSight(target);
        if (this.isWounded() && this.stormRest == 0 && reach < STORM) return MowzAnim.DREAD_STORM;
        if (reach < 3.5F && (this.last != MowzAnim.DREAD_SWEEP || this.random.nextInt(3) != 0)) return MowzAnim.DREAD_SWEEP;
        if (this.last != MowzAnim.DREAD_CALL && this.random.nextInt(3) == 0 && host(level, this.getUUID(), this.position()) < MOST / 2) return MowzAnim.DREAD_CALL;
        if (!sees || reach > 24.0F) return MowzAnim.NONE;
        if (this.last != MowzAnim.DREAD_SPIKES && this.random.nextBoolean() && Math.abs(target.getY() - this.getY()) < 4.0) return MowzAnim.DREAD_SPIKES;
        return this.last != MowzAnim.DREAD_VOLLEY ? MowzAnim.DREAD_VOLLEY : reach < 3.5F ? MowzAnim.DREAD_SWEEP : MowzAnim.NONE;
    }

    /** Sem ninguém para enfrentar, ela volta ao trono e se refaz. */
    private void recover() {
        if (++this.calm < 200) return;
        if (this.tickCount % 10 == 0) this.heal(5.0F);
        if (this.throne != null && this.tickCount % 40 == 0 && this.position().distanceToSqr(this.throne) > 9.0) this.getNavigation().moveTo(this.throne.x, this.throne.y, this.throne.z, 0.8);
    }

    @Override
    protected void onAnim(ServerLevel level, MowzAnim anim, int tick) {
        super.onAnim(level, anim, tick);
        LivingEntity target = this.getTarget();
        boolean wounded = this.isWounded();
        switch (anim) {
            case DREAD_SWEEP -> {
                if (tick < 8) this.face(target, 30.0F);
                if (tick != 10 && (tick != 18 || !wounded)) return;
                this.playSound(SoundEvents.PLAYER_ATTACK_SWEEP, 1.2F, 0.7F);
                for (LivingEntity near : this.around(3.5, 3.0)) {
                    if (this.isAlliedTo(near) || Math.abs(this.angleTo(near)) > 80.0F) continue;
                    if (tick == 18) near.damageCooldownTime = 0;
                    if (this.strike(level, near, tick == 18 ? 0.6F : 1.0F, 1.4F, 2.0F)) DreadItems.chill(near, 100, 60);
                }
            }
            case DREAD_VOLLEY -> {
                this.face(target, 20.0F);
                if (target == null || tick < 10 || tick > (wounded ? 26 : 18) || tick % 4 != 2) return;
                Vec3 from = this.ahead(0.4, -0.6, 2.4), way = target.getBoundingBox().getCenter().subtract(from).normalize();
                double side = (tick - 14) / 4.0 * 0.35;
                DreadSkull.shoot(level, this, from, way.add(-way.z * side, 0.25, way.x * side));
            }
            case DREAD_SPIKES -> {
                if (tick < 12) this.face(target, 20.0F);
                if (tick == 12 && target != null) {
                    this.spikesFrom = this.position();
                    this.spikes = target.position().subtract(this.position()).multiply(1.0, 0.0, 1.0).normalize();
                    this.playSound(SoundEvents.EVOKER_CAST_SPELL, 1.5F, 0.7F);
                }
                if (tick >= 13 && this.spikes.lengthSqr() > 0.5) this.spike(level, tick - 12, wounded);
            }
            case DREAD_CALL -> {
                if (tick == 5) this.cry("dread_lich_summon", 2.0F, 0.8F);
                if (tick != 14 && tick != 20 && tick != 26) return;
                if (host(level, this.getUUID(), this.position()) >= MOST) return;
                String id = switch (this.random.nextInt(wounded ? 6 : 5)) {
                    case 0, 1 -> "dread_thrall";
                    case 2 -> "dread_ghoul";
                    case 3 -> "dread_beast";
                    case 4 -> "dread_scuttler";
                    default -> "dread_knight";
                };
                Dread risen = call(level, id, DreadLich.spot(level, this, 7.0F), this.random.nextFloat() * 360.0F, this, EntitySpawnReason.MOB_SUMMONED);
                if (risen != null) risen.setTarget(target);
            }
            case DREAD_STORM -> this.storm(level, tick);
            default -> { }
        }
    }

    /** Um cravo por tique, a partir dos pés dela; ferida, ela lança três fileiras. */
    private void spike(ServerLevel level, int step, boolean wounded) {
        for (int row = wounded ? -1 : 0; row <= (wounded ? 1 : 0); row++) {
            Vec3 way = this.spikes.yRot(row * 0.45F), at = this.spikesFrom.add(way.scale(step * 1.1));
            BlockPos ground = BlockPos.containing(at.x, this.spikesFrom.y + 2.0, at.z);
            int fall = 0;
            while (fall < 6 && level.getBlockState(ground).getCollisionShape(level, ground).isEmpty()) {
                ground = ground.below();
                fall++;
            }
            if (fall == 0 || fall == 6) continue;
            double floor = ground.getY() + 1.0;
            level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.BLUE_ICE.defaultBlockState()), at.x, floor + 0.6, at.z, 18, 0.3, 0.6, 0.3, 0.05);
            level.playSound(null, at.x, floor, at.z, SoundEvents.GLASS.breakSound().orElseThrow().value(), this.getSoundSource(), 0.6F, 0.6F);
            for (LivingEntity victim : level.getEntitiesOfClass(LivingEntity.class, new AABB(at.x - 0.8, floor - 0.5, at.z - 0.8, at.x + 0.8, floor + 1.6, at.z + 0.8), other -> other.isAlive() && other != this && !this.isAlliedTo(other))) {
                if (!victim.hurtServer(level, this.damageSources().indirectMagic(this, this), wounded ? 8.0F : 6.0F)) continue;
                victim.setDeltaMovement(victim.getDeltaMovement().add(0.0, 0.45, 0.0));
                victim.needsSync = true;
                DreadItems.chill(victim, 120, 80);
            }
        }
    }

    /** A nevasca alcança quem ela enxerga: atrás de uma parede, ninguém congela. */
    private void storm(ServerLevel level, int tick) {
        if (tick == 1) this.playSound(SoundEvents.ELDER_GUARDIAN_CURSE, 1.0F, 0.7F);
        if (tick < 20 || tick > 75) return;
        for (int i = 0; i < 10; i++) {
            double angle = this.random.nextDouble() * Math.PI * 2.0, way = Math.sqrt(this.random.nextDouble()) * STORM;
            level.sendParticles(ParticleTypes.SNOWFLAKE, this.getX() + Math.cos(angle) * way, this.getY() + 0.5 + this.random.nextDouble() * 3.0, this.getZ() + Math.sin(angle) * way, 0, -Math.sin(angle) * 0.6, 0.02, Math.cos(angle) * 0.6, 1.0);
        }
        if (tick % 10 != 0) return;
        this.playSound(SoundEvents.PLAYER_BREATH, 2.0F, 0.5F);
        for (LivingEntity victim : this.around(STORM, 8.0)) {
            if (this.isAlliedTo(victim) || !this.hasLineOfSight(victim)) continue;
            victim.hurtServer(level, this.damageSources().freeze(), 3.0F);
            DreadItems.chill(victim, 60, 40);
        }
    }

    /** Chega perto para a espada; no meio de um golpe, não sai do lugar. */
    private final class Duel extends Goal {
        Duel() {
            this.setFlags(EnumSet.of(Goal.Flag.MOVE, Goal.Flag.LOOK));
        }

        @Override
        public boolean canUse() {
            return DreadQueen.this.getTarget() != null && DreadQueen.this.getTarget().isAlive();
        }

        @Override
        public boolean requiresUpdateEveryTick() {
            return true;
        }

        @Override
        public void stop() {
            DreadQueen.this.getNavigation().stop();
        }

        @Override
        public void tick() {
            DreadQueen self = DreadQueen.this;
            LivingEntity target = self.getTarget();
            if (target == null) return;
            if (!self.idle()) {
                self.getNavigation().stop();
                return;
            }
            self.getLookControl().setLookAt(target, 30.0F, 30.0F);
            if (self.reach() < 2.0F) self.getNavigation().stop();
            else if (self.tickCount % 8 == 0) self.getNavigation().moveTo(target, self.isWounded() ? 1.25 : 1.0);
        }
    }

    /** Ninguém a gela nem a envenena, e o golpe mais forte tira no máximo um décimo da vida dela. */
    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float damage) {
        if (!source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) damage = Math.min(damage, this.getMaxHealth() / 10.0F);
        return super.hurtServer(level, source, damage);
    }

    /** Sem ela, quem a seguia volta ao pó. */
    @Override
    public void die(DamageSource source) {
        super.die(source);
        if (!(this.level() instanceof ServerLevel level) || !this.isDeadOrDying()) return;
        for (Dread one : level.getEntitiesOfClass(Dread.class, this.getBoundingBox().inflate(40.0), one -> one != this && one.isAlive() && this.getUUID().equals(one.lordId()))) {
            level.sendParticles(ParticleTypes.SOUL, one.getX(), one.getY(0.5), one.getZ(), 8, 0.3, 0.5, 0.3, 0.02);
            one.kill(level);
        }
    }

    @Override
    public void look(IceLook look, float partialTick) {
        super.look(look, partialTick);
        look.asleep = this.isAsleep();
    }

    // ---------------------------------------------------------------- guardar, voz

    @Override
    protected void addAdditionalSaveData(ValueOutput output) {
        super.addAdditionalSaveData(output);
        output.putBoolean("Asleep", this.isAsleep());
        output.storeNullable("Throne", Vec3.CODEC, this.throne);
    }

    @Override
    protected void readAdditionalSaveData(ValueInput input) {
        super.readAdditionalSaveData(input);
        this.setAsleep(input.getBooleanOr("Asleep", false));
        // dormindo ela se guarda como quem não pensa; acordada, volta a pensar
        if (this.isAsleep()) this.setNoAi(false);
        this.throne = input.read("Throne", Vec3.CODEC).orElse(null);
    }

    @Override
    protected @Nullable SoundEvent getAmbientSound() {
        return this.isAsleep() ? null : SoundEvents.EVOKER_AMBIENT;
    }

    @Override
    protected @Nullable SoundEvent getHurtSound(DamageSource source) {
        return SoundEvents.EVOKER_HURT;
    }

    @Override
    protected @Nullable SoundEvent getDeathSound() {
        return SoundEvents.EVOKER_DEATH;
    }

    @Override
    public float getVoicePitch() {
        return super.getVoicePitch() * 0.75F;
    }
}
