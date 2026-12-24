package net.mysticalcreatures.item;

import net.minecraft.core.registries.Registries;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.mysticalcreatures.MysticalCreatures;

/** O que cada criatura do Ice and Fire come, segue ou aceita. */
public final class IceTags {
    public static final TagKey<Item> BREED_HIPPOGRYPH = item("breed_hippogryph"), TAME_HIPPOGRYPH = item("tame_hippogryph"), TEMPT_HIPPOGRYPH = item("tempt_hippogryph");
    public static final TagKey<Item> BREED_AMPHITHERE = item("breed_amphithere"), HEAL_AMPHITHERE = item("heal_amphithere");
    public static final TagKey<Item> BREED_HIPPOCAMPUS = item("breed_hippocampus"), HEAL_HIPPOCAMPUS = item("heal_hippocampus"), TEMPT_HIPPOCAMPUS = item("tempt_hippocampus");

    /** O que mata a fome dos dragões, o que só o de gelo aceita, e o que os atrai. */
    public static final TagKey<Item> DRAGON_FOOD = item("dragon_food_meat"), DRAGON_FISH = item("dragon_food_fish"), TEMPT_DRAGON = item("tempt_dragon");

    /** O que cura e o que amansa a pixie, e o que a cocatriz come. */
    public static final TagKey<Item> HEAL_PIXIE = item("heal_pixie"), TAME_PIXIE = item("tame_pixie"), HEAL_COCKATRICE = item("heal_cockatrice");

    /** O que conserta as armas do troll. */
    public static final TagKey<Item> TROLL_WEAPON_REPAIR = item("troll_weapon_repair");

    private IceTags() {}

    private static TagKey<Item> item(String id) {
        return TagKey.create(Registries.ITEM, MysticalCreatures.id(id));
    }
}
