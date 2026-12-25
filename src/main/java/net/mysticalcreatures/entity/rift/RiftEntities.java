package net.mysticalcreatures.entity.rift;

import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.mysticalcreatures.MysticalCreatures;

/** O que os endermen das fatias 31 e 32 lançam: o projétil teimoso e as oito pérolas, que são uma entidade só (o item diz qual é). */
public final class RiftEntities {
    public static EntityType<EnderBullet> ENDER_BULLET;
    public static EntityType<RiftPearl> RIFT_PEARL;

    private RiftEntities() {}

    public static void register() {
        ENDER_BULLET = put("ender_bullet", EntityType.Builder.<EnderBullet>of(EnderBullet::new, MobCategory.MISC).sized(0.3125F, 0.3125F).clientTrackingRange(8));
        RIFT_PEARL = put("rift_pearl", EntityType.Builder.<RiftPearl>of(RiftPearl::new, MobCategory.MISC).sized(0.25F, 0.25F).clientTrackingRange(4).updateInterval(10));
        RiftFlash.register();
    }

    private static <T extends Entity> EntityType<T> put(String id, EntityType.Builder<T> builder) {
        ResourceKey<EntityType<?>> key = ResourceKey.create(Registries.ENTITY_TYPE, MysticalCreatures.id(id));
        return Registry.register(BuiltInRegistries.ENTITY_TYPE, key, builder.build(key));
    }
}
