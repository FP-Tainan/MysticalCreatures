package net.mysticalcreatures.entity.brood;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.mysticalcreatures.entity.Creature;

/** A aranha do deserto é um cacto com pernas: quem bate nela se espeta, e ao morrer ela solta os espinhos para todo lado. */
public final class DesertSpider extends WebSpider {
    private static final int SPINES = 10;

    public DesertSpider(EntityType<? extends Creature> type, Level level) {
        super(type, level);
    }

    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float damage) {
        boolean hurt = super.hurtServer(level, source, damage);
        // só quem bate de perto, e nunca o troco de outro espinho
        if (hurt && source.isDirect() && source.getEntity() instanceof LivingEntity foe && foe != this && !source.is(DamageTypes.THORNS)) {
            foe.hurtServer(level, this.damageSources().thorns(this), 1.0F + this.random.nextInt(3));
        }
        return hurt;
    }

    @Override
    public void die(DamageSource source) {
        boolean alive = !this.isRemoved() && !this.dead;
        super.die(source);
        if (!alive || !this.dead || !(this.level() instanceof ServerLevel level)) return;
        for (int i = 0; i < SPINES; i++) {
            CactusSpine spine = new CactusSpine(level, this.getX(), this.getY(0.6), this.getZ());
            spine.setOwner(this);
            float turn = i * Mth.TWO_PI / SPINES + this.random.nextFloat() * 0.3F;
            spine.shoot(Mth.cos(turn), 0.25 + this.random.nextFloat() * 0.2, Mth.sin(turn), 0.7F, 4.0F);
            level.addFreshEntity(spine);
        }
        this.playSound(SoundEvents.ARROW_SHOOT, 0.8F, 1.4F);
    }
}
