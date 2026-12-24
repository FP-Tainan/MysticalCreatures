package net.mysticalcreatures.entity.ice;

import net.fabricmc.fabric.api.event.lifecycle.v1.ServerEntityEvents;
import net.minecraft.core.registries.Registries;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.goal.AvoidEntityGoal;
import net.mysticalcreatures.MysticalCreatures;
import net.mysticalcreatures.mixin.MobAccessor;

/** O medo que as feras do Ice and Fire dão: os animais correm de longe e os aldeões, de perto. */
final class Fright {
    private static final TagKey<EntityType<?>> ANIMALS = tag("fear_dragons"), VILLAGERS = tag("dragon_villagers");

    private Fright() {}

    private static TagKey<EntityType<?>> tag(String id) {
        return TagKey.create(Registries.ENTITY_TYPE, MysticalCreatures.id(id));
    }

    static boolean isVillager(PathfinderMob mob) {
        return mob.is(VILLAGERS);
    }

    static void register() {
        ServerEntityEvents.ENTITY_LOAD.register((entity, level) -> {
            if (!(entity instanceof PathfinderMob mob)) return;
            if (mob.is(VILLAGERS)) flee(mob, 8.0F, 0.8, 0.8);
            else if (mob.is(ANIMALS)) flee(mob, 30.0F, 1.0, 0.5);
        });
    }

    private static void flee(PathfinderMob mob, float distance, double far, double near) {
        ((MobAccessor) mob).mysticalcreatures$goalSelector().addGoal(1, new AvoidEntityGoal<>(mob, IceCreature.class, distance, far, near, (LivingEntity other) -> other instanceof IceCreature beast && beast.scares(mob)));
    }
}
