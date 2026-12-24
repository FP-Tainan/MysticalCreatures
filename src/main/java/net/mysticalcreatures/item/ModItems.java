package net.mysticalcreatures.item;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;

import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.JukeboxSong;
import net.minecraft.world.item.Rarity;
import net.mysticalcreatures.MysticalCreatures;

/**
 * Os itens que vêm junto com as criaturas (fatia 10): os do Luminous Beasts, dos goblins, do Creep & Crop e do
 * Mythic Mounts. Cada um registra com o id do porte; a aba criativa mostra todos, na ordem do registro.
 */
public final class ModItems {
    /** Na ordem da aba criativa. */
    public static final List<Item> ALL = new ArrayList<>();

    // Discos: só os quatro com música do próprio jogo (as outras dez faixas do Luminous Beasts são de fãs, sem licença)
    public static Item MUSIC_DISC_AERIE;
    public static Item MUSIC_DISC_FIREBUGS;
    public static Item MUSIC_DISC_OS_PIANO;
    public static Item MUSIC_DISC_LEFT_TO_BLOOM;

    private ModItems() {}

    public static void register() {
        MUSIC_DISC_AERIE = disc("aerie");
        MUSIC_DISC_FIREBUGS = disc("firebugs");
        MUSIC_DISC_OS_PIANO = disc("os_piano");
        MUSIC_DISC_LEFT_TO_BLOOM = disc("left_to_bloom");
        LuminousItems.register();
        GoblinItems.register();
        ExtraItems.register();
        LizardItems.register();
        ElfItems.register();
        LegendaryItems.register();
        RareBeastItems.register();
        TavernItems.register();
        DwarfItems.register();
        MocItems.register();
        FangItems.register();
        PrimItems.register();
        MowzItems.register();
        IceItems.register();
    }

    private static Item disc(String song) {
        ResourceKey<JukeboxSong> key = ResourceKey.create(Registries.JUKEBOX_SONG, MysticalCreatures.id(song));
        return register("music_disc_" + song, Item::new, new Item.Properties().stacksTo(1).rarity(Rarity.RARE).jukeboxPlayable(key));
    }

    /** Item que não aparece na aba criativa (só desenho, como a bola de terra do yeti do deserto). */
    public static <T extends Item> T registerHidden(String id, Function<Item.Properties, T> factory, Item.Properties properties) {
        ResourceKey<Item> key = ResourceKey.create(Registries.ITEM, MysticalCreatures.id(id));
        return Registry.register(BuiltInRegistries.ITEM, key, factory.apply(properties.setId(key)));
    }

    /**
     * Peça de armadura: durabilidade (multiplicador da peça), defesa, encantabilidade (0 = não encanta na mesa),
     * resistência, repulsão, som de vestir e desenho. É o {@code humanoidArmor} do jogo sem o conserto (quem chama põe o
     * seu) e aceitando encantabilidade 0, que o jogo recusa.
     */
    public static Item.Properties armor(net.minecraft.world.item.equipment.ArmorType type, int durability, int defense, int enchantment, float toughness,
            float knockback, net.minecraft.core.Holder<net.minecraft.sounds.SoundEvent> sound, ResourceKey<net.minecraft.world.item.equipment.EquipmentAsset> asset) {
        net.minecraft.world.item.equipment.ArmorMaterial material = new net.minecraft.world.item.equipment.ArmorMaterial(durability,
                java.util.Map.of(type, defense), Math.max(enchantment, 1), sound, toughness, knockback, LuminousItems.NO_REPAIR, asset);
        Item.Properties properties = new Item.Properties().durability(type.getDurability(durability))
                .attributes(material.createAttributes(type))
                .component(net.minecraft.core.component.DataComponents.EQUIPPABLE, net.minecraft.world.item.equipment.Equippable.builder(type.getSlot())
                        .setEquipSound(sound).setAsset(asset).build())
                .dispensed(net.minecraft.core.dispenser.DispenseBehaviorIds.EQUIPMENT);
        return enchantment > 0 ? properties.enchantable(enchantment) : properties;
    }

    public static <T extends Item> T register(String id, Function<Item.Properties, T> factory, Item.Properties properties) {
        ResourceKey<Item> key = ResourceKey.create(Registries.ITEM, MysticalCreatures.id(id));
        T item = Registry.register(BuiltInRegistries.ITEM, key, factory.apply(properties.setId(key)));
        ALL.add(item);
        return item;
    }
}
