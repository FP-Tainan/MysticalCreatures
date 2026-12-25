package net.mysticalcreatures.entity.small;

import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.mysticalcreatures.MysticalCreatures;

/** O que as criaturas da fatia 29 põem no mundo além delas mesmas. */
public final class SmallEntities {
    public static EntityType<CactemSpear> CACTEM_SPEAR;

    private SmallEntities() {}

    public static void register() {
        ResourceKey<EntityType<?>> key = ResourceKey.create(Registries.ENTITY_TYPE, MysticalCreatures.id("cactem_spear"));
        CACTEM_SPEAR = Registry.register(BuiltInRegistries.ENTITY_TYPE, key, EntityType.Builder.<CactemSpear>of(CactemSpear::new, MobCategory.MISC).sized(0.5F, 0.5F).clientTrackingRange(6).updateInterval(20).build(key));
        SmallEffects.register();
        Sporeling.register();
        BeeGuard.register();
    }
}
