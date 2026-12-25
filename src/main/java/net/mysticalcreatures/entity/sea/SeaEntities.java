package net.mysticalcreatures.entity.sea;

import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;

import net.mysticalcreatures.MysticalCreatures;

/** O que as criaturas do mar põem no mundo além delas mesmas. */
public final class SeaEntities {
    public static EntityType<Sonar> SONAR;

    private SeaEntities() {}

    public static void register() {
        ResourceKey<EntityType<?>> key = ResourceKey.create(Registries.ENTITY_TYPE, MysticalCreatures.id("colossoteus_sonar"));
        SONAR = Registry.register(BuiltInRegistries.ENTITY_TYPE, key, EntityType.Builder.<Sonar>of(Sonar::new, MobCategory.MISC).sized(1.4F, 1.4F).fireImmune().clientTrackingRange(8).updateInterval(1).build(key));
        SeaEffects.register();
        Mermorph.register();
    }
}
