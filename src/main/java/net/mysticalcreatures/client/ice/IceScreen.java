package net.mysticalcreatures.client.ice;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.GuiPipeline;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.social.EntityPortraitWidget;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.Inventory;
import net.mysticalcreatures.MysticalCreatures;
import net.minecraft.world.entity.LivingEntity;
import net.mysticalcreatures.entity.ice.Dragon;
import net.mysticalcreatures.entity.ice.IceMenu;
import net.mysticalcreatures.entity.ice.IceMount;

/** A tela do inventário das montarias do Ice and Fire, no desenho do original. */
public final class IceScreen extends AbstractContainerScreen<IceMenu> {
    private static final Identifier MOUNT = MysticalCreatures.id("textures/gui/ice_mount.png"), DRAGON = MysticalCreatures.id("textures/gui/ice_dragon.png");

    public IceScreen(IceMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title, 176, menu.isDragon() ? 214 : 166);
        this.inventoryLabelY = this.imageHeight - 94;
    }

    /** A do dragão não tem títulos, que cairiam em cima das linhas dele. */
    @Override
    protected void extractLabels(GuiGraphicsExtractor graphics) {
        if (!this.menu.isDragon()) super.extractLabels(graphics);
    }

    /** O nome, a vida, o sexo, a fome, a idade e o dono, uma linha embaixo da outra. */
    private void describe(GuiGraphicsExtractor graphics, Dragon dragon, int middle, int top) {
        LivingEntity owner = dragon.getOwner();
        Component[] lines = {
                dragon.getCustomName() == null ? line("unnamed") : line("name", dragon.getCustomName()),
                line("health", (int) Math.min(dragon.getHealth(), dragon.getMaxHealth()), (int) dragon.getMaxHealth()),
                line("gender", dragon.gender()),
                line("hunger", dragon.hunger()),
                line("stage", dragon.stage(), dragon.days()),
                owner == null ? line(dragon.isTame() ? "owned" : "untamed") : line("owner", owner.getName())};
        for (int i = 0; i < lines.length; i++) graphics.text(this.font, lines[i], middle - this.font.width(lines[i]) / 2, top + i * 9, -1, false);
    }

    private static Component line(String key, Object... values) {
        return Component.translatable("screen.mysticalcreatures.dragon." + key, values);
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
        } else if (mount instanceof Dragon dragon) {
            // o retrato cabe na janela com o dragão de qualquer idade
            EntityPortraitWidget.extractEntityInInventoryFollowsMouse(graphics, x + 26, y + 8, x + 150, y + 72, 23.0F / Math.clamp(dragon.size() * 0.35F, 0.35F, 7.0F), 0.0F, dragon);
            this.describe(graphics, dragon, x + this.imageWidth / 2, y + 75);
        }
    }
}
