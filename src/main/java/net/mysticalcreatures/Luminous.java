package net.mysticalcreatures;

import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.mysticalcreatures.entity.BeastBall;

/** Registros das feras do Luminous Beasts: o projétil (bolas do yeti e da Sombra). O comportamento está em {@code Beast}. */
public final class Luminous {
    public static EntityType<BeastBall> BEAST_BALL;

    private Luminous() {}

    public static void register() {
        ResourceKey<EntityType<?>> key = ResourceKey.create(Registries.ENTITY_TYPE, MysticalCreatures.id("beast_ball"));
        BEAST_BALL = Registry.register(BuiltInRegistries.ENTITY_TYPE, key,
                EntityType.Builder.<BeastBall>of(BeastBall::new, MobCategory.MISC).sized(0.25F, 0.25F).clientTrackingRange(4).updateInterval(10).build(key));
    }
}
