package net.mysticalcreatures.client.fangs;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.client.animation.AnimationChannel;
import net.minecraft.client.animation.AnimationDefinition;
import net.minecraft.client.animation.KeyframeAnimation;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.mysticalcreatures.client.CreatureRenderState;
import net.mysticalcreatures.client.JsonModels;
import net.mysticalcreatures.entity.fangs.FangLook;
import org.jspecify.annotations.Nullable;

/**
 * Os modelos GeckoLib do Fangs n' Claws, com a UV por face deles. Como nos dois controladores do original, a pose de fundo
 * (parado, andar, voar, dormir) nunca para, e o golpe toma só os ossos que ele mexe; por fim a cabeça segue o olhar.
 */
public class FangModel extends EntityModel<CreatureRenderState> {
    private record Clip(KeyframeAnimation animation, long length, boolean loop, Map<ModelPart, Set<AnimationChannel.Target>> channels) {
        void play(long time, boolean hold) {
            this.animation.apply(hold ? this.length : this.loop ? time : Math.min(time, this.length), 1.0F);
        }
    }

    private static final float RAD = (float) (Math.PI / 180.0);
    private final Map<String, Clip> clips = new HashMap<>();
    private final Map<String, ModelPart> parts;
    private final Map<String, String> parents;
    private final @Nullable ModelPart head, head2;
    private final List<ModelPart> hidden = new ArrayList<>();

    public FangModel(String name) {
        super(JsonModels.bake(name));
        this.parts = JsonModels.parts(this.root(), name);
        this.parents = JsonModels.partTree(name);
        this.head = this.parts.get("Head");
        this.head2 = this.parts.get("Head2");
        for (Map.Entry<String, AnimationDefinition> entry : JsonModels.animations(name).entrySet()) {
            AnimationDefinition definition = entry.getValue();
            Map<ModelPart, Set<AnimationChannel.Target>> channels = new HashMap<>();
            definition.boneAnimations().forEach((bone, list) -> {
                Set<AnimationChannel.Target> targets = new HashSet<>();
                for (AnimationChannel channel : list) targets.add(channel.target());
                if (this.parts.containsKey(bone)) channels.put(this.parts.get(bone), targets);
            });
            this.clips.put(entry.getKey(), new Clip(definition.bake(this.root()), (long) (definition.lengthInSeconds() * 1000.0F), definition.looping(), channels));
        }
    }

    public boolean has(String role) {
        return this.clips.containsKey(role);
    }

    /** As partes do tronco até o osso, de fora para dentro; vazio = não há esse osso. */
    public List<ModelPart> path(String bone) {
        List<ModelPart> path = new ArrayList<>();
        for (String at = bone; at != null && this.parts.containsKey(at); at = this.parents.get(at)) path.addFirst(this.parts.get(at));
        return path;
    }

    private String pose(CreatureRenderState state) {
        FangLook look = state.fangs;
        if (!look.pose.isEmpty() && this.has(look.pose)) return look.pose;
        if (state.walkAnimationSpeed <= 0.05F) return "idle";
        return look.running && this.has("run") ? "run" : this.has("walk") ? "walk" : "idle";
    }

    @Override
    public void setupAnim(CreatureRenderState state) {
        super.setupAnim(state);
        for (ModelPart part : this.hidden) part.visible = true;
        this.hidden.clear();
        FangLook look = state.fangs;
        Clip death = state.deathSeconds > 0.0F ? this.clips.get("death") : null;
        if (death != null) {
            death.play((long) (state.deathSeconds * 1000.0F), false);
            return;
        }
        long age = (long) (state.ageInTicks * 50.0F);
        Clip base = this.clips.get(this.pose(state));
        if (base != null) base.play(base.loop() ? age : age % Math.max(1L, base.length()), look.poseAtEnd);
        for (String name : look.loops) {
            Clip loop = this.clips.get(name);
            if (loop == null) continue;
            loop.channels().forEach(FangModel::clear);
            loop.play(age, false);
        }
        Clip action = state.actionRole.isEmpty() ? null : this.clips.get(state.actionRole);
        if (action != null) {
            action.channels().forEach(FangModel::clear);
            action.play((long) (state.actionSeconds * 1000.0F), false);
        }
        look.turns.forEach((bone, turn) -> {
            ModelPart part = this.parts.get(bone);
            if (part == null) return;
            part.xRot += turn[0] * RAD;
            part.yRot += turn[1] * RAD;
            part.zRot += turn[2] * RAD;
        });
        if (look.headLook) {
            float pitch = (state.xRot + look.headPitch) * RAD, yaw = state.yRot * RAD;
            if (this.head != null) {
                this.head.xRot = pitch;
                this.head.yRot = yaw;
            }
            if (this.head2 != null) {
                // a segunda cabeça olha junto, mas passeia
                this.head2.xRot = pitch - (float) Math.sin(look.secondHead * 0.7F + 1.0F) * 0.14F;
                this.head2.yRot = yaw - (float) Math.sin(look.secondHead) * 0.384F;
            }
        }
        look.bones.forEach((bone, size) -> {
            ModelPart part = this.parts.get(bone);
            if (part == null) return;
            if (size <= 0.0F) {
                part.visible = false;
                this.hidden.add(part);
            }
            part.xScale *= size;
            part.yScale *= size;
            part.zScale *= size;
        });
        this.finish(state);
    }

    /** O que o original soma aos ossos depois das animações. */
    protected void finish(CreatureRenderState state) {}

    protected final ModelPart part(String bone) {
        ModelPart part = this.parts.get(bone);
        if (part == null) throw new IllegalArgumentException("sem o osso " + bone);
        return part;
    }

    /** O osso some só neste quadro. */
    protected final void hide(String bone) {
        ModelPart part = this.part(bone);
        part.visible = false;
        this.hidden.add(part);
    }

    /** O valor que as animações guardam num osso vazio: o quanto ele saiu do lugar para o lado. */
    protected final float control(String bone) {
        ModelPart part = this.part(bone);
        return part.x - part.getInitialPose().x();
    }

    /** O golpe não soma à pose de fundo: toma o lugar dela nos canais que mexe. */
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
