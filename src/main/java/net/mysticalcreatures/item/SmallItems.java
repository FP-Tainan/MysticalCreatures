package net.mysticalcreatures.item;

import com.mojang.serialization.Codec;
import java.util.List;
import java.util.function.Function;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.core.Position;
import net.minecraft.core.Registry;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.stats.Stats;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.FluidTags;
import net.minecraft.tags.TagKey;
import net.minecraft.util.Prediction;
import net.minecraft.world.level.storage.loot.providers.number.floats.ResolvableFloat;
import net.minecraft.world.level.storage.loot.providers.number.ints.ResolvableInt;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.EquipmentSlotGroup;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.animal.bee.Bee;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.entity.projectile.arrow.AbstractArrow;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemUseAnimation;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.MobBucketItem;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.ToolMaterial;
import net.minecraft.world.item.TridentItem;
import net.minecraft.world.item.component.CookingFuel;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.component.CustomModelData;
import net.minecraft.world.item.component.ItemAttributeModifiers;
import net.minecraft.world.item.component.ItemLore;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.item.enchantment.EnchantmentEffectComponents;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.item.equipment.ArmorType;
import net.minecraft.world.item.equipment.EquipmentAssets;
import net.minecraft.world.item.equipment.Equippable;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.mysticalcreatures.Kind;
import net.mysticalcreatures.MysticalCreatures;
import net.mysticalcreatures.block.SmallBlocks;
import net.mysticalcreatures.entity.small.CactemSpear;
import net.mysticalcreatures.entity.small.MeadowPixie;
import net.mysticalcreatures.entity.small.TamedBee;
import org.jspecify.annotations.Nullable;

/** O que vem das criaturas da fatia 29: a lança e os livros do cactem, a espada de brasa, as flores, a mochila, os despojos do iéti e o resto. */
public final class SmallItems {
    public static Item CACTEM_SPEAR, HEAL_SPELL_BOOK_1, HEAL_SPELL_BOOK_2, HEAL_SPELL_BOOK_3, CINDERSHELL_SHELL_SHARD, CINDERSHELL_BUCKET, CINDER_SWORD, FLOWER_CROWN, GLOWING_FLOWER_CROWN;
    public static Item SPORELING_BACKPACK, YETI_ANTLER, YETI_HIDE, MARACA, BUG_NET, BUG_HABITAT, MEADOW_PIXIE_DUST, QUEEN_PHEROMONES;
    /** As flores do minipad, na ordem das cores dele: as de dia e as de noite. */
    public static List<Item> FLOWERS, GLOWING_FLOWERS;
    /** O viveiro com a fada dentro, na ordem das cores dela. */
    public static List<Item> PIXIE_HABITATS;
    /** O instante do mundo em que a espada de brasa esfria de vez. */
    public static DataComponentType<Long> HEAT;
    private static final TagKey<Item> SWORD_REPAIR = TagKey.create(Registries.ITEM, MysticalCreatures.id("repairs_cinder_sword"));
    private static final Identifier LINING = MysticalCreatures.id("yeti_hide");
    /** Quantas peles cabem numa armadura, e quanto cada uma soma. */
    public static final int LAYERS = 5;
    private static final double LINED = 0.01;

    private SmallItems() {}

    static void register() {
        HEAT = Registry.register(BuiltInRegistries.DATA_COMPONENT_TYPE, MysticalCreatures.id("cinder_heat"), DataComponentType.<Long>builder().persistent(Codec.LONG).networkSynchronized(ByteBufCodecs.VAR_LONG).build());
        CACTEM_SPEAR = item("cactem_spear", Spear::new, lore(new Item.Properties().durability(100).enchantable(1).component(DataComponents.TOOL, TridentItem.createToolProperties()).attributes(ItemAttributeModifiers.builder()
                .add(Attributes.ATTACK_DAMAGE, new AttributeModifier(Item.BASE_ATTACK_DAMAGE_ID, 4.0, AttributeModifier.Operation.ADD_VALUE), EquipmentSlotGroup.MAINHAND)
                .add(Attributes.ATTACK_SPEED, new AttributeModifier(Item.BASE_ATTACK_SPEED_ID, -2.9, AttributeModifier.Operation.ADD_VALUE), EquipmentSlotGroup.MAINHAND).build()), "cactem_spear"));
        HEAL_SPELL_BOOK_1 = item("heal_spell_book_1", properties -> new HealBook(properties, 1), lore(new Item.Properties().stacksTo(1).rarity(Rarity.UNCOMMON), "heal_spell_book_1"));
        HEAL_SPELL_BOOK_2 = item("heal_spell_book_2", properties -> new HealBook(properties, 2), lore(new Item.Properties().stacksTo(1).rarity(Rarity.UNCOMMON), "heal_spell_book_2"));
        HEAL_SPELL_BOOK_3 = item("heal_spell_book_3", properties -> new HealBook(properties, 3), lore(new Item.Properties().stacksTo(1).rarity(Rarity.RARE), "heal_spell_book_3"));
        CINDERSHELL_SHELL_SHARD = item("cindershell_shell_shard", Item::new, new Item.Properties().fireResistant().component(DataComponents.COOKING_FUEL, new CookingFuel(new ResolvableInt.Constant(6400), new ResolvableFloat.Constant(1.0F))));
        CINDER_SWORD = item("cinder_sword", CinderSword::new, lore(new Item.Properties().sword(new ToolMaterial(BlockTags.INCORRECT_FOR_DIAMOND_TOOL, 800, 8.0F, 1.0F, 10, SWORD_REPAIR), 3.0F, -2.4F).fireResistant(), "cinder_sword"));
        FLOWERS = SmallBlocks.COLORS.stream().map(color -> item(color + "_minipad_flower", Item::new, new Item.Properties())).toList();
        GLOWING_FLOWERS = SmallBlocks.COLORS.stream().map(color -> item("glowing_" + color + "_minipad_flower", Item::new, new Item.Properties())).toList();
        FLOWER_CROWN = item("flower_crown", Item::new, ModItems.armor(ArmorType.HELMET, 2, 1, 0, 0.0F, 0.0F, SoundEvents.ARMOR_EQUIP_LEATHER, asset("flower_crown")));
        GLOWING_FLOWER_CROWN = item("glowing_flower_crown", Item::new, ModItems.armor(ArmorType.HELMET, 2, 1, 0, 0.0F, 0.0F, SoundEvents.ARMOR_EQUIP_LEATHER, asset("glowing_flower_crown")));
        SPORELING_BACKPACK = item("sporeling_backpack", Item::new, lore(ModItems.armor(ArmorType.CHESTPLATE, 3, 1, 2, 0.0F, 0.0F, SoundEvents.ARMOR_EQUIP_LEATHER, asset("sporeling_backpack")).repairable(Items.LEATHER), "sporeling_backpack"));
        YETI_ANTLER = item("yeti_antler", Item::new, new Item.Properties());
        YETI_HIDE = item("yeti_hide", Item::new, lore(new Item.Properties(), "yeti_hide"));
        MARACA = item("maraca", Maraca::new, lore(new Item.Properties().stacksTo(1), "maraca"));
        BUG_NET = item("bug_net", Item::new, lore(new Item.Properties().durability(64), "bug_net"));
        BUG_HABITAT = item("bug_habitat", Item::new, lore(new Item.Properties().stacksTo(16), "bug_habitat"));
        MEADOW_PIXIE_DUST = item("meadow_pixie_dust", Item::new, new Item.Properties());
        QUEEN_PHEROMONES = item("queen_pheromones", Pheromones::new, lore(new Item.Properties().stacksTo(16).rarity(Rarity.UNCOMMON), "queen_pheromones"));
    }

    /** Os que guardam um bicho precisam dele já registrado; os outros itens vêm antes dos bichos. */
    public static void registerBuckets() {
        CINDERSHELL_BUCKET = item("cindershell_bucket", properties -> new MobBucketItem(Kind.byId("cindershell").type(), Fluids.LAVA, SoundEvents.BUCKET_EMPTY_LAVA, properties),
                new Item.Properties().stacksTo(1).craftRemainder(Items.BUCKET).component(DataComponents.BUCKET_ENTITY_DATA, CustomData.EMPTY));
        List<String> colors = List.of("pink", "blue", "purple");
        PIXIE_HABITATS = colors.stream().map(color -> item(color + "_pixie_habitat", properties -> new PixieHabitat(properties, colors.indexOf(color)), lore(new Item.Properties().stacksTo(1), "pixie_habitat"))).toList();
    }

    private static ResourceKey<net.minecraft.world.item.equipment.EquipmentAsset> asset(String id) {
        return ResourceKey.create(EquipmentAssets.ROOT_ID, MysticalCreatures.id(id));
    }

    private static Item.Properties lore(Item.Properties properties, String key) {
        return properties.component(DataComponents.LORE, new ItemLore(List.of(Component.translatable("tooltip.mysticalcreatures." + key).withStyle(style -> style.withColor(ChatFormatting.GRAY).withItalic(false)))));
    }

    private static Item item(String id, Function<Item.Properties, Item> factory, Item.Properties properties) {
        return IceItems.register(id, factory, properties);
    }

    // ---------------------------------------------------------------- a bigorna

    /** O que a bigorna faz com os itens daqui, e quantos níveis cobra. */
    public record Forged(ItemStack result, int price) {}

    /** Dois livros de cura iguais viram o seguinte; a pele do iéti forra a armadura, até cinco vezes. Nada = a bigorna segue a regra dela. */
    public static @Nullable Forged forge(ItemStack first, ItemStack second) {
        if (first.isEmpty() || second.isEmpty()) return null;
        if (first.is(HEAL_SPELL_BOOK_1) && second.is(HEAL_SPELL_BOOK_1)) return new Forged(new ItemStack(HEAL_SPELL_BOOK_2), 3);
        if (first.is(HEAL_SPELL_BOOK_2) && second.is(HEAL_SPELL_BOOK_2)) return new Forged(new ItemStack(HEAL_SPELL_BOOK_3), 6);
        if (!second.is(YETI_HIDE)) return null;
        Equippable piece = first.get(DataComponents.EQUIPPABLE);
        if (piece == null || piece.slot().getType() != EquipmentSlot.Type.HUMANOID_ARMOR || lining(first) >= LAYERS) return null;
        ItemAttributeModifiers now = first.getOrDefault(DataComponents.ATTRIBUTE_MODIFIERS, ItemAttributeModifiers.EMPTY);
        if (now.modifiers().stream().noneMatch(entry -> entry.attribute().is(Attributes.ARMOR))) return null;
        ItemStack lined = first.copy();
        // cada peça tem o seu nome, ou o jogo só contaria uma delas
        lined.set(DataComponents.ATTRIBUTE_MODIFIERS, now.withModifierAdded(Attributes.ARMOR, new AttributeModifier(LINING.withSuffix("_" + piece.slot().getName()), LINED * (lining(first) + 1), AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL), EquipmentSlotGroup.bySlot(piece.slot())));
        return new Forged(lined, 1);
    }

    /** Quantas peles de iéti esta peça já leva. */
    public static int lining(ItemStack armor) {
        for (ItemAttributeModifiers.Entry entry : armor.getOrDefault(DataComponents.ATTRIBUTE_MODIFIERS, ItemAttributeModifiers.EMPTY).modifiers())
            if (entry.modifier().id().getNamespace().equals(LINING.getNamespace()) && entry.modifier().id().getPath().startsWith(LINING.getPath())) return (int) Math.round(entry.modifier().amount() / LINED);
        return 0;
    }

    // ---------------------------------------------------------------- os itens com jeito próprio

    /** A lança: arremessa como o tridente, mais fraca. */
    private static final class Spear extends TridentItem {
        Spear(Properties properties) {
            super(properties);
        }

        @Override
        public InteractionResult use(Level level, Player player, InteractionHand hand) {
            if (player.getItemInHand(hand).nextDamageWillBreak()) return InteractionResult.FAIL;
            player.startUsingItem(hand);
            return InteractionResult.CONSUME;
        }

        @Override
        public boolean releaseUsing(ItemStack stack, Level level, LivingEntity user, int remaining) {
            if (!(user instanceof Player player) || this.getUseDuration(stack, user) - remaining < THROW_THRESHOLD_TIME || stack.nextDamageWillBreak()) return false;
            player.awardStat(Stats.ITEM_USED.get(this));
            if (level instanceof ServerLevel server) {
                Holder<SoundEvent> sound = EnchantmentHelper.pickHighestLevel(stack, EnchantmentEffectComponents.TRIDENT_SOUND).orElse(Holder.direct(MysticalCreatures.sound("small.cactem_spear_throw")));
                stack.hurtWithoutBreaking(1, player);
                CactemSpear thrown = Projectile.spawnProjectileFromRotation(CactemSpear::new, server, stack.consumeAndReturn(1, player), player, 0.0F, PROJECTILE_SHOOT_POWER, 1.0F);
                if (player.hasInfiniteMaterials()) thrown.pickup = AbstractArrow.Pickup.CREATIVE_ONLY;
                level.playSound(null, thrown, sound.value(), SoundSource.PLAYERS);
            }
            return true;
        }

        @Override
        public Projectile asProjectile(Level level, Position position, ItemStack stack, Direction direction) {
            return new CactemSpear(level, position.x(), position.y(), position.z(), stack.copyWithCount(1));
        }
    }

    /** O livro de cura: regenera quem lê e os bichos dele em volta, mais forte e mais cedo a cada nível. */
    private static final class HealBook extends Item {
        private final int tier;

        HealBook(Properties properties, int tier) {
            super(properties);
            this.tier = tier;
        }

        @Override
        public InteractionResult use(Level level, Player player, InteractionHand hand) {
            if (!(level instanceof ServerLevel server)) return InteractionResult.SUCCESS;
            this.heal(server, player);
            for (LivingEntity pet : level.getEntitiesOfClass(LivingEntity.class, player.getBoundingBox().inflate(15.0, 4.0, 15.0), other -> other instanceof OwnableEntity owned && owned.getOwner() == player)) this.heal(server, pet);
            for (Item book : List.of(HEAL_SPELL_BOOK_1, HEAL_SPELL_BOOK_2, HEAL_SPELL_BOOK_3)) player.getCooldowns().addCooldown(new ItemStack(book), 900 - this.tier * 100);
            level.playSound(null, player.getX(), player.getY(), player.getZ(), MysticalCreatures.sound("small.heal_spell_book"), SoundSource.PLAYERS, 0.6F, 1.0F);
            player.awardStat(Stats.ITEM_USED.get(this));
            return InteractionResult.SUCCESS;
        }

        private void heal(ServerLevel level, LivingEntity patient) {
            patient.addEffect(new MobEffectInstance(MobEffects.REGENERATION, this.tier == 1 ? 200 : this.tier == 2 ? 140 : 100, this.tier - 1));
            if (this.tier > 1) patient.addEffect(new MobEffectInstance(MobEffects.INSTANT_HEALTH, 1, this.tier - 2));
            level.sendParticles(net.mysticalcreatures.entity.small.SmallEffects.CACTEM_HEAL, patient.getX(), patient.getY(0.6), patient.getZ(), 8, 0.4, 0.4, 0.4, 0.02);
        }
    }

    /** A espada de brasa: mergulhada na lava fica em brasa viva e esfria aos poucos, um grau a cada vinte segundos. */
    public static final class CinderSword extends Item {
        public static final int HOTTEST = 4, COOLING = 400;

        CinderSword(Properties properties) {
            super(properties);
        }

        /** De 0 a 4, quão quente ela está. */
        public static int heat(ItemStack sword, Level level) {
            Long end = sword.get(HEAT);
            return end == null ? 0 : Math.clamp(Math.ceilDiv(end - level.getGameTime(), COOLING), 0, HOTTEST);
        }

        public static void ignite(ItemStack sword, Level level) {
            sword.set(HEAT, level.getGameTime() + (long) HOTTEST * COOLING);
            show(sword, HOTTEST);
        }

        private static void show(ItemStack sword, int heat) {
            CustomModelData wanted = new CustomModelData(List.of((float) heat), List.of(), List.of(), List.of());
            if (heat == 0) {
                sword.remove(DataComponents.CUSTOM_MODEL_DATA);
                sword.remove(HEAT);
            } else if (!wanted.equals(sword.get(DataComponents.CUSTOM_MODEL_DATA))) sword.set(DataComponents.CUSTOM_MODEL_DATA, wanted);
        }

        @Override
        public InteractionResult use(Level level, Player player, InteractionHand hand) {
            BlockHitResult hit = getPlayerPOVHitResult(level, player, ClipContext.Fluid.SOURCE_ONLY);
            if (hit.getType() != HitResult.Type.BLOCK || !level.getFluidState(hit.getBlockPos()).is(FluidTags.LAVA)) return InteractionResult.PASS;
            if (!level.isClientSide()) {
                ignite(player.getItemInHand(hand), level);
                level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.BUCKET_FILL_LAVA, SoundSource.PLAYERS, 1.0F, 0.8F);
            }
            return InteractionResult.SUCCESS;
        }

        @Override
        public void inventoryTick(ItemStack stack, ServerLevel level, Entity owner, @Nullable EquipmentSlot slot) {
            super.inventoryTick(stack, level, owner, slot);
            if (stack.has(HEAT)) show(stack, heat(stack, level));
        }

        @Override
        public float getAttackDamageBonus(Entity victim, float damage, DamageSource source) {
            ItemStack sword = source.getWeaponItem();
            return sword == null ? 0.0F : heat(sword, victim.level());
        }

        @Override
        public void hurtEnemy(ItemStack stack, LivingEntity target, LivingEntity attacker) {
            super.hurtEnemy(stack, target, attacker);
            int heat = heat(stack, target.level());
            if (heat > 0) target.igniteForSeconds(heat * 2.0F);
        }
    }

    /** A maraca: enquanto a segura no ar, o jogador entra no ritmo da banda dos ribbits. */
    private static final class Maraca extends Item {
        Maraca(Properties properties) {
            super(properties);
        }

        @Override
        public InteractionResult use(Level level, Player player, InteractionHand hand) {
            player.startUsingItem(hand);
            return InteractionResult.CONSUME;
        }

        @Override
        public int getUseDuration(ItemStack stack, LivingEntity user) {
            return 72000;
        }

        @Override
        public ItemUseAnimation getUseAnimation(ItemStack stack) {
            return ItemUseAnimation.BRUSH;
        }
    }

    /** O viveiro com a fada: num bloco, ela sai e o viveiro fica vazio. */
    private static final class PixieHabitat extends Item {
        private final int color;

        PixieHabitat(Properties properties, int color) {
            super(properties);
            this.color = color;
        }

        @Override
        public InteractionResult useOn(UseOnContext context) {
            if (!(context.getLevel() instanceof ServerLevel level) || context.getPlayer() == null) return InteractionResult.SUCCESS;
            BlockPos at = context.getClickedPos().relative(context.getClickedFace());
            ItemStack stack = context.getItemInHand();
            if (!MeadowPixie.release(level, at, this.color, stack, context.getPlayer())) return InteractionResult.FAIL;
            stack.consume(1, context.getPlayer());
            if (!context.getPlayer().hasInfiniteMaterials()) context.getPlayer().getInventory().placeItemBackInInventory(new ItemStack(BUG_HABITAT), Prediction.SERVER_ONLY);
            return InteractionResult.SUCCESS;
        }
    }

    /** Os feromônios da rainha: a abelha que os cheira na mão do jogador passa a segui-lo. */
    private static final class Pheromones extends Item {
        Pheromones(Properties properties) {
            super(properties);
        }

        @Override
        public InteractionResult interactLivingEntity(ItemStack stack, Player player, LivingEntity target, InteractionHand hand) {
            if (!(target instanceof Bee bee) || bee.isBaby() || !bee.isAlive()) return InteractionResult.PASS;
            if (bee.level() instanceof ServerLevel level && TamedBee.charm(level, bee, player)) stack.consume(1, player);
            return InteractionResult.SUCCESS;
        }
    }
}
