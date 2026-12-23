package net.mysticalcreatures.client.moc;

import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.util.Mth;
import net.mysticalcreatures.client.CodedModel;
import net.mysticalcreatures.client.CreatureRenderState;
import net.mysticalcreatures.entity.moc.MocLook;

/** A pose do MoCModelWyvern do original, traduzida por tools/ModelRendererJava.js e acertada à mão. */
public final class WyvernModel extends CodedModel {
    private final ModelPart tail1, tail2, tail3, tail4, tail5, neck2, neck1, head, jaw, rightearskin,
            leftearskin, leftuparm, leftlowarm, leftfing1a, leftfing2a, leftfing3a, rightuparm, rightlowarm, rightfing1a, rightfing2a,
            rightfing3a, leftupleg, leftmidleg, leftlowleg, leftfoot, lefttoe1, lefttoe3, lefttoe2, rightupleg, rightmidleg,
            rightlowleg, rightfoot, righttoe1, righttoe3, righttoe2;
    private final ModelPart storage;
    private final ModelPart[] harness, reins;
    /** A armadura de ferro, a de ouro e a de diamante. */
    private final ModelPart[][] plates;

    public WyvernModel(ModelPart root) {
        super(root);
        this.tail1 = this.part("tail1");
        this.tail2 = this.part("tail2");
        this.tail3 = this.part("tail3");
        this.tail4 = this.part("tail4");
        this.tail5 = this.part("tail5");
        this.neck2 = this.part("neck2");
        this.neck1 = this.part("neck1");
        this.head = this.part("head");
        this.jaw = this.part("jaw");
        this.rightearskin = this.part("rightearskin");
        this.leftearskin = this.part("leftearskin");
        this.leftuparm = this.part("leftuparm");
        this.leftlowarm = this.part("leftlowarm");
        this.leftfing1a = this.part("leftfing1a");
        this.leftfing2a = this.part("leftfing2a");
        this.leftfing3a = this.part("leftfing3a");
        this.rightuparm = this.part("rightuparm");
        this.rightlowarm = this.part("rightlowarm");
        this.rightfing1a = this.part("rightfing1a");
        this.rightfing2a = this.part("rightfing2a");
        this.rightfing3a = this.part("rightfing3a");
        this.leftupleg = this.part("leftupleg");
        this.leftmidleg = this.part("leftmidleg");
        this.leftlowleg = this.part("leftlowleg");
        this.leftfoot = this.part("leftfoot");
        this.lefttoe1 = this.part("lefttoe1");
        this.lefttoe3 = this.part("lefttoe3");
        this.lefttoe2 = this.part("lefttoe2");
        this.rightupleg = this.part("rightupleg");
        this.rightmidleg = this.part("rightmidleg");
        this.rightlowleg = this.part("rightlowleg");
        this.rightfoot = this.part("rightfoot");
        this.righttoe1 = this.part("righttoe1");
        this.righttoe3 = this.part("righttoe3");
        this.righttoe2 = this.part("righttoe2");
        this.storage = this.part("storage");
        this.harness = this.parts("saddle", "mouthrod", "helmetstrap1", "helmetstrap2", "chestbelt", "stomachbelt");
        this.reins = this.parts("controlrope1", "controlrope2");
        this.plates = new ModelPart[][] {
            this.parts("ironhelmethorn1", "ironhelmethorn2", "ironhelmet", "ironhelmetsnout", "ironrightlegarmor", "ironleftlegarmor", "ironchestarmor", "ironrightshoulderpad", "ironleftshoulderpad"),
            this.parts("goldhelmethorn1", "goldhelmethorn2", "goldhelmet", "goldhelmetsnout", "goldrightlegarmor", "goldleftlegarmor", "goldchestarmor", "goldrightshoulder", "goldleftshoulder"),
            this.parts("diamondhelmethorn1", "diamondhelmethorn2", "diamondhelmet", "diamondhelmetsnout", "diamondrightlegarmor", "diamondleftlegarmor", "diamondchestarmor", "diamondrightshoulder", "diamondleftshoulder")
        };
    }

    @Override
    protected void pose(CreatureRenderState state, float walk, float speed, float age, float yaw, float pitch) {
        MocLook moc = state.moc;
        boolean isRidden = moc.ridden, onAir = moc.onAir, flapwings = moc.wing != 0, isGhost = moc.ghost, isSitting = moc.sitting, diving = moc.diving;
        int openMouth = moc.mouth;
        this.storage.visible = moc.chested;
        show(moc.saddled, this.harness);
        show(moc.saddled && isRidden, this.reins);
        for (int i = 0; i < this.plates.length; i++) show(moc.armor == i + 1, this.plates[i]);
        float RLegXRot = Mth.cos(walk * 0.6662F + 3.141593F) * 0.8F * speed;
        float LLegXRot = Mth.cos(walk * 0.6662F) * 0.8F * speed;
        yaw = yaw % 360.0F;
        float f10 = 60.0F;
        if (yaw > f10) {
            yaw = f10;
        }
        if (yaw < -f10) {
            yaw = -f10;
        }
        neck2.xRot = -66.0F * RAD + pitch * 1.0F / 3.0F * RAD;
        neck1.xRot = 30.0F * RAD + pitch * 2.0F / 3.0F * RAD;
        head.xRot = 45.0F * RAD;
        neck2.yRot = yaw * 2.0F / 3.0F * RAD;
        neck1.yRot = yaw * 1.0F / 3.0F * RAD;
        head.yRot = head.zRot = 0.0F;
        if (isRidden) {
            neck1.yRot = neck2.yRot = 0.0F;
            if (onAir) {
                neck1.xRot = neck2.xRot = 0.0F;
            } else {
                neck2.xRot = -66.0F * RAD + RLegXRot * 1.0F / 60.0F;
                neck1.xRot = 30.0F * RAD + RLegXRot * 2.0F / 60.0F;
            }
        }
        float TailXRot = Mth.cos(walk * 0.4F) * 0.2F * speed;
        tail1.xRot = -19.0F * RAD;
        tail2.xRot = -16.0F * RAD;
        tail3.xRot = 7.0F * RAD;
        tail4.xRot = 11.0F * RAD;
        tail5.xRot = 8.0F * RAD;
        float t = walk / 2.0F;
        float A = 0.15F;
        float w = 0.9F;
        float k = 0.6F;
        int i = 0;
        float tailLat = 0.0F;
        tailLat = A * Mth.sin(w * t - k * i++);
        tail1.yRot = tailLat;
        tailLat = A * Mth.sin(w * t - k * i++);
        tail2.yRot = tailLat;
        tailLat = A * Mth.sin(w * t - k * i++);
        tail3.yRot = tailLat;
        tailLat = A * Mth.sin(w * t - k * i++);
        tail4.yRot = tailLat;
        tailLat = A * Mth.sin(w * t - k * i++);
        tail5.yRot = tailLat;
        float WingSpread = Mth.cos(walk * 0.3F) * 0.9F * speed;
        if (flapwings && !isGhost) {
            WingSpread = Mth.cos(age * 0.3F + 3.141593F) * 1.2F;
        } else {
            WingSpread = Mth.cos(walk * 0.5F) * 0.1F;
        }
        if (!onAir && !isGhost) {
            leftlowarm.zRot = leftfing1a.zRot = leftfing2a.zRot = rightlowarm.zRot = rightfing1a.zRot = rightfing2a.zRot = 0.0F;
            leftuparm.zRot = 30.0F * RAD;
            leftuparm.yRot = -60.0F * RAD + LLegXRot / 5.0F;
            leftlowarm.yRot = 105.0F * RAD;
            leftfing1a.yRot = -20.0F * RAD;
            leftfing2a.yRot = -26.0F * RAD;
            leftfing3a.yRot = -32.0F * RAD;
            rightuparm.yRot = 60.0F * RAD - RLegXRot / 5.0F;
            rightuparm.zRot = -30.0F * RAD;
            rightlowarm.yRot = -105.0F * RAD;
            rightfing1a.yRot = 16.0F * RAD;
            rightfing2a.yRot = 26.0F * RAD;
            rightfing3a.yRot = 32.0F * RAD;
            leftupleg.xRot = -25.0F * RAD + LLegXRot;
            rightupleg.xRot = -25.0F * RAD + RLegXRot;
            leftmidleg.xRot = leftlowleg.xRot = 0.0F;
            leftfoot.xRot = 25.0F * RAD - LLegXRot;
            lefttoe1.xRot = LLegXRot;
            lefttoe2.xRot = LLegXRot;
            lefttoe3.xRot = LLegXRot;
            rightmidleg.xRot = rightlowleg.xRot = 0.0F;
            rightfoot.xRot = 25.0F * RAD - RLegXRot;
            righttoe1.xRot = RLegXRot;
            righttoe2.xRot = RLegXRot;
            righttoe3.xRot = RLegXRot;
        } else {
            float speedMov = speed * 0.5F;
            if (isGhost) {
                speedMov = 0.5F;
            }
            leftuparm.zRot = WingSpread * 2.0F / 3.0F;
            rightuparm.zRot = -WingSpread * 2.0F / 3.0F;
            leftlowarm.zRot = WingSpread * 0.1F;
            leftfing1a.zRot = WingSpread * 1.0F;
            leftfing2a.zRot = WingSpread * 0.8F;
            rightlowarm.zRot = -WingSpread * 0.1F;
            rightfing1a.zRot = -WingSpread * 1.0F;
            rightfing2a.zRot = -WingSpread * 0.8F;
            leftuparm.yRot = -10.0F * RAD - WingSpread / 2.5F;
            leftlowarm.yRot = 15.0F * RAD + WingSpread / 2.5F;
            leftfing1a.yRot = 70.0F * RAD;
            leftfing2a.yRot = 35.0F * RAD;
            leftfing3a.yRot = -5.0F * RAD;
            rightuparm.yRot = 10.0F * RAD + WingSpread / 2.5F;
            rightlowarm.yRot = -15.0F * RAD - WingSpread / 2.5F;
            rightfing1a.yRot = -70.0F * RAD;
            rightfing2a.yRot = -35.0F * RAD;
            rightfing3a.yRot = 5.0F * RAD;
            leftupleg.xRot = speedMov;
            leftmidleg.xRot = speedMov;
            leftfoot.xRot = 25.0F * RAD;
            lefttoe1.xRot = speedMov;
            lefttoe2.xRot = speedMov;
            lefttoe3.xRot = speedMov;
            rightfoot.xRot = 25.0F * RAD;
            rightupleg.xRot = speedMov;
            rightmidleg.xRot = speedMov;
            righttoe1.xRot = speedMov;
            righttoe2.xRot = speedMov;
            righttoe3.xRot = speedMov;
        }
        if (isSitting) {
            leftupleg.xRot = 45.0F * RAD + LLegXRot;
            rightupleg.xRot = 45.0F * RAD + RLegXRot;
            leftmidleg.xRot = rightmidleg.xRot = 30.0F;
            neck2.xRot = -36.0F * RAD + pitch * 1.0F / 3.0F * RAD;
            neck1.xRot = 30.0F * RAD + pitch * 2.0F / 3.0F * RAD;
        }
        if (diving) {
            leftuparm.zRot = -40.0F * RAD;
            rightuparm.zRot = 40.0F * RAD;
            leftlowarm.zRot = leftfing1a.zRot = leftfing2a.zRot = rightlowarm.zRot = rightfing1a.zRot = rightfing2a.zRot = 0.0F;
            leftuparm.yRot = -50.0F * RAD;
            leftlowarm.yRot = 30.0F * RAD;
            leftfing1a.yRot = 50.0F * RAD;
            leftfing2a.yRot = 30.0F * RAD;
            leftfing3a.yRot = 10.0F * RAD;
            rightuparm.yRot = 50.0F * RAD;
            rightlowarm.yRot = -30.0F * RAD;
            rightfing1a.yRot = -50.0F * RAD;
            rightfing2a.yRot = -30.0F * RAD;
            rightfing3a.yRot = -10.0F * RAD;
        }
        if (openMouth != 0) {
            float mouthMov = Mth.cos((openMouth - 15) * 0.11F) * 0.8F;
            jaw.xRot = -10.0F * RAD + mouthMov;
            leftearskin.yRot = mouthMov;
            rightearskin.yRot = -mouthMov;
        } else {
            jaw.xRot = -10.0F * RAD;
            leftearskin.yRot = rightearskin.yRot = 0.0F;
        }
    }
}
