package net.mysticalcreatures.item;

import java.util.EnumMap;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.function.Predicate;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.core.Position;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.stats.Stats;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.entity.projectile.arrow.AbstractArrow;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.item.ArrowItem;
import net.minecraft.world.item.BowItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ToolMaterial;
import net.minecraft.world.item.component.Consumables;
import net.minecraft.world.item.component.UseCooldown;
import net.minecraft.world.item.consume_effects.ApplyStatusEffectsConsumeEffect;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.mysticalcreatures.Kind;
import net.mysticalcreatures.MysticalCreatures;
import net.mysticalcreatures.entity.Creature;
import net.mysticalcreatures.entity.mowz.FoliaathBaby;
import net.mysticalcreatures.entity.mowz.MowzEntities;
import net.mysticalcreatures.entity.mowz.MowzEffects;
import net.mysticalcreatures.entity.mowz.NagaDart;
import net.mysticalcreatures.entity.mowz.Puff;
import org.jspecify.annotations.Nullable;

/** O que soltam os bichos soltos do Mowzie's Mobs (a Foliata, o Grutáceo, o Lanterno, a Naga, o Rochedo e a Elokosa), e o que se faz disso. */
public final class WildItems {
    public static Item FOLIAATH_SEED, CAPTURED_GROTTOL, GLOWING_JELLY, NAGA_FANG, NAGA_FANG_DAGGER, NAGA_DART, UMVUTHANA_BLOWGUN, BLUFF_ROD;
    /** As patas da Elokosa, na ordem de {@link Moon}. */
    public static final Map<Moon, Item> PAWS = new EnumMap<>(Moon.class);

    private WildItems() {}

    static void register() {
        FOLIAATH_SEED = MowzItems.register("foliaath_seed", Seed::new, lore("foliaath_seed_plant", "foliaath_seed_hunger", "foliaath_seed_meat", "foliaath_seed_grown"));
        CAPTURED_GROTTOL = MowzItems.register("captured_grottol", CapturedGrottol::new, new Item.Properties().stacksTo(1));
        GLOWING_JELLY = MowzItems.register("glowing_jelly", Item::new, lore("glowing_jelly").food(new FoodProperties.Builder().nutrition(1).saturationModifier(0.1F).build(),
                Consumables.defaultFood().onConsume(new ApplyStatusEffectsConsumeEffect(new MobEffectInstance(MobEffects.NIGHT_VISION, 1200, 0), 1.0F)).build()));
        NAGA_FANG = MowzItems.register("naga_fang", Item::new, lore("naga_fang"));
        // 3 de dano e 2 golpes por segundo, com a resistência da pedra
        NAGA_FANG_DAGGER = MowzItems.register("naga_fang_dagger", Dagger::new, lore("poisons_targets", "naga_fang_dagger").hoe(ToolMaterial.STONE, 1.0F, -2.0F).repairable(NAGA_FANG));
        NAGA_DART = MowzItems.register("naga_dart", Dart::new, lore("naga_dart", "poisons_targets"));
        UMVUTHANA_BLOWGUN = MowzItems.register("umvuthana_blowgun", Blowgun::new, lore("umvuthana_blowgun_fast", "umvuthana_blowgun_short", "umvuthana_blowgun_darts").durability(300));
        BLUFF_ROD = MowzItems.register("bluff_rod", Item::new, lore("bluff_rod"));
        for (Moon moon : Moon.values()) {
            String id = "elokosa_paw_" + moon.id();
            Item.Properties props = moon == Moon.CRESCENT ? lore(id, "fragility") : moon == Moon.NEW ? lore(id, "eclipse", "eclipse_ends") : lore(id);
            // uma fechada fecha todas
            PAWS.put(moon, MowzItems.register(id, item -> new Paw(item, moon), props.durability(3).component(DataComponents.USE_COOLDOWN, new UseCooldown(90.0F, Optional.of(MysticalCreatures.id("elokosa_paw"))))));
        }
    }

    private static Item.Properties lore(String... keys) {
        return new Item.Properties().component(DataComponents.LORE, DwarfItems.lore(keys));
    }

    /** A lua de cada pata. */
    public enum Moon {
        FULL, GIBBOUS, HALF, CRESCENT, NEW;

        public String id() {
            return this.name().toLowerCase(Locale.ROOT);
        }

        public Holder<MobEffect> effect() {
            return switch (this) {
                case FULL -> MobEffects.WEAKNESS;
                case GIBBOUS -> MobEffects.SLOWNESS;
                case HALF -> MobEffects.MINING_FATIGUE;
                case CRESCENT -> MowzEffects.FRAGILITY;
                case NEW -> MowzEffects.ECLIPSED;
            };
        }
    }

    /** A pata que se fecha: todo ser vivo a dez blocos, menos quem a usa, leva meio minuto do efeito da lua dela. */
    public static class Paw extends Item {
        public static final int COOLDOWN = 1800, EFFECT = 600;
        private static final int VIOLET = 0xA572F2;
        private final Moon moon;

        public Paw(Properties properties, Moon moon) {
            super(properties);
            this.moon = moon;
        }

        @Override
        public InteractionResult use(Level level, Player player, InteractionHand hand) {
            ItemStack stack = player.getItemInHand(hand);
            if (level instanceof ServerLevel server) {
                SoundEvent sound = MysticalCreatures.sound("mowz.elokosa.paw");
                if (sound != null) level.playSound(null, player.getX(), player.getY(), player.getZ(), sound, SoundSource.PLAYERS, 1.0F, 1.15F - 0.06F * this.moon.ordinal());
                this.show(server, player);
                for (LivingEntity one : level.getEntitiesOfClass(LivingEntity.class, player.getBoundingBox().inflate(10.0), one -> one != player && one.isAlive() && !one.isSpectator() && one.distanceTo(player) <= 10.0F)) {
                    one.addEffect(new MobEffectInstance(this.moon.effect(), EFFECT), player);
                    this.mark(server, one);
                }
            }
            player.getCooldowns().addCooldown(stack, COOLDOWN);
            stack.hurtAndBreak(1, player, hand);
            return InteractionResult.SUCCESS;
        }

        private void show(ServerLevel level, Player player) {
            double x = player.getX(), y = player.getY(0.5), z = player.getZ(), top = player.getY() + player.getBbHeight() + 0.65;
            level.sendParticles(Puff.of(Puff.Sprite.BURST_MESSY, 0xB28CFC, 0.0, 13.0, 20).onGround(), x, y, z, 0, 0.0, 0.0, 0.0, 0.0);
            level.sendParticles(Puff.of(Puff.Sprite.RING_BIG, 0xD8A5FC, 0.0, 10.0, 15).onGround(), x, y, z, 0, 0.0, 0.0, 0.0, 0.0);
            level.sendParticles(Puff.of(Puff.Sprite.GLOW, VIOLET, 0.0, 13.0, 20).alpha(0.6), x, y, z, 0, 0.0, 0.0, 0.0, 0.0);
            Puff.Sprite face = Puff.Sprite.valueOf("MOON_" + this.moon.name());
            level.sendParticles(Puff.of(Puff.Sprite.GLOW, 0x6693FF, 1.2, 0.4, 25).alpha(0.3), x, top, z, 0, 0.0, 0.0, 0.0, 0.0);
            level.sendParticles(Puff.of(face, 0xFFFFFF, 1.4, 0.5, 25), x, top, z, 0, 0.0, 0.0, 0.0, 0.0);
            level.sendParticles(Puff.of(Puff.Sprite.PIXEL, 0xD8A5FC, 0.2, 0.0, 15), x, top, z, 60, 0.3, 0.3, 0.3, 0.15);
        }

        private void mark(ServerLevel level, LivingEntity one) {
            level.sendParticles(Puff.of(Puff.Sprite.PIXEL, 0xD8A5FC, 0.2, 0.0, 15), one.getX(), one.getY(0.5), one.getZ(), 30, one.getBbWidth() / 2.0, one.getBbHeight() / 3.0, one.getBbWidth() / 2.0, 0.05);
            level.sendParticles(Puff.of(Puff.Sprite.BURST_OUT, VIOLET, 0.0, 1.4, 18), one.getX(), one.getY(0.5), one.getZ(), 0, 0.0, 0.0, 0.0, 0.0);
        }
    }

    /** Planta um broto de Foliata onde ele possa crescer. */
    public static class Seed extends Item {
        public Seed(Properties properties) {
            super(properties);
        }

        @Override
        public InteractionResult useOn(UseOnContext context) {
            BlockPos pos = context.getClickedPos();
            if (!(context.getLevel() instanceof ServerLevel level)) return InteractionResult.SUCCESS;
            FoliaathBaby baby = MowzEntities.BABY_FOLIAATH.create(level, EntitySpawnReason.SPAWN_ITEM_USE);
            if (baby == null) return InteractionResult.FAIL;
            baby.snapTo(pos.getX() + 0.5, pos.getY() + 1.0, pos.getZ() + 0.5, 0.0F, 0.0F);
            if (!baby.canGrowHere()) return InteractionResult.PASS;
            level.addFreshEntity(baby);
            context.getItemInHand().consume(1, context.getPlayer());
            return InteractionResult.SUCCESS_SERVER;
        }
    }

    /** Solta de volta o Grutáceo que foi pego com toque suave. */
    public static class CapturedGrottol extends Item {
        public CapturedGrottol(Properties properties) {
            super(properties);
        }

        @Override
        public InteractionResult useOn(UseOnContext context) {
            if (context.getClickedFace() == Direction.DOWN) return InteractionResult.FAIL;
            if (!(context.getLevel() instanceof ServerLevel level)) return InteractionResult.SUCCESS;
            BlockPos pos = context.getClickedPos().relative(context.getClickedFace());
            ItemStack stack = context.getItemInHand();
            Player player = context.getPlayer();
            Creature grottol = Kind.byId("grottol").type().spawn(level, stack, player, pos, EntitySpawnReason.MOB_SUMMONED, false, false);
            if (grottol == null) return InteractionResult.FAIL;
            float yaw = player == null ? 0.0F : player.getYRot() + 180.0F;
            grottol.snapTo(grottol.getX(), grottol.getY(), grottol.getZ(), yaw, 0.0F);
            grottol.yBodyRot = grottol.yHeadRot = yaw;
            grottol.setPersistenceRequired();
            stack.consume(1, player);
            return InteractionResult.SUCCESS_SERVER;
        }
    }

    /** Envenena, e pelas costas o golpe carregado vale por dois. */
    public static class Dagger extends Item {
        public Dagger(Properties properties) {
            super(properties);
        }

        @Override
        public void hurtEnemy(ItemStack stack, LivingEntity target, LivingEntity attacker) {
            super.hurtEnemy(stack, target, attacker);
            target.addEffect(new MobEffectInstance(MobEffects.POISON, 40, 3, false, true), attacker);
        }

        @Override
        public float getAttackDamageBonus(Entity victim, float damage, DamageSource source) {
            if (!(source.getEntity() instanceof LivingEntity attacker) || !(victim instanceof LivingEntity target)) return 0.0F;
            // o golpe só chega inteiro aqui com a barra cheia
            if (damage < attacker.getAttributeValue(Attributes.ATTACK_DAMAGE) * 0.99 || !behind(attacker, target)) return 0.0F;
            SoundEvent sound = MysticalCreatures.sound("mowz.naga.acidhit");
            if (sound != null) target.level().playSound(null, target.getX(), target.getY(), target.getZ(), sound, target.getSoundSource(), 1.0F, 1.2F);
            if (target.level() instanceof ServerLevel level) level.sendParticles(ParticleTypes.CRIT, target.getX(), target.getY(0.5), target.getZ(), 12, target.getBbWidth() / 3.0F, 0.3, target.getBbWidth() / 3.0F, 0.2);
            return damage;
        }

        private static boolean behind(LivingEntity attacker, LivingEntity target) {
            Vec3 look = target.getLookAngle().multiply(1.0, 0.0, 1.0).normalize();
            return look.dot(target.position().subtract(attacker.position()).multiply(1.0, 0.0, 1.0).normalize()) > 0.7;
        }
    }

    public static class Dart extends ArrowItem {
        public Dart(Properties properties) {
            super(properties);
        }

        @Override
        public AbstractArrow createArrow(Level level, ItemStack stack, LivingEntity owner, @Nullable ItemStack weapon) {
            return new NagaDart(owner, stack.copyWithCount(1), weapon);
        }

        @Override
        public Projectile asProjectile(Level level, Position position, ItemStack stack, Direction direction) {
            return new NagaDart(level, position.x(), position.y(), position.z(), stack.copyWithCount(1));
        }
    }

    /** Um arco que carrega em um quarto de segundo e só atira os dardos de presa de naga. */
    public static class Blowgun extends BowItem {
        public Blowgun(Properties properties) {
            super(properties);
        }

        @Override
        public Predicate<ItemStack> getAllSupportedProjectiles() {
            return stack -> stack.is(NAGA_DART);
        }

        public static float power(int held) {
            float power = held / 5.0F;
            return Math.min((power * power + power * 2.0F) / 3.0F, 1.0F);
        }

        @Override
        public boolean releaseUsing(ItemStack stack, Level level, LivingEntity user, int remaining) {
            if (!(user instanceof Player player)) return false;
            ItemStack darts = player.getProjectile(stack);
            float power = power(this.getUseDuration(stack, user) - remaining);
            if (darts.isEmpty() || power < 0.1F) return false;
            var fired = draw(stack, darts.is(NAGA_DART) ? darts : new ItemStack(NAGA_DART), player);
            if (level instanceof ServerLevel server && !fired.isEmpty()) this.shoot(server, player, player.getUsedItemHand(), stack, fired, power * 3.0F, 1.0F, power == 1.0F, null);
            SoundEvent sound = MysticalCreatures.sound("mowz.umvuthana.blowdart");
            if (sound != null) level.playSound(null, player.getX(), player.getY(), player.getZ(), sound, SoundSource.PLAYERS, 1.0F, 1.0F / (level.getRandom().nextFloat() * 0.4F + 1.2F) + power * 0.5F);
            player.awardStat(Stats.ITEM_USED.get(this));
            return true;
        }
    }
}
