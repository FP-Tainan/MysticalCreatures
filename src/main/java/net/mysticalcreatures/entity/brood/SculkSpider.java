package net.mysticalcreatures.entity.brood;

import java.util.function.BiConsumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.RandomSource;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.SpawnGroupData;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.gameevent.DynamicGameEventListener;
import net.minecraft.world.level.gameevent.EntityPositionSource;
import net.minecraft.world.level.gameevent.GameEvent;
import net.minecraft.world.level.gameevent.PositionSource;
import net.minecraft.world.level.gameevent.vibrations.VibrationSystem;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.mysticalcreatures.block.BroodBlocks;
import net.mysticalcreatures.entity.Creature;
import net.mysticalcreatures.entity.ice.IceLook;
import org.jspecify.annotations.Nullable;

/**
 * A aranha do sculk pende do teto por um fio e dorme de ouvido no chão: o primeiro barulho a põe em alerta, o segundo a acorda. Cortar o fio
 * ou feri-la a derruba na hora. A picada traz a escuridão, e no escuro quem está longe não a vê.
 */
public final class SculkSpider extends WebSpider implements VibrationSystem {
    private static final EntityDataAccessor<Boolean> HANGING = SynchedEntityData.defineId(SculkSpider.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Boolean> ALERT = SynchedEntityData.defineId(SculkSpider.class, EntityDataSerializers.BOOLEAN);
    /** A que altura do chão, no mínimo, ela pende, e até onde procura o teto. */
    private static final int LOW = 3, REACH = 44;
    private static final int ALERT_TICKS = 24, REST = 50, RISING = 10, NOISES = 2, EARS = 8;
    private static final double SIGHT = 24.0, APART = 25.0;
    private final VibrationSystem.Data vibrations = new VibrationSystem.Data();
    private final VibrationSystem.User ears = new Ears();
    private final DynamicGameEventListener<VibrationSystem.Listener> listener = new DynamicGameEventListener<>(new VibrationSystem.Listener(this));
    /** Onde ela está pendurada: o fio começa logo acima. */
    private @Nullable BlockPos perch;
    private int alert, rest, noises, waking;

    public SculkSpider(EntityType<? extends Creature> type, Level level) {
        super(type, level);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(HANGING, false);
        builder.define(ALERT, false);
    }

    public boolean isHanging() {
        return this.entityData.get(HANGING);
    }

    public boolean isAlert() {
        return this.entityData.get(ALERT);
    }

    // ---------------------------------------------------------------- o fio

    private static boolean isFree(BlockState state) {
        return state.isAir() || state.is(BroodBlocks.SCULK_STRING) || state.is(Blocks.SCULK_VEIN);
    }

    /** Quantos blocos acima deste fica o teto que segura um fio; 0 = não há. */
    private static int ceiling(LevelReader level, BlockPos floor) {
        for (int up = 1; up <= REACH; up++) {
            BlockPos at = floor.above(up);
            BlockState state = level.getBlockState(at);
            if (isFree(state)) continue;
            return state.isFaceSturdy(level, at, Direction.DOWN) ? up : 0;
        }
        return 0;
    }

    /** Só no fundo escuro, com teto para o fio e nenhuma outra por perto. */
    static boolean mayBeBorn(ServerLevelAccessor level, BlockPos pos) {
        return ceiling(level, pos) >= LOW + 2 && level.getEntitiesOfClass(SculkSpider.class, new AABB(pos).inflate(APART), Entity::isAlive).isEmpty();
    }

    @Override
    public SpawnGroupData finalizeSpawn(ServerLevelAccessor level, DifficultyInstance difficulty, EntitySpawnReason reason, @Nullable SpawnGroupData data) {
        SpawnGroupData result = super.finalizeSpawn(level, difficulty, reason, data);
        if (reason == EntitySpawnReason.NATURAL || reason == EntitySpawnReason.STRUCTURE) this.hang(level, this.blockPosition(), this.random);
        return result;
    }

    /** Pendura-se acima daquele chão, a uma altura ao acaso, e estica o fio até o teto. */
    public boolean hang(ServerLevelAccessor level, BlockPos floor, RandomSource random) {
        int ceiling = ceiling(level, floor);
        if (ceiling < LOW + 2) return false;
        int up = LOW + random.nextInt(ceiling - LOW - 1);
        for (int i = up; i < ceiling; i++) level.setBlock(floor.above(i), (i == up ? Blocks.AIR : BroodBlocks.SCULK_STRING).defaultBlockState(), Block.UPDATE_ALL);
        this.perch = floor.above(up);
        this.noises = this.waking = 0;
        this.snapTo(Vec3.atBottomCenterOf(this.perch), this.getYRot(), 0.0F);
        this.still(true);
        return true;
    }

    private void still(boolean still) {
        this.entityData.set(HANGING, still);
        this.setNoAi(still);
        this.setNoGravity(still);
        this.setDeltaMovement(Vec3.ZERO);
        if (still) this.setTarget(null);
    }

    /** Solta o fio, cai e procura quem a incomodou. */
    public void drop() {
        this.drop(null);
    }

    /** O mesmo, sem tocar no pedaço de fio que o jogador está quebrando: esse é dele. */
    private void drop(@Nullable BlockPos spared) {
        if (!this.isHanging()) return;
        BlockPos perch = this.perch;
        this.perch = null;
        this.still(false);
        if (!(this.level() instanceof ServerLevel level)) return;
        if (perch != null) for (int i = 1; i <= REACH && level.getBlockState(perch.above(i)).is(BroodBlocks.SCULK_STRING); i++) if (!perch.above(i).equals(spared)) level.removeBlock(perch.above(i), false);
        if (!this.isAlive()) return;
        Player near = level.getNearestPlayer(this.getX(), this.getY(), this.getZ(), SIGHT, entity -> entity instanceof LivingEntity prey && huntable(prey));
        this.setTarget(near);
        this.startle();
        this.rest = REST;
        level.gameEvent(near, GameEvent.SCULK_SENSOR_TENDRILS_CLICKING, this.blockPosition());
    }

    /** Alguém mexeu no fio que passa aqui: a que pende dele cai. */
    public static void cut(ServerLevel level, BlockPos string) {
        BlockPos at = string.below();
        for (int i = 0; i < REACH && level.getBlockState(at).is(BroodBlocks.SCULK_STRING); i++) at = at.below();
        for (SculkSpider spider : level.getEntitiesOfClass(SculkSpider.class, new AABB(at).inflate(0.2), SculkSpider::isHanging)) spider.drop(string);
    }

    // ---------------------------------------------------------------- de ouvido

    private void startle() {
        this.alert = ALERT_TICKS;
        this.entityData.set(ALERT, true);
        this.playSound(SoundEvents.SCULK_CLICKING, 0.7F, 0.9F + this.random.nextFloat() * 0.2F);
    }

    /** Pendurada ela não pensa, mas ouve: por isso aqui, e não com o resto da cabeça. */
    @Override
    public void tick() {
        super.tick();
        if (!(this.level() instanceof ServerLevel level) || !this.isAlive()) return;
        VibrationSystem.Ticker.tick(level, this.vibrations, this.ears);
        if (this.alert > 0 && --this.alert == 0) this.entityData.set(ALERT, false);
        if (this.rest > 0) this.rest--;
        if (!this.isHanging()) return;
        this.setDeltaMovement(Vec3.ZERO);
        if (this.waking > 0 && --this.waking == 0 || this.perch != null && this.tickCount % 20 == 0 && !level.getBlockState(this.perch.above()).is(BroodBlocks.SCULK_STRING)) this.drop();
    }

    private void hear(@Nullable Entity source) {
        if (this.rest > 0 || this.waking > 0) return;
        this.startle();
        if (this.isHanging() && ++this.noises < NOISES) return;
        if (this.isHanging()) this.waking = RISING;
        this.rest = REST;
        if (this.level() instanceof ServerLevel level) level.gameEvent(source, GameEvent.SCULK_SENSOR_TENDRILS_CLICKING, this.blockPosition());
    }

    @Override
    public VibrationSystem.Data getVibrationData() {
        return this.vibrations;
    }

    @Override
    public VibrationSystem.User getVibrationUser() {
        return this.ears;
    }

    @Override
    public void updateDynamicGameEventListener(BiConsumer<DynamicGameEventListener<?>, ServerLevel> action) {
        if (this.level() instanceof ServerLevel level) action.accept(this.listener, level);
    }

    private final class Ears implements VibrationSystem.User {
        private final PositionSource source = new EntityPositionSource(SculkSpider.this, SculkSpider.this.getEyeHeight());

        @Override
        public int getListenerRadius() {
            return EARS;
        }

        @Override
        public PositionSource getPositionSource() {
            return this.source;
        }

        @Override
        public boolean canReceiveVibration(ServerLevel level, BlockPos pos, Holder<GameEvent> event, GameEvent.Context context) {
            return SculkSpider.this.rest == 0 && SculkSpider.this.isAlive() && !(context.sourceEntity() instanceof SculkSpider);
        }

        @Override
        public void onReceiveVibration(ServerLevel level, BlockPos pos, Holder<GameEvent> event, @Nullable Entity by, @Nullable Entity shooter, float distance) {
            SculkSpider.this.hear(shooter == null ? by : shooter);
        }
    }

    // ---------------------------------------------------------------- corpo

    @Override
    protected void bite(ServerLevel level, LivingEntity victim) {
        victim.addEffect(new MobEffectInstance(MobEffects.DARKNESS, 160), this);
    }

    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float damage) {
        this.drop();
        return super.hurtServer(level, source, damage);
    }

    /** Ela se solta do teto e pousa de pé. */
    @Override
    public boolean causeFallDamage(double distance, float multiplier, DamageSource source) {
        return false;
    }

    @Override
    public boolean isPushable() {
        return !this.isHanging() && super.isPushable();
    }

    @Override
    public boolean removeWhenFarAway(double distance) {
        return !this.isHanging() && super.removeWhenFarAway(distance);
    }

    /** Quem está debaixo da escuridão só a vê quando já é tarde. */
    @Override
    public boolean isInvisibleTo(Player player) {
        return player.hasEffect(MobEffects.DARKNESS) && this.distanceToSqr(player) > 16.0 || super.isInvisibleTo(player);
    }

    @Override
    protected String pose() {
        return this.isHanging() ? "hang" : super.pose();
    }

    @Override
    public void look(IceLook look, float partialTick) {
        super.look(look, partialTick);
        look.asleep = this.isHanging();
        look.guard = this.isAlert();
    }

    @Override
    protected @Nullable SoundEvent getAmbientSound() {
        return this.isHanging() ? null : super.getAmbientSound();
    }

    @Override
    protected void addAdditionalSaveData(ValueOutput output) {
        super.addAdditionalSaveData(output);
        output.putBoolean("Hanging", this.isHanging());
        output.storeNullable("Perch", BlockPos.CODEC, this.perch);
    }

    @Override
    protected void readAdditionalSaveData(ValueInput input) {
        super.readAdditionalSaveData(input);
        this.perch = input.read("Perch", BlockPos.CODEC).orElse(null);
        if (input.getBooleanOr("Hanging", false)) this.still(true);
    }
}
