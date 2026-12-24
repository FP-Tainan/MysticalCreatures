package net.mysticalcreatures.entity.saint;

import java.util.function.UnaryOperator;

import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;

import net.mysticalcreatures.MysticalCreatures;

/** O que os dragões do Saint's Dragons atiram e fazem brotar do chão, e o Mossback em pleno arremesso. */
public final class SaintEntities {
    public static EntityType<SaintShot> MAGMA, FIREBALL, VENOM, ROCK;
    public static EntityType<SaintSpike> MAGMA_PILLAR, AMETHYST_PILLAR, VENOM_SPINE;

    private SaintEntities() {}

    public static void register() {
        MAGMA = shot("saint_magma", 0.8F);
        FIREBALL = shot("saint_fireball", 1.6F);
        VENOM = shot("saint_venom", 1.0F);
        ROCK = shot("saint_rock", 0.9F);
        MAGMA_PILLAR = spike("saint_magma_pillar", 1.6F, 3.6F);
        AMETHYST_PILLAR = spike("saint_amethyst_pillar", 1.0F, 2.2F);
        VENOM_SPINE = spike("saint_venom_spine", 0.6F, 2.0F);
    }

    private static EntityType<SaintShot> shot(String id, float size) {
        return add(id, SaintShot::new, size, size, type -> type.fireImmune().clientTrackingRange(8).updateInterval(1));
    }

    private static EntityType<SaintSpike> spike(String id, float width, float height) {
        return add(id, SaintSpike::new, width, height, type -> type.noSave().noSummon().fireImmune().clientTrackingRange(8).updateInterval(20));
    }

    private static <T extends Entity> EntityType<T> add(String id, EntityType.EntityFactory<T> factory, float width, float height, UnaryOperator<EntityType.Builder<T>> more) {
        ResourceKey<EntityType<?>> key = ResourceKey.create(Registries.ENTITY_TYPE, MysticalCreatures.id(id));
        return Registry.register(BuiltInRegistries.ENTITY_TYPE, key, more.apply(EntityType.Builder.of(factory, MobCategory.MISC).sized(width, height)).build(key));
    }
}
