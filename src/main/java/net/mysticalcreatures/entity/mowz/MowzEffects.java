package net.mysticalcreatures.entity.mowz;

import net.minecraft.core.Holder;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.entity.LivingEntity;
import net.mysticalcreatures.MysticalCreatures;

/** Os efeitos do Mowzie's Mobs que as criaturas dele usam ou dão. */
public final class MowzEffects {
    /** A proteção das Garças: sara um ponto a cada dois segundos e meio e corta 40% do dano. O Umvuthi, com ela, não se machuca. */
    public static Holder<MobEffect> SUNBLOCK;
    /** O poder do sol, dado pelo Umvuthi: com a mão vazia, os golpes dele ({@link SunPower}). */
    public static Holder<MobEffect> SUNS_BLESSING;

    private MowzEffects() {}

    static void register() {
        SUNBLOCK = effect("sunblock", new Sunblock());
        SUNS_BLESSING = effect("suns_blessing", new Plain(MobEffectCategory.BENEFICIAL, 0xFFDF42));
    }

    private static Holder<MobEffect> effect(String id, MobEffect effect) {
        return Registry.registerForHolder(BuiltInRegistries.MOB_EFFECT, ResourceKey.create(Registries.MOB_EFFECT, MysticalCreatures.id(id)), effect);
    }

    private static class Plain extends MobEffect {
        Plain(MobEffectCategory category, int color) {
            super(category, color);
        }
    }

    private static final class Sunblock extends Plain {
        Sunblock() {
            super(MobEffectCategory.BENEFICIAL, 0xFFDF42);
        }

        @Override
        public boolean applyEffectTick(ServerLevel level, LivingEntity entity, int amplifier) {
            if (entity.tickCount % Math.max(1, 50 >> amplifier) == 0 && entity.getHealth() < entity.getMaxHealth()) entity.heal(1.0F);
            return true;
        }

        @Override
        public boolean shouldApplyEffectTickThisTick(int duration, int amplifier) {
            return true;
        }
    }

    /** O dano que chega depois dos efeitos de quem o leva (chamado pelo {@code LivingEntityMixin}). */
    public static float temper(LivingEntity victim, DamageSource source, float damage) {
        if (source.is(DamageTypeTags.BYPASSES_INVULNERABILITY) || SUNBLOCK == null) return damage;
        if (victim.hasEffect(SUNBLOCK) && !source.is(DamageTypeTags.BYPASSES_RESISTANCE)) damage *= Math.max(0.0F, 0.6F - 0.2F * victim.getEffect(SUNBLOCK).getAmplifier());
        return damage;
    }
}
