package net.mysticalcreatures.client.ice;

import com.mojang.blaze3d.vertex.PoseStack;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.color.ColorLerper;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.mysticalcreatures.client.CreatureRenderState;
import net.mysticalcreatures.entity.ice.IceLook;

/** O que a montaria veste, desenhado com o próprio corpo dela: a armadura, a sela, a rédea de quem está montado e o baú. */
final class IceLayer extends RenderLayer<CreatureRenderState, EntityModel<CreatureRenderState>> {
    private static final String[] METALS = {"", "iron", "gold", "diamond"};
    private final String folder;

    IceLayer(RenderLayerParent<CreatureRenderState, EntityModel<CreatureRenderState>> parent, String folder) {
        super(parent);
        this.folder = folder;
    }

    @Override
    public void submit(PoseStack poseStack, SubmitNodeCollector collector, int light, CreatureRenderState state, float yRot, float xRot) {
        if (state.isInvisible) return;
        IceLook look = state.ice;
        List<String> worn = new ArrayList<>();
        if (look.rainbow > 0) this.rainbow(poseStack, collector, light, state);
        if (look.armor > 0) worn.add("armor_" + METALS[look.armor]);
        if (look.saddled) worn.add("saddle");
        if (look.saddled && look.ridden) worn.add("bridle");
        int order = 2;
        for (String piece : worn) this.draw(piece, false, order++, poseStack, collector, light, state, -1);
        if (look.chested) this.draw("chest", true, order, poseStack, collector, light, state, -1);
    }

    /** As cores do arco-íris passando uma para a outra, como na ovelha "jeb_". */
    private void rainbow(PoseStack poseStack, SubmitNodeCollector collector, int light, CreatureRenderState state) {
        int color = ColorLerper.getLerpedColor(ColorLerper.Type.SHEEP, state.ageInTicks);
        this.draw(state.ice.blink ? "rainbow_blink" : "rainbow", false, 1, poseStack, collector, light, state, color);
    }

    private void draw(String piece, boolean clear, int order, PoseStack poseStack, SubmitNodeCollector collector, int light, CreatureRenderState state, int color) {
        var texture = IceRenderers.texture(this.folder + "/" + piece);
        collector.order(order).submitModel(this.getParentModel(), state, poseStack, clear ? RenderTypes.entityTranslucent(texture) : RenderTypes.entityCutout(texture), light, OverlayTexture.NO_OVERLAY, color, null, state.outlineColor);
    }
}
