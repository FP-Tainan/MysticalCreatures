package net.mysticalcreatures.entity.brood;

import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.mysticalcreatures.MysticalCreatures;

/** O que as aranhas da fatia 30 põem no mundo além delas mesmas. */
public final class BroodEntities {
    public static EntityType<CactusSpine> CACTUS_SPINE;
    public static EntityType<IceSnowball> ICE_SNOWBALL;

    private BroodEntities() {}

    public static void register() {
        CACTUS_SPINE = put("cactus_spine", EntityType.Builder.<CactusSpine>of(CactusSpine::new, MobCategory.MISC).sized(0.3F, 0.3F).clientTrackingRange(4).updateInterval(20));
        ICE_SNOWBALL = put("ice_snowball", EntityType.Builder.<IceSnowball>of(IceSnowball::new, MobCategory.MISC).sized(0.25F, 0.25F).clientTrackingRange(4).updateInterval(10));
        BroodEffects.registerEvents();
        Pollen.register();
    }

    private static <T extends Entity> EntityType<T> put(String id, EntityType.Builder<T> builder) {
        ResourceKey<EntityType<?>> key = ResourceKey.create(Registries.ENTITY_TYPE, MysticalCreatures.id(id));
        return Registry.register(BuiltInRegistries.ENTITY_TYPE, key, builder.build(key));
    }
}
