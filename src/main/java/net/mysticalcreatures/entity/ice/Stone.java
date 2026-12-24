package net.mysticalcreatures.entity.ice;

import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import net.mysticalcreatures.MysticalCreatures;

/** Virar pedra: quem pode, e o que fica no lugar. */
public final class Stone {
    /** Chefes e quem já é de pedra ou de espírito: o olhar que petrifica não os pega. */
    private static final TagKey<EntityType<?>> IMMUNE = TagKey.create(Registries.ENTITY_TYPE, MysticalCreatures.id("immune_to_stone"));

    private Stone() {}

    public static boolean canTurn(Entity victim) {
        return victim instanceof LivingEntity body && body.isAlive() && !body.is(IMMUNE) && !(body instanceof IceCreature beast && !beast.turnsToStone()) && !(body instanceof Player player && (player.isCreative() || player.isSpectator()));
    }

    /** Deixa a estátua no lugar dele. A criatura some sem saque; o jogador fica, para quem o petrificou matá-lo. */
    public static StoneStatue turn(ServerLevel level, LivingEntity victim) {
        victim.setDeltaMovement(Vec3.ZERO);
        SoundEvent sound = MysticalCreatures.sound("ice.turn_stone");
        if (sound != null) level.playSound(null, victim.getX(), victim.getY(), victim.getZ(), sound, victim.getSoundSource(), 1.0F, 1.0F);
        StoneStatue statue = StoneStatue.of(victim);
        level.addFreshEntity(statue);
        if (!(victim instanceof Player)) victim.discard();
        return statue;
    }
}
