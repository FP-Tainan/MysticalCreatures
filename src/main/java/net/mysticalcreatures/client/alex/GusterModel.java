package net.mysticalcreatures.client.alex;

import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.util.Mth;
import net.mysticalcreatures.client.ice.CitadelModel;

/** A pose do ModelGuster do original, traduzida por tools/ModeloCitadel.js e acertada à mão. */
public final class GusterModel extends CitadelModel {
    private final ModelPart middle, tornado, tornado2, tornadomid, tornado3, tornado4, eyes, eye_left, eye_right;

    public GusterModel(ModelPart whole) {
        super(whole, "alex_guster");
        middle = part("root");
        tornado = part("tornado");
        tornado2 = part("tornado2");
        tornadomid = part("tornadomid");
        tornado3 = part("tornado3");
        tornado4 = part("tornado4");
        eyes = part("eyes");
        eye_left = part("eye_left");
        eye_right = part("eye_right");
    }

    @Override
    protected void move(float f, float f1, float age, float yaw, float pitch) {
        ModelPart[] tornadoBoxes = {tornado, tornado2, tornado3, tornado4};
        float idleSpeed = 0.1F;
        float idleDegree = 1.0F;
        float walkSpeed = 0.5F;
        float walkDegree = 1.0F;
        bob(middle, walkSpeed, walkDegree * 3.0F, false, f, f1);
        chainFlap(tornadoBoxes, walkSpeed, walkDegree * 0.1F, -2.0, f, f1);
        bob(middle, idleSpeed, idleDegree * 3.0F, false, age, 1.0F);
        eye_left.y += Mth.sin(age * 0.1F - 2.0F) * 0.9F;
        eye_right.y += Mth.sin(age * 0.1F + 2.0F) * 0.9F;
        bob(eyes, idleSpeed, idleDegree * -3.2F, false, age, 1.0F);
        eyes.yRot += yaw * 0.5F * RAD;
        eyes.xRot += pitch * 0.8F * RAD;
        tornado.x = Mth.cos(age * 0.3F) * 2.0F;
        tornado.z = Mth.sin(age * 0.3F) * 2.0F;
        tornadomid.zRot += Mth.sin(age * 0.2F) * 0.1F;
        tornado.yRot -= age * 1.0F;
        tornado2.yRot -= (tornado.yRot + age * 0.3F);
        tornado3.yRot -= (tornado.yRot + tornado2.yRot + age * 0.2F);
        tornado4.yRot -= (tornado.yRot + tornado2.yRot + tornado3.yRot + age * 0.34F);
        tornadomid.yRot += age * 0.5F;
        eyes.z -= 2.0F + Mth.cos(tornado3.yRot);
    }



}
