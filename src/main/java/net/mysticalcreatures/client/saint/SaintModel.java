package net.mysticalcreatures.client.saint;

import com.mojang.blaze3d.vertex.PoseStack;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.jspecify.annotations.Nullable;

import net.minecraft.client.animation.AnimationChannel;
import net.minecraft.client.animation.AnimationDefinition;
import net.minecraft.client.animation.KeyframeAnimation;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.util.Mth;

import net.mysticalcreatures.client.CreatureRenderState;
import net.mysticalcreatures.client.JsonModels;
import net.mysticalcreatures.entity.mowz.MowzAnim;
import net.mysticalcreatures.entity.mowz.MowzLook;
import net.mysticalcreatures.entity.saint.SaintLook;
import net.mysticalcreatures.entity.saint.SaintPose;

/** O corpo dos dragões do Saint's Dragons: as poses de fundo se misturam pelo peso de cada uma, e o golpe toma aos poucos os ossos que mexe. */
public class SaintModel extends EntityModel<CreatureRenderState> {
    private record Clip(KeyframeAnimation animation, long length, boolean loop, Map<ModelPart, Set<AnimationChannel.Target>> channels) {
        void play(float seconds, float weight) {
            long time = (long) (seconds * 1000.0F);
            this.animation.apply(this.loop ? time : Math.min(time, this.length), weight);
        }
    }

    /** O golpe entra em quatro ticks e sai em cinco. */
    private static final float IN = 4.0F, OUT = 5.0F;
    private final Map<String, Clip> clips = new HashMap<>();
    private final Map<ModelPart, PartPose> kept = new HashMap<>();
    private final @Nullable ModelPart head, neck;
    /** As peças pelo nome, e em qual cada uma se prende. */
    protected final Map<String, ModelPart> parts;
    protected final Map<String, String> tree;
    /** Do tronco à mão direita. */
    private final List<ModelPart> hand = new ArrayList<>();

    public SaintModel(String name) {
        super(JsonModels.bake(name));
        this.parts = JsonModels.parts(this.root(), name);
        this.tree = JsonModels.partTree(name);
        // nos peixes grandes o corpo todo pende da cabeça: girá-la giraria o bicho
        this.head = holdsBody(tree) ? null : parts.get("head");
        this.neck = parts.get("neck1");
        for (String part = "rightArmItemLocator"; parts.containsKey(part); part = tree.getOrDefault(part, "")) this.hand.addFirst(parts.get(part));
        for (Map.Entry<String, AnimationDefinition> entry : JsonModels.animations(name).entrySet()) {
            AnimationDefinition definition = entry.getValue();
            Map<ModelPart, Set<AnimationChannel.Target>> channels = new HashMap<>();
            definition.boneAnimations().forEach((bone, list) -> {
                Set<AnimationChannel.Target> targets = new HashSet<>();
                for (AnimationChannel channel : list) targets.add(channel.target());
                if (parts.containsKey(bone)) channels.put(parts.get(bone), targets);
            });
            this.clips.put(entry.getKey(), new Clip(definition.bake(this.root()), (long) (definition.lengthInSeconds() * 1000.0F), definition.looping(), channels));
        }
    }

    private static boolean holdsBody(Map<String, String> tree) {
        for (String part : tree.keySet()) {
            if (!part.startsWith("body")) continue;
            for (String above = tree.get(part); above != null && !above.isEmpty(); above = tree.get(above)) if (above.equals("head")) return true;
        }
        return false;
    }

    /** A pose que este corpo tem; o filhote não tem todas as do adulto. */
    private @Nullable Clip clip(SaintPose pose) {
        Clip clip = this.clips.get(pose.role);
        if (clip != null) return clip;
        return this.clips.get(switch (pose) {
            case RUN_SECOND, DASH -> "run";
            case WALK_SECOND, FLAP, GLIDE, DIVE -> "walk";
            case SWIM_IDLE -> "swim";
            case STUNNED -> "sleep";
            case FLOAT -> "hover";
            default -> "idle";
        });
    }

    @Override
    public void setupAnim(CreatureRenderState state) {
        super.setupAnim(state);
        SaintLook look = state.ice.saint;
        float seconds = state.ageInTicks / 20.0F;
        if (look.role != null) this.stand(look, seconds);
        else this.settle(look.poses, seconds);
        this.cover(look.over, seconds);
        this.cover(look.also, seconds);
        this.act(state.mowz, state.deathTime > 0.0F);
        if (state.deathTime > 0.0F || look.closed) return;
        this.gaze(Math.clamp(state.yRot, -60.0F, 60.0F) * Mth.DEG_TO_RAD, Math.clamp(state.xRot, -40.0F, 40.0F) * Mth.DEG_TO_RAD);
    }

    /** Só uma parte do olhar vai na cabeça; o resto fica no pescoço. */
    protected void gaze(float yaw, float pitch) {
        if (this.neck != null) {
            this.neck.yRot += yaw * 0.35F;
            this.neck.xRot += pitch * 0.25F;
        }
        if (this.head != null) {
            this.head.yRot += yaw * 0.4F;
            this.head.xRot += pitch * 0.45F;
        }
    }

    /** A que cobre só parte do corpo: os ossos dela largam a pose de fundo. */
    private void cover(@Nullable String over, float seconds) {
        Clip clip = over == null ? null : this.clips.get(over);
        if (clip == null) return;
        clip.channels().forEach(SaintModel::clear);
        clip.play(seconds, 1.0F);
    }

    private void settle(float[] poses, float seconds) {
        float sum = 0.0F;
        for (float weight : poses) sum += weight;
        if (sum <= 0.0F) sum = 1.0F;
        for (int i = 0; i < poses.length; i++) {
            Clip clip = poses[i] <= 0.0F ? null : this.clip(SaintPose.at(i));
            if (clip != null) clip.play(seconds, poses[i] / sum);
        }
    }

    /** As pequenas: a pose de agora entra enquanto a de antes sai; a que não se repete conta do começo dela. */
    private void stand(SaintLook look, float seconds) {
        Clip now = this.clips.get(look.role), before = look.blend < 1.0F ? this.clips.get(look.before) : null;
        if (before != null) before.play(seconds, 1.0F - look.blend);
        if (now != null) now.play(now.loop() ? seconds : look.roleSeconds, before == null ? 1.0F : look.blend);
    }

    /** Leva o desenho até a mão direita, para as que seguram algo. */
    public void toHand(PoseStack poseStack) {
        this.root().translateAndRotate(poseStack);
        for (ModelPart part : this.hand) part.translateAndRotate(poseStack);
    }

    /** Os canais que o golpe mexe saem da pose de fundo e voltam a ela sem salto; morto, fica no último quadro. */
    private void act(MowzLook look, boolean dead) {
        if (look.anim == MowzAnim.NONE) return;
        Clip clip = this.clips.get(look.anim.clip());
        if (clip == null) return;
        float tick = look.tick + look.partial, weight = Math.min(1.0F, tick / IN);
        if (!dead && look.anim.ticks != MowzAnim.HOLD && !chains(look.anim)) weight = Math.min(weight, Math.max(0.0F, (look.anim.ticks - tick) / OUT));
        if (look.anim.ticks == MowzAnim.HOLD) weight = 1.0F;
        this.kept.clear();
        for (Map.Entry<ModelPart, Set<AnimationChannel.Target>> entry : clip.channels().entrySet()) {
            ModelPart part = entry.getKey();
            this.kept.put(part, part.storePose());
            clear(part, entry.getValue());
        }
        clip.play(tick / 20.0F, 1.0F);
        if (weight >= 1.0F) return;
        for (Map.Entry<ModelPart, PartPose> entry : this.kept.entrySet()) blend(entry.getKey(), entry.getValue(), weight);
    }

    /** A que emenda noutra não volta à pose de fundo no fim. */
    private static boolean chains(MowzAnim anim) {
        String clip = anim.clip();
        return clip.endsWith("_start") || clip.endsWith("_ready") || clip.startsWith("charge") || clip.equals("ground_eating") || clip.equals("ground_slam") || clip.equals("helheim_quake1") || clip.equals("enter_burrow");
    }

    private static void blend(ModelPart part, PartPose from, float weight) {
        part.x = Mth.lerp(weight, from.x(), part.x);
        part.y = Mth.lerp(weight, from.y(), part.y);
        part.z = Mth.lerp(weight, from.z(), part.z);
        part.xRot = Mth.lerp(weight, from.xRot(), part.xRot);
        part.yRot = Mth.lerp(weight, from.yRot(), part.yRot);
        part.zRot = Mth.lerp(weight, from.zRot(), part.zRot);
        part.xScale = Mth.lerp(weight, from.xScale(), part.xScale);
        part.yScale = Mth.lerp(weight, from.yScale(), part.yScale);
        part.zScale = Mth.lerp(weight, from.zScale(), part.zScale);
    }

    private static void clear(ModelPart part, Set<AnimationChannel.Target> targets) {
        PartPose still = part.getInitialPose();
        if (targets.contains(AnimationChannel.Targets.ROTATION)) part.setRotation(still.xRot(), still.yRot(), still.zRot());
        if (targets.contains(AnimationChannel.Targets.POSITION)) part.setPos(still.x(), still.y(), still.z());
        if (targets.contains(AnimationChannel.Targets.SCALE)) {
            part.xScale = still.xScale();
            part.yScale = still.yScale();
            part.zScale = still.zScale();
        }
    }
}
