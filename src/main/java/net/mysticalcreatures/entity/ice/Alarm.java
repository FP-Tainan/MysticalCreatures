package net.mysticalcreatures.entity.ice;

import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.minecraft.core.registries.Registries;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.player.Player;
import net.mysticalcreatures.MysticalCreatures;

/** Quem mexe com uma galinha chama as cocatrizes de perto; quem mexe com um aldeão, os anfiteros. */
public final class Alarm {
    static final TagKey<EntityType<?>> CHICKENS = TagKey.create(Registries.ENTITY_TYPE, MysticalCreatures.id("chickens"));

    private Alarm() {}

    static void register() {
        ServerLivingEntityEvents.AFTER_DAMAGE.register((victim, source, before, taken, blocked) -> {
            if (source.getEntity() instanceof LivingEntity attacker) raise(victim, attacker);
        });
    }

    /** Ele acaba de ferir a vítima, ou de escolhê-la como alvo. */
    public static void raise(LivingEntity victim, LivingEntity attacker) {
        if (victim.level().isClientSide() || victim == attacker) return;
        if (victim.is(CHICKENS)) call(Cockatrice.class, victim, attacker, 32.0, 10.0);
        else if (victim instanceof PathfinderMob mob && Fright.isVillager(mob)) call(Amphithere.class, victim, attacker, 48.0, 48.0);
        else if (victim.is(Cyclops.SHEEP) && attacker instanceof Player) call(Cyclops.class, victim, attacker, 17.0, 17.0);
    }

    private static <T extends IceCreature> void call(Class<T> guards, LivingEntity victim, LivingEntity attacker, double range, double height) {
        if (guards.isInstance(attacker) || attacker instanceof Player player && (player.isCreative() || player.isSpectator())) return;
        for (Mob guard : victim.level().getEntitiesOfClass(guards, victim.getBoundingBox().inflate(range, height, range))) {
            if (!guard.isAlliedTo(attacker) && !(guard instanceof Cyclops cyclops && cyclops.isBlind())) guard.setTarget(attacker);
        }
    }
}
