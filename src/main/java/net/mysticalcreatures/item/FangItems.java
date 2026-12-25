package net.mysticalcreatures.item;

import java.util.List;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.core.Position;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.stats.Stats;
import net.minecraft.util.Unit;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.EquipmentSlotGroup;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.entity.projectile.arrow.AbstractArrow;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.item.ArrowItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemUseAnimation;
import net.minecraft.world.item.ProjectileItem;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.TridentItem;
import net.minecraft.world.item.component.CookingFuel;
import net.minecraft.world.item.component.ItemAttributeModifiers;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.EnchantmentEffectComponents;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.item.equipment.ArmorType;
import net.minecraft.world.item.equipment.EquipmentAsset;
import net.minecraft.world.item.equipment.EquipmentAssets;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.loot.providers.number.floats.ResolvableFloat;
import net.minecraft.world.level.storage.loot.providers.number.ints.ResolvableInt;
import net.mysticalcreatures.Kind;
import net.mysticalcreatures.MysticalCreatures;
import net.mysticalcreatures.entity.Creature;
import net.mysticalcreatures.entity.fangs.ClawHook;
import net.mysticalcreatures.entity.fangs.FangEffects;
import net.mysticalcreatures.entity.fangs.PoisonousDart;
import net.mysticalcreatures.entity.fangs.ThrownEvilEye;
import net.mysticalcreatures.entity.fangs.ThrownPitchfork;
import org.jspecify.annotations.Nullable;

/** Os itens do Fangs n' Claws que as criaturas da fatia 16 soltam, e o que se faz com eles. */
public final class FangItems {
    public static Item VILE_FAT, BLACK_HORN, HEAVY_CLAW, GIANT_FEATHER, SNOW_DUVET, OWLBEAR_MEAT, COOKED_OWLBEAR_MEAT, EVIL_EYE, SPECTRAL_ESSENCE, CARNIVOROUS_PLANT_SPROUT;
    public static Item POISONOUS_DART, BLOWGUN, FIRE_PITCHFORK, HELLFIRE_PITCHFORK, TOTEM_OF_FROST, SHRIKE_TEMPLATE, CATCHING_CLAW, NETHERITE_CATCHING_CLAW;
    /** Elmo, peitoral, calças e botas. */
    public static final Item[] OWL_ARMOR = new Item[4], SHRIKE_ARMOR = new Item[4];
    private static final ArmorType[] PIECES = {ArmorType.HELMET, ArmorType.CHESTPLATE, ArmorType.LEGGINGS, ArmorType.BOOTS};

    private FangItems() {}

    static void register() {
        VILE_FAT = ModItems.register("vile_fat", Item::new, new Item.Properties().component(DataComponents.COOKING_FUEL, new CookingFuel(new ResolvableInt.Constant(5000), new ResolvableFloat.Constant(1.0F))));
        BLACK_HORN = ModItems.register("black_horn", Item::new, new Item.Properties());
        HEAVY_CLAW = ModItems.register("heavy_claw", Item::new, new Item.Properties());
        GIANT_FEATHER = ModItems.register("giant_feather", Item::new, new Item.Properties());
        SNOW_DUVET = ModItems.register("snow_duvet", Item::new, new Item.Properties());
        OWLBEAR_MEAT = ModItems.register("owlbear_meat", Item::new, new Item.Properties().food(new FoodProperties.Builder().nutrition(4).saturationModifier(0.4F).build()));
        COOKED_OWLBEAR_MEAT = ModItems.register("cooked_owlbear_meat", Item::new, new Item.Properties().food(new FoodProperties.Builder().nutrition(10).saturationModifier(1.0F).build()));
        EVIL_EYE = ModItems.register("evil_eye", EvilEye::new, lore(new Item.Properties().stacksTo(16), "evil_eye"));
        SPECTRAL_ESSENCE = ModItems.register("spectral_essence", Item::new, new Item.Properties());
        CARNIVOROUS_PLANT_SPROUT = ModItems.register("carnivorous_plant_sprout", Sprout::new, lore(new Item.Properties(), "carnivorous_plant_sprout"));
        POISONOUS_DART = ModItems.register("poisonous_dart", Dart::new, new Item.Properties());
        BLOWGUN = ModItems.register("blowgun", Blowgun::new, lore(new Item.Properties().durability(64).enchantable(1), "blowgun"));
        FIRE_PITCHFORK = ModItems.register("fire_pitchfork", Pitchfork::new, pitchfork(128, 4.0, 14, "fire_pitchfork"));
        HELLFIRE_PITCHFORK = ModItems.register("hellfire_pitchfork", Pitchfork::new, pitchfork(256, 7.0, 15, "hellfire_pitchfork"));
        TOTEM_OF_FROST = ModItems.register("totem_of_frost", Item::new, lore(new Item.Properties().stacksTo(1).rarity(Rarity.UNCOMMON), "totem_of_frost"));
        SHRIKE_TEMPLATE = ModItems.register("shrike_upgrade_smithing_template", Item::new, lore(new Item.Properties().rarity(Rarity.UNCOMMON), "shrike_upgrade_smithing_template"));

        CATCHING_CLAW = ModItems.register("catching_claw", CatchingClaw::new, claw(128, 2.0, -3.0F, 14));
        NETHERITE_CATCHING_CLAW = ModItems.register("netherite_catching_claw", CatchingClaw::new, claw(256, 3.0, -2.8F, 15).fireResistant());

        int[] owl = {2, 6, 5, 2}, owlWear = {165, 240, 225, 195}, shrike = {3, 8, 6, 3}, shrikeWear = {363, 528, 495, 429};
        for (int i = 0; i < PIECES.length; i++) {
            // cada peça amortece 12% da queda
            OWL_ARMOR[i] = ModItems.register("owl_" + PIECES[i].getName(), Item::new, lore(armor(PIECES[i], "owl", owlWear[i], 9, SoundEvents.ARMOR_EQUIP_IRON, owl[i], 0.0F,
                    new Bonus(Attributes.FALL_DAMAGE_MULTIPLIER, -0.12, AttributeModifier.Operation.ADD_MULTIPLIED_BASE)), "owl_armor"));
        }
        for (int i = 0; i < PIECES.length; i++) {
            Item.Properties properties = armor(PIECES[i], "shrike", shrikeWear[i], 10, SoundEvents.ARMOR_EQUIP_DIAMOND, shrike[i], 2.0F,
                    new Bonus(Attributes.JUMP_STRENGTH, 0.05, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL), new Bonus(Attributes.SAFE_FALL_DISTANCE, 0.05, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL),
                    new Bonus(Attributes.FALL_DAMAGE_MULTIPLIER, -0.05, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
            // o peitoral voa como o élitro
            if (PIECES[i] == ArmorType.CHESTPLATE) properties.component(DataComponents.GLIDER, Unit.INSTANCE);
            SHRIKE_ARMOR[i] = ModItems.register("shrike_" + PIECES[i].getName(), Item::new, PIECES[i] == ArmorType.CHESTPLATE ? lore(properties, "shrike_chestplate") : properties);
        }
    }

    private static Item.Properties lore(Item.Properties properties, String key) {
        return properties.component(DataComponents.LORE, DwarfItems.lore(key));
    }

    private record Bonus(Holder<Attribute> attribute, double amount, AttributeModifier.Operation operation) {}

    private static Item.Properties armor(ArmorType type, String name, int durability, int enchantment, Holder<SoundEvent> sound, int defense, float toughness, Bonus... bonuses) {
        ResourceKey<EquipmentAsset> asset = ResourceKey.create(EquipmentAssets.ROOT_ID, MysticalCreatures.id(name));
        EquipmentSlotGroup slot = EquipmentSlotGroup.bySlot(type.getSlot());
        ItemAttributeModifiers.Builder modifiers = ItemAttributeModifiers.builder();
        String suffix = name + "_" + type.getName();
        modifiers.add(Attributes.ARMOR, new AttributeModifier(MysticalCreatures.id("armor." + suffix), defense, AttributeModifier.Operation.ADD_VALUE), slot);
        if (toughness > 0.0F) modifiers.add(Attributes.ARMOR_TOUGHNESS, new AttributeModifier(MysticalCreatures.id("armor." + suffix), toughness, AttributeModifier.Operation.ADD_VALUE), slot);
        for (Bonus bonus : bonuses) modifiers.add(bonus.attribute, new AttributeModifier(MysticalCreatures.id("armor." + suffix), bonus.amount, bonus.operation), slot);
        return ModItems.armor(type, 15, defense, enchantment, toughness, 0.0F, sound, asset).durability(durability).attributes(modifiers.build()).repairable(GIANT_FEATHER);
    }

    private static Item.Properties claw(int durability, double damage, float speed, int enchantment) {
        ItemAttributeModifiers modifiers = ItemAttributeModifiers.builder()
                .add(Attributes.ATTACK_DAMAGE, new AttributeModifier(Item.BASE_ATTACK_DAMAGE_ID, damage, AttributeModifier.Operation.ADD_VALUE), EquipmentSlotGroup.MAINHAND)
                .add(Attributes.ATTACK_SPEED, new AttributeModifier(Item.BASE_ATTACK_SPEED_ID, speed, AttributeModifier.Operation.ADD_VALUE), EquipmentSlotGroup.MAINHAND)
                .build();
        return lore(new Item.Properties().durability(durability).attributes(modifiers).enchantable(enchantment).repairable(HEAVY_CLAW), "catching_claw");
    }

    public static boolean isCatchingClaw(ItemStack stack) {
        return stack.getItem() instanceof CatchingClaw;
    }

    private static Item.Properties pitchfork(int durability, double damage, int enchantment, String lore) {
        ItemAttributeModifiers modifiers = ItemAttributeModifiers.builder()
                .add(Attributes.ATTACK_DAMAGE, new AttributeModifier(Item.BASE_ATTACK_DAMAGE_ID, damage, AttributeModifier.Operation.ADD_VALUE), EquipmentSlotGroup.MAINHAND)
                .add(Attributes.ATTACK_SPEED, new AttributeModifier(Item.BASE_ATTACK_SPEED_ID, -2.9F, AttributeModifier.Operation.ADD_VALUE), EquipmentSlotGroup.MAINHAND)
                .build();
        return lore(new Item.Properties().durability(durability).attributes(modifiers).component(DataComponents.TOOL, TridentItem.createToolProperties()).enchantable(enchantment), lore);
    }

    private static int level(ItemStack stack, Level level, ResourceKey<Enchantment> enchantment) {
        return level.registryAccess().lookupOrThrow(Registries.ENCHANTMENT).get(enchantment).map(holder -> EnchantmentHelper.getItemEnchantmentLevel(holder, stack)).orElse(0);
    }

    // ---------------------------------------------------------------- os itens

    /** Lança o gancho; usada de novo, puxa a linha e atira quem ele prendeu para onde o dono mira. */
    public static class CatchingClaw extends Item {
        public CatchingClaw(Properties properties) {
            super(properties);
        }

        @Override
        public InteractionResult use(Level level, Player player, InteractionHand hand) {
            if (level instanceof ServerLevel server) {
                ItemStack stack = player.getItemInHand(hand);
                ClawHook hook = ClawHook.of(player);
                boolean netherite = stack.is(NETHERITE_CATCHING_CLAW);
                float pitch = 0.4F / (level.getRandom().nextFloat() * 0.4F + 0.8F);
                if (hook != null) {
                    level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.FISHING_BOBBER_RETRIEVE, SoundSource.PLAYERS, 1.0F, pitch);
                    stack.hurtAndBreak(hook.reel(server, player), player, hand);
                } else {
                    level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.FISHING_BOBBER_THROW, SoundSource.PLAYERS, 0.5F, pitch);
                    Projectile.spawnProjectile(new ClawHook(level, player, netherite), server, stack,
                            shot -> shot.shootFromRotation(player, player.getXRot(), player.getYRot(), 0.0F, netherite ? 1.8F : 1.5F, netherite ? 0.8F : 1.0F));
                    player.awardStat(Stats.ITEM_USED.get(this));
                }
            }
            return InteractionResult.SUCCESS;
        }
    }

    /** Arremessado, cega em volta e mata as pragas voadoras. */
    public static class EvilEye extends Item implements ProjectileItem {
        public EvilEye(Properties properties) {
            super(properties);
        }

        @Override
        public InteractionResult use(Level level, Player player, InteractionHand hand) {
            ItemStack stack = player.getItemInHand(hand);
            level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.ENDER_EYE_LAUNCH, SoundSource.NEUTRAL, 0.5F, 0.4F / (level.getRandom().nextFloat() * 0.4F + 0.8F));
            if (level instanceof ServerLevel server) Projectile.spawnProjectileFromRotation(ThrownEvilEye::new, server, stack, player, 0.0F, 1.5F, 1.0F);
            player.awardStat(Stats.ITEM_USED.get(this));
            stack.consume(1, player);
            return InteractionResult.SUCCESS;
        }

        @Override
        public Projectile asProjectile(Level level, Position position, ItemStack stack, Direction direction) {
            return new ThrownEvilEye(level, position.x(), position.y(), position.z(), stack);
        }
    }

    /** Planta o broto da planta carnívora, que fica onde foi posto. */
    public static class Sprout extends Item {
        public Sprout(Properties properties) {
            super(properties);
        }

        @Override
        public InteractionResult useOn(UseOnContext context) {
            net.minecraft.core.BlockPos pos = context.getClickedPos().above();
            if (context.getClickedFace() != Direction.UP || !context.getLevel().getBlockState(pos).canBeReplaced()) return InteractionResult.PASS;
            if (context.getLevel() instanceof ServerLevel level) {
                Creature plant = Kind.byId("carnivorous_plant").type().create(level, EntitySpawnReason.MOB_SUMMONED);
                if (plant == null) return InteractionResult.PASS;
                Player player = context.getPlayer();
                plant.snapTo(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5, player == null ? 0.0F : player.getYRot(), 0.0F);
                plant.finalizeSpawn(level, level.getCurrentDifficultyAt(pos), EntitySpawnReason.MOB_SUMMONED, null);
                plant.setVariant(1);
                plant.setPersistenceRequired();
                level.addFreshEntity(plant);
                level.playSound(null, pos, MysticalCreatures.sound("fangs.plant_open"), SoundSource.BLOCKS, 1.0F, 1.0F);
                context.getItemInHand().consume(1, player);
            }
            return InteractionResult.SUCCESS;
        }
    }

    /** O dardo é uma flecha que só a zarabatana e o dispensador atiram. */
    public static class Dart extends ArrowItem {
        public Dart(Properties properties) {
            super(properties);
        }

        @Override
        public AbstractArrow createArrow(Level level, ItemStack stack, LivingEntity owner, @Nullable ItemStack weapon) {
            return new PoisonousDart(owner, stack.copyWithCount(1), weapon);
        }

        @Override
        public Projectile asProjectile(Level level, Position position, ItemStack stack, Direction direction) {
            return new PoisonousDart(level, position.x(), position.y(), position.z(), stack.copyWithCount(1));
        }
    }

    /** A zarabatana: enche o peito por 1 segundo (menos com Carga Rápida) e sopra; com Tiro Múltiplo, três dardos. */
    public static class Blowgun extends Item {
        public static final int CHARGE = 20;

        public Blowgun(Properties properties) {
            super(properties);
        }

        private static int charge(ItemStack stack, Level level) {
            return Math.max(4, CHARGE - 5 * FangItems.level(stack, level, Enchantments.QUICK_CHARGE));
        }

        private static ItemStack darts(Player player) {
            for (int i = 0; i < player.getInventory().getContainerSize(); i++) {
                if (player.getInventory().getItem(i).is(POISONOUS_DART)) return player.getInventory().getItem(i);
            }
            return ItemStack.EMPTY;
        }

        @Override
        public InteractionResult use(Level level, Player player, InteractionHand hand) {
            if (darts(player).isEmpty() && !player.hasInfiniteMaterials()) return InteractionResult.FAIL;
            player.startUsingItem(hand);
            return InteractionResult.CONSUME;
        }

        @Override
        public void onUseTick(Level level, LivingEntity user, ItemStack stack, int remaining) {
            if (level.isClientSide() || this.getUseDuration(stack, user) - remaining != Math.ceilDiv(charge(stack, level), 5)) return;
            Holder<SoundEvent> sound = switch (FangItems.level(stack, level, Enchantments.QUICK_CHARGE)) {
                case 0 -> SoundEvents.CROSSBOW_LOADING_START;
                case 1 -> SoundEvents.CROSSBOW_QUICK_CHARGE_1;
                case 2 -> SoundEvents.CROSSBOW_QUICK_CHARGE_2;
                default -> SoundEvents.CROSSBOW_QUICK_CHARGE_3;
            };
            level.playSound(null, user.getX(), user.getY(), user.getZ(), sound, SoundSource.PLAYERS, 0.5F, 1.0F);
        }

        @Override
        public boolean releaseUsing(ItemStack stack, Level level, LivingEntity user, int remaining) {
            if (!(user instanceof Player player)) return false;
            float power = Math.min((this.getUseDuration(stack, user) - remaining) / (float) charge(stack, level), 1.0F);
            ItemStack darts = darts(player);
            if (power < 0.2F || darts.isEmpty() && !player.hasInfiniteMaterials()) return false;
            if (level instanceof ServerLevel server) {
                float[] yaws = FangItems.level(stack, level, Enchantments.MULTISHOT) > 0 ? new float[] {0.0F, -10.0F, 10.0F} : new float[] {0.0F};
                for (int i = 0; i < yaws.length; i++) {
                    PoisonousDart dart = new PoisonousDart(player, new ItemStack(POISONOUS_DART), stack);
                    if (i > 0 || player.hasInfiniteMaterials()) dart.pickup = AbstractArrow.Pickup.CREATIVE_ONLY;
                    dart.shootFromRotation(player, player.getXRot(), player.getYRot() + yaws[i], 0.0F, power * 2.2F, 1.0F);
                    server.addFreshEntity(dart);
                }
                stack.hurtAndBreak(1, player, player.getUsedItemHand().asEquipmentSlot());
                level.playSound(null, player.getX(), player.getY(), player.getZ(), MysticalCreatures.sound("fangs.blowgun_shoot"), SoundSource.PLAYERS, 0.8F, 1.4F + level.getRandom().nextFloat() * 0.2F);
                darts.consume(1, player);
            }
            player.awardStat(Stats.ITEM_USED.get(this));
            return true;
        }

        @Override
        public int getUseDuration(ItemStack stack, LivingEntity user) {
            return 72000;
        }

        @Override
        public ItemUseAnimation getUseAnimation(ItemStack stack) {
            return ItemUseAnimation.BOW;
        }
    }

    /** O forcado: na mão ou arremessado, cada golpe deixa uma marca de fogo; a terceira explode. */
    public static class Pitchfork extends TridentItem {
        public Pitchfork(Properties properties) {
            super(properties);
        }

        @Override
        public void hurtEnemy(ItemStack stack, LivingEntity target, LivingEntity attacker) {
            super.hurtEnemy(stack, target, attacker);
            FangEffects.brand(target, attacker, this == HELLFIRE_PITCHFORK);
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
                Holder<SoundEvent> sound = EnchantmentHelper.pickHighestLevel(stack, EnchantmentEffectComponents.TRIDENT_SOUND).orElse(SoundEvents.TRIDENT_THROW);
                stack.hurtWithoutBreaking(1, player);
                ThrownPitchfork thrown = Projectile.spawnProjectileFromRotation(ThrownPitchfork::new, server, stack.consumeAndReturn(1, player), player, 0.0F, PROJECTILE_SHOOT_POWER, 1.0F);
                if (player.hasInfiniteMaterials()) thrown.pickup = AbstractArrow.Pickup.CREATIVE_ONLY;
                level.playSound(null, thrown, sound.value(), SoundSource.PLAYERS);
            }
            return true;
        }

        @Override
        public Projectile asProjectile(Level level, Position position, ItemStack stack, Direction direction) {
            return new ThrownPitchfork(level, position.x(), position.y(), position.z(), stack.copyWithCount(1));
        }
    }

    /** Quantas peças da armadura de owlbear a pessoa veste. */
    public static int owlPieces(LivingEntity wearer) {
        int count = 0;
        for (EquipmentSlot slot : List.of(EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET)) {
            for (Item piece : OWL_ARMOR) if (wearer.getItemBySlot(slot).is(piece)) count++;
        }
        return count;
    }
}
