package net.mysticalcreatures.entity.fangs;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.util.Mth;
import net.minecraft.world.BossEvent;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Explosion;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.mysticalcreatures.entity.Creature;
import org.jspecify.annotations.Nullable;

/**
 * O verme roxo, o chefe do Fangs n' Claws: preso no lugar de onde sai, 12 blocos de altura, sete pedaços que se pode ferir.
 * Com metade da vida passa à segunda fase, que abre com o sopro de ácido. Escondido no chão, ninguém o fere e ele se cura.
 */
public class PurpleWorm extends FangCreature {
    public static final int HIDDEN = 0, SHOWING = 1, OUT = 2, HIDING = 3;
    public static final int SHOW_TICKS = 10, HIDE_TICKS = 15, PATIENCE = 200;
    static final double REVEAL_RANGE = 20.0;
    public static final int CLAW = 25, CLAW_FREE = 16, CLAW_HIT = 15, BITE = 25, SPIT = 25, SPIT_HIT = 12, BREATH = 120, SUMMON = 120, SUMMON_HIT = 25, VOLLEY = 65;
    private static final List<Integer> SALVOS = List.of(38, 48, 58), CLOUDS = List.of(60, 70, 80, 90);
    /** Os pedaços, de baixo para cima: o osso de cada um e o lado da caixa. */
    static final String[] BONES = {"base", "part1", "part2", "part3", "part4", "part5", "Head"};
    static final float[] SIZES = {3.25F, 3.0F, 2.75F, 2.5F, 2.25F, 2.0F, 2.75F};
    private static final EntityDataAccessor<Integer> STATE = SynchedEntityData.defineId(PurpleWorm.class, EntityDataSerializers.INT);
    private static @Nullable Rig rig;

    private final ServerBossEvent bar = new ServerBossEvent(Mth.createInsecureUUID(this.random), this.getDisplayName(), BossEvent.BossBarColor.PURPLE, BossEvent.BossBarOverlay.PROGRESS);
    private final @Nullable WormPart[] parts = new WormPart[BONES.length];
    private final Set<UUID> bitten = new HashSet<>();
    private int alone, phase = 1;
    private int spitCooldown, multiCooldown, volleyCooldown, breathCooldown, summonCooldown;
    private @Nullable LivingEntity victim;
    private @Nullable Vec3 volleyAim;
    private @Nullable Vec3 root;
    private float want;
    /** O giro da cabeça, somado ao da animação e repartido entre ela e os dois anéis de baixo. */
    private float headYaw, headYawOld, headPitch, headPitchOld;

    public PurpleWorm(EntityType<? extends Creature> type, Level level) {
        super(type, level);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(STATE, HIDDEN);
    }

    @Override
    protected void registerGoals() {
        this.targetSelector.addGoal(1, new HurtByTargetGoal(this));
        this.targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, true));
    }

    public int state() {
        return this.entityData.get(STATE);
    }

    public boolean isHidden() {
        return this.state() == HIDDEN;
    }

    public int phase() {
        return this.phase;
    }

    // ---------------------------------------------------------------- esconder

    /** Sai do chão. */
    public void emerge() {
        this.entityData.set(STATE, SHOWING);
        this.act(Action.REVEAL, SHOW_TICKS);
        this.sound("worm_emerge", 2.0F, 1.0F);
    }

    private void burrow() {
        this.entityData.set(STATE, HIDING);
        this.alone = 0;
        this.act(Action.HIDE, HIDE_TICKS);
        this.sound("worm_hide", 1.8F, 1.0F);
    }

    @Override
    protected void tickMind(ServerLevel level) {
        boolean near = level.getNearestPlayer(this.getX(), this.getY(), this.getZ(), REVEAL_RANGE, false) != null;
        switch (this.state()) {
            case HIDDEN -> {
                if (this.getHealth() < this.getMaxHealth()) this.heal(0.5F);
                if (near) this.emerge();
            }
            case OUT -> {
                this.alone = near ? 0 : this.alone + 1;
                if (this.alone >= PATIENCE) this.burrow();
                else this.fight(level);
            }
            // voltou do disco no meio do caminho
            default -> {
                if (!this.acting()) this.entityData.set(STATE, this.state() == SHOWING ? OUT : HIDDEN);
            }
        }
        this.bar.setVisible(!this.isHidden());
        this.bar.setProgress(this.getHealth() / this.getMaxHealth());
    }

    // ---------------------------------------------------------------- virar

    private float yawError() {
        return Mth.wrapDegrees(this.want - this.getYRot());
    }

    private static boolean turning(Action action) {
        return action.ordinal() >= Action.TURN_RIGHT_START.ordinal() && action.ordinal() <= Action.TURN_LEFT_END.ordinal();
    }

    /** Vira devagar para o alvo; além de 80 graus, com a animação de se arrastar em volta. */
    private void turn() {
        LivingEntity target = this.watched();
        if (target == null) {
            if (turning(this.action())) this.stopAct();
            return;
        }
        double dx = target.getX() - this.getX(), dz = target.getZ() - this.getZ();
        if (dx * dx + dz * dz > 1.0E-6) this.want = (float) (Mth.atan2(dz, dx) * Mth.RAD_TO_DEG) - 90.0F;
        float error = this.yawError(), far = Math.abs(error);
        Action action = this.action();
        boolean right = error > 0.0F;
        if (this.state() == OUT && !this.acting() && far > 80.0F) {
            this.act(right ? Action.TURN_RIGHT_START : Action.TURN_LEFT_START, 10);
        } else if (action == Action.TURN_RIGHT || action == Action.TURN_LEFT) {
            if (far <= 80.0F) this.act(action == Action.TURN_RIGHT ? Action.TURN_RIGHT_END : Action.TURN_LEFT_END, 20);
            else if (right != (action == Action.TURN_RIGHT)) this.act(right ? Action.TURN_RIGHT : Action.TURN_LEFT, HOLD);
        }
        action = this.action();
        if (action == Action.TURN_RIGHT_START || action == Action.TURN_LEFT_START) return;
        float speed = action == Action.BITE && this.actTick() <= 10 ? 8.0F : far > 80.0F ? 5.0F : far > 45.0F ? 3.0F : 1.0F;
        this.setYRot(Mth.wrapDegrees(this.getYRot() + Math.clamp(error, -speed, speed)));
    }

    /** Para quem ele olha: o alvo ou o jogador mais perto. */
    private @Nullable LivingEntity watched() {
        LivingEntity target = this.getTarget();
        return target != null && target.isAlive() ? target : this.level().getNearestPlayer(this.getX(), this.getY(), this.getZ(), 40.0, false);
    }

    private void trackHead() {
        this.headYawOld = this.headYaw;
        this.headPitchOld = this.headPitch;
        LivingEntity target = this.watched();
        float yaw = 0.0F, pitch = 0.0F;
        if (target != null) {
            double dx = target.getX() - this.getX(), dz = target.getZ() - this.getZ(), dy = target.getEyeY() - (this.getY() + 11.5);
            yaw = Math.clamp(Mth.wrapDegrees((float) (Mth.atan2(dz, dx) * Mth.RAD_TO_DEG) - 90.0F - this.getYRot()), -75.0F, 75.0F);
            pitch = Math.clamp((float) (-Mth.atan2(dy, Math.sqrt(dx * dx + dz * dz)) * Mth.RAD_TO_DEG), -75.0F, 75.0F);
        }
        this.headYaw += (yaw - this.headYaw) * 0.35F;
        this.headPitch += (pitch - this.headPitch) * 0.35F;
    }

    /** A cabeça vira até 25 graus; o que falta vai para os dois anéis abaixo dela, 18 cada. */
    private Map<String, float[]> neck(float partialTick) {
        float yaw = Mth.lerp(partialTick, this.headYawOld, this.headYaw), pitch = Mth.lerp(partialTick, this.headPitchOld, this.headPitch);
        Map<String, float[]> turns = new HashMap<>();
        String[] bones = {"Head", "part5", "part4"};
        for (int i = 0; i < bones.length; i++) {
            float limit = i == 0 ? 25.0F : 18.0F, y = Math.clamp(yaw, -limit, limit), p = Math.clamp(pitch, -limit, limit);
            turns.put(bones[i], new float[] {p, y, 0.0F});
            yaw -= y;
            pitch -= p;
        }
        return turns;
    }

    // ---------------------------------------------------------------- o corpo

    private static Rig rig() {
        if (rig == null) rig = Rig.load("purple_worm");
        return rig;
    }

    private Rig.Stance stance() {
        float seconds = this.level().isClientSide() ? this.actionSeconds(1.0F) : this.actTick() / 20.0F;
        return new Rig.Stance("idle", this.tickCount / 20.0F, this.action().role, seconds, this.neck(1.0F));
    }

    /** Onde um osso está no mundo agora. */
    public Vec3 bone(String name) {
        return this.position().add(rig().locate(name, this.stance(), this.getYRot()));
    }

    /** Os sete pedaços existem enquanto ele está fora do chão e seguem os ossos da animação. */
    private void placeParts(ServerLevel level) {
        boolean out = !this.isHidden() && this.isAlive();
        Rig.Stance stance = out ? this.stance() : null;
        for (int i = 0; i < this.parts.length; i++) {
            WormPart part = this.parts[i];
            if (stance == null) {
                if (part != null) part.discard();
                this.parts[i] = null;
                continue;
            }
            Vec3 at = this.position().add(rig().locate(BONES[i], stance, this.getYRot()));
            if (i == BONES.length - 1) at = at.add(Vec3.directionFromRotation(0.0F, this.getYRot()).scale(1.5));
            boolean fresh = part == null || part.isRemoved();
            if (fresh) part = this.parts[i] = new WormPart(this, i);
            part.setPos(at.x, at.y - SIZES[i] * 0.5, at.z);
            if (fresh) level.addFreshEntity(part);
        }
    }

    public List<WormPart> parts() {
        List<WormPart> list = new ArrayList<>();
        for (WormPart part : this.parts) if (part != null) list.add(part);
        return list;
    }

    @Override
    public void tick() {
        super.tick();
        if (this.level() instanceof ServerLevel level) {
            this.setDeltaMovement(this.getDeltaMovement().multiply(0.0, 1.0, 0.0));
            if (this.root == null) this.root = this.position();
            else if (this.getX() != this.root.x || this.getZ() != this.root.z) this.setPos(this.root.x, this.getY(), this.root.z);
            if (!this.isNoAi() && this.isAlive() && !FangEffects.helpless(this)) this.turn();
        } else if (!this.isHidden() && this.isAlive()) {
            this.fume();
        }
        this.yBodyRot = this.yHeadRot = this.getYRot();
        this.yBodyRotO = this.yHeadRotO = this.yRotO;
        this.trackHead();
        if (this.level() instanceof ServerLevel level) this.placeParts(level);
    }

    @Override
    public void remove(RemovalReason reason) {
        super.remove(reason);
        for (WormPart part : this.parts) if (part != null) part.discard();
    }

    // ---------------------------------------------------------------- briga

    private double clawReach(LivingEntity target) {
        return this.getBbWidth() * 0.5 + target.getBbWidth() + 4.0;
    }

    /** As garras deixam começar outro golpe antes de a animação acabar. */
    private boolean free() {
        if (!this.acting()) return true;
        return (this.acting(Action.CLAW_RIGHT) || this.acting(Action.CLAW_LEFT)) && this.actTick() >= CLAW_FREE;
    }

    private void fight(ServerLevel level) {
        if (this.spitCooldown > 0) this.spitCooldown--;
        if (this.multiCooldown > 0) this.multiCooldown--;
        if (this.volleyCooldown > 0) this.volleyCooldown--;
        if (this.breathCooldown > 0) this.breathCooldown--;
        if (this.summonCooldown > 0) this.summonCooldown--;
        boolean half = this.getHealth() <= this.getMaxHealth() * 0.5F;
        if (this.phase == 2 && !half) this.phase = 1;
        if (!this.free()) return;
        if (this.phase == 1 && half) {
            this.phase = 2;
            this.use(Action.BREATH, this.getTarget());
            return;
        }
        LivingEntity target = this.getTarget();
        if (target == null || !target.isAlive()) return;
        double distance = this.distanceTo(target);
        boolean facing = Math.abs(this.yawError()) <= 35.0F, sees = this.hasLineOfSight(target), second = this.phase == 2;
        List<Action> options = new ArrayList<>();
        if (distance <= this.clawReach(target)) options.add(this.random.nextBoolean() ? Action.CLAW_RIGHT : Action.CLAW_LEFT);
        if (distance >= 4.0 && distance <= 10.0) options.add(Action.BITE);
        if (this.summonCooldown <= 0 && distance <= 30.0) options.add(Action.SUMMON);
        if (!second && this.spitCooldown <= 0 && sees && facing) options.add(Action.SPLIT);
        if (second && this.multiCooldown <= 0 && sees && facing && distance >= 6.0 && distance <= 26.0) options.add(Action.MULTISPLIT);
        if (second && this.volleyCooldown <= 0 && facing && distance >= 8.0 && distance <= 30.0) options.add(Action.VOLLEY);
        if (second && this.breathCooldown <= 0 && sees && facing && distance >= 5.0 && distance <= 16.0) options.add(Action.BREATH);
        if (!options.isEmpty()) this.use(options.get(this.random.nextInt(options.size())), target);
    }

    /** Começa um golpe. */
    public void use(Action attack, @Nullable LivingEntity target) {
        this.victim = target;
        this.volleyAim = null;
        this.bitten.clear();
        this.act(attack, switch (attack) {
            case CLAW_RIGHT, CLAW_LEFT -> CLAW;
            case BITE -> BITE;
            case SPLIT, MULTISPLIT -> SPIT;
            case VOLLEY -> VOLLEY;
            case BREATH -> BREATH;
            case SUMMON -> SUMMON;
            default -> throw new IllegalArgumentException(attack.name());
        });
    }

    private boolean victimAlive() {
        return this.victim != null && this.victim.isAlive();
    }

    @Override
    protected void onAct(ServerLevel level, Action action, int tick) {
        switch (action) {
            case CLAW_RIGHT, CLAW_LEFT -> {
                if (tick == 12) this.sound("worm_claw", 1.2F, 0.95F + this.random.nextFloat() * 0.1F);
                if (tick == CLAW_HIT && this.victimAlive() && this.distanceTo(this.victim) <= this.clawReach(this.victim)) this.maul(level, this.victim, 3.0);
            }
            case BITE -> {
                if (tick == 2) this.sound("worm_bite", 1.3F, 0.95F + this.random.nextFloat() * 0.1F);
                if (tick >= 6 && tick <= 22) this.snap(level);
            }
            case SPLIT -> {
                if (tick != SPIT_HIT || !this.victimAlive()) return;
                this.spit(level, this.muzzle(this.victim), this.victim, 1.0F);
                this.sound("worm_split", 2.6F, 0.95F + this.random.nextFloat() * 0.1F);
            }
            case MULTISPLIT -> {
                if (tick != SPIT_HIT || !this.victimAlive()) return;
                this.spit(level, this.muzzle(this.victim), this.victim, 2.0F);
                this.spit(level, this.bone("Mini Head L"), this.victim, 1.0F);
                this.spit(level, this.bone("Mini Head R"), this.victim, 1.0F);
                this.sound("worm_split", 2.8F, 0.9F + this.random.nextFloat() * 0.1F);
            }
            case VOLLEY -> {
                if (tick == 2) this.sound("worm_volley", 2.6F, 1.0F);
                int salvo = SALVOS.indexOf(tick);
                if (salvo == 0 && this.victimAlive()) this.volleyAim = this.victim.position();
                if (salvo >= 0 && this.volleyAim != null) this.salvo(level, salvo, this.volleyAim);
            }
            case BREATH -> {
                if (tick == 2) this.sound("worm_breath", 2.0F, 1.0F);
                if (tick < 50 || tick > 100) return;
                this.breathe(level);
                if (CLOUDS.contains(tick)) this.cloud(level);
            }
            case SUMMON -> {
                if (tick == SUMMON_HIT && this.victimAlive()) for (int i = 0; i < this.phase; i++) this.arm(level, this.victim);
            }
            default -> { }
        }
    }

    @Override
    protected void onActEnd(ServerLevel level, Action action) {
        switch (action) {
            case REVEAL -> this.entityData.set(STATE, OUT);
            case HIDE -> this.entityData.set(STATE, HIDDEN);
            case TURN_RIGHT_START -> this.act(Action.TURN_RIGHT, HOLD);
            case TURN_LEFT_START -> this.act(Action.TURN_LEFT, HOLD);
            case SPLIT -> this.spitCooldown = 30;
            case MULTISPLIT -> this.multiCooldown = 150;
            case VOLLEY -> this.volleyCooldown = 100;
            case BREATH -> this.breathCooldown = 300;
            case SUMMON -> this.summonCooldown = 400;
            default -> { }
        }
        this.victim = null;
    }

    private void maul(ServerLevel level, LivingEntity target, double push) {
        DamageSource source = this.damageSources().mobAttack(this);
        float damage = (float) this.getAttributeValue(Attributes.ATTACK_DAMAGE);
        target.hurtServer(level, source, damage);
        target.knockback(push, this.getX() - target.getX(), this.getZ() - target.getZ(), source, damage);
        target.syncVelocity = true;
    }

    private static boolean edible(LivingEntity target) {
        return !(target instanceof PurpleWorm) && huntable(target);
    }

    /** O corpo inteiro cai em cima: cada um que ele toca leva a mordida uma vez. */
    private void snap(ServerLevel level) {
        for (WormPart part : this.parts()) {
            for (LivingEntity target : level.getEntitiesOfClass(LivingEntity.class, part.getBoundingBox().inflate(0.2), PurpleWorm::edible)) {
                if (this.bitten.add(target.getUUID())) this.maul(level, target, 1.0);
            }
        }
    }

    private Vec3 muzzle(LivingEntity target) {
        Vec3 way = target.position().subtract(this.position()).multiply(1.0, 0.0, 1.0);
        way = way.lengthSqr() < 1.0E-4 ? Vec3.directionFromRotation(0.0F, this.getYRot()) : way.normalize();
        return this.position().add(way.x * 3.37, 8.667, way.z * 3.37);
    }

    /** Uma cuspida reta no alvo, mirada um pouco acima para compensar a queda. */
    private void spit(ServerLevel level, Vec3 from, LivingEntity target, float size) {
        double flat = Math.sqrt(Mth.square(target.getX() - from.x) + Mth.square(target.getZ() - from.z));
        Vec3 way = new Vec3(target.getX(), target.getY(0.5) + flat * 0.12, target.getZ()).subtract(from).normalize();
        AcidSplit acid = new AcidSplit(level, this, size);
        acid.setPos(from.x, from.y, from.z);
        acid.shoot(way.x, way.y, way.z, 1.8F, 2.0F);
        level.addFreshEntity(acid);
    }

    /** Três cuspidas em arco: a primeira salva cai além do alvo, a segunda nele e a última aquém. */
    private void salvo(ServerLevel level, int index, Vec3 aim) {
        Vec3 from = this.bone("Head"), way = aim.subtract(this.position()).multiply(1.0, 0.0, 1.0);
        way = way.lengthSqr() > 1.0E-8 ? way.normalize() : new Vec3(0.0, 0.0, 1.0);
        Vec3 motion = lob(from, aim.add(way.scale(6.0 * (1 - index))), 40);
        for (int side = -1; side <= 1; side++) {
            AcidSplit acid = new AcidSplit(level, this, 1.0F);
            acid.setPos(from.x, from.y, from.z);
            acid.launch(motion.yRot(side * 9.0F * Mth.DEG_TO_RAD));
            level.addFreshEntity(acid);
        }
    }

    /** A velocidade com que uma cuspida solta de {@code from} cai em {@code to} depois de tantos ticks. */
    static Vec3 lob(Vec3 from, Vec3 to, int ticks) {
        double drag = 0.99, gravity = 0.03, sum = (1.0 - Math.pow(drag, ticks)) / (1.0 - drag);
        Vec3 way = to.subtract(from);
        return new Vec3(way.x / sum, (way.y + gravity * (ticks - sum) / (1.0 - drag)) / sum, way.z / sum);
    }

    /** Para onde a boca aponta: da cabeça ao queixo. */
    private Vec3 gape() {
        return this.bone("Lower Jaw").subtract(this.bone("Head")).normalize();
    }

    private void breathe(ServerLevel level) {
        Vec3 mouth = this.bone("Head"), way = this.gape();
        for (LivingEntity target : level.getEntitiesOfClass(LivingEntity.class, this.getBoundingBox().inflate(14.0), PurpleWorm::edible)) {
            Vec3 to = new Vec3(target.getX(), target.getY(0.5), target.getZ()).subtract(mouth);
            if (to.lengthSqr() > 196.0 || way.dot(to.normalize()) < Math.cos(Math.toRadians(35.0))) continue;
            target.hurtServer(level, this.damageSources().mobAttack(this), 5.0F);
            if (!target.isDeadOrDying()) target.addEffect(new MobEffectInstance(FangEffects.ACID, 100, 0, false, false, true), this);
        }
    }

    private void cloud(ServerLevel level) {
        Vec3 mouth = this.bone("Head"), way = this.gape();
        BlockHitResult hit = level.clip(new ClipContext(mouth, mouth.add(way.scale(20.0)), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this));
        level.addFreshEntity(AcidCloud.fog(level, hit.getType() == HitResult.Type.BLOCK ? hit.getLocation() : mouth.add(way.scale(2.0)), 12.0F, 6.0F));
    }

    /** Um braço brota do chão ao lado do alvo. */
    private void arm(ServerLevel level, LivingEntity target) {
        for (int i = 1; i <= 9; i++) {
            double angle = this.random.nextDouble() * Math.PI * 2.0, reach = i == 9 ? 0.0 : i / 8.0;
            double x = target.getX() + Math.cos(angle) * reach, z = target.getZ() + Math.sin(angle) * reach;
            BlockHitResult ground = level.clip(new ClipContext(new Vec3(x, target.getY() + 2.0, z), new Vec3(x, level.getMinY(), z), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this));
            if (ground.getType() != HitResult.Type.BLOCK) continue;
            BlockPos above = BlockPos.containing(x, ground.getLocation().y + 0.5, z);
            if (i < 9 && !level.getBlockState(above).getCollisionShape(level, above).isEmpty()) continue;
            level.addFreshEntity(new WormArm(level, this, new Vec3(x, ground.getLocation().y, z), target));
            return;
        }
    }

    // ---------------------------------------------------------------- só no cliente

    /** A névoa no pé e, soprando, o jato de ácido. */
    private void fume() {
        if (this.tickCount % 3 == 0) {
            for (int i = 0; i < 2; i++) {
                double angle = this.random.nextDouble() * Math.PI * 2.0, reach = 2.6 * Math.sqrt(this.random.nextDouble());
                this.level().addParticle(FangParticles.ACID_CLOUD, this.getX() + Math.cos(angle) * reach, this.getY() + this.random.nextDouble() * 0.25, this.getZ() + Math.sin(angle) * reach,
                        0.0, 0.005 + this.random.nextDouble() * 0.01, 0.0);
            }
        }
        float seconds = this.actionSeconds(1.0F);
        if (this.action() != Action.BREATH || seconds < 2.5F || seconds > 5.0F) return;
        Vec3 way = this.gape(), mouth = this.bone("Head").add(way);
        for (int i = 0; i < 14; i++) {
            boolean drop = i >= 10;
            double wide = drop ? 0.35 : 0.5;
            Vec3 stray = new Vec3(this.random.nextDouble() * 2.0 - 1.0, this.random.nextDouble() * 2.0 - 1.0, this.random.nextDouble() * 2.0 - 1.0).scale(wide);
            Vec3 speed = way.scale(drop ? 3.0 : 2.5).add(stray).normalize().scale(drop ? 0.55 + this.random.nextDouble() * 0.35 : 0.3 + this.random.nextDouble() * 0.25);
            Vec3 at = mouth.add(stray.scale(drop ? 0.3 : 0.4));
            this.level().addParticle(drop ? FangParticles.ACID_BUBBLE : FangParticles.ACID_CLOUD, at.x, at.y, at.z, speed.x, speed.y, speed.z);
        }
    }

    // ---------------------------------------------------------------- dano e corpo preso

    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float damage) {
        if (this.isHidden() && !source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) return false;
        return super.hurtServer(level, source, source.is(DamageTypeTags.IS_PROJECTILE) ? damage * 0.5F : damage);
    }

    @Override
    public boolean addEffect(MobEffectInstance effect, @Nullable Entity source) {
        return !effect.is(FangEffects.ACID) && super.addEffect(effect, source);
    }

    @Override
    public boolean canBeSeenAsEnemy() {
        return !this.isHidden() && super.canBeSeenAsEnemy();
    }

    @Override
    public void knockback(double power, double x, double z, DamageSource source, float damage, boolean comesFromEffect) {}

    @Override
    public void push(double x, double y, double z) {}

    @Override
    public boolean isPushable() {
        return false;
    }

    @Override
    public boolean isPushedByFluid() {
        return false;
    }

    @Override
    public boolean ignoreExplosion(Explosion explosion) {
        return true;
    }

    @Override
    public void startSeenByPlayer(ServerPlayer player) {
        super.startSeenByPlayer(player);
        this.bar.addPlayer(player);
    }

    @Override
    public void stopSeenByPlayer(ServerPlayer player) {
        super.stopSeenByPlayer(player);
        this.bar.removePlayer(player);
    }

    @Override
    public void setCustomName(@Nullable Component name) {
        super.setCustomName(name);
        this.bar.setName(this.getDisplayName());
    }

    @Override
    protected @Nullable SoundEvent getAmbientSound() {
        return this.isHidden() ? null : super.getAmbientSound();
    }

    @Override
    protected float getSoundVolume() {
        return 1.4F;
    }

    @Override
    protected void addAdditionalSaveData(ValueOutput output) {
        super.addAdditionalSaveData(output);
        output.putInt("HideState", this.state());
        output.putInt("Phase", this.phase);
        output.storeNullable("Root", Vec3.CODEC, this.root);
    }

    @Override
    protected void readAdditionalSaveData(ValueInput input) {
        super.readAdditionalSaveData(input);
        this.entityData.set(STATE, input.getIntOr("HideState", HIDDEN));
        this.phase = input.getIntOr("Phase", 1);
        this.root = input.read("Root", Vec3.CODEC).orElse(null);
        if (this.hasCustomName()) this.bar.setName(this.getDisplayName());
    }

    @Override
    public void look(FangLook look, float partialTick) {
        super.look(look, partialTick);
        look.headLook = false;
        look.hidden = this.isHidden();
        look.pose = "idle";
        if (this.isAlive()) look.turns.putAll(this.neck(partialTick));
    }
}
