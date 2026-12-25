package net.mysticalcreatures.entity.alex;

import java.util.EnumMap;
import java.util.Map;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.mysticalcreatures.MysticalCreatures;
import net.mysticalcreatures.item.AlexItems;

/** O que as criaturas do Alex's Mobs põem no mundo além delas mesmas. */
public final class AlexEntities {
    public static EntityType<VoidPortal> VOID_PORTAL;
    private static final Map<AlexShot.Flavor, EntityType<AlexShot>> SHOTS = new EnumMap<>(AlexShot.Flavor.class);

    private AlexEntities() {}

    public static void register() {
        ResourceKey<EntityType<?>> key = ResourceKey.create(Registries.ENTITY_TYPE, MysticalCreatures.id("void_portal"));
        VOID_PORTAL = Registry.register(BuiltInRegistries.ENTITY_TYPE, key, EntityType.Builder.<VoidPortal>of(VoidPortal::new, MobCategory.MISC).sized(3.0F, 3.0F).fireImmune().clientTrackingRange(10).updateInterval(20).build(key));
        for (AlexShot.Flavor flavor : AlexShot.Flavor.values()) {
            ResourceKey<EntityType<?>> id = ResourceKey.create(Registries.ENTITY_TYPE, MysticalCreatures.id(flavor.id));
            SHOTS.put(flavor, Registry.register(BuiltInRegistries.ENTITY_TYPE, id, EntityType.Builder.<AlexShot>of(AlexShot::new, MobCategory.MISC).sized(0.5F, 0.5F).fireImmune().clientTrackingRange(8).updateInterval(2).build(id)));
        }
        ServerTickEvents.END_LEVEL_TICK.register(AlexItems::watchTheVoid);
    }

    public static EntityType<AlexShot> shot(AlexShot.Flavor flavor) {
        return SHOTS.get(flavor);
    }

    static AlexShot.Flavor flavor(EntityType<?> type) {
        for (Map.Entry<AlexShot.Flavor, EntityType<AlexShot>> entry : SHOTS.entrySet()) if (entry.getValue() == type) return entry.getKey();
        return AlexShot.Flavor.VOID;
    }
}
