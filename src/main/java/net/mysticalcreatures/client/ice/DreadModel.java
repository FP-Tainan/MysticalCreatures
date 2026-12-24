package net.mysticalcreatures.client.ice;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.util.Mth;
import net.mysticalcreatures.entity.mowz.MowzAnim;

/** O corpo de gente dos mortos do pavor: o servo e as peças da armadura dele, o cavaleiro, o lich e a rainha. */
public final class DreadModel extends CitadelModel {
    private final ModelPart body, head, armRight, armLeft, legRight, legLeft;

    public DreadModel(ModelPart root, String name) {
        super(root, name);
        this.body = part("body");
        this.head = part("head");
        this.armRight = part("armRight");
        this.armLeft = part("armLeft");
        this.legRight = part("legRight");
        this.legLeft = part("legLeft");
    }

    @Override
    protected void move(float f, float f1, float age, float yaw, float pitch) {
        MowzAnim anim = this.look.anim;
        float tick = this.look.tick + this.look.partial;
        if (this.ice.asleep) {
            this.throne(0.0F);
            return;
        }
        if (anim == MowzAnim.DREAD_WAKE) {
            this.throne(Math.clamp((tick - 20.0F) / 20.0F, 0.0F, 1.0F));
            return;
        }
        faceTarget(yaw, pitch, 1.0F, this.head);
        this.stride(f, f1, age);
        if (this.ice.riding) this.sit();
        if (this.ice.guard) {
            this.armLeft.xRot = this.armLeft.xRot * 0.5F - 0.9424779F;
            this.armLeft.yRot = Mth.PI / 6.0F;
        }
        this.hit(this.state.attackProgress);
        switch (anim) {
            case DREAD_SPAWN -> this.rise(tick);
            case DREAD_SUMMON, DREAD_CALL -> this.lift(age, ramp(tick, 4.0F, anim.ticks));
            case DREAD_STORM -> this.lift(age, ramp(tick, 14.0F, anim.ticks));
            case DREAD_SWEEP -> this.sweep(tick);
            case DREAD_VOLLEY -> {
                float up = ramp(tick, 8.0F, anim.ticks);
                this.armLeft.xRot = Mth.lerp(up, this.armLeft.xRot, -1.9F + Mth.sin(age * 0.9F) * 0.08F);
                this.armLeft.zRot = Mth.lerp(up, this.armLeft.zRot, -0.25F);
            }
            case DREAD_SPIKES -> this.stab(tick, anim.ticks);
            default -> { }
        }
    }

    /** Sobe em tantos ticks e volta nos cinco últimos. */
    private static float ramp(float tick, float rise, float ticks) {
        return Math.clamp(Math.min(tick / rise, (ticks - tick) / 5.0F), 0.0F, 1.0F);
    }

    private void stride(float f, float f1, float age) {
        flap(this.body, 0.5F, 0.15F, false, 1.0F, 0.0F, f, Math.min(f1, 1.0F));
        float step = Mth.cos(f * 0.6662F) * f1;
        this.armRight.xRot = -step;
        this.armLeft.xRot = step;
        this.legRight.xRot = step * 1.4F;
        this.legLeft.xRot = -step * 1.4F;
        this.armRight.zRot = Mth.cos(age * 0.09F) * 0.05F + 0.05F;
        this.armLeft.zRot = -this.armRight.zRot;
        this.armRight.xRot += Mth.sin(age * 0.067F) * 0.05F;
        this.armLeft.xRot -= Mth.sin(age * 0.067F) * 0.05F;
        if (this.holds("main")) this.armRight.xRot = this.armRight.xRot * 0.5F - Mth.PI / 10.0F;
        if (this.holds("off")) this.armLeft.xRot = this.armLeft.xRot * 0.5F - Mth.PI / 10.0F;
    }

    private boolean holds(String hand) {
        var item = this.state.boneItems.get(hand);
        return item != null && !item.isEmpty();
    }

    private void sit() {
        this.armRight.xRot -= Mth.PI / 5.0F;
        this.armLeft.xRot -= Mth.PI / 5.0F;
        this.legRight.xRot = this.legLeft.xRot = -1.4137167F;
        this.legRight.yRot = Mth.PI / 10.0F;
        this.legLeft.yRot = -Mth.PI / 10.0F;
        this.legRight.zRot = 0.07853982F;
        this.legLeft.zRot = -0.07853982F;
    }

    /** O golpe de cima para baixo, como o do jogador. */
    private void hit(float progress) {
        if (progress < 0.0F) return;
        float turn = Mth.sin(Mth.sqrt(progress) * Mth.TWO_PI) * 0.2F, rest = 1.0F - progress, fall = Mth.sin((1.0F - rest * rest * rest * rest) * Mth.PI);
        this.body.yRot += turn;
        this.head.yRot -= turn;
        this.armRight.yRot += turn;
        this.armRight.xRot -= fall * 1.2F + Mth.sin(progress * Mth.PI) * (0.7F - this.head.xRot) * 0.75F;
        this.armRight.zRot -= Mth.sin(progress * Mth.PI) * 0.4F;
    }

    /** Sai da terra de braços para cima. */
    private void rise(float tick) {
        float left = 1.0F - Mth.sin(Math.clamp(tick / 30.0F, 0.0F, 1.0F) * Mth.HALF_PI), high = Math.max(left, Math.clamp((35.0F - tick) / 10.0F, 0.0F, 1.0F) * 0.5F);
        this.body.y += 35.0F * left;
        this.head.xRot -= left;
        this.armRight.xRot = Mth.lerp(high, this.armRight.xRot, -2.8F + Mth.sin(tick * 0.5F) * 0.25F);
        this.armLeft.xRot = Mth.lerp(high, this.armLeft.xRot, -2.8F + Mth.cos(tick * 0.5F) * 0.25F);
    }

    /** Os dois braços ao alto, a tremer, para chamar. */
    private void lift(float age, float up) {
        float shake = Mth.cos(age * 0.6662F) * 0.25F;
        this.armRight.xRot = Mth.lerp(up, this.armRight.xRot, shake);
        this.armLeft.xRot = Mth.lerp(up, this.armLeft.xRot, shake);
        this.armRight.yRot = this.armLeft.yRot = 0.0F;
        this.armRight.zRot = Mth.lerp(up, this.armRight.zRot, Mth.PI * 0.75F);
        this.armLeft.zRot = Mth.lerp(up, this.armLeft.zRot, -Mth.PI * 0.75F);
    }

    /** A espada da rainha: arma do lado, corta na altura do peito e, ferida, volta cortando. */
    private void sweep(float tick) {
        float back = Math.clamp(tick / 8.0F, 0.0F, 1.0F), cut = ease((tick - 8.0F) / 4.0F), again = this.state.mowz.flag ? ease((tick - 15.0F) / 5.0F) : 0.0F, rest = ease((tick - 21.0F) / 4.0F);
        float side = (-0.9F * back + 1.9F * cut - 1.6F * again) * (1.0F - rest);
        this.body.yRot -= side * 0.6F;
        this.head.yRot += side * 0.6F;
        this.armRight.xRot = Mth.lerp(back * (1.0F - rest), this.armRight.xRot, -1.45F);
        this.armRight.yRot -= side * 0.8F;
        this.armRight.zRot += 0.35F * back * (1.0F - cut);
    }

    /** Ergue a espada e a crava à frente dela. */
    private void stab(float tick, float ticks) {
        float up = ease(tick / 8.0F), down = ease((tick - 10.0F) / 2.5F), rest = ease((tick - ticks + 6.0F) / 6.0F);
        float arm = Mth.lerp(down, Mth.lerp(up, this.armRight.xRot, -2.9F), -0.6F);
        this.armRight.xRot = Mth.lerp(rest, arm, this.armRight.xRot);
        this.body.xRot += (-0.12F * up + 0.4F * down) * (1.0F - rest);
        // o tronco se dobra sobre as pernas, que continuam em pé
        this.legRight.xRot -= this.body.xRot;
        this.legLeft.xRot -= this.body.xRot;
    }

    private static float ease(float at) {
        at = Math.clamp(at, 0.0F, 1.0F);
        return at * at * (3.0F - 2.0F * at);
    }

    /** No sono ela está de pé, cabeça baixa, com a espada à frente do corpo; {@code up} = quanto já despertou. */
    private void throne(float up) {
        float down = 1.0F - ease(up);
        this.head.xRot = 0.55F * down - 0.35F * Mth.sin(ease(up) * Mth.PI);
        this.armRight.xRot = -0.75F * down - 0.31F * (1.0F - down);
        this.armRight.yRot = -0.45F * down;
        this.armLeft.xRot = -0.75F * down - 0.31F * (1.0F - down);
        this.armLeft.yRot = 0.45F * down;
        this.armLeft.zRot = -0.9F * Mth.sin(ease(up) * Mth.PI);
        this.armRight.zRot = 0.9F * Mth.sin(ease(up) * Mth.PI);
    }

    /** Leva a pilha até a mão, com o item virado como o do jogador. */
    boolean toHand(boolean left, PoseStack stack) {
        if (!this.to(left ? "armLeft" : "armRight", stack)) return false;
        stack.rotateDegrees(Axis.XP, -90.0F);
        stack.rotateDegrees(Axis.YP, 180.0F);
        stack.translate((left ? -1.0F : 1.0F) / 16.0F, 0.125F, -0.625F);
        return true;
    }
}
