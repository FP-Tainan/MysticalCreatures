package net.mysticalcreatures.client;

import com.mojang.blaze3d.vertex.PoseStack;
import java.util.List;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.resources.Identifier;
import net.mysticalcreatures.Kind;
import net.mysticalcreatures.MysticalCreatures;
import net.mysticalcreatures.entity.Creature;

/** Renderizador único: escolhe a textura e, quando a variante tem um próprio, o modelo pela variante do indivíduo. */
public class CreatureRenderer extends MobRenderer<Creature, CreatureRenderState, EntityModel<CreatureRenderState>> {
    private final Identifier[] textures;
    private final Identifier[] glows;
    /** A textura sem o elmo de cada variante (o bruto lagarto); as outras criaturas não usam. */
    private final Identifier[] bare;
    /** Um modelo por variante; quando a criatura tem um só, a lista tem um. */
    private final List<EntityModel<CreatureRenderState>> models;
    private final boolean swims;
    private final Kind.Prim prim;
    private final Kind.Mowz mowz;
    private final Kind.Ice ice;
    private final float alpha;
    /** As texturas que as criaturas do Mo'Creatures pedem pelo nome. */
    private final java.util.Map<String, Identifier> named = new java.util.HashMap<>();
    // o item que aparece na mão vazia; a pilha nasce no primeiro desenho (os componentes dos itens ainda não existem aqui)
    private final net.minecraft.world.item.@org.jspecify.annotations.Nullable Item shownItem;
    private net.minecraft.world.item.ItemStack shownStack = net.minecraft.world.item.ItemStack.EMPTY;

    public CreatureRenderer(EntityRendererProvider.Context context, Kind kind, List<EntityModel<CreatureRenderState>> models, float shadow) {
        super(context, models.getFirst(), shadow);
        this.models = List.copyOf(models);
        this.textures = kind.variants.stream().map(name -> MysticalCreatures.id("textures/entity/" + name + ".png")).toArray(Identifier[]::new);
        this.glows = kind.variants.stream().map(name -> kind.glowing.contains(name) ? MysticalCreatures.id("textures/entity/" + name + "_glow.png") : null).toArray(Identifier[]::new);
        this.bare = kind.variants.stream().map(name -> MysticalCreatures.id("textures/entity/" + name + "_bare.png")).toArray(Identifier[]::new);
        this.swims = kind.move == Kind.Move.SWIM;
        this.alpha = kind.alpha;
        this.shownItem = kind.shownItem;
        if (!kind.glowing.isEmpty()) this.addLayer(new GlowLayer(this));
        this.addLayer(new ItemLayer(this));
        if (kind.mount != null) this.addLayer(new MountLayer(this));
        if (kind.lizard != Kind.Lizard.NONE) this.addLayer(new BannerLayer(this, context));
        if (kind.brain == Kind.Brain.SKELETON_DWARF && kind.dwarf == Kind.Dwarf.INNKEEPER) this.addLayer(new BarrelLayer(this));
        if (kind.moc == Kind.Moc.BIG_GOLEM) this.addLayer(new SwirlLayer(this));
        this.prim = kind.prim;
        this.mowz = kind.mowz;
        this.ice = kind.ice;
        if (kind.ice != Kind.Ice.NONE) net.mysticalcreatures.client.ice.IceRenderers.layers(this, context, kind.ice);
        else if (kind.brain == Kind.Brain.MOWZIE) net.mysticalcreatures.client.mowz.MowzRenderers.layers(this, context, kind.mowz);
        if (kind.brain == Kind.Brain.PRIMITIVE) this.addLayer(new net.mysticalcreatures.client.prim.PrimLayer(this, context, kind.prim));
        if (kind.brain == Kind.Brain.FANGS) this.addLayer(new net.mysticalcreatures.client.fangs.FangLayer(this));
    }

    private Identifier named(String texture) {
        return this.named.computeIfAbsent(texture, name -> MysticalCreatures.id("textures/entity/" + name + ".png"));
    }

    /** A energia que corre pelo golem de pedras, na cor do estado dele. */
    static final class SwirlLayer extends net.minecraft.client.renderer.entity.layers.RenderLayer<CreatureRenderState, EntityModel<CreatureRenderState>> {
        SwirlLayer(net.minecraft.client.renderer.entity.RenderLayerParent<CreatureRenderState, EntityModel<CreatureRenderState>> parent) {
            super(parent);
        }

        @Override
        public void submit(PoseStack poseStack, SubmitNodeCollector collector, int light, CreatureRenderState state, float yRot, float xRot) {
            if (state.moc.effect.isEmpty() || state.isInvisible) return;
            float flow = state.ageInTicks * 0.01F % 1.0F;
            collector.order(1).submitModel(this.getParentModel(), state, poseStack,
                    net.minecraft.client.renderer.rendertype.RenderTypes.energySwirl(MysticalCreatures.id("textures/entity/" + state.moc.effect + ".png"), flow, flow), light,
                    net.minecraft.client.renderer.texture.OverlayTexture.NO_OVERLAY, 0xFF808080, null, state.outlineColor);
        }
    }

    /** O barril do estalajadeiro esqueleto pisca de branco enquanto o pavio queima. */
    static final class BarrelLayer extends net.minecraft.client.renderer.entity.layers.RenderLayer<CreatureRenderState, EntityModel<CreatureRenderState>> {
        BarrelLayer(net.minecraft.client.renderer.entity.RenderLayerParent<CreatureRenderState, EntityModel<CreatureRenderState>> parent) {
            super(parent);
        }

        @Override
        public void submit(PoseStack poseStack, SubmitNodeCollector collector, int light, CreatureRenderState state, float yRot, float xRot) {
            if (state.fuse <= 0.0F || (int) (state.fuse * 10.0F) % 2 == 0 || !(this.getParentModel() instanceof JsonModel model) || model.barrelPath().isEmpty() || state.texture == null) return;
            poseStack.pushPose();
            model.root().translateAndRotate(poseStack);
            for (net.minecraft.client.model.geom.ModelPart part : model.barrelPath().subList(0, model.barrelPath().size() - 1)) part.translateAndRotate(poseStack);
            collector.order(1).submitModelPart(model.barrelPath().getLast(), poseStack, net.minecraft.client.renderer.rendertype.RenderTypes.entityCutout(state.texture), light,
                    net.minecraft.client.renderer.texture.OverlayTexture.pack(Math.clamp(state.fuse, 0.5F, 1.0F), false), null);
            poseStack.popPose();
        }
    }

    /** O modelo que a variante usa. */
    public EntityModel<CreatureRenderState> modelFor(int variant) {
        return this.models.get(Math.min(Math.max(variant, 0), this.models.size() - 1));
    }

    /** Segunda passada do modelo com a textura de brilho, sem sombra da luz do mundo. */
    static final class GlowLayer extends net.minecraft.client.renderer.entity.layers.RenderLayer<CreatureRenderState, EntityModel<CreatureRenderState>> {
        GlowLayer(net.minecraft.client.renderer.entity.RenderLayerParent<CreatureRenderState, EntityModel<CreatureRenderState>> parent) {
            super(parent);
        }

        @Override
        public void submit(PoseStack poseStack, SubmitNodeCollector collector, int light, CreatureRenderState state, float yRot, float xRot) {
            if (state.glow == null) return;
            collector.order(1).submitModel(this.getParentModel(), state, poseStack, net.minecraft.client.renderer.rendertype.RenderTypes.eyes(state.glow),
                    light, net.minecraft.client.renderer.texture.OverlayTexture.NO_OVERLAY, state.outlineColor);
        }
    }

    /**
     * O item da mão no osso {@code item}, solto e a 60% (o fantasma, o fantasminha e o kodama), ou como na mão direita no
     * osso {@code bow} (o arco do gnomo arqueiro); o da cabeça no osso {@code glow_1}, como no original.
     */
    static final class ItemLayer extends net.minecraft.client.renderer.entity.layers.RenderLayer<CreatureRenderState, EntityModel<CreatureRenderState>> {
        ItemLayer(net.minecraft.client.renderer.entity.RenderLayerParent<CreatureRenderState, EntityModel<CreatureRenderState>> parent) {
            super(parent);
        }

        @Override
        public void submit(PoseStack poseStack, SubmitNodeCollector collector, int light, CreatureRenderState state, float yRot, float xRot) {
            if (!(this.getParentModel() instanceof JsonModel model)) return;
            if (!state.heldItem.isEmpty() && !model.itemPath().isEmpty()) {
                poseStack.pushPose();
                at(model, model.itemPath(), poseStack);
                // de volta ao espaço do GeckoLib (o conversor vira o modelo 180 graus em Z); o arco vai sem giro extra, como lá
                poseStack.rotateDegrees(com.mojang.math.Axis.ZP, 180.0F);
                if (!model.bowBone()) poseStack.scale(0.6F, 0.6F, 0.6F);
                state.heldItem.submit(poseStack, collector, light, net.minecraft.client.renderer.texture.OverlayTexture.NO_OVERLAY, state.outlineColor);
                poseStack.popPose();
            }
            if (!state.hatItem.isEmpty() && !model.hatPath().isEmpty()) {
                poseStack.pushPose();
                at(model, model.hatPath(), poseStack);
                poseStack.rotateDegrees(com.mojang.math.Axis.ZP, 180.0F);
                poseStack.translate(0.0F, 0.5F, 0.0F);
                poseStack.scale(0.5125F, 0.5125F, 0.5125F);
                state.hatItem.submit(poseStack, collector, light, net.minecraft.client.renderer.texture.OverlayTexture.NO_OVERLAY, state.outlineColor);
                poseStack.popPose();
            }
        }

        private static void at(JsonModel model, List<net.minecraft.client.model.geom.ModelPart> path, PoseStack poseStack) {
            model.root().translateAndRotate(poseStack);
            for (net.minecraft.client.model.geom.ModelPart part : path) part.translateAndRotate(poseStack);
        }
    }

    public void addMowzLayer(net.minecraft.client.renderer.entity.layers.RenderLayer<CreatureRenderState, EntityModel<CreatureRenderState>> layer) {
        this.addLayer(layer);
    }

    /** O Lanterno é a própria luz. */
    @Override
    protected int getBlockLightLevel(Creature entity, net.minecraft.core.BlockPos pos) {
        return this.mowz == Kind.Mowz.LANTERN ? 15 : super.getBlockLightLevel(entity, pos);
    }

    /** O corpo translúcido dos fantasmas. */
    @Override
    protected int getModelTint(CreatureRenderState state) {
        if (state.moc.alpha < 1.0F || state.moc.shade < 1.0F) return net.minecraft.util.ARGB.colorFromFloat(state.moc.alpha, state.moc.shade, state.moc.shade, state.moc.shade);
        // o espírito do bosque tem a cor da casca da árvore dele
        if (this.prim == Kind.Prim.GROVE_SPRITE) return state.prim.tint;
        float alpha = this.alpha * state.fangs.alpha * state.mowz.alpha;
        return alpha < 1.0F ? net.minecraft.util.ARGB.white(alpha) : -1;
    }

    @Override
    protected net.minecraft.client.renderer.rendertype.@org.jspecify.annotations.Nullable RenderType getRenderType(CreatureRenderState state, boolean bodyVisible, boolean forceTransparent, boolean glowing) {
        if ((this.alpha < 1.0F || state.moc.alpha < 1.0F || state.fangs.alpha < 1.0F || state.mowz.alpha < 1.0F) && bodyVisible) return net.minecraft.client.renderer.rendertype.RenderTypes.entityTranslucent(this.getTextureLocation(state));
        return super.getRenderType(state, bodyVisible, forceTransparent, glowing);
    }

    @Override
    public CreatureRenderState createRenderState() {
        return new CreatureRenderState();
    }

    @Override
    public void extractRenderState(Creature entity, CreatureRenderState state, float partialTick) {
        super.extractRenderState(entity, state, partialTick);
        state.variant = Math.floorMod(entity.getVariant(), this.textures.length);
        // a cara de fôlego do yeti tapa a da variante por um tempo
        int skin = entity.getSkin() >= 0 ? Math.floorMod(entity.getSkin(), this.textures.length) : state.variant;
        state.texture = this.textures[skin];
        // o bruto lagarto perde o elmo na metade da vida (volta se ele se curar, como no original)
        if (entity.kind().lizard == net.mysticalcreatures.Kind.Lizard.BRUTE && entity.getHealth() <= entity.getMaxHealth() / 2.0F) state.texture = this.bare[skin];
        if (entity instanceof net.mysticalcreatures.entity.moc.MocCreature moc) {
            moc.look(state.moc, partialTick);
            state.texture = this.named(state.moc.texture);
        }
        // o creepling só brilha domado
        state.glow = entity.kind().glowsTame && !entity.isTame() ? null : this.glows[skin];
        if (entity instanceof net.mysticalcreatures.entity.fangs.FangCreature fang) this.extractFang(fang, state, partialTick);
        if (entity instanceof net.mysticalcreatures.entity.prim.PrimCreature creature) {
            net.mysticalcreatures.client.prim.PrimRenderers.extract(creature, state, this.itemModelResolver, partialTick);
            if (!state.prim.texture.isEmpty()) state.texture = this.named(state.prim.texture);
        }
        if (entity instanceof net.mysticalcreatures.entity.mowz.MowzieCreature creature) {
            net.mysticalcreatures.client.mowz.MowzRenderers.extract(creature, state, this.itemModelResolver, partialTick);
            if (creature instanceof net.mysticalcreatures.entity.ice.IceCreature beast) net.mysticalcreatures.client.ice.IceRenderers.extract(beast, state, this.itemModelResolver, partialTick);
            if (!state.mowz.texture.isEmpty()) state.texture = this.named(state.mowz.texture);
        }
        state.flying = entity.isFlying();
        state.aquatic = this.swims;
        state.running = entity.isAggressive();
        state.sitting = entity.isInSittingPose();
        // no original o goblin dorme, e o glitteron senta, agachado
        state.sleeping = false;
        if (entity.kind().brain == net.mysticalcreatures.Kind.Brain.GOBLIN && entity.isShiftKeyDown()) {
            if (entity.kind().goblin == net.mysticalcreatures.Kind.Goblin.GLITTERON) state.sitting = true;
            else state.sleeping = true;
        }
        net.minecraft.world.item.ItemStack held = entity.getMainHandItem();
        // o esqueleto e o zumbi do Luminous não mostram o que seguram: o arco já é parte do modelo
        if (entity.kind().brain == net.mysticalcreatures.Kind.Brain.UNDEAD) held = net.minecraft.world.item.ItemStack.EMPTY;
        this.extractDwarf(entity, state);
        // o presente (ou a gema que ele come) fica na mão no lugar da ferramenta
        if (entity instanceof net.mysticalcreatures.entity.Dwarf dwarf && !dwarf.gift().isEmpty()) held = dwarf.gift();
        state.converting = entity instanceof net.mysticalcreatures.entity.Undead undead && undead.isConverting();
        state.holding = !held.isEmpty();
        state.aiming = entity.isAggressive() && this.modelFor(state.variant) instanceof JsonModel aim && aim.bowBone();
        if (held.isEmpty() && this.shownItem != null) {
            if (this.shownStack.isEmpty()) this.shownStack = new net.minecraft.world.item.ItemStack(this.shownItem);
            held = this.shownStack;
        }
        boolean bow = this.modelFor(state.variant) instanceof JsonModel json && json.bowBone();
        this.itemModelResolver.updateForLiving(state.heldItem, held, bow || this.ice == Kind.Ice.IVY ? net.minecraft.world.item.ItemDisplayContext.THIRD_PERSON_RIGHT_HAND
                : net.minecraft.world.item.ItemDisplayContext.GROUND, entity);
        net.minecraft.world.item.ItemStack hat = entity.getItemBySlot(net.minecraft.world.entity.EquipmentSlot.HEAD);
        state.mushroom = hat.is(net.minecraft.world.item.Items.RED_MUSHROOM) ? 1 : hat.is(net.minecraft.world.item.Items.BROWN_MUSHROOM) ? 2 : 0;
        if (state.mushroom == 0) this.itemModelResolver.updateForLiving(state.hatItem, hat, net.minecraft.world.item.ItemDisplayContext.HEAD, entity);
        else state.hatItem.clear();
        state.attackProgress = entity.attackProgress(partialTick);
        state.actionRole = entity.action().role;
        state.actionSeconds = entity.actionSeconds(partialTick);
        if (entity instanceof net.mysticalcreatures.entity.mowz.MowzieCreature) net.mysticalcreatures.client.mowz.MowzRenderers.act(state);
        // o esqueleto sai do chão no primeiro segundo de vida
        if (entity instanceof net.mysticalcreatures.entity.SkeletonDwarf skeleton && skeleton.isRising()) {
            state.actionRole = "spawn";
            state.actionSeconds = (skeleton.tickCount + partialTick) / 20.0F;
        }
        state.hurtSeconds = entity.hurtTime > 0 ? (10 - entity.hurtTime + partialTick) * 0.05F : -1.0F;
        // a fera que tem animação de morte toca ela no lugar da queda de lado do jogo
        state.deathSeconds = 0.0F;
        if (state.deathTime > 0.0F && entity.kind().deathTicks > 0 && (this.modelFor(state.variant) instanceof JsonModel json ? json.hasAnimation("death") : this.modelFor(state.variant) instanceof net.mysticalcreatures.client.fangs.FangModel fang && fang.has("death"))) {
            state.deathSeconds = state.deathTime / 20.0F;
            state.deathTime = 0.0F;
        }
        // o grobô e os glitterons morrem de pé
        if (entity.kind().upright) state.deathTime = 0.0F;
        state.mount = false;
        state.climbing = false;
        state.armorTexture = null;
        state.overlays.clear();
        if (entity instanceof net.mysticalcreatures.entity.MountCreature mount) this.extractMount(mount, state);
        state.banner = entity.getItemBySlot(net.minecraft.world.entity.EquipmentSlot.SADDLE).is(net.mysticalcreatures.block.ModBlocks.LIZARD_BANNER.asItem());
        state.bannerScale = entity.kind().height / 3.0F;
    }

    /** As do Fangs n' Claws: a textura e o brilho do momento, os itens presos aos ossos e o verde do pasto onde o golem está. */
    private void extractFang(net.mysticalcreatures.entity.fangs.FangCreature entity, CreatureRenderState state, float partialTick) {
        net.mysticalcreatures.entity.fangs.FangLook look = state.fangs;
        entity.look(look, partialTick);
        if (!look.texture.isEmpty()) state.texture = this.named(look.texture);
        if (!look.glow) state.glow = null;
        for (net.minecraft.client.renderer.item.ItemStackRenderState item : state.boneItems.values()) item.clear();
        look.items.forEach((bone, stack) -> this.itemModelResolver.updateForLiving(state.boneItems.computeIfAbsent(bone, key -> new net.minecraft.client.renderer.item.ItemStackRenderState()), stack,
                bone.equals("leftItem") ? net.minecraft.world.item.ItemDisplayContext.THIRD_PERSON_LEFT_HAND : bone.equals("rightItem") ? net.minecraft.world.item.ItemDisplayContext.THIRD_PERSON_RIGHT_HAND
                        : net.minecraft.world.item.ItemDisplayContext.FIXED, entity));
        state.itemSeed = entity.getUUID().getMostSignificantBits();
        if (look.biomeGrass && entity.level() instanceof net.minecraft.client.multiplayer.ClientLevel level) {
            state.grassTint = net.minecraft.util.ARGB.opaque(net.minecraft.client.renderer.BiomeColors.getAverageGrassColor(level, entity.blockPosition()));
        }
    }

    /** Asas, cauda e sopro do dragão, e o corpo dos bichos do mar, vão muito além da caixa: eles nunca somem da tela por ela. */
    @Override
    protected boolean affectedByCulling(Creature entity) {
        return !this.ice.isDragon() && !this.ice.isSaint() && !this.ice.isSea() && this.ice != Kind.Ice.END_WHALE && this.ice != Kind.Ice.BONE_SERPENT && this.ice != Kind.Ice.VOID_WORM && this.ice != Kind.Ice.FARSEER && this.ice != Kind.Ice.MURMUR && this.ice != Kind.Ice.MUNGUS && super.affectedByCulling(entity);
    }

    /** O verme roxo tem 12 blocos de altura e a caixa dele, 5. */
    @Override
    protected net.minecraft.world.phys.AABB getBoundingBoxForCulling(Creature entity, float partialTick) {
        net.minecraft.world.phys.AABB box = super.getBoundingBoxForCulling(entity, partialTick);
        // o raio do olho do vazio vai até a presa, e as varas do colosso giram em volta dele
        if (this.prim == Kind.Prim.VOID_EYE) return box.inflate(16.0);
        if (this.prim != Kind.Prim.NONE) return box.inflate(1.0);
        // o machado, as asas e a cauda passam da caixa
        if (this.ice != Kind.Ice.NONE) return box.inflate(6.0);
        if (this.mowz != Kind.Mowz.NONE) return box.inflate(this.mowz == Kind.Mowz.NAGA ? 12.0 : 4.0);
        return entity.kind().fang == Kind.Fang.WORM ? box.inflate(12.0) : entity.kind().brain == Kind.Brain.FANGS ? box.inflate(2.0) : box;
    }

    /** As criaturas do Mo'Creatures: a parede que escalam, a inclinação, o tombo, o tamanho e o quanto descem, na ordem do original. */
    @Override
    protected void scale(CreatureRenderState state, PoseStack poseStack) {
        super.scale(state, poseStack);
        if (this.ice != Kind.Ice.NONE) net.mysticalcreatures.client.ice.IceRenderers.scale(this.ice, state, poseStack);
        if (this.prim != Kind.Prim.NONE) net.mysticalcreatures.client.prim.PrimRenderers.scale(this.prim, state, poseStack);
        if (state.fangs.spin != 0.0F) poseStack.rotateDegrees(com.mojang.math.Axis.YP, state.fangs.spin);
        if (state.fangs.size != 1.0F) poseStack.scale(state.fangs.size, state.fangs.size, state.fangs.size);
        net.mysticalcreatures.entity.moc.MocLook look = state.moc;
        if (look.climbing) poseStack.rotateDegrees(com.mojang.math.Axis.XP, -90.0F);
        if (look.pitch != 0.0F) poseStack.rotateDegrees(com.mojang.math.Axis.XP, -look.pitch);
        if (look.roll != 0.0F) poseStack.rotateDegrees(com.mojang.math.Axis.ZP, -look.roll);
        if (look.size != 1.0F) poseStack.scale(look.size, look.size, look.size);
        if (look.carried) {
            // o filhote pendurado na mão do dono
            poseStack.rotateDegrees(com.mojang.math.Axis.XP, 90.0F);
            poseStack.translate(-1.5F, -0.5F, -2.5F);
        }
        if (look.lift != 0.0F) poseStack.translate(0.0F, look.lift, 0.0F);
    }

    /** O creeper pisca de branco antes de explodir. */
    @Override
    protected float getWhiteOverlayProgress(CreatureRenderState state) {
        return net.mysticalcreatures.client.prim.PrimRenderers.flash(state.prim);
    }

    /** A aranha morre de barriga para cima. */
    @Override
    protected float getFlipDegrees() {
        return this.prim == Kind.Prim.MOTHER_SPIDER || this.prim == Kind.Prim.BABY_SPIDER ? 180.0F : super.getFlipDegrees();
    }

    /** A sombra da gosma acompanha o tamanho dela. */
    @Override
    protected float getShadowRadius(CreatureRenderState state) {
        // a do dragão cresce com ele
        if (this.ice.isDragon()) return super.getShadowRadius(state) * state.ice.size;
        // a Elokosa do dia tem menos da metade da sombra
        if (this.mowz == Kind.Mowz.ELOKOSA && !state.mowz.active) return super.getShadowRadius(state) * 0.444F;
        // o vidente que ainda não saiu do rasgo não faz sombra
        if (this.ice == Kind.Ice.FARSEER) return super.getShadowRadius(state) * state.ice.alex.opacity;
        if (this.mowz == Kind.Mowz.SCULPTOR) return super.getShadowRadius(state) * (1.0F - state.mowz.values[0]);
        return super.getShadowRadius(state) * (this.prim == Kind.Prim.BRAIN_SLIME || this.prim == Kind.Prim.TREASURE_SLIME ? state.prim.width : 1.0F);
    }

    @Override
    protected boolean isShaking(CreatureRenderState state) {
        return super.isShaking(state) || state.converting || state.moc.shaking;
    }

    /** Os anões: a gema que o aldeão pede, o pavio do estalajadeiro, a saída do chão e o golem adormecido ou desligado. */
    private void extractDwarf(Creature entity, CreatureRenderState state) {
        state.fuse = 0.0F;
        state.requestItem.clear();
        if (entity instanceof net.mysticalcreatures.entity.Dwarf dwarf && !dwarf.request().isEmpty() && !dwarf.isInSittingPose() && !state.isInvisible) {
            this.itemModelResolver.updateForLiving(state.requestItem, dwarf.request(), net.minecraft.world.item.ItemDisplayContext.GROUND, entity);
        }
        if (entity instanceof net.mysticalcreatures.entity.SkeletonDwarf skeleton) state.fuse = skeleton.fuse() / (float) net.mysticalcreatures.entity.SkeletonDwarf.FUSE_TICKS;
        if (entity instanceof net.mysticalcreatures.entity.GolemMole golem) {
            state.sleeping = golem.isOff() && !golem.isTame();
            state.sitting = golem.isOff() && golem.isTame();
            state.running = state.walkAnimationSpeed > 0.7F;
        }
    }

    /** Os pedaços de montaria: arreios, baú, armadura, sono, as cores da colelytra, o fogo do pesadelo e o brilho. */
    private void extractMount(net.mysticalcreatures.entity.MountCreature mount, CreatureRenderState state) {
        Kind kind = mount.kind();
        state.mount = true;
        state.saddled = mount.isSaddled();
        state.chested = mount.hasChest();
        state.climbing = mount.isClimbing();
        state.sleeping = mount.isMountSleeping();
        net.minecraft.world.item.ItemStack armor = mount.getBodyArmorItem();
        state.armored = !armor.isEmpty();
        if (state.armored) {
            String material = armor.is(net.minecraft.world.item.Items.LEATHER_HORSE_ARMOR) ? "leather" : armor.is(net.minecraft.world.item.Items.IRON_HORSE_ARMOR) ? "iron"
                    : armor.is(net.minecraft.world.item.Items.GOLDEN_HORSE_ARMOR) ? "gold" : armor.is(net.minecraft.world.item.Items.DIAMOND_HORSE_ARMOR) ? "diamond" : "other";
            state.armorTexture = MysticalCreatures.id("textures/entity/armor/" + kind.id + "_" + material + ".png");
            // a de couro sai na cor tingida (sem tinta, o marrom do couro)
            state.armorTint = material.equals("leather") ? net.minecraft.util.ARGB.opaque(net.minecraft.world.item.component.DyedItemColor.getOrDefault(armor, 0xA06540)) : -1;
        }
        if (kind.id.equals("colelytra")) {
            // a cor do casco e as três camadas de desenho (pintas, listras...) por cima
            state.texture = MysticalCreatures.id("textures/entity/colelytra/" + net.minecraft.world.item.DyeColor.byId(mount.getVariant()).getName() + ".png");
            int special = mount.special();
            for (int layer = 0; layer < 3; layer++) {
                int pattern = net.mysticalcreatures.entity.MountCreature.layerPattern(special, layer);
                if (pattern >= net.mysticalcreatures.entity.MountCreature.PATTERNS.length - 1) continue;
                String color = net.mysticalcreatures.entity.MountCreature.PATTERN_COLORS[Math.min(net.mysticalcreatures.entity.MountCreature.layerColor(special, layer), 2)];
                state.overlays.add(MysticalCreatures.id("textures/entity/colelytra/" + net.mysticalcreatures.entity.MountCreature.PATTERNS[pattern] + "_" + color + ".png"));
            }
        } else if (kind.id.equals("nightmare")) {
            // o fogo do pesadelo: oito quadros, dois ticks cada
            int frame = (int) (state.ageInTicks / 2.0F) % NIGHTMARE_FRAMES.length;
            state.texture = MysticalCreatures.id("textures/entity/" + kind.variants.get(state.variant) + NIGHTMARE_FRAMES[frame] + ".png");
        }
        if (kind.mount != null && kind.mount.bright) state.lightCoords = net.minecraft.util.LightCoordsUtil.FULL_BRIGHT;
    }

    private static final String[] NIGHTMARE_FRAMES = {"", "_frame1b", "_frame2", "_frame2b", "_frame3", "_frame3b", "_frame4", "_frame4b"};

    /**
     * O estandarte nas costas do porta-estandarte, como a camada do LizardWarriorRenderer do tral: preso ao corpo todo, sem
     * seguir os ossos. O original foi feito para o lagarto de 3 blocos; no bruto ele cresce junto.
     */
    static final class BannerLayer extends net.minecraft.client.renderer.entity.layers.RenderLayer<CreatureRenderState, EntityModel<CreatureRenderState>> {
        private final LizardBannerModel model;

        BannerLayer(net.minecraft.client.renderer.entity.RenderLayerParent<CreatureRenderState, EntityModel<CreatureRenderState>> parent, EntityRendererProvider.Context context) {
            super(parent);
            this.model = new LizardBannerModel(context.bakeLayer(LizardBannerModel.BACK));
        }

        @Override
        public void submit(PoseStack poseStack, SubmitNodeCollector collector, int light, CreatureRenderState state, float yRot, float xRot) {
            if (!state.banner) return;
            poseStack.pushPose();
            // o modelo mede a partir dos pés (24 px abaixo da origem do modelo); a escala parte dali
            poseStack.translate(0.0F, 1.5F, 0.0F);
            poseStack.scale(state.bannerScale, state.bannerScale, state.bannerScale);
            poseStack.translate(0.0F, -1.5F, 0.0F);
            collector.submitModel(this.model, net.minecraft.util.Unit.INSTANCE, poseStack, this.model.renderType(LizardBannerModel.TEXTURE), light,
                    net.minecraft.client.renderer.texture.OverlayTexture.NO_OVERLAY, state.outlineColor);
            poseStack.popPose();
        }
    }

    /** As camadas da colelytra e a armadura de cavalo, desenhadas no mesmo modelo por cima do corpo, como no original. */
    static final class MountLayer extends net.minecraft.client.renderer.entity.layers.RenderLayer<CreatureRenderState, EntityModel<CreatureRenderState>> {
        MountLayer(net.minecraft.client.renderer.entity.RenderLayerParent<CreatureRenderState, EntityModel<CreatureRenderState>> parent) {
            super(parent);
        }

        @Override
        public void submit(PoseStack poseStack, SubmitNodeCollector collector, int light, CreatureRenderState state, float yRot, float xRot) {
            if (state.isInvisible) return;
            int order = 1;
            for (Identifier overlay : state.overlays) {
                collector.order(order++).submitModel(this.getParentModel(), state, poseStack, net.minecraft.client.renderer.rendertype.RenderTypes.entityCutout(overlay),
                        light, LivingEntityRenderer.getOverlayCoords(state, 0.0F), -1, null, state.outlineColor);
            }
            if (state.armorTexture != null) {
                collector.order(order).submitModel(this.getParentModel(), state, poseStack, net.minecraft.client.renderer.rendertype.RenderTypes.entityCutout(state.armorTexture),
                        light, LivingEntityRenderer.getOverlayCoords(state, 0.0F), state.armorTint, null, state.outlineColor);
            }
        }
    }

    /** O modelo com que este estado é desenhado. O lobisomem tem dois: o lobo e a gente. */
    public EntityModel<CreatureRenderState> modelOf(CreatureRenderState state) {
        return state.moc.human ? this.models.getLast() : this.ice != Kind.Ice.NONE ? this.modelFor(net.mysticalcreatures.client.ice.IceRenderers.model(state)) : this.modelFor(state.moc.texture.isEmpty() ? state.variant : 0);
    }

    /** Troca o modelo pelo da variante antes de desenhar: o desenho do jogo e as camadas usam o modelo do renderizador. */
    @Override
    public void submit(CreatureRenderState state, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera) {
        if (state.fangs.hidden) return;
        this.model = this.modelOf(state);
        super.submit(state, poseStack, collector, camera);
        if (this.prim == Kind.Prim.VOID_EYE) net.mysticalcreatures.client.prim.PrimRenderers.beam(state, poseStack, collector);
        if (this.ice != Kind.Ice.NONE) net.mysticalcreatures.client.ice.IceRenderers.ray(this.ice, state, poseStack, collector, camera);
        if (state.requestItem.isEmpty()) return;
        // a gema que ele quer flutua sobre a cabeça, virada para quem olha
        poseStack.pushPose();
        poseStack.translate(0.0F, state.boundingBoxHeight + 0.35F + (float) Math.sin(state.ageInTicks * 0.1F) * 0.05F, 0.0F);
        poseStack.rotate(camera.orientation);
        state.requestItem.submit(poseStack, collector, net.minecraft.util.LightCoordsUtil.FULL_BRIGHT, net.minecraft.client.renderer.texture.OverlayTexture.NO_OVERLAY, state.outlineColor);
        poseStack.popPose();
    }

    @Override
    public Identifier getTextureLocation(CreatureRenderState state) {
        return state.texture != null ? state.texture : this.textures[0];
    }
}
