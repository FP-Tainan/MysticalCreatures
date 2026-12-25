package net.mysticalcreatures.item;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemUseAnimation;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.component.ItemLore;
import net.minecraft.world.item.equipment.ArmorType;
import net.minecraft.world.item.equipment.EquipmentAsset;
import net.minecraft.world.item.equipment.EquipmentAssets;
import net.minecraft.world.level.Level;
import net.mysticalcreatures.MysticalCreatures;
import net.mysticalcreatures.entity.SkeletonDwarf;

/**
 * Os itens do Dwarfs Tyranny (fatia 14): as 23 gemas que os anões pedem, as três runas do golem toupeira, a coroa quebrada
 * do rei esqueleto e as duas armaduras. O mithril do original ficou de fora: onde ele entrava, entra item do jogo.
 */
public final class DwarfItems {
    /** As gemas de cada valor: incomuns (1), raras (2) e épicas (3). */
    public static final List<Item> UNCOMMON_GEMS = new ArrayList<>(), RARE_GEMS = new ArrayList<>(), EPIC_GEMS = new ArrayList<>();
    public static Item MINE_RUNE, COMBAT_RUNE, COLLECT_RUNE, BROKEN_CROWN;
    /** A ficha que mostra um ponto de reputação nas telas dos anões; não existe fora delas. */
    public static Item REPUTATION;
    /** Elmo, peitoral, calças e botas. */
    public static final List<Item> ARMOR = new ArrayList<>(), RUSTY_ARMOR = new ArrayList<>();

    private DwarfItems() {}

    static void register() {
        for (String color : List.of("pink", "green", "purple", "black", "red", "orange", "blue", "white", "yellow", "cyan")) UNCOMMON_GEMS.add(gem(color + "_nyral", Rarity.UNCOMMON));
        for (String gem : List.of("eldraz", "kataraz", "toniraz", "cacaillouxe", "retraz", "paraz", "coraz", "ferraz")) RARE_GEMS.add(gem(gem, Rarity.RARE));
        for (String gem : List.of("lumite", "gravialite", "nitrolite", "teminite", "golden_cacaillouxe")) EPIC_GEMS.add(gem(gem, Rarity.EPIC));
        MINE_RUNE = rune("mine_rune");
        COMBAT_RUNE = rune("combat_rune");
        COLLECT_RUNE = rune("collect_rune");
        BROKEN_CROWN = ModItems.register("broken_crown", BrokenCrown::new, new Item.Properties().stacksTo(1).rarity(Rarity.RARE).component(DataComponents.LORE, lore("broken_crown")));
        REPUTATION = ModItems.registerHidden("dwarf_reputation", Item::new, new Item.Properties());
        // defesa 2/6/5/2 como a do original, sem conserto; a enferrujada perde um ponto no peitoral e um nas calças e dura metade
        armor("dwarf", ARMOR, 2, 6, 5, 2, 1);
        armor("rusty_dwarf", RUSTY_ARMOR, 2, 5, 4, 2, 2);
    }

    /** Quanto vale a gema em reputação; 0 = não é gema. */
    public static int gemValue(ItemStack stack) {
        Item item = stack.getItem();
        return UNCOMMON_GEMS.contains(item) ? 1 : RARE_GEMS.contains(item) ? 2 : EPIC_GEMS.contains(item) ? 3 : 0;
    }

    public static List<Item> gems() {
        List<Item> all = new ArrayList<>(UNCOMMON_GEMS);
        all.addAll(RARE_GEMS);
        all.addAll(EPIC_GEMS);
        return all;
    }

    public static ItemLore lore(String... keys) {
        List<Component> lines = new ArrayList<>();
        for (String key : keys) lines.add(Component.translatable("tooltip.mysticalcreatures." + key).withStyle(style -> style.withColor(ChatFormatting.GRAY).withItalic(false)));
        return new ItemLore(lines);
    }

    private static Item gem(String id, Rarity rarity) {
        return ModItems.register(id, Item::new, new Item.Properties().rarity(rarity));
    }

    private static Item rune(String id) {
        return ModItems.register(id, Item::new, new Item.Properties().durability(300).component(DataComponents.ENCHANTMENT_GLINT_OVERRIDE, true).component(DataComponents.LORE, lore(id)));
    }

    private static void armor(String name, List<Item> list, int helmet, int chest, int legs, int boots, int wear) {
        ResourceKey<EquipmentAsset> asset = ResourceKey.create(EquipmentAssets.ROOT_ID, MysticalCreatures.id(name + "_armor"));
        ArmorType[] types = {ArmorType.HELMET, ArmorType.CHESTPLATE, ArmorType.LEGGINGS, ArmorType.BOOTS};
        String[] pieces = {"helmet", "chestplate", "leggings", "boots"};
        int[] defense = {helmet, chest, legs, boots};
        for (int i = 0; i < types.length; i++) {
            Item.Properties properties = ModItems.armor(types[i], 15, defense[i], 9, 0.0F, 0.0F, SoundEvents.ARMOR_EQUIP_IRON, asset);
            if (wear > 1) properties.durability(types[i].getDurability(15) / wear);
            list.add(ModItems.register(name + "_" + pieces[i], Item::new, properties));
        }
    }

    /** Segurada por um segundo, a coroa chama dois guardas anões esqueletos para o lado de quem a usa, e se gasta. */
    public static class BrokenCrown extends Item {
        public static final int USE_TICKS = 20;

        public BrokenCrown(Properties properties) {
            super(properties);
        }

        @Override
        public InteractionResult use(Level level, Player player, InteractionHand hand) {
            player.startUsingItem(hand);
            level.playSound(player, player.getX(), player.getY(), player.getZ(), SoundEvents.EVOKER_PREPARE_SUMMON, SoundSource.PLAYERS, 1.1F, 0.65F);
            return InteractionResult.CONSUME;
        }

        @Override
        public int getUseDuration(ItemStack stack, LivingEntity user) {
            return USE_TICKS;
        }

        @Override
        public ItemUseAnimation getUseAnimation(ItemStack stack) {
            return ItemUseAnimation.BOW;
        }

        @Override
        public void onUseTick(Level level, LivingEntity user, ItemStack stack, int ticksRemaining) {
            if (!(level instanceof ServerLevel server)) return;
            int spent = USE_TICKS - ticksRemaining;
            server.sendParticles(ParticleTypes.SOUL, user.getX(), user.getY() + 1.0, user.getZ(), 2, 0.5, 0.5, 0.5, 0.02);
            if (spent == 4 || spent == 10 || spent == 15 || spent == 18) {
                server.playSound(null, user.getX(), user.getY(), user.getZ(), SoundEvents.WARDEN_HEARTBEAT, SoundSource.PLAYERS, 1.0F, 0.8F + spent * 0.02F);
            }
        }

        @Override
        public ItemStack finishUsingItem(ItemStack stack, Level level, LivingEntity user) {
            if (level instanceof ServerLevel server && user instanceof Player player) {
                SkeletonDwarf.summonGuards(server, player);
                server.playSound(null, user.getX(), user.getY(), user.getZ(), SoundEvents.RESPAWN_ANCHOR_DEPLETE.value(), SoundSource.PLAYERS, 1.4F, 0.6F);
                server.playSound(null, user.getX(), user.getY(), user.getZ(), SoundEvents.EVOKER_CAST_SPELL, SoundSource.PLAYERS, 1.4F, 0.65F);
                stack.consume(1, player);
            }
            return stack;
        }
    }
}
