package net.mysticalcreatures.item;

import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.fabricmc.fabric.api.event.player.AttackEntityCallback;
import net.fabricmc.fabric.api.event.player.PlayerBlockBreakEvents;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.fabricmc.fabric.api.event.player.UseItemCallback;
import net.fabricmc.fabric.api.registry.FlammableBlockRegistry;
import net.minecraft.core.component.DataComponents;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.Unit;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.decoration.ItemFrame;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.equipment.ArmorType;
import net.minecraft.world.item.equipment.EquipmentAssets;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.mysticalcreatures.MysticalCreatures;
import net.mysticalcreatures.block.ModBlocks;
import net.mysticalcreatures.entity.mowz.Umvuthana;
import net.mysticalcreatures.entity.mowz.Umvuthi;
import org.jspecify.annotations.Nullable;

/** O que é dos Umvuthana: as seis máscaras, a Máscara do Sol do chefe e o tronco talhado do bosque deles. */
public final class TribeItems {
    private static final Map<Umvuthana.Mask, Item> MASKS = new EnumMap<>(Umvuthana.Mask.class);
    public static Item SOL_VISAGE;
    public static Block CLAWED_LOG;

    /** O que o povo não deixa ninguém trazer para o bosque. */
    private static final Set<Item> THREATS = Set.of(Items.FLINT_AND_STEEL, Items.FIRE_CHARGE, Items.TNT_MINECART, Items.TNT, Items.RESPAWN_ANCHOR, Items.DISPENSER, Items.CACTUS);
    /** Do que o bosque é feito. */
    private static final Set<Block> GROVE = Set.of(Blocks.GOLD_BLOCK, Blocks.DYED_TERRACOTTA.pick(DyeColor.RED), Blocks.DYED_TERRACOTTA.pick(DyeColor.LIGHT_GRAY), Blocks.SMOOTH_RED_SANDSTONE, Blocks.SMOOTH_RED_SANDSTONE_SLAB, Blocks.SMOOTH_RED_SANDSTONE_STAIRS, Blocks.CAMPFIRE,
            Blocks.IRON_BARS, Blocks.SKELETON_SKULL, Blocks.TORCH, Blocks.WALL_TORCH, Blocks.CHEST);

    private TribeItems() {}

    /** Uma das seis máscaras ou a do sol: quem a veste é do povo. */
    public static boolean isMask(ItemStack stack) {
        return stack.getItem() instanceof MaskItem || stack.is(SOL_VISAGE);
    }

    public static Item mask(Umvuthana.Mask mask) {
        return MASKS.get(mask);
    }

    static void register() {
        for (Umvuthana.Mask mask : Umvuthana.Mask.values()) {
            String id = "umvuthana_mask_" + mask.id();
            MASKS.put(mask, MowzItems.register(id, properties -> new MaskItem(mask, properties), ModItems.armor(ArmorType.HELMET, 5, 1, 15, 0.0F, 0.0F, SoundEvents.ARMOR_EQUIP_LEATHER,
                    ResourceKey.create(EquipmentAssets.ROOT_ID, MysticalCreatures.id(id))).component(DataComponents.LORE, DwarfItems.lore(id, "umvuthana_mask"))));
        }
        SOL_VISAGE = MowzItems.register("sol_visage", Item::new, ModItems.armor(ArmorType.HELMET, 7, 2, 25, 0.0F, 0.0F, SoundEvents.ARMOR_EQUIP_GOLD,
                ResourceKey.create(EquipmentAssets.ROOT_ID, MysticalCreatures.id("sol_visage"))).rarity(Rarity.RARE).component(DataComponents.UNBREAKABLE, Unit.INSTANCE)
                .component(DataComponents.LORE, DwarfItems.lore("never_breaks", "sol_visage_summon", "sol_visage_recall")));
        CLAWED_LOG = ModBlocks.registerWithItem("clawed_log", Block::new, BlockBehaviour.Properties.ofFullCopy(Blocks.ACACIA_PLANKS), new Item.Properties());
        MowzItems.ALL.add(CLAWED_LOG.asItem());
        FlammableBlockRegistry.getDefaultInstance().add(CLAWED_LOG, 5, 5);
        watch();
    }

    /** O que irrita o povo, e a ordem de ataque para os que saíram das máscaras. */
    private static void watch() {
        AttackEntityCallback.EVENT.register((player, level, hand, target, hit) -> {
            if (level.isClientSide() || player.isSpectator()) return InteractionResult.PASS;
            if (target instanceof Umvuthi || target instanceof Umvuthana one && one.devoted() || target instanceof ItemFrame frame && frame.getItem().getItem() instanceof MaskItem) Umvuthana.anger(player);
            if (target instanceof LivingEntity victim) Umvuthana.sic(player, victim);
            return InteractionResult.PASS;
        });
        UseBlockCallback.EVENT.register((player, level, hand, hit) -> {
            if (!level.isClientSide() && !player.isSpectator() && (level.getBlockState(hit.getBlockPos()).getBlock() instanceof ChestBlock || THREATS.contains(player.getItemInHand(hand).getItem()))) Umvuthana.anger(player);
            return InteractionResult.PASS;
        });
        UseItemCallback.EVENT.register((player, level, hand) -> {
            if (!level.isClientSide() && !player.isSpectator() && player.getItemInHand(hand).is(Items.LAVA_BUCKET)) Umvuthana.anger(player);
            return InteractionResult.PASS;
        });
        PlayerBlockBreakEvents.AFTER.register((level, player, pos, state, entity) -> {
            if (sacred(state)) Umvuthana.anger(player);
        });
    }

    private static boolean sacred(BlockState state) {
        return GROVE.contains(state.getBlock()) || state.is(CLAWED_LOG) || state.is(BlockTags.PLANKS) || state.is(BlockTags.LOGS) || state.is(BlockTags.LEAVES);
    }

    /** Vestida, dá o poder dela; usada por quem veste a Máscara do Sol, vira um seguidor. */
    public static class MaskItem extends Item {
        public final Umvuthana.Mask mask;

        public MaskItem(Umvuthana.Mask mask, Properties properties) {
            super(properties);
            this.mask = mask;
        }

        @Override
        public InteractionResult use(Level level, Player player, InteractionHand hand) {
            if (!player.getItemBySlot(EquipmentSlot.HEAD).is(SOL_VISAGE)) return super.use(level, player, hand);
            if (level instanceof ServerLevel server) {
                ItemStack stack = player.getItemInHand(hand);
                if (!Umvuthana.unmask(server, player, stack, this.mask)) return InteractionResult.FAIL;
                stack.consume(1, player);
            }
            return InteractionResult.SUCCESS;
        }

        @Override
        public void inventoryTick(ItemStack stack, ServerLevel level, Entity owner, @Nullable EquipmentSlot slot) {
            if (slot != EquipmentSlot.HEAD || !(owner instanceof LivingEntity wearer)) return;
            // a vida extra não se renova a cada tick, senão os corações a mais voltariam vazios
            MobEffectInstance now = wearer.getEffect(this.mask.gift);
            if (now == null || now.getAmplifier() == 0 && now.getDuration() < 30 && !now.isInfiniteDuration()) wearer.addEffect(new MobEffectInstance(this.mask.gift, 50, 0, true, false, true));
        }
    }

    /** Todas as máscaras, na ordem das receitas de poder. */
    public static List<Item> masks() {
        return List.copyOf(MASKS.values());
    }
}
