package net.mysticalcreatures.client.small;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import java.util.ArrayList;
import java.util.List;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.particle.v1.ParticleProviderRegistry;
import net.minecraft.client.core.registries.BuiltInClientRegistries;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.renderer.entity.EntityRenderers;
import net.minecraft.client.renderer.item.ItemModelResolver;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.resources.Identifier;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.mysticalcreatures.Kind;
import net.mysticalcreatures.MysticalCreatures;
import net.mysticalcreatures.client.CreatureRenderState;
import net.mysticalcreatures.client.CreatureRenderer;
import net.mysticalcreatures.client.JsonModels;
import net.mysticalcreatures.client.ModelArmorRenderer;
import net.mysticalcreatures.client.MysticalCreaturesClient;
import net.mysticalcreatures.entity.small.Minipad;
import net.mysticalcreatures.entity.small.Ribbit;
import net.mysticalcreatures.entity.small.SmallCreature;
import net.mysticalcreatures.entity.small.SmallEffects;
import net.mysticalcreatures.entity.small.SmallEntities;
import net.mysticalcreatures.item.SmallItems;

/** O desenho das criaturas da fatia 29, da lança que voa, das partículas e do que se veste delas. */
public final class SmallRenderers {
    static final String HELD = "small_held";
    private static final String[] HAIR = {"default", "sheepdog", "poro", "horseshoe"};

    private SmallRenderers() {}

    static Identifier texture(String name) {
        return MysticalCreatures.id("textures/entity/" + name + ".png");
    }

    public static void register(MysticalCreaturesClient.Registrar r) {
        kind("end_whale", 1.5F, "cnb_end_whale");
        // o segundo modelo é sempre o do filhote; o terceiro, o do ancião e o do que leva um forno
        kind("cactem", 0.4F, "cnb_cactem_warrior", "cnb_cactem_baby", "cnb_cactem_elder");
        kind("cindershell", 0.7F, "cnb_cindershell", "cnb_cindershell_baby", "cnb_cindershell_furnace");
        kind("lilytad", 0.5F, "cnb_lilytad");
        kind("minipad", 0.3F, "cnb_minipad");
        kind("sporeling", 0.3F, "cnb_sporeling_red_overworld", "cnb_sporeling_brown_overworld", "cnb_sporeling_red_nether", "cnb_sporeling_brown_nether", "cnb_sporeling_nether");
        kind("glacier_yeti", 0.9F, "cnb_yeti", "cnb_yeti_baby");
        kind("bee_guard", 0.3F, "bee_guard");
        kind("tamed_bee", 0.3F, "tamed_bee");
        // na ordem de Ribbit.look: os ofícios, os instrumentos e cada ofício debaixo dos três guarda-chuvas
        List<String> ribbits = new ArrayList<>();
        for (Ribbit.Craft craft : Ribbit.Craft.values()) ribbits.add("ribbit_" + low(craft));
        for (Ribbit.Instrument instrument : Ribbit.Instrument.values()) ribbits.add("ribbit_" + low(instrument));
        for (Ribbit.Craft craft : Ribbit.Craft.values()) for (int i = 1; i <= 3; i++) ribbits.add("ribbit_" + low(craft) + "_umbrella_" + i);
        kind("ribbit", 0.3F, ribbits.toArray(String[]::new));
        for (String name : new String[] {"small_snuffle", "small_meadow_pixie"}) r.layer(JsonModels.location(name), () -> JsonModels.layer(name));
        r.kind("snuffle", 0.7F, JsonModels.location("small_snuffle"), SnuffleModel::new);
        r.kind("meadow_pixie", 0.2F, JsonModels.location("small_meadow_pixie"), MeadowPixieModel::new);
        ModelArmorRenderer.registerGeo("armor_flower_crown", "equipment/small/flower_crown", EquipmentSlot.HEAD, root -> {}, SmallItems.FLOWER_CROWN);
        ModelArmorRenderer.registerGeo("armor_flower_crown", "equipment/small/glowing_flower_crown", EquipmentSlot.HEAD, root -> {}, SmallItems.GLOWING_FLOWER_CROWN);
        ModelArmorRenderer.registerGeo("armor_sporeling_backpack", "equipment/small/sporeling_backpack", EquipmentSlot.CHEST, root -> {}, SmallItems.SPORELING_BACKPACK);
        EntityRenderers.register(BuiltInClientRegistries.ENTITY_RENDERER, SmallEntities.CACTEM_SPEAR, SpearRenderer::new);
        particle(SmallEffects.CACTEM_HEAL, SmallParticle.Mode.HEAL);
        SmallEffects.MINIPAD_POLLEN.forEach(type -> particle(type, SmallParticle.Mode.POLLEN));
        SmallEffects.PIXIE_TRAIL.forEach(type -> particle(type, SmallParticle.Mode.TRAIL));
        ClientTickEvents.END_CLIENT_TICK.register(Band::tick);
    }

    private static String low(Enum<?> value) {
        return value.name().toLowerCase(java.util.Locale.ROOT);
    }

    private static void particle(SimpleParticleType type, SmallParticle.Mode mode) {
        ParticleProviderRegistry.getInstance().register(type, sprites -> (kind, level, x, y, z, xd, yd, zd, random) -> new SmallParticle(mode, level, x, y, z, xd, yd, zd, sprites));
    }

    private static void kind(String id, float shadow, String... models) {
        Kind kind = Kind.byId(id);
        EntityRenderers.register(BuiltInClientRegistries.ENTITY_RENDERER, kind.type(), context -> {
            List<EntityModel<CreatureRenderState>> baked = new ArrayList<>();
            for (String model : models) baked.add(new SmallModel(model));
            return new CreatureRenderer(context, kind, baked, shadow);
        });
    }

    public static void extract(SmallCreature creature, CreatureRenderState state, ItemModelResolver items, float partialTick) {
        Kind kind = creature.kind();
        boolean baby = state.ice.baby;
        String skin = kind.variants.get(Math.floorMod(creature.getVariant(), kind.variants.size()));
        switch (kind.ice) {
            case END_WHALE -> skin = creature.isSaddled() ? "small/end_whale_saddle" : skin;
            case CACTEM -> skin = baby ? "small/cactem_baby" : state.ice.form == 2 ? "small/cactem_elder" : skin;
            case CINDERSHELL -> skin = baby ? "small/cindershell_baby" : skin;
            case GLACIER_YETI -> skin = baby ? "small/yeti_baby" : skin;
            case LILYTAD -> skin = creature.isShorn() ? "small/lilytad_sheared" : skin;
            case MINIPAD -> {
                skin = creature.isShorn() ? "small/minipad_sheared" : skin;
                state.ice.alex.gear = creature instanceof Minipad pad && pad.isGlowing() && !creature.isShorn();
            }
            case SNUFFLE -> skin = "small/" + (state.ice.guard ? "frosty_" : "snuffle_") + HAIR[Math.floorMod(state.ice.alex.store, HAIR.length)];
            case MEADOW_PIXIE -> state.lightCoords = LightCoordsUtil.FULL_BRIGHT;
            default -> { }
        }
        state.mowz.texture = skin;
        // quem não tem modelo de filhote encolhe em scale(); os outros já vêm do tamanho certo
        state.ageScale = 1.0F;
        if (state.ice.pitch != 0.0F) state.xRot = 0.0F;
        ItemStack held = switch (kind.ice) {
            // o que o ancião mostra é um totem da imortalidade
            case CACTEM -> state.ice.carrying ? new ItemStack(Items.TOTEM_OF_UNDYING) : ItemStack.EMPTY;
            case CINDERSHELL, SPORELING, GLACIER_YETI, TAMED_BEE -> creature.getMainHandItem();
            default -> ItemStack.EMPTY;
        };
        items.updateForLiving(state.boneItems.computeIfAbsent(HELD, key -> new ItemStackRenderState()), held, kind.ice == Kind.Ice.TAMED_BEE ? ItemDisplayContext.GROUND : ItemDisplayContext.THIRD_PERSON_LEFT_HAND, creature);
        if (creature.getVehicle() instanceof Player carrier) {
            state.ice.alex.other = carrier.isCrouching();
            // o jogo vira quem monta para onde vai a montaria; na mochila ele vai de costas
            state.bodyRot = Mth.rotLerp(partialTick, carrier.yBodyRotO, carrier.yBodyRot) + 180.0F;
            state.yRot = 0.0F;
        }
    }

    /** A textura da felpa, conforme o penteado e o gelo. */
    static String fluff(CreatureRenderState state) {
        int hair = Math.floorMod(state.ice.alex.store, HAIR.length);
        return "small/" + (state.ice.guard ? "frosty" : "snuffle") + "_fluff" + (hair == 1 || hair == 3 ? "_" + HAIR[hair] : "");
    }

    public static void scale(Kind.Ice species, CreatureRenderState state, PoseStack poseStack) {
        // a baleia se inclina e embica em volta dos pés, com quem leva
        if (species == Kind.Ice.END_WHALE) {
            if (state.ice.roll != 0.0F) poseStack.rotateDegrees(Axis.ZP, state.ice.roll);
            if (state.ice.pitch != 0.0F) poseStack.rotateDegrees(Axis.XP, state.ice.pitch);
        }
        // na mochila, de costas para quem o leva, tomba junto quando ele se agacha
        if (species == Kind.Ice.SPORELING && state.ice.alex.other) poseStack.rotateDegrees(Axis.XP, -25.0F);
        if (species == Kind.Ice.SNUFFLE && state.ice.baby) poseStack.scale(0.6F, 0.6F, 0.6F);
    }
}
