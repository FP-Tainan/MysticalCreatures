package net.mysticalcreatures.client.brood;

import java.util.List;
import java.util.function.Supplier;
import net.fabricmc.fabric.api.client.particle.v1.ParticleProviderRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.BlockColorRegistry;
import net.minecraft.client.color.block.BlockTintSources;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.SingleQuadParticle;
import net.minecraft.client.particle.SpriteSet;
import net.minecraft.client.renderer.BiomeColors;
import net.minecraft.client.renderer.entity.EntityRenderers;
import net.minecraft.client.core.registries.BuiltInClientRegistries;
import net.minecraft.client.renderer.entity.ThrownItemRenderer;
import net.minecraft.resources.Identifier;
import net.minecraft.util.ARGB;
import net.minecraft.util.LightCoordsUtil;
import net.mysticalcreatures.Kind;
import net.mysticalcreatures.MysticalCreatures;
import net.mysticalcreatures.block.BroodBlocks;
import net.mysticalcreatures.client.CreatureRenderState;
import net.mysticalcreatures.client.CreatureRenderer;
import net.mysticalcreatures.entity.brood.BroodEntities;
import net.mysticalcreatures.entity.brood.Phoenix;
import net.mysticalcreatures.entity.brood.Pollen;
import net.mysticalcreatures.entity.small.SmallCreature;

/** O desenho das fênix e das aranhas da fatia 30. */
public final class BroodRenderers {
    private BroodRenderers() {}

    static Identifier texture(String name) {
        return MysticalCreatures.id("textures/entity/" + name + ".png");
    }

    public static void register() {
        for (Phoenix.Plume plume : Phoenix.Plume.values()) kind(plume.id, 0.6F, PhoenixModel::new);
        for (String spider : List.of("cavern_spider", "desert_spider", "ice_spider", "jungle_spider", "mushroom_spider", "spider_crab", "sculk_spider", "taiga_spider", "birch_spider", "savanna_spider", "swamp_spider", "realistic_spider"))
            kind(spider, spider.equals("realistic_spider") ? 1.1F : spider.equals("swamp_spider") ? 0.5F : 0.7F, () -> new BroodModel("web_" + spider, false));
        EntityRenderers.register(BuiltInClientRegistries.ENTITY_RENDERER, BroodEntities.CACTUS_SPINE, CactusSpineRenderer::new);
        EntityRenderers.register(BuiltInClientRegistries.ENTITY_RENDERER, BroodEntities.ICE_SNOWBALL, ThrownItemRenderer::new);
        ParticleProviderRegistry.getInstance().register(Pollen.SPECK, sprites -> (type, level, x, y, z, xd, yd, zd, random) -> new Speck(level, x, y, z, xd, yd, zd, sprites));
        // a mesma cor da vitória-régia do jogo: é essa a graça
        BlockColorRegistry.register(List.of(BlockTintSources.constant(0xFF71C35C, 0xFF208030)), BroodBlocks.SPIDER_LILY_PAD);
        Cocoon.register();
    }

    private static void kind(String id, float shadow, Supplier<EntityModel<CreatureRenderState>> model) {
        Kind kind = Kind.byId(id);
        EntityRenderers.register(BuiltInClientRegistries.ENTITY_RENDERER, kind.type(), context -> new CreatureRenderer(context, kind, List.of(model.get()), shadow));
    }

    public static void extract(SmallCreature creature, CreatureRenderState state) {
        Kind kind = creature.kind();
        state.mowz.texture = kind.variants.get(Math.floorMod(creature.getVariant(), kind.variants.size()));
        // o filhote de fênix encolhe em scale()
        state.ageScale = 1.0F;
        state.ice.alex.gear = creature.isSaddled();
        if (kind.ice == Kind.Ice.SWAMP_SPIDER && creature.level() instanceof ClientLevel level) state.ice.alex.store = ARGB.opaque(BiomeColors.getAverageGrassColor(level, creature.blockPosition()));
        int glow = switch (kind.ice) {
            case FIRE_PHOENIX -> 15;
            case NETHER_PHOENIX, TWILIGHT_PHOENIX -> 10;
            default -> 0;
        };
        if (glow > 0) state.lightCoords = LightCoordsUtil.pack(Math.max(glow, LightCoordsUtil.block(state.lightCoords)), LightCoordsUtil.sky(state.lightCoords));
    }

    public static float scale(Kind.Ice species, CreatureRenderState state) {
        return species.isPhoenix() ? state.ice.baby ? 0.7F : 1.3F : 1.0F;
    }

    /** O pólen paira um pouco e assenta. */
    private static final class Speck extends SingleQuadParticle {
        Speck(ClientLevel level, double x, double y, double z, double xd, double yd, double zd, SpriteSet sprites) {
            super(level, x, y, z, sprites.get(level.getRandom()));
            this.xd = xd;
            this.yd = yd;
            this.zd = zd;
            this.gravity = 0.01F;
            this.friction = 0.9F;
            this.lifetime = 40 + this.random.nextInt(30);
            this.quadSize *= 0.6F;
        }

        @Override
        protected Layer getLayer() {
            return Layer.TRANSLUCENT;
        }

        @Override
        public void tick() {
            super.tick();
            if (this.age > this.lifetime - 10) this.alpha = Math.max(0.0F, (this.lifetime - this.age) / 10.0F);
        }
    }
}
