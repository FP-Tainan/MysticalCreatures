package net.mysticalcreatures.client;

import java.util.Comparator;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.GuiPipeline;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.social.EntityPortraitWidget;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.Inventory;
import net.mysticalcreatures.MysticalCreatures;
import net.mysticalcreatures.entity.GolemMenu;
import net.mysticalcreatures.entity.GolemMole;
import org.jspecify.annotations.Nullable;

/** A tela do golem toupeira, com o fundo do original e o retrato dele. */
public final class GolemScreen extends AbstractContainerScreen<GolemMenu> {
    private static final Identifier BACKGROUND = MysticalCreatures.id("textures/gui/golem_mole.png");
    private @Nullable GolemMole golem;

    public GolemScreen(GolemMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title, 176, 206);
        this.titleLabelY = 11;
        this.inventoryLabelY = 113;
        this.golem = Minecraft.getInstance().crosshairPickEntity instanceof GolemMole golem ? golem : null;
    }

    /** O golem do retrato; se o jogador não o tinha na mira, o dele mais perto. */
    private @Nullable GolemMole portrait() {
        if (this.golem == null && this.minecraft.player != null) {
            var player = this.minecraft.player;
            this.golem = player.level().getEntitiesOfClass(GolemMole.class, player.getBoundingBox().inflate(8.0), near -> near.isOwnedBy(player)).stream()
                    .min(Comparator.comparingDouble(player::distanceToSqr)).orElse(null);
        }
        return this.golem;
    }

    @Override
    protected void init() {
        super.init();
        // o nome vai no meio da faixa vermelha
        this.titleLabelX = (this.imageWidth - this.font.width(this.title)) / 2;
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor graphics) {
        super.extractBackground(graphics);
        int x = (this.width - this.imageWidth) / 2, y = (this.height - this.imageHeight) / 2;
        graphics.blit(GuiPipeline.TEXTURED, BACKGROUND, x, y, 0.0F, 0.0F, this.imageWidth, this.imageHeight, this.imageWidth, this.imageHeight);
        GolemMole golem = this.portrait();
        if (golem != null) EntityPortraitWidget.extractEntityInInventoryFollowsMouse(graphics, x + 23, y + 35, x + 66, y + 94, 24.0F, 0.1F, golem);
    }
}
