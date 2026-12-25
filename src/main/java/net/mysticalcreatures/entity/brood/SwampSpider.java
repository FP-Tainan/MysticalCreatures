package net.mysticalcreatures.entity.brood;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.mysticalcreatures.entity.Creature;

/** A aranha do brejo se finge de vitória-régia, nada depressa e atola quem pica: na água, a presa vai para o fundo. */
public final class SwampSpider extends WebSpider {
    public SwampSpider(EntityType<? extends Creature> type, Level level) {
        super(type, level);
    }

    @Override
    protected void bite(ServerLevel level, LivingEntity victim) {
        victim.addEffect(new MobEffectInstance(BroodEffects.BOG, 160), this);
    }

    @Override
    public void travel(Vec3 input) {
        super.travel(this.isInWater() ? input.multiply(5.0, 1.0, 5.0) : input);
    }

    @Override
    protected String pose() {
        return this.isInWater() && this.moves() ? "swim" : super.pose();
    }
}
