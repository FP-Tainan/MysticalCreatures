package net.mysticalcreatures.entity.mowz;

import java.util.ArrayList;
import java.util.List;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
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
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.alchemy.Potion;
import net.mysticalcreatures.MysticalCreatures;

/** Os efeitos do Mowzie's Mobs que as criaturas dele usam ou dão. */
public final class MowzEffects {
    /** A proteção das Garças: sara um ponto a cada dois segundos e meio e corta 40% do dano. O Umvuthi, com ela, não se machuca. */
    public static Holder<MobEffect> SUNBLOCK;
    /** O poder do sol, dado pelo Umvuthi: com a mão vazia, os golpes dele ({@link SunPower}). */
    public static Holder<MobEffect> SUNS_BLESSING;
    /** Tira o veneno e não deixa ele pegar de novo (o {@code LivingEntityMixin} o recusa). */
    public static Holder<MobEffect> POISON_RESIST;

    /** Um quinto a mais de dano por nível. */
    public static Holder<MobEffect> FRAGILITY;
    /** Tira os outros efeitos e não deixa nenhum pegar; quando acaba, os que estavam cobertos voltam. */
    public static Holder<MobEffect> ECLIPSED;
    private static AttachmentType<List<MobEffectInstance>> COVERED;

    private MowzEffects() {}

    static void register() {
        SUNBLOCK = effect("sunblock", new Sunblock());
        SUNS_BLESSING = effect("suns_blessing", new Plain(MobEffectCategory.BENEFICIAL, 0xFFDF42));
        POISON_RESIST = effect("poison_resist", new PoisonResist());
        FRAGILITY = effect("fragility", new Plain(MobEffectCategory.HARMFUL, 0xA5EFE6));
        ECLIPSED = effect("eclipsed", new Plain(MobEffectCategory.NEUTRAL, 0xF0F0F0));
        COVERED = AttachmentRegistry.<List<MobEffectInstance>>builder().persistent(MobEffectInstance.CODEC.listOf()).buildAndRegister(MysticalCreatures.id("eclipsed_effects"));
        potion("poison_resist", "poison_resist", 3600);
        potion("long_poison_resist", "poison_resist", 9600);
    }

    private static Holder<MobEffect> effect(String id, MobEffect effect) {
        return Registry.registerForHolder(BuiltInRegistries.MOB_EFFECT, ResourceKey.create(Registries.MOB_EFFECT, MysticalCreatures.id(id)), effect);
    }

    private static void potion(String id, String name, int ticks) {
        Registry.register(BuiltInRegistries.POTION, MysticalCreatures.id(id), new Potion("mysticalcreatures." + name, new MobEffectInstance(POISON_RESIST, ticks)));
    }

    private static class Plain extends MobEffect {
        Plain(MobEffectCategory category, int color) {
            super(category, color);
        }
    }

    private static final class PoisonResist extends Plain {
        PoisonResist() {
            super(MobEffectCategory.BENEFICIAL, 0x66FF33);
        }

        @Override
        public void onEffectStarted(LivingEntity entity, int amplifier) {
            entity.removeEffect(MobEffects.POISON);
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

    /** Nenhum efeito entra durante o Eclipse, e o veneno não pega em quem resiste a ele. */
    public static boolean refuses(LivingEntity entity, MobEffectInstance effect) {
        return entity.hasEffect(ECLIPSED) && !effect.is(ECLIPSED) || effect.is(MobEffects.POISON) && entity.hasEffect(POISON_RESIST);
    }

    /** A cada tick de quem está vivo: guarda o que o Eclipse cobre, e devolve quando ele passa. */
    public static void eclipse(LivingEntity entity) {
        if (ECLIPSED == null || entity.level().isClientSide()) return;
        if (entity.hasEffect(ECLIPSED)) {
            if (entity.getActiveEffects().size() < 2) return;
            List<MobEffectInstance> covered = new ArrayList<>(entity.getAttachedOrElse(COVERED, List.of()));
            for (MobEffectInstance effect : List.copyOf(entity.getActiveEffects())) {
                if (effect.is(ECLIPSED)) continue;
                covered.add(new MobEffectInstance(effect));
                entity.removeEffect(effect.getEffect());
            }
            entity.setAttached(COVERED, List.copyOf(covered));
        } else if (entity.hasAttached(COVERED)) {
            List<MobEffectInstance> covered = entity.removeAttached(COVERED);
            if (covered != null) for (MobEffectInstance effect : covered) entity.addEffect(new MobEffectInstance(effect));
        }
    }

    /** O dano que chega depois dos efeitos de quem o leva (chamado pelo {@code LivingEntityMixin}). */
    public static float temper(LivingEntity victim, DamageSource source, float damage) {
        if (source.is(DamageTypeTags.BYPASSES_INVULNERABILITY) || SUNBLOCK == null) return damage;
        if (victim.hasEffect(SUNBLOCK) && !source.is(DamageTypeTags.BYPASSES_RESISTANCE)) damage *= Math.max(0.0F, 0.6F - 0.2F * victim.getEffect(SUNBLOCK).getAmplifier());
        if (victim.hasEffect(FRAGILITY)) damage *= (25.0F + (victim.getEffect(FRAGILITY).getAmplifier() + 1) * 5.0F) / 25.0F;
        return damage;
    }
}
