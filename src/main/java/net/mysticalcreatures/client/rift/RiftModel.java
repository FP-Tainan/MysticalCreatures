package net.mysticalcreatures.client.rift;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.model.geom.ModelPart;
import net.mysticalcreatures.client.saint.SaintModel;
import org.jspecify.annotations.Nullable;

/** O corpo dos endermen: a cabeça segue o olhar por inteiro num osso só dela, que os que mordem não têm. */
final class RiftModel extends SaintModel {
    private final @Nullable ModelPart head;
    private final @Nullable ModelPart arm;
    /** Do tronco ao ombro esquerdo. */
    private final List<ModelPart> trunk = new ArrayList<>();

    RiftModel(String name) {
        super(name);
        this.head = this.parts.get("head_rotation");
        this.arm = this.parts.get("left_arm");
        for (String part = this.tree.getOrDefault("left_arm", ""); this.parts.containsKey(part); part = this.tree.getOrDefault(part, "")) this.trunk.addFirst(this.parts.get(part));
    }

    @Override
    protected void gaze(float yaw, float pitch) {
        if (this.head == null) return;
        this.head.yRot = yaw;
        this.head.xRot = pitch;
    }

    /** Leva o desenho até entre as mãos estendidas, para o bloco que ele carrega; o braço tem tantos pixels. */
    void toHands(PoseStack poseStack, float length) {
        this.root().translateAndRotate(poseStack);
        for (ModelPart part : this.trunk) part.translateAndRotate(poseStack);
        if (this.arm != null) poseStack.translate(0.0F, this.arm.y / 16.0F, this.arm.z / 16.0F);
        poseStack.rotateDegrees(Axis.XP, -28.6F);
        poseStack.translate(0.0F, length / 16.0F, 0.0F);
        poseStack.rotateDegrees(Axis.XP, 28.6F);
        poseStack.translate(0.0F, -0.2F, 0.15F);
    }
}
