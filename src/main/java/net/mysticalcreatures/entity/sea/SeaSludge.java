package net.mysticalcreatures.entity.sea;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.goal.AvoidEntityGoal;
import net.minecraft.world.entity.ai.goal.PanicGoal;
import net.minecraft.world.entity.ai.goal.TemptGoal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.gamerules.GameRules;

import net.mysticalcreatures.entity.Creature;

/** A lesma-do-mar: rasteja pelo fundo, foge da megastar e devolve uma bola de slime por um pouco de capim-do-mar. */
public final class SeaSludge extends BucketFish {
    private static final int DIGESTION = 200;
    private int digesting;

    public SeaSludge(EntityType<? extends Creature> type, Level level) {
        super(type, level);
        this.crawls();
    }

    @Override
    protected boolean livesOnTheFloor() {
        return true;
    }

    @Override
    protected String pose() {
        return this.creeping();
    }

    @Override
    protected void registerGoals() {
        this.goalSelector.addGoal(0, new PanicGoal(this, 1.6));
        this.goalSelector.addGoal(1, new AvoidEntityGoal<>(this, Megastar.class, 6.0F, 1.3, 1.6));
        this.goalSelector.addGoal(2, new TemptGoal(this, 1.1, stack -> stack.is(Items.SEAGRASS), false));
        this.goalSelector.addGoal(3, new Crawl(1.0, 60));
    }

    @Override
    protected InteractionResult mobInteract(Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (!stack.is(Items.SEAGRASS) || this.digesting > 0) return super.mobInteract(player, hand);
        if (!(this.level() instanceof ServerLevel level)) return InteractionResult.SUCCESS;
        stack.consume(1, player);
        this.digesting = DIGESTION;
        this.heal(4.0F);
        this.playSound(SoundEvents.SLIME_SQUISH_SMALL, 0.8F, 1.2F);
        level.sendParticles(ParticleTypes.HAPPY_VILLAGER, this.getX(), this.getY(1.0), this.getZ(), 6, 0.4, 0.2, 0.4, 0.0);
        this.spawnAtLocation(level, new ItemStack(Items.SLIME_BALL));
        return InteractionResult.SUCCESS;
    }

    @Override
    protected void tickMind(ServerLevel level) {
        super.tickMind(level);
        if (this.digesting > 0) this.digesting--;
    }

    /** Apertada por alguém, metade das vezes solta uma bola de slime. */
    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float damage) {
        boolean hurt = super.hurtServer(level, source, damage);
        if (hurt && this.isAlive() && source.getEntity() instanceof Player && this.random.nextBoolean() && level.getGameRules().get(GameRules.MOB_DROPS)) this.spawnAtLocation(level, new ItemStack(Items.SLIME_BALL));
        return hurt;
    }
}
