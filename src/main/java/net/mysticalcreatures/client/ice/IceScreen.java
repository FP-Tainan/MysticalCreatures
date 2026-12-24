package net.mysticalcreatures.client.ice;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.GuiPipeline;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.social.EntityPortraitWidget;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.Inventory;
import net.mysticalcreatures.MysticalCreatures;
import net.mysticalcreatures.entity.ice.IceMenu;
import net.mysticalcreatures.entity.ice.IceMount;

/** A tela do inventário das montarias do Ice and Fire, no desenho do original. */
public final class IceScreen extends AbstractContainerScreen<IceMenu> {
    private static final Identifier MOUNT = MysticalCreatures.id("textures/gui/ice_mount.png"), DRAGON = MysticalCreatures.id("textures/gui/ice_dragon.png");

    public IceScreen(IceMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title, 176, menu.isDragon() ? 214 : 166);
        this.inventoryLabelY = this.imageHeight - 94;
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor graphics) {
        super.extractBackground(graphics);
        int x = (this.width - this.imageWidth) / 2, y = (this.height - this.imageHeight) / 2;
        IceMount mount = this.menu.mount();
        graphics.blit(GuiPipeline.TEXTURED, this.menu.isDragon() ? DRAGON : MOUNT, x, y, 0.0F, 0.0F, this.imageWidth, this.imageHeight, 256, 256);
        if (mount == null) return;
        if (!this.menu.isDragon()) {
            if (mount.isChested()) graphics.blit(GuiPipeline.TEXTURED, MOUNT, x + 79, y + 17, 0.0F, this.imageHeight, 90, 54, 256, 256);
            EntityPortraitWidget.extractEntityInInventoryFollowsMouse(graphics, x + 26, y + 18, x + 78, y + 70, 17.0F, 0.25F, mount);
        }
    }
}
