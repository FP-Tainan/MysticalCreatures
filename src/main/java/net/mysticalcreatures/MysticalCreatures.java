package net.mysticalcreatures;

import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.biome.v1.BiomeModifications;
import net.fabricmc.fabric.api.biome.v1.BiomeSelectors;
import net.fabricmc.fabric.api.creativetab.v1.FabricCreativeModeTab;
import net.fabricmc.fabric.api.object.builder.v1.entity.FabricDefaultAttributeRegistry;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.SpawnPlacementTypes;
import net.minecraft.world.entity.SpawnPlacements;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.SpawnEggItem;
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

    public static Identifier id(String path) {
        return Identifier.fromNamespaceAndPath(MODID, path);
    }

    @Override
    public void onInitialize() {
        GeneratedKinds.bootstrap();
        for (String event : GeneratedKinds.SOUND_EVENTS) {
            Identifier soundId = id("entity." + event);
            SOUNDS.put(event, Registry.register(BuiltInRegistries.SOUND_EVENT, soundId, SoundEvent.createVariableRangeEvent(soundId)));
        }
        for (Kind kind : Kind.all()) {
            ResourceKey<EntityType<?>> key = ResourceKey.create(Registries.ENTITY_TYPE, id(kind.id));
            EntityType.Builder<Creature> builder = EntityType.Builder.<Creature>of(Creature::new, kind.category())
                    .sized(kind.width, kind.height)
                    .clientTrackingRange(10);
            if (kind.fireImmune) builder = builder.fireImmune();
            EntityType<Creature> type = Registry.register(BuiltInRegistries.ENTITY_TYPE, key, builder.build(key));
            kind.bind(type);
            FabricDefaultAttributeRegistry.register(type, Creature.attributes(kind).build());
            SpawnPlacements.register(type, kind.move == Kind.Move.SWIM ? SpawnPlacementTypes.IN_WATER : SpawnPlacementTypes.ON_GROUND, Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, Creature::checkSpawnRules);
            if (kind.weight > 0 && !kind.biomes.isEmpty()) {
                BiomeModifications.addSpawn(BiomeSelectors.includeByKey(kind.biomes), kind.category(), type, kind.weight, kind.minGroup, kind.maxGroup);
            }

            ResourceKey<Item> eggKey = ResourceKey.create(Registries.ITEM, id(kind.id + "_spawn_egg"));
            SPAWN_EGGS.put(kind, Registry.register(BuiltInRegistries.ITEM, eggKey, new SpawnEggItem(new Item.Properties().setId(eggKey).spawns(type))));
        }

        Registry.register(BuiltInRegistries.CREATIVE_MODE_TAB, ResourceKey.create(Registries.CREATIVE_MODE_TAB, id("main")),
                FabricCreativeModeTab.builder()
                        .title(Component.translatable("itemGroup.mysticalcreatures"))
                        .icon(() -> SPAWN_EGGS.isEmpty() ? new ItemStack(Items.DRAGON_EGG) : new ItemStack(SPAWN_EGGS.values().iterator().next()))
                        .displayItems((params, output) -> SPAWN_EGGS.values().forEach(output::accept))
                        .build());
    }
}
