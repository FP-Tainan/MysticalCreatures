package net.mysticalcreatures.item;

import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;

import org.jspecify.annotations.Nullable;

import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.Registry;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.ItemLore;
import net.minecraft.world.item.equipment.ArmorType;
import net.minecraft.world.item.equipment.EquipmentAsset;
import net.minecraft.world.item.equipment.EquipmentAssets;
import net.minecraft.world.attribute.EnvironmentAttributes;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.MoonPhase;
import net.minecraft.world.phys.Vec3;
import net.mysticalcreatures.Kind;
import net.mysticalcreatures.MysticalCreatures;
import net.mysticalcreatures.entity.Creature;

/**
 * Os itens-assinatura do Luminous Beasts. Os "de mão" (chifre, raiz, carvão, dente, pingente e chocalho) valem na mão
 * secundária, como no original; os capacetes, na cabeça. Os números são os padrões da configuração do original, que
 * aqui não tem configuração.
 */
public final class LuminousItems {
    public static Holder<MobEffect> UNIVERSAL_POISON;
    public static Item YETI_HORN, TREE_ENT_ROOT, MUMMY_WRAPS, BONE_RATTLE, MOLTEN_COAL, PUMPKIN_HELMET, SHELLMET, EXECUTIONER_COWL,
            GATOR_TOOTH, JUNGLE_PENDANT, DIRT_BALL;

    /** A areia e os arenitos em que o capacete de concha corre (os 21 do original). */
    public static final TagKey<Block> SHELLMET_SAND = TagKey.create(Registries.BLOCK, MysticalCreatures.id("shellmet_sand"));
    /** Os capacetes não têm conserto: a etiqueta fica vazia. */
    public static final TagKey<Item> NO_REPAIR = TagKey.create(Registries.ITEM, MysticalCreatures.id("no_repair"));
    /** Os sete biomas frios em que o chifre do yeti cura (os gelados de picos e o bosque nevado ficam de fora, como lá). */
    private static final Set<ResourceKey<Biome>> COLD_BIOMES = Set.of(Biomes.COLD_OCEAN, Biomes.SNOWY_SLOPES, Biomes.DEEP_COLD_OCEAN,
            Biomes.SNOWY_BEACH, Biomes.SNOWY_PLAINS, Biomes.SNOWY_TAIGA, Biomes.ICE_SPIKES);
    /** Ticks contados por quem segura o chifre ou o carvão (no original, um contador gravado no item a cada tick). */
    private static final Map<LivingEntity, int[]> COUNTERS = new WeakHashMap<>();

    public static ResourceKey<EquipmentAsset> MUMMY_WRAPS_ASSET = asset("mummy_wraps");
    public static ResourceKey<EquipmentAsset> PUMPKIN_HELMET_ASSET = asset("pumpkin_helmet");
    public static ResourceKey<EquipmentAsset> SHELLMET_ASSET = asset("shellmet");
    public static ResourceKey<EquipmentAsset> EXECUTIONER_COWL_ASSET = asset("executioner_cowl");

    private LuminousItems() {}

    public static void register() {
        UNIVERSAL_POISON = Registry.registerForHolder(BuiltInRegistries.MOB_EFFECT, ResourceKey.create(Registries.MOB_EFFECT,
                MysticalCreatures.id("universal_poison")), new UniversalPoison());

        YETI_HORN = signature("yeti_horn", "location", new Item.Properties().durability(300), LuminousItems::yetiHorn);
        TREE_ENT_ROOT = signature("tree_ent_root", "attack", new Item.Properties().durability(3000), null);
        MUMMY_WRAPS = signature("mummy_wraps", "wearable", helmet(15, 2, 0, 0.0F, 0.1F, MUMMY_WRAPS_ASSET), LuminousItems::mummyWraps);
        BONE_RATTLE = signature("bone_rattle", "one_use", new Item.Properties().stacksTo(1), null);
        MOLTEN_COAL = signature("molten_coal", "attack", new Item.Properties().durability(750).fireResistant(), LuminousItems::moltenCoal);
        PUMPKIN_HELMET = signature("pumpkin_helmet", "wearable", helmet(33, 3, 9, 2.0F, 0.0F, PUMPKIN_HELMET_ASSET), LuminousItems::pumpkinHelmet);
        SHELLMET = signature("shellmet", "wearable", helmet(15, 2, 0, 1.0F, 0.2F, SHELLMET_ASSET), LuminousItems::shellmet);
        EXECUTIONER_COWL = signature("executioner_cowl", "wearable", helmet(15, 2, 0, 0.0F, 0.0F, EXECUTIONER_COWL_ASSET), null);
        GATOR_TOOTH = signature("gator_tooth", "attack", new Item.Properties().durability(1500), null);
        JUNGLE_PENDANT = signature("jungle_pendant", "attack", new Item.Properties().durability(3000), null);
        // só o desenho da bola de terra do yeti do deserto; fica fora da aba criativa, como no original
        DIRT_BALL = ModItems.registerHidden("dirt_ball", Item::new, new Item.Properties().stacksTo(1));

        ServerLivingEntityEvents.ALLOW_DAMAGE.register(LuminousItems::onIncomingDamage);
        ServerLivingEntityEvents.AFTER_DEATH.register(LuminousItems::afterDeath);
        ServerLivingEntityEvents.ALLOW_DEATH.register(LuminousItems::boneRattle);
    }

    // ---------------------------------------------------------------- registro

    private static ResourceKey<EquipmentAsset> asset(String name) {
        return ResourceKey.create(EquipmentAssets.ROOT_ID, MysticalCreatures.id(name));
    }

    /** Capacete do original: durabilidade × 11, defesa, encantabilidade (0 = não encanta na mesa), resistência e repulsão; sem conserto. */
    private static Item.Properties helmet(int durability, int defense, int enchantment, float toughness, float knockback, ResourceKey<EquipmentAsset> asset) {
        return ModItems.armor(ArmorType.HELMET, durability, defense, enchantment, toughness, knockback, SoundEvents.ARMOR_EQUIP_GENERIC, asset);
    }

    private static Item signature(String id, String category, Item.Properties properties, @Nullable Ticker ticker) {
        // a descrição do original debaixo do nome: o tipo em dourado e o resto em amarelo
        properties.component(DataComponents.LORE, new ItemLore(List.of(Component.translatable("tooltip.mysticalcreatures.category." + category)
                .withStyle(ChatFormatting.GOLD).append(Component.literal(" - ").withStyle(ChatFormatting.YELLOW))
                .append(Component.translatable("tooltip.mysticalcreatures." + id).withStyle(ChatFormatting.YELLOW))
                .withStyle(style -> style.withItalic(false)))));
        return ModItems.register(id, p -> new SignatureItem(p, ticker), properties);
    }

    @FunctionalInterface
    interface Ticker {
        void tick(ItemStack stack, ServerLevel level, LivingEntity owner, EquipmentSlot slot);
    }

    /** Item de nome dourado (o "§6" do original) que age enquanto está na mão secundária ou na cabeça. */
    static final class SignatureItem extends Item {
        private final @Nullable Ticker ticker;

        SignatureItem(Item.Properties properties, @Nullable Ticker ticker) {
            super(properties);
            this.ticker = ticker;
        }

        @Override
        public Component getName(ItemStack stack) {
            return super.getName(stack).copy().withStyle(ChatFormatting.GOLD);
        }

        @Override
        public void inventoryTick(ItemStack stack, ServerLevel level, Entity owner, @Nullable EquipmentSlot slot) {
            if (this.ticker != null && slot != null && owner instanceof LivingEntity living) this.ticker.tick(stack, level, living, slot);
        }
    }

    // ---------------------------------------------------------------- na mão secundária

    /** Nos sete biomas frios, com menos de 20 de vida: a cada 10 s, +2 de vida e 1 de desgaste. */
    private static void yetiHorn(ItemStack stack, ServerLevel level, LivingEntity owner, EquipmentSlot slot) {
        if (slot != EquipmentSlot.OFFHAND || owner.getHealth() >= 20.0F) return;
        if (owner instanceof Player player && player.isCreative()) return;
        if (!level.getBiome(owner.blockPosition()).is(COLD_BIOMES::contains)) return;
        int[] counter = COUNTERS.computeIfAbsent(owner, o -> new int[2]);
        if (++counter[0] < 200) return;
        counter[0] = 0;
        stack.hurtAndBreak(1, owner, EquipmentSlot.OFFHAND);
        owner.setHealth(owner.getHealth() + 2.0F);
        level.sendParticles(ParticleTypes.SNOWFLAKE, owner.getX(), owner.getY() + 0.5, owner.getZ(), 20, 0.1, 0.1, 0.1, 0.05);
    }

    /** Pegando fogo: Força I enquanto o fogo durar, e 1 de desgaste a cada 3 s de fogo. */
    private static void moltenCoal(ItemStack stack, ServerLevel level, LivingEntity owner, EquipmentSlot slot) {
        if (slot != EquipmentSlot.OFFHAND || owner.getRemainingFireTicks() <= 0) return;
        owner.addEffect(new MobEffectInstance(MobEffects.STRENGTH, owner.getRemainingFireTicks(), 0));
        int[] counter = COUNTERS.computeIfAbsent(owner, o -> new int[2]);
        if (++counter[1] < 60) return;
        counter[1] = 0;
        stack.hurtAndBreak(1, owner, EquipmentSlot.OFFHAND);
    }

    /** A raiz (20%: Lentidão I por 4 s) e o dente (10%: veneno universal por 5 s) na mão secundária de quem bate. */
    private static boolean onIncomingDamage(LivingEntity target, DamageSource source, float amount) {
        if (!(target.level() instanceof ServerLevel level) || !(source.getEntity() instanceof LivingEntity attacker) || attacker == target) return true;
        ItemStack offhand = attacker.getOffhandItem();
        if (offhand.is(TREE_ENT_ROOT) && attacker.getRandom().nextFloat() < 0.2F) {
            SoundEvents.MANGROVE_ROOTS.placeSound().ifPresent(s -> level.playSound(null, target.getX(), target.getY(), target.getZ(), s, SoundSource.MASTER, 1.0F, 1.0F));
            target.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 80, 0), attacker);
            offhand.hurtAndBreak(1, attacker, EquipmentSlot.OFFHAND);
        } else if (offhand.is(GATOR_TOOTH) && attacker.getRandom().nextFloat() < 0.1F) {
            level.playSound(null, target.getX(), target.getY(), target.getZ(), SoundEvents.BUBBLE_COLUMN_WHIRLPOOL_AMBIENT, SoundSource.MASTER, 1.0F, 1.0F);
            // o veneno do dente não aparece na tela, como no original
            target.addEffect(new MobEffectInstance(UNIVERSAL_POISON, 100, 0, false, true, false), attacker);
            offhand.hurtAndBreak(1, attacker, EquipmentSlot.OFFHAND);
        }
        return true;
    }

    /** O pingente (40%: Resistência I por 6 s, sem partículas) e o capuz do executor (Força I por 2 s) a cada abate. */
    private static void afterDeath(LivingEntity victim, DamageSource source) {
        if (!(victim.level() instanceof ServerLevel level) || !(source.getEntity() instanceof LivingEntity killer) || killer == victim) return;
        ItemStack offhand = killer.getOffhandItem();
        if (offhand.is(JUNGLE_PENDANT) && killer.getRandom().nextFloat() < 0.4F) {
            level.playSound(null, victim.getX(), victim.getY(), victim.getZ(), SoundEvents.SKELETON_AMBIENT, SoundSource.MASTER, 1.0F, 1.0F);
            killer.addEffect(new MobEffectInstance(MobEffects.RESISTANCE, 120, 0, false, false));
            offhand.hurtAndBreak(1, killer, EquipmentSlot.OFFHAND);
        }
        if (killer instanceof Player && killer.getItemBySlot(EquipmentSlot.HEAD).is(EXECUTIONER_COWL)) {
            killer.addEffect(new MobEffectInstance(MobEffects.STRENGTH, 40, 0, true, true));
        }
    }

    /**
     * O chocalho de osso, como um totem: quem morre com ele na mão volta com 8 de vida e ganha uma Sombra domada por
     * 300 s. Não salva de {@code /kill} nem do vazio (o original salvava), e a Sombra é só a dele (o original domava
     * também as de outros jogadores por perto).
     */
    private static boolean boneRattle(LivingEntity entity, DamageSource source, float amount) {
        if (source.is(DamageTypeTags.BYPASSES_INVULNERABILITY) || !(entity.level() instanceof ServerLevel level)) return true;
        for (InteractionHand hand : InteractionHand.values()) {
            ItemStack stack = entity.getItemInHand(hand);
            if (!stack.is(BONE_RATTLE)) continue;
            stack.shrink(1);
            level.sendParticles(ParticleTypes.SMOKE, entity.getX(), entity.getY(), entity.getZ(), 25, 1.0, 1.0, 1.0, 0.0);
            level.playSound(null, entity, SoundEvents.WITHER_SKELETON_AMBIENT, SoundSource.NEUTRAL, 1.0F, 1.0F);
            entity.setHealth(8.0F);
            summonShadow(level, entity);
            return false;
        }
        return true;
    }

    /** A Sombra domada: 30 de vida, segue e defende o dono, some depois de 300 s. */
    public static @Nullable Creature summonShadow(ServerLevel level, LivingEntity owner) {
        Creature shadow = Kind.byId("shadow").type().create(level, EntitySpawnReason.MOB_SUMMONED);
        if (shadow == null) return null;
        shadow.snapTo(owner.getX(), owner.getY() + 1.0, owner.getZ(), owner.getYRot(), 0.0F);
        shadow.setDeltaMovement(Vec3.ZERO);
        shadow.getAttribute(Attributes.MAX_HEALTH).setBaseValue(30.0);
        shadow.setHealth(30.0F);
        if (owner instanceof Player player) shadow.tame(player);
        else shadow.setOwner(owner);
        shadow.setLifeLeft(6000);
        level.addFreshEntity(shadow);
        level.sendParticles(ParticleTypes.SOUL, owner.getX(), owner.getY(), owner.getZ(), 12, 1.0, 1.0, 1.0, 0.0);
        return shadow;
    }

    // ---------------------------------------------------------------- na cabeça

    /** As faixas de múmia fazem o que a descrição promete: quem as usa fica sem Veneno e sem Fraqueza. */
    private static void mummyWraps(ItemStack stack, ServerLevel level, LivingEntity owner, EquipmentSlot slot) {
        if (slot != EquipmentSlot.HEAD) return;
        owner.removeEffect(MobEffects.POISON);
        owner.removeEffect(MobEffects.WEAKNESS);
    }

    /** Força I no dia inteiro de lua cheia (o original não olha se é noite). */
    private static void pumpkinHelmet(ItemStack stack, ServerLevel level, LivingEntity owner, EquipmentSlot slot) {
        if (slot != EquipmentSlot.HEAD || !(owner instanceof Player)) return;
        if (level.environmentAttributes().getValue(EnvironmentAttributes.MOON_PHASE, owner.position()) != MoonPhase.FULL_MOON) return;
        owner.addEffect(new MobEffectInstance(MobEffects.STRENGTH, 40, 0));
    }

    /** Correndo na areia ou no arenito: Velocidade II (o original soma um nível a mais que nos outros itens). */
    private static void shellmet(ItemStack stack, ServerLevel level, LivingEntity owner, EquipmentSlot slot) {
        if (slot != EquipmentSlot.HEAD || !(owner instanceof Player)) return;
        if (!level.getBlockState(BlockPos.containing(owner.getX(), owner.getY() - 0.1, owner.getZ())).is(SHELLMET_SAND)) return;
        owner.addEffect(new MobEffectInstance(MobEffects.SPEED, 20, 1, false, false));
    }

    // ---------------------------------------------------------------- veneno universal

    /** O veneno do dente: 1 de dano a cada 30 ticks (15 no nível II), pega em mortos-vivos e mata. */
    static final class UniversalPoison extends MobEffect {
        UniversalPoison() {
            super(MobEffectCategory.HARMFUL, 0x76DB4C);
        }

        @Override
        public boolean applyEffectTick(ServerLevel level, LivingEntity mob, int amplification) {
            mob.hurtServer(level, mob.damageSources().generic(), 1.0F);
            return true;
        }

        @Override
        public boolean shouldApplyEffectTickThisTick(int tickCount, int amplification) {
            int interval = 30 >> amplification;
            return interval <= 0 || tickCount % interval == 0;
        }
    }
}
