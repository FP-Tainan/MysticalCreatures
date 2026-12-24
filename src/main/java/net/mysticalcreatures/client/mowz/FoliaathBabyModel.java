package net.mysticalcreatures.client.mowz;

import net.minecraft.client.model.geom.ModelPart;

/** O broto da Foliata: folhinhas, e depois do primeiro dia a boca que se abre pedindo carne. */
public final class FoliaathBabyModel extends MowzModel {
    private final ModelPart juvenileBase, juvenileLeaf3, mouth1, infantBase, juvenileLeaf2, juvenileLeaf4, juvenileLeaf1, mouth2;

    public FoliaathBabyModel(ModelPart root) {
        super(root, "mowz_foliaath_baby");
        juvenileBase = part("juvenileBase");
        juvenileLeaf3 = part("juvenileLeaf3");
        mouth1 = part("mouth1");
        infantBase = part("infantBase");
        juvenileLeaf2 = part("juvenileLeaf2");
        juvenileLeaf4 = part("juvenileLeaf4");
        juvenileLeaf1 = part("juvenileLeaf1");
        mouth2 = part("mouth2");
    }

    @Override
    protected void pose(float limbSwing, float limbSwingAmount, float age, float headYaw, float headPitch) {
        float openMouthProgress = look.values[0];
        mouth1.zRot += 0.5 * openMouthProgress;
        mouth2.zRot -= 0.5 * openMouthProgress;
        walk(juvenileLeaf1, 1.0F, 0.07F * openMouthProgress, false, 0.0F, 0.0F, age, 1.0F);
        walk(juvenileLeaf2, 1.0F, 0.07F * openMouthProgress, false, 0.0F, 0.0F, age, 1.0F);
        walk(juvenileLeaf3, 1.0F, 0.07F * openMouthProgress, false, 0.0F, 0.0F, age, 1.0F);
        walk(juvenileLeaf4, 1.0F, 0.07F * openMouthProgress, false, 0.0F, 0.0F, age, 1.0F);
        flap(mouth1, 1.0F, 0.07F * openMouthProgress, false, -1.0F, 0.0F, age, 1.0F);
        flap(mouth2, 1.0F, -0.07F * openMouthProgress, false, -1.0F, 0.0F, age, 1.0F);
        infantBase.visible = !(juvenileBase.visible = look.flag);
        keys("eat");
    }
}
