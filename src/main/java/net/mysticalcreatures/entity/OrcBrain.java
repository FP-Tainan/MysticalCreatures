package net.mysticalcreatures.entity;

import java.util.EnumSet;
import net.minecraft.commands.arguments.EntityAnchorArgument;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.navigation.PathNavigation;
import net.minecraft.world.entity.ai.targeting.TargetingConditions;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.arrow.Arrow;
import net.minecraft.world.entity.projectile.throwableitemprojectile.ThrownSplashPotion;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.item.alchemy.Potions;
import net.minecraft.world.phys.Vec3;
import net.mysticalcreatures.Kind;
import org.jspecify.annotations.Nullable;

/**
 * A máquina de estados do The Orcs, numa meta só. O orc passeia em volta de onde nasceu; ao ver um jogador no raio,
 * ruge parado (só se não perseguiu ninguém nos últimos 10 s), persegue e ataca: golpe, flecha (o batedor) ou golpe e
 * poção de veneno (o xamã). Desiste quando o alvo passa de 1,5 vez o raio. Só caça jogadores e não revida mobs. Os
 * números (tempos, atrasos, velocidade e dispersão dos tiros, mira adiantada) são os do original.
 */
final class OrcBrain extends Goal {
    private enum State { WANDER, ROAR, CHASE, ATTACK, SHOOT, HEAVY_SHOOT, THROW }

    /** Duração dos estados de ataque e o tick em que o golpe, a flecha ou a poção saem. */
    private static final int ATTACK_TICKS = 20, ATTACK_DELAY = 15;
    private static final int SHOOT_TICKS = 80, SHOOT_DELAY = 18;
    private static final int HEAVY_TICKS = 60, HEAVY_DELAY = 50;
    private static final int THROW_TICKS = 60, THROW_DELAY = 40;
    /** Sem perseguir por tanto tempo, o orc volta a rugir antes da próxima perseguição. */
    private static final int AGGRO_MEMORY = 200;
    /** Dano da flecha pesada (o da leve fica o padrão: o modificador do original nunca era aplicado). */
    private static final double HEAVY_DAMAGE = 6.6666665F;

    private final Creature orc;
    private final Kind.Orc data;
    private State state = State.WANDER;
    private int time, aggroTimer, wait;
    private boolean hit;

    OrcBrain(Creature orc) {
        this.orc = orc;
        this.data = orc.kind().orc;
        this.setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
    }

    @Override
    public boolean canUse() {
        return true;
    }

    @Override
    public boolean requiresUpdateEveryTick() {
        return true;
    }

    @Override
    public void stop() {
        this.orc.getNavigation().stop();
        this.enter(State.WANDER, null);
    }

    @Override
    public void tick() {
        this.time++;
        LivingEntity target = this.orc.getTarget();
        switch (this.state) {
            case WANDER -> this.wander();
            case ROAR -> {
                if (this.time >= this.data.roarTicks()) this.enter(State.CHASE, target);
            }
            case CHASE -> this.chase(target);
            case ATTACK -> this.attack(target);
            case SHOOT -> this.shoot(target, false);
            case HEAVY_SHOOT -> this.shoot(target, true);
            case THROW -> this.throwPotion(target);
        }
    }

    private void enter(State next, @Nullable LivingEntity target) {
        PathNavigation navigation = this.orc.getNavigation();
        if (this.state == State.WANDER || this.state == State.CHASE) navigation.stop();
        this.state = next;
        this.time = 0;
        switch (next) {
            case WANDER -> {
                this.wait = 0;
                this.orc.setAction(Creature.Action.NONE);
            }
            case ROAR -> this.orc.setAction(Creature.Action.ROAR);
            case CHASE -> {
                this.orc.setAction(Creature.Action.NONE);
                this.aggroTimer = AGGRO_MEMORY;
                if (target != null && this.within(target, 1.0F)) {
                    navigation.moveTo(target, 1.0);
                } else {
                    // fora do raio ao começar: volta a passear (e procura de novo)
                    this.enter(State.WANDER, null);
                }
            }
            case ATTACK -> {
                this.hit = false;
                this.orc.setAction(Creature.Action.ATTACK);
            }
            case SHOOT -> this.orc.setAction(Creature.Action.SHOOT);
            case HEAVY_SHOOT -> this.orc.setAction(Creature.Action.HEAVY_SHOOT);
            case THROW -> this.orc.setAction(Creature.Action.THROW);
        }
    }

    /** O alvo está vivo, a até {@code scale} vezes o raio, e não é jogador no criativo ou espectador. */
    private boolean within(LivingEntity target, float scale) {
        if (!target.isAlive() || target instanceof Player player && (player.isCreative() || player.isSpectator())) return false;
        return this.orc.distanceTo(target) <= this.data.aggroRadius() * scale;
    }

    private void wander() {
        if (this.aggroTimer > 0) this.aggroTimer--;
        Player found = this.findPlayer();
        if (found != null) {
            this.orc.setTarget(found);
            this.enter(this.aggroTimer <= 0 ? State.ROAR : State.CHASE, found);
            return;
        }
        PathNavigation navigation = this.orc.getNavigation();
        if (navigation.isDone() || navigation.isStuck()) {
            if (this.wait > 0) {
                this.wait--;
                return;
            }
            Vec3 home = this.orc.home();
            float distance = this.data.wanderDistance();
            double x = home.x + (this.orc.getRandom().nextFloat() * 2.0F - 1.0F) * distance;
            double z = home.z + (this.orc.getRandom().nextFloat() * 2.0F - 1.0F) * distance;
            navigation.moveTo(x, home.y, z, 0.5);
            this.wait = 20 + this.orc.getRandom().nextInt(Math.max(1, this.data.wanderWait()));
        }
    }

    /** O jogador que o orc já tem como alvo, se ainda estiver no raio; senão o mais perto que ele vê no raio. */
    private @Nullable Player findPlayer() {
        if (this.orc.getTarget() instanceof Player player && this.within(player, 1.0F)) return player;
        if (!(this.orc.level() instanceof ServerLevel level)) return null;
        Player nearest = level.getNearestPlayer(TargetingConditions.forCombat().range(this.data.aggroRadius()), this.orc);
        return nearest != null && this.within(nearest, 1.0F) ? nearest : null;
    }

    private void chase(@Nullable LivingEntity target) {
        if (target == null || !this.within(target, 1.5F)) {
            this.orc.setTarget(null);
            this.enter(State.WANDER, null);
            return;
        }
        PathNavigation navigation = this.orc.getNavigation();
        if (navigation.isDone() || navigation.isStuck()) {
            navigation.stop();
            navigation.moveTo(target, 1.0);
        }
        float distance = this.orc.distanceTo(target);
        boolean close = distance <= this.data.meleeRange();
        boolean chance = this.orc.getRandom().nextInt(60) == 0 && this.time > 20;
        switch (this.data.ranged()) {
            case NONE -> {
                if (close) this.enter(State.ATTACK, target);
            }
            // o batedor usa o alcance do golpe como o do tiro leve; longe, às vezes dá o tiro pesado
            case BOW -> {
                if (close) this.enter(State.SHOOT, target);
                else if (chance) this.enter(State.HEAVY_SHOOT, target);
            }
            case POTION -> {
                if (close) this.enter(State.ATTACK, target);
                else if (chance) this.enter(State.THROW, target);
            }
        }
    }

    private void attack(@Nullable LivingEntity target) {
        if (!this.hit && this.time > ATTACK_DELAY && target != null && this.within(target, 1.0F)
                && this.orc.distanceTo(target) <= this.data.meleeRange() + this.data.extraRange()
                && this.orc.level() instanceof ServerLevel level) {
            // dano direto, sem o atributo de ataque, como no original
            target.hurtServer(level, this.orc.damageSources().mobAttack(this.orc), (float) this.orc.kind().damage);
            this.orc.setLastHurtMob(target);
            this.hit = true;
        }
        if (this.time >= ATTACK_TICKS) this.enter(State.CHASE, target);
    }

    private void shoot(@Nullable LivingEntity target, boolean heavy) {
        if (target != null) this.orc.lookAt(EntityAnchorArgument.Anchor.EYES, target.getEyePosition());
        if (target != null && this.time == (heavy ? HEAVY_DELAY : SHOOT_DELAY) && this.orc.level() instanceof ServerLevel level) {
            Aim aim = Aim.at(this.orc, target);
            Arrow arrow = new Arrow(level, this.orc, new ItemStack(Items.ARROW), null);
            arrow.setPos(this.orc.getEyePosition());
            if (heavy) {
                arrow.shoot(aim.dx, aim.dy, aim.dz, 2.25F, 0.0F);
                arrow.setBaseDamage(HEAVY_DAMAGE);
            } else {
                arrow.shoot(aim.dx, aim.dy + aim.flat * 0.05F, aim.dz, 1.5F, 2.0F);
            }
            level.addFreshEntity(arrow);
        }
        if (this.time >= (heavy ? HEAVY_TICKS : SHOOT_TICKS)) this.enter(State.CHASE, target);
    }

    private void throwPotion(@Nullable LivingEntity target) {
        if (target != null) this.orc.lookAt(EntityAnchorArgument.Anchor.EYES, target.getEyePosition());
        if (target != null && this.time == THROW_DELAY && this.orc.level() instanceof ServerLevel level) {
            Aim aim = Aim.at(this.orc, target);
            ThrownSplashPotion potion = new ThrownSplashPotion(level, this.orc, PotionContents.createItemStack(Items.SPLASH_POTION, Potions.POISON));
            potion.setPos(this.orc.getEyePosition());
            potion.shoot(aim.dx, aim.dy + aim.flat * 0.2, aim.dz, 0.75F, 8.0F);
            level.addFreshEntity(potion);
        }
        if (this.time >= THROW_TICKS) this.enter(State.CHASE, target);
    }

    /** Mira do original: adianta o alvo pela velocidade dele e mira 1,1 bloco abaixo dos olhos, a partir dos pés do orc. */
    private record Aim(double dx, double dy, double dz, double flat) {
        static Aim at(Creature orc, LivingEntity target) {
            Vec3 motion = target.getDeltaMovement();
            double dx = target.getX() + motion.x - orc.getX();
            double dy = target.getEyeY() - 1.1F - orc.getY();
            double dz = target.getZ() + motion.z - orc.getZ();
            return new Aim(dx, dy, dz, Math.sqrt(dx * dx + dz * dz));
        }
    }
}
