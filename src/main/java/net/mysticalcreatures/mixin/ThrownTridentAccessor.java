package net.mysticalcreatures.mixin;

import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.world.entity.projectile.arrow.ThrownTrident;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;
import org.spongepowered.asm.mixin.gen.Invoker;

/** A volta ao dono e o brilho do tridente, que o jogo só arruma nos construtores do tridente dele. */
@Mixin(ThrownTrident.class)
public interface ThrownTridentAccessor {
    @Accessor("ID_LOYALTY")
    static EntityDataAccessor<Byte> mysticalcreatures$loyalty() {
        throw new AssertionError();
    }

    @Accessor("ID_FOIL")
    static EntityDataAccessor<Boolean> mysticalcreatures$foil() {
        throw new AssertionError();
    }

    @Invoker("getLoyaltyFromItem")
    byte mysticalcreatures$loyaltyOf(ItemStack stack);
}
