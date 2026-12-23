package net.mysticalcreatures.entity.moc;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.attribute.EnvironmentAttributes;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.mysticalcreatures.Kind;
import net.mysticalcreatures.entity.Creature;

/** A aparição e a de fogo: pairam entre 3 e 10 blocos do chão, meio transparentes; a de fogo incendeia quem toca e definha ao sol. */
public class Wraith extends MocFlyer {
    public Wraith(EntityType<? extends Creature> type, Level level) {
        super(type, level);
    }

    @Override
    protected void registerGoals() {
        this.goalSelector.addGoal(2, new MeleeAttackGoal(this, 1.0, true));
        this.goalSelector.addGoal(4, new Roam(this, 1.0, 20));
        this.goalSelector.addGoal(8, new LookAtPlayerGoal(this, Player.class, 8.0F));
        this.targetSelector.addGoal(1, new NearestAttackableTargetGoal<>(this, Player.class, true));
    }

    @Override
    public boolean flightMode() {
        return true;
    }

    @Override
    public int minHeight() {
        return 3;
    }

    @Override
    public int maxHeight() {
        return 10;
    }

    @Override
    public void flap() {}

    @Override
    public boolean isPushable() {
        return false;
    }

    @Override
    protected void pushEntities() {}

    @Override
    protected void doPush(Entity entity) {}

    private boolean burning() {
        return kind().moc == Kind.Moc.FLAME_WRAITH;
    }

    @Override
    protected boolean burnsByDay() {
        return this.burning();
    }

    @Override
    protected void scorch(ServerLevel level) {
        this.hurtServer(level, this.damageSources().generic(), 2.0F);
    }

    @Override
    public boolean doHurtTarget(ServerLevel level, Entity target) {
        this.gesture(Gesture.ATTACK);
        return super.doHurtTarget(level, target);
    }

    @Override
    protected void onHit(ServerLevel level, LivingEntity target) {
        // no Nether, onde tudo já queima, ela só golpeia
        if (this.burning() && !level.environmentAttributes().getValue(EnvironmentAttributes.WATER_EVAPORATES, this.position())) target.igniteForSeconds(30.0F);
    }

    @Override
    public void look(MocLook look, float partialTick) {
        super.look(look, partialTick);
        look.attack = Math.min(look.attack * 2, 10);
        look.alpha = 0.6F;
        look.shade = 0.8F;
    }
}
