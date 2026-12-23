package net.mysticalcreatures.entity.fangs;

import net.minecraft.util.Mth;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.mysticalcreatures.entity.Creature;

/**
 * Os pequenos do Fangs n' Claws (goblins e imp): em combate não seguem caminho, deslizam direto para onde querem ir, em
 * volta do jogador, e recuam depois de cada golpe.
 */
abstract class Skirmisher extends FangCreature {
    /** Acima disso (blocos por tick) a animação é a de correr. */
    static final double RUN = 0.18;
    private float orbitAngle;
    private int orbitDirection, orbitTurn;

    Skirmisher(EntityType<? extends Creature> type, Level level) {
        super(type, level);
        this.orbitAngle = this.random.nextFloat() * Mth.TWO_PI;
        this.orbitDirection = this.random.nextBoolean() ? 1 : -1;
        this.orbitTurn = 80 + this.random.nextInt(120);
    }

    @Override
    protected void registerGoals() {
        this.goalSelector.addGoal(0, new FloatGoal(this));
        this.goalSelector.addGoal(1, new LookAtPlayerGoal(this, Player.class, 8.0F));
        this.goalSelector.addGoal(2, new RandomLookAroundGoal(this));
        this.goalSelector.addGoal(3, new WaterAvoidingRandomStrollGoal(this, 0.6));
        this.targetSelector.addGoal(1, new HurtByTargetGoal(this));
        this.targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, true));
    }

    /** Desliza para o ponto: a velocidade vai se aproximando da pedida. */
    protected final void steer(Vec3 to, double speed, double lerp) {
        double dx = to.x - this.getX(), dz = to.z - this.getZ(), distance = Math.sqrt(dx * dx + dz * dz);
        if (distance <= 0.2) return;
        Vec3 now = this.getDeltaMovement();
        this.setDeltaMovement(now.x + (dx / distance * speed - now.x) * lerp, now.y, now.z + (dz / distance * speed - now.z) * lerp);
    }

    protected final void face(Vec3 to) {
        double dx = to.x - this.getX(), dz = to.z - this.getZ();
        if (dx * dx + dz * dz < 0.01) return;
        float yaw = (float) (Mth.atan2(-dx, dz) * Mth.RAD_TO_DEG);
        this.setYRot(yaw);
        this.yBodyRot = yaw;
    }

    /** Foge na direção oposta. */
    protected final void retreat(Vec3 from, double speed, double lerp) {
        Vec3 way = this.position().subtract(from);
        Vec3 to = this.position().add(way.length() > 0.01 ? way.normalize().scale(1.5) : new Vec3(1.0, 0.0, 0.0));
        this.face(to);
        this.steer(to, speed, lerp);
    }

    /** Roda em volta do alvo, trocando de lado de vez em quando. */
    protected final void orbit(Vec3 center, double radius, double turn, double speed) {
        if (--this.orbitTurn <= 0) {
            this.orbitDirection = -this.orbitDirection;
            this.orbitTurn = 80 + this.random.nextInt(120);
        }
        this.orbitAngle += (float) (turn * this.orbitDirection);
        this.face(center);
        this.steer(new Vec3(center.x + Math.cos(this.orbitAngle) * radius, center.y, center.z + Math.sin(this.orbitAngle) * radius), speed, 0.15);
    }

    /** Quanto andou no último tick, para escolher entre andar e correr. */
    protected final double pace() {
        double dx = this.getX() - this.xo, dz = this.getZ() - this.zo;
        return Math.sqrt(dx * dx + dz * dz);
    }

    @Override
    public void look(FangLook look, float partialTick) {
        super.look(look, partialTick);
        if (this.pace() > RUN) look.pose = "run";
    }
}
