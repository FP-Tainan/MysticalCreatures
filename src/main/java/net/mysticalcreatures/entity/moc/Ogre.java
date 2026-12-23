package net.mysticalcreatures.entity.moc;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.mysticalcreatures.Kind;
import net.mysticalcreatures.entity.Creature;

/**
 * Os três ogros (verde, das cavernas e de fogo). O tipo 1 tem uma cabeça e bate com o braço direito; o 2 tem duas, que se
 * revezam olhando em volta, e bate com qualquer um. Com alvo, ergue os dois braços e racha o chão à volta.
 */
public class Ogre extends MocCreature {
    /** Em que tick da pancada o chão racha. */
    public static final int SMASH_TICK = 10;
    private int arm = 1, movingHead = 1;

    public Ogre(EntityType<? extends Creature> type, Level level) {
        super(type, level);
    }

    @Override
    protected boolean huntsPlayers() {
        return this.getLightLevelDependentMagicValue() < 0.5F;
    }

    private float strength() {
        return switch (kind().moc) {
            case CAVE_OGRE -> 3.0F;
            case FIRE_OGRE -> 2.0F;
            default -> 2.5F;
        };
    }

    /** A pancada nos dois braços; o chão racha em {@link #SMASH_TICK} ticks. */
    public void startSmash() {
        this.arm = 3;
        this.gesture(Gesture.SMASH);
    }

    @Override
    protected void onGesture(Gesture gesture, int tick) {
        if (gesture == Gesture.SMASH && tick == SMASH_TICK && this.level() instanceof ServerLevel level && this.isAlive()) {
            MocBlast.smash(this, level, this.getX(), this.getY() + 1.0, this.getZ(), this.strength(), kind().moc == Kind.Moc.FIRE_OGRE);
        }
    }

    @Override
    public void aiStep() {
        super.aiStep();
        if (this.level().isClientSide()) {
            if (this.getVariant() == 0) this.movingHead = 1;
            else if (this.random.nextInt(60) == 0) this.movingHead = this.random.nextInt(2) + 2;
        } else if (!this.isNoAi() && this.getTarget() != null && this.ticks(Gesture.SMASH) == 0 && this.ticks(Gesture.ATTACK) == 0 && this.ticks(Gesture.LEFT) == 0
                && this.random.nextInt(40) == 0) {
            this.startSmash();
        }
    }

    @Override
    public boolean doHurtTarget(ServerLevel level, Entity target) {
        if (this.ticks(Gesture.SMASH) == 0) this.gesture(this.getVariant() == 1 && this.random.nextBoolean() ? Gesture.LEFT : Gesture.ATTACK);
        return super.doHurtTarget(level, target);
    }

    @Override
    protected void onHit(ServerLevel level, LivingEntity target) {}

    @Override
    public void look(MocLook look, float partialTick) {
        super.look(look, partialTick);
        // no original o contador corre de 2 em 2 no golpe e de 1 em 1 na pancada
        int smash = this.ticks(Gesture.SMASH);
        look.attack = smash > 0 ? smash : Math.min(2 * Math.max(look.attack, look.left), 10);
        look.armToAnimate = smash > 0 ? 3 : look.left > 0 ? 1 : look.attack > 0 ? 2 : 0;
        look.movingHead = this.movingHead;
    }
}
