package net.mysticalcreatures.client.moc;

import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.util.Mth;
import net.mysticalcreatures.client.CodedModel;
import net.mysticalcreatures.client.CreatureRenderState;

/**
 * O MoCModelGolem: a cabeça, o peito e 23 lugares que recebem blocos. Cada lugar tem um cubo por desenho de bloco (28), e só
 * o do bloco que está ali aparece; lugar vazio não mostra nada.
 */
public final class GolemModel extends CodedModel {
    public static final int SLOTS = 23, BLOCKS = 28;
    /** Canto do cubo, pivô e giro (graus) de cada lugar, na ordem do original. */
    private static final float[][] SLOT = {
        {-4, 3, -4, 0, -3, 0, -97, -40, 0}, {-4, 3, -4, 0, -3, 0, -55, -41, 0}, {-4, 3, -4, 0, -3, 0, -97, 40, 0}, {-4, 3, -4, 0, -3, 0, -55, 41, 0},
        {-7, -14, -1, 0, 6, 3, 0, 45, 0}, {-4, 3, -4, 0, -3, 0, 110, 40, 0}, {-4, 3, -4, 0, -3, 0, 67.781F, 40, 0}, {-4, 3, -4, 0, -3, 0, 110, -40, 0}, {-4, 3, -4, 0, -3, 0, 67.781F, -40, 0},
        {0, -2, -4, 8, -3, 0, 0, 0, -40}, {2, 4, -4, 8, -3, 0, 0, 0, -12}, {4.5F, 11, -4, 8, -3, 0, 0, 0, 0},
        {-8, -2, -4, -8, -3, 0, 0, 0, 40}, {-10, 4, -4, -8, -3, 0, 0, 0, 12}, {-12.5F, 11, -4, -8, -3, 0, 0, 0, 0},
        {-3.5F, 0, -4, 5, 4, 0, -20, 0, 0}, {-4, 6, -7, 5, 4, 0, 0, 0, 0}, {-3.5F, 12, -5, 5, 4, 0, 0, 0, 0},
        {-4.5F, 0, -4, -5, 4, 0, -20, 0, 0}, {-4, 6, -7, -5, 4, 0, 0, 0, 0}, {-4.5F, 12, -5, -5, 4, 0, 0, 0, 0},
        {0, -4, -8, 0, 6, 3, 0, 45, 0}, {-4, -4, -4, 0, 6, 3, -42.604F, 0, 0}
    };
    private final ModelPart head, headAngry, chest, chestAngry;
    private final ModelPart[] slots = new ModelPart[SLOTS];
    private final ModelPart[][] blocks = new ModelPart[SLOTS][BLOCKS];

    public GolemModel(ModelPart root) {
        super(root);
        this.head = this.part("head");
        this.headAngry = this.part("headAngry");
        this.chest = this.part("chest");
        this.chestAngry = this.part("chestAngry");
        for (int slot = 0; slot < SLOTS; slot++) {
            this.slots[slot] = root.getChild("slot" + slot);
            for (int block = 0; block < BLOCKS; block++) this.blocks[slot][block] = this.slots[slot].getChild("block" + block);
        }
    }

    public static LayerDefinition layer() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        float quarter = (float) (Math.PI / 4.0);
        String[] names = {"head", "headAngry", "chest", "chestAngry"};
        for (int i = 0; i < names.length; i++) {
            root.addOrReplaceChild(names[i], CubeListBuilder.create().texOffs(96, 64 + 16 * i).addBox(-4.0F, -4.0F, -4.0F, 8.0F, 8.0F, 8.0F),
                    i < 2 ? PartPose.offsetAndRotation(0.0F, -10.0F, 0.0F, 0.0F, quarter, 0.0F) : PartPose.offsetAndRotation(0.0F, -3.0F, -7.0F, 0.0F, quarter, 0.0F));
        }
        for (int slot = 0; slot < SLOTS; slot++) {
            float[] s = SLOT[slot];
            PartDefinition pivot = root.addOrReplaceChild("slot" + slot, CubeListBuilder.create(), PartPose.offsetAndRotation(s[3], s[4], s[5], s[6] * RAD, s[7] * RAD, s[8] * RAD));
            for (int block = 0; block < BLOCKS; block++) {
                pivot.addOrReplaceChild("block" + block, CubeListBuilder.create().texOffs(block / 8 * 32, block % 8 * 16).addBox(s[0], s[1], s[2], 8.0F, 8.0F, 8.0F), PartPose.ZERO);
            }
        }
        return LayerDefinition.create(mesh, 128, 128);
    }

    @Override
    protected void pose(CreatureRenderState state, float walk, float speed, float age, float yaw, float pitch) {
        int[] cubes = state.moc.cubes;
        for (int slot = 0; slot < SLOTS; slot++) {
            for (int block = 0; block < BLOCKS; block++) this.blocks[slot][block].visible = slot < cubes.length && cubes[slot] == block;
        }
        boolean angry = state.moc.angry;
        show(!angry, this.head, this.chest);
        show(angry, this.headAngry, this.chestAngry);
        float right = Mth.cos(walk * 0.6662F + 3.141593F) * 1.2F * speed;
        float left = Mth.cos(walk * 0.6662F) * 1.2F * speed;
        float rightArm = -(Mth.cos(age * 0.09F) * 0.05F) + 0.05F;
        float leftArm = Mth.cos(age * 0.09F) * 0.05F - 0.05F;
        this.head.yRot = this.headAngry.yRot = (45.0F + yaw) * RAD;
        // chamando pedras, o núcleo do peito gira
        this.chest.yRot = this.chestAngry.yRot = 45.0F * RAD + (state.moc.summoning ? age / 2.0F : 0.0F);
        boolean open = state.moc.openChest;
        this.chest.z = this.chestAngry.z = open ? -7.0F : -4.0F;
        this.slots[0].yRot = (open ? -60.0F : -40.0F) * RAD;
        this.slots[1].yRot = (open ? -55.0F : -41.0F) * RAD;
        this.slots[2].yRot = (open ? 60.0F : 40.0F) * RAD;
        this.slots[3].yRot = (open ? 55.0F : 41.0F) * RAD;
        this.slots[15].xRot = -20.0F * RAD + left;
        this.slots[16].xRot = this.slots[17].xRot = left;
        this.slots[18].xRot = -20.0F * RAD + right;
        this.slots[19].xRot = this.slots[20].xRot = right;
        if (state.moc.throwing) {
            left = right = -90.0F * RAD;
            rightArm = leftArm = 0.0F;
        }
        this.slots[12].zRot = 40.0F * RAD + rightArm;
        this.slots[13].zRot = 12.0F * RAD + rightArm;
        this.slots[14].zRot = rightArm;
        this.slots[12].xRot = this.slots[13].xRot = this.slots[14].xRot = left;
        this.slots[9].zRot = -40.0F * RAD + leftArm;
        this.slots[10].zRot = -12.0F * RAD + leftArm;
        this.slots[11].zRot = leftArm;
        this.slots[9].xRot = this.slots[10].xRot = this.slots[11].xRot = right;
    }
}
