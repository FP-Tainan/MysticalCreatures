package net.mysticalcreatures.entity.brood;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.Level;
import net.mysticalcreatures.MysticalCreatures;
import net.mysticalcreatures.entity.Creature;

/** A aranha da taiga caça em bando: quanto mais delas por perto, mais forte a picada, e ferir uma é brigar com todas. */
public final class TaigaSpider extends WebSpider {
    private static final net.minecraft.resources.Identifier PACK = MysticalCreatures.id("taiga_pack");
    private static final int MOST = 3;

    public TaigaSpider(EntityType<? extends Creature> type, Level level) {
        super(type, level);
    }

    /** Quantas outras a menos de oito blocos, até três. */
    public int mates() {
        return Math.min(MOST, this.level().getEntitiesOfClass(TaigaSpider.class, this.getBoundingBox().inflate(8.0), other -> other != this && other.isAlive()).size());
    }

    @Override
    public boolean doHurtTarget(ServerLevel level, Entity target) {
        this.getAttribute(Attributes.ATTACK_DAMAGE).addOrUpdateTransientModifier(new AttributeModifier(PACK, this.mates(), AttributeModifier.Operation.ADD_VALUE));
        return super.doHurtTarget(level, target);
    }

    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float damage) {
        boolean hurt = super.hurtServer(level, source, damage);
        if (!hurt || !(source.getEntity() instanceof LivingEntity foe) || !huntable(foe)) return hurt;
        for (TaigaSpider other : level.getEntitiesOfClass(TaigaSpider.class, this.getBoundingBox().inflate(16.0), other -> other != this && other.isAlive() && other.getTarget() == null)) other.setTarget(foe);
        return true;
    }
}
