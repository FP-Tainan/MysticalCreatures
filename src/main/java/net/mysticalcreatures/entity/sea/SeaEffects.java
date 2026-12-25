package net.mysticalcreatures.entity.sea;

import net.fabricmc.fabric.api.particle.v1.FabricParticleTypes;
import net.minecraft.core.Holder;
import net.minecraft.core.Registry;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;

import net.mysticalcreatures.MysticalCreatures;
import net.mysticalcreatures.entity.mowz.Shake;

/** Os efeitos do mar: o choque de quem encosta na água-viva, o chamado da mãe do Colossoteus e a ira dos mermorfos. */
public final class SeaEffects {
    /** Lento e aos trancos: de vez em quando um espasmo fere e para o corpo no lugar. */
    public static Holder<MobEffect> ELECTRIC_SHOCK;
    /** Quem feriu um filhote: todo Colossoteus adulto por perto vem atrás dele. */
    public static Holder<MobEffect> MOTHERS_CALL;
    /** Quem bateu num mermorfo ou quebrou a casa dele. */
    public static Holder<MobEffect> TIDE_WRATH;
    public static final ResourceKey<DamageType> SHOCK = ResourceKey.create(Registries.DAMAGE_TYPE, MysticalCreatures.id("shock"));
    public static final SimpleParticleType ELECTRICITY = FabricParticleTypes.simple();
    /** Um espasmo a cada tantos ticks, em média. */
    private static final int SPASM = 10;

    private SeaEffects() {}

    static void register() {
        ELECTRIC_SHOCK = effect("electric_shock", new Shock().addAttributeModifier(Attributes.MOVEMENT_SPEED, MysticalCreatures.id("electric_shock"), -0.5, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
        MOTHERS_CALL = effect("mothers_call", new Plain(0xCC0000));
        TIDE_WRATH = effect("tide_wrath", new Plain(0x1B6CA8));
        Registry.register(BuiltInRegistries.PARTICLE_TYPE, MysticalCreatures.id("electricity"), ELECTRICITY);
    }

    private static Holder<MobEffect> effect(String id, MobEffect effect) {
        return Registry.registerForHolder(BuiltInRegistries.MOB_EFFECT, ResourceKey.create(Registries.MOB_EFFECT, MysticalCreatures.id(id)), effect);
    }

    /** Dá o choque por tantos ticks; quem dá choque nunca leva. */
    static void shock(LivingEntity victim, int ticks, int level, LivingEntity source) {
        if (!victim.is(SeaCreature.ELECTRIC)) victim.addEffect(new MobEffectInstance(ELECTRIC_SHOCK, ticks, level), source);
    }

    private static class Plain extends MobEffect {
        Plain(int color) {
            super(MobEffectCategory.HARMFUL, color);
        }
    }

    private static final class Shock extends Plain {
        Shock() {
            super(0x9AFFFF);
        }

        @Override
        public boolean shouldApplyEffectTickThisTick(int left, int amplifier) {
            return true;
        }

        @Override
        public boolean applyEffectTick(ServerLevel level, LivingEntity victim, int amplifier) {
            if (victim.is(SeaCreature.ELECTRIC)) return false;
            if (victim.tickCount % 3 == 0) level.sendParticles(ELECTRICITY, victim.getX(), victim.getY(0.5), victim.getZ(), 1, victim.getBbWidth() * 0.4, victim.getBbHeight() * 0.3, victim.getBbWidth() * 0.4, 0.0);
            if (victim.getRandom().nextInt(SPASM) != 0) return true;
            victim.hurtServer(level, victim.damageSources().source(SHOCK), 1.0F + amplifier);
            victim.setDeltaMovement(victim.getDeltaMovement().scale(0.1));
            victim.needsSync = true;
            SoundEvent snap = MysticalCreatures.sound("sea.shock");
            if (snap != null) level.playSound(null, victim.getX(), victim.getY(), victim.getZ(), snap, victim.getSoundSource(), 0.6F, 1.0F);
            if (victim instanceof Player) Shake.send(level, victim.position(), 1.0F, 0.35F, 4, 3);
            return true;
        }
    }
}
