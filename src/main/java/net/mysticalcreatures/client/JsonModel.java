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
    // onde o item da mão e o da cabeça são desenhados: as partes do tronco até o osso, de fora para dentro
    private final List<ModelPart> itemPath, hatPath;
    private final boolean bowBone;
    // os cogumelos da cabeça do fantasma, que só aparecem com o cogumelo posto
    private final @Nullable ModelPart mushroomRed, mushroomBrown;
    // os braços dos gnomos, que miram e golpeiam sem animação (no original, tudo no código)
    private final @Nullable ModelPart rightArm, leftArm;
    // os arreios, o baú e as peças de armadura das montarias, que só aparecem quando ela os tem
    private final List<ModelPart> saddle = new ArrayList<>(), chests = new ArrayList<>(), armor = new ArrayList<>();
    /** O clarão do cano (o engenheiro lagarto), visível só no tiro. */
    private final List<ModelPart> muzzle = new ArrayList<>();
    /** Anões: o passo pela distância (0 = pelo relógio), as ações somadas à pose e as que entram e saem devagar. */
    private final float stride;
    private final java.util.Set<String> overlays;
    private final Map<String, Float> lengths = new HashMap<>();
    /** O caminho até o barril do estalajadeiro esqueleto, que incha com o pavio; vazio = não há. */
    private final List<ModelPart> barrelPath;

    private record Limb(ModelPart part, float phase) {}

    private static final Pattern LIMB = Pattern.compile("leg|arm|foot|feet|paw|thigh|flipper");
    private static final Pattern LEFT = Pattern.compile("left|(^|_)l(_|$)|_l\\d*$|^l[A-Z]");
    private static final Pattern FRONT = Pattern.compile("front|arm|fore|hand");

    public JsonModel(ModelPart layer, String name) {
        this(name, JsonModels.hasFaces(name) ? JsonModels.bake(name) : layer);
    }

    private JsonModel(String name, ModelPart root) {
        super(root);
        for (Map.Entry<String, AnimationDefinition> entry : JsonModels.animations(name).entrySet()) {
            this.animations.put(entry.getKey(), entry.getValue().bake(root));
        }
        this.attackLength = JsonModels.animationLength(name, "attack");
        this.stride = JsonModels.stride(name);
        this.overlays = JsonModels.overlays(name);
        for (String role : this.animations.keySet()) this.lengths.put(role, JsonModels.animationLength(name, role));
        String headName = JsonModels.head(name);
        ModelPart found = null;
        if (headName != null) {
            for (ModelPart part : root.getAllParts()) {
                if (part.hasChild(headName)) found = part.getChild(headName);
            }
        }
        this.head = found;
        Map<String, String> parents = JsonModels.partTree(name);
        Map<String, ModelPart> parts = new HashMap<>();
        for (ModelPart part : root.getAllParts()) {
            for (String partName : parents.keySet()) if (part.hasChild(partName)) parts.put(partName, part.getChild(partName));
        }
        this.bowBone = !parts.containsKey("item") && parts.containsKey("bow");
        this.itemPath = path(parts, parents, this.bowBone ? "bow" : "item");
        this.hatPath = path(parts, parents, "glow_1");
        this.barrelPath = path(parts, parents, "Barrel");
        this.mushroomRed = parts.get("mushroom_red");
        this.mushroomBrown = parts.get("mushroom_brown");
        this.rightArm = parts.get("right_arm");
        this.leftArm = parts.get("left_arm");
        for (String bone : List.of("saddle", "bridle")) if (parts.containsKey(bone)) this.saddle.add(parts.get(bone));
        for (String bone : List.of("chests", "chests2")) if (parts.containsKey(bone)) this.chests.add(parts.get(bone));
        for (String bone : List.of("armor1", "armor2", "armor3")) if (parts.containsKey(bone)) this.armor.add(parts.get(bone));
        for (String bone : List.of("fire_1", "fire_2")) if (parts.containsKey(bone)) this.muzzle.add(parts.get(bone));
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

    private static List<ModelPart> path(Map<String, ModelPart> parts, Map<String, String> parents, String bone) {
        List<ModelPart> path = new ArrayList<>();
        for (String at = bone; at != null && parts.containsKey(at); at = parents.get(at)) path.addFirst(parts.get(at));
        return path;
    }

    /** As partes até o osso do item da mão; vazio = o modelo não segura nada. */
    public List<ModelPart> itemPath() {
        return this.itemPath;
    }

    /** O osso da mão é o do arco (o gnomo arqueiro): o item vai como na mão direita, não solto. */
    public boolean bowBone() {
        return this.bowBone;
    }

    /** As partes até o osso da cabeça onde vai o chapéu (o fantasma); vazio = nenhum. */
    public List<ModelPart> hatPath() {
        return this.hatPath;
    }

    /** As partes até o barril (os estalajadeiros anões). */
    public List<ModelPart> barrelPath() {
        return this.barrelPath;
    }

    private static float smooth(float t) {
        float x = Math.clamp(t, 0.0F, 1.0F);
        return x * x * (3.0F - 2.0F * x);
    }

    /** Quanto da pose é da ação: as pausas e as conversas entram e saem em 8 ticks, sentar entra em 4 e levantar sai em 4. */
    private float actionWeight(String role, float seconds) {
        float ticks = seconds * 20.0F, left = this.lengths.getOrDefault(role, 0.0F) * 20.0F - ticks;
        if (role.startsWith("break") || role.startsWith("talk")) return smooth(ticks / 8.0F) * smooth(left / 8.0F);
        if (role.equals("sit_down")) return smooth(ticks / 4.0F);
        return role.equals("sit_up") ? smooth(left / 4.0F) : 1.0F;
    }

    /**
     * A pose dos anões, como no controlador do original: parado sempre toca e o andar soma por cima pela distância; as
     * pausas, a conversa, o sentar e a saída do chão tomam a pose toda, aos poucos; o golpe e os gestos somam por cima.
     */
    private void animateSteps(CreatureRenderState state) {
        KeyframeAnimation action = state.actionRole.isEmpty() ? null : this.animations.get(state.actionRole);
        boolean over = this.overlays.contains(state.actionRole);
        float whole = action != null && !over ? this.actionWeight(state.actionRole, state.actionSeconds) : 0.0F;
        long age = (long) (state.ageInTicks * 50.0F);
        float base = 1.0F - whole;
        if (base > 0.0F) {
            KeyframeAnimation sit = state.sitting ? this.animations.get("sit") : null;
            if (sit != null) {
                sit.apply(age, base);
            } else {
                KeyframeAnimation idle = this.animations.get("idle"), walk = this.animations.get("walk"), run = this.animations.get("run");
                if (idle != null) idle.apply(age, base);
                if (walk != null) walk.apply((long) (state.walkAnimationPos * this.stride * 50.0F), Math.min(state.walkAnimationSpeed * this.stride, 1.0F) * base);
                if (run != null && (state.running || state.displayFireAnimation)) run.apply(age, base);
            }
        }
        if (action != null) action.apply((long) (state.actionSeconds * 1000.0F), over ? 1.0F : whole);
        KeyframeAnimation attack = this.animations.get("attack");
        if (attack != null && state.attackProgress >= 0.0F && whole == 0.0F) attack.apply((long) (state.attackProgress * this.attackLength * 1000.0F), 1.0F);
        if (this.head != null && !state.actionRole.equals("spawn")) {
            this.head.yRot += state.yRot * (float) (Math.PI / 180.0) * base;
            this.head.xRot += state.xRot * (float) (Math.PI / 180.0) * base;
        }
        if (state.fuse > 0.0F && !this.barrelPath.isEmpty()) {
            // o barril incha como o creeper
            ModelPart barrel = this.barrelPath.getLast();
            float p = state.fuse, wobble = 1.0F + (float) Math.sin(p * 100.0F) * p * 0.01F, swell = p * p * p * p;
            barrel.xScale = barrel.zScale = (1.0F + 0.4F * swell) * wobble;
            barrel.yScale = (1.0F + 0.1F * swell) / wobble;
        }
    }

    /** O modelo tem esta animação ("death", "change"...). */
    public boolean hasAnimation(String role) {
        return this.animations.containsKey(role);
    }

    @Override
    public void setupAnim(CreatureRenderState state) {
        super.setupAnim(state);
        if (this.mushroomRed != null) this.mushroomRed.visible = state.mushroom == 1;
        if (this.mushroomBrown != null) this.mushroomBrown.visible = state.mushroom == 2;
        // o clarão do cano do engenheiro lagarto só aparece no tiro
        for (ModelPart flash : this.muzzle) flash.visible = state.actionRole.equals("shoot");
        if (state.mount) {
            for (ModelPart part : this.saddle) part.visible = state.saddled;
            for (ModelPart part : this.chests) part.visible = state.chested;
            for (ModelPart part : this.armor) part.visible = state.armored;
        }
        // morrendo: só a animação de morte, que segura o último quadro
        KeyframeAnimation death = state.deathSeconds > 0.0F ? this.animations.get("death") : null;
        if (death != null) {
            death.apply((long) (state.deathSeconds * 1000.0F), 1.0F);
            return;
        }
        if (this.stride > 0.0F) {
            this.animateSteps(state);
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
        // dormir ganha de sentar (a montaria dorme sentada)
        if (state.sleeping && this.animations.containsKey("sleep")) role = "sleep";
        else if (state.sitting && this.animations.containsKey("sit")) role = "sit";
        else if (state.climbing && this.animations.containsKey("climb")) role = "climb";
        else if (state.flying && this.animations.containsKey("fly")) role = "fly";
        else if (state.aquatic || state.isInWater) role = moving && this.animations.containsKey("swim") ? "swim" : "idle";
        else if (moving) role = state.running && this.animations.containsKey("run") ? "run" : this.animations.containsKey("walk") ? "walk" : "swim";
        else role = "idle";

        // segurando item, os braços trocam de pose (o controlador dos braços do fantasma)
        if (state.holding && this.animations.containsKey(role + "_hold")) role += "_hold";
        KeyframeAnimation animation = this.animations.get(role);
        if (animation == null) animation = this.animations.get("idle");
        // ferido: a animação "hit" no lugar da de andar ou parado, pelo tempo do ferimento (os lagartos do tral)
        KeyframeAnimation hit = state.hurtSeconds >= 0.0F ? this.animations.get("hit") : null;
        if (hit != null) hit.apply((long) (state.hurtSeconds * 1000.0F), 1.0F);
        else if (animation != null) animation.apply((long) (state.ageInTicks * 50.0F), 1.0F);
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
            // gnomos: mirando, os dois braços à frente; o golpe joga o braço da espada para trás e volta
            if (this.rightArm != null && this.leftArm != null) {
                if (state.aiming) {
                    this.rightArm.xRot = -1.5F;
                    this.leftArm.xRot = -1.5F;
                } else if (state.attackProgress >= 0.0F && !this.animations.containsKey("attack")) {
                    this.rightArm.xRot = (float) Math.sin(state.attackProgress * Math.PI) * 2.2F;
                }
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
