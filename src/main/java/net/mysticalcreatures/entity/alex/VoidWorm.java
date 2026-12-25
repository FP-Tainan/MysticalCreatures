package net.mysticalcreatures.entity.alex;

import com.mojang.serialization.Codec;
import java.util.Arrays;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.Mth;
import net.minecraft.world.BossEvent;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.boss.enderdragon.EnderDragon;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.mysticalcreatures.Kind;
import net.mysticalcreatures.entity.Creature;
import net.mysticalcreatures.entity.Nudge;
import net.mysticalcreatures.entity.ice.IceLook;
import net.mysticalcreatures.entity.ice.Lean;
import org.jspecify.annotations.Nullable;

/**
 * O verme do vazio, chefe do End: uma cabeça e de vinte e cinco a trinta e nove pedaços, cada um com a sua vida. O golpe na cabeça fere
 * o verme; o pedaço que se quebra o parte em dois, e o que ficou para trás ganha cabeça própria. Ele cerca a presa cuspindo tiros que a
 * perseguem, sobe, despenca sobre ela de boca aberta, e quando não passa, ou não a vê, abre um portal.
 */
public final class VoidWorm extends Segmented {
    private static final EntityDataAccessor<Long> CRACKED = SynchedEntityData.defineId(VoidWorm.class, EntityDataSerializers.LONG);
    private static final EntityDataAccessor<Integer> PARENT = SynchedEntityData.defineId(VoidWorm.class, EntityDataSerializers.INT);
    /** Nasceu de um verme partido: vale menos, some depressa e não larga nada. */
    private static final int SPLINTER = MARK;
    public static final int LEAST = 25, MOST = 39;
    /** A vida de cada pedaço; abaixo da metade ele racha. */
    public static final float PIECE = 30.0F;
    private static final int FEWEST = 3, SWARM = 6, DEATH = 80, SPLINTER_DEATH = 20;
    private static final double NEAR_PORTAL = 2.2, LEAST_JUMP = 12.0;
    private static final float SPIN = 15.0F, UNSPIN = 20.0F, MOST_SPIN = 90.0F;

    /** O que ele faz com a presa: cerca-a, sobe acima dela e despenca. */
    public enum Mode { CIRCLE, RISE, FALL }

    private final float[] health = new float[AlexLook.Links.MOST];
    private final int[] struck = new int[AlexLook.Links.MOST];
    private final float[] spin = new float[AlexLook.Links.MOST + 1], spinBefore = new float[AlexLook.Links.MOST + 1];
    private Mode mode = Mode.CIRCLE;
    private int modeTicks = 100, bite, stuck, unseen, nextGate = 300, gateTicks, spits;
    private double angle;
    private float yawBefore;
    private @Nullable Vec3 course, exit;
    private @Nullable Direction exitSide;
    private @Nullable VoidPortal gate;

    public VoidWorm(EntityType<? extends Creature> type, Level level) {
        super(type, level);
        Arrays.fill(this.health, PIECE);
        Arrays.fill(this.struck, -100);
    }

    /** O verme inteiro, subindo do vazio neste ponto, de olho em quem estiver mais perto. */
    public static @Nullable VoidWorm summon(ServerLevel level, Vec3 at) {
        if (!(Kind.byId("void_worm").type().create(level, EntitySpawnReason.TRIGGERED) instanceof VoidWorm worm)) return null;
        worm.snapTo(at, level.getRandom().nextFloat() * 360.0F, -90.0F);
        worm.setStore(LEAST + level.getRandom().nextInt(MOST - LEAST + 1));
        worm.trail().lay(at, new Vec3(0.0, -1.0, 0.0));
        worm.setDeltaMovement(0.0, 1.0, 0.0);
        Player player = level.getNearestPlayer(at.x, at.y, at.z, 256.0, other -> other instanceof Player near && huntable(near));
        if (player != null) worm.setTarget(player);
        if (!level.addFreshEntity(worm)) return null;
        worm.voice("void_worm_idle", 5.0F, 0.8F);
        return worm;
    }

    @Override
    protected void registerGoals() {
        this.targetSelector.addGoal(1, new HurtByTargetGoal(this));
        this.targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, LivingEntity.class, 10, false, false, (other, level) -> huntable(other) && (other instanceof Player || other instanceof EnderDragon)));
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(CRACKED, 0L);
        builder.define(PARENT, 0);
    }

    public boolean isSplinter() {
        return this.marked(SPLINTER);
    }

    public Mode mode() {
        return this.mode;
    }

    @Override
    protected boolean considersEntityAsAlly(Entity other) {
        return other instanceof VoidWorm || super.considersEntityAsAlly(other);
    }

    // ---------------------------------------------------------------- o corpo

    @Override
    public int links() {
        return this.store();
    }

    private int tails() {
        return Math.min(4, 1 + this.links() / 8);
    }

    @Override
    protected boolean isTail(int index) {
        return index >= this.links() - this.tails();
    }

    @Override
    protected float linkSize(int index) {
        int count = Math.max(1, this.links() - 1);
        float size = 1.0F + 0.5F * index / count;
        return this.isTail(index) ? size * 0.85F : size;
    }

    @Override
    protected double gap(int index) {
        // o primeiro entra na nuca, para não se ver vão entre a cabeça e o corpo
        return index == 0 ? 0.84 : 1.0 + this.linkSize(index) * (this.isTail(index) ? 0.65 : 0.3);
    }

    @Override
    protected float linkWidth() {
        return 1.9F;
    }

    @Override
    protected float linkHeight() {
        return 1.9F;
    }

    @Override
    protected void tickBody() {
        if (!this.level().isClientSide()) {
            if (this.links() == 0) this.setStore(LEAST + this.random.nextInt(MOST - LEAST + 1));
        } else if (this.trail().isEmpty() && this.entityData.get(PARENT) != 0 && this.level().getEntity(this.entityData.get(PARENT)) instanceof VoidWorm parent && !parent.trail().isEmpty()) {
            // o pedaço que se soltou continua pelo caminho por onde vinha
            this.setTrail(parent.trail().cut(this.position()));
        }
        super.tickBody();
        this.leans.toward(Lean.SNAP, this.marked(ACTIVE), 1.0F, 5.0F);
        this.twist();
    }

    /** Nas curvas ele se torce, e a torção corre da cabeça à cauda, um pedaço por tick. */
    private void twist() {
        System.arraycopy(this.spin, 0, this.spinBefore, 0, this.spin.length);
        System.arraycopy(this.spinBefore, 0, this.spin, 1, this.spin.length - 1);
        float turn = Mth.wrapDegrees(this.getYRot() - this.yawBefore);
        this.yawBefore = this.getYRot();
        if (Math.abs(turn) > 1.5F) this.spin[0] = Math.clamp(this.spin[0] + Math.signum(turn) * SPIN, -MOST_SPIN, MOST_SPIN);
        else this.spin[0] = Nudge.to(this.spin[0], 0.0F, UNSPIN);
    }

    @Override
    protected boolean floats() {
        return !this.isNoAi();
    }

    @Override
    protected double drag() {
        return 0.96;
    }

    @Override
    public boolean isPushable() {
        return false;
    }

    @Override
    public boolean isPushedByFluid() {
        return false;
    }

    @Override
    public boolean canBreatheUnderwater() {
        return true;
    }

    @Override
    public boolean causeFallDamage(double distance, float multiplier, DamageSource source) {
        return false;
    }

    // ---------------------------------------------------------------- a cabeça

    private double stride() {
        return this.isSplinter() ? 0.8 : 1.0;
    }

    @Override
    protected void tickMind(ServerLevel level) {
        super.tickMind(level);
        LivingEntity target = this.getTarget();
        if (target != null && !huntable(target)) this.setTarget(target = null);
        if (this.bite > 0) this.bite--;
        if (this.tickCount % 400 == 0) this.mend();
        if (this.tickCount % 5 == 0) this.clear(level, this.getBoundingBox().inflate(0.8), state -> state.is(BlockTags.LEAVES) || state.is(Blocks.BAMBOO) || state.is(Blocks.CHORUS_PLANT) || state.is(Blocks.CHORUS_FLOWER));
        this.shove(level);
        if (this.gate != null) {
            this.thread();
        } else {
            this.seekWay(level, target);
            if (this.gate == null) {
                if (target == null) this.roam();
                else this.fight(level, target);
            }
        }
        this.point(this.getDeltaMovement(), 14.0F, 12.0F);
    }

    private void turnTo(Mode mode, int ticks) {
        this.mode = mode;
        this.modeTicks = ticks;
        this.mark(ACTIVE, mode == Mode.FALL);
    }

    private void roam() {
        if (this.mode != Mode.CIRCLE) this.turnTo(Mode.CIRCLE, 100);
        if (this.course == null || this.course.distanceToSqr(this.position()) < 9.0 || --this.modeTicks <= 0) {
            this.modeTicks = 100;
            double height = this.getY() - this.ground(this.position());
            this.course = this.airAround(this.position(), 8.0, 24.0, height > 30.0 ? -14.0 : -4.0, height < 8.0 ? 12.0 : 5.0);
        }
        if (this.course != null) this.glide(this.course, 0.45 * this.stride(), 0.08, 0.0F);
    }

    private void fight(ServerLevel level, LivingEntity target) {
        Vec3 at = target.getBoundingBox().getCenter();
        this.modeTicks--;
        switch (this.mode) {
            case CIRCLE -> {
                double wide = this.isSplinter() ? 9.0 : 14.0;
                this.angle += 0.6 * this.stride() / wide;
                Vec3 to = new Vec3(at.x + Math.cos(this.angle) * wide, at.y + 5.0 + Math.sin(this.tickCount * 0.05) * 3.0, at.z + Math.sin(this.angle) * wide);
                this.glide(to, 0.65 * this.stride(), 0.1, 0.0F);
                if (++this.spits >= 40 && this.isOpen(target.getEyePosition())) this.spit(level, target);
                if (this.modeTicks <= 0) this.turnTo(Mode.RISE, 100);
            }
            case RISE -> {
                Vec3 to = at.add(0.0, 15.0, 0.0);
                this.glide(to, 0.85 * this.stride(), 0.12, 0.0F);
                if (this.modeTicks <= 0 || this.distanceToSqr(to) < 20.0 || this.verticalCollision && this.getY() > at.y + 5.0) this.turnTo(Mode.FALL, 60);
            }
            case FALL -> {
                this.glide(at.subtract(0.0, this.getBbHeight() * 0.5, 0.0), 1.7 * this.stride(), 0.16, 0.0F);
                if (this.modeTicks <= 0 || this.getY() < at.y - 3.0 || this.modeTicks < 50 && (this.verticalCollision || this.horizontalCollision)) this.turnTo(Mode.CIRCLE, 60 + this.random.nextInt(200));
            }
        }
    }

    /** Quatro tiros de uma vez, um para cada lado da boca; eles é que acham a presa. */
    private void spit(ServerLevel level, LivingEntity target) {
        this.spits = 0;
        Vec3 mouth = this.position().add(0.0, this.getBbHeight() * 0.5, 0.0), way = target.getEyePosition().subtract(mouth).normalize();
        for (int i = 0; i < 4; i++) {
            double side = Math.PI * (0.25 + 0.5 * i);
            Vec3 out = way.scale(0.35).add(this.ahead(0.0, Math.cos(side), Math.sin(side)).subtract(this.position()).scale(0.5));
            AlexShot.shoot(level, AlexShot.Flavor.VOID, this, mouth.add(way.scale(2.0)), out, 0.45, target);
        }
        this.voice("void_worm_hurt", 3.0F, 1.6F);
    }

    /** Quem encosta na cabeça é atirado longe; na queda, de boca aberta, ela morde de verdade. */
    private void shove(ServerLevel level) {
        if (this.bite > 0) return;
        boolean falls = this.mode == Mode.FALL;
        for (LivingEntity other : level.getEntitiesOfClass(LivingEntity.class, this.getBoundingBox().inflate(0.4), other -> other != this && huntable(other) && !this.isAlliedTo(other))) {
            this.bite = 15;
            float damage = falls ? 8.0F + this.random.nextInt(9) : (float) this.getAttributeValue(Attributes.ATTACK_DAMAGE);
            this.wound(level, other, damage);
            this.fling(other, falls ? 1.6 : 0.6, falls ? 1.0 : 0.4);
        }
    }

    // ---------------------------------------------------------------- os portais

    /** Abre caminho quando não passa, quando não vê a presa há um tempo, e às vezes só para surpreender. */
    private void seekWay(ServerLevel level, @Nullable LivingEntity target) {
        boolean blocked = (this.horizontalCollision || this.verticalCollision) && this.position().distanceToSqr(this.xo, this.yo, this.zo) < 0.04;
        this.stuck = blocked ? this.stuck + 1 : 0;
        this.unseen = target != null && !this.isOpen(target.getEyePosition()) ? this.unseen + 1 : 0;
        this.nextGate--;
        if (this.stuck <= 40 && this.unseen <= 80 && this.nextGate > 0) return;
        Vec3 around = target == null ? this.position() : target.position();
        Vec3 out = this.landing(level, around, target == null ? 24.0 : 14.0);
        this.stuck = this.unseen = 0;
        this.nextGate = 200 + this.random.nextInt(1000);
        if (out != null) this.openWay(level, out);
    }

    /** Um lugar onde a cabeça cabe, longe o bastante de onde ela está. */
    private @Nullable Vec3 landing(ServerLevel level, Vec3 around, double reach) {
        for (int i = 0; i < 16; i++) {
            Vec3 at = around.add((this.random.nextDouble() * 2.0 - 1.0) * reach, 6.0 + this.random.nextDouble() * 10.0, (this.random.nextDouble() * 2.0 - 1.0) * reach);
            if (at.distanceToSqr(this.position()) < LEAST_JUMP * LEAST_JUMP || !level.hasChunkAt(BlockPos.containing(at)) || !level.getWorldBorder().isWithinBounds(at.x, at.z)) continue;
            if (level.noCollision(this, this.getDimensions(this.getPose()).makeBoundingBox(at).inflate(0.5))) return at;
        }
        return null;
    }

    /** Um portal na frente dele e outro neste ponto, virado para baixo ou para um lado. */
    public void openWay(ServerLevel level, Vec3 to) {
        Vec3 look = Vec3.directionFromRotation(this.getXRot(), this.getYRot()), center = this.getBoundingBox().getCenter(), from = center;
        for (double far : new double[] {5.0, 3.0, 1.0}) {
            from = center.add(look.scale(far));
            if (this.isOpen(from)) break;
        }
        Direction in = Direction.getApproximateNearest(look.scale(-1.0)), out = this.random.nextInt(3) == 0 ? Direction.from2DDataValue(this.random.nextInt(4)) : Direction.DOWN;
        int life = 160 + this.links() * 4;
        this.gate = VoidPortal.open(level, from, in, life);
        VoidPortal other = VoidPortal.open(level, to.add(0.0, this.getBbHeight() * 0.5, 0.0), out, life);
        VoidPortal.pair(this.gate, other);
        this.exit = to;
        this.exitSide = out;
        this.gateTicks = 0;
    }

    /** Vai para o portal e sai pelo outro. */
    private void thread() {
        if (this.gate == null || this.exit == null || this.exitSide == null) return;
        Vec3 to = this.gate.position().subtract(0.0, this.getBbHeight() * 0.5, 0.0);
        this.glide(to, 0.8 * this.stride(), 0.2, 0.0F);
        if (this.gate.tickCount < 12 || this.position().distanceTo(to) > NEAR_PORTAL && ++this.gateTicks < 50 && !this.gate.isRemoved()) return;
        Vec3 way = new Vec3(this.exitSide.step());
        this.snapTo(this.exit, this.getYRot(), this.getXRot());
        this.setDeltaMovement(way.scale(0.8));
        this.needsSync = true;
        this.gate = null;
        this.course = null;
        this.voice("void_worm_idle", 4.0F, 1.2F);
    }

    // ---------------------------------------------------------------- os pedaços

    public float pieceHealth(int index) {
        return this.health[index];
    }

    /** Um pouco por vez, os pedaços se refazem. */
    private void mend() {
        for (int i = 0; i < this.links(); i++) if (this.health[i] < PIECE) this.setPieceHealth(i, this.health[i] + 1.0F);
    }

    private void setPieceHealth(int index, float health) {
        this.health[index] = Math.min(PIECE, health);
        long cracked = this.entityData.get(CRACKED), bit = 1L << index;
        this.entityData.set(CRACKED, this.health[index] < PIECE * 0.5F ? cracked | bit : cracked & ~bit);
    }

    /** O golpe no pedaço só fere o pedaço; a cabeça geme, e ele se quebra quando a vida dele acaba. */
    @Override
    public boolean hurtPart(ServerLevel level, DamageSource source, float damage, int index) {
        if (damage <= 0.0F || this.isDeadOrDying() || index >= this.links() || this.isInvulnerableTo(level, source) || source.getEntity() instanceof VoidWorm || this.tickCount - this.struck[index] < 10) return false;
        this.struck[index] = this.tickCount;
        if (source.getEntity() instanceof LivingEntity attacker && huntable(attacker)) this.setLastHurtByMob(attacker);
        this.setPieceHealth(index, this.health[index] - damage);
        this.voice("void_worm_hurt", 2.0F, 1.3F);
        if (this.health[index] <= 0.0F) this.sever(level, index);
        return true;
    }

    /** O pedaço quebrado some; o que vinha atrás dele, se ainda for um corpo, vira outro verme. */
    private void sever(ServerLevel level, int index) {
        int count = this.links(), behind = count - index - 1;
        Vec3 at = this.link(index).add(0.0, 1.0, 0.0);
        level.sendParticles(ParticleTypes.REVERSE_PORTAL, at.x, at.y, at.z, 60, 0.8, 0.8, 0.8, 0.2);
        level.sendParticles(ParticleTypes.EXPLOSION, at.x, at.y, at.z, 2, 0.4, 0.4, 0.4, 0.0);
        if (behind > FEWEST && level.getEntitiesOfClass(VoidWorm.class, new AABB(this.blockPosition()).inflate(128.0), VoidWorm::isSplinter).size() < SWARM) this.splinter(level, index + 1, count);
        int left = Math.max(1, index);
        for (int i = left; i < this.health.length; i++) this.health[i] = PIECE;
        if (index == 0) this.health[0] = PIECE;
        this.setStore(left);
        this.entityData.set(CRACKED, 0L);
        for (int i = 0; i < left; i++) this.setPieceHealth(i, this.health[i]);
    }

    private void splinter(ServerLevel level, int head, int count) {
        if (!(this.getType().create(level, EntitySpawnReason.TRIGGERED) instanceof VoidWorm half)) return;
        Vec3 at = this.link(head), way = this.link(head - 1).subtract(at);
        half.mark(SPLINTER, true);
        half.getAttribute(Attributes.MAX_HEALTH).setBaseValue(this.getAttributeBaseValue(Attributes.MAX_HEALTH) * (this.isSplinter() ? 1.0 : 0.5));
        half.setHealth(half.getMaxHealth());
        half.setStore(count - head - 1);
        for (int i = head + 1; i < count; i++) half.setPieceHealth(i - head - 1, this.health[i]);
        half.snapTo(at, (float) (Mth.atan2(way.z, way.x) * Mth.RAD_TO_DEG) - 90.0F, (float) (-Mth.atan2(way.y, way.horizontalDistance()) * Mth.RAD_TO_DEG));
        half.setTrail(this.trail().cut(at));
        half.entityData.set(PARENT, this.getId());
        half.angle = this.angle + Math.PI;
        half.setTarget(this.getTarget());
        level.addFreshEntity(half);
    }

    // ---------------------------------------------------------------- vida e morte

    @Override
    protected int deathTicks() {
        return this.isSplinter() ? SPLINTER_DEATH : DEATH;
    }

    @Override
    protected void tickDeath() {
        super.tickDeath();
        if (!(this.level() instanceof ServerLevel level)) return;
        this.setDeltaMovement(this.getDeltaMovement().scale(0.8).add(0.0, 0.02, 0.0));
        // desfaz-se da cauda para a cabeça
        int gone = Math.clamp(this.links() - 1 - this.deathTime * this.links() / Math.max(1, this.deathTicks()), 0, Math.max(0, this.links() - 1));
        Vec3 at = this.link(gone).add(0.0, 0.8, 0.0);
        level.sendParticles(ParticleTypes.REVERSE_PORTAL, at.x, at.y, at.z, 24, 0.7, 0.7, 0.7, 0.15);
    }

    @Override
    protected @Nullable String lootName() {
        return this.isSplinter() ? "" : null;
    }

    @Override
    protected int getBaseExperienceReward(ServerLevel level) {
        return this.isSplinter() ? 10 : super.getBaseExperienceReward(level);
    }

    /** O que ele larga fica parado no ar, para não cair no vazio de onde ele veio. */
    @Override
    public @Nullable ItemEntity spawnAtLocation(ServerLevel level, ItemStack stack, Vec3 offset) {
        ItemEntity item = super.spawnAtLocation(level, stack, offset);
        if (item != null) {
            item.setNoGravity(true);
            item.setGlowingTag(true);
            item.setDeltaMovement(Vec3.ZERO);
            item.setUnlimitedLifetime();
        }
        return item;
    }

    @Override
    protected BossEvent.BossBarColor barColor() {
        return BossEvent.BossBarColor.BLUE;
    }

    @Override
    protected boolean barDarkens() {
        return true;
    }

    @Override
    protected boolean barShown() {
        return !this.isSplinter();
    }

    @Override
    protected void addAdditionalSaveData(ValueOutput output) {
        super.addAdditionalSaveData(output);
        output.putBoolean("Splinter", this.isSplinter());
        output.store("Pieces", Codec.FLOAT.listOf(), java.util.stream.IntStream.range(0, this.links()).mapToObj(i -> this.health[i]).toList());
    }

    @Override
    protected void readAdditionalSaveData(ValueInput input) {
        super.readAdditionalSaveData(input);
        this.mark(SPLINTER, input.getBooleanOr("Splinter", false));
        List<Float> pieces = input.read("Pieces", Codec.FLOAT.listOf()).orElse(List.of());
        for (int i = 0; i < Math.min(pieces.size(), this.health.length); i++) this.setPieceHealth(i, pieces.get(i));
    }

    @Override
    public boolean removeWhenFarAway(double distSqr) {
        return false;
    }

    // ---------------------------------------------------------------- desenho e voz

    @Override
    public void look(IceLook look, float partialTick) {
        super.look(look, partialTick);
        long cracked = this.entityData.get(CRACKED);
        look.alex.roll = Mth.lerp(partialTick, this.spinBefore[0], this.spin[0]);
        AlexLook.Links links = look.alex.links;
        int gone = this.deathTime == 0 ? links.count : links.count - (int) ((this.deathTime + partialTick) * links.count / Math.max(1, this.deathTicks()));
        links.count = Math.clamp(gone, 0, links.count);
        for (int i = 0; i < links.count; i++) {
            links.roll[i] = Mth.lerp(partialTick, this.spinBefore[i + 1], this.spin[i + 1]);
            links.hurt[i] = (cracked >>> i & 1L) != 0L;
        }
    }

    @Override
    protected float getSoundVolume() {
        return this.isSplinter() ? 2.0F : 4.0F;
    }

    @Override
    protected @Nullable SoundEvent getDeathSound() {
        return alexSound("void_worm_hurt");
    }
}
