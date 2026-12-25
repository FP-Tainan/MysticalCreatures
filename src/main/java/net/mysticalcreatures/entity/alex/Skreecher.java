package net.mysticalcreatures.entity.alex;

import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.RandomStrollGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.monster.warden.Warden;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.gameevent.GameEvent;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;
import net.mysticalcreatures.entity.Creature;
import net.mysticalcreatures.entity.ice.IceLook;
import net.mysticalcreatures.entity.ice.Lean;
import org.jspecify.annotations.Nullable;

/**
 * O skreecher: o olheiro do guardião das profundezas. Pendurado no teto pelos braços compridos, segue quem passa embaixo e bate palmas até
 * o guardião vir. Cai com qualquer golpe, e demora a subir de novo.
 */
public final class Skreecher extends AlexCreature {
    /** Os braços vão até aqui abaixo do teto. */
    public static final float ARMS = 4.0F;
    /** Com tantos ticks de palmas o guardião nasce; a que distância começa e para de bater, e até onde o guardião ouve. */
    public static final int SUMMONS = 100;
    private static final double OVER = 2.5, LOST = 20.0, HEARD = 35.0;
    private static final EntityDimensions STANDING = EntityDimensions.scalable(0.99F, 1.35F);
    private int dazed, clap, still;
    private boolean summoned, stood;
    private double hang = 1.0;
    private @Nullable Vec3 course;

    public Skreecher(EntityType<? extends Creature> type, Level level) {
        super(type, level);
    }

    static boolean mayBeBorn(ServerLevelAccessor level, BlockPos pos) {
        return level.getBlockState(pos.below()).is(Blocks.SCULK);
    }

    @Override
    protected void registerGoals() {
        this.goalSelector.addGoal(6, new RandomStrollGoal(this, 1.0, 40) {
            @Override
            public boolean canUse() {
                return !Skreecher.this.floats() && Skreecher.this.getTarget() == null && super.canUse();
            }
        });
        this.goalSelector.addGoal(8, new RandomLookAroundGoal(this));
        this.targetSelector.addGoal(1, new NearestAttackableTargetGoal<>(this, Player.class, true));
    }

    public boolean isClinging() {
        return this.marked(ACTIVE);
    }

    public boolean isJumping() {
        return this.marked(SIDE);
    }

    public boolean isClapping() {
        return this.marked(FLAG);
    }

    @Override
    protected boolean floats() {
        return this.isClinging() || this.isJumping();
    }

    @Override
    protected double drag() {
        return 0.75;
    }

    /** Não faz barulho para o sculk quando anda. */
    @Override
    public boolean dampensVibrations() {
        return true;
    }

    @Override
    public EntityDimensions getDefaultDimensions(Pose pose) {
        return this.isClinging() ? super.getDefaultDimensions(pose) : STANDING;
    }

    /** Quantos blocos do alto da caixa dela até o teto; nada acima = infinito. */
    private double ceiling(Vec3 from) {
        BlockPos.MutableBlockPos pos = BlockPos.containing(from).mutable();
        for (int i = 0; i < 24 && pos.getY() < this.level().getMaxY(); i++, pos.move(0, 1, 0)) if (this.level().getBlockState(pos).isFaceSturdy(this.level(), pos, Direction.DOWN)) return pos.getY();
        return Double.POSITIVE_INFINITY;
    }

    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float damage) {
        this.drop();
        return super.hurtServer(level, source, damage);
    }

    private void drop() {
        this.mark(ACTIVE, false);
        this.mark(SIDE, false);
        this.quiet();
        this.dazed = 200 + this.random.nextInt(200);
    }

    private void quiet() {
        this.mark(FLAG, false);
        this.clap = 0;
    }

    // ---------------------------------------------------------------- a cabeça

    @Override
    protected void tickMind(ServerLevel level) {
        super.tickMind(level);
        LivingEntity target = this.getTarget();
        if (target != null && !huntable(target)) this.setTarget(target = null);
        if (this.dazed > 0) this.dazed--;
        double top = this.ceiling(this.position().add(0.0, this.getBbHeight() * 0.5, 0.0)), gap = top - this.getBoundingBox().maxY;
        if (this.isJumping()) {
            this.rise(level, gap);
        } else if (this.isClinging()) {
            if (gap > ARMS + 0.6 || this.isInLiquid()) this.mark(ACTIVE, false);
            else this.crawl(target, top);
        } else {
            if (this.dazed == 0 && gap < ARMS - 0.2) this.mark(ACTIVE, true);
            else if (this.dazed == 0 && this.onGround() && gap != Double.POSITIVE_INFINITY && !level.canSeeSky(this.blockPosition()) && this.random.nextInt(target == null ? 120 : 30) == 0) this.mark(SIDE, true);
            else if (target != null && this.dazed == 0 && this.tickCount % 10 == 0) this.navigation.moveTo(target, 1.0);
        }
        int reach = this.isClinging() ? (int) (Math.clamp(gap, 0.0, ARMS) * 100.0) : this.isJumping() ? 150 : 0;
        this.setStore(this.store() + Math.clamp(reach - this.store(), this.isClinging() ? -15 : -50, this.isClinging() ? 15 : 50));
        this.spy(level, target);
    }


    private void rise(ServerLevel level, double gap) {
        this.navigation.stop();
        this.setDeltaMovement(0.0, Math.min(this.getDeltaMovement().y + 0.12, 0.6), 0.0);
        if (this.tickCount % 2 == 0) level.sendParticles(ParticleTypes.SCULK_CHARGE_POP, this.getX(), this.getY() - 0.1, this.getZ(), 2, 0.3, 0.05, 0.3, 0.02);
        // de pé no chão ela também está encostada: só conta o que há em cima
        boolean bumped = this.verticalCollision && !this.verticalCollisionBelow;
        if (gap > ARMS - 1.5 && !bumped || gap == Double.POSITIVE_INFINITY) {
            if (gap == Double.POSITIVE_INFINITY || this.isInLiquid()) this.mark(SIDE, false);
            return;
        }
        this.mark(SIDE, false);
        this.mark(ACTIVE, true);
        this.setDeltaMovement(Vec3.ZERO);
    }

    /** Vai de mão em mão pelo teto: atrás de quem vigia, ou a esmo. */
    private void crawl(@Nullable LivingEntity target, double top) {
        this.navigation.stop();
        if (this.random.nextInt(60) == 0) this.hang = 0.4 + this.random.nextDouble() * 2.6;
        Vec3 to = null;
        if (target != null) {
            to = target.position();
            this.course = null;
        } else {
            if (this.course == null && --this.still <= 0) {
                Vec3 at = this.position().add(this.random.nextInt(17) - 8, 0.0, this.random.nextInt(17) - 8);
                if (this.level().hasChunkAt(BlockPos.containing(at)) && this.ceiling(at) < top + ARMS && this.isOpen(at.add(0.0, 0.5, 0.0))) this.course = at;
                this.still = 25;
            }
            if (this.course != null && this.course.subtract(this.position()).horizontalDistanceSqr() < 0.5 || this.tickCount % 200 == 0) this.course = null;
            to = this.course;
        }
        Vec3 way = this.getDeltaMovement(), out = to == null ? Vec3.ZERO : to.subtract(this.position()).horizontal();
        double far = out.length();
        if (far > 0.4) {
            // à frente o teto pode acabar: ali ela para
            Vec3 step = out.scale(1.0 / far);
            boolean holds = this.ceiling(this.position().add(step.scale(0.8)).add(0.0, this.getBbHeight() * 0.5, 0.0)) - this.getBoundingBox().maxY <= ARMS;
            way = holds ? way.add(step.scale(0.055)) : Vec3.ZERO;
            this.steer(out.x, out.z, 20.0F);
        }
        double want = top - this.hang - this.getBbHeight();
        this.setDeltaMovement(way.x, Math.clamp((want - this.getY()) * 0.15, -0.12, 0.12), way.z);
        if (target != null) this.getLookControl().setLookAt(target, 360.0F, 180.0F);
    }

    /** Quem ela vigia está perto: bate palmas, e os guardiões ouvem. */
    private void spy(ServerLevel level, @Nullable LivingEntity target) {
        if (target == null || this.dazed > 0 || !this.getSensing().hasLineOfSight(target) || target.hasEffect(MobEffects.INVISIBILITY) || this.hasEffect(MobEffects.BLINDNESS)) {
            if (this.isClapping()) this.quiet();
            return;
        }
        double far = target.position().subtract(this.position()).horizontalDistance();
        if (!this.isClapping()) {
            if (far < OVER) {
                this.mark(FLAG, true);
                this.voice("skreecher_detect", 3.0F, 1.0F);
            }
            return;
        }
        if (far > LOST) {
            this.quiet();
            return;
        }
        if (this.clap % 8 == 0) {
            this.voice("skreecher_clap", 2.0F, 0.9F + this.random.nextFloat() * 0.2F);
            this.gameEvent(GameEvent.ENTITY_ACTION);
            level.sendParticles(ParticleTypes.SCULK_CHARGE_POP, this.getX(), this.getY(this.isClinging() ? 0.1 : 0.9), this.getZ(), 5, 0.2, 0.1, 0.2, 0.05);
            for (Warden warden : this.wardens(level)) if (warden.hasLineOfSight(this)) warden.increaseAngerAt(this, 100, false);
        } else if (this.clap % 15 == 0) {
            this.voice("skreecher_call", 2.5F, 0.9F + this.random.nextFloat() * 0.2F);
        }
        if (++this.clap >= SUMMONS && !this.summoned) this.summon(level);
    }

    private List<Warden> wardens(ServerLevel level) {
        return level.getEntitiesOfClass(Warden.class, this.getBoundingBox().inflate(HEARD));
    }

    /** Uma vez na vida, se nenhum guardião está por perto e o lugar é deles, um sai do chão debaixo dela. */
    private void summon(ServerLevel level) {
        this.summoned = true;
        BlockPos.MutableBlockPos pos = this.blockPosition().mutable();
        while (pos.getY() > level.getMinY() && !level.getBlockState(pos.below()).isFaceSturdy(level, pos.below(), Direction.UP)) pos.move(0, -1, 0);
        if (pos.getY() <= level.getMinY() || !level.getBiome(pos).is(Biomes.DEEP_DARK) || !this.wardens(level).isEmpty()) return;
        Warden warden = EntityTypes.WARDEN.create(level, EntitySpawnReason.TRIGGERED);
        if (warden == null) return;
        warden.snapTo(this.getX(), pos.getY(), this.getZ(), this.getYRot(), 0.0F);
        warden.finalizeSpawn(level, level.getCurrentDifficultyAt(pos), EntitySpawnReason.TRIGGERED, null);
        warden.setAttackTarget(this);
        warden.increaseAngerAt(this, 79, false);
        level.addFreshEntity(warden);
    }

    // ---------------------------------------------------------------- o corpo

    @Override
    protected void tickBody() {
        if (this.stood == this.isClinging()) {
            this.stood = !this.isClinging();
            this.refreshDimensions();
        }
        this.leans.toward(Lean.CLING, this.floats() || !this.floats() && this.store() > 0, 1.0F, 5.0F);
        this.leans.toward(Lean.CLAP, this.isClapping(), 1.0F, 5.0F);
    }

    @Override
    public void look(IceLook look, float partialTick) {
        super.look(look, partialTick);
        look.alex.reach = this.store() / 100.0F;
    }

    @Override
    protected void addAdditionalSaveData(ValueOutput output) {
        super.addAdditionalSaveData(output);
        output.putBoolean("Clinging", this.isClinging());
        output.putBoolean("Summoned", this.summoned);
        output.putInt("Dazed", this.dazed);
    }

    @Override
    protected void readAdditionalSaveData(ValueInput input) {
        super.readAdditionalSaveData(input);
        this.mark(ACTIVE, input.getBooleanOr("Clinging", false));
        this.summoned = input.getBooleanOr("Summoned", false);
        this.dazed = input.getIntOr("Dazed", 0);
    }

    @Override
    protected net.minecraft.sounds.@Nullable SoundEvent getAmbientSound() {
        return null;
    }
}
