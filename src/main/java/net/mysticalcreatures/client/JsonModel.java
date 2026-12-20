package net.mysticalcreatures.client;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;
import java.util.Map;
import net.minecraft.client.animation.AnimationDefinition;
import net.minecraft.client.animation.KeyframeAnimation;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.geom.ModelPart;
import org.jspecify.annotations.Nullable;

/** Modelo carregado de JSON por {@link JsonModels}: escolhe a animação pelo que o animal está fazendo. */
public class JsonModel extends EntityModel<CreatureRenderState> {
    private final Map<String, KeyframeAnimation> animations = new HashMap<>();
    private final float attackLength;
    private final @Nullable ModelPart head;
    // modelo sem animação própria: anda, bate asa e balança a cauda pelo nome das partes
    private final boolean procedural;
    private final List<Limb> legs = new ArrayList<>(), wings = new ArrayList<>();
    private final List<ModelPart> tails = new ArrayList<>();
    // modelos com dois pares de asas: um aberto (só em voo) e um fechado (no chão)
    private final List<ModelPart> openWings = new ArrayList<>(), closedWings = new ArrayList<>();

    private record Limb(ModelPart part, float phase) {}

    private static final Pattern LIMB = Pattern.compile("leg|arm|foot|feet|paw|thigh|flipper");
    private static final Pattern LEFT = Pattern.compile("left|(^|_)l(_|$)|_l\\d*$|^l[A-Z]");
    private static final Pattern FRONT = Pattern.compile("front|arm|fore|hand");

    public JsonModel(ModelPart root, String name) {
        super(root);
        for (Map.Entry<String, AnimationDefinition> entry : JsonModels.animations(name).entrySet()) {
            this.animations.put(entry.getKey(), entry.getValue().bake(root));
        }
        this.attackLength = JsonModels.animationLength(name, "attack");
        String headName = JsonModels.head(name);
        ModelPart found = null;
        if (headName != null) {
            for (ModelPart part : root.getAllParts()) {
                if (part.hasChild(headName)) found = part.getChild(headName);
            }
        }
        this.head = found;
        this.procedural = !this.animations.containsKey("idle") && !this.animations.containsKey("walk") && !this.animations.containsKey("swim");
        if (this.procedural) {
            Map<String, ModelPart> byName = new HashMap<>();
            Map<String, String> tree = JsonModels.partTree(name);
            for (ModelPart part : root.getAllParts()) {
                for (String partName : tree.keySet()) if (part.hasChild(partName)) byName.put(partName, part.getChild(partName));
            }
            for (Map.Entry<String, String> entry : tree.entrySet()) {
                String raw = entry.getKey(), n = raw.toLowerCase(Locale.ROOT), parent = entry.getValue().toLowerCase(Locale.ROOT);
                ModelPart part = byName.get(raw);
                if (part == null) continue;
                boolean left = LEFT.matcher(n).find() || LEFT.matcher(raw).find();
                if (n.endsWith("wing_open")) {
                    this.openWings.add(part);
                    this.wings.add(new Limb(part, left ? -1.0F : 1.0F));
                } else if (n.endsWith("wing") && tree.containsKey(raw + "_open")) {
                    this.closedWings.add(part);
                } else if (n.contains("wing")) {
                    if (!parent.contains("wing")) this.wings.add(new Limb(part, left ? -1.0F : 1.0F));
                } else if (n.contains("tail")) {
                    if (!parent.contains("tail")) this.tails.add(part);
                } else if (LIMB.matcher(n).find() && !LIMB.matcher(parent).find()) {
                    boolean front = FRONT.matcher(n).find();
                    this.legs.add(new Limb(part, left ^ front ? 0.0F : (float) Math.PI));
                }
            }
        }
    }

    /** O modelo tem esta animação ("death", "change"...). */
    public boolean hasAnimation(String role) {
        return this.animations.containsKey(role);
    }

    @Override
    public void setupAnim(CreatureRenderState state) {
        super.setupAnim(state);
        // morrendo: só a animação de morte, que segura o último quadro
        KeyframeAnimation death = state.deathSeconds > 0.0F ? this.animations.get("death") : null;
        if (death != null) {
            death.apply((long) (state.deathSeconds * 1000.0F), 1.0F);
            return;
        }
        // ação com animação própria (rugido, tiro, arremesso, golpe dos orcs): toca só ela, pelo tempo dela, como o
        // controlador único do original, que troca uma animação pela outra
        KeyframeAnimation action = state.actionRole.isEmpty() ? null : this.animations.get(state.actionRole);
        if (action != null) {
            action.apply((long) (state.actionSeconds * 1000.0F), 1.0F);
            return;
        }
        boolean moving = state.walkAnimationSpeed > 0.05F;
        String role;
        if (state.sleeping && this.animations.containsKey("sleep")) role = "sleep";
        else if (state.flying && this.animations.containsKey("fly")) role = "fly";
        else if (state.aquatic || state.isInWater) role = moving && this.animations.containsKey("swim") ? "swim" : "idle";
        else if (moving) role = state.running && this.animations.containsKey("run") ? "run" : this.animations.containsKey("walk") ? "walk" : "swim";
        else role = "idle";

        KeyframeAnimation animation = this.animations.get(role);
        if (animation == null) animation = this.animations.get("idle");
        if (animation != null) animation.apply((long) (state.ageInTicks * 50.0F), 1.0F);
        // pose somada no chão (asas fechadas), para quem tem
        KeyframeAnimation rest = state.flying ? null : this.animations.get("rest");
        if (rest != null) rest.apply((long) (state.ageInTicks * 50.0F), 1.0F);

        if (this.procedural) {
            float speed = Math.min(state.walkAnimationSpeed, 1.0F);
            boolean wet = state.aquatic || state.isInWater;
            for (Limb leg : this.legs) leg.part().xRot += (float) Math.cos(state.walkAnimationPos * 0.6662F + leg.phase()) * (wet ? 0.4F : 1.0F) * speed;
            for (ModelPart wing : this.openWings) wing.visible = state.flying;
            for (ModelPart wing : this.closedWings) wing.visible = !state.flying;
            for (Limb wing : this.wings) {
                if (state.flying) wing.part().zRot += wing.phase() * (float) Math.cos(state.ageInTicks * 1.2F) * 0.7F;
            }
            for (ModelPart tail : this.tails) {
                tail.yRot += (float) Math.cos(state.ageInTicks * 0.12F) * 0.08F;
                if (wet) tail.yRot += (float) Math.cos(state.ageInTicks * 0.35F) * 0.3F * (0.4F + speed);
            }
        }

        KeyframeAnimation attack = this.animations.get("attack");
        if (attack != null && state.attackProgress >= 0.0F) {
            attack.apply((long) (state.attackProgress * this.attackLength * 1000.0F), 1.0F);
        }
        if (this.head != null && !state.aquatic && !state.sleeping) {
            this.head.yRot += state.yRot * (float) (Math.PI / 180.0);
            this.head.xRot += state.xRot * (float) (Math.PI / 180.0);
        }
    }
}
