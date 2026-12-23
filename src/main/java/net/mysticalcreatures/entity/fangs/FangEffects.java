package net.mysticalcreatures.entity.fangs;

import java.util.Map;
import java.util.UUID;
import java.util.WeakHashMap;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.entity.event.v1.effect.ServerMobEffectEvents;
import net.minecraft.core.Holder;
import net.minecraft.core.Registry;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.alchemy.Potion;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.mysticalcreatures.MysticalCreatures;
import net.mysticalcreatures.item.FangItems;
import org.jspecify.annotations.Nullable;

/**
 * Os efeitos do Fangs n' Claws. No original eles se espalham por uma dúzia de eventos; aqui cada efeito cuida do que é dele,
 * e só o que depende de levar dano ou de o efeito acabar fica nos eventos.
 */
public final class FangEffects {
    /** Corrói: metade da armadura e o dobro do desgaste dela (este no {@code LivingEntityMixin}). */
    public static Holder<MobEffect> ACID;
    /** Parado até levar um golpe. */
    public static Holder<MobEffect> STUNNED;
    /** Lento; o bicho esquece o alvo e anda à toa. */
    public static Holder<MobEffect> VENOM;
    /** Marcas de fogo: a terceira explode. O amplificador é o número de marcas menos um. */
    public static Holder<MobEffect> FLAMEBRAND, HELLFIRE_FLAMEBRAND;
    /** Preso num bloco de gelo até levar um golpe ou, o jogador, pular 4 vezes. */
    public static Holder<MobEffect> FROZEN;
    public static Holder<Potion> ACID_POTION;
    /** O bicho que tinha vontade própria antes de congelar; fica gravado nele, para voltar mesmo depois de fechar o mundo. */
    private static final String THAWS = "mysticalcreatures.thaws";
    private static final int JUMPS_TO_BREAK_FREE = 4;
    public static final int FROZEN_TICKS = 100;
    /** Pulos dados por cada jogador preso, e se a tecla já estava apertada. */
    private static final Map<Player, int[]> JUMPS = new WeakHashMap<>();
    /** Quem pôs a última marca em cada um: a explosão poupa essa pessoa. */
    private static final Map<LivingEntity, UUID> BRANDERS = new WeakHashMap<>();

    private FangEffects() {}

    static void register() {
        ACID = effect("acid", new Plain(7795028)
                .addAttributeModifier(Attributes.ARMOR, MysticalCreatures.id("acid_armor"), -0.5, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL)
                .addAttributeModifier(Attributes.ARMOR_TOUGHNESS, MysticalCreatures.id("acid_armor_toughness"), -0.5, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
        STUNNED = effect("stunned", new Stunned()
                .addAttributeModifier(Attributes.MOVEMENT_SPEED, MysticalCreatures.id("stunned_speed"), -1.0, AttributeModifier.Operation.ADD_MULTIPLIED_BASE)
                .addAttributeModifier(Attributes.JUMP_STRENGTH, MysticalCreatures.id("stunned_jump"), -0.9, AttributeModifier.Operation.ADD_MULTIPLIED_BASE));
        VENOM = effect("venom", new Venom()
                .addAttributeModifier(Attributes.MOVEMENT_SPEED, MysticalCreatures.id("venom_slowness"), -0.15, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
        FLAMEBRAND = effect("flamebrand", new Flamebrand(16729344, 3.5F, 8.0F, 20));
        HELLFIRE_FLAMEBRAND = effect("hellfire_flamebrand", new Flamebrand(16711680, 5.0F, 12.0F, 35));
        FROZEN = effect("frozen", new Frozen()
                .addAttributeModifier(Attributes.MOVEMENT_SPEED, MysticalCreatures.id("frozen_speed"), -1.0, AttributeModifier.Operation.ADD_MULTIPLIED_BASE)
                .addAttributeModifier(Attributes.JUMP_STRENGTH, MysticalCreatures.id("frozen_jump"), -1.0, AttributeModifier.Operation.ADD_MULTIPLIED_BASE));

        potion("blindness", MobEffects.BLINDNESS, 3600, 9600);
        potion("nausea", MobEffects.NAUSEA, 600, 1800);
        potion("venom", VENOM, 600, 1800);
        ACID_POTION = potion("acid", ACID, 600, 0);

        ServerLivingEntityEvents.AFTER_DAMAGE.register((entity, source, base, taken, blocked) -> {
            if (blocked || taken <= 0.0F) return;
            entity.removeEffect(STUNNED);
            entity.removeEffect(FROZEN);
            if (entity instanceof Player player) frostTotem(player);
        });
        ServerMobEffectEvents.AFTER_ADD.register((instance, entity, context) -> {
            if (instance.is(FROZEN)) encase(entity);
        });
        ServerMobEffectEvents.AFTER_REMOVE.register((instance, entity, context) -> {
            if (instance.is(FROZEN)) thaw(entity);
        });
    }

    private static Holder<MobEffect> effect(String id, MobEffect effect) {
        return Registry.registerForHolder(BuiltInRegistries.MOB_EFFECT, ResourceKey.create(Registries.MOB_EFFECT, MysticalCreatures.id(id)), effect);
    }

    /** A poção e a versão longa (0 = sem). As receitas estão nos dados. */
    private static Holder<Potion> potion(String id, Holder<MobEffect> effect, int ticks, int longTicks) {
        String name = "mysticalcreatures." + id;
        Holder<Potion> potion = Registry.registerForHolder(BuiltInRegistries.POTION, MysticalCreatures.id(id), new Potion(name, new MobEffectInstance(effect, ticks)));
        if (longTicks > 0) Registry.register(BuiltInRegistries.POTION, MysticalCreatures.id("long_" + id), new Potion(name, new MobEffectInstance(effect, longTicks)));
        return potion;
    }

    /** Preso por um efeito: não decide nada sozinho. */
    public static boolean helpless(LivingEntity entity) {
        return entity.hasEffect(STUNNED) || entity.hasEffect(FROZEN);
    }

    // ---------------------------------------------------------------- gelo

    /** O toque do golem de gelo: na primeira vez quase congela, na segunda prende no gelo. */
    public static void chill(LivingEntity target) {
        if (target.hasEffect(FROZEN) || !target.canFreeze()) return;
        if (target.getTicksFrozen() > 0) freeze(target);
        else target.setTicksFrozen(target.getTicksRequiredToFreeze() - 20);
    }

    /** Soma frio; quem chega ao limite fica preso no gelo. */
    public static void frost(LivingEntity target, int ticks) {
        frost(target, ticks, FROZEN_TICKS);
    }

    /** O mesmo, preso por tantos ticks (o gelo do Frostmaw solta na metade do tempo). */
    public static void frost(LivingEntity target, int ticks, int stuck) {
        if (target.hasEffect(FROZEN) || !target.canFreeze()) return;
        if (target.getTicksFrozen() + ticks >= target.getTicksRequiredToFreeze()) freeze(target, stuck);
        else target.setTicksFrozen(target.getTicksFrozen() + ticks);
    }

    public static void freeze(LivingEntity target) {
        freeze(target, FROZEN_TICKS);
    }

    public static void freeze(LivingEntity target, int stuck) {
        target.addEffect(new MobEffectInstance(FROZEN, stuck, 0, false, false));
        target.setTicksFrozen(0);
    }

    private static void encase(LivingEntity entity) {
        if (!(entity.level() instanceof ServerLevel level)) return;
        if (entity instanceof Mob mob && !mob.isNoAi()) {
            mob.addTag(THAWS);
            mob.setNoAi(true);
        }
        entity.setTicksFrozen(0);
        if (level.getEntitiesOfClass(FrozenBox.class, entity.getBoundingBox().inflate(2.0), box -> box.target() == entity).isEmpty()) level.addFreshEntity(FrozenBox.around(entity));
    }

    private static void thaw(LivingEntity entity) {
        if (!(entity.level() instanceof ServerLevel level)) return;
        if (entity instanceof Mob mob && mob.removeTag(THAWS)) mob.setNoAi(false);
        if (entity instanceof Player player) JUMPS.remove(player);
        double x = entity.getX(), y = entity.getY(0.5), z = entity.getZ(), rx = entity.getBbWidth() * 0.5, ry = entity.getBbHeight() * 0.4;
        level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.ICE.defaultBlockState()), x, y, z, 40, rx, ry, rx, 0.25);
        level.sendParticles(ParticleTypes.SNOWFLAKE, x, y, z, 30, rx, ry, rx, 0.3);
        level.playSound(null, x, entity.getY(), z, SoundEvents.GLASS.breakSound().orElseThrow().value(), SoundSource.BLOCKS, 1.2F, 0.7F + entity.getRandom().nextFloat() * 0.3F);
    }

    /** O totem do gelo na mão: com um quarto da vida ou menos, cura tudo e congela quem estiver a 10 blocos. */
    private static void frostTotem(Player player) {
        if (!(player.level() instanceof ServerLevel level) || player.isDeadOrDying() || player.getHealth() > player.getMaxHealth() * 0.25F) return;
        ItemStack totem = player.getOffhandItem().is(FangItems.TOTEM_OF_FROST) ? player.getOffhandItem() : player.getMainHandItem().is(FangItems.TOTEM_OF_FROST) ? player.getMainHandItem() : ItemStack.EMPTY;
        if (totem.isEmpty()) return;
        totem.shrink(1);
        player.setHealth(player.getMaxHealth());
        for (LivingEntity other : level.getEntitiesOfClass(LivingEntity.class, player.getBoundingBox().inflate(10.0), other -> other != player && other.isAlive())) freeze(other);
        double x = player.getX(), y = player.getY(0.5), z = player.getZ();
        level.sendParticles(ParticleTypes.SNOWFLAKE, x, y, z, 120, 3.0, 1.5, 3.0, 0.3);
        level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.ICE.defaultBlockState()), x, y, z, 80, 2.5, 1.2, 2.5, 0.2);
        level.playSound(null, x, player.getY(), z, SoundEvents.TOTEM_USE, SoundSource.PLAYERS, 1.0F, 1.0F);
        level.playSound(null, x, player.getY(), z, SoundEvents.GLASS.breakSound().orElseThrow().value(), SoundSource.BLOCKS, 1.5F, 0.5F);
    }

    // ---------------------------------------------------------------- marcas de fogo

    /** Mais uma marca de fogo, posta por quem se diz. */
    public static void brand(LivingEntity target, @Nullable LivingEntity source, boolean hellfire) {
        Holder<MobEffect> effect = hellfire ? HELLFIRE_FLAMEBRAND : FLAMEBRAND;
        if (source != null && source != target) BRANDERS.put(target, source.getUUID());
        MobEffectInstance before = target.getEffect(effect);
        target.addEffect(new MobEffectInstance(effect, 200, before == null ? 0 : before.getAmplifier() + 1, false, false, true), source);
    }

    // ---------------------------------------------------------------- os efeitos

    private static class Plain extends MobEffect {
        Plain(int color) {
            super(MobEffectCategory.HARMFUL, color);
        }
    }

    private static final class Stunned extends MobEffect {
        Stunned() {
            super(MobEffectCategory.HARMFUL, 16776133);
        }

        @Override
        public boolean shouldApplyEffectTickThisTick(int duration, int amplifier) {
            return true;
        }

        @Override
        public boolean applyEffectTick(ServerLevel level, LivingEntity entity, int amplifier) {
            if (entity.getDeltaMovement().y > 0.0) entity.setDeltaMovement(entity.getDeltaMovement().multiply(1.0, 0.1, 1.0));
            if (entity.getRandom().nextFloat() < entity.getBbWidth() * 0.12F) {
                level.sendParticles(FangParticles.STUN_STAR, entity.getX(), entity.getEyeY(), entity.getZ(), 0, entity.getId(), entity.getRandom().nextFloat() * 360.0F, 0.0, 1.0);
            }
            if (entity instanceof Mob mob) {
                mob.setXRot(30.0F);
                mob.getGoalSelector().setControlFlag(Goal.Flag.MOVE, false);
                mob.getGoalSelector().setControlFlag(Goal.Flag.JUMP, false);
                mob.getGoalSelector().setControlFlag(Goal.Flag.LOOK, false);
                mob.getNavigation().stop();
            }
            return true;
        }
    }

    private static final class Venom extends MobEffect {
        Venom() {
            super(MobEffectCategory.HARMFUL, 9699539);
        }

        @Override
        public boolean shouldApplyEffectTickThisTick(int duration, int amplifier) {
            return true;
        }

        @Override
        public boolean applyEffectTick(ServerLevel level, LivingEntity entity, int amplifier) {
            if (!(entity instanceof PathfinderMob mob)) return true;
            if (mob.getTarget() != null) mob.setTarget(null);
            if (mob.tickCount % 10 == 0) {
                double angle = mob.getRandom().nextDouble() * Math.PI * 2.0, distance = 4.0 + mob.getRandom().nextDouble() * 4.0;
                mob.getNavigation().moveTo(mob.getX() + Math.sin(angle) * distance, mob.getY(), mob.getZ() + Math.cos(angle) * distance, 1.4);
            }
            return true;
        }
    }

    private static final class Flamebrand extends MobEffect {
        private static final int LAST = 2;
        private final float radius, damage;
        private final int sparks;

        Flamebrand(int color, float radius, float damage, int sparks) {
            super(MobEffectCategory.HARMFUL, color);
            this.radius = radius;
            this.damage = damage;
            this.sparks = sparks;
        }

        @Override
        public boolean shouldApplyEffectTickThisTick(int duration, int amplifier) {
            return amplifier >= LAST || duration % 8 == 0;
        }

        /** Devolver falso tira o efeito: a terceira marca se gasta na explosão. */
        @Override
        public boolean applyEffectTick(ServerLevel level, LivingEntity entity, int amplifier) {
            if (amplifier < LAST) {
                level.sendParticles(amplifier >= 1 ? FangParticles.ORANGE_SMOKE : ParticleTypes.SMOKE, entity.getX(), entity.getY(0.5), entity.getZ(), (amplifier + 1) * 6, 0.3, 0.4, 0.3, 0.01);
                return true;
            }
            UUID source = BRANDERS.remove(entity);
            for (LivingEntity target : level.getEntitiesOfClass(LivingEntity.class, entity.getBoundingBox().inflate(this.radius))) {
                if (target.distanceToSqr(entity) >= this.radius * this.radius || target.getUUID().equals(source)) continue;
                target.damageCooldownTime = 0;
                target.hurtServer(level, level.damageSources().magic(), this.damage);
                target.setRemainingFireTicks(100);
            }
            Vec3 center = entity.getBoundingBox().getCenter();
            level.sendParticles(FangParticles.FIRE_EXPLOSION, center.x, center.y, center.z, this.sparks, 1.0, 1.0, 1.0, 0.05);
            level.playSound(null, entity.getX(), entity.getY(), entity.getZ(), SoundEvents.GENERIC_EXPLODE.value(), SoundSource.PLAYERS, 2.5F, 0.9F + entity.getRandom().nextFloat() * 0.2F);
            return false;
        }
    }

    private static final class Frozen extends MobEffect {
        Frozen() {
            super(MobEffectCategory.HARMFUL, 10539007);
        }

        @Override
        public boolean shouldApplyEffectTickThisTick(int duration, int amplifier) {
            return true;
        }

        @Override
        public boolean applyEffectTick(ServerLevel level, LivingEntity entity, int amplifier) {
            entity.setDeltaMovement(0.0, Math.min(entity.getDeltaMovement().y, 0.0), 0.0);
            if (entity.tickCount % 4 == 0) {
                double rx = entity.getBbWidth() * 0.6;
                level.sendParticles(ParticleTypes.SNOWFLAKE, entity.getX(), entity.getY(0.5), entity.getZ(), 3, rx, entity.getBbHeight() * 0.5, rx, 0.03);
            }
            return !(entity instanceof ServerPlayer player) || !struggles(player, player.getLastClientInput().jump());
        }
    }

    /** Conta os pulos de quem está preso; no quarto, o gelo se parte. */
    public static boolean struggles(Player player, boolean jumping) {
        int[] state = JUMPS.computeIfAbsent(player, p -> new int[2]);
        boolean pressed = jumping && state[1] == 0;
        state[1] = jumping ? 1 : 0;
        return pressed && ++state[0] >= JUMPS_TO_BREAK_FREE;
    }
}
