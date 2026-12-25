package net.mysticalcreatures;

import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.Predicate;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.biome.v1.BiomeModifications;
import net.fabricmc.fabric.api.creativetab.v1.FabricCreativeModeTab;
import net.fabricmc.fabric.api.object.builder.v1.entity.FabricDefaultAttributeRegistry;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.SpawnPlacementTypes;
import net.minecraft.world.entity.SpawnPlacements;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.SpawnEggItem;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.levelgen.Heightmap;
import net.mysticalcreatures.entity.Creature;
import org.jspecify.annotations.Nullable;

public final class MysticalCreatures implements ModInitializer {
    public static final String MODID = "mysticalcreatures";
    /** Ovo de spawn de cada criatura, na ordem de registro. */
    public static final Map<Kind, Item> SPAWN_EGGS = new LinkedHashMap<>();

    private static final Map<String, SoundEvent> SOUNDS = new HashMap<>();

    /** Som da criatura ("ambient", "hurt" ou "death"), ou null se ela não tem um próprio. */
    public static @Nullable SoundEvent sound(Kind kind, String type) {
        return SOUNDS.get(kind.id + "." + type);
    }

    /** Um som do mod pelo nome do evento, como "goblins.warrior_attack". */
    public static @Nullable SoundEvent sound(String event) {
        return SOUNDS.get(event);
    }

    public static Identifier id(String path) {
        return Identifier.fromNamespaceAndPath(MODID, path);
    }

    /** O bioma está na lista ou numa das etiquetas, não está numa etiqueta excluída e é quente o bastante. */
    public static boolean spawnsIn(Kind kind, ResourceKey<Biome> biome, Predicate<TagKey<Biome>> hasTag, float temperature) {
        boolean listed = kind.biomes.contains(biome) || kind.biomeTags.stream().anyMatch(hasTag);
        if (!listed || kind.excludedTags.stream().anyMatch(hasTag)) return false;
        return Float.isNaN(kind.minTemperature) || temperature > kind.minTemperature;
    }

    @Override
    public void onInitialize() {
        Kinds.bootstrap();
        Legendary.register();
        Luminous.register();
        net.mysticalcreatures.entity.Pets.register();
        net.mysticalcreatures.entity.Goblins.register();
        net.mysticalcreatures.entity.Lizards.register();
        net.mysticalcreatures.world.CampStructure.register();
        net.mysticalcreatures.world.MowzLair.register();
        net.mysticalcreatures.world.UmvuthanaGrove.register();
        net.mysticalcreatures.world.Monastery.register();
        net.mysticalcreatures.world.DwarfVillageStructure.register();
        net.mysticalcreatures.world.NestFeature.register();
        net.mysticalcreatures.world.DragonLair.register();
        net.mysticalcreatures.world.BeastLair.register();
        net.mysticalcreatures.world.WildBeasts.register();
        net.mysticalcreatures.world.BroodNests.register();
        net.mysticalcreatures.world.DragonBones.register();
        net.mysticalcreatures.world.GnomeFarmProcessor.register();
        net.mysticalcreatures.world.ContainerLootProcessor.register();
        net.mysticalcreatures.entity.MountMenu.register();
        net.mysticalcreatures.item.ModItems.register();
        net.mysticalcreatures.block.ModBlocks.register();
        net.mysticalcreatures.block.GoblinCampBlocks.register();
        net.mysticalcreatures.entity.Dwarfs.register();
        net.mysticalcreatures.block.WyvernLairBlocks.register();
        net.mysticalcreatures.block.IceBlocks.register();
        net.mysticalcreatures.block.PixieBlocks.register();
        net.mysticalcreatures.block.AlexBlocks.register();
        net.mysticalcreatures.block.SmallBlocks.register();
        net.mysticalcreatures.block.BroodBlocks.register();
        net.mysticalcreatures.block.RiftBlocks.register();
        net.mysticalcreatures.block.GraveyardBlocks.register();
        net.mysticalcreatures.block.MyrmexBlocks.register();
        net.mysticalcreatures.block.SaintEggs.register();
        net.mysticalcreatures.entity.moc.MocEntities.register();
        net.mysticalcreatures.entity.fangs.FangEntities.register();
        net.mysticalcreatures.entity.prim.PrimEntities.register();
        net.mysticalcreatures.entity.mowz.MowzEntities.register();
        net.mysticalcreatures.entity.ice.IceEntities.register();
        net.mysticalcreatures.entity.saint.SaintEntities.register();
        net.mysticalcreatures.entity.sea.SeaEntities.register();
        net.mysticalcreatures.entity.alex.AlexEntities.register();
        net.mysticalcreatures.entity.small.SmallEntities.register();
        net.mysticalcreatures.entity.brood.BroodEntities.register();
        net.mysticalcreatures.entity.rift.RiftEntities.register();
        net.minecraft.core.Registry.register(BuiltInRegistries.FEATURE_TYPE, id("wyvern_tree"), net.mysticalcreatures.world.WyvernTreeFeature.CODEC);
        // o totem na mão de um fantasma salva o dono da morte, antes do totem do próprio jogador
        net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents.ALLOW_DEATH.register((entity, source, amount) ->
                !(entity instanceof net.minecraft.server.level.ServerPlayer player) || !net.mysticalcreatures.entity.Pets.saveWithGhostTotem(player));
        for (String event : Kinds.SOUND_EVENTS) {
            Identifier soundId = id("entity." + event);
            SOUNDS.put(event, Registry.register(BuiltInRegistries.SOUND_EVENT, soundId, SoundEvent.createVariableRangeEvent(soundId)));
        }
        for (Kind kind : Kind.all()) {
            ResourceKey<EntityType<?>> key = ResourceKey.create(Registries.ENTITY_TYPE, id(kind.id));
            // as montarias do Mythic Mounts são uma classe própria (sela, baú, pulo carregado e o menu do cavalo); o elfo também (as trocas)
            EntityType.EntityFactory<Creature> factory = kind.mount != null ? net.mysticalcreatures.entity.MountCreature::new
                    : kind.brain == Kind.Brain.ELF ? net.mysticalcreatures.entity.WoodElf::new
                    // o zumbi e o esqueleto do Luminous Overworld refazem os do jogo
                    : kind.brain == Kind.Brain.UNDEAD ? net.mysticalcreatures.entity.Undead::new
                    // os anões do Dwarfs Tyranny, os vivos, os esqueletos e o golem deles
                    : kind.brain == Kind.Brain.DWARF ? net.mysticalcreatures.entity.Dwarf::new
                    : kind.brain == Kind.Brain.SKELETON_DWARF ? net.mysticalcreatures.entity.SkeletonDwarf::new
                    : kind.brain == Kind.Brain.GOLEM_MOLE ? net.mysticalcreatures.entity.GolemMole::new
                    // as do Mo'Creatures, uma classe por espécie
                    : kind.brain == Kind.Brain.MOC ? net.mysticalcreatures.entity.moc.MocCreature.factory(kind.moc)
                    : kind.brain == Kind.Brain.FANGS ? net.mysticalcreatures.entity.fangs.FangCreature.factory(kind.fang)
                    : kind.brain == Kind.Brain.PRIMITIVE ? net.mysticalcreatures.entity.prim.PrimCreature.factory(kind.prim)
                    : kind.ice != Kind.Ice.NONE ? net.mysticalcreatures.entity.ice.IceCreature.factory(kind.ice)
                    : kind.brain == Kind.Brain.MOWZIE ? net.mysticalcreatures.entity.mowz.MowzieCreature.factory(kind.mowz)
                    // o taverneiro e o mercador goblins vendem pela tela de troca do jogo
                    : kind.goblin == Kind.Goblin.BARTENDER || kind.goblin == Kind.Goblin.MERCHANT ? net.mysticalcreatures.entity.GoblinTrader::new : Creature::new;
            EntityType.Builder<Creature> builder = EntityType.Builder.<Creature>of(factory, kind.category())
                    .sized(kind.width, kind.height)
                    .clientTrackingRange(10);
            if (kind.fireImmune) builder = builder.fireImmune();
            // no 26.4 quem tira o monstro do pacífico é o tipo, não a classe
            // os goblins, como no original, ficam (o combate é que para)
            if (kind.temper == Kind.Temper.HOSTILE && kind.brain != Kind.Brain.GOBLIN) builder = builder.notInPeaceful();
            EntityType<Creature> type = Registry.register(BuiltInRegistries.ENTITY_TYPE, key, builder.build(key));
            kind.bind(type);
            FabricDefaultAttributeRegistry.register(type, Creature.attributes(kind).build());
            // também as que andam no fundo: quem nasce na água nasce dentro dela
            if (kind.move == Kind.Move.SWIM || kind.spawnRule == Kind.SpawnRule.WATER) SpawnPlacements.register(type, SpawnPlacementTypes.IN_WATER, Heightmap.Types.OCEAN_FLOOR, Creature::checkSpawnRules);
            else if (kind.spawnRule == Kind.SpawnRule.LAVA) SpawnPlacements.register(type, SpawnPlacementTypes.IN_LAVA, Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, Creature::checkSpawnRules);
            else if (kind.spawnRule == Kind.SpawnRule.TREETOP) SpawnPlacements.register(type, SpawnPlacementTypes.NO_RESTRICTIONS, Heightmap.Types.MOTION_BLOCKING, Creature::checkSpawnRules);
            else SpawnPlacements.register(type, SpawnPlacementTypes.ON_GROUND, Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, Creature::checkSpawnRules);
            if (kind.spawnsNaturally()) {
                BiomeModifications.addSpawn(context -> spawnsIn(kind, context.getBiomeKey(), context::hasTag, context.getBiome().getBaseTemperature()), kind.category(), type, kind.weight, kind.minGroup, kind.maxGroup);
            }

            ResourceKey<Item> eggKey = ResourceKey.create(Registries.ITEM, id(kind.id + "_spawn_egg"));
            SPAWN_EGGS.put(kind, Registry.register(BuiltInRegistries.ITEM, eggKey, new SpawnEggItem(new Item.Properties().setId(eggKey).spawns(type))));
        }

        net.mysticalcreatures.item.SaintItems.registerBucket();
        net.mysticalcreatures.item.SeaItems.registerBuckets();
        net.mysticalcreatures.item.AlexItems.registerBucket();
        net.mysticalcreatures.item.SmallItems.registerBuckets();
        net.mysticalcreatures.entity.SkeletonDwarf.registerPatrols();

        Registry.register(BuiltInRegistries.CREATIVE_MODE_TAB, ResourceKey.create(Registries.CREATIVE_MODE_TAB, id("main")),
                FabricCreativeModeTab.builder()
                        .title(Component.translatable("itemGroup.mysticalcreatures"))
                        .icon(() -> SPAWN_EGGS.isEmpty() ? new ItemStack(Items.DRAGON_EGG) : new ItemStack(SPAWN_EGGS.values().iterator().next()))
                        .displayItems((params, output) -> {
                            SPAWN_EGGS.values().forEach(output::accept);
                            net.mysticalcreatures.item.ModItems.ALL.forEach(output::accept);
                        })
                        .build());
    }
}
