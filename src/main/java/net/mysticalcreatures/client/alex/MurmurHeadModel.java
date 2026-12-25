package net.mysticalcreatures.client.alex;

import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import net.mysticalcreatures.client.ice.CitadelModel;
import net.mysticalcreatures.entity.ice.Lean;

/** A pose do ModelMurmurHead do original, traduzida por tools/ModeloCitadel.js e acertada à mão. */
public final class MurmurHeadModel extends CitadelModel {
    private final ModelPart head, backHair, leftHair, rightHair;

    public MurmurHeadModel(ModelPart root) {
        super(root, "alex_murmur_head");
        head = part("head");
        backHair = part("backHair");
        leftHair = part("leftHair");
        rightHair = part("rightHair");
    }

    @Override
    protected void move(float f, float f1, float age, float yaw, float pitch) {
        // o cabelo fica para trás de onde a cabeça vai: a conta é a da capa do jogador
        Vec3 lag = ice.alex.hair;
        float turn = ice.alex.headYaw * RAD, right = Mth.sin(turn), front = -Mth.cos(turn);
        float up = Math.clamp((float) lag.y * 10.0F, -6.0F, 32.0F);
        float back = Math.clamp((float) (lag.x * right + lag.z * front) * 100.0F, 0.0F, 150.0F);
        float side = Math.clamp((float) (lag.x * front - lag.z * right) * 100.0F, -20.0F, 20.0F);
        float hairX = (6.0F + back / 2.0F + up - 180.0F) * RAD, hairY = side / 2.0F * RAD, hairZ = (180.0F - side / 2.0F) * RAD;
        for (ModelPart hair : new ModelPart[] {backHair, rightHair, leftHair}) {
            hair.xRot -= hairX;
            hair.yRot -= hairY;
            hair.zRot -= hairZ;
        }
        walk(backHair, 0.05F, 0.05F, false, 0.0F, -0.05F, age, 1.0F);
        flap(rightHair, 0.05F, 0.05F, false, 1.0F, 0.05F, age, 1.0F);
        flap(leftHair, 0.05F, 0.05F, true, 1.0F, 0.05F, age, 1.0F);
        head.xRot += ice.alex.headHeight * RAD;
        lean("anger", ice.lean(Lean.ANGRY), 5.0F);
    }
}
