package net.mysticalcreatures.item;

import com.mojang.serialization.MapCodec;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import net.minecraft.ChatFormatting;
import net.minecraft.core.Direction;
import net.minecraft.core.Position;
import net.minecraft.core.Registry;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.stats.Stats;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.EquipmentSlotGroup;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.ProjectileItem;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.ItemAttributeModifiers;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.item.component.Weapon;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.CustomRecipe;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.mysticalcreatures.MysticalCreatures;
import net.mysticalcreatures.entity.prim.ThrownPetEgg;

/** Os itens do Primitive Mobs que vêm das criaturas das fatias 17 e 18. */
public final class PrimItems {
    public static Item GOBLIN_MACE, SPIDER_EGG, SPIDER_EGGSHELL, MYSTERY_EGG_1, MYSTERY_EGG_2, MYSTERY_EGG_3, MIMIC_ORB, WONDER_SAP;
    /** De que tronco é a seiva. */
    public static DataComponentType<Block> SAP_LOG;

    private PrimItems() {}

    static void register() {
        SAP_LOG = Registry.register(BuiltInRegistries.DATA_COMPONENT_TYPE, MysticalCreatures.id("sap_log"),
                DataComponentType.<Block>builder().persistent(BuiltInRegistries.BLOCK.byNameCodec()).networkSynchronized(ByteBufCodecs.registry(Registries.BLOCK)).build());
        Registry.register(BuiltInRegistries.RECIPE_SERIALIZER, MysticalCreatures.id("wonder_sap"), SapRecipe.SERIALIZER);
        ItemAttributeModifiers mace = ItemAttributeModifiers.builder()
                .add(Attributes.ATTACK_DAMAGE, new AttributeModifier(Item.BASE_ATTACK_DAMAGE_ID, 2.5, AttributeModifier.Operation.ADD_VALUE), EquipmentSlotGroup.MAINHAND)
                .add(Attributes.ATTACK_SPEED, new AttributeModifier(Item.BASE_ATTACK_SPEED_ID, -3.0, AttributeModifier.Operation.ADD_VALUE), EquipmentSlotGroup.MAINHAND).build();
        GOBLIN_MACE = ModItems.register("goblin_mace", Mace::new, lore(new Item.Properties().durability(400).enchantable(10).repairable(Items.IRON_INGOT).attributes(mace).component(DataComponents.WEAPON, new Weapon(1)), "goblin_mace"));
        SPIDER_EGG = ModItems.register("spider_egg", properties -> new PetEgg(properties, "baby_spider"), new Item.Properties().stacksTo(16));
        SPIDER_EGGSHELL = ModItems.register("spider_eggshell", Item::new, lore(new Item.Properties(), "spider_eggshell"));
        MYSTERY_EGG_1 = mystery("mystery_egg_1", "festive_creeper");
        MYSTERY_EGG_2 = mystery("mystery_egg_2", "support_creeper");
        MYSTERY_EGG_3 = mystery("mystery_egg_3", "rocket_creeper");
        MIMIC_ORB = ModItems.register("mimic_orb", Item::new, lore(new Item.Properties(), "mimic_orb"));
        WONDER_SAP = ModItems.register("wonder_sap", Sap::new, new Item.Properties());
    }

    private static Item mystery(String id, String pet) {
        return ModItems.register(id, properties -> new PetEgg(properties, pet), new Item.Properties().stacksTo(16).component(DataComponents.ENCHANTMENT_GLINT_OVERRIDE, true));
    }

    private static Item.Properties lore(Item.Properties properties, String key) {
        return properties.component(DataComponents.LORE, DwarfItems.lore(key));
    }

    /** A seiva deste tronco. */
    public static ItemStack sapOf(BlockState log) {
        ItemStack sap = new ItemStack(WONDER_SAP);
        sap.set(SAP_LOG, log.getBlock());
        return sap;
    }

    /** A maça do goblin: cada golpe gasta um décimo de uma peça da armadura da vítima, seja ela de que material for. */
    public static class Mace extends Item {
        public Mace(Properties properties) {
            super(properties);
        }

        @Override
        public void hurtEnemy(ItemStack stack, LivingEntity victim, LivingEntity attacker) {
            super.hurtEnemy(stack, victim, attacker);
            if (!(victim.level() instanceof ServerLevel)) return;
            List<EquipmentSlot> pieces = new ArrayList<>();
            for (EquipmentSlot slot : EquipmentSlotGroup.ARMOR) if (slot.getType() == EquipmentSlot.Type.HUMANOID_ARMOR && victim.getItemBySlot(slot).isDamageableItem()) pieces.add(slot);
            if (pieces.isEmpty()) return;
            EquipmentSlot slot = pieces.get(victim.getRandom().nextInt(pieces.size()));
            ItemStack piece = victim.getItemBySlot(slot);
            piece.hurtAndBreak(piece.getMaxDamage() / 10, victim, slot);
        }
    }

    /** Ovo de arremesso de onde sai um filhote já domado. */
    public static class PetEgg extends Item implements ProjectileItem {
        public final String pet;

        public PetEgg(Properties properties, String pet) {
            super(properties);
            this.pet = pet;
        }

        @Override
        public InteractionResult use(Level level, Player player, InteractionHand hand) {
            ItemStack stack = player.getItemInHand(hand);
            level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.EGG_THROW, SoundSource.PLAYERS, 0.5F, 0.4F / (level.getRandom().nextFloat() * 0.4F + 0.8F));
            if (level instanceof ServerLevel server) Projectile.spawnProjectileFromRotation(ThrownPetEgg::new, server, stack, player, 0.0F, 1.5F, 1.0F);
            player.awardStat(Stats.ITEM_USED.get(this));
            stack.consume(1, player);
            return InteractionResult.SUCCESS;
        }

        @Override
        public Projectile asProjectile(Level level, Position position, ItemStack stack, Direction direction) {
            return new ThrownPetEgg(level, position.x(), position.y(), position.z(), stack);
        }
    }

    /** A seiva maravilhosa diz de que árvore é. */
    public static class Sap extends Item {
        public Sap(Properties properties) {
            super(properties);
        }

        @Override
        public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display, Consumer<Component> lines, TooltipFlag flag) {
            Block log = stack.get(SAP_LOG);
            Component name = log == null ? Component.translatable("tooltip.mysticalcreatures.wonder_sap.unknown") : log.getName();
            lines.accept(Component.translatable("tooltip.mysticalcreatures.wonder_sap", name).withStyle(ChatFormatting.GRAY));
        }
    }

    /** Seiva mais um tronco qualquer: o tronco vira o da seiva. */
    public static class SapRecipe extends CustomRecipe {
        private static final SapRecipe INSTANCE = new SapRecipe();
        public static final RecipeSerializer<SapRecipe> SERIALIZER = new RecipeSerializer<>(MapCodec.unit(INSTANCE), StreamCodec.<RegistryFriendlyByteBuf, SapRecipe>unit(INSTANCE));

        private static ItemStack sapIn(CraftingInput input) {
            ItemStack sap = ItemStack.EMPTY;
            boolean log = false;
            if (input.ingredientCount() != 2) return ItemStack.EMPTY;
            for (int i = 0; i < input.size(); i++) {
                ItemStack stack = input.getItem(i);
                if (stack.is(WONDER_SAP) && stack.has(SAP_LOG)) sap = stack;
                else if (stack.is(ItemTags.LOGS)) log = true;
            }
            return log ? sap : ItemStack.EMPTY;
        }

        @Override
        public boolean matches(CraftingInput input, Level level) {
            return !sapIn(input).isEmpty();
        }

        @Override
        public ItemStack assemble(CraftingInput input) {
            Block log = sapIn(input).get(SAP_LOG);
            return log == null ? ItemStack.EMPTY : new ItemStack(log);
        }

        @Override
        public RecipeSerializer<SapRecipe> getSerializer() {
            return SERIALIZER;
        }
    }
}
