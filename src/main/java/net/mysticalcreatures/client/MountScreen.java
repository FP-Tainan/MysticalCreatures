package net.mysticalcreatures.client;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.GuiPipeline;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.social.EntityPortraitWidget;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.Inventory;
import net.mysticalcreatures.MysticalCreatures;
import net.mysticalcreatures.entity.MountCreature;
import net.mysticalcreatures.entity.MountMenu;

/** A tela da montaria com os três fundos do original: até 5 colunas, até 9 e a grande de 6 fileiras. */
public final class MountScreen extends AbstractContainerScreen<MountMenu> {
    private static final Identifier SMALL = MysticalCreatures.id("textures/gui/mount_horse.png");
    private static final Identifier MEDIUM = MysticalCreatures.id("textures/gui/mount_horse3.png");
    private static final Identifier BIG = MysticalCreatures.id("textures/gui/mount_horse5.png");

    public MountScreen(MountMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title, menu.columns() > 5 ? 248 : 176, menu.columns() > 9 ? 219 : 166);
        if (menu.columns() > 9) {
            this.titleLabelY = 9;
            this.inventoryLabelX = 44;
            this.inventoryLabelY = 127;
        } else if (menu.columns() > 5) {
            this.inventoryLabelX = 44;
        }
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor graphics) {
        super.extractBackground(graphics);
        int x = (this.width - this.imageWidth) / 2;
        int y = (this.height - this.imageHeight) / 2;
        int columns = this.menu.columns();
        Identifier texture = columns > 9 ? BIG : columns > 5 ? MEDIUM : SMALL;
        graphics.blit(GuiPipeline.TEXTURED, texture, x, y, 0.0F, 0.0F, this.imageWidth, this.imageHeight, 256, 256);
        MountCreature mount = this.menu.mount();
        if (columns > 9) {
            graphics.blit(GuiPipeline.TEXTURED, texture, x + 79, y + 17, 43.0F, 137.0F, 163, 54, 256, 256);
            graphics.blit(GuiPipeline.TEXTURED, texture, x + 79, y + 17 + 54, 43.0F, 137.0F, 163, 54, 256, 256);
            graphics.blit(GuiPipeline.TEXTURED, texture, x + 7, y + 35, 18.0F, 238.0F, 18, 18, 256, 256);
            graphics.blit(GuiPipeline.TEXTURED, texture, x + 7, y + 53, 0.0F, 238.0F, 18, 18, 256, 256);
            if (mount != null) EntityPortraitWidget.extractEntityInInventoryFollowsMouse(graphics, x + 26, y + 36, x + 78, y + 88, 17.0F, 0.25F, mount);
        } else {
            if (columns > 0) graphics.blit(GuiPipeline.TEXTURED, texture, x + 79, y + 17, 0.0F, this.imageHeight, columns * 18, 54, 256, 256);
            graphics.blit(GuiPipeline.TEXTURED, texture, x + 7, y + 17, 18.0F, this.imageHeight + 54, 18, 18, 256, 256);
            graphics.blit(GuiPipeline.TEXTURED, texture, x + 7, y + 35, 0.0F, this.imageHeight + 54, 18, 18, 256, 256);
            if (mount != null) EntityPortraitWidget.extractEntityInInventoryFollowsMouse(graphics, x + 26, y + 18, x + 78, y + 70, 17.0F, 0.25F, mount);
        }
    }
}
