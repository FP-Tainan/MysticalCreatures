package net.mysticalcreatures.mixin;

import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.AnvilMenu;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.inventory.DataSlot;
import net.minecraft.world.inventory.ItemCombinerMenu;
import net.minecraft.world.inventory.ItemCombinerMenuSlotDefinition;
import net.minecraft.world.inventory.MenuType;
import net.mysticalcreatures.item.SmallItems;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** A bigorna junta os livros de cura e forra a armadura com a pele do iéti. */
@Mixin(AnvilMenu.class)
abstract class AnvilMenuMixin extends ItemCombinerMenu {
    @Shadow
    private int repairItemCountCost;
    @Shadow
    @Final
    private DataSlot cost;
    @Shadow
    private boolean onlyRenaming;

    private AnvilMenuMixin(MenuType<?> type, int id, Inventory inventory, ContainerLevelAccess access, ItemCombinerMenuSlotDefinition slots) {
        super(type, id, inventory, access, slots);
    }

    @Inject(method = "createResult", at = @At("HEAD"), cancellable = true)
    private void mysticalcreatures$forge(CallbackInfo info) {
        SmallItems.Forged forged = SmallItems.forge(this.inputSlots.getItem(0), this.inputSlots.getItem(1));
        if (forged == null) return;
        this.onlyRenaming = false;
        this.repairItemCountCost = 1;
        this.cost.set(forged.price());
        this.resultSlots.setItem(0, forged.result());
        this.broadcastChanges();
        info.cancel();
    }
}
