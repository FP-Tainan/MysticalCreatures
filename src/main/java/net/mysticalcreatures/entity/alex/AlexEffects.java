package net.mysticalcreatures.entity.alex;

import net.minecraft.core.Holder;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.entity.LivingEntity;
import net.mysticalcreatures.MysticalCreatures;

/** O efeito do Alex's Mobs que as criaturas daqui passam: a gripe do End. */
public final class AlexEffects {
    /** Dez minutos sem sentir nada; no fim, tantos enderiófagos quantos os níveis dela saem de dentro do doente. */
    public static Holder<MobEffect> ENDER_FLU;

    private AlexEffects() {}

    /** Antes dos itens: o bacalhau cósmico passa a gripe a quem o come. */
    public static void register() {
        ENDER_FLU = Registry.registerForHolder(BuiltInRegistries.MOB_EFFECT, ResourceKey.create(Registries.MOB_EFFECT, MysticalCreatures.id("ender_flu")), new Flu());
    }

    private static final class Flu extends MobEffect {
        Flu() {
            super(MobEffectCategory.HARMFUL, 0x6836AA);
        }

        /** Só no último instante. */
        @Override
        public boolean shouldApplyEffectTickThisTick(int left, int amplifier) {
            return left == 1;
        }

        @Override
        public boolean applyEffectTick(ServerLevel level, LivingEntity victim, int amplifier) {
            Enderiophage.burst(level, victim, amplifier + 1);
            return true;
        }
    }
}
