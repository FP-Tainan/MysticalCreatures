package net.mysticalcreatures.client.moc;

import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.util.Mth;
import net.mysticalcreatures.client.CodedModel;
import net.mysticalcreatures.client.CreatureRenderState;

/** A pose do MoCModelRat do original, traduzida por tools/ModelRendererJava.js e acertada à mão. */
public final class HellRatModel extends CodedModel {
    private final ModelPart head, earR, earL, whiskerR, whiskerL, tail, frontL, frontR, rearL, rearR;

    public HellRatModel(ModelPart root) {
        super(root);
        this.head = this.part("head");
        this.earR = this.part("earR");
        this.earL = this.part("earL");
        this.whiskerR = this.part("whiskerR");
        this.whiskerL = this.part("whiskerL");
        this.tail = this.part("tail");
        this.frontL = this.part("frontL");
        this.frontR = this.part("frontR");
        this.rearL = this.part("rearL");
        this.rearR = this.part("rearR");
    }

    @Override
    protected void pose(CreatureRenderState state, float walk, float speed, float age, float yaw, float pitch) {
        head.xRot = -(pitch * RAD);
        head.yRot = yaw * RAD;
        earR.xRot = head.xRot;
        earR.yRot = head.yRot;
        earL.xRot = head.xRot;
        earL.yRot = head.yRot;
        whiskerR.xRot = head.xRot;
        whiskerR.yRot = head.yRot;
        whiskerL.xRot = head.xRot;
        whiskerL.yRot = head.yRot;
        frontL.xRot = Mth.cos(walk * 0.6662F) * 0.6F * speed;
        rearL.xRot = Mth.cos(walk * 0.6662F + 3.141593F) * 0.8F * speed;
        rearR.xRot = Mth.cos(walk * 0.6662F) * 0.6F * speed;
        frontR.xRot = Mth.cos(walk * 0.6662F + 3.141593F) * 0.8F * speed;
        tail.yRot = frontL.xRot * 0.625F;
    }
}
