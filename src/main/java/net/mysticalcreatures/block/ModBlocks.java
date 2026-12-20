package net.mysticalcreatures.block;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;

import net.minecraft.ChatFormatting;
import net.minecraft.core.Registry;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.component.ItemLore;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.sounds.BlockSoundSets;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.properties.NoteBlockInstrument;
import net.minecraft.world.level.material.PushReaction;
import net.minecraft.world.level.block.sounds.BlockSoundSet;
import net.mysticalcreatures.MysticalCreatures;
import net.mysticalcreatures.item.ModItems;

/**
 * Os blocos que vêm com os itens (fatia 10): troféus do Luminous Beasts, couros e crânio dos goblins, penas; e as
 * estátuas de gnomo das aldeias (fatia 11).
 */
public final class ModBlocks {
    /** Troféu de cada criatura do Luminous Beasts, pelo id dela no porte. */
    public static final Map<String, Block> TROPHIES = new LinkedHashMap<>();

    /** A estátua de cada gnomo, pelo id dele. */
    public static final Map<String, Block> GNOME_STATUES = new LinkedHashMap<>();
    public static BlockEntityType<GnomeStatueBlockEntity> GNOME_STATUE;
    /** O estandarte dos homens-lagarto, das torres do acampamento e das costas do porta-estandarte. */
    public static Block LIZARD_BANNER;
    public static BlockEntityType<LizardBannerBlockEntity> LIZARD_BANNER_ENTITY;

    private ModBlocks() {}

    public static void register() {
        // dureza 1 e resistência 10 em todos; o som, a lava e o baixo do bloco de notas mudam por troféu
        trophy("yeti", "yeti_trophy", BlockSoundSets.WOOD, false, 0);
        trophy("arid_yeti", "arid_yeti_trophy", BlockSoundSets.WOOD, false, 0);
        trophy("tree_ent", "tree_ent_trophy", BlockSoundSets.WOOD, false, 0);
        trophy("cherry_tree_ent", "cherry_tree_ent_trophy", BlockSoundSets.WOOD, true, 0);
        trophy("gilded_ent", "gilded_ent_trophy", BlockSoundSets.GILDED_BLACKSTONE, false, 10);
        trophy("mummy", "mummy_trophy", BlockSoundSets.STONE, false, 0);
        trophy("red_mummy", "red_mummy_trophy", BlockSoundSets.STONE, false, 0);
        trophy("bone_stalker", "bone_stalker_trophy", BlockSoundSets.WOOD, true, 0);
        trophy("bogged_bone_stalker", "bogged_bone_stalker_trophy", BlockSoundSets.MUD, true, 0);
        trophy("the_furnace", "furnace_trophy", BlockSoundSets.NETHER_BRICKS, false, 0);
        trophy("soul_furnace", "soul_furnace_trophy", BlockSoundSets.NETHER_BRICKS, false, 0);
        trophy("horseless_headsman", "horseless_headsman_trophy", BlockSoundSets.STONE, false, 0);
        trophy("scarecrow", "scarecrow_trophy", BlockSoundSets.GRASS, false, 0);
        trophy("hermit_king", "hermit_king_trophy", BlockSoundSets.WOOD, false, 0);
        trophy("golden_hermit_king", "golden_hermit_king_trophy", BlockSoundSets.WOOD, false, 0);
        trophy("piglin_executioner", "executioner_trophy", BlockSoundSets.NETHER_BRICKS, true, 0);
        trophy("basalt_executioner", "basalt_executioner_trophy", BlockSoundSets.BASALT, true, 0);
        trophy("vile_gator", "vile_gator_trophy", BlockSoundSets.WOOD, false, 0);
        trophy("frigid_gator", "frigid_gator_trophy", BlockSoundSets.GLASS, false, 0);
        trophy("witch_doctor", "witch_doctor_trophy", BlockSoundSets.WOOD, false, 0);
        trophy("woodland_witch_doctor", "woodland_witch_doctor_trophy", BlockSoundSets.WOOD, false, 0);

        // estátuas de gnomo: dureza 1,5 e som de madeira, como no original; sem saque nem receita (quebrada, some)
        for (String gnome : List.of("warrior_gnome", "archer_gnome", "healing_gnome")) {
            BlockBehaviour.Properties properties = BlockBehaviour.Properties.of().strength(1.5F).sound(BlockSoundSets.WOOD).noOcclusion();
            GNOME_STATUES.put(gnome, registerWithItem(gnome + "_statue", p -> new GnomeStatueBlock(gnome, p), properties, new Item.Properties()));
        }
        GNOME_STATUE = Registry.register(BuiltInRegistries.BLOCK_ENTITY_TYPE, MysticalCreatures.id("gnome_statue"),
                new BlockEntityType<>(GnomeStatueBlockEntity::new, Set.copyOf(GNOME_STATUES.values())));

        // estandarte dos homens-lagarto: madeira, dureza 1, empilha 16, sem receita, como no tral
        LIZARD_BANNER = registerWithItem("lizard_banner", LizardBannerBlock::new,
                BlockBehaviour.Properties.of().strength(1.0F).sound(BlockSoundSets.WOOD).noOcclusion().ignitedByLava(),
                new Item.Properties().stacksTo(16).rarity(net.minecraft.world.item.Rarity.UNCOMMON).component(DataComponents.LORE, new ItemLore(List.of(
                        Component.translatable("tooltip.mysticalcreatures.lizard_banner").withStyle(ChatFormatting.GRAY)))));
        LIZARD_BANNER_ENTITY = Registry.register(BuiltInRegistries.BLOCK_ENTITY_TYPE, MysticalCreatures.id("lizard_banner"),
                new BlockEntityType<>(LizardBannerBlockEntity::new, Set.of(LIZARD_BANNER)));
    }

    private static void trophy(String creature, String id, ResourceKey<BlockSoundSet> sound, boolean wooden, int light) {
        BlockBehaviour.Properties properties = BlockBehaviour.Properties.of()
                .strength(1.0F, 10.0F)
                .sound(sound)
                .noOcclusion()
                .pushReaction(PushReaction.POPPED)
                .isRedstoneConductor((state, level, pos) -> false)
                .lightLevel(state -> light);
        if (wooden) properties = properties.ignitedByLava().instrument(NoteBlockInstrument.BASS);
        else properties = properties.instrument(NoteBlockInstrument.BASEDRUM);
        List<Component> lore = new ArrayList<>();
        lore.add(Component.translatable("tooltip.mysticalcreatures.trophy").withStyle(style -> style.withColor(ChatFormatting.GOLD).withItalic(false)));
        if (light > 0) lore.add(Component.translatable("tooltip.mysticalcreatures.gilded_ent_trophy").withStyle(style -> style.withColor(ChatFormatting.AQUA).withItalic(false)));
        Block block = registerWithItem(id, TrophyBlock::new, properties, new Item.Properties().component(DataComponents.LORE, new ItemLore(lore)));
        TROPHIES.put(creature, block);
    }

    public static <T extends Block> T registerWithItem(String id, Function<BlockBehaviour.Properties, T> factory, BlockBehaviour.Properties properties,
                                                       Item.Properties itemProperties) {
        ResourceKey<Block> key = ResourceKey.create(Registries.BLOCK, MysticalCreatures.id(id));
        T block = Registry.register(BuiltInRegistries.BLOCK, key, factory.apply(properties.setId(key)));
        ModItems.register(id, p -> new BlockItem(block, p), itemProperties.useBlockDescriptionPrefix());
        return block;
    }
}
