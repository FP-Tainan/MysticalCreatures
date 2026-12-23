package net.mysticalcreatures.entity;

import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.mysticalcreatures.MysticalCreatures;

/** O registro do que os anões do Dwarfs Tyranny (fatia 14) têm além das criaturas: reputação, missões, tambor, patrulhas e o martelo. */
public final class Dwarfs {
    public static EntityType<DwarfHammer> HAMMER;

    private Dwarfs() {}

    /** Depois dos blocos: o tambor vira ponto de interesse. */
    public static void register() {
        ResourceKey<EntityType<?>> key = ResourceKey.create(Registries.ENTITY_TYPE, MysticalCreatures.id("dwarf_hammer"));
        HAMMER = Registry.register(BuiltInRegistries.ENTITY_TYPE, key,
                EntityType.Builder.<DwarfHammer>of(DwarfHammer::new, MobCategory.MISC).sized(0.5F, 0.5F).clientTrackingRange(4).updateInterval(20).build(key));
        Dwarf.register();
        DwarfReputation.register();
        DwarfQuests.register();
        DwarfColony.register();
        DwarfPatrols.register();
        GolemMole.register();
    }
}
