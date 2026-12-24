package net.mysticalcreatures.client.ice;

import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.util.Mth;
import net.mysticalcreatures.entity.ice.Lean;

/** A serpente: ondula enquanto nada, e a cauda passa por onde o corpo passou. */
public final class SeaSerpentModel extends CitadelModel {
    private static final String[] SWIM = {"swim1", "swim3", "swim4", "swim6"};
    /** Quantas poses do nado passam por tick, e quanto ela ainda ondula parada. */
    private static final float PACE = 0.2F, IDLE = 0.25F;
    private final ModelPart body, head, snout, jaw;
    private final ModelPart[] tail;

    public SeaSerpentModel(ModelPart root) {
        super(root, "ice_sea_serpent");
        this.body = part("BodyUpper");
        this.head = part("Head");
        this.snout = part("HeadFront");
        this.jaw = part("Jaw");
        this.tail = new ModelPart[] {part("Tail1"), part("Tail2"), part("Tail3"), part("Tail4")};
    }

    /** Sobe de zero a um entre {@code from} e {@code full}, e desce entre {@code until} e {@code gone}. */
    private static float swell(float time, float from, float full, float until, float gone) {
        if (time <= from || time >= gone) return 0.0F;
        if (time < full) return (time - from) / (full - from);
        return time <= until ? 1.0F : (gone - time) / (gone - until);
    }

    @Override
    protected void move(float f, float f1, float age, float yaw, float pitch) {
        this.body.y += 9.0F;
        this.act(look.tick + look.partial);
        float swim = age * PACE % SWIM.length, part = Mth.frac(swim), share = Math.clamp(f1, IDLE, 1.0F);
        int pose = (int) swim;
        lean(SWIM[pose], (1.0F - part) * share, 1.0F);
        lean(SWIM[(pose + 1) % SWIM.length], part * share, 1.0F);
        lean("jump2", Math.min(5.0F, ice.lean(Lean.JUMP)), 5.0F);
        float breath = ice.lean(Lean.BREATH) / 20.0F;
        this.head.xRot -= breath * 15.0F * RAD;
        this.snout.xRot -= breath * 20.0F * RAD;
        this.jaw.xRot += breath * 60.0F * RAD;
        this.body.xRot += pitch * RAD;
        // no salto o corpo se empina, e a cauda fica para trás
        float rear = ice.lean(Lean.DIVE) * Math.clamp(ice.rise, -1.0F, 1.0F) * 60.0F * RAD;
        this.body.xRot -= rear;
        for (int i = 0; i < this.tail.length; i++) {
            this.tail[i].yRot += Mth.wrapDegrees(ice.trailYaw[i + 1] - ice.trailYaw[i]) * RAD;
            this.tail[i].xRot += (ice.trailPitch[i + 1] - ice.trailPitch[i]) * RAD + rear / this.tail.length;
        }
    }

    private void act(float time) {
        switch (look.anim) {
            case SERPENT_SPEAK -> this.jaw.xRot += swell(time, 0.0F, 5.0F, 10.0F, 15.0F) * 25.0F * RAD;
            case SERPENT_BITE -> {
                lean("bite1", swell(time, 0.0F, 5.0F, 5.0F, 10.0F), 1.0F);
                lean("bite2", swell(time, 5.0F, 10.0F, 12.0F, 15.0F), 1.0F);
            }
            case SERPENT_ROAR -> {
                lean("roar1", swell(time, 0.0F, 10.0F, 10.0F, 20.0F), 1.0F);
                lean("roar2", swell(time, 10.0F, 20.0F, 20.0F, 30.0F), 1.0F);
                lean("roar3", swell(time, 20.0F, 30.0F, 30.0F, 40.0F), 1.0F);
            }
            default -> { }
        }
    }
}
