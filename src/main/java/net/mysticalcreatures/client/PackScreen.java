package net.mysticalcreatures.client;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.GuiPipeline;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.Inventory;
import net.mysticalcreatures.MysticalCreatures;
import net.mysticalcreatures.entity.PackMenu;

/** A tela do bolso dos glitterons, com os desenhos do original e sem rótulos, como lá. */
public final class PackScreen extends AbstractContainerScreen<PackMenu> {
    private static final Identifier GLITTERON = MysticalCreatures.id("textures/gui/glitteron_inventory.png");
    private static final Identifier GLITTERON_SLOTS = MysticalCreatures.id("textures/gui/glitteron_slots.png");
    private static final Identifier CHUBBY = MysticalCreatures.id("textures/gui/chubby_glitteron_inventory.png");

    public PackScreen(PackMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title, 172, menu.isGlitteron() ? 136 : 200);
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor graphics) {
        super.extractBackground(graphics);
        int x = (this.width - this.imageWidth) / 2;
        int y = (this.height - this.imageHeight) / 2;
        if (this.menu.isGlitteron()) {
            graphics.blit(GuiPipeline.TEXTURED, GLITTERON, x, y, 0.0F, 0.0F, this.imageWidth, this.imageHeight, 172, 136);
            graphics.blit(GuiPipeline.TEXTURED, GLITTERON_SLOTS, x, y, 0.0F, 0.0F, this.imageWidth, this.imageHeight, 172, 136);
        } else {
            graphics.blit(GuiPipeline.TEXTURED, CHUBBY, x, y, 0.0F, 0.0F, this.imageWidth, this.imageHeight, 172, 200);
        }
    }

    @Override
    protected void extractLabels(GuiGraphicsExtractor graphics) {
    }
}
