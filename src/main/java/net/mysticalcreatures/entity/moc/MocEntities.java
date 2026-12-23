package net.mysticalcreatures.entity.moc;

import net.fabricmc.fabric.api.object.builder.v1.entity.FabricDefaultAttributeRegistry;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.mysticalcreatures.MysticalCreatures;

/** O que o Mo'Creatures põe no mundo além das criaturas: o bloco arremessado e o ovo que choca. */
public final class MocEntities {
    public static EntityType<ThrownRock> ROCK;
    public static EntityType<MocEgg> EGG;

    private MocEntities() {}

    public static void register() {
        ResourceKey<EntityType<?>> rock = ResourceKey.create(Registries.ENTITY_TYPE, MysticalCreatures.id("thrown_rock"));
        ROCK = Registry.register(BuiltInRegistries.ENTITY_TYPE, rock, EntityType.Builder.<ThrownRock>of(ThrownRock::new, MobCategory.MISC).sized(1.0F, 1.0F)
                .clientTrackingRange(6).updateInterval(1).fireImmune().build(rock));
        ResourceKey<EntityType<?>> egg = ResourceKey.create(Registries.ENTITY_TYPE, MysticalCreatures.id("creature_egg"));
        EGG = Registry.register(BuiltInRegistries.ENTITY_TYPE, egg, EntityType.Builder.<MocEgg>of(MocEgg::new, MobCategory.MISC).sized(0.25F, 0.25F)
                .clientTrackingRange(6).fireImmune().build(egg));
        FabricDefaultAttributeRegistry.register(EGG, MocEgg.attributes().build());
    }
}
