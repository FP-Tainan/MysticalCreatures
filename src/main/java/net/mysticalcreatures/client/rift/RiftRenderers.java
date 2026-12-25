package net.mysticalcreatures.client.rift;

import com.mojang.blaze3d.vertex.PoseStack;
import java.util.List;
import java.util.Random;
import net.fabricmc.fabric.api.client.particle.v1.ParticleProviderRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.RenderStateDataKey;
import net.minecraft.client.core.registries.BuiltInClientRegistries;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.EntityRenderers;
import net.minecraft.client.renderer.entity.ThrownItemRenderer;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.resources.Identifier;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.level.block.state.BlockState;
import net.mysticalcreatures.Kind;
import net.mysticalcreatures.MysticalCreatures;
import net.mysticalcreatures.client.CreatureRenderState;
import net.mysticalcreatures.client.CreatureRenderer;
import net.mysticalcreatures.client.ModelArmorRenderer;
import net.mysticalcreatures.entity.rift.RiftEffects;
import net.mysticalcreatures.entity.rift.RiftEnderman;
import net.mysticalcreatures.entity.rift.RiftEntities;
import net.mysticalcreatures.entity.small.SmallCreature;
import net.mysticalcreatures.item.RiftItems;

/** O desenho dos endermen das fatias 31 e 32, do que sai deles e do que eles largam. */
public final class RiftRenderers {
    static final RenderStateDataKey<BlockState> CARRIED = RenderStateDataKey.create(() -> "mysticalcreatures:rift_carried");
    /** As peles que se mexem: quantos quadros, e quantos ticks cada um fica. */
    private static final int SOUL_FRAMES = 16, SOUL_PACE = 3, SPIRIT_FRAMES = 4, SPIRIT_PACE = 2;
    private static final Random JITTER = new Random();

    private RiftRenderers() {}

    static Identifier texture(String name) {
        return MysticalCreatures.id("textures/entity/" + name + ".png");
    }

    public static void register() {
        for (Kind.Ice species : Kind.Ice.values()) if (species.isRift()) kind(species);
        EntityRenderers.register(BuiltInClientRegistries.ENTITY_RENDERER, RiftEntities.RIFT_PEARL, ThrownItemRenderer::new);
        EntityRenderers.register(BuiltInClientRegistries.ENTITY_RENDERER, RiftEntities.ENDER_BULLET, EnderBulletRenderer::new);
        speck(RiftEffects.SAND, 0.86F, 0.83F, 0.63F, false);
        speck(RiftEffects.DUST, 0.7F, 0.7F, 0.7F, false);
        speck(RiftEffects.SNOW, 1.0F, 1.0F, 1.0F, true);
        speck(RiftEffects.BUBBLE, 1.0F, 1.0F, 1.0F, false);
        speck(RiftEffects.SOUL, 1.0F, 1.0F, 1.0F, false);
        speck(RiftEffects.FRIEND, 0.07F, 0.93F, 0.84F, false);
        ModelArmorRenderer.registerGeo("armor_badlands_hood", "equipment/rift/badlands_hood", EquipmentSlot.CHEST, root -> {}, RiftItems.BADLANDS_HOOD);
        ModelArmorRenderer.registerGeo("armor_savanna_hood", "equipment/rift/savanna_hood", EquipmentSlot.CHEST, root -> {}, RiftItems.SAVANNA_HOOD);
        ModelArmorRenderer.registerGeo("armor_snowy_hood", "equipment/rift/snowy_hood", EquipmentSlot.CHEST, root -> {}, RiftItems.SNOWY_HOOD);
        RiftScreen.register();
    }

    private static void kind(Kind.Ice species) {
        String id = species.name().toLowerCase(java.util.Locale.ROOT);
        Kind kind = Kind.byId(id);
        EntityRenderers.register(BuiltInClientRegistries.ENTITY_RENDERER, kind.type(), context -> new CreatureRenderer(context, kind, List.of(new RiftModel("rift_" + id.replace("_enderman", "").replace("pet_enderman", "pet"))), Math.min(0.5F, kind.width)));
    }

    private static void speck(SimpleParticleType type, float red, float green, float blue, boolean melts) {
        ParticleProviderRegistry.getInstance().register(type, sprites -> (options, level, x, y, z, xd, yd, zd, random) -> {
            RiftSpeck speck = new RiftSpeck(level, x, y, z, xd, yd, zd, sprites, melts);
            speck.setColor(red, green, blue);
            return speck;
        });
    }

    public static void layers(CreatureRenderer renderer, EntityRendererProvider.Context context, Kind.Ice species) {
        if (species != Kind.Ice.SCARAB && species != Kind.Ice.SPIRIT) renderer.addMowzLayer(new RiftLayer(renderer, context, species));
    }

    public static void extract(SmallCreature creature, CreatureRenderState state) {
        String skin = creature.kind().variants.getFirst();
        int frame = switch (creature.kind().ice) {
            case SOULSAND_VALLEY_ENDERMAN -> creature.tickCount / SOUL_PACE % SOUL_FRAMES;
            case SPIRIT -> creature.tickCount / SPIRIT_PACE % SPIRIT_FRAMES;
            default -> 0;
        };
        if (frame > 0) {
            skin += "_" + frame;
            state.glow = texture(skin + "_glow");
        }
        state.mowz.texture = skin;
        state.setData(CARRIED, creature instanceof RiftEnderman enderman ? enderman.carried() : null);
        if (creature.kind().ice == Kind.Ice.SPIRIT) state.lightCoords = LightCoordsUtil.FULL_BRIGHT;
    }

    /** De raiva, treme no lugar. */
    public static void scale(CreatureRenderState state, PoseStack poseStack) {
        if (state.ice.guard) poseStack.translate(JITTER.nextGaussian() * 0.02, 0.0, JITTER.nextGaussian() * 0.02);
    }
}
