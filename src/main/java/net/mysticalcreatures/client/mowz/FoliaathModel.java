package net.mysticalcreatures.client.mowz;

import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.util.Mth;

/** A Foliata: quatro folhas grandes no chão e, quando ela acorda, o caule que cresce do meio delas dançando. */
public final class FoliaathModel extends MowzModel {
    private final ModelPart stem1Joint, stem1Base, stem2, stem3, stem4, headBase, mouthBottom1, mouthBottom2, tongue1Base, tongue2, tongue3, mouthTop1, mouthTop2;

    private final ModelPart[] headLeaves = parts("leaf1Head", "leaf2Head", "leaf3Head", "leaf4Head", "leaf5Head", "leaf6Head", "leaf7Head", "leaf8Head");
    private final ModelPart[][] leaves = new ModelPart[4][];
    private final ModelPart[] stemParts, tongueParts;

    public FoliaathModel(ModelPart root) {
        super(root, "mowz_foliaath");
        stem1Joint = part("stem1Joint");
        stem1Base = part("stem1Base");
        stem2 = part("stem2");
        stem3 = part("stem3");
        stem4 = part("stem4");
        headBase = part("headBase");
        mouthBottom1 = part("mouthBottom1");
        mouthBottom2 = part("mouthBottom2");
        tongue1Base = part("tongue1Base");
        tongue2 = part("tongue2");
        tongue3 = part("tongue3");
        mouthTop1 = part("mouthTop1");
        mouthTop2 = part("mouthTop2");
        stemParts = new ModelPart[] {headBase, stem4, stem3, stem2, stem1Base};
        tongueParts = new ModelPart[] {tongue1Base, tongue2, tongue3};
        for (int i = 0; i < 4; i++) leaves[i] = parts("bigLeaf" + (i + 1) + "End", "bigLeaf" + (i + 1) + "Base");
    }

    @Override
    protected void pose(float limbSwing, float limbSwingAmount, float age, float headYaw, float headPitch) {
        // o original desenhou a cabeça virada para trás
        stem1Joint.yRot += headYaw * RAD + Mth.PI;
        float activeProgress = look.values[0], activeIntermittent = look.values[1], activeComplete = activeProgress - activeIntermittent;
        // a dança para quando ela morre
        float dance = activeComplete - look.values[2];
        float globalSpeed = 0.9F;
        grow(activeProgress);
        // as folhas do chão são um quarto maiores do que foram desenhadas
        for (ModelPart[] leaf : leaves) {
            leaf[1].setPos(leaf[1].x * 1.25F, (leaf[1].y - 3.5F) * 1.25F, leaf[1].z * 1.25F);
            scale(leaf[1], 1.25F);
        }
        flap(stem1Base, 0.25F * globalSpeed, 0.15F * dance, false, 0.0F, 0.0F, age, 1.0F);
        walk(stem1Base, 0.5F * globalSpeed, 0.05F * dance, false, 0.0F, 0.0F, age, 1.0F);
        walk(stem2, 0.5F * globalSpeed, 0.05F * dance, false, 0.5F, 0.0F, age, 1.0F);
        walk(stem3, 0.5F * globalSpeed, 0.07F * dance, false, 1.0F, 0.0F, age, 1.0F);
        walk(stem4, 0.5F * globalSpeed, 0.05F * dance, false, 1.5F, 0.0F, age, 1.0F);
        walk(headBase, 0.5F * globalSpeed, 0.15F * dance, true, 1.3F, 0.0F, age, 1.0F);
        swing(headBase, 0.25F * globalSpeed, 0.15F * dance, false, 0.0F, 0.0F, age, 1.0F);
        for (ModelPart leaf : headLeaves) walk(leaf, 0.5F * globalSpeed, 0.15F * dance, false, 3.0F, -0.1F, age, 1.0F);
        for (ModelPart[] leaf : leaves) chainWave(leaf, 0.5F * globalSpeed, 0.13F * dance, 2.0, age, 1.0F);
        float openMouthProgress = look.values[3], openMouthIntermittent = look.values[4];
        float headLeafRotation = 0.2F * openMouthProgress - 0.8F * openMouthIntermittent;
        mouthTop1.xRot -= 0.3 * openMouthIntermittent;
        mouthBottom1.xRot -= 0.3 * openMouthIntermittent;
        mouthTop2.xRot += 0.3 * openMouthIntermittent;
        mouthBottom2.xRot += 0.3 * openMouthIntermittent;
        stem2.xRot += 0.9 * openMouthIntermittent;
        stem3.xRot -= 0.6 * openMouthIntermittent;
        stem4.xRot -= 0.6 * openMouthIntermittent;
        headBase.xRot += 0.6 * openMouthIntermittent;
        flap(headBase, 1.5F, 0.6F * openMouthIntermittent, false, 0.0F, 0.0F, age, 1.0F);
        mouthTop1.xRot += 0.15 * openMouthProgress;
        mouthBottom1.xRot += 0.15 * openMouthProgress;
        chainWave(tongueParts, 0.5F * globalSpeed, -0.15F * (openMouthProgress - openMouthIntermittent), -2.0, age, 1.0F);
        tongue1Base.yRot += 0.3 * (openMouthProgress - openMouthIntermittent);
        tongue2.yRot += 0.4 * (openMouthProgress - openMouthIntermittent);
        tongue2.xRot -= 0.1 * (openMouthProgress - openMouthIntermittent);
        tongue3.xRot -= 0.5 * (openMouthProgress - openMouthIntermittent);
        stem1Base.xRot -= 0.2 * openMouthProgress;
        stem2.xRot -= 0.1 * openMouthProgress;
        stem3.xRot -= 0.1 * openMouthProgress;
        stem4.xRot -= 0.1 * openMouthProgress;
        headBase.xRot += 0.6 * openMouthProgress;
        for (ModelPart leaf : headLeaves) leaf.xRot -= headLeafRotation;
        chainFlap(stemParts, 0.7F, 0.4F * activeIntermittent, 2.0, age, 1.0F);
        chainSwing(tongueParts, 0.7F, 1.2F * activeIntermittent, -2.0, age, 1.0F);
        for (ModelPart[] leaf : leaves) chainWave(leaf, 1.5F, 0.2F * activeIntermittent, 0.0, age, 1.0F);
        stem1Base.xRot -= 0.2 * activeIntermittent;
        stem2.xRot -= 1.0 * activeIntermittent;
        stem3.xRot += 1.8 * activeIntermittent;
        stem4.xRot += 1.2 * activeIntermittent;
        headBase.xRot += 1.2 * activeIntermittent;
        mouthTop1.xRot += 0.8 * activeIntermittent;
        mouthBottom1.xRot += 0.8 * activeIntermittent;
        keys("attack");
        keys("hurt");
        float deathFlailProgress = look.values[5];
        chainFlap(stemParts, 0.7F, 0.2F * deathFlailProgress, 2.0, age, 1.0F);
        chainSwing(tongueParts, 0.7F, 0.6F * deathFlailProgress, -2.0, age, 1.0F);
        for (ModelPart[] leaf : leaves) chainWave(leaf, 1.5F, 0.1F * deathFlailProgress, 0.0, age, 1.0F);
        keys("die");
    }

    /** O caule sai do chão do tamanho de nada até o dele. */
    private void grow(float share) {
        stem1Joint.visible = share > 0.0F;
        stem1Joint.setPos(stem1Joint.x * share, 22.4F * (1.0F - share) + stem1Joint.y * share, stem1Joint.z * share);
        scale(stem1Joint, share);
    }
}
