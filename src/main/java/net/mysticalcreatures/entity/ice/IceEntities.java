package net.mysticalcreatures.entity.ice;

import java.util.function.UnaryOperator;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.mysticalcreatures.MysticalCreatures;

/** O que o Ice and Fire põe no mundo além das criaturas, e as teclas de quem monta nelas. */
public final class IceEntities {
    public static EntityType<ThrownHippogryphEgg> HIPPOGRYPH_EGG;

    private IceEntities() {}

    public static void register() {
        RideKeys.register();
        IceMenu.register();
        HIPPOGRYPH_EGG = add("hippogryph_egg", ThrownHippogryphEgg::new, 0.5F, 0.5F, type -> type.clientTrackingRange(4).updateInterval(10));
    }

    private static <T extends Entity> EntityType<T> add(String id, EntityType.EntityFactory<T> factory, float width, float height, UnaryOperator<EntityType.Builder<T>> more) {
        ResourceKey<EntityType<?>> key = ResourceKey.create(Registries.ENTITY_TYPE, MysticalCreatures.id(id));
        return Registry.register(BuiltInRegistries.ENTITY_TYPE, key, more.apply(EntityType.Builder.of(factory, MobCategory.MISC).sized(width, height)).build(key));
    }
}
