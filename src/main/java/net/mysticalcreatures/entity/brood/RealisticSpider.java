package net.mysticalcreatures.entity.brood;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.tags.EntityTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.ai.util.DefaultRandomPos;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.monster.spider.Spider;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.gamerules.GameRules;
import net.minecraft.world.phys.Vec3;
import net.mysticalcreatures.entity.Creature;
import net.mysticalcreatures.entity.mowz.MowzAnim;
import net.mysticalcreatures.entity.prim.PrimSpider;

/**
 * A aranha realista é a rainha das outras: o que a fere, ou o que ela fere, todas as aranhas em volta atacam. O veneno dela é a necrose, que
 * mata; de longe ela prende os pés da presa na teia, e os bichos do campo fogem dela. O fogo a queima em dobro.
 */
public final class RealisticSpider extends WebSpider {
    private static final double COURT = 12.0, DREAD = 12.0;
    private static final int SPIN = 200;
    private int spin = 60;

    public RealisticSpider(EntityType<? extends Creature> type, Level level) {
        super(type, level);
    }

    private static boolean isSpider(LivingEntity other) {
        return other instanceof Spider || other instanceof WebSpider || other instanceof PrimSpider;
    }

    @Override
    protected MowzAnim jab() {
        return MowzAnim.ARACHNE_BITE;
    }

    /** Nem as outras com ela, nem ela com as outras. */
    @Override
    public boolean canAttack(LivingEntity target) {
        return !isSpider(target) && super.canAttack(target);
    }

    /** O veneno de quem já está envenenado dói mais. */
    @Override
    protected void bite(ServerLevel level, LivingEntity victim) {
        if (victim.hasEffect(BroodEffects.NECROSIS) || victim.hasEffect(MobEffects.POISON)) {
            victim.damageCooldownTime = 0;
            victim.hurtServer(level, this.damageSources().indirectMagic(this, this), 2.0F);
        }
        victim.addEffect(new MobEffectInstance(BroodEffects.NECROSIS, 140), this);
        this.rally(level, victim);
    }

    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float damage) {
        boolean hurt = super.hurtServer(level, source, source.is(DamageTypeTags.IS_FIRE) ? damage * 2.0F : damage);
        if (hurt && source.getEntity() instanceof LivingEntity foe) this.rally(level, foe);
        return hurt;
    }

    /** As aranhas em volta largam o que faziam e vão no mesmo alvo. */
    private void rally(ServerLevel level, LivingEntity foe) {
        if (isSpider(foe) || !huntable(foe)) return;
        for (Mob spider : level.getEntitiesOfClass(Mob.class, this.getBoundingBox().inflate(COURT), other -> other != this && isSpider(other) && other.isAlive() && other.getTarget() == null)) spider.setTarget(foe);
    }

    @Override
    protected void tickMind(ServerLevel level) {
        super.tickMind(level);
        if (this.tickCount % 20 == 0) this.scare(level);
        if (this.spin > 0) this.spin--;
        LivingEntity prey = this.getTarget();
        if (prey == null || this.spin > 0 || !this.idle()) return;
        double far = this.distanceTo(prey);
        if (far < 4.0 || far > 14.0 || !this.hasLineOfSight(prey)) return;
        this.spin = SPIN;
        this.lookAt(prey, 60.0F, 30.0F);
        this.animate(MowzAnim.ARACHNE_SPELL_SHOT);
        this.playSound(SoundEvents.SPIDER_AMBIENT, 1.0F, 1.6F);
        this.snare(level, prey);
    }

    /** Uma teia nos pés da presa; onde os bichos não mexem no mundo, ela só a enrola. */
    private void snare(ServerLevel level, LivingEntity prey) {
        Vec3 from = this.getEyePosition(), way = prey.position().add(0.0, 0.3, 0.0).subtract(from);
        for (int i = 0; i <= 12; i++) {
            Vec3 at = from.add(way.scale(i / 12.0));
            level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.COBWEB.defaultBlockState()), at.x, at.y, at.z, 2, 0.1, 0.1, 0.1, 0.0);
        }
        BlockPos feet = prey.blockPosition();
        if (level.getGameRules().get(GameRules.MOB_GRIEFING) && level.isEmptyBlock(feet)) level.setBlockAndUpdate(feet, Blocks.COBWEB.defaultBlockState());
        else prey.addEffect(new MobEffectInstance(BroodEffects.WEBBED, 60), this);
    }

    /** Os bichos sem dono fogem dela. */
    private void scare(ServerLevel level) {
        for (Animal beast : level.getEntitiesOfClass(Animal.class, this.getBoundingBox().inflate(DREAD, 4.0, DREAD), other -> other.isAlive() && !other.isVehicle() && !other.is(EntityTypeTags.ARTHROPOD))) {
            if (beast instanceof OwnableEntity pet && pet.getOwnerReference() != null) continue;
            Vec3 away = DefaultRandomPos.getPosAway(beast, 16, 7, this.position());
            if (away != null) beast.getNavigation().moveTo(away.x, away.y, away.z, 1.4);
        }
    }

    @Override
    protected String pose() {
        if (this.onClimbable() && !this.onGround()) return this.getY() >= this.yo ? "climbing_up" : "climbing_down";
        if (this.isInWater()) return "swim";
        if (!this.moves()) return "idle";
        return this.isAggressive() ? "run" : "walk";
    }
}
