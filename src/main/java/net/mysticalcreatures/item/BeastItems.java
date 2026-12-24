package net.mysticalcreatures.item;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import net.fabricmc.fabric.api.loot.v3.LootTableEvents;
import net.minecraft.ChatFormatting;
import net.minecraft.core.Direction;
import net.minecraft.core.Position;
import net.minecraft.core.Registry;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.stats.Stats;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemUseAnimation;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.ProjectileItem;
import net.minecraft.world.item.ToolMaterial;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.Consumables;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.item.consume_effects.ApplyStatusEffectsConsumeEffect;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.item.equipment.ArmorType;
import net.minecraft.world.item.equipment.EquipmentAsset;
import net.minecraft.world.item.equipment.EquipmentAssets;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.loot.BuiltInLootTables;
import net.minecraft.world.level.storage.loot.LootPool;
import net.minecraft.world.level.storage.loot.entries.LootItem;
import net.minecraft.world.level.storage.loot.predicates.LootItemRandomChanceCondition;
import net.minecraft.world.phys.Vec3;
import net.mysticalcreatures.Kind;
import net.mysticalcreatures.MysticalCreatures;
import net.mysticalcreatures.entity.ice.Cockatrice;
import net.mysticalcreatures.entity.ice.DeathWorm;
import net.mysticalcreatures.entity.ice.Gaze;
import net.mysticalcreatures.entity.ice.IceMount;
import net.mysticalcreatures.entity.ice.SeaSerpent;
import net.mysticalcreatures.entity.ice.Stone;
import net.mysticalcreatures.entity.ice.StoneStatue;
import net.mysticalcreatures.entity.ice.ThrownEgg;
import net.mysticalcreatures.entity.ice.Troll;

/** Os itens das outras criaturas do Ice and Fire (fatia 22): o que soltam, o que as amansa e o que protege delas. */
public final class BeastItems {
    /** Os couros do troll, na ordem das raças dele. */
    public static final List<Item> TROLL_LEATHERS = new java.util.ArrayList<>();
    public static final Map<Troll.Weapon, Item> TROLL_WEAPONS = new EnumMap<>(Troll.Weapon.class);
    public static Item TROLL_TUSK, SAPPHIRE_GEM, ECTOPLASM, GHOST_INGOT, PIXIE_DUST, PIXIE_WINGS, WITHERBONE, COCKATRICE_EYE, ROTTEN_EGG, STONE_STATUE, BLINDFOLD, EARPLUGS, GORGON_HEAD, SIREN_TEAR, STYMPHALIAN_FEATHER, CYCLOPS_EYE, DEATHWORM_TONGUE, DEATHWORM_EGG, GIANT_DEATHWORM_EGG, HYDRA_FANG, HYDRA_HEART, SERPENT_FANG;
    /** As placas do verme e as escamas da serpente, na ordem das cores de cada um. */
    public static final List<Item> DEATHWORM_CHITINS = new java.util.ArrayList<>(), SERPENT_SCALES = new java.util.ArrayList<>();
    /** Quem está na estátua, e o tamanho dela. */
    public static DataComponentType<Captive> CAPTIVE;
    /** Uma em tantas botadas, a galinha bota também um ovo podre. */
    private static final int ROTTEN = 31;

    private BeastItems() {}

    public record Captive(CompoundTag data, float width, float height) {
        public static final Codec<Captive> CODEC = RecordCodecBuilder.create(i -> i.group(CompoundTag.CODEC.fieldOf("data").forGetter(Captive::data), Codec.FLOAT.fieldOf("width").forGetter(Captive::width),
                Codec.FLOAT.fieldOf("height").forGetter(Captive::height)).apply(i, Captive::new));
        public static final StreamCodec<RegistryFriendlyByteBuf, Captive> STREAM_CODEC = StreamCodec.composite(ByteBufCodecs.COMPOUND_TAG, Captive::data, ByteBufCodecs.FLOAT, Captive::width, ByteBufCodecs.FLOAT, Captive::height, Captive::new);
    }

    private static Item plain(String id) {
        return IceItems.register(id, Item::new, new Item.Properties());
    }

    static void register() {
        CAPTIVE = Registry.register(BuiltInRegistries.DATA_COMPONENT_TYPE, MysticalCreatures.id("captive"), DataComponentType.<Captive>builder().persistent(Captive.CODEC).networkSynchronized(Captive.STREAM_CODEC).build());
        for (String breed : Troll.BREEDS) TROLL_LEATHERS.add(plain("troll_leather_" + breed));
        TROLL_TUSK = plain("troll_tusk");
        SAPPHIRE_GEM = plain("sapphire_gem");
        // pesadas: só o golpe inteiro conta
        ToolMaterial heavy = new ToolMaterial(BlockTags.INCORRECT_FOR_IRON_TOOL, 300, 1.0F, 10.0F, 1, IceTags.TROLL_WEAPON_REPAIR);
        for (Troll.Weapon weapon : Troll.Weapon.values()) {
            TROLL_WEAPONS.put(weapon, IceItems.register(weapon.id, Item::new, lore(new Item.Properties().sword(heavy, 15.0F, -3.5F).component(DataComponents.MINIMUM_ATTACK_CHARGE, 0.95F), "legendary_weapon")));
        }
        ECTOPLASM = plain("ectoplasm");
        GHOST_INGOT = plain("ghost_ingot");
        PIXIE_DUST = IceItems.register("pixie_dust", Item::new, new Item.Properties().food(new FoodProperties(1, 0.3F, true), Consumables.defaultFood()
                .onConsume(new ApplyStatusEffectsConsumeEffect(List.of(new MobEffectInstance(MobEffects.LEVITATION, 100, 1), new MobEffectInstance(MobEffects.GLOWING, 100, 1)), 1.0F)).build()));
        PIXIE_WINGS = plain("pixie_wings");
        WITHERBONE = plain("witherbone");
        COCKATRICE_EYE = plain("cockatrice_eye");
        ROTTEN_EGG = IceItems.register("rotten_egg", properties -> new Egg(BeastItems::hatchCockatrice, properties), new Item.Properties());
        STONE_STATUE = IceItems.register("stone_statue", Statue::new, new Item.Properties().stacksTo(1));
        BLINDFOLD = IceItems.register("blindfold", Blindfold::new, helmet("blindfold").repairable(Items.STRING));
        EARPLUGS = IceItems.register("earplugs", Item::new, helmet("earplugs").repairable(Items.OAK_BUTTON));
        GORGON_HEAD = IceItems.register("gorgon_head", GorgonHead::new, lore(new Item.Properties().stacksTo(1), "gorgon_head"));
        SIREN_TEAR = plain("siren_tear");
        STYMPHALIAN_FEATHER = plain("stymphalian_bird_feather");
        CYCLOPS_EYE = IceItems.register("cyclops_eye", CyclopsEye::new, lore(new Item.Properties().durability(500), "cyclops_eye"));
        for (String color : DeathWorm.COLORS) DEATHWORM_CHITINS.add(plain("deathworm_chitin_" + color));
        DEATHWORM_TONGUE = plain("deathworm_tongue");
        DEATHWORM_EGG = IceItems.register("deathworm_egg", properties -> new Egg((level, egg) -> hatchWorm(level, egg, 1.0F), properties), new Item.Properties().stacksTo(1));
        GIANT_DEATHWORM_EGG = IceItems.register("deathworm_egg_giant", properties -> new Egg((level, egg) -> hatchWorm(level, egg, 4.0F), properties), new Item.Properties().stacksTo(1));
        HYDRA_FANG = plain("hydra_fang");
        HYDRA_HEART = IceItems.register("hydra_heart", HydraHeart::new, lore(new Item.Properties().stacksTo(1), "hydra_heart"));
        for (String color : SeaSerpent.COLORS) SERPENT_SCALES.add(plain("sea_serpent_scales_" + color));
        SERPENT_FANG = plain("sea_serpent_fang");
        LootTableEvents.MODIFY.register((key, table, source, registries) -> {
            if (key.equals(BuiltInLootTables.CHICKEN_LAY)) table.withPool(LootPool.lootPool().when(LootItemRandomChanceCondition.randomChance(1.0F / ROTTEN)).add(LootItem.lootTableItem(ROTTEN_EGG)));
        });
    }

    private static Item.Properties lore(Item.Properties properties, String key) {
        return properties.component(DataComponents.LORE, new net.minecraft.world.item.component.ItemLore(List.of(Component.translatable("tooltip.mysticalcreatures." + key).withStyle(style -> style.withColor(ChatFormatting.GRAY).withItalic(false)))));
    }

    private static Item.Properties helmet(String id) {
        ResourceKey<EquipmentAsset> asset = ResourceKey.create(EquipmentAssets.ROOT_ID, MysticalCreatures.id(id));
        return ModItems.armor(ArmorType.HELMET, 5, 1, 10, 0.0F, 0.0F, SoundEvents.ARMOR_EQUIP_LEATHER, asset);
    }

    /** A estátua de quem virou pedra. */
    public static ItemStack statue(CompoundTag data, float width, float height) {
        ItemStack stack = new ItemStack(STONE_STATUE);
        stack.set(CAPTIVE, new Captive(data, width, height));
        return stack;
    }

    /** Um em quatro choca, e um em trinta e dois desses traz quatro de uma vez. */
    private static void hatchCockatrice(ServerLevel level, ThrownEgg egg) {
        if (level.getRandom().nextInt(4) != 0) return;
        for (int left = level.getRandom().nextInt(32) == 0 ? 4 : 1; left > 0; left--) {
            if (!(Kind.byId("cockatrice").type().create(level, EntitySpawnReason.TRIGGERED) instanceof Cockatrice chick)) return;
            chick.snapTo(egg.getX(), egg.getY(), egg.getZ(), egg.getYRot(), 0.0F);
            chick.setAge(-IceMount.CHILDHOOD);
            chick.setHen(level.getRandom().nextBoolean());
            if (egg.getOwner() instanceof Player player) chick.tame(player);
            level.addFreshEntity(chick);
        }
    }

    /** O verme que nasce do ovo é de quem o arremessou, e cresce ali mesmo. */
    private static void hatchWorm(ServerLevel level, ThrownEgg egg, float size) {
        if (!(Kind.byId("death_worm").type().create(level, EntitySpawnReason.TRIGGERED) instanceof DeathWorm worm)) return;
        worm.snapTo(egg.getX(), egg.getY(), egg.getZ(), egg.getYRot(), 0.0F);
        worm.setVariant(level.getRandom().nextInt(DeathWorm.COLORS.size()));
        worm.grow(DeathWorm.birthSize(level.getRandom()) * size, 1);
        if (egg.getOwner() instanceof Player player) worm.tame(player);
        worm.setHome(worm.position());
        level.addFreshEntity(worm);
    }

    /** O que sai de um ovo arremessado. */
    @FunctionalInterface
    public interface Hatching {
        void hatch(ServerLevel level, ThrownEgg egg);
    }

    /** Um ovo de arremessar. */
    public static class Egg extends Item implements ProjectileItem {
        private final Hatching hatching;

        Egg(Hatching hatching, Properties properties) {
            super(properties);
            this.hatching = hatching;
        }

        public void hatch(ServerLevel level, ThrownEgg egg) {
            this.hatching.hatch(level, egg);
        }

        @Override
        public InteractionResult use(Level level, Player player, InteractionHand hand) {
            ItemStack stack = player.getItemInHand(hand);
            level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.EGG_THROW, SoundSource.PLAYERS, 0.5F, 0.4F / (level.getRandom().nextFloat() * 0.4F + 0.8F));
            if (level instanceof ServerLevel server) Projectile.spawnProjectileFromRotation(ThrownEgg::new, server, stack, player, 0.0F, 1.5F, 1.0F);
            player.awardStat(Stats.ITEM_USED.get(this));
            stack.consume(1, player);
            return InteractionResult.SUCCESS;
        }

        @Override
        public Projectile asProjectile(Level level, Position position, ItemStack stack, Direction direction) {
            return new ThrownEgg(level, position.x(), position.y(), position.z(), stack);
        }
    }

    /** Quem a usa não vê nada, e nada que mata com o olhar o alcança. */
    private static final class Blindfold extends Item {
        Blindfold(Properties properties) {
            super(properties);
        }

        @Override
        public void inventoryTick(ItemStack stack, ServerLevel level, Entity owner, @org.jspecify.annotations.Nullable EquipmentSlot slot) {
            if (slot == EquipmentSlot.HEAD && owner instanceof LivingEntity body) body.addEffect(new MobEffectInstance(MobEffects.BLINDNESS, 50, 0, false, false));
        }
    }

    /** Na mão, enfraquece os monstros em volta, e vai se gastando enquanto há algum. */
    private static final class CyclopsEye extends Item {
        CyclopsEye(Properties properties) {
            super(properties);
        }

        @Override
        public void inventoryTick(ItemStack stack, ServerLevel level, Entity owner, @org.jspecify.annotations.Nullable EquipmentSlot slot) {
            if (slot != EquipmentSlot.MAINHAND && slot != EquipmentSlot.OFFHAND || !(owner instanceof LivingEntity body)) return;
            List<Mob> foes = level.getEntitiesOfClass(Mob.class, body.getBoundingBox().inflate(15.0), foe -> foe != body && foe.isAlive() && foe instanceof Enemy && !foe.isAlliedTo(body));
            for (Mob foe : foes) foe.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 10, 1), body);
            if (!foes.isEmpty() && body.tickCount % 120 == 0) stack.hurtAndBreak(1, body, slot);
        }
    }

    /** Na barra de atalhos, cura quem o carrega, tanto mais depressa quanto menos vida resta. */
    private static final class HydraHeart extends Item {
        HydraHeart(Properties properties) {
            super(properties);
        }

        @Override
        public void inventoryTick(ItemStack stack, ServerLevel level, Entity owner, @org.jspecify.annotations.Nullable EquipmentSlot slot) {
            if (!(owner instanceof Player player) || player.getHealth() >= player.getMaxHealth() || player.hasEffect(MobEffects.REGENERATION)) return;
            boolean atHand = false;
            for (int i = 0; i < 9 && !atHand; i++) atHand = player.getInventory().getItem(i) == stack;
            if (atHand) player.addEffect(new MobEffectInstance(MobEffects.REGENERATION, 900, 3 - Math.min(3, (int) (player.getHealth() / player.getMaxHealth() * 4.0F)), true, false));
        }
    }

    /** Erguida e solta, petrifica quem estiver na mira a até trinta e dois blocos, uma vez só. */
    private static final class GorgonHead extends Item {
        GorgonHead(Properties properties) {
            super(properties);
        }

        @Override
        public int getUseDuration(ItemStack stack, LivingEntity user) {
            return 72000;
        }

        @Override
        public ItemUseAnimation getUseAnimation(ItemStack stack) {
            return ItemUseAnimation.BOW;
        }

        @Override
        public InteractionResult use(Level level, Player player, InteractionHand hand) {
            player.startUsingItem(hand);
            return InteractionResult.CONSUME;
        }

        @Override
        public boolean releaseUsing(ItemStack stack, Level level, LivingEntity user, int left) {
            if (!(level instanceof ServerLevel server)) return false;
            LivingEntity aimed = Gaze.aimed(user, 32.0, 0.0, Stone::canTurn);
            if (aimed == null) return false;
            Stone.petrify(server, aimed, user);
            stack.consume(1, user);
            return true;
        }
    }

    /** Posta no chão, volta a ser a estátua, virada para quem a põe. */
    private static final class Statue extends Item {
        Statue(Properties properties) {
            super(properties);
        }

        @Override
        public InteractionResult useOn(UseOnContext context) {
            Player player = context.getPlayer();
            if (context.getClickedFace() != Direction.UP || player == null) return InteractionResult.FAIL;
            if (!(context.getLevel() instanceof ServerLevel level)) return InteractionResult.SUCCESS;
            Captive captive = context.getItemInHand().getOrDefault(CAPTIVE, new Captive(StoneStatue.nobody(), 0.6F, 1.8F));
            Vec3 at = Vec3.atBottomCenterOf(context.getClickedPos().above());
            StoneStatue statue = StoneStatue.place(level, at, (float) Mth.atan2(player.getZ() - at.z, player.getX() - at.x) * Mth.RAD_TO_DEG - 90.0F);
            statue.hold(captive.data(), captive.width(), captive.height());
            level.addFreshEntity(statue);
            context.getItemInHand().consume(1, player);
            return InteractionResult.SUCCESS;
        }

        @Override
        public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display, Consumer<Component> lines, TooltipFlag flag) {
            Captive captive = stack.get(CAPTIVE);
            EntityType<?> type = captive == null ? null : StoneStatue.typeOf(captive.data());
            if (type != null) lines.accept((type == EntityTypes.MANNEQUIN ? EntityTypes.PLAYER : type).getDescription().copy().withStyle(ChatFormatting.GRAY));
        }
    }
}
