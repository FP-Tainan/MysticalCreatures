package net.mysticalcreatures.item;

import java.util.List;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.ItemTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.EquipmentSlotGroup;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.ToolMaterial;
import net.minecraft.world.item.component.ItemAttributeModifiers;
import net.minecraft.world.item.component.Tool;
import net.minecraft.world.item.component.Weapon;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.item.equipment.ArmorType;
import net.minecraft.world.item.equipment.EquipmentAssets;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.mysticalcreatures.MysticalCreatures;
import net.mysticalcreatures.block.MonasteryBlocks;
import net.mysticalcreatures.entity.mowz.EarthPower;
import net.mysticalcreatures.entity.mowz.RockSling;
import org.jspecify.annotations.Nullable;

/** O que vem do Escultor e do mosteiro dele: a manopla do desafio, o cajado, a armadura geomante e o rastelo de areia. */
public final class EarthItems {
    /** Com isto na mão ainda é soco. */
    public static final TagKey<Item> FISTS = TagKey.create(Registries.ITEM, MysticalCreatures.id("hand_weapons"));
    public static Item GAUNTLET, STAFF, BEADS, ROBE, BELT, SANDALS, SAND_RAKE;

    private EarthItems() {}

    static void register() {
        // 6 de dano e 1,2 golpe por segundo; só os poderes a gastam, e ela se recupera sozinha
        GAUNTLET = MowzItems.register("earthrend_gauntlet", Gauntlet::new, tool(lore("earthrend_gauntlet_lift", "earthrend_gauntlet_punch", "earthrend_gauntlet_tunnel", "earthrend_gauntlet_surface", "earthrend_gauntlet_pillar",
                "earthrend_gauntlet_wide", "earthrend_gauntlet_recharge"), BlockTags.MINEABLE_WITH_PICKAXE, 5.0, -2.8, 0).durability(400).rarity(Rarity.RARE));
        STAFF = MowzItems.register("sculptor_staff", Staff::new, tool(lore("sculptor_staff", "sculptor_staff_aim"), BlockTags.MINEABLE_WITH_HOE, 2.0, -3.0, 1).durability(200).rarity(Rarity.RARE).repairable(WildItems.BLUFF_ROD));
        BEADS = MowzItems.register("geomancer_beads", Item::new, armor(ArmorType.HELMET, 2, "geomancer_beads"));
        ROBE = MowzItems.register("geomancer_robe", Item::new, armor(ArmorType.CHESTPLATE, 7, "geomancer_robe"));
        BELT = MowzItems.register("geomancer_belt", Belt::new, armor(ArmorType.LEGGINGS, 6, "geomancer_belt"));
        SANDALS = MowzItems.register("geomancer_sandals", Item::new, armor(ArmorType.BOOTS, 2, "geomancer_sandals"));
        SAND_RAKE = MowzItems.register("sand_rake", SandRake::new, lore("sand_rake", "sand_rake_repair").durability(64).repairable(ItemTags.PLANKS));
    }

    private static Item.Properties lore(String... keys) {
        return new Item.Properties().component(DataComponents.LORE, DwarfItems.lore(keys));
    }

    /** Ferramenta de pedra que não se encanta; {@code wear} é o gasto por bloco, o dobro por golpe. */
    private static Item.Properties tool(Item.Properties properties, TagKey<Block> mines, double damage, double speed, int wear) {
        if (wear > 0) properties = properties.component(DataComponents.WEAPON, new Weapon(wear * 2));
        return properties.delayedComponent(DataComponents.TOOL, context -> new Tool(List.of(Tool.Rule.deniesDrops(context.getOrThrow(ToolMaterial.STONE.incorrectBlocksForDrops())),
                Tool.Rule.minesAndDrops(context.getOrThrow(mines), ToolMaterial.STONE.speed())), 1.0F, wear, true)).attributes(ItemAttributeModifiers.builder()
                .add(Attributes.ATTACK_DAMAGE, new AttributeModifier(Item.BASE_ATTACK_DAMAGE_ID, damage, AttributeModifier.Operation.ADD_VALUE), EquipmentSlotGroup.MAINHAND)
                .add(Attributes.ATTACK_SPEED, new AttributeModifier(Item.BASE_ATTACK_SPEED_ID, speed, AttributeModifier.Operation.ADD_VALUE), EquipmentSlotGroup.MAINHAND).build());
    }

    private static Item.Properties armor(ArmorType type, int defense, String lore) {
        return ModItems.armor(type, 33, defense, 9, 0.0F, 0.0F, SoundEvents.ARMOR_EQUIP_IRON, ResourceKey.create(EquipmentAssets.ROOT_ID, MysticalCreatures.id("geomancer_armor")))
                .rarity(Rarity.UNCOMMON).repairable(WildItems.BLUFF_ROD).component(DataComponents.LORE, DwarfItems.lore(lore));
    }

    // ---------------------------------------------------------------- a armadura

    private static void modify(LivingEntity wearer, net.minecraft.core.Holder<Attribute> attribute, String id, double amount, boolean on) {
        AttributeInstance instance = wearer.getAttribute(attribute);
        if (instance == null) return;
        AttributeModifier modifier = new AttributeModifier(MysticalCreatures.id(id), amount, AttributeModifier.Operation.ADD_VALUE);
        if (on == instance.hasModifier(modifier.id())) return;
        if (on) instance.addTransientModifier(modifier);
        else instance.removeModifier(modifier.id());
    }

    /** O colar: mais três de dano no soco, também com a manopla. */
    public static void beads(LivingEntity wearer) {
        ItemStack hand = wearer.getMainHandItem();
        modify(wearer, Attributes.ATTACK_DAMAGE, "geomancer_beads", 3.0, wearer.getItemBySlot(EquipmentSlot.HEAD).is(BEADS) && (hand.isEmpty() || hand.is(FISTS)));
    }

    /** O cinto: firme como pedra enquanto está lento. */
    public static void belt(LivingEntity wearer) {
        boolean on = wearer.getItemBySlot(EquipmentSlot.LEGS).is(BELT) && wearer.hasEffect(MobEffects.SLOWNESS);
        modify(wearer, Attributes.ARMOR, "geomancer_belt", 4.0, on);
        modify(wearer, Attributes.KNOCKBACK_RESISTANCE, "geomancer_belt", 1.0, on);
    }

    /** As sandálias: a queda vira embalo. */
    public static void landed(LivingEntity wearer, double distance) {
        if (distance > 4.0 && !wearer.level().isClientSide() && wearer.getItemBySlot(EquipmentSlot.FEET).is(SANDALS)) wearer.addEffect(new MobEffectInstance(MobEffects.SPEED, 60, 0, false, false));
    }

    public static class Belt extends Item {
        public Belt(Properties properties) {
            super(properties);
        }

        @Override
        public void inventoryTick(ItemStack stack, ServerLevel level, Entity owner, @Nullable EquipmentSlot slot) {
            if (slot == EquipmentSlot.LEGS && owner instanceof LivingEntity wearer) belt(wearer);
        }
    }

    // ---------------------------------------------------------------- a manopla e o cajado

    /** No chão de terra ou pedra ergue uma rocha, maior quanto mais se segura; no ar, mergulha na terra. Os poderes estão em {@link EarthPower}. */
    public static class Gauntlet extends Item {
        public Gauntlet(Properties properties) {
            super(properties);
        }

        @Override
        public InteractionResult useOn(UseOnContext context) {
            Player player = context.getPlayer();
            if (player == null || !EarthPower.lift(player, context.getClickedPos(), context.getClickedFace())) return InteractionResult.PASS;
            player.startUsingItem(context.getHand());
            return InteractionResult.CONSUME;
        }

        @Override
        public InteractionResult use(Level level, Player player, InteractionHand hand) {
            if (!EarthPower.dive(player, hand)) return InteractionResult.FAIL;
            player.startUsingItem(hand);
            return InteractionResult.CONSUME;
        }

        @Override
        public int getUseDuration(ItemStack stack, LivingEntity user) {
            return 72000;
        }

        @Override
        public void inventoryTick(ItemStack stack, ServerLevel level, Entity owner, @Nullable EquipmentSlot slot) {
            if (stack.getDamageValue() > 0 && !(owner instanceof Player player && EarthPower.busy(player))) stack.setDamageValue(stack.getDamageValue() - 1);
        }
    }

    public static class Staff extends Item {
        public Staff(Properties properties) {
            super(properties);
        }

        @Override
        public InteractionResult use(Level level, Player player, InteractionHand hand) {
            ItemStack stack = player.getItemInHand(hand);
            if (level instanceof ServerLevel server) {
                RockSling.cast(server, player);
                if (!player.hasInfiniteMaterials()) stack.hurtAndBreak(2, player, hand);
            }
            player.getCooldowns().addCooldown(stack, 15);
            return InteractionResult.SUCCESS;
        }
    }

    // ---------------------------------------------------------------- o rastelo

    public static class SandRake extends Item {
        public SandRake(Properties properties) {
            super(properties);
        }

        @Override
        public InteractionResult useOn(UseOnContext context) {
            Level level = context.getLevel();
            Player player = context.getPlayer();
            BlockState raked = MonasteryBlocks.raked(level.getBlockState(context.getClickedPos()), context.getHorizontalDirection());
            if (raked == null || player == null || context.getClickedFace() != net.minecraft.core.Direction.UP) return InteractionResult.PASS;
            SoundEvent sound = MysticalCreatures.sound("mowz.block.rakesand");
            if (sound != null) level.playSound(player, context.getClickedPos(), sound, SoundSource.BLOCKS, 1.0F, 1.0F);
            if (!level.isClientSide()) {
                level.setBlock(context.getClickedPos(), raked, Block.UPDATE_ALL_IMMEDIATE);
                context.getItemInHand().hurtAndBreak(1, player, context.getHand());
            }
            return InteractionResult.SUCCESS;
        }
    }
}
