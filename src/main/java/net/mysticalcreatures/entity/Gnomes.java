package net.mysticalcreatures.entity;

import java.util.EnumSet;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.Difficulty;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.GoalSelector;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.target.TargetGoal;
import net.minecraft.world.entity.ai.util.LandRandomPos;
import net.minecraft.world.entity.monster.Enemy;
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
 * Os gnomos do Gnyfty Gnomes. Seguem o dono e se teleportam a 15 blocos; o guerreiro e o arqueiro atacam só o monstro
 * que o dono feriu por último, e o curandeiro joga poção de cura em quem está ferido. Todos curam os bichos domados em
 * volta. Afundam na água. O dono vem da estátua (fatia 11 do porte).
 */
final class Gnomes {
    private Gnomes() {}

    static void goals(Creature mob, GoalSelector goals, GoalSelector targets) {
        Kind.Pet pet = mob.kind().pet;
        if (pet == Kind.Pet.WARRIOR_GNOME) goals.addGoal(2, new MeleeAttackGoal(mob, 1.0, true));
        if (pet == Kind.Pet.ARCHER_GNOME) goals.addGoal(2, new Bow(mob));
        if (pet != Kind.Pet.HEALING_GNOME) targets.addGoal(1, new OwnerLastHurtEnemy(mob));
        goals.addGoal(3, new PetGoals.Follow(mob, 1.0, 3.0F, 3.0F));
        goals.addGoal(4, new Stroll(mob));
        // o curandeiro olha quem está perto; os outros só olham o dono e o alvo, como no original
        if (pet == Kind.Pet.HEALING_GNOME) {
            goals.addGoal(5, new LookAtPlayerGoal(mob, Player.class, 16.0F, 1.0F));
            goals.addGoal(6, new RandomLookAroundGoal(mob));
        }
    }

    static void tick(Creature mob, ServerLevel level) {
        if (mob.tickCount % 200 == 0) healPets(mob, level);
        if (mob.kind().pet == Kind.Pet.HEALING_GNOME && mob.tickCount % 80 == 0) throwPotion(mob, level);
    }

    /** A faísca de encantamento que sai deles o tempo todo. */
    static void clientTick(Creature mob) {
        var random = mob.getRandom();
        mob.level().addParticle(ParticleTypes.ENCHANT, mob.getRandomX(0.5), mob.getRandomY() - 0.25, mob.getRandomZ(0.5),
                (random.nextDouble() - 0.5) * 2.0, -random.nextDouble(), (random.nextDouble() - 0.5) * 2.0);
    }

    private static boolean tamePet(LivingEntity entity) {
        return entity instanceof TamableAnimal animal && animal.isTame() || entity instanceof Creature creature && creature.isTame();
    }

    /** Cada 10 s, 1 de vida a todo bicho domado ferido a até 5 blocos, de qualquer dono, inclusive ele mesmo. */
    private static void healPets(Creature mob, ServerLevel level) {
        for (LivingEntity pet : level.getEntitiesOfClass(LivingEntity.class, mob.getBoundingBox().inflate(5.0),
                e -> e.isAlive() && tamePet(e) && e.getHealth() < e.getMaxHealth())) {
            pet.heal(1.0F);
            level.sendParticles(ParticleTypes.HEART, pet.getX(), pet.getY(0.5), pet.getZ(), 2, pet.getBbWidth() / 2.0, pet.getBbHeight() / 2.0,
                    pet.getBbWidth() / 2.0, 0.0);
        }
    }

    /** Poção de cura arremessável no jogador ou aldeão mais ferido a até 12 blocos (se falta mais de meio coração). */
    private static void throwPotion(Creature mob, ServerLevel level) {
        LivingEntity target = null;
        float missing = 0.5F;
        for (LivingEntity candidate : level.getEntitiesOfClass(LivingEntity.class, mob.getBoundingBox().inflate(12.0),
                e -> (e instanceof Player || e.getType() == net.minecraft.world.entity.EntityTypes.VILLAGER) && e.isAlive() && e.getHealth() < e.getMaxHealth())) {
            float lack = candidate.getMaxHealth() - candidate.getHealth();
            if (lack > missing) {
                missing = lack;
                target = candidate;
            }
        }
        if (target == null) return;
        ThrownSplashPotion potion = new ThrownSplashPotion(level, mob, PotionContents.createItemStack(Items.SPLASH_POTION, Potions.HEALING));
        potion.setPos(mob.getX(), mob.getEyeY() - 0.1, mob.getZ());
        double dx = target.getX() - mob.getX();
        double dz = target.getZ() - mob.getZ();
        double dy = target.getEyeY() - mob.getEyeY() + Math.sqrt(dx * dx + dz * dz) * 0.2;
        potion.shoot(dx, dy, dz, 0.75F, 8.0F);
        level.addFreshEntity(potion);
        level.playSound(null, mob.getX(), mob.getY(), mob.getZ(), SoundEvents.WITCH_THROW, mob.getSoundSource(), 1.0F, 0.8F + mob.getRandom().nextFloat() * 0.4F);
    }

    /** Flecha do arqueiro: sai 0,7 à frente, na altura dos olhos, com velocidade 1,6 e imprecisão 6. */
    static void shootArrow(Creature mob, LivingEntity target) {
        if (!(mob.level() instanceof ServerLevel level)) return;
        double hx = target.getX() - mob.getX(), hz = target.getZ() - mob.getZ();
        double h = Math.sqrt(hx * hx + hz * hz);
        Vec3 dir = h < 1.0E-4 ? new Vec3(mob.getLookAngle().x, 0.0, mob.getLookAngle().z).normalize() : new Vec3(hx / h, 0.0, hz / h);
        double x = mob.getX() + dir.x * 0.7, y = mob.getEyeY() - 0.1, z = mob.getZ() + dir.z * 0.7;
        Arrow arrow = new Arrow(level, mob, new ItemStack(Items.ARROW), null);
        arrow.setPos(x, y, z);
        double dx = target.getX() - x, dz = target.getZ() - z;
        double dy = target.getY(0.3333) - y + Math.sqrt(dx * dx + dz * dz) * 0.2;
        arrow.shoot(dx, dy, dz, 1.6F, 6.0F);
        level.addFreshEntity(arrow);
        level.playSound(null, mob.getX(), mob.getY(), mob.getZ(), SoundEvents.SKELETON_SHOOT, mob.getSoundSource(), 1.0F,
                1.0F / (mob.getRandom().nextFloat() * 0.4F + 0.8F));
    }

    /** O alvo é o monstro que o dono feriu por último, enquanto ele estiver vivo (sem prazo, ao contrário do lobo). */
    static final class OwnerLastHurtEnemy extends TargetGoal {
        private final Creature gnome;
        private @Nullable LivingEntity chosen;

        OwnerLastHurtEnemy(Creature gnome) {
            super(gnome, false);
            this.gnome = gnome;
            this.setFlags(EnumSet.of(Goal.Flag.TARGET));
        }

        @Override
        public boolean canUse() {
            LivingEntity owner = this.gnome.getOwner();
            if (owner == null || this.gnome.getTarget() != null) return false;
            LivingEntity hurt = owner.getLastHurtMob();
            if (hurt == null || !hurt.isAlive() || hurt == this.gnome || hurt == owner || !(hurt instanceof Enemy)) return false;
            this.chosen = hurt;
            return true;
        }

        @Override
        public void start() {
            this.mob.setTarget(this.chosen);
            super.start();
        }
    }

    /**
     * O arco do arqueiro: o mesmo recuo e passo de lado do esqueleto, a 8 blocos; a flecha sai 20 ticks depois de puxar,
     * se ainda vê o alvo a até 15 blocos, e a recarga é de 40 ticks (20 no difícil).
     */
    static final class Bow extends Goal {
        private final Creature mob;
        private int seeTime, strafeTime = -1, drawTicks = -1, cooldown;
        private boolean strafeLeft, strafeBack;

        Bow(Creature mob) {
            this.mob = mob;
            this.setFlags(EnumSet.of(Goal.Flag.MOVE, Goal.Flag.LOOK));
        }

        @Override
        public boolean canUse() {
            LivingEntity target = this.mob.getTarget();
            return target != null && target.isAlive();
        }

        @Override
        public boolean requiresUpdateEveryTick() {
            return true;
        }

        @Override
        public void start() {
            this.mob.setAggressive(true);
        }

        @Override
        public void stop() {
            this.mob.setAggressive(false);
            this.seeTime = 0;
            this.strafeTime = -1;
            this.drawTicks = -1;
        }

        @Override
        public void tick() {
            LivingEntity target = this.mob.getTarget();
            if (target == null) return;
            double distance = this.mob.distanceToSqr(target);
            boolean sees = this.mob.getSensing().hasLineOfSight(target);
            if (sees != this.seeTime > 0) this.seeTime = 0;
            if (sees) this.seeTime++;
            else this.seeTime--;
            if (distance <= 64.0 && this.seeTime >= 20) {
                this.mob.getNavigation().stop();
                this.strafeTime++;
            } else {
                this.mob.getNavigation().moveTo(target, 1.0);
                this.strafeTime = -1;
            }
            if (this.strafeTime >= 20) {
                if (this.mob.getRandom().nextFloat() < 0.3F) this.strafeLeft = !this.strafeLeft;
                if (this.mob.getRandom().nextFloat() < 0.3F) this.strafeBack = !this.strafeBack;
                this.strafeTime = 0;
            }
            if (this.strafeTime > -1) {
                if (distance > 48.0) this.strafeBack = false;
                else if (distance < 16.0) this.strafeBack = true;
                this.mob.getMoveControl().strafe(this.strafeBack ? -0.5F : 0.5F, this.strafeLeft ? 0.5F : -0.5F);
                this.mob.lookAt(target, 30.0F, 30.0F);
            } else {
                this.mob.getLookControl().setLookAt(target, 30.0F, 30.0F);
            }
            if (this.drawTicks >= 0) {
                if (++this.drawTicks >= 20) {
                    this.drawTicks = -1;
                    if (sees && distance <= 225.0) {
                        shootArrow(this.mob, target);
                        this.cooldown = this.mob.level().getDifficulty() == Difficulty.HARD ? 20 : 40;
                    }
                }
            } else if (this.cooldown > 0) {
                this.cooldown--;
            } else if (sees && distance <= 225.0) {
                this.drawTicks = 0;
                this.mob.swingForAttack(InteractionHand.MAIN_HAND);
            }
        }
    }

    /** Anda quase o tempo todo: um ponto em terra a até 10 blocos, e uma pausa de 30 a 60 ticks entre um e outro. */
    static final class Stroll extends Goal {
        private final Creature mob;
        private int resumeAt;

        Stroll(Creature mob) {
            this.mob = mob;
            this.setFlags(EnumSet.of(Goal.Flag.MOVE));
        }

        @Override
        public boolean canUse() {
            if (this.mob.tickCount < this.resumeAt || this.mob.getTarget() != null) return false;
            Vec3 pos = LandRandomPos.getPos(this.mob, 10, 7);
            if (pos == null) return false;
            return this.mob.getNavigation().moveTo(pos.x, pos.y, pos.z, 1.0);
        }

        @Override
        public boolean canContinueToUse() {
            return !this.mob.getNavigation().isDone() && this.mob.getTarget() == null;
        }

        @Override
        public void stop() {
            this.resumeAt = this.mob.tickCount + 30 + this.mob.getRandom().nextInt(31);
        }
    }
}
