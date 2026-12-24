package net.mysticalcreatures.item;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Unit;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.ToolMaterial;
import net.minecraft.world.item.equipment.ArmorType;
import net.minecraft.world.item.equipment.EquipmentAssets;
import net.minecraft.world.level.Level;
import net.mysticalcreatures.MysticalCreatures;
import net.mysticalcreatures.block.MonasteryBlocks;
import net.mysticalcreatures.entity.mowz.AxeAttack;
import net.mysticalcreatures.entity.mowz.IceBreath;
import org.jspecify.annotations.Nullable;

/** Os itens do Mowzie's Mobs que as criaturas das fatias 19 e 20 soltam, com o poder de cada um. */
public final class MowzItems {
    public static Item WROUGHT_AXE, WROUGHT_HELMET, ICE_CRYSTAL, MUSIC_DISC_PETIOLE;

    /** Todos, na ordem em que aparecem. */
    public static final List<Item> ALL = new ArrayList<>();

    private MowzItems() {}

    static <T extends Item> T register(String id, Function<Item.Properties, T> factory, Item.Properties properties) {
        T item = ModItems.register(id, factory, properties);
        ALL.add(item);
        return item;
    }

    static void register() {
        // 9 de dano e 0,9 golpe por segundo, e nunca quebra
        WROUGHT_AXE = register("wrought_axe", WroughtAxe::new, new Item.Properties().axe(ToolMaterial.IRON, 6.0F, -3.1F).rarity(Rarity.UNCOMMON).component(DataComponents.UNBREAKABLE, Unit.INSTANCE)
                .component(DataComponents.LORE, DwarfItems.lore("never_breaks", "wrought_axe_swing", "wrought_axe_slam")));
        WROUGHT_HELMET = register("wrought_helmet", Item::new, ModItems.armor(ArmorType.HELMET, 15, 2, 9, 0.0F, 0.1F, SoundEvents.ARMOR_EQUIP_IRON,
                ResourceKey.create(EquipmentAssets.ROOT_ID, MysticalCreatures.id("wrought_helmet"))).rarity(Rarity.UNCOMMON).component(DataComponents.UNBREAKABLE, Unit.INSTANCE)
                .component(DataComponents.LORE, DwarfItems.lore("never_breaks")));
        ICE_CRYSTAL = register("ice_crystal", IceCrystal::new, new Item.Properties().durability(IceCrystal.CHARGE).rarity(Rarity.RARE)
                .component(DataComponents.LORE, DwarfItems.lore("ice_crystal", "ice_crystal_recharge")));
        MUSIC_DISC_PETIOLE = register("music_disc_petiole", Item::new, new Item.Properties().stacksTo(1).rarity(Rarity.RARE)
                .jukeboxPlayable(ResourceKey.create(Registries.JUKEBOX_SONG, MysticalCreatures.id("petiole"))));
        TribeItems.register();
        WildItems.register();
        EarthItems.register();
        MonasteryBlocks.register();
        for (net.minecraft.world.level.block.Block block : List.of(MonasteryBlocks.GONG, MonasteryBlocks.RAKED_SAND, MonasteryBlocks.RED_RAKED_SAND)) ALL.add(block.asItem());
    }

    /** Com o golpe carregado, o botão direito varre um arco largo; agachado, racha o chão. */
    public static class WroughtAxe extends Item {
        public WroughtAxe(Properties properties) {
            super(properties);
        }

        @Override
        public InteractionResult use(Level level, Player player, InteractionHand hand) {
            ItemStack stack = player.getItemInHand(hand);
            if (hand != InteractionHand.MAIN_HAND || player.getAttackStrengthScale(0.5F) < 1.0F) return InteractionResult.PASS;
            if (level instanceof ServerLevel server) AxeAttack.swing(server, player, stack, player.isShiftKeyDown() && player.onGround());
            player.getCooldowns().addCooldown(stack, AxeAttack.SLAM);
            return InteractionResult.SUCCESS;
        }

        @Override
        public void hurtEnemy(ItemStack stack, LivingEntity target, LivingEntity attacker) {
            super.hurtEnemy(stack, target, attacker);
            if (!target.level().isClientSide()) target.playSound(SoundEvents.ANVIL_LAND, 0.3F, 0.5F);
        }
    }

    /** Segurado, sopra gelo enquanto tem carga; guardado, se recarrega sozinho. */
    public static class IceCrystal extends Item {
        static final int CHARGE = 600;

        public IceCrystal(Properties properties) {
            super(properties);
        }

        @Override
        public InteractionResult use(Level level, Player player, InteractionHand hand) {
            ItemStack stack = player.getItemInHand(hand);
            if (stack.getDamageValue() + 5 >= stack.getMaxDamage()) return InteractionResult.FAIL;
            stack.setDamageValue(stack.getDamageValue() + 5);
            player.startUsingItem(hand);
            if (level instanceof ServerLevel server) server.addFreshEntity(IceBreath.of(player));
            return InteractionResult.CONSUME;
        }

        @Override
        public void onUseTick(Level level, LivingEntity user, ItemStack stack, int left) {
            if (level.isClientSide()) return;
            // cinco de carga por tick: seis segundos de sopro
            stack.setDamageValue(stack.getDamageValue() + 5);
            if (stack.getDamageValue() + 5 >= stack.getMaxDamage()) user.stopUsingItem();
        }

        @Override
        public int getUseDuration(ItemStack stack, LivingEntity user) {
            return 72000;
        }

        @Override
        public void inventoryTick(ItemStack stack, ServerLevel level, Entity owner, @Nullable EquipmentSlot slot) {
            if (stack.getDamageValue() > 0 && !(owner instanceof LivingEntity living && living.isUsingItem() && living.getUseItem() == stack)) stack.setDamageValue(stack.getDamageValue() - 1);
        }
    }
}
