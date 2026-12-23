package net.mysticalcreatures.client.moc;

import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.util.Mth;
import net.mysticalcreatures.client.CodedModel;
import net.mysticalcreatures.client.CreatureRenderState;
import net.mysticalcreatures.entity.moc.MocLook;

/** A pose do MoCModelOgre do original, traduzida por tools/ModelRendererJava.js e acertada à mão. */
public final class OgreModel extends CodedModel {
    private final ModelPart head, brow, noseBridge, nose, rgtTusk, rgtTooth, lftTooth, lftTusk, lip, rgtEar,
            rgtRing, rgtRingHole, lftEar, lftRing, lftRingHole, hairRope, hair1, hair2, hair3, diamondHorn,
            rgtHorn, rgtHornTip, lftHorn, lftHornTip, buttCover, loinCloth, rgtThigh, rgtLeg, lftThigh, lftLeg,
            lftShoulder, lftHand, rgtShoulder, rgtHand, head3RgtEar, head3LftEar, head3Eyelid, head3Nose, head3, head3Brow,
            head3Hair, head3Lip, head3RgtTusk, head3RgtTooth, head3LftTooth, head3LftTusk, head3RingHole, head3Ring, head2Chin, head2,
            head2Lip, head2LftTusk, head2RgtTusk, head2Nose, head2NoseBridge, head2Brow, head2RgtHorn, head2LftHorn, head2DiamondHorn;
    private final ModelPart[] singleHead, twoHeads;
    private final ModelPart leftWeapon;

    public OgreModel(ModelPart root) {
        super(root);
        this.head = this.part("head");
        this.brow = this.part("brow");
        this.noseBridge = this.part("noseBridge");
        this.nose = this.part("nose");
        this.rgtTusk = this.part("rgtTusk");
        this.rgtTooth = this.part("rgtTooth");
        this.lftTooth = this.part("lftTooth");
        this.lftTusk = this.part("lftTusk");
        this.lip = this.part("lip");
        this.rgtEar = this.part("rgtEar");
        this.rgtRing = this.part("rgtRing");
        this.rgtRingHole = this.part("rgtRingHole");
        this.lftEar = this.part("lftEar");
        this.lftRing = this.part("lftRing");
        this.lftRingHole = this.part("lftRingHole");
        this.hairRope = this.part("hairRope");
        this.hair1 = this.part("hair1");
        this.hair2 = this.part("hair2");
        this.hair3 = this.part("hair3");
        this.diamondHorn = this.part("diamondHorn");
        this.rgtHorn = this.part("rgtHorn");
        this.rgtHornTip = this.part("rgtHornTip");
        this.lftHorn = this.part("lftHorn");
        this.lftHornTip = this.part("lftHornTip");
        this.buttCover = this.part("buttCover");
        this.loinCloth = this.part("loinCloth");
        this.rgtThigh = this.part("rgtThigh");
        this.rgtLeg = this.part("rgtLeg");
        this.lftThigh = this.part("lftThigh");
        this.lftLeg = this.part("lftLeg");
        this.lftShoulder = this.part("lftShoulder");
        this.lftHand = this.part("lftHand");
        this.rgtShoulder = this.part("rgtShoulder");
        this.rgtHand = this.part("rgtHand");
        this.head3RgtEar = this.part("head3RgtEar");
        this.head3LftEar = this.part("head3LftEar");
        this.head3Eyelid = this.part("head3Eyelid");
        this.head3Nose = this.part("head3Nose");
        this.head3 = this.part("head3");
        this.head3Brow = this.part("head3Brow");
        this.head3Hair = this.part("head3Hair");
        this.head3Lip = this.part("head3Lip");
        this.head3RgtTusk = this.part("head3RgtTusk");
        this.head3RgtTooth = this.part("head3RgtTooth");
        this.head3LftTooth = this.part("head3LftTooth");
        this.head3LftTusk = this.part("head3LftTusk");
        this.head3RingHole = this.part("head3RingHole");
        this.head3Ring = this.part("head3Ring");
        this.head2Chin = this.part("head2Chin");
        this.head2 = this.part("head2");
        this.head2Lip = this.part("head2Lip");
        this.head2LftTusk = this.part("head2LftTusk");
        this.head2RgtTusk = this.part("head2RgtTusk");
        this.head2Nose = this.part("head2Nose");
        this.head2NoseBridge = this.part("head2NoseBridge");
        this.head2Brow = this.part("head2Brow");
        this.head2RgtHorn = this.part("head2RgtHorn");
        this.head2LftHorn = this.part("head2LftHorn");
        this.head2DiamondHorn = this.part("head2DiamondHorn");
        this.singleHead = this.parts("head", "brow", "noseBridge", "nose", "rgtTusk", "rgtTooth", "lftTooth", "lftTusk", "lip", "rgtEar", "rgtRing", "rgtRingHole", "lftEar", "lftRing", "lftRingHole", "hairRope", "hair1", "hair2", "hair3", "diamondHorn", "rgtHorn", "rgtHornTip", "lftHorn", "lftHornTip");
        this.twoHeads = this.parts("head3RgtEar", "head3LftEar", "head3Eyelid", "head3Nose", "head3", "head3Brow", "head3Hair", "head3Lip", "head3RgtTusk", "head3RgtTooth", "head3LftTooth", "head3LftTusk", "head3RingHole", "head3Ring", "head2Chin", "head2", "head2Lip", "head2LftTusk", "head2RgtTusk", "head2Nose", "head2NoseBridge", "head2Brow", "head2RgtHorn", "head2LftHorn", "head2DiamondHorn");
        this.leftWeapon = this.part("lftWeaponRoot");
    }

    @Override
    protected void pose(CreatureRenderState state, float walk, float speed, float age, float yaw, float pitch) {
        MocLook moc = state.moc;
        int attackCounter = moc.attack, armToAnimate = moc.armToAnimate, headMoving = moc.movingHead, type = moc.type;
        // o tipo ímpar tem uma cabeça de chifres; o par, duas cabeças e um porrete em cada mão
        boolean single = type != 2;
        show(single, this.singleHead);
        show(!single, this.twoHeads);
        this.leftWeapon.visible = !single;
        float hRotY = yaw * RAD;
        float hRotX = pitch * RAD;
        float RLegXRot = Mth.cos(walk * 0.6662F + 3.141593F) * 0.8F * speed;
        float LLegXRot = Mth.cos(walk * 0.6662F) * 0.8F * speed;
        float ClothRot = Mth.cos(walk * 0.9F) * 0.6F * speed;
        float RLegXRotB = RLegXRot;
        float LLegXRotB = LLegXRot;
        rgtThigh.xRot = RLegXRot;
        lftThigh.xRot = LLegXRot;
        float RLegXRot2 = Mth.cos((walk + 0.1F) * 0.6662F + 3.141593F) * 0.8F * speed;
        float LLegXRot2 = Mth.cos((walk + 0.1F) * 0.6662F) * 0.8F * speed;
        if (speed > 0.15F) {
            if (RLegXRot > RLegXRot2) {
                RLegXRotB = RLegXRot + 0.43633232F;
            }
            if (LLegXRot > LLegXRot2) {
                LLegXRotB = LLegXRot + 0.43633232F;
            }
        }
        lftLeg.xRot = LLegXRotB;
        rgtLeg.xRot = RLegXRotB;
        loinCloth.xRot = ClothRot;
        buttCover.xRot = ClothRot;
        float armMov = -(Mth.cos(attackCounter * 0.18F) * 3.0F);
        if (armToAnimate != 1 && armToAnimate != 3) {
            lftShoulder.zRot = Mth.cos(age * 0.09F) * 0.05F - 0.05F;
            lftShoulder.xRot = RLegXRot;
            lftHand.xRot = 0.0F;
        } else {
            lftShoulder.xRot = armMov;
            lftHand.xRot = -45.0F * RAD;
        }
        if (armToAnimate != 2 && armToAnimate != 3) {
            rgtShoulder.zRot = -(Mth.cos(age * 0.09F) * 0.05F) + 0.05F;
            rgtShoulder.xRot = LLegXRot;
            rgtHand.xRot = 0.0F;
        } else {
            rgtShoulder.xRot = armMov;
            rgtHand.xRot = -45.0F * RAD;
        }
        if (headMoving == 2) {
            head2.xRot = hRotX;
            head2.yRot = hRotY;
        }
        if (headMoving == 3) {
            head3.xRot = hRotX;
            head3.yRot = hRotY;
        }
        if (type != 1 && type != 3 && type != 5) {
            head3RgtEar.xRot = head3LftEar.xRot = head3.xRot;
            head3Eyelid.xRot = (float) (Math.PI / 12) + head3.xRot;
            head3Nose.xRot = 0.4886922F + head3.xRot;
            head3Brow.xRot = (float) (-Math.PI / 12) + head3.xRot;
            head3Hair.xRot = -0.6108652F + head3.xRot;
            head3Lip.xRot = 0.1745329F + head3.xRot;
            head3RgtTusk.xRot = 0.1745329F + head3.xRot;
            head3RgtTooth.xRot = 0.1745329F + head3.xRot;
            head3LftTooth.xRot = 0.1745329F + head3.xRot;
            head3LftTusk.xRot = 0.1745329F + head3.xRot;
            head3RingHole.xRot = head3Ring.xRot = head3.xRot;
            head3RgtEar.yRot = head3LftEar.yRot = head3Eyelid.yRot = head3Nose.yRot = head3Brow.yRot = head3Hair.yRot = head3Lip.yRot = head3.yRot;
            head3RgtTusk.yRot = head3RgtTooth.yRot = head3LftTooth.yRot = head3LftTusk.yRot = head3RingHole.yRot = head3Ring.yRot = head3.yRot;
            head2Chin.xRot = (float) (Math.PI / 12) + head2.xRot;
            head2Lip.xRot = head2.xRot;
            head2LftTusk.xRot = 0.1745329F + head2.xRot;
            head2RgtTusk.xRot = 0.1745329F + head2.xRot;
            head2Nose.xRot = 0.0872665F + head2.xRot;
            head2NoseBridge.xRot = -0.1745329F + head2.xRot;
            head2Brow.xRot = -0.0872665F + head2.xRot;
            head2RgtHorn.xRot = (float) (-Math.PI / 6) + head2.xRot;
            head2LftHorn.xRot = (float) (-Math.PI / 6) + head2.xRot;
            head2DiamondHorn.xRot = 0.0872665F + head2.xRot;
            head2Chin.yRot = head2Lip.yRot = head2LftTusk.yRot = head2RgtTusk.yRot = head2Nose.yRot = head2NoseBridge.yRot = head2.yRot;
            head2Brow.yRot = head2RgtHorn.yRot = head2LftHorn.yRot = head2DiamondHorn.yRot = head2.yRot;
        } else {
            head.xRot = hRotX;
            head.yRot = hRotY;
            brow.xRot = noseBridge.xRot = nose.xRot = rgtTusk.xRot = rgtTooth.xRot = lftTooth.xRot = lftTusk.xRot = lip.xRot = head.xRot;
            rgtEar.xRot = rgtRing.xRot = rgtRingHole.xRot = lftEar.xRot = lftRing.xRot = lftRingHole.xRot = head.xRot;
            hairRope.xRot = 0.6108652F + head.xRot;
            hair1.xRot = 0.6108652F + head.xRot;
            hair2.xRot = (float) (Math.PI / 12) + head.xRot;
            hair3.xRot = head.xRot;
            diamondHorn.xRot = 0.0872665F + head.xRot;
            rgtHorn.xRot = rgtHornTip.xRot = lftHorn.xRot = lftHornTip.xRot = head.xRot;
            brow.yRot = noseBridge.yRot = nose.yRot = rgtTusk.yRot = rgtTooth.yRot = lftTooth.yRot = lftTusk.yRot = lip.yRot = head.yRot;
            rgtEar.yRot = rgtRing.yRot = rgtRingHole.yRot = lftEar.yRot = lftRing.yRot = lftRingHole.yRot = hairRope.yRot = head.yRot;
            hair1.yRot = hair2.yRot = hair3.yRot = diamondHorn.yRot = rgtHorn.yRot = rgtHornTip.yRot = lftHorn.yRot = lftHornTip.yRot = head.yRot;
        }
    }
}
