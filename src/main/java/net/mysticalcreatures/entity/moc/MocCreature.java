package net.mysticalcreatures.entity.moc;

import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.RandomStrollGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.monster.skeleton.Skeleton;
import net.minecraft.world.entity.monster.zombie.Zombie;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.mysticalcreatures.Kind;
import net.mysticalcreatures.MysticalCreatures;
import net.mysticalcreatures.entity.Creature;
import org.jspecify.annotations.Nullable;

/**
 * A base das criaturas do Mo'Creatures 12. O original anima cada gesto (o golpe do ogro, o bater de asas, a ferroada) com um
 * contador que o servidor manda começar e que cada lado conta por conta própria; aqui é o mesmo, pelos eventos de entidade do
 * jogo. O modelo lê os contadores pelo {@link MocLook}.
 */
public abstract class MocCreature extends Creature {
    /** Os gestos e por quantos ticks o contador de cada um corre. */
    protected enum Gesture {
        ATTACK(10), LEFT(10), RIGHT(10), SMASH(10), ARM(24), MOUTH(30), WING(20), TAIL(8), POISON(50), TRANSFORM(100), DIVE(5), THROW(90);

        final int ticks;

        Gesture(int ticks) {
            this.ticks = ticks;
        }
    }

    /** O primeiro evento de entidade dos gestos; os do jogo param bem antes. */
    private static final int EVENT_BASE = 100;
    private static final Gesture[] GESTURES = Gesture.values();
    private final int[] gestures = new int[GESTURES.length];

    protected MocCreature(EntityType<? extends Creature> type, Level level) {
        super(type, level);
    }

    /** A classe de cada espécie. */
    public static EntityType.EntityFactory<Creature> factory(Kind.Moc species) {
        return switch (species) {
            case GREEN_OGRE, CAVE_OGRE, FIRE_OGRE -> Ogre::new;
            case WRAITH, FLAME_WRAITH -> Wraith::new;
            case HELL_RAT -> HellRat::new;
            case MINI_GOLEM -> MiniGolem::new;
            case SILVER_SKELETON -> SilverSkeleton::new;
            case ENT -> Ent::new;
            case WEREWOLF -> Werewolf::new;
            case BIG_GOLEM -> BigGolem::new;
            case WYVERN -> Wyvern::new;
            case MANTICORE -> Manticore::new;
            case SCORPION -> Scorpion::new;
            case NONE -> throw new IllegalArgumentException("sem espécie");
        };
    }

    /** As metas comuns dos monstros do original: boia, golpeia, passeia de vez em quando e olha o jogador. */
    @Override
    protected void registerGoals() {
        this.goalSelector.addGoal(0, new FloatGoal(this));
        this.goalSelector.addGoal(2, new MeleeAttackGoal(this, 1.0, true));
        this.goalSelector.addGoal(4, new RandomStrollGoal(this, 1.0, 80));
        this.goalSelector.addGoal(8, new LookAtPlayerGoal(this, Player.class, 8.0F));
        this.targetSelector.addGoal(1, new NearestAttackableTargetGoal<>(this, Player.class, true, (target, level) -> this.huntsPlayers()));
    }

    /** O original só deixa alguns atacarem o jogador no escuro. */
    protected boolean huntsPlayers() {
        return true;
    }

    // ---------------------------------------------------------------- gestos

    /** Começa um gesto; no servidor, avisa quem está vendo. */
    protected final void gesture(Gesture gesture) {
        this.gestures[gesture.ordinal()] = 1;
        if (this.level() instanceof ServerLevel level) level.broadcastEntityEvent(this, (byte) (EVENT_BASE + gesture.ordinal()));
    }

    /** Em que tick o gesto está; 0 = parado. */
    protected final int ticks(Gesture gesture) {
        return this.gestures[gesture.ordinal()];
    }

    protected final void stop(Gesture gesture) {
        this.gestures[gesture.ordinal()] = 0;
    }

    /** Chamado a cada tick de um gesto em curso, dos dois lados; no último, com o contador já parado. */
    protected void onGesture(Gesture gesture, int tick) {}

    @Override
    public void handleEntityEvent(byte event) {
        int gesture = event - EVENT_BASE;
        if (gesture >= 0 && gesture < GESTURES.length) this.gestures[gesture] = 1;
        else super.handleEntityEvent(event);
    }

    @Override
    public void aiStep() {
        for (Gesture gesture : GESTURES) {
            int tick = this.gestures[gesture.ordinal()];
            if (tick == 0) continue;
            this.gestures[gesture.ordinal()] = tick >= gesture.ticks ? 0 : tick + 1;
            this.onGesture(gesture, tick);
        }
        if (this.level() instanceof ServerLevel level && !this.isNoAi() && this.burnsByDay() && level.isBrightOutside()) {
            float brightness = this.getLightLevelDependentMagicValue();
            if (brightness > 0.5F && level.canSeeSky(this.blockPosition()) && this.random.nextFloat() * 30.0F < (brightness - 0.4F) * 2.0F) this.scorch(level);
        }
        super.aiStep();
    }

    /** Pega fogo de dia, ao céu aberto. */
    protected boolean burnsByDay() {
        return false;
    }

    /** O que o sol faz com quem não o suporta. */
    protected void scorch(ServerLevel level) {
        this.igniteForSeconds(8.0F);
    }

    // ---------------------------------------------------------------- ajudas do MoCTools

    /** No ar mesmo: nem o bloco sob os pés nem o de baixo dele. */
    public boolean isOnAir() {
        return this.level().isEmptyBlock(BlockPos.containing(this.getX(), this.getY() - 0.2, this.getZ()))
                && this.level().isEmptyBlock(BlockPos.containing(this.getX(), this.getY() - 1.2, this.getZ()));
    }

    /** Quantos blocos de ar há dos pés até o chão, até 64. */
    public int distanceToFloor() {
        BlockPos.MutableBlockPos pos = this.blockPosition().mutable();
        for (int i = 0; i < 64; i++) {
            if (!this.level().getBlockState(pos).isAir()) return i;
            pos.move(0, -1, 0);
        }
        return 0;
    }

    /** O empurrão do original: corta a velocidade do alvo pela metade, joga para longe e para cima. */
    public static void bigSmack(Entity from, Entity to, float force) {
        double x = from.getX() - to.getX(), z = from.getZ() - to.getZ();
        double distance = Math.max(Math.sqrt(x * x + z * z), 0.01);
        Vec3 half = to.getDeltaMovement().scale(0.5);
        to.setDeltaMovement(half.x - x / distance * force, Math.min(half.y + force, force), half.z - z / distance * force);
        to.needsSync = true;
        to.syncVelocity = true;
    }

    /** O esqueleto ou o zumbi mais perto (4 blocos) monta na criatura. */
    protected final void seatMonster() {
        List<Mob> riders = this.level().getEntitiesOfClass(Mob.class, this.getBoundingBox().inflate(4.0, 2.0, 4.0),
                mob -> (mob instanceof Skeleton || mob instanceof Zombie || mob instanceof SilverSkeleton) && !mob.isPassenger() && !mob.isVehicle() && mob.isAlive());
        if (!riders.isEmpty()) riders.getFirst().startRiding(this);
    }

    protected final void playMoc(String event) {
        SoundEvent sound = MysticalCreatures.sound("moc." + event);
        if (sound != null) this.playSound(sound, 1.0F, 1.0F + (this.random.nextFloat() - this.random.nextFloat()) * 0.2F);
    }

    protected static @Nullable SoundEvent mocSound(String event) {
        return MysticalCreatures.sound("moc." + event);
    }

    protected final void drop(ServerLevel level, ItemStack stack) {
        if (!stack.isEmpty()) this.spawnAtLocation(level, stack);
    }

    /** O golpe acertou: os efeitos de cada um. */
    protected void onHit(ServerLevel level, LivingEntity target) {}

    @Override
    public boolean doHurtTarget(ServerLevel level, Entity target) {
        boolean hit = super.doHurtTarget(level, target);
        if (hit && target instanceof LivingEntity living) this.onHit(level, living);
        return hit;
    }

    // ---------------------------------------------------------------- desenho

    /** Preenche o que o desenho precisa saber; cada criatura completa. */
    public void look(MocLook look, float partialTick) {
        look.reset();
        look.texture = kind().variants.get(Math.floorMod(this.getVariant(), kind().variants.size()));
        look.type = this.getVariant() + 1;
        look.onAir = this.isOnAir();
        look.sitting = this.isInSittingPose();
        look.sprinting = this.isSprinting();
        look.ridden = this.isVehicle();
        look.riding = this.isPassenger();
        look.attack = this.ticks(Gesture.ATTACK);
        look.left = this.ticks(Gesture.LEFT);
        look.right = this.ticks(Gesture.RIGHT);
        look.arm = this.ticks(Gesture.ARM);
        look.mouth = this.ticks(Gesture.MOUTH);
        look.wing = this.ticks(Gesture.WING);
        look.tail = this.ticks(Gesture.TAIL);
        look.poison = this.ticks(Gesture.POISON);
    }
}
