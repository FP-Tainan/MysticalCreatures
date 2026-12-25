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
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import net.mysticalcreatures.MysticalCreatures;

/** Os efeitos do Alex's Mobs que as criaturas daqui passam: a gripe do End, o tremor do rocky roller, a bênção e a maldição do sunbird. */
public final class AlexEffects {
    /** Dez minutos sem sentir nada; no fim, tantos enderiófagos quantos os níveis dela saem de dentro do doente. */
    public static Holder<MobEffect> ENDER_FLU;
    /** A tela treme. */
    public static Holder<MobEffect> EARTHQUAKE;
    /** Cai devagar, sem se ferir, e o élitro sobe sozinho. */
    public static Holder<MobEffect> SUNBIRD_BLESSING;
    /** Não plana, e o céu o empurra para baixo. */
    public static Holder<MobEffect> SUNBIRD_CURSE;

    private AlexEffects() {}

    /** Antes dos itens: o bacalhau cósmico passa a gripe a quem o come. */
    public static void register() {
        ENDER_FLU = put("ender_flu", new Flu());
        EARTHQUAKE = put("earthquake", new Plain(MobEffectCategory.HARMFUL, 0xF0E8B1));
        SUNBIRD_BLESSING = put("sunbird_blessing", new Plain(MobEffectCategory.BENEFICIAL, 0xFFEAB9));
        SUNBIRD_CURSE = put("sunbird_curse", new Plain(MobEffectCategory.HARMFUL, 0xFFEAB9));
    }

    private static Holder<MobEffect> put(String id, MobEffect effect) {
        return Registry.registerForHolder(BuiltInRegistries.MOB_EFFECT, ResourceKey.create(Registries.MOB_EFFECT, MysticalCreatures.id(id)), effect);
    }

    /** Nos dois lados, a cada tick: quem move o jogador é o cliente dele. */
    public static void tick(LivingEntity entity) {
        if (SUNBIRD_CURSE == null) return;
        if (entity.hasEffect(SUNBIRD_CURSE)) {
            if (entity instanceof Player player) {
                if (player.getAbilities().flying) return;
                if (player.isFallFlying() && !player.level().isClientSide()) player.stopFallFlying();
            }
            if (!entity.onGround() && !entity.isPassenger() && entity.isLocalInstanceAuthoritative()) entity.push(0.0, -0.2, 0.0);
        } else if (entity.hasEffect(SUNBIRD_BLESSING)) {
            entity.resetFallDistance();
            if (!entity.isLocalInstanceAuthoritative() || entity.onGround()) return;
            Vec3 pace = entity.getDeltaMovement();
            if (entity.isFallFlying()) {
                if (entity.getXRot() < -10.0F) entity.setDeltaMovement(pace.add(0.0, 0.02 - entity.getXRot() / 90.0 * 0.02, 0.0));
            } else if (pace.y < 0.0 && !entity.isCrouching() && !(entity instanceof Player player && player.getAbilities().flying)) {
                entity.setDeltaMovement(pace.multiply(1.0, 0.6, 1.0));
            }
        }
    }

    private static final class Plain extends MobEffect {
        Plain(MobEffectCategory category, int color) {
            super(category, color);
        }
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
