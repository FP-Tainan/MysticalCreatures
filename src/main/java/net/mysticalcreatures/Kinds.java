package net.mysticalcreatures;

import static net.minecraft.world.level.biome.Biomes.*;
import static net.mysticalcreatures.Kind.SpawnRule.*;
import static net.mysticalcreatures.Kind.Temper.*;

import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Predicate;
import net.fabricmc.fabric.api.tag.convention.v2.ConventionalBiomeTags;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.ResourceKey;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.tags.BiomeTags;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.Blocks;
import net.mysticalcreatures.entity.BeastBall;

/**
 * As 89 criaturas. Saiu do tools/port.js, mas desde a fatia 1 do porte é mantida à mão: vida, dano, velocidade, caixa,
 * armadura, XP e spawn vêm dos mods originais, criatura por criatura (ver docs/PORTE.md). Não rodar o port.js de novo:
 * ele gravaria por cima um GeneratedKinds.java com os números estimados pelo tamanho do modelo.
 */
final class Kinds {
    static final List<String> SOUND_EVENTS = List.of("goblin.ambient", "goblin.sleep", "goblin.hurt", "goblin.death", "goblin_raider.ambient", "goblin_raider.sleep", "goblin_raider.hurt", "goblin_raider.death", "goblin_engineer.ambient", "goblin_engineer.sleep", "goblin_engineer.hurt", "goblin_engineer.death", "goblin_runt.ambient", "goblin_runt.sleep", "goblin_runt.hurt", "goblin_runt.death", "cave_goblin.hurt", "cave_goblin.death", "cave_goblin.step", "goblin_knight.ambient", "goblin_knight.sleep", "goblin_knight.hurt", "goblin_knight.death", "goblin_champion.ambient", "goblin_champion.sleep", "goblin_champion.hurt", "goblin_champion.death", "goblin_leader.ambient", "goblin_leader.sleep", "goblin_leader.hurt", "goblin_leader.death", "goblin_shaman.ambient", "goblin_shaman.hurt", "goblin_shaman.death", "goblin_blacksmith.hurt", "goblin_blacksmith.death", "goblin_engineeress.ambient", "goblin_engineeress.hurt", "goblin_engineeress.death", "glitteron.ambient", "glitteron.death", "chubby_glitteron.ambient", "goblins.crafting", "goblins.warrior_attack", "goblins.shaman_heal", "goblins.shaman_fire_charge", "goblins.shaman_fire_spell", "goblins.shaman_poison", "goblins.blacksmith_no", "corpse_eater.ambient", "corpse_eater.hurt", "corpse_eater.death", "forest_mojo.ambient", "forest_mojo.hurt", "forest_mojo.death", "desert_mojo.ambient", "desert_mojo.hurt", "desert_mojo.death", "hound.ambient", "hound.hurt", "hound.death", "corpse_eater.spawn", "corpse_eater.attack", "corpse_eater.attack_hit", "corpse_eater.step", "forest_mojo.spawn", "forest_mojo.attack_hit", "forest_mojo.step", "desert_mojo.spawn", "desert_mojo.attack_hit", "desert_mojo.step", "hound.attack_hit", "hound.root", "hound.step", "wisp.ambient", "wisp.death", "nether_wisp.ambient", "nether_wisp.death", "ender_wisp.ambient", "ender_wisp.death", "ghost.ambient", "ghost.hurt", "ghost.death", "small_ghost.ambient", "small_ghost.hurt", "small_ghost.death", "kodama.ambient", "kodama.rattle", "griffon.ambient", "griffon.hurt", "griffon.death", "dragon.ambient", "dragon.hurt", "dragon.death", "firebird.ambient", "firebird.hurt", "firebird.death", "courier_bird.ambient", "courier_bird.hurt", "courier_bird.death", "nether_bat.ambient", "nether_bat.hurt", "nether_bat.death", "giant_moth.ambient", "giant_moth.hurt", "giant_moth.death", "colelytra.ambient", "colelytra.hurt", "colelytra.death", "nightmare.ambient", "nightmare.hurt", "nightmare.death", "dire_wolf.ambient", "dire_wolf.hurt", "dire_wolf.death", "acencia.ambient", "acencia.hurt", "acencia.death", "riding_lizard.ambient", "riding_lizard.hurt", "riding_lizard.death", "ground_lizard.ambient", "ground_lizard.hurt", "ground_lizard.death", "nudibranch.ambient", "nudibranch.hurt", "nudibranch.death", "archelon.ambient", "archelon.hurt", "archelon.death", "griffon.angry", "dragon.angry", "firebird.angry", "courier_bird.angry", "nether_bat.angry", "giant_moth.angry", "colelytra.angry", "nightmare.angry", "dire_wolf.angry", "acencia.angry", "riding_lizard.angry", "ground_lizard.angry", "nudibranch.angry", "archelon.angry", "mounts.wing_whir", "mounts.fire", "mounts.staff_links", "mounts.staff_teleports", "mounts.staff_fails", "mounts.feather_drops", "the_furnace.hurt", "the_furnace.step", "the_furnace.slam", "soul_furnace.hurt", "soul_furnace.step", "soul_furnace.slam", "lizard.ambient", "lizard.hurt", "lizard.death", "lizard_warrior.ambient", "lizard_warrior.hurt", "lizard_warrior.death", "lizard_engineer.ambient", "lizard_engineer.hurt", "lizard_engineer.death", "lizard_engineer.step", "lizard_brute.ambient", "lizard_brute.hurt", "lizard_brute.death", "lizard_brute.step", "lizard_woman.ambient", "lizard_woman.hurt", "lizard_woman.death", "lizards.shot", "lizards.dig", "lizards.rumble", "field_scarecrow.spawn", "field_scarecrow.death", "field_scarecrow.step", "field_scarecrow.attack_hit", "phoenix.scream", "goblin_bard.hurt", "goblin_bartender.ambient", "goblin_merchant.ambient", "goblin_merchant.hurt", "goblin_merchant.death", "goblin_merchant.vanish", "drunk_goblin_runt.ambient", "drunk_goblin_runt.hurt", "goblins.buy_liquor", "goblins.mushroom_landing", "dwarfs.ambient", "dwarfs.hurt", "dwarfs.death", "dwarfs.no", "dwarfs.aggressive", "dwarfs.drum",
            // Mo'Creatures (fatia 15)
            "green_ogre.ambient", "green_ogre.hurt", "green_ogre.death", "cave_ogre.ambient", "cave_ogre.hurt", "cave_ogre.death", "fire_ogre.ambient", "fire_ogre.hurt", "fire_ogre.death", "wraith.ambient", "wraith.hurt", "wraith.death", "flame_wraith.ambient", "flame_wraith.hurt", "flame_wraith.death", "hell_rat.ambient", "hell_rat.hurt", "hell_rat.death", "mini_golem.ambient", "mini_golem.hurt", "mini_golem.death", "werewolf.ambient", "werewolf.hurt", "werewolf.death", "scorpion.ambient", "scorpion.hurt", "scorpion.death", "wyvern.ambient", "wyvern.hurt", "wyvern.death", "big_golem.ambient", "big_golem.death", "moc.destroy", "moc.golem_attach", "moc.golem_ting", "moc.golem_dying", "moc.golem_explode", "moc.golem_shoot", "moc.golem_hurt", "moc.golem_walk", "moc.golem_grunt", "moc.goat_smack", "moc.were_transform", "moc.were_human_hurt", "moc.were_human_dying", "moc.magic_appear", "moc.wyvern_wing_flap", "moc.transform", "moc.wyvern_poisoning", "moc.armor_on", "moc.armor_off", "moc.wing_flap", "moc.scorpion_sting", "moc.scorpion_claw", "moc.lion_grunt", "moc.lion_hurt", "moc.lion_death", "moc.cub_grunt", "moc.cub_hurt", "moc.cub_dying", "moc.whip",
            // Fangs n' Claws (fatia 16)
            "hobgoblin.ambient", "hobgoblin.hurt", "hobgoblin.death", "hobgoblin.roar", "cave_cyclops.ambient", "cave_cyclops.hurt", "cave_cyclops.death", "cave_cyclops.roar", "hell_hobgoblin.ambient", "hell_hobgoblin.hurt", "hell_hobgoblin.death", "hell_hobgoblin.roar", "dirt_golem.ambient", "dirt_golem.hurt", "dirt_golem.death", "ice_golem.ambient", "ice_golem.hurt", "ice_golem.death", "purple_worm.ambient", "purple_worm.hurt", "purple_worm.death", "fang_goblin.ambient", "fang_goblin.hurt", "fang_goblin.death", "dart_goblin.ambient", "dart_goblin.hurt", "dart_goblin.death", "fang_imp.ambient", "fang_imp.hurt", "fang_imp.death", "fang_goblin.celebrate", "fangs.dart_hit", "fangs.blowgun_shoot", "fangs.fire_breath", "fangs.rock_impact", "fangs.howl", "fangs.slash", "fangs.flap", "fangs.owlbear_hurt", "fangs.owlbear_death", "fangs.cub_hurt", "fangs.cub_death", "fangs.mimic_open", "fangs.mimic_death", "fangs.plant_open", "fangs.plant_close", "fangs.plant_bite", "fangs.worm_claw", "fangs.worm_bite", "fangs.worm_split", "fangs.worm_volley", "fangs.worm_breath", "fangs.worm_emerge", "fangs.worm_hide", "fangs.acid_splash", "fangs.acid_puddle", "fangs.arm_emerge", "fangs.arm_dig",
            // Primitive Mobs (fatias 17 e 18)
            "prim.troll_idle", "prim.troll_hit", "prim.troll_death", "prim.troll_attack", "prim.harpy_idle", "prim.harpy_hurt", "prim.brain_slime_charge", "prim.flame_spewer_idle", "prim.void_eye_idle", "prim.mother_spider_screech", "prim.grove_sprite_idle", "prim.grove_sprite_thanks",
            // Mowzie's Mobs (fatias 19 e 20)
            "mowz.wroughtnaut.whoosh", "mowz.wroughtnaut.creak", "mowz.wroughtnaut.grunt1", "mowz.wroughtnaut.grunt2", "mowz.wroughtnaut.grunt3", "mowz.wroughtnaut.hurt1", "mowz.wroughtnaut.pre_swing1", "mowz.wroughtnaut.pre_swing2", "mowz.wroughtnaut.pre_swing3", "mowz.wroughtnaut.pull1", "mowz.wroughtnaut.pull2", "mowz.wroughtnaut.pull3", "mowz.wroughtnaut.pull4", "mowz.wroughtnaut.pull5", "mowz.wroughtnaut.pull6", "mowz.wroughtnaut.release1", "mowz.wroughtnaut.release2", "mowz.wroughtnaut.scream", "mowz.wroughtnaut.shout1", "mowz.wroughtnaut.shout2", "mowz.wroughtnaut.shout3", "mowz.wroughtnaut.ambient", "mowz.wroughtnaut.swing1", "mowz.wroughtnaut.swing2", "mowz.wroughtnaut.swing3", "mowz.wroughtnaut.step", "mowz.wroughtnaut.undamaged", "mowz.wroughtnaut.axe_land", "mowz.wroughtnaut.axe_hit", "mowz.frostmaw.roar", "mowz.frostmaw.whoosh", "mowz.frostmaw.icebreath", "mowz.frostmaw.icebreathstart", "mowz.frostmaw.iceballcharge", "mowz.frostmaw.iceballshoot", "mowz.frostmaw.step", "mowz.frostmaw.land", "mowz.frostmaw.attack1", "mowz.frostmaw.attack2", "mowz.frostmaw.attack3", "mowz.frostmaw.attack4", "mowz.frostmaw.die", "mowz.frostmaw.breath1", "mowz.frostmaw.breath2", "mowz.frostmaw.living1", "mowz.frostmaw.living2", "mowz.frostmaw.wakeup", "mowz.frostmaw.frozencrash", "mowz.music.petiole", "mowz.music.ferrous_wroughtnaut_theme", "mowz.music.frostmaw_theme", "mowz.umvuthana.die", "mowz.umvuthana.hurt", "mowz.umvuthana.rattle", "mowz.umvuthana.idle1", "mowz.umvuthana.idle2", "mowz.umvuthana.idle3", "mowz.umvuthana.idle4", "mowz.umvuthana.idle5", "mowz.umvuthana.idle6", "mowz.umvuthana.idle7", "mowz.umvuthana.idle8", "mowz.umvuthana.attack1", "mowz.umvuthana.attack2", "mowz.umvuthana.attack3", "mowz.umvuthana.attack_big", "mowz.umvuthana.blowdart", "mowz.umvuthana.inhale", "mowz.umvuthana.roar", "mowz.umvuthana.alert", "mowz.umvuthana.emerge", "mowz.umvuthana.retract", "mowz.umvuthana.healstart1", "mowz.umvuthana.healstart2", "mowz.umvuthana.healstart3", "mowz.umvuthana.healloop", "mowz.umvuthana.teleport1", "mowz.umvuthana.teleport2", "mowz.umvuthana.teleport3", "mowz.umvuthi.belly", "mowz.umvuthi.idle", "mowz.umvuthi.die", "mowz.umvuthi.hurt", "mowz.umvuthi.attack", "mowz.umvuthi.burst", "mowz.umvuthi.bless", "mowz.sunstrike", "mowz.laser", "mowz.umvuthi.roar", "mowz.supernova.start", "mowz.supernova.blackhole", "mowz.supernova.end", "mowz.misc.metal_impact", "mowz.music.umvuthi_theme", "mowz.foliaath.bite1", "mowz.foliaath.bite2", "mowz.foliaath.emerge", "mowz.foliaath.grunt", "mowz.foliaath.pant1", "mowz.foliaath.pant2", "mowz.foliaath.retreat", "mowz.foliaath.die", "mowz.foliaath.hurt", "mowz.foliaath.rustle", "mowz.foliaath.baby.eat", "mowz.grottol.step", "mowz.grottol.undamaged", "mowz.grottol.burrow", "mowz.grottol.die", "mowz.lantern.pop", "mowz.lantern.puff", "mowz.naga.acidcharge", "mowz.naga.acidhit", "mowz.naga.acidspit", "mowz.naga.acidspithiss", "mowz.naga.flap1", "mowz.naga.growl1", "mowz.naga.growl2", "mowz.naga.growl3", "mowz.naga.grunt1", "mowz.naga.grunt2", "mowz.naga.grunt3", "mowz.naga.roar1", "mowz.naga.roar2", "mowz.naga.roar3", "mowz.naga.roar4", "mowz.naga.swoop", "mowz.misc.groundhit2", "mowz.geomancy.smallcrash", "mowz.geomancy.hitsmall", "mowz.geomancy.hitbig", "mowz.geomancy.breaklarge", "mowz.geomancy.breaklarge2", "mowz.geomancy.breakmedium", "mowz.geomancy.breakmedium2", "mowz.geomancy.breakmedium3", "mowz.geomancy.hit", "mowz.geomancy.hitmedium", "mowz.geomancy.hitmedium2", "mowz.geomancy.rockbreak", "mowz.geomancy.rockcrash1", "mowz.geomancy.rockcrumble", "mowz.geomancy.rumble_loop", "mowz.geomancy.rumble1", "mowz.geomancy.rumble2", "mowz.geomancy.rumble3", "mowz.geomancy.smallrockhit", "mowz.geomancy.bouldercharge", "mowz.geomancy.magicchargesmall", "mowz.bluff.attack", "mowz.bluff.death", "mowz.bluff.hurt", "mowz.bluff.idle", "mowz.bluff.spike_emerge", "mowz.bluff.spike_explode", "mowz.elokosa.day.death", "mowz.elokosa.day.hurt1", "mowz.elokosa.day.hurt2", "mowz.elokosa.day.idle1", "mowz.elokosa.day.idle2", "mowz.elokosa.day.idle3", "mowz.elokosa.day.idle4", "mowz.elokosa.day.idle5", "mowz.elokosa.day.transform", "mowz.elokosa.night.attack1", "mowz.elokosa.night.attack2", "mowz.elokosa.night.attack_big", "mowz.elokosa.night.death", "mowz.elokosa.night.hurt2", "mowz.elokosa.night.hurt3", "mowz.elokosa.night.idle1", "mowz.elokosa.night.idle2", "mowz.elokosa.night.idle3", "mowz.elokosa.night.idle4", "mowz.elokosa.night.idle5", "mowz.elokosa.night.scream.long", "mowz.elokosa.night.scream.short1", "mowz.elokosa.night.scream.short2", "mowz.elokosa.night.transform", "mowz.elokosa.paw", "mowz.misc.groundhit1", "mowz.block.gong", "mowz.block.rakesand", "mowz.sculptor.ah", "mowz.sculptor.greeting", "mowz.sculptor.hm", "mowz.sculptor.laugh", "mowz.sculptor.test_start", "mowz.sculptor.disappoint", "mowz.sculptor.congrats", "mowz.sculptor.death", "mowz.sculptor.hurt", "mowz.sculptor.attack", "mowz.sculptor.make_gauntlet", "mowz.sculptor.make_gauntlet_effects", "mowz.sculptor.make_gauntlet_piece", "mowz.sculptor.disappear", "mowz.sculptor.disappear_effects", "mowz.sculptor.clap", "mowz.sculptor.platform_crumble", "mowz.music.sculptor_theme_intro", "mowz.music.sculptor_theme_level1_1", "mowz.music.sculptor_theme_level1_2", "mowz.music.sculptor_theme_level2_1", "mowz.music.sculptor_theme_level2_2", "mowz.music.sculptor_theme_transition", "mowz.music.sculptor_theme_level3_1", "mowz.music.sculptor_theme_level3_2", "mowz.music.sculptor_theme_ending", "mowz.music.sculptor_theme_outro", "mowz.music.sculptor_theme_combat",
            // Ice and Fire (fatias 21 a 23)
            "ice.amphithere_idle", "ice.amphithere_hurt", "ice.amphithere_die", "ice.amphithere_gust", "ice.amphithere_bite", "ice.hippocampus_idle", "ice.hippocampus_hurt", "ice.hippocampus_die", "ice.hippogryph_idle", "ice.hippogryph_hurt", "ice.hippogryph_die", "ice.lightningdragon_breath_crackle", "ice.lightningdragon_breath", "ice.lightningdragon_adult_roar", "ice.lightningdragon_teen_roar", "ice.lightningdragon_child_roar", "ice.lightningdragon_child_idle", "ice.lightningdragon_child_hurt", "ice.lightningdragon_child_death", "ice.lightningdragon_teen_idle", "ice.lightningdragon_teen_hurt", "ice.lightningdragon_teen_death", "ice.lightningdragon_adult_idle", "ice.lightningdragon_adult_hurt", "ice.lightningdragon_adult_death", "ice.dragon_flight", "ice.gold_pile_step", "ice.gold_pile_break", "ice.egg_hatch", "ice.firedragon_breath", "ice.firedragon_child_idle", "ice.firedragon_child_hurt", "ice.firedragon_child_death", "ice.firedragon_child_roar", "ice.firedragon_teen_idle", "ice.firedragon_teen_hurt", "ice.firedragon_teen_death", "ice.firedragon_teen_roar", "ice.firedragon_adult_idle", "ice.firedragon_adult_hurt", "ice.firedragon_adult_death", "ice.firedragon_adult_roar", "ice.icedragon_adult_roar", "ice.icedragon_breath", "ice.icedragon_teen_roar", "ice.icedragon_child_roar", "ice.icedragon_child_idle", "ice.icedragon_child_hurt", "ice.icedragon_child_death", "ice.icedragon_teen_idle", "ice.icedragon_teen_hurt", "ice.icedragon_teen_death", "ice.icedragon_adult_idle", "ice.icedragon_adult_hurt", "ice.icedragon_adult_death", "ice.dragonflute", "ice.ghost_jumpscare", "ice.ghost_attack", "ice.ghost_idle", "ice.ghost_hurt", "ice.ghost_die", "ice.bestiary_page", "ice.cockatrice_cry", "ice.cockatrice_hurt", "ice.cockatrice_idle", "ice.cockatrice_die", "ice.troll_idle", "ice.troll_roar", "ice.troll_hurt", "ice.troll_die", "ice.pixie_idle", "ice.pixie_hurt", "ice.pixie_die", "ice.pixie_taunt", "ice.turn_stone", "ice.stymphalian_bird_idle", "ice.stymphalian_bird_attack", "ice.stymphalian_bird_hurt", "ice.stymphalian_bird_die", "ice.naga_attack", "ice.naga_idle", "ice.naga_hurt", "ice.naga_die", "ice.mermaid_idle", "ice.mermaid_hurt", "ice.mermaid_die", "ice.siren_song", "ice.gorgon_idle", "ice.gorgon_hurt", "ice.gorgon_die", "ice.gorgon_attack", "ice.hydra_regen_head", "ice.hydra_spit", "ice.hydra_idle", "ice.hydra_hurt", "ice.hydra_die", "ice.sea_serpent_breath", "ice.sea_serpent_bite", "ice.sea_serpent_splash", "ice.sea_serpent_roar", "ice.sea_serpent_idle", "ice.sea_serpent_hurt", "ice.sea_serpent_die", "ice.deathworm_giant_idle", "ice.deathworm_giant_attack", "ice.deathworm_giant_hurt", "ice.deathworm_giant_die", "ice.deathworm_idle", "ice.deathworm_attack", "ice.deathworm_hurt", "ice.deathworm_die", "ice.cyclops_idle", "ice.cyclops_hurt", "ice.cyclops_die", "ice.cyclops_bite", "ice.cyclops_blinded", "ice.dread_ghoul_idle", "ice.dread_lich_summon", "ice.myrmex_bite", "ice.myrmex_sting", "ice.myrmex_idle", "ice.myrmex_walk", "ice.myrmex_hurt", "ice.myrmex_die",
            // Saint's Dragons (fatia 24)
            "saint.atroxiia_step", "saint.atroxiia_hurt", "saint.atroxiia_die", "saint.atroxiia_eat", "saint.atroxiia_slam", "saint.atroxiia_swipe", "saint.atroxiia_helheim_quake1", "saint.atroxiia_helheim_quake2", "saint.atroxiia_devastating_sweep", "saint.atroxiia_precise_strike", "saint.atroxiia_gungnir_stab", "saint.atroxiia_slither", "saint.atroxiia_underwater_bite", "saint.atroxiia_grumble1", "saint.atroxiia_grumble2", "saint.atroxiia_grumble3", "saint.atroxiia_flex", "saint.cindervane_fire_body_start", "saint.cindervane_fire_body_explosion", "saint.cindervane_step", "saint.cindervane_hurt", "saint.cindervane_die", "saint.cindervane_flap", "saint.cindervane_eat", "saint.cindervane_takeoff", "saint.cindervane_landed", "saint.cindervane_bite", "saint.cindervane_double_bite", "saint.cindervane_magma_volley", "saint.cindervane_slash", "saint.cindervane_grumble1", "saint.cindervane_grumble2", "saint.cindervane_grumble3", "saint.cindervane_flex", "saint.ignivorus_step", "saint.ignivorus_hurt", "saint.ignivorus_die", "saint.ignivorus_flap", "saint.ignivorus_eat", "saint.ignivorus_takeoff", "saint.ignivorus_landed", "saint.ignivorus_bite", "saint.ignivorus_body_slam", "saint.ignivorus_roar", "saint.ignivorus_stomp", "saint.ignivorus_wing_swipe", "saint.ignivorus_breath_start", "saint.ignivorus_breathing", "saint.ignivorus_breath_end", "saint.ignivorus_charge", "saint.ignivorus_shoot", "saint.ignivorus_phase2_enter", "saint.ignivorus_phase2_exit", "saint.ignivorus_skyfall", "saint.ignivorus_grumble1", "saint.ignivorus_grumble2", "saint.ignivorus_grumble3", "saint.ignivorus_flex", "saint.nulljaw_hurt", "saint.nulljaw_die", "saint.nulljaw_eat", "saint.nulljaw_bite", "saint.nulljaw_grumble1", "saint.nulljaw_grumble2", "saint.nulljaw_grumble3", "saint.raevyx_lightning_beaming", "saint.raevyx_step", "saint.raevyx_hurt", "saint.raevyx_die", "saint.raevyx_flap", "saint.raevyx_eat", "saint.raevyx_takeoff", "saint.raevyx_landed", "saint.raevyx_lightning_bite", "saint.raevyx_horn_gore", "saint.raevyx_roar", "saint.raevyx_ground_rend", "saint.raevyx_lightning_beam_start", "saint.raevyx_lightning_beam_stop", "saint.raevyx_summon_storm", "saint.raevyx_summon_storm_air", "saint.raevyx_grumble1", "saint.raevyx_grumble2", "saint.raevyx_grumble3", "saint.raevyx_flex", "saint.stegonaut_step", "saint.stegonaut_hurt", "saint.stegonaut_die", "saint.stegonaut_eat", "saint.stegonaut_bite", "saint.stegonaut_chin_slam", "saint.stegonaut_ground_eating", "saint.stegonaut_ground_eating_shoot", "saint.stegonaut_ground_slam", "saint.stegonaut_ground_slam2", "saint.stegonaut_grumble1", "saint.stegonaut_grumble2", "saint.stegonaut_grumble3", "saint.stegonaut_flex", "saint.varasuchus_step", "saint.varasuchus_hurt", "saint.varasuchus_die", "saint.varasuchus_eat", "saint.varasuchus_bite", "saint.varasuchus_bite2", "saint.varasuchus_horn_gore", "saint.varasuchus_claw", "saint.varasuchus_slash_barrage", "saint.varasuchus_tail_attack", "saint.varasuchus_phase1", "saint.varasuchus_phase2", "saint.varasuchus_tailguard", "saint.varasuchus_tailguard_parry", "saint.varasuchus_grumble1", "saint.varasuchus_grumble2", "saint.varasuchus_grumble3", "saint.varasuchus_flex", "saint.varasuchus_flex2", "saint.volitans_burrow_move", "saint.volitans_step", "saint.volitans_hurt", "saint.volitans_die", "saint.volitans_flap", "saint.volitans_eat", "saint.volitans_takeoff", "saint.volitans_landed", "saint.volitans_bite", "saint.volitans_horn_gore", "saint.volitans_swipe", "saint.volitans_roar", "saint.volitans_roar_air_water", "saint.volitans_breath_start", "saint.volitans_breathing", "saint.volitans_breath_end", "saint.volitans_poison_ball_ready", "saint.volitans_poison_ball_shoot", "saint.volitans_enter_burrow", "saint.volitans_burrow_exit", "saint.volitans_slammed", "saint.volitans_grumble1", "saint.volitans_grumble2", "saint.volitans_grumble3", "saint.ivy_voice_blip", "saint.ivy_hmm", "saint.ivy_die", "saint.ivy_trade_start", "saint.ivy_trade_stop", "saint.ivy_egg", "saint.ivy_jab", "saint.ivy_hook", "saint.ivy_combo", "saint.ivy_uppercut", "saint.ivy_dash", "saint.ivy_dodge", "saint.ivy_drink", "saint.ivy_eat", "saint.ivy_unsheathe", "saint.ivy_slash", "saint.ivy_stab", "saint.ivy_swing", "saint.ivy_spin", "saint.ivy_parry", "saint.ivy_embarrassed", "saint.ivy_down", "saint.ivy_expire", "saint.mossback_die", "saint.mossback_hurt", "saint.mossback_landed", "saint.mossback_toxin",
            // o mar (fatia 25)
            "sea.colossoteus_idle", "sea.colossoteus_hurt", "sea.colossoteus_die", "sea.colossoteus_roar", "sea.colossoteus_roar_far", "sea.colossoteus_sonar", "sea.alpha_reaverfish_roar", "sea.sea_phantom_idle", "sea.sea_phantom_hurt", "sea.sea_phantom_die", "sea.cnidaria_hurt", "sea.cnidaria_die", "sea.vertebrat_idle", "sea.vertebrat_hurt", "sea.vertebrat_die", "sea.riffhead_idle", "sea.riffhead_hurt", "sea.riffhead_die", "sea.sea_sludge_idle", "sea.sea_sludge_hurt", "sea.sea_sludge_die", "sea.shock", "sea.echo_shell", "sea.gran_maja_roar",
            // Alex's Mobs (fatias 26 a 28)
            "alex.bone_serpent_idle", "alex.bone_serpent_hurt", "alex.bone_serpent_die", "alex.soul_vulture_idle", "alex.soul_vulture_hurt", "alex.soul_vulture_die", "alex.warped_mosco_idle", "alex.warped_mosco_hurt", "alex.warped_mosco_die", "alex.straddler_idle", "alex.straddler_hurt", "alex.straddler_die", "alex.farseer_idle", "alex.farseer_hurt", "alex.farseer_die", "alex.farseer_emerge", "alex.farseer_beam", "alex.laviathan_idle", "alex.laviathan_hurt", "alex.void_worm_idle", "alex.void_worm_hurt", "alex.mosquito_loop", "alex.mosquito_hurt", "alex.mosquito_die", "alex.mosquito_capsid_convert", "alex.void_portal_open", "alex.void_portal_close",
            "alex.cosmaw_idle", "alex.cosmaw_hurt", "alex.cosmic_cod_hurt", "alex.endergrade_idle", "alex.endergrade_hurt", "alex.enderiophage_hurt", "alex.enderiophage_squish", "alex.enderiophage_walk", "alex.mimicube_hurt", "alex.mimicube_jump", "alex.mungus_idle", "alex.mungus_hurt", "alex.mungus_laser_loop", "alex.mungus_laser_end", "alex.mungus_laser_grow", "alex.murmur_idle", "alex.murmur_hurt", "alex.murmur_anger", "alex.murmur_attack", "alex.murmur_neck", "alex.skreecher_hurt", "alex.skreecher_call", "alex.skreecher_clap", "alex.skreecher_detect", "alex.spectre_idle", "alex.spectre_hurt", "alex.underminer_idle", "alex.underminer_hurt", "alex.underminer_step", "alex.warped_toad_idle", "alex.warped_toad_hurt",
            "alex.bunfungus_attack", "alex.bunfungus_hurt", "alex.bunfungus_idle", "alex.bunfungus_jump", "alex.centipede_attack", "alex.centipede_hurt", "alex.centipede_walk", "alex.dropbear_hurt", "alex.dropbear_idle", "alex.flutter_flap", "alex.flutter_hurt", "alex.flutter_idle", "alex.flutter_no", "alex.flutter_yes",
            "alex.froststalker_hurt", "alex.froststalker_idle", "alex.guster_hurt", "alex.guster_idle", "alex.rocky_roller_earthquake", "alex.rocky_roller_hurt", "alex.rocky_roller_idle", "alex.skelewag_hurt", "alex.skelewag_idle", "alex.sunbird_hurt", "alex.sunbird_idle", "alex.tusklin_hurt", "alex.tusklin_idle"/*fim*/,
            // Creatures and Beasts e os pequenos (fatia 29)
            "small.phoenix_call", "small.phoenix_flame", "small.phoenix_flap", "small.cactem_idle", "small.cactem_hurt", "small.cactem_heal", "small.cactem_spear_throw", "small.cindershell_idle", "small.cindershell_hurt", "small.cindershell_eat", "small.cindershell_baby_eat", "small.lilytad_idle", "small.lilytad_hurt", "small.lilytad_die", "small.minipad_hurt", "small.minipad_step", "small.minipad_swim", "small.sporeling_idle", "small.sporeling_hurt", "small.sporeling_bite", "small.nether_sporeling_idle", "small.nether_sporeling_hurt", "small.fungus_sporeling_idle", "small.fungus_sporeling_hurt", "small.glacier_yeti_idle", "small.glacier_yeti_hurt", "small.glacier_yeti_step", "small.glacier_yeti_hit", "small.glacier_yeti_eat", "small.glacier_yeti_baby_eat", "small.end_whale_idle", "small.ribbit_idle", "small.ribbit_hurt", "small.ribbit_die", "small.ribbit_step", "small.ribbit_magic", "small.snuffle_idle", "small.snuffle_hurt", "small.snuffle_die", "small.snuffle_slurp", "small.snuffle_shake", "small.snuffle_style", "small.meadow_pixie_idle", "small.meadow_pixie_hurt", "small.heal_spell_book", "small.music_bass", "small.music_bongo", "small.music_flute", "small.music_guitar", "small.music_maraca",
            // Enderman Overhaul (fatias 31 e 32)
            "rift.cave_idle", "rift.cave_hurt", "rift.plant_idle", "rift.plant_hurt", "rift.tall_idle", "rift.tall_die", "rift.tall_stare", "rift.dark_oak_idle", "rift.dark_oak_darkness", "rift.dark_oak_stare", "rift.flower_idle", "rift.flower_hurt", "rift.flower_die", "rift.ancient_pearl_hit", "rift.bubble_pearl_hit", "rift.bubble_pearl_throw", "rift.corrupted_pearl_hit", "rift.soul_pearl_hit", "rift.summoner_pearl_hit", "rift.icy_pearl_hit");

    private Kinds() {}

    /** O som de passo de um conjunto de sons de bloco (no 26.4 eles vêm juntos). */
    private static net.minecraft.sounds.SoundEvent stepOf(net.minecraft.world.level.block.sounds.BlockSoundCollection<java.util.Optional<net.minecraft.core.Holder<net.minecraft.sounds.SoundEvent>>> set) {
        return set.stepSound().orElseThrow().value();
    }

    /** O som de golpe de um conjunto de sons de bloco. */
    private static net.minecraft.sounds.SoundEvent hitOf(net.minecraft.world.level.block.sounds.BlockSoundCollection<java.util.Optional<net.minecraft.core.Holder<net.minecraft.sounds.SoundEvent>>> set) {
        return set.hitSound().orElseThrow().value();
    }

    /** Os 7 tipos de dano que o Legendary Creatures ignora (nomes decifrados pela ordem do molde do MCreator e do Ice and Fire). */
    @SuppressWarnings("unchecked")
    private static final ResourceKey<DamageType>[] LEGENDARY_IMMUNE = new ResourceKey[] {DamageTypes.FALL, DamageTypes.DROWN, DamageTypes.CACTUS,
            DamageTypes.IN_WALL, DamageTypes.FALLING_STALACTITE, DamageTypes.FALLING_ANVIL, DamageTypes.DRAGON_BREATH};

    static void bootstrap() {
        // ---- Luminous Beasts: todas Monster no original, nascem de noite (ou no Nether), peso 1 a 3, grupo 1
        new Kind("yeti", 1.2, 2.5, 190, 12, 0.22, HOSTILE, List.of(SNOWY_SLOPES, SNOWY_PLAINS, SNOWY_TAIGA, FROZEN_PEAKS, ICE_SPIKES), 3, 1, 1, "yeti", "yeti_breath")
                .glows("yeti", "yeti_breath").armor(5).knockback(1).follow(32).xp(0).rule(NIGHT)
                .beast(Kind.Beast.YETI, 1.3, 2.5).area(17, 4.0, 100, "yeti_damage", "attack2", "attack3").death(40).phases(95).ball(BeastBall.Type.SNOW).weights(1, 0)
                .sounds(SoundEvents.RAVAGER_AMBIENT, SoundEvents.RAVAGER_HURT, SoundEvents.RAVAGER_DEATH).step(SoundEvents.RAVAGER_STEP);
        new Kind("arid_yeti", 1.2, 2.7, 240, 15, 0.22, HOSTILE, List.of(SAVANNA, SAVANNA_PLATEAU, WINDSWEPT_SAVANNA), 1, 1, 1, "arid_yeti", "arid_yeti_breath")
                .glows("arid_yeti", "arid_yeti_breath").armor(5).knockback(1).follow(32).xp(0).rule(NIGHT)
                .beast(Kind.Beast.YETI, 1.3, 2.5).area(17, 4.0, 100, "yeti_damage", "attack2", "attack3").death(40).phases(120).ball(BeastBall.Type.DIRT).weights(1, 0)
                .sounds(SoundEvents.RAVAGER_AMBIENT, SoundEvents.RAVAGER_HURT, SoundEvents.RAVAGER_DEATH).step(SoundEvents.RAVAGER_STEP);
        new Kind("tree_ent", 1.2, 3.5, 180, 12, 0.22, HOSTILE, List.of(FOREST), 2, 1, 1, "tree_ent")
                .glows("tree_ent").armor(4).knockback(1).follow(32).xp(0).rule(NIGHT)
                .beast(Kind.Beast.PLAIN, 1.3, 2.5).area(17, 4.0, 100, "tree_ent_damage", "attack2", "attack3").death(35)
                .sounds(SoundEvents.RAVAGER_AMBIENT, SoundEvents.RAVAGER_HURT, SoundEvents.RAVAGER_DEATH).step(SoundEvents.RAVAGER_STEP);
        // a variante rara do ent, no bosque de cerejeiras, a qualquer hora, desde que na sombra
        new Kind("cherry_tree_ent", 1.2, 3.5, 240, 15, 0.22, HOSTILE, List.of(CHERRY_GROVE), 1, 1, 1, "cherry_tree_ent")
                .glows("cherry_tree_ent").armor(4).knockback(1).follow(32).xp(0).rule(SHADE)
                .beast(Kind.Beast.PLAIN, 1.3, 2.0).area(17, 4.0, 100, "tree_ent_damage", "attack2", "attack3").death(35)
                .sounds(SoundEvents.RAVAGER_AMBIENT, SoundEvents.RAVAGER_HURT, SoundEvents.RAVAGER_DEATH).step(SoundEvents.RAVAGER_STEP);
        new Kind("gilded_ent", 1.2, 3.5, 150, 9, 0.24, HOSTILE, Kind.NONE, 0, 1, 1, "gilded_ent")
                .glows("gilded_ent").armor(5).knockback(1).xp(0)
                .beast(Kind.Beast.GILDED, 1.2, 2.0).forgetful().area(13, 2.0, 0, "tree_ent_damage", "attack2", "attack3").death(35)
                .sounds(SoundEvents.RAVAGER_AMBIENT, SoundEvents.RAVAGER_HURT, SoundEvents.RAVAGER_DEATH).step(SoundEvents.RAVAGER_STEP);
        new Kind("mummy", 0.6, 2.2, 170, 12, 0.25, HOSTILE, List.of(DESERT), 3, 1, 1, "mummy_1", "mummy_2", "mummy_3", "mummy_4")
                .glows("mummy_1", "mummy_2", "mummy_3", "mummy_4").armor(5).knockback(1).xp(0).rule(NIGHT)
                .beast(Kind.Beast.MUMMY, 1.1, 1.5).death(70).phases(75, 45).curse(140, 6, 10).weights(0, 1, 0, 0)
                .sounds(SoundEvents.HUSK_AMBIENT, SoundEvents.HUSK_HURT, SoundEvents.HUSK_DEATH).step(SoundEvents.HUSK_STEP);
        new Kind("red_mummy", 0.6, 2.2, 225, 14, 0.25, HOSTILE, List.of(BADLANDS, ERODED_BADLANDS), 1, 1, 1, "red_mummy_1", "red_mummy_2", "red_mummy_3", "red_mummy_4")
                .glows("red_mummy_1", "red_mummy_2", "red_mummy_3", "red_mummy_4").armor(5).knockback(1).xp(0).rule(NIGHT)
                .beast(Kind.Beast.MUMMY, 1.1, 1.5).death(70).phases(150, 75).curse(180, 7, 15).weights(0, 1, 0, 0)
                .sounds(SoundEvents.HUSK_AMBIENT, SoundEvents.HUSK_HURT, SoundEvents.HUSK_DEATH).step(SoundEvents.HUSK_STEP);
        new Kind("bone_stalker", 1.8, 2.0, 190, 9, 0.24, HOSTILE, List.of(DARK_FOREST), 3, 1, 1, "bone_stalker")
                .glows("bone_stalker").armor(5).knockback(1).xp(0).rule(NIGHT)
                .beast(Kind.Beast.STALKER, 1.3, 2.5).area(4, 4.0, 50, "stalker_damage", "attack").death(40).hitEffect(MobEffects.DARKNESS, 100, 1.0F)
                .phase(128, "shadow", 2).phase(64, "shadow", 2).sounds(SoundEvents.WITHER_SKELETON_AMBIENT, SoundEvents.WITHER_SKELETON_HURT, SoundEvents.WITHER_SKELETON_DEATH).step(SoundEvents.WITHER_SKELETON_STEP);
        new Kind("bogged_bone_stalker", 1.6, 2.0, 225, 11, 0.24, HOSTILE, List.of(SWAMP), 1, 1, 1, "bogged_bone_stalker")
                .glows("bogged_bone_stalker").armor(5).knockback(1).xp(0).rule(NIGHT)
                .beast(Kind.Beast.STALKER, 1.3, 2.5).area(4, 4.0, 50, "stalker_damage", "attack").death(40).hitEffect(MobEffects.DARKNESS, 120, 1.0F)
                .phase(150, "bogged_shadow", 2).phase(75, "bogged_shadow", 2).sounds(SoundEvents.WITHER_SKELETON_AMBIENT, SoundEvents.WITHER_SKELETON_HURT, SoundEvents.WITHER_SKELETON_DEATH).step(SoundEvents.WITHER_SKELETON_STEP);
        // as Sombras só nascem invocadas pelos bone stalkers (ou pelo ovo)
        new Kind("shadow", 1.4, 1.4, 20, 9, 0.32, HOSTILE, Kind.NONE, 0, 1, 1, "shadow")
                .armor(5).knockback(1).follow(32).xp(0).flies()
                .beast(Kind.Beast.SHADOW, 1.25, 0).death(10).ball(BeastBall.Type.HAUNT).persistent()
                .sounds(SoundEvents.WITHER_SKELETON_AMBIENT, SoundEvents.WITHER_SKELETON_HURT, SoundEvents.WITHER_SKELETON_DEATH);
        new Kind("bogged_shadow", 1.4, 1.4, 35, 9, 0.32, HOSTILE, Kind.NONE, 0, 1, 1, "bogged_shadow")
                .glows("bogged_shadow").armor(5).knockback(1).follow(32).xp(0).flies()
                .beast(Kind.Beast.SHADOW, 1.25, 0).death(10).ball(BeastBall.Type.BOGGED_HAUNT).persistent()
                .sounds(SoundEvents.WITHER_SKELETON_AMBIENT, SoundEvents.WITHER_SKELETON_HURT, SoundEvents.WITHER_SKELETON_DEATH);
        // a Sombra domada (fatia 12): a que o chocalho de osso chama; a do ovo não tem dono e só revida
        new Kind("tamed_shadow", 1.4, 1.4, 30, 9, 0.32, NEUTRAL, Kind.NONE, 0, 1, 1, "shadow")
                .armor(5).knockback(1).punch(1).follow(32).xp(0).flies()
                .beast(Kind.Beast.SHADOW, 1.25, 0).death(10).ball(BeastBall.Type.TAMED_HAUNT).persistent()
                .sounds(SoundEvents.WITHER_SKELETON_AMBIENT, SoundEvents.WITHER_SKELETON_HURT, SoundEvents.WITHER_SKELETON_DEATH);
        new Kind("ember", 0.7, 0.7, 13, 3, 0.28, HOSTILE, Kind.NONE, 0, 1, 1, "ember").xp(5).fireImmune()
                .beast(Kind.Beast.PLAIN, 1.2, 0).forgetful().hitFire(0.4F, 4).persistent().glows("ember")
                .immune(DamageTypes.IN_FIRE, DamageTypes.EXPLOSION, DamageTypes.PLAYER_EXPLOSION)
                .sounds(SoundEvents.FIRE_AMBIENT, SoundEvents.PLAYER_HURT_ON_FIRE, SoundEvents.GENERIC_DEATH).step(stepOf(SoundEvents.NETHERRACK));
        new Kind("soul_ember", 0.7, 0.7, 20, 3, 0.28, HOSTILE, Kind.NONE, 0, 1, 1, "soul_ember").xp(5).fireImmune()
                .beast(Kind.Beast.PLAIN, 1.2, 0).forgetful().hitFire(0.4F, 4).persistent().glows("soul_ember")
                .immune(DamageTypes.IN_FIRE, DamageTypes.EXPLOSION, DamageTypes.PLAYER_EXPLOSION)
                .sounds(SoundEvents.FIRE_AMBIENT, SoundEvents.PLAYER_HURT_ON_FIRE, SoundEvents.GENERIC_DEATH).step(stepOf(SoundEvents.NETHERRACK));
        new Kind("the_furnace", 2.7, 5.0, 300, 16, 0.24, HOSTILE, List.of(NETHER_WASTES), 1, 1, 1, "the_furnace", "the_furnace_out")
                .armor(4).knockback(1).xp(10).rule(GROUND).chance(0.75F).fireImmune().weights(1, 0).glows("the_furnace", "the_furnace_out")
                .beast(Kind.Beast.FURNACE, 1.1, 3.0).area(35, 5.5, 100, "furnace_damage", "attack").lock(80, "spared_by_furnace_slam").death(50).deathSkin(1)
                .phase(150, "ember", 3).phase(100, "ember", 4).phase(50, "ember", 5)
                .immune(DamageTypes.IN_FIRE, DamageTypes.ARROW, DamageTypes.TRIDENT, DamageTypes.EXPLOSION, DamageTypes.PLAYER_EXPLOSION)
                .sounds(SoundEvents.BLASTFURNACE_FIRE_CRACKLE, SoundEvents.IRON_GOLEM_HURT, SoundEvents.IRON_GOLEM_DEATH);
        new Kind("soul_furnace", 2.7, 5.0, 360, 18, 0.24, HOSTILE, List.of(SOUL_SAND_VALLEY), 1, 1, 1, "soul_furnace", "soul_furnace_out")
                .armor(4).knockback(1).xp(10).rule(GROUND).chance(0.4F).fireImmune().weights(1, 0).glows("soul_furnace", "soul_furnace_out")
                .beast(Kind.Beast.FURNACE, 1.1, 3.0).area(35, 5.5, 100, "furnace_damage", "attack").lock(80, "spared_by_furnace_slam").death(50).deathSkin(1)
                .phase(180, "soul_ember", 4).phase(120, "soul_ember", 6).phase(60, "soul_ember", 7)
                .immune(DamageTypes.IN_FIRE, DamageTypes.ARROW, DamageTypes.TRIDENT, DamageTypes.EXPLOSION, DamageTypes.PLAYER_EXPLOSION)
                .sounds(SoundEvents.BLASTFURNACE_FIRE_CRACKLE, SoundEvents.IRON_GOLEM_HURT, SoundEvents.IRON_GOLEM_DEATH);
        new Kind("horseless_headsman", 1.3, 2.8, 300, 16, 0.24, HOSTILE, List.of(TAIGA, OLD_GROWTH_SPRUCE_TAIGA), 3, 1, 1, "horseless_headsman")
                .knockback(0.7).xp(25).rule(NIGHT).moon(1).fireImmune().glows("horseless_headsman")
                .beast(Kind.Beast.HEADSMAN, 1.5, 3.0).area(25, 4.5, 100, "executioner_damage", "attack").lock(65, "spared_by_headsman_axe").death(40)
                .slam(16, 40, "pumpkin_minion", 4).minion("pumpkin_minion")
                .immune(DamageTypes.IN_FIRE, DamageTypes.FALL, DamageTypes.EXPLOSION, DamageTypes.PLAYER_EXPLOSION)
                .sounds(null, SoundEvents.SKELETON_HURT, SoundEvents.SKELETON_DEATH);
        new Kind("hermit_king", 1.3, 1.5, 170, 10, 0.27, HOSTILE, List.of(BEACH), 3, 1, 1, "hermit_king")
                .armor(15).knockback(1).xp(40).rule(NIGHT)
                .beast(Kind.Beast.HERMIT, 1.2, 2.0).area(10, 4.0, 100, "hermit_king_damage", "attack").lock(45, null).death(35)
                .phase(85, "sand_crab", 2).hide(310)
                .sounds(null, SoundEvents.GENERIC_HURT, SoundEvents.GENERIC_DEATH).step(stepOf(SoundEvents.SAND));
        new Kind("golden_hermit_king", 1.3, 1.5, 210, 12, 0.27, HOSTILE, List.of(DESERT), 1, 1, 1, "golden_hermit_king")
                .armor(15).knockback(1).xp(40).rule(NIGHT)
                .beast(Kind.Beast.HERMIT, 1.2, 2.0).area(10, 4.0, 100, "hermit_king_damage", "attack").lock(45, null).death(35)
                .phase(105, "sand_crab", 4).hide(340)
                .sounds(null, SoundEvents.GENERIC_HURT, SoundEvents.GENERIC_DEATH).step(stepOf(SoundEvents.SAND));
        new Kind("sand_crab", 1.2, 0.9, 28, 4, 0.27, HOSTILE, Kind.NONE, 0, 1, 1, "sand_crab").armor(15).knockback(0.5).xp(10)
                .beast(Kind.Beast.PLAIN, 1.2, 1.5).forgetful().death(35)
                .sounds(null, SoundEvents.GENERIC_HURT, SoundEvents.GENERIC_DEATH).step(stepOf(SoundEvents.SAND));
        new Kind("piglin_executioner", 1.0, 2.8, 225, 14, 0.22, HOSTILE, List.of(NETHER_WASTES), 1, 1, 1, "piglin_executioner")
                .armor(6).knockback(1).xp(100).rule(GROUND).fireImmune()
                .beast(Kind.Beast.EXECUTIONER, 1.5, 3.0).area(25, 4.5, 150, "executioner_damage", "attack").lock(65, "spared_by_executioner_axe").death(30)
                .slam(12, 30, "minecraft:piglin", 4).immune(DamageTypes.IN_FIRE)
                .sounds(SoundEvents.PIGLIN_BRUTE_AMBIENT, SoundEvents.PIGLIN_BRUTE_HURT, SoundEvents.PIGLIN_BRUTE_DEATH).step(SoundEvents.PIGLIN_BRUTE_STEP);
        new Kind("basalt_executioner", 1.0, 2.8, 270, 16, 0.22, HOSTILE, List.of(BASALT_DELTAS), 1, 1, 1, "basalt_executioner")
                .armor(6).knockback(1).xp(100).rule(GROUND).chance(0.4F).fireImmune().glows("basalt_executioner")
                .beast(Kind.Beast.EXECUTIONER, 1.5, 3.0).area(25, 4.5, 150, "executioner_damage", "attack").lock(65, "spared_by_executioner_axe").death(30)
                .slam(14, 42, "minecraft:piglin", 5).immune(DamageTypes.IN_FIRE)
                .sounds(SoundEvents.PIGLIN_BRUTE_AMBIENT, SoundEvents.PIGLIN_BRUTE_HURT, SoundEvents.PIGLIN_BRUTE_DEATH).step(SoundEvents.PIGLIN_BRUTE_STEP);
        new Kind("pumpkin_minion", 0.6, 2.2, 20, 7, 0.27, HOSTILE, Kind.NONE, 0, 1, 1, "pumpkin_minion").follow(32).xp(5).glows("pumpkin_minion")
                .beast(Kind.Beast.PLAIN, 1.2, 0)
                .sounds(SoundEvents.SKELETON_AMBIENT, SoundEvents.SKELETON_HURT, SoundEvents.SKELETON_DEATH).step(SoundEvents.SKELETON_STEP);
        new Kind("scarecrow", 1.3, 2.8, 340, 18, 0.24, HOSTILE, List.of(PLAINS, SUNFLOWER_PLAINS), 1, 1, 1, "scarecrow")
                .knockback(0.7).xp(25).rule(NIGHT).moon(1).fireImmune().glows("scarecrow")
                .beast(Kind.Beast.HEADSMAN, 1.5, 3.0).area(25, 4.5, 100, "executioner_damage", "attack").lock(65, "spared_by_headsman_axe").death(40)
                .slam(18, 45, "scarecrow_minion", 5).minion("scarecrow_minion")
                .immune(DamageTypes.IN_FIRE, DamageTypes.FALL, DamageTypes.EXPLOSION, DamageTypes.PLAYER_EXPLOSION)
                .sounds(null, SoundEvents.SKELETON_HURT, SoundEvents.SKELETON_DEATH);
        new Kind("scarecrow_minion", 0.6, 2.2, 20, 7, 0.27, HOSTILE, Kind.NONE, 0, 1, 1, "scarecrow_minion").follow(32).xp(5).glows("scarecrow_minion")
                .beast(Kind.Beast.PLAIN, 1.2, 0).persistent()
                .sounds(SoundEvents.SKELETON_AMBIENT, SoundEvents.SKELETON_HURT, SoundEvents.SKELETON_DEATH).step(SoundEvents.SKELETON_STEP);
        new Kind("vile_gator", 1.5, 1.2, 190, 10, 0.22, HOSTILE, List.of(SWAMP, MANGROVE_SWAMP), 3, 1, 1, "vile_gator")
                .glows("vile_gator").armor(7).knockback(1).follow(32).xp(0).rule(NIGHT)
                .beast(Kind.Beast.GATOR, 1.2, 3.0).area(3, 2.0, 100, "vile_gator_damage", "attack").death(30).hitEffect(MobEffects.POISON, 80, 0.7F)
                .immune(DamageTypes.DROWN).sounds(null, SoundEvents.GENERIC_HURT, SoundEvents.GENERIC_DEATH);
        new Kind("frigid_gator", 1.5, 1.2, 225, 12, 0.2, HOSTILE, List.of(ICE_SPIKES, FROZEN_OCEAN, DEEP_FROZEN_OCEAN), 1, 1, 1, "frigid_gator")
                .glows("frigid_gator").armor(7).knockback(1).follow(32).xp(0).rule(NIGHT)
                .beast(Kind.Beast.GATOR, 1.2, 3.0).area(3, 2.0, 100, "vile_gator_damage", "attack").death(30).hitEffect(MobEffects.SLOWNESS, 100, 0.7F)
                .immune(DamageTypes.DROWN).sounds(null, SoundEvents.GENERIC_HURT, SoundEvents.GENERIC_DEATH);
        // os feiticeiros não golpeiam: atiram o feitiço a cada 3 segundos
        new Kind("witch_doctor", 0.9, 2.0, 190, 3, 0.23, HOSTILE, List.of(SPARSE_JUNGLE), 3, 1, 1, "witch_doctor")
                .knockback(0.5).follow(64).xp(0).rule(NIGHT).glows("witch_doctor")
                .beast(Kind.Beast.WITCH, 1.25, 0).death(40).ball(BeastBall.Type.SPELL)
                .phase(130, "minecraft:zombie", 3, "minecraft:cave_spider", 2).phase(70, "minecraft:zombie", 5, "minecraft:cave_spider", 3)
                .immune(DamageTypes.ARROW, DamageTypes.TRIDENT, DamageTypes.MAGIC, DamageTypes.INDIRECT_MAGIC, DamageTypes.WITHER, DamageTypes.WITHER_SKULL)
                .sounds(SoundEvents.WITHER_SKELETON_AMBIENT, SoundEvents.WITHER_SKELETON_HURT, SoundEvents.WITHER_SKELETON_DEATH).step(SoundEvents.WITHER_SKELETON_STEP);
        new Kind("woodland_witch_doctor", 0.9, 2.0, 250, 3, 0.23, HOSTILE, List.of(OLD_GROWTH_PINE_TAIGA, OLD_GROWTH_SPRUCE_TAIGA), 1, 1, 1, "woodland_witch_doctor")
                .knockback(0.5).follow(64).xp(0).rule(NIGHT).glows("woodland_witch_doctor")
                .beast(Kind.Beast.WITCH, 1.25, 0).death(40).ball(BeastBall.Type.GREEN_SPELL)
                .phase(167, "minecraft:zombie", 4, "minecraft:cave_spider", 3).phase(84, "minecraft:zombie", 6, "minecraft:cave_spider", 4)
                .immune(DamageTypes.ARROW, DamageTypes.TRIDENT, DamageTypes.MAGIC, DamageTypes.INDIRECT_MAGIC, DamageTypes.WITHER, DamageTypes.WITHER_SKULL)
                .sounds(SoundEvents.WITHER_SKELETON_AMBIENT, SoundEvents.WITHER_SKELETON_HURT, SoundEvents.WITHER_SKELETON_DEATH).step(SoundEvents.WITHER_SKELETON_STEP);

        // ---- fatia 12: as feras raras que faltavam do Luminous Beasts. A fênix e a serpente só nascem dos ovos (e dos
        // ninhos). No original o rei cogumelo é 1 em 100 piglins (o distorcido, endermen) das florestas do Nether que
        // vira rei; aqui nasce solto com o peso do piglin (do enderman) e 1 chance em 100, o que dá quase o mesmo.
        new Kind("phoenix", 2.5, 1.8, 200, 15, 0.32, HOSTILE, Kind.NONE, 0, 1, 1, "phoenix")
                .armor(6).knockback(1).punch(0.5).follow(64).xp(15).flies().fireImmune()
                .beast(Kind.Beast.PHOENIX, 1.25, 0).ball(BeastBall.Type.PHOENIX_FIRE).death(12).rebirth("baby_phoenix")
                .sounds(SoundEvents.ENDER_DRAGON_FLAP, SoundEvents.GENERIC_HURT, SoundEvents.GENERIC_DEATH).step(SoundEvents.ENDER_DRAGON_FLAP);
        new Kind("baby_phoenix", 2.5, 1.8, 80, 6, 0.32, HOSTILE, Kind.NONE, 0, 1, 1, "baby_phoenix")
                .armor(6).knockback(0.5).punch(0.5).follow(64).xp(15).flies().fireImmune().persistent()
                .beast(Kind.Beast.PHOENIX, 1.25, 0).ball(BeastBall.Type.BABY_FIRE).death(12)
                .sounds(SoundEvents.ENDER_DRAGON_FLAP, SoundEvents.GENERIC_HURT, SoundEvents.GENERIC_DEATH).step(SoundEvents.ENDER_DRAGON_FLAP);
        new Kind("wind_phoenix", 2.5, 1.8, 250, 15, 0.32, HOSTILE, Kind.NONE, 0, 1, 1, "wind_phoenix")
                .armor(6).knockback(1).punch(0.5).follow(64).xp(15).flies().fireImmune().persistent()
                .beast(Kind.Beast.PHOENIX, 1.25, 0).ball(BeastBall.Type.WIND).death(12).rebirth("baby_wind_phoenix")
                .sounds(SoundEvents.ENDER_DRAGON_FLAP, SoundEvents.GENERIC_HURT, SoundEvents.GENERIC_DEATH).step(SoundEvents.ENDER_DRAGON_FLAP);
        new Kind("baby_wind_phoenix", 2.5, 1.8, 100, 6, 0.32, HOSTILE, Kind.NONE, 0, 1, 1, "baby_wind_phoenix")
                .armor(6).knockback(0.5).punch(0.5).follow(64).xp(15).flies().fireImmune().persistent()
                .beast(Kind.Beast.PHOENIX, 1.25, 0).ball(BeastBall.Type.BABY_WIND).death(12)
                .sounds(SoundEvents.ENDER_DRAGON_FLAP, SoundEvents.GENERIC_HURT, SoundEvents.GENERIC_DEATH).step(SoundEvents.ENDER_DRAGON_FLAP);
        // na água o original ignorava a velocidade 1,7 e nadava a uns 2 blocos por segundo; 0,5 dá um nado parecido
        new Kind("sea_viper", 1.5, 1.5, 190, 12, 0.5, HOSTILE, Kind.NONE, 0, 1, 1, "sea_viper")
                .armor(5).knockback(1).punch(1).follow(64).xp(0).swims().glows("sea_viper")
                .beast(Kind.Beast.VIPER, 1.6, 2.0)
                .sounds(SoundEvents.ELDER_GUARDIAN_AMBIENT, SoundEvents.ELDER_GUARDIAN_HURT, SoundEvents.ELDER_GUARDIAN_DEATH).step(SoundEvents.WATER_AMBIENT);
        new Kind("coral_sea_viper", 1.5, 1.5, 225, 11, 0.5, HOSTILE, Kind.NONE, 0, 1, 1, "coral_sea_viper")
                .armor(5).knockback(1).punch(1).follow(40).xp(0).swims().glows("coral_sea_viper")
                .beast(Kind.Beast.VIPER, 1.6, 2.0)
                .sounds(SoundEvents.ELDER_GUARDIAN_AMBIENT, SoundEvents.ELDER_GUARDIAN_HURT, SoundEvents.ELDER_GUARDIAN_DEATH).step(SoundEvents.WATER_AMBIENT);
        new Kind("crimson_mushlin_king", 1.4, 2.7, 240, 8, 0.25, HOSTILE, List.of(CRIMSON_FOREST), 5, 1, 1,
                "crimson_mushlin_king", "crimson_mushlin_king_shooting", "crimson_mushlin_king_blink").weights(1, 0, 0)
                .armor(2).knockback(1).punch(2.5).follow(32).xp(10).rule(GROUND).chance(0.01F)
                .beast(Kind.Beast.MUSHLIN, 1.1, 2.2).death(25).deathSkin(2)
                .sounds(null, hitOf(SoundEvents.FUNGUS), SoundEvents.GENERIC_DEATH).step(stepOf(SoundEvents.NYLIUM));
        new Kind("warped_mushlin_king", 1.4, 2.7, 280, 10, 0.25, HOSTILE, List.of(WARPED_FOREST), 1, 1, 1,
                "warped_mushlin_king", "warped_mushlin_king_shooting", "warped_mushlin_king_blink").weights(1, 0, 0)
                .armor(2).knockback(1).punch(2.5).follow(32).xp(10).rule(GROUND).chance(0.01F)
                .beast(Kind.Beast.MUSHLIN, 1.1, 2.2).death(25).deathSkin(2)
                .sounds(null, hitOf(SoundEvents.FUNGUS), SoundEvents.GENERIC_DEATH).step(stepOf(SoundEvents.NYLIUM));

        // ---- The Orcs: só nascem no acampamento (estrutura orc_camp: 6 fixos e 3 geradores, de grunt, batedor e xamã,
        // que soltam a qualquer luz), nunca soltos no mundo, como no original. A IA é a máquina
        // de estados do original (Kind.orc): passeio em volta de casa, rugido, perseguição e golpe, flecha ou veneno.
        // Imunes a veneno pela etiqueta minecraft:immune_to_poison; sem sons próprios, como no original.
        new Kind("orc_grunt", 1.5, 2.25, 40, 5, 0.3, HOSTILE, Kind.NONE, 0, 1, 1, "orc_grunt_1", "orc_grunt_2", "orc_grunt_3").follow(24).xp(0)
                .orc(24, 8, 40, 3.0F, 0.75F, 60, Kind.Ranged.NONE);
        new Kind("orc_ranger", 1.5, 2.25, 20, 3, 0.3, HOSTILE, Kind.NONE, 0, 1, 1, "orc_ranger_1", "orc_ranger_2", "orc_ranger_3").follow(32).xp(0)
                .orc(32, 4, 160, 16.0F, 0.0F, 100, Kind.Ranged.BOW);
        new Kind("orc_shaman", 1.5, 2.25, 20, 1.25, 0.3, HOSTILE, Kind.NONE, 0, 1, 1, "orc_shaman_1", "orc_shaman_2").follow(24).xp(0)
                .orc(24, 4, 80, 3.0F, 1.25F, 60, Kind.Ranged.POTION);
        // chefe do acampamento: um por acampamento, sem spawn solto
        new Kind("orc_warlord", 1.5, 2.25, 150, 10, 0.3, HOSTILE, Kind.NONE, 0, 1, 1, "orc_warlord_1", "orc_warlord_2").follow(24).xp(0)
                .orc(24, 8, 120, 3.0F, 1.5F, 60, Kind.Ranged.NONE);

        // ---- Imps & Demons (MCreator): no Nether, qualquer bioma; o chort é da superfície. Golpe a 1,8 bloco, sons do
        // saqueador; os lordes, sem som de ambiente, com os do Wither e imunes a ele
        new Kind("imp", 0.8, 1.4, 30, 5, 0.26, HOSTILE, Kind.NONE, 10, 1, 3, "imp")
                .tags(BiomeTags.IS_NETHER).knockback(0.8).xp(5).rule(GROUND).fireImmune()
                .mcreator(1.8).sounds(SoundEvents.PILLAGER_AMBIENT, SoundEvents.PILLAGER_HURT, SoundEvents.PILLAGER_DEATH);
        new Kind("imp_guard", 0.9, 1.4, 45, 5, 0.26, HOSTILE, Kind.NONE, 8, 1, 3, "imp_guard")
                .tags(BiomeTags.IS_NETHER).armor(2).knockback(1).xp(7).rule(GROUND).fireImmune()
                .mcreator(1.8).sounds(SoundEvents.PILLAGER_AMBIENT, SoundEvents.BLAZE_HURT, SoundEvents.PILLAGER_DEATH);
        new Kind("chort", 0.8, 1.4, 15, 5, 0.26, HOSTILE, Kind.NONE, 10, 1, 3, "chort").tags(BiomeTags.IS_OVERWORLD).knockback(0.4).xp(4)
                .mcreator(1.8).sounds(SoundEvents.PILLAGER_AMBIENT, SoundEvents.PILLAGER_HURT, SoundEvents.PILLAGER_DEATH);
        new Kind("demon", 0.9, 1.9, 50, 8, 0.29, HOSTILE, Kind.NONE, 8, 1, 3, "demon")
                .tags(BiomeTags.IS_NETHER).knockback(0.8).xp(8).rule(GROUND).fireImmune().glows("demon")
                .mcreator(1.8).sounds(SoundEvents.PILLAGER_AMBIENT, SoundEvents.PILLAGER_HURT, SoundEvents.PILLAGER_DEATH);
        // só invocado pelos lordes: não passeia e some 12 s depois de nascer
        new Kind("demon_minion", 0.9, 1.9, 50, 8, 0.33, HOSTILE, Kind.NONE, 0, 1, 1, "demon_minion").xp(0).fireImmune().glows("demon_minion")
                .mcreator(1.8).stays().lifetime(240).sounds(SoundEvents.PILLAGER_AMBIENT, SoundEvents.PILLAGER_HURT, SoundEvents.PILLAGER_DEATH);
        // ao pegar ou trocar de alvo, invoca 2 lacaios (recarga de 10 s); 10% dos que nascem são o ancestral
        new Kind("demon_lord", 0.9, 2.9, 100, 9, 0.27, HOSTILE, Kind.NONE, 2, 1, 1, "demon_lord")
                .tags(BiomeTags.IS_NETHER).knockback(1).xp(20).rule(GROUND).fireImmune().glows("demon_lord")
                .mcreator(1.8).sounds(null, SoundEvents.WITHER_HURT, SoundEvents.WITHER_DEATH).immune(DamageTypes.WITHER, DamageTypes.WITHER_SKULL)
                .summons("demon_minion", 2, 200).becomes("ancient_demon_lord", 0.1F);
        // só aparece como 10% dos lordes que nascem
        new Kind("ancient_demon_lord", 0.9, 2.9, 200, 14, 0.27, HOSTILE, Kind.NONE, 0, 1, 1, "ancient_demon_lord")
                .knockback(1).xp(35).fireImmune().glows("ancient_demon_lord")
                .mcreator(1.8).sounds(null, SoundEvents.WITHER_HURT, SoundEvents.WITHER_DEATH).immune(DamageTypes.WITHER, DamageTypes.WITHER_SKULL)
                .summons("demon_minion", 2, 200);

        // ---- Creep & Crop: superfície acima de Y 60, fora de deserto, badlands e frio; imunes a cacto, sons do creeper
        new Kind("creepling", 0.7, 0.9, 15, 5, 0.28, HOSTILE, Kind.NONE, 18, 1, 3, "creepling")
                .tags(BiomeTags.IS_OVERWORLD).except(ConventionalBiomeTags.IS_DESERT, BiomeTags.IS_BADLANDS).minY(61).minTemperature(0).xp(5)
                .pet(Kind.Pet.CREEPLING).reach(2.0).sounds(null, SoundEvents.CREEPER_HURT, SoundEvents.CREEPER_DEATH).immune(DamageTypes.CACTUS).glowsTame("creepling");
        new Kind("halloweed", 0.9, 1.9, 30, 7, 0.27, HOSTILE, Kind.NONE, 12, 1, 3, "halloweed")
                .tags(BiomeTags.IS_OVERWORLD).except(ConventionalBiomeTags.IS_DESERT, BiomeTags.IS_BADLANDS).minY(61).minTemperature(0).knockback(1).xp(8)
                .mcreator(2.6).sounds(null, SoundEvents.CREEPER_HURT, SoundEvents.CREEPER_DEATH).immune(DamageTypes.CACTUS).hoeBreaksResistance();

        // ---- Goblins Tyranny: 13 das 15 só nascem no acampamento goblin (mysticalcreatures:goblin_camp), como no
        // original; o goblin da caverna e o andarilho nascem soltos. Como no original (PathfinderMob),
        // ficam no pacífico, não impedem o sono, não somem longe e morrem em 1 segundo, com fumaça e sem o "puf".
        new Kind("goblin", 0.6, 1.7, 20, 0, 0.3, HOSTILE, Kind.NONE, 0, 1, 1, "goblin")
                .knockback(1).follow(32).xp(0)
                .goblin(Kind.Goblin.HUNTER).persistent().death(20);
        new Kind("goblin_raider", 0.6, 1.7, 25, 0, 0.3, HOSTILE, Kind.NONE, 0, 1, 1, "goblin_raider")
                .knockback(1).follow(32).xp(0)
                .goblin(Kind.Goblin.HUNTSMAN).persistent().death(20);
        // os gobs do original: uma criatura, três variantes com modelo e textura próprios
        new Kind("goblin_runt", 0.9, 1.0, 9, 3, 0.2, HOSTILE, Kind.NONE, 0, 1, 1, "goblin_runt_1", "goblin_runt_2", "goblin_runt_3")
                .follow(32).xp(3)
                .goblin(Kind.Goblin.GOBS).persistent().death(20).lootByVariant();
        // ambiente como o morcego, em caverna abaixo de Y 50; nunca ataca, só foge; o saque é o minério da textura
        new Kind("cave_goblin", 0.6, 1.2, 10, 0, 0.3, PASSIVE, Kind.NONE, 4, 1, 1, "cave_goblin_1", "cave_goblin_2", "cave_goblin_3", "cave_goblin_4")
                .tags(BiomeTags.IS_OVERWORLD).group(MobCategory.AMBIENT).rule(CAVE).maxY(49).lootByVariant().follow(16).xp(0)
                .goblin(Kind.Goblin.CAVE).death(20);
        new Kind("goblin_knight", 1.0, 2.1, 60, 6, 0.3, HOSTILE, Kind.NONE, 0, 1, 1, "goblin_knight")
                .knockback(1).follow(24).xp(5)
                .goblin(Kind.Goblin.KNIGHT).persistent().death(20);
        new Kind("goblin_champion", 1.0, 2.1, 100, 6, 0.3, HOSTILE, Kind.NONE, 0, 1, 1, "goblin_champion").knockback(1).follow(24).xp(5)
                .goblin(Kind.Goblin.CHAMPION).persistent().death(20);
        new Kind("goblin_leader", 1.0, 2.1, 80, 6, 0.3, HOSTILE, Kind.NONE, 0, 1, 1, "goblin_leader").knockback(1).follow(24).xp(5)
                .goblin(Kind.Goblin.LEADER).persistent().death(20);
        // morre com o som do jogo e, 1 segundo depois, some na fumaça com o som próprio
        new Kind("goblin_shaman", 0.7, 1.7, 30, 0, 0.2, HOSTILE, Kind.NONE, 0, 1, 1, "goblin_shaman")
                .knockback(1).follow(24).xp(4).glows("goblin_shaman")
                .goblin(Kind.Goblin.SHAMAN).persistent().death(20).cries(null, SoundEvents.GENERIC_DEATH);
        new Kind("goblin_blacksmith", 1.0, 2.1, 10, 3, 0.3, NEUTRAL, Kind.NONE, 0, 1, 1, "goblin_blacksmith").knockback(1).follow(16).xp(0)
                .goblin(Kind.Goblin.BLACKSMITH).persistent().death(20);
        new Kind("goblin_engineer", 0.5, 1.4, 15, 0, 0.2, HOSTILE, Kind.NONE, 0, 1, 1, "goblin_engineer")
                .knockback(1).follow(32).xp(0)
                .goblin(Kind.Goblin.ENGINEER).persistent().death(20);
        // não bate (dano 0): invoca até 2 grobôs
        new Kind("goblin_engineeress", 0.5, 1.4, 15, 0, 0.2, HOSTILE, Kind.NONE, 0, 1, 1, "goblin_engineeress")
                .knockback(1).follow(32).xp(0)
                .goblin(Kind.Goblin.ENGINEERESS).persistent().death(20);
        new Kind("goblin_wanderer", 0.8, 1.5, 20, 0, 0.3, PASSIVE, Kind.NONE, 1, 1, 1, "goblin_wanderer")
                .tags(BiomeTags.IS_OVERWORLD).knockback(0.2).follow(16).xp(0).glows("goblin_wanderer")
                .goblin(Kind.Goblin.WANDERER).death(40);
        // só invocado (pela engenheira ou pela maça goblin); vive 10 segundos
        new Kind("grobot", 0.5, 0.8, 1, 0, 0.2, HOSTILE, Kind.NONE, 0, 1, 1, "grobot").knockback(1).follow(32).xp(0)
                .goblin(Kind.Goblin.GROBOT).persistent().death(40).upright()
                .immune(DamageTypes.CACTUS, DamageTypes.DROWN, DamageTypes.EXPLOSION, DamageTypes.DRAGON_BREATH, DamageTypes.WITHER, DamageTypes.WITHER_SKULL);
        // a segunda textura é a da armadura, que só aparece no glitteron domado com ela
        new Kind("glitteron", 0.7, 0.3, 10, 0, 0.3, PASSIVE, Kind.NONE, 0, 1, 1, "glitteron", "glitteron_armored").weights(1, 0)
                .knockback(1).follow(32).xp(0).glows("glitteron", "glitteron_armored")
                .goblin(Kind.Goblin.GLITTERON).persistent().death(20).upright().immune(DamageTypes.FALL, DamageTypes.CACTUS);
        new Kind("chubby_glitteron", 1.5, 1.3, 50, 0, 0.15, PASSIVE, Kind.NONE, 0, 1, 1, "chubby_glitteron")
                .armor(5).knockback(0.1).follow(32).xp(0).glows("chubby_glitteron")
                .goblin(Kind.Goblin.CHUBBY).persistent().death(20).upright().immune(DamageTypes.FALL)
                .cries(SoundEvents.RAVAGER_HURT, SoundEvents.RAVAGER_DEATH).step(SoundEvents.RAVAGER_STEP);
        // a taverna e a caravana (fatia 12). O droblin é o drone curandeiro: o item o põe domado, voa atrás do dono e
        // atira a bola de cura nele; o do ovo é selvagem e nunca domável
        new Kind("droblin", 0.5, 0.5, 1, 3, 0.3, PASSIVE, Kind.NONE, 0, 1, 1, "droblin").knockback(1).follow(16).xp(0)
                .goblin(Kind.Goblin.DROBLIN).flies().persistent().death(20).immune(DamageTypes.FALL)
                .cries(SoundEvents.GENERIC_HURT, SoundEvents.GENERIC_DEATH);
        // só no molde da taverna: parado, toca, empurra quem chega perto e fortalece os goblins em volta
        new Kind("goblin_bard", 0.6, 1.4, 30, 0, 0.3, NEUTRAL, Kind.NONE, 0, 1, 1, "goblin_bard").knockback(1).follow(16).xp(0)
                .goblin(Kind.Goblin.BARD).persistent().death(20).cries(null, SoundEvents.GENERIC_DEATH);
        new Kind("goblin_bartender", 0.6, 1.8, 10, 0, 0.3, PASSIVE, Kind.NONE, 0, 1, 1, "goblin_bartender").knockback(1).follow(16).xp(0)
                .goblin(Kind.Goblin.BARTENDER).persistent().death(20).cries(SoundEvents.GENERIC_HURT, SoundEvents.GENERIC_DEATH);
        // só na caravana; não anda; ao morrer vira o cogumelo-trampolim
        new Kind("goblin_merchant", 0.5, 1.4, 15, 0, 0.0, PASSIVE, Kind.NONE, 0, 1, 1, "goblin_merchant").knockback(1).follow(16).xp(0)
                .goblin(Kind.Goblin.MERCHANT).persistent().death(25);
        // os gobs da taverna: os modelos com a caneca na mão e as texturas dos gobs
        new Kind("drunk_goblin_runt", 0.9, 1.0, 14, 4, 0.2, NEUTRAL, Kind.NONE, 0, 1, 1, "goblin_runt_1", "goblin_runt_2", "goblin_runt_3")
                .follow(32).xp(3).goblin(Kind.Goblin.DRUNK).persistent().death(20);

        // ---- tral (só os homens-lagarto): no original nascem no acampamento deles (num bioma do próprio tral), nas ondas
        // do cerco e nos raids. Aqui o comum, o guerreiro, o engenheiro e a mulher-lagarto vêm do acampamento (estrutura
        // lizard_camp, no pântano e no mangue); o bruto, que vinha com o cerco, nasce raro no escuro nesses biomas. São
        // monstros, como no original.
        new Kind("lizard", 0.9, 3.0, 85, 9, 0.3, HOSTILE, Kind.NONE, 0, 1, 1, "lizard")
                .armor(2).punch(0.7).follow(32).xp(8).lizard(Kind.Lizard.LIZARD);
        new Kind("lizard_warrior", 0.9, 3.0, 105, 13, 0.32, HOSTILE, Kind.NONE, 0, 1, 1, "lizard_warrior_1", "lizard_warrior_2")
                .armor(5).knockback(0.05).punch(0.9).follow(32).xp(12).lizard(Kind.Lizard.WARRIOR);
        new Kind("lizard_engineer", 0.9, 3.0, 90, 8, 0.34, HOSTILE, Kind.NONE, 0, 1, 1, "lizard_engineer_1", "lizard_engineer_2")
                .armor(6).punch(0.6).follow(32).xp(12).lizard(Kind.Lizard.ENGINEER);
        new Kind("lizard_brute", 2.2, 5.0, 300, 10, 0.17, HOSTILE, List.of(SWAMP, MANGROVE_SWAMP), 1, 1, 1, "lizard_brute_1", "lizard_brute_2")
                .armor(10).knockback(1).punch(2).follow(48).xp(50).reach(4.7).death(76).lizard(Kind.Lizard.BRUTE);
        new Kind("lizard_woman", 0.9, 3.0, 40, 0, 0.3, HOSTILE, Kind.NONE, 0, 1, 1, "lizard_woman_1", "lizard_woman_2")
                .armor(2).knockback(0.1).follow(32).xp(30).lizard(Kind.Lizard.WOMAN);

        // ---- Rich's Races: Wood Elves. Bicho de ambiente (divide a cota com os morcegos), nas florestas, de dia ou de
        // noite, com céu à vista; no original só tentava no tique múltiplo de 2400, aqui a mesma média como chance de 1/2400.
        // Quem nasce sozinho traz o bando (classe própria); os olhos brilham de leve no escuro.
        new Kind("wood_elf", 0.6, 1.95, 24, 4, 0.32, NEUTRAL,
                List.of(BAMBOO_JUNGLE, BIRCH_FOREST, CHERRY_GROVE, DARK_FOREST, FLOWER_FOREST, FOREST, JUNGLE, OLD_GROWTH_BIRCH_FOREST), 10, 1, 1,
                "wood_elf_1", "wood_elf_2", "wood_elf_3", "wood_elf_4", "wood_elf_5", "wood_elf_6")
                .armor(2).follow(24).xp(3).group(MobCategory.AMBIENT).rule(SURFACE).chance(1.0F / 2400.0F)
                .sounds(null, SoundEvents.GENERIC_HURT, SoundEvents.GENERIC_DEATH)
                .glows("wood_elf_1", "wood_elf_2", "wood_elf_3", "wood_elf_4", "wood_elf_5", "wood_elf_6").elf();

        // ---- Legendary Creatures: os hostis nascem na superfície com qualquer luz (teto de 3 por região, no lugar da
        // categoria própria de 5 do original); todos ignoram queda, afogamento, cacto, sufocamento, estalactite, bigorna
        // e bafo do dragão; o golpe sai num tick fixo da animação; quem nasce de ovo ou por evento sai da terra
        // o devorador nasce por evento (0,5% quando o jogador mata, ver Legendary), não por bioma; ao morrer espalha Doom Fire
        new Kind("corpse_eater", 0.6, 1.2, 8, 4, 0.2, HOSTILE, Kind.NONE, 0, 1, 1, "corpse_eater").knockback(0.5).xp(5).glows("corpse_eater")
                .immune(LEGENDARY_IMMUNE).strike(15, 7, 5, 1.6, 1.2).stares(12).wander(0.9, 20).birth(25).doomFire();
        // também nascem por evento: 1% ao quebrar flores (floresta) ou cacto e arbusto seco (deserto)
        new Kind("forest_mojo", 1.0, 1.0, 10, 3, 0.35, HOSTILE, Kind.NONE, 20, 1, 1, "forest_mojo")
                .tags(BiomeTags.IS_FOREST).knockback(0.5).follow(20).xp(4).rule(SURFACE).cap(3)
                .immune(LEGENDARY_IMMUNE).strike(12, 6, 5, 1.0, 2.0).birth(15);
        new Kind("desert_mojo", 1.0, 1.0, 10, 3, 0.35, HOSTILE, Kind.NONE, 20, 1, 1, "desert_mojo")
                .tags(ConventionalBiomeTags.IS_DESERT).knockback(0.5).follow(20).xp(4).rule(SURFACE).cap(3)
                .immune(LEGENDARY_IMMUNE).strike(11, 5, 5, 1.0, 2.0).birth(15)
                .trail(new BlockParticleOption(ParticleTypes.FALLING_DUST, Blocks.SAND.defaultBlockState()), 3);
        // mordida simples, investida de longe e mordida de raiz que prende (o alcance vem do comprimento, 1,4)
        new Kind("hound", 1.3, 1.3, 20, 5, 0.31, HOSTILE, Kind.NONE, 20, 1, 2, "hound")
                .tags(BiomeTags.IS_FOREST).knockback(1).follow(20).xp(5).rule(SURFACE).cap(3)
                .immune(LEGENDARY_IMMUNE).brain(Kind.Brain.HOUND).strike(12, 7, 5, 1.3, 2.8);
        // fogem do jogador; o XP fica na bolsa que cai quando morrem (30, 80 e 240)
        new Kind("wisp", 0.8, 1.0, 1, 0, 0.35, PASSIVE, Kind.NONE, 20, 1, 1, "wisp")
                .tags(ConventionalBiomeTags.IS_PLAINS, BiomeTags.IS_FOREST).knockback(0.5).xp(0).rule(SURFACE).flies().glows("wisp")
                .immune(LEGENDARY_IMMUNE).brain(Kind.Brain.WISP).purse(0);
        new Kind("nether_wisp", 0.8, 1.0, 1, 0, 0.35, PASSIVE, Kind.NONE, 20, 1, 1, "nether_wisp")
                .tags(BiomeTags.IS_NETHER).knockback(0.5).xp(0).rule(GROUND).flies().glows("nether_wisp")
                .immune(LEGENDARY_IMMUNE).brain(Kind.Brain.WISP).purse(1);
        new Kind("ender_wisp", 0.8, 1.0, 1, 0, 0.35, PASSIVE, Kind.NONE, 20, 1, 1, "ender_wisp")
                .tags(BiomeTags.IS_END).knockback(0.5).xp(0).rule(GROUND).flies().glows("ender_wisp")
                .immune(LEGENDARY_IMMUNE).brain(Kind.Brain.WISP).purse(2);
        // o espantalho (outro, não o do Luminous) só nasce por evento: 1% ao quebrar plantação, menos com o chapéu de palha.
        // Parado até ter alvo, sente o jogador a 24 blocos sem vê-lo e corre atrás dele (o +30% do correr do original)
        new Kind("field_scarecrow", 0.8, 1.95, 25, 5, 0.3, HOSTILE, Kind.NONE, 0, 1, 1, "field_scarecrow")
                .knockback(1).follow(24).xp(12).immune(LEGENDARY_IMMUNE).strike(10, 4, 6, 1.3, 1.6).birth(35).standsStill().crows();

        // ---- Luminous Overworld: o zumbi e o esqueleto do jogo com a cara de cada bioma. Todos 0,6 × 2,0, 25 de vida,
        // armadura 2 e 0,22 de velocidade; o zumbi bate 3 e enxerga 32, o esqueleto 4 e 16. Nascem sem luz de bloco, a
        // qualquer hora (o dia claro sai pela conta de luz do jogo). O esqueleto troca a textura (os braços que miram) ao
        // ganhar o primeiro alvo: a segunda metade das variantes não sai no sorteio.
        new Kind("hollow", 0.6, 2.0, 25, 4, 0.22, HOSTILE, List.of(DESERT), 80, 1, 2, "hollow_1", "hollow_2")
                .weights(1, 0).armor(2).follow(16).rule(UNLIT).skeleton().volley().template().stares(6.0F)
                .sounds(SoundEvents.STRAY_AMBIENT, SoundEvents.STRAY_HURT, SoundEvents.STRAY_DEATH).step(SoundEvents.SKELETON_STEP);
        new Kind("auburn_skeleton", 0.6, 2.0, 25, 4, 0.22, HOSTILE, List.of(FOREST), 20, 1, 3, "auburn_skeleton_1", "auburn_skeleton_2")
                .weights(1, 0).armor(2).follow(16).rule(UNLIT).skeleton()
                .sounds(SoundEvents.SKELETON_AMBIENT, SoundEvents.SKELETON_HURT, SoundEvents.SKELETON_DEATH).step(SoundEvents.SKELETON_STEP);
        new Kind("auburn_zombie", 0.6, 2.0, 25, 3, 0.22, HOSTILE, List.of(FOREST), 20, 1, 3, "auburn_zombie")
                .armor(2).follow(32).rule(UNLIT).zombie().stares(6.0F)
                .sounds(SoundEvents.ZOMBIE_AMBIENT, SoundEvents.ZOMBIE_HURT, SoundEvents.ZOMBIE_DEATH).step(SoundEvents.ZOMBIE_STEP);
        new Kind("cherry_skeleton", 0.6, 2.0, 25, 4, 0.22, HOSTILE, List.of(CHERRY_GROVE), 80, 1, 3, "cherry_skeleton_1", "cherry_skeleton_2")
                .weights(1, 0).armor(2).follow(16).rule(UNLIT).skeleton()
                .sounds(SoundEvents.SKELETON_AMBIENT, SoundEvents.SKELETON_HURT, SoundEvents.SKELETON_DEATH).step(SoundEvents.SKELETON_STEP);
        new Kind("cherry_zombie", 0.6, 2.0, 25, 3, 0.22, HOSTILE, List.of(CHERRY_GROVE), 80, 1, 3, "cherry_zombie")
                .armor(2).follow(32).rule(UNLIT).zombie().stares(6.0F)
                .sounds(SoundEvents.ZOMBIE_AMBIENT, SoundEvents.ZOMBIE_HURT, SoundEvents.ZOMBIE_DEATH).step(SoundEvents.ZOMBIE_STEP);
        new Kind("dark_oak_skeleton", 0.6, 2.0, 25, 4, 0.22, HOSTILE, List.of(DARK_FOREST), 100, 1, 3, "dark_oak_skeleton_1", "dark_oak_skeleton_2")
                .weights(1, 0).armor(2).follow(16).rule(UNLIT).skeleton().volley()
                .sounds(SoundEvents.SKELETON_AMBIENT, SoundEvents.SKELETON_HURT, SoundEvents.SKELETON_DEATH).step(SoundEvents.SKELETON_STEP);
        // os zumbis da floresta escura e do pântano boiam e pisam como tijolo de lama
        new Kind("dark_oak_zombie", 0.6, 2.0, 25, 3, 0.22, HOSTILE, List.of(DARK_FOREST), 100, 1, 3, "dark_oak_zombie")
                .armor(2).follow(32).rule(UNLIT).zombie().floats().stares(6.0F)
                .sounds(SoundEvents.ZOMBIE_AMBIENT, SoundEvents.ZOMBIE_HURT, SoundEvents.ZOMBIE_DEATH).step(SoundEvents.MUD_BRICKS.stepSound().orElseThrow().value());
        new Kind("frigid_skeleton", 0.6, 2.0, 25, 4, 0.22, HOSTILE, List.of(SNOWY_BEACH, SNOWY_PLAINS, SNOWY_TAIGA, SNOWY_SLOPES, ICE_SPIKES), 100, 1, 3,
                "frigid_skeleton_1", "frigid_skeleton_2")
                .weights(1, 0).armor(2).follow(16).rule(UNLIT).skeleton().volley()
                .sounds(SoundEvents.STRAY_AMBIENT, SoundEvents.STRAY_HURT, SoundEvents.STRAY_DEATH).step(SoundEvents.GLASS.stepSound().orElseThrow().value());
        new Kind("frigid_zombie", 0.6, 2.0, 25, 3, 0.22, HOSTILE, List.of(SNOWY_SLOPES, SNOWY_BEACH, SNOWY_PLAINS, SNOWY_TAIGA, ICE_SPIKES), 100, 1, 3, "frigid_zombie")
                .armor(2).follow(32).rule(UNLIT).zombie().stares(6.0F)
                .sounds(SoundEvents.ZOMBIE_AMBIENT, SoundEvents.ZOMBIE_HURT, SoundEvents.ZOMBIE_DEATH).step(SoundEvents.ZOMBIE_STEP);
        // os mineiros nascem de capacete de ferro, só nos biomas de caverna
        new Kind("miner_skeleton", 0.6, 2.0, 25, 4, 0.22, HOSTILE, List.of(LUSH_CAVES, DRIPSTONE_CAVES), 50, 1, 3, "miner_skeleton_1", "miner_skeleton_2")
                .tags(ConventionalBiomeTags.IS_CAVE).weights(1, 0).armor(2).follow(16).rule(UNLIT).skeleton().helmet(Items.IRON_HELMET)
                .sounds(SoundEvents.SKELETON_AMBIENT, SoundEvents.SKELETON_HURT, SoundEvents.SKELETON_DEATH).step(SoundEvents.SKELETON_STEP);
        new Kind("miner_zombie", 0.6, 2.0, 25, 3, 0.22, HOSTILE, List.of(LUSH_CAVES, DRIPSTONE_CAVES), 50, 1, 3, "miner_zombie")
                .tags(ConventionalBiomeTags.IS_CAVE).armor(2).follow(32).rule(UNLIT).zombie().stares(6.0F).helmet(Items.IRON_HELMET)
                .sounds(SoundEvents.ZOMBIE_AMBIENT, SoundEvents.ZOMBIE_HURT, SoundEvents.ZOMBIE_DEATH).step(SoundEvents.ZOMBIE_STEP);
        new Kind("savannah_skeleton", 0.6, 2.0, 25, 4, 0.22, HOSTILE, List.of(SAVANNA, SAVANNA_PLATEAU, WINDSWEPT_SAVANNA), 120, 1, 3,
                "savannah_skeleton_1", "savannah_skeleton_2")
                .weights(1, 0).armor(2).follow(16).rule(UNLIT).skeleton().volley()
                .sounds(SoundEvents.SKELETON_AMBIENT, SoundEvents.SKELETON_HURT, SoundEvents.SKELETON_DEATH).step(SoundEvents.SKELETON_STEP);
        new Kind("savannah_zombie", 0.6, 2.0, 25, 3, 0.22, HOSTILE, List.of(SAVANNA, SAVANNA_PLATEAU, WINDSWEPT_SAVANNA), 100, 1, 3, "savannah_zombie")
                .armor(2).follow(32).rule(UNLIT).zombie().stares(6.0F)
                .sounds(SoundEvents.HUSK_AMBIENT, SoundEvents.HUSK_HURT, SoundEvents.HUSK_DEATH).step(SoundEvents.HUSK_STEP);
        // o submerso das praias: tiro ou golpe curto (1,2×), o que entrar primeiro, voz de afogado e três cores sorteadas por igual
        new Kind("sunken_skeleton", 0.6, 2.0, 25, 4, 0.22, HOSTILE, List.of(BEACH, SNOWY_BEACH), 75, 1, 2,
                "sunken_skeleton_1", "sunken_skeleton_yellow_1", "sunken_skeleton_blue_1", "sunken_skeleton_2", "sunken_skeleton_yellow_2", "sunken_skeleton_blue_2")
                .weights(1, 1, 1, 0, 0, 0).armor(2).follow(16).rule(UNLIT).skeleton().volley().closeMelee(1.2).template()
                .sounds(SoundEvents.DROWNED_AMBIENT_WATER, SoundEvents.STRAY_HURT, SoundEvents.STRAY_DEATH).step(SoundEvents.DROWNED_SWIM);
        new Kind("swamp_skeleton", 0.6, 2.0, 25, 4, 0.22, HOSTILE, List.of(MANGROVE_SWAMP, SWAMP), 100, 1, 3, "swamp_skeleton_1", "swamp_skeleton_2")
                .weights(1, 0).armor(2).follow(16).rule(UNLIT).skeleton()
                .sounds(SoundEvents.SKELETON_AMBIENT, SoundEvents.SKELETON_HURT, SoundEvents.SKELETON_DEATH).step(SoundEvents.SKELETON_STEP);
        new Kind("swamp_zombie", 0.6, 2.0, 25, 3, 0.22, HOSTILE, List.of(MANGROVE_SWAMP, SWAMP), 100, 1, 3, "swamp_zombie")
                .armor(2).follow(32).rule(UNLIT).zombie().floats().stares(6.0F)
                .sounds(SoundEvents.ZOMBIE_AMBIENT, SoundEvents.ZOMBIE_HURT, SoundEvents.ZOMBIE_DEATH).step(SoundEvents.MUD_BRICKS.stepSound().orElseThrow().value());

        // ---- Dwarfs Tyranny (fatia 14): os anões das vilas subterrâneas, os esqueletos das abandonadas e o golem toupeira.
        // Caixa a 90%, como no original; ninguém nasce sozinho, a não ser a patrulha do rei esqueleto (DwarfPatrols)
        new Kind("dwarf_king", 0.54, 1.5, 80, 12, 0.2, NEUTRAL, Kind.NONE, 0, 1, 1, "dwarf/king_black", "dwarf/king_blond", "dwarf/king_red", "dwarf/king_white")
                .armor(10).knockback(0.45).punch(0.8).follow(20).dwarf(Kind.Dwarf.KING);
        new Kind("dwarf_guard", 0.54, 1.5, 40, 7, 0.2, NEUTRAL, Kind.NONE, 0, 1, 1, dwarfs("guard"))
                .armor(6).knockback(0.3).punch(0.5).follow(16).dwarf(Kind.Dwarf.GUARD);
        new Kind("dwarf_blacksmith", 0.54, 1.5, 20, 5, 0.2, PASSIVE, Kind.NONE, 0, 1, 1, dwarfs("blacksmith")).follow(16).dwarf(Kind.Dwarf.BLACKSMITH);
        new Kind("dwarf_villager", 0.54, 1.5, 20, 5, 0.2, PASSIVE, Kind.NONE, 0, 1, 1, dwarfs("villager")).weights(dwarfWeights()).follow(16).dwarf(Kind.Dwarf.VILLAGER);
        new Kind("dwarf_innkeeper", 0.54, 1.5, 20, 5, 0.2, PASSIVE, Kind.NONE, 0, 1, 1, "dwarf/innkeeper_black", "dwarf/innkeeper_blond", "dwarf/innkeeper_red", "dwarf/innkeeper_white").follow(16).dwarf(Kind.Dwarf.INNKEEPER);
        new Kind("dwarf_jeweler", 0.54, 1.5, 20, 5, 0.2, PASSIVE, Kind.NONE, 0, 1, 1, "dwarf/jeweler_black", "dwarf/jeweler_blond", "dwarf/jeweler_red", "dwarf/jeweler_white").follow(16).dwarf(Kind.Dwarf.JEWELER);
        new Kind("skeleton_dwarf_king", 0.54, 1.53, 64, 9.6, 0.2, HOSTILE, Kind.NONE, 0, 1, 1, "skeleton_dwarf_king")
                .armor(8).knockback(0.45).punch(0.8).follow(20).skeletonDwarf(Kind.Dwarf.KING).step(SoundEvents.SKELETON_STEP);
        new Kind("skeleton_dwarf_guard", 0.54, 1.53, 32, 5.6, 0.2, HOSTILE, Kind.NONE, 0, 1, 1, "skeleton_dwarf_guard")
                .armor(4.8).knockback(0.3).punch(0.5).follow(16).skeletonDwarf(Kind.Dwarf.GUARD).step(SoundEvents.SKELETON_STEP);
        new Kind("skeleton_dwarf_blacksmith", 0.54, 1.62, 16, 4, 0.2, HOSTILE, Kind.NONE, 0, 1, 1, "skeleton_dwarf_blacksmith").follow(16)
                .skeletonDwarf(Kind.Dwarf.BLACKSMITH).step(SoundEvents.SKELETON_STEP);
        new Kind("skeleton_dwarf_villager", 0.54, 1.35, 16, 4, 0.2, HOSTILE, Kind.NONE, 0, 1, 1, "skeleton_dwarf_villager").punch(0.25).follow(16)
                .skeletonDwarf(Kind.Dwarf.VILLAGER).step(SoundEvents.SKELETON_STEP);
        new Kind("skeleton_dwarf_innkeeper", 0.54, 1.62, 16, 4, 0.2, HOSTILE, Kind.NONE, 0, 1, 1, "skeleton_dwarf_innkeeper").follow(16)
                .skeletonDwarf(Kind.Dwarf.INNKEEPER).step(SoundEvents.SKELETON_STEP);
        // o joalheiro só foge; o passo dele é o do chão
        new Kind("skeleton_dwarf_jeweler", 0.54, 1.35, 16, 4, 0.2, HOSTILE, Kind.NONE, 0, 1, 1, "skeleton_dwarf_jeweler").punch(0.25).follow(16)
                .skeletonDwarf(Kind.Dwarf.JEWELER);
        new Kind("golem_mole", 0.6, 1.0, 20, 3, 0.2, PASSIVE, Kind.NONE, 0, 1, 1, "golem_mole", "golem_mole_gold").weights(1, 0).follow(16).golemMole()
                .sounds(null, SoundEvents.GENERIC_HURT, SoundEvents.GENERIC_DEATH);

        // ---- Mo'Creatures (fatia 15): cada espécie tem a sua classe; os pesos e os biomas são os do original
        new Kind("green_ogre", 1.9, 3.0, 35, 3, 0.25, HOSTILE, Kind.TEMPERATE, 8, 1, 2, "moc/ogre_green", "moc/ogre_green").xp(5).moc(Kind.Moc.GREEN_OGRE);
        new Kind("cave_ogre", 1.9, 3.0, 50, 3, 0.25, HOSTILE, Kind.OVERWORLD, 5, 1, 2, "moc/ogre_cave", "moc/ogre_cave").xp(5).rule(CAVE).maxY(49).moc(Kind.Moc.CAVE_OGRE);
        new Kind("fire_ogre", 1.9, 3.0, 35, 3, 0.25, HOSTILE, Kind.join(Kind.TEMPERATE, Kind.NETHER), 6, 1, 2, "moc/ogre_fire", "moc/ogre_fire").xp(5).fireImmune().moc(Kind.Moc.FIRE_OGRE);
        new Kind("wraith", 1.5, 1.5, 10, 3, 0.25, HOSTILE, Kind.OVERWORLD, 6, 1, 4, "moc/wraith").xp(5).moc(Kind.Moc.WRAITH);
        new Kind("flame_wraith", 1.5, 1.5, 15, 3, 0.25, HOSTILE, Kind.join(Kind.OVERWORLD, Kind.NETHER), 5, 1, 2, "moc/flame_wraith").xp(5).fireImmune().moc(Kind.Moc.FLAME_WRAITH);
        new Kind("hell_rat", 0.7, 0.7, 20, 3, 0.3, HOSTILE, Kind.NETHER, 6, 1, 4, "moc/hell_rat_1", "moc/hell_rat_2").weights(1, 0).xp(5).fireImmune().moc(Kind.Moc.HELL_RAT);
        new Kind("mini_golem", 1.0, 1.0, 15, 2, 0.25, HOSTILE, Kind.OVERWORLD, 6, 1, 3, "moc/mini_golem").xp(5).moc(Kind.Moc.MINI_GOLEM);
        new Kind("silver_skeleton", 0.9, 1.4, 25, 2, 0.2, HOSTILE, Kind.OVERWORLD, 6, 1, 4, "moc/silver_skeleton").xp(5).moc(Kind.Moc.SILVER_SKELETON)
                .sounds(SoundEvents.SKELETON_AMBIENT, SoundEvents.SKELETON_HURT, SoundEvents.SKELETON_DEATH).step(SoundEvents.SKELETON_STEP);
        new Kind("werewolf", 0.9, 1.6, 40, 2, 0.2, HOSTILE, Kind.OVERWORLD, 8, 1, 4, "moc/wolf_black", "moc/wolf_brown", "moc/wolf_timber", "moc/wolf_fire1").weights(29, 28, 29, 14)
                .xp(5).moc(Kind.Moc.WEREWOLF);
        new Kind("big_golem", 1.5, 4.0, 50, 2, 0.15, HOSTILE, Kind.OVERWORLD, 3, 1, 1, "moc/big_golem").xp(5).rule(NIGHT).minY(51).moc(Kind.Moc.BIG_GOLEM);
        new Kind("ent", 1.4, 7.0, 40, 3, 0.2, NEUTRAL, Kind.join(Kind.FORESTS, Kind.JUNGLES, Kind.PLAINS), 4, 1, 2, "moc/ent_oak", "moc/ent_birch").xp(5).rule(OPEN).lootByVariant().moc(Kind.Moc.ENT);
        new Kind("manticore", 1.4, 1.6, 40, 6, 0.4, HOSTILE, Kind.join(Kind.OVERWORLD, Kind.NETHER), 8, 1, 3, "moc/manticore_nether", "moc/manticore_dark", "moc/manticore_frost", "moc/manticore_green")
                .except(BiomeTags.IS_BADLANDS).xp(5).fireImmune().lootByVariant().moc(Kind.Moc.MANTICORE);
        new Kind("scorpion", 1.4, 0.9, 18, 3, 0.3, HOSTILE, Kind.join(Kind.OVERWORLD, Kind.NETHER), 6, 1, 3, "moc/scorpion_dirt", "moc/scorpion_cave", "moc/scorpion_nether", "moc/scorpion_frost", "moc/scorpion_undead")
                .weights(1, 1, 1, 1, 0).xp(5).lootByVariant().moc(Kind.Moc.SCORPION);
        // as doze serpes; as três das essências (morta-viva, luz e trevas) só vêm transformando uma mansa
        new Kind("wyvern", 1.9, 1.7, 40, 5, 0.3, NEUTRAL, List.of(net.mysticalcreatures.world.WyvernLair.BIOME), 10, 1, 4,
                "moc/wyvern_jungle", "moc/wyvern_mix", "moc/wyvern_sand", "moc/wyvern_sun", "moc/wyvern_mother", "moc/wyvern_undead", "moc/wyvern_light", "moc/wyvern_dark", "moc/wyvern_arctic",
                "moc/wyvern_cave", "moc/wyvern_mountain", "moc/wyvern_sea").weights(104, 96, 96, 96, 232, 0, 0, 0, 96, 96, 96, 88).xp(5).rule(GROUND).lootByVariant().moc(Kind.Moc.WYVERN);

        // ---- Fangs n' Claws (fatia 16): cada espécie tem a sua classe; a variante 1 é o ogro de duas cabeças, o filhote ou o broto
        new Kind("hobgoblin", 1.95, 2.95, 60, 5, 0.15, HOSTILE, Kind.OVERWORLD, 15, 1, 1, "fangs/hobgoblin", "fangs/hobgoblin_siamese").weights(7, 3)
                .armor(5).knockback(0.8).follow(20).xp(5).minY(0).burnsInSun().glows("fangs/hobgoblin", "fangs/hobgoblin_siamese").fang(Kind.Fang.HOBGOBLIN);
        new Kind("cave_cyclops", 1.95, 2.95, 60, 5, 0.15, HOSTILE, Kind.OVERWORLD, 15, 1, 1, "fangs/cave_cyclops", "fangs/cave_cyclops_siamese").weights(7, 3)
                .armor(5).knockback(0.8).follow(20).xp(5).maxY(-1).burnsInSun().glows("fangs/cave_cyclops", "fangs/cave_cyclops_siamese").fang(Kind.Fang.CYCLOPS);
        new Kind("hell_hobgoblin", 1.95, 2.95, 70, 6, 0.15, HOSTILE, Kind.NETHER, 6, 1, 1, "fangs/hell_hobgoblin")
                .armor(5).knockback(0.8).follow(20).xp(5).fireImmune().glows("fangs/hell_hobgoblin").fang(Kind.Fang.HELL_HOBGOBLIN);
        new Kind("dirt_golem", 1.95, 2.6, 80, 12, 0.18, HOSTILE, Kind.NONE, 5, 1, 1, "fangs/dirt_golem").tags(ConventionalBiomeTags.IS_PLAINS).except(ConventionalBiomeTags.IS_SNOWY)
                .knockback(0.6).follow(24).xp(5).death(60).glows("fangs/dirt_golem").fang(Kind.Fang.DIRT_GOLEM);
        new Kind("ice_golem", 1.95, 2.6, 80, 12, 0.18, HOSTILE, List.of(SNOWY_PLAINS), 5, 1, 1, "fangs/ice_golem")
                .knockback(0.6).follow(24).xp(5).death(60).fang(Kind.Fang.ICE_GOLEM);
        new Kind("fang_goblin", 0.6, 1.4, 10, 3, 0.28, HOSTILE, Kind.OVERWORLD, 20, 1, 4, "fangs/goblin").follow(20).xp(5).glows("fangs/goblin").fang(Kind.Fang.GOBLIN);
        new Kind("dart_goblin", 0.6, 1.4, 8, 2, 0.28, HOSTILE, Kind.OVERWORLD, 5, 1, 1, "fangs/dart_goblin").follow(20).xp(5).fang(Kind.Fang.DART_GOBLIN);
        new Kind("fang_imp", 0.5, 1.2, 8, 4, 0.3, HOSTILE, List.of(CRIMSON_FOREST, NETHER_WASTES), 10, 1, 3, "fangs/imp").follow(24).xp(5).fireImmune().glows("fangs/imp")
                .fang(Kind.Fang.IMP);
        new Kind("owlbear", 1.95, 1.95, 100, 10, 0.2, HOSTILE, Kind.NONE, 8, 1, 1, "fangs/owlbear", "fangs/baby_owlbear").weights(1, 0).tags(BiomeTags.IS_FOREST, BiomeTags.IS_TAIGA)
                .except(ConventionalBiomeTags.IS_SNOWY).armor(10).knockback(0.5).follow(24).xp(5).rule(SURFACE).glows("fangs/owlbear").fang(Kind.Fang.OWLBEAR);
        new Kind("shrike", 1.95, 1.95, 100, 10, 0.2, HOSTILE, List.of(SNOWY_TAIGA, GROVE), 5, 1, 1, "fangs/shrike", "fangs/baby_shrike").weights(1, 0)
                .armor(10).knockback(0.5).follow(24).xp(5).rule(SURFACE).glows("fangs/shrike").fang(Kind.Fang.SHRIKE);
        new Kind("evil_bat", 0.5, 0.9, 6, 3, 0.0, HOSTILE, Kind.OVERWORLD, 20, 1, 3, "fangs/evil_bat").follow(28).xp(5).burnsInSun().upright().glows("fangs/evil_bat").fang(Kind.Fang.EVIL_BAT);
        new Kind("fire_ghost", 0.8, 1.6, 18, 3, 0.0, HOSTILE, Kind.join(Kind.OVERWORLD, List.of(CRIMSON_FOREST, NETHER_WASTES)), 10, 1, 2, "fangs/fire_ghost").follow(20).xp(5).fireImmune()
                .upright().glows("fangs/fire_ghost").fang(Kind.Fang.FIRE_GHOST);
        new Kind("mimic", 0.9, 0.9, 30, 4, 0.25, HOSTILE, Kind.NONE, 0, 1, 1, "fangs/mimic").knockback(0.3).follow(24).xp(5).persistent().fang(Kind.Fang.MIMIC);
        new Kind("carnivorous_plant", 0.9, 1.6, 20, 5, 0.0, HOSTILE, Kind.JUNGLES, 20, 1, 1, "fangs/carnivorous_plant", "fangs/carnivorous_plant_sprout").weights(1, 0).knockback(1).follow(8).xp(5)
                .rule(GROUND).lootByVariant().fang(Kind.Fang.PLANT);
        new Kind("purple_worm", 3.0, 5.0, 300, 16, 0.0, HOSTILE, Kind.NONE, 0, 1, 1, "fangs/purple_worm").armor(20).knockback(1).follow(100).xp(50).fireImmune().persistent().death(40)
                .glows("fangs/purple_worm").fang(Kind.Fang.WORM);

        // ---- Mowzie's Mobs (fatias 19 e 20): cada espécie tem a sua classe. Os chefes nascem com a estrutura deles
        new Kind("ferrous_wroughtnaut", 2.5, 3.5, 40, 30, 0.7, HOSTILE, Kind.NONE, 0, 1, 1, "mowz/wroughtnaut").knockback(1).follow(16).xp(30).persistent().upright().death(130).mowz(Kind.Mowz.NAUT);
        new Kind("frostmaw", 4.0, 4.0, 250, 10, 0.3, HOSTILE, Kind.NONE, 0, 1, 1, "mowz/frostmaw").knockback(1).follow(50).xp(60).persistent().upright().death(94).mowz(Kind.Mowz.FROSTMAW);
        // a tribo do sol: os nativos do bosque, o bando que anda pela savana, a curandeira e o chefe
        new Kind("umvuthana", 0.8, 1.8, 8, 3, 0.7, HOSTILE, Kind.NONE, 0, 1, 1, "mowz/umvuthana").xp(6).upright().death(70).mowz(Kind.Mowz.UMVUTHANA);
        new Kind("umvuthana_raptor", 0.9, 2.0, 10, 6, 0.7, HOSTILE, List.of(SAVANNA, SAVANNA_PLATEAU, WINDSWEPT_SAVANNA), 5, 1, 1, "mowz/umvuthana_elite").xp(8).upright().death(70).minY(60).rule(GROUND).mowz(Kind.Mowz.RAPTOR);
        new Kind("umvuthana_crane", 0.9, 2.0, 8, 3, 0.7, HOSTILE, Kind.NONE, 0, 1, 1, "mowz/umvuthana_elite").xp(6).upright().death(70).mowz(Kind.Mowz.CRANE);
        new Kind("umvuthi", 1.5, 3.2, 150, 2, 0.7, HOSTILE, Kind.NONE, 0, 1, 1, "mowz/umvuthi").knockback(1).follow(40).xp(45).persistent().upright().death(115).mowz(Kind.Mowz.UMVUTHI);
        // os bichos soltos: a planta da selva, o caranguejo de cristal das grutas, a luz da floresta escura e a serpente alada das falésias
        new Kind("foliaath", 0.5, 2.5, 10, 8, 0.0, HOSTILE, Kind.JUNGLES, 70, 1, 4, "mowz/foliaath").knockback(1).xp(5).upright().death(50).minY(60).mowz(Kind.Mowz.FOLIAATH);
        new Kind("grottol", 0.9, 1.2, 20, 0, 0.7, PASSIVE, Kind.OVERWORLD, 2, 1, 1, "mowz/grottol", "mowz/grottol_deepslate").weights(1, 0).knockback(1).xp(15).upright().death(73).maxY(16).rule(CAVE)
                .group(MobCategory.MONSTER).mowz(Kind.Mowz.GROTTOL);
        new Kind("lantern", 1.0, 1.0, 4, 0, 0.2, PASSIVE, List.of(DARK_FOREST), 5, 2, 4, "mowz/lantern").upright().death(25).minY(60).rule(UNLIT).group(MobCategory.AMBIENT).flies().mowz(Kind.Mowz.LANTERN);

        new Kind("naga", 3.0, 1.0, 30, 4, 12.0, HOSTILE, List.of(STONY_SHORE), 20, 1, 2, "mowz/naga").follow(40).xp(10).upright().death(70).minY(68).mowz(Kind.Mowz.NAGA);
        // a Uivante traz o bando; o corpo delas de dia é menor e mais fraco
        new Kind("elokosa_howler", 0.95, 1.7, 20, 6, 0.2, HOSTILE, Kind.JUNGLES, 5, 1, 1, "mowz/elokosa_elite").follow(32).xp(8).upright().death(60).minY(60).rule(TREETOP).mowz(Kind.Mowz.ELOKOSA);
        new Kind("elokosa", 0.9, 1.6, 17, 5, 0.2, HOSTILE, Kind.NONE, 0, 1, 1, "mowz/elokosa").follow(32).xp(7).upright().death(60).mowz(Kind.Mowz.ELOKOSA);
        new Kind("sculptor", 1, 2.3, 140, 10, 0, NEUTRAL, Kind.NONE, 0, 1, 1, "mowz/sculptor").knockback(1).follow(60).xp(30).persistent().upright().death(200).mowz(Kind.Mowz.SCULPTOR);
        // nasce só no mosteiro do Escultor
        new Kind("bluff", 0.6, 1.8, 45, 18, 0.23, HOSTILE, Kind.NONE, 0, 1, 1, "mowz/bluff").knockback(1).follow(32).xp(14).upright().death(50).mowz(Kind.Mowz.BLUFF);

        // ---- Ice and Fire (fatias 21 a 23): cada espécie tem a sua classe. As montarias, que se amansam no lugar onde vivem
        new Kind("hippogryph", 1.7, 1.6, 40, 5, 0.3, NEUTRAL, Kind.NONE, 2, 1, 1, "ice/hippogryph_black", "ice/hippogryph_brown", "ice/hippogryph_gray", "ice/hippogryph_chestnut", "ice/hippogryph_creamy", "ice/hippogryph_dark_brown", "ice/hippogryph_white", "ice/hippogryph_dodo")
                .tags(BiomeTags.IS_BADLANDS, BiomeTags.IS_MOUNTAIN, BiomeTags.IS_HILL).follow(32).xp(10).rule(OPEN).ice(Kind.Ice.HIPPOGRYPH);
        new Kind("amphithere", 2.5, 1.25, 50, 7, 0.4, NEUTRAL, Kind.JUNGLES, 50, 1, 3, "ice/amphithere_blue", "ice/amphithere_green", "ice/amphithere_olive", "ice/amphithere_red", "ice/amphithere_yellow")
                .follow(32).xp(10).rule(TREETOP).ice(Kind.Ice.AMPHITHERE);
        new Kind("hippocampus", 1.95, 0.95, 40, 1, 0.3, PASSIVE, Kind.OCEANS, 2, 1, 2, "ice/hippocampus_0", "ice/hippocampus_1", "ice/hippocampus_2", "ice/hippocampus_3", "ice/hippocampus_4", "ice/hippocampus_5")
                .xp(2).swims().rule(WATER).group(MobCategory.WATER_CREATURE).ice(Kind.Ice.HIPPOCAMPUS);
        // os dragões nascem só nos covis e nos ovos; as medidas daqui são as do filhote de um dia, e crescem com a idade
        new Kind("fire_dragon", 0.78, 1.2, 20, 1, 0.15, NEUTRAL, Kind.NONE, 0, 1, 1, "ice/dragon/red_4", "ice/dragon/green_4", "ice/dragon/bronze_4", "ice/dragon/gray_4")
                .armor(2).follow(128).xp(5).group(MobCategory.CREATURE).fireImmune().persistent().ice(Kind.Ice.FIRE_DRAGON);
        new Kind("ice_dragon", 0.78, 1.2, 20, 1, 0.15, NEUTRAL, Kind.NONE, 0, 1, 1, "ice/dragon/blue_4", "ice/dragon/white_4", "ice/dragon/sapphire_4", "ice/dragon/silver_4")
                .armor(2).follow(128).xp(5).group(MobCategory.CREATURE).persistent().ice(Kind.Ice.ICE_DRAGON);
        new Kind("lightning_dragon", 0.78, 1.2, 20, 1, 0.15, NEUTRAL, Kind.NONE, 0, 1, 1, "ice/dragon/electric_4", "ice/dragon/amethyst_4", "ice/dragon/copper_4", "ice/dragon/black_4")
                .armor(2).follow(128).xp(5).group(MobCategory.CREATURE).persistent().ice(Kind.Ice.LIGHTNING_DRAGON);

        // as outras (fatia 22): o troll no fundo das cavernas; o fantasma e a pixie só onde há cemitério, baú assombrado ou vila delas
        new Kind("troll", 1.2, 3.5, 50, 10, 0.35, HOSTILE, Kind.SNOWY, 60, 1, 3, "ice/troll_forest", "ice/troll_frost", "ice/troll_mountain")
                .tags(BiomeTags.IS_FOREST, BiomeTags.IS_MOUNTAIN, BiomeTags.IS_HILL).armor(9).knockback(1).xp(15).ice(Kind.Ice.TROLL);
        new Kind("graveyard_ghost", 0.8, 1.9, 30, 3, 0.15, HOSTILE, Kind.NONE, 0, 1, 1, "ice/ghost_white", "ice/ghost_blue", "ice/ghost_green").armor(1).follow(64).xp(10).fireImmune()
                .immune(DamageTypes.IN_WALL, DamageTypes.CACTUS, DamageTypes.DROWN, DamageTypes.FALLING_BLOCK, DamageTypes.FALLING_ANVIL, DamageTypes.SWEET_BERRY_BUSH).ice(Kind.Ice.GHOST);
        new Kind("pixie", 0.4, 0.8, 10, 1, 0.25, NEUTRAL, Kind.NONE, 0, 1, 1, "ice/pixie_0", "ice/pixie_1", "ice/pixie_2", "ice/pixie_3", "ice/pixie_4").xp(3).ice(Kind.Ice.PIXIE);
        new Kind("cockatrice", 1.1, 1.0, 40, 5, 0.4, HOSTILE, Kind.NONE, 4, 1, 2, "ice/cockatrice_0").tags(BiomeTags.IS_SAVANNA).armor(2).follow(64).xp(10).rule(OPEN).group(MobCategory.CREATURE).ice(Kind.Ice.COCKATRICE);
        new Kind("gorgon", 0.8, 1.99, 100, 3, 0.25, HOSTILE, Kind.NONE, 0, 1, 1, "ice/gorgon").armor(1).xp(30).upright().persistent().death(200).group(MobCategory.CREATURE).ice(Kind.Ice.GORGON);
        new Kind("siren", 1.6, 0.9, 50, 6, 0.25, HOSTILE, Kind.NONE, 0, 1, 1, "ice/siren_0", "ice/siren_1", "ice/siren_2").xp(8).persistent().group(MobCategory.CREATURE).ice(Kind.Ice.SIREN);
        new Kind("stymphalian_bird", 1.3, 1.2, 24, 6, 0.3, HOSTILE, Kind.NONE, 0, 1, 1, "ice/stymphalian_bird").armor(4).follow(48).xp(10).persistent().group(MobCategory.CREATURE).ice(Kind.Ice.STYMPHALIAN_BIRD);
        new Kind("cyclops", 1.95, 7.4, 150, 15, 0.35, HOSTILE, Kind.NONE, 0, 1, 1, "ice/cyclops_0", "ice/cyclops_1", "ice/cyclops_2", "ice/cyclops_3").armor(20).follow(32).xp(40).persistent().group(MobCategory.CREATURE).ice(Kind.Ice.CYCLOPS);
        // o verme e a serpente crescem: estas são as medidas de tamanho um
        new Kind("death_worm", 0.8, 0.8, 10, 3, 0.15, HOSTILE, Kind.NONE, 0, 1, 1, "ice/death_worm_yellow", "ice/death_worm_red", "ice/death_worm_white").armor(3).follow(48).xp(10).persistent().group(MobCategory.CREATURE).ice(Kind.Ice.DEATH_WORM);
        new Kind("sea_serpent", 0.5, 0.5, 20, 4, 0.15, HOSTILE, Kind.NONE, 0, 1, 1, "ice/sea_serpent_blue", "ice/sea_serpent_bronze", "ice/sea_serpent_deepblue", "ice/sea_serpent_green", "ice/sea_serpent_purple", "ice/sea_serpent_red", "ice/sea_serpent_teal")
                .armor(3).follow(128).xp(15).swims().persistent().group(MobCategory.CREATURE).immune(DamageTypes.FALL, DamageTypes.DROWN, DamageTypes.IN_WALL, DamageTypes.FALLING_BLOCK, DamageTypes.LAVA, DamageTypes.IN_FIRE).ice(Kind.Ice.SEA_SERPENT);
        new Kind("hydra", 2.8, 1.39, 250, 3, 0.3, HOSTILE, Kind.NONE, 0, 1, 1, "ice/hydra_0", "ice/hydra_1", "ice/hydra_2").armor(1).xp(20).persistent().group(MobCategory.CREATURE).ice(Kind.Ice.HYDRA);

        // o pavor (fatia 23): nenhum nasce solto; todos vêm do mausoléu, do lich ou da rainha
        new Kind("dread_thrall", 0.6, 1.8, 20, 2, 0.2, HOSTILE, Kind.NONE, 0, 1, 1, "ice/dread_thrall").armor(2).follow(48).xp(5).upright().ice(Kind.Ice.DREAD_THRALL);
        new Kind("dread_ghoul", 0.6, 1.8, 30, 5, 0.35, HOSTILE, Kind.NONE, 0, 1, 1, "ice/dread_ghoul_1", "ice/dread_ghoul_2", "ice/dread_ghoul_3").armor(4).follow(48).xp(5).upright().ice(Kind.Ice.DREAD_GHOUL);
        new Kind("dread_beast", 1.2, 0.9, 30, 4, 0.45, HOSTILE, Kind.NONE, 0, 1, 1, "ice/dread_beast_1", "ice/dread_beast_2").armor(1).follow(48).xp(5).ice(Kind.Ice.DREAD_BEAST);
        new Kind("dread_scuttler", 1.5, 1.3, 40, 7, 0.34, HOSTILE, Kind.NONE, 0, 1, 1, "ice/dread_scuttler").armor(10).follow(48).xp(8).ice(Kind.Ice.DREAD_SCUTTLER);
        new Kind("dread_knight", 0.6, 1.8, 40, 3, 0.25, HOSTILE, Kind.NONE, 0, 1, 1, "ice/dread_knight_1", "ice/dread_knight_2", "ice/dread_knight_3", "ice/dread_knight_4", "ice/dread_knight_5", "ice/dread_knight_6").armor(20).follow(48).xp(15).upright().ice(Kind.Ice.DREAD_KNIGHT);
        new Kind("dread_lich", 0.6, 1.8, 50, 3, 0.3, HOSTILE, Kind.NONE, 0, 1, 1, "ice/dread_lich_0", "ice/dread_lich_1", "ice/dread_lich_2", "ice/dread_lich_3", "ice/dread_lich_4").armor(2).follow(48).xp(30).upright().ice(Kind.Ice.DREAD_LICH);
        new Kind("dread_queen", 0.7, 2.2, 300, 4, 0.28, HOSTILE, Kind.NONE, 0, 1, 1, "ice/dread_queen").armor(12).knockback(0.8).follow(48).xp(150).upright().persistent().fireImmune().immune(DamageTypes.FREEZE, DamageTypes.FALL).ice(Kind.Ice.DREAD_QUEEN);

        // os myrmex (fatia 23): vêm do formigueiro, do ovo ou de uma rainha que cava o dela
        new Kind("myrmex_worker", 0.99, 0.95, 20, 3, 0.3, NEUTRAL, Kind.NONE, 0, 1, 1, "ice/myrmex_desert_worker", "ice/myrmex_jungle_worker").armor(4).follow(32).xp(3).persistent().group(MobCategory.CREATURE).ice(Kind.Ice.MYRMEX_WORKER);
        new Kind("myrmex_soldier", 1.2, 0.95, 40, 6, 0.35, NEUTRAL, Kind.NONE, 0, 1, 1, "ice/myrmex_desert_soldier", "ice/myrmex_jungle_soldier").armor(6).follow(48).xp(5).persistent().group(MobCategory.CREATURE).ice(Kind.Ice.MYRMEX_SOLDIER);
        new Kind("myrmex_sentinel", 1.3, 1.95, 60, 9, 0.35, NEUTRAL, Kind.NONE, 0, 1, 1, "ice/myrmex_desert_sentinel", "ice/myrmex_jungle_sentinel").armor(12).follow(48).xp(8).persistent().group(MobCategory.CREATURE).ice(Kind.Ice.MYRMEX_SENTINEL);
        new Kind("myrmex_royal", 1.9, 1.86, 50, 6, 0.3, NEUTRAL, Kind.NONE, 0, 1, 1, "ice/myrmex_desert_royal", "ice/myrmex_jungle_royal").armor(9).follow(48).xp(10).persistent().group(MobCategory.CREATURE).ice(Kind.Ice.MYRMEX_ROYAL);
        new Kind("myrmex_queen", 2.9, 1.86, 120, 10.5, 0.2, NEUTRAL, Kind.NONE, 0, 1, 1, "ice/myrmex_desert_queen", "ice/myrmex_jungle_queen").armor(15).knockback(0.6).follow(48).xp(20).persistent().group(MobCategory.CREATURE).ice(Kind.Ice.MYRMEX_QUEEN);
        new Kind("myrmex_swarmer", 0.5, 0.5, 5, 2, 0.35, NEUTRAL, Kind.NONE, 0, 1, 1, "ice/myrmex_desert_royal", "ice/myrmex_jungle_royal").follow(48).group(MobCategory.CREATURE).ice(Kind.Ice.MYRMEX_SWARMER);

        // ---- Saint's Dragons (fatia 24). Os pesos de lá eram de um mundo só com eles; aqui, com os outros mods, valem um terço.
        // O Ignivorus, o Varasuchus e a Ivy nascem só na morada deles
        new Kind("atroxiia", 3.2, 4.75, 200, 12, 0.3, NEUTRAL, List.of(SNOWY_PLAINS, ICE_SPIKES, SNOWY_TAIGA, SNOWY_SLOPES), 2, 1, 1, "saint/atroxiia/atroxiia").armor(10).knockback(0.9).follow(48).xp(30).death(40).immune(DamageTypes.FREEZE).rule(OPEN).ice(Kind.Ice.ATROXIIA);
        new Kind("cindervane", 2.5, 2.5, 80, 12, 0.3, NEUTRAL, Kind.join(Kind.MOUNTAINS, List.of(BADLANDS, ERODED_BADLANDS, WOODED_BADLANDS)), 3, 1, 2, "saint/cindervane/cindervane", "saint/cindervane/cindervane_albino", "saint/cindervane/cindervane_piebald")
                .weights(18, 1, 3).armor(4).knockback(0.6).follow(48).xp(20).death(50).fireImmune().rule(OPEN).ice(Kind.Ice.CINDERVANE);
        new Kind("ignivorus", 8.0, 6.0, 450, 32, 0.33, NEUTRAL, Kind.NONE, 0, 1, 1, "saint/ignivorus/ignivorus", "saint/ignivorus/crimson_ignivorus").weights(9, 1).armor(4).knockback(1).follow(64).xp(120).death(80).fireImmune().persistent().ice(Kind.Ice.IGNIVORUS);
        new Kind("nulljaw", 1.2, 1.15, 70, 8, 0.3, NEUTRAL, List.of(END_BARRENS), 4, 2, 4, "saint/nulljaw/nulljaw").armor(4).follow(40).xp(12).death(45).group(MobCategory.MONSTER).rule(GROUND).ice(Kind.Ice.NULLJAW);
        new Kind("raevyx", 4.0, 2.75, 180, 15, 0.33, NEUTRAL, List.of(MEADOW, WINDSWEPT_HILLS, WINDSWEPT_FOREST, CHERRY_GROVE, GROVE, SNOWY_PLAINS, SAVANNA_PLATEAU), 2, 1, 2, "saint/raevyx/raevyx", "saint/raevyx/raevyx_night_gold")
                .weights(14, 1).armor(8).knockback(0.8).follow(64).xp(35).death(90).immune(DamageTypes.LIGHTNING_BOLT).rule(OPEN).ice(Kind.Ice.RAEVYX);
        new Kind("stegonaut", 2.75, 2.0, 100, 5, 0.28, NEUTRAL, Kind.join(Kind.JUNGLES, List.of(PLAINS, SUNFLOWER_PLAINS, FLOWER_FOREST)), 3, 1, 2, "saint/stegonaut/stegonaut").armor(15).knockback(1).follow(32).xp(15).death(43).rule(OPEN).ice(Kind.Ice.STEGONAUT);
        new Kind("varasuchus", 4.5, 3.5, 200, 15, 0.3, NEUTRAL, Kind.NONE, 0, 1, 1, "saint/varasuchus/varasuchus", "saint/varasuchus/varasuchus_void_kissed").weights(14, 1).armor(8).knockback(1).follow(48).xp(40).death(56).persistent().ice(Kind.Ice.VARASUCHUS);
        new Kind("volitans", 5.0, 4.0, 160, 12, 0.33, NEUTRAL, Kind.OCEANS, 2, 1, 1, "saint/volitans/volitans", "saint/volitans/volitans_bloodshot").weights(14, 1).armor(6).knockback(0.8).follow(48).xp(35).death(63).rule(WATER).group(MobCategory.WATER_CREATURE).ice(Kind.Ice.VOLITANS);
        new Kind("ivy", 0.6, 1.95, 20, 4, 0.35, NEUTRAL, Kind.NONE, 0, 1, 1, "saint/ivy").follow(32).xp(5).death(75).persistent().group(MobCategory.CREATURE).ice(Kind.Ice.IVY);
        new Kind("moop", 0.7, 0.35, 3, 1, 0.8, PASSIVE, Kind.join(Kind.OCEANS, Kind.SWAMPS, List.of(RIVER)), 4, 2, 5, "saint/moop").xp(1).swims().rule(WATER).group(MobCategory.WATER_AMBIENT).ice(Kind.Ice.MOOP);
        new Kind("mossback", 0.75, 0.55, 10, 1, 0.15, PASSIVE, Kind.JUNGLES, 10, 1, 2, "saint/mossback").xp(2).rule(OPEN).ice(Kind.Ice.MOSSBACK);

        // ---- O mar (fatia 25): o Thalassophobia e, com modelo próprio, as duas ideias do Sea Dwellers. A velocidade das que nadam é em
        // blocos por tique. Como na fatia 24, os pesos valem um terço dos de lá; os três maiores, um por região
        new Kind("colossoteus", 6.0, 4.0, 600, 20, 0.36, HOSTILE, Kind.DEEPS, 2, 1, 1, "sea/colossoteus").chance(0.5F).armor(10).knockback(1).follow(48).xp(60).swims().rule(WATER).group(MobCategory.WATER_CREATURE).ice(Kind.Ice.COLOSSOTEUS);
        new Kind("gran_maja", 6.0, 4.0, 400, 20, 0.4, HOSTILE, List.of(DEEP_LUKEWARM_OCEAN, DEEP_OCEAN), 2, 1, 1, "sea/gran_maja").chance(0.5F).armor(15).knockback(1).follow(48).xp(50).swims().rule(WATER).group(MobCategory.WATER_CREATURE).ice(Kind.Ice.GRAN_MAJA);
        new Kind("alpha_reaverfish", 6.0, 4.0, 700, 25, 0.38, HOSTILE, Kind.DEEPS, 1, 1, 1, "sea/alpha_reaverfish").chance(0.3F).armor(15).knockback(1).follow(48).xp(100).swims().rule(WATER).group(MobCategory.WATER_CREATURE).ice(Kind.Ice.ALPHA_REAVERFISH);
        new Kind("reaverfish", 1.0, 1.8, 40, 6, 0.24, HOSTILE, List.of(OCEAN, DEEP_OCEAN, LUKEWARM_OCEAN, DEEP_LUKEWARM_OCEAN, COLD_OCEAN, DEEP_COLD_OCEAN), 5, 1, 3, "sea/reaverfish_blue", "sea/reaverfish_purple").weights(3, 2).cap(8).armor(5).knockback(0.5).follow(32).xp(6).swims().rule(WATER).ice(Kind.Ice.REAVERFISH);
        new Kind("bathotrap", 0.8, 1.3, 20, 5, 0, HOSTILE, Kind.OCEANS, 10, 1, 2, "sea/bathotrap").cap(8).armor(5).knockback(1).follow(12).xp(5).death(20).rule(WATER).ice(Kind.Ice.BATHOTRAP);
        new Kind("cnidaria", 0.9, 2.1, 18, 2, 0.05, NEUTRAL, Kind.OCEANS, 9, 3, 6, "sea/cnidaria_0", "sea/cnidaria_1", "sea/cnidaria_2").knockback(0.2).follow(16).xp(3).swims().rule(WATER).group(MobCategory.WATER_AMBIENT).ice(Kind.Ice.CNIDARIA);
        new Kind("maka_maka", 0.8, 2.2, 60, 7, 0.24, HOSTILE, List.of(OCEAN, DEEP_OCEAN, LUKEWARM_OCEAN, DEEP_LUKEWARM_OCEAN, WARM_OCEAN), 8, 1, 2, "sea/maka_maka").cap(8).armor(5).knockback(0.6).follow(24).xp(8).swims().rule(WATER).ice(Kind.Ice.MAKA_MAKA);
        new Kind("megastar", 1.5, 0.6, 30, 5, 0.06, NEUTRAL, Kind.OCEANS, 6, 1, 3, "sea/megastar_1", "sea/megastar_2", "sea/megastar_3", "sea/megastar_4", "sea/megastar_5", "sea/megastar_6").weights(35, 35, 15, 15, 8, 8).armor(10).knockback(1).follow(8).xp(5).rule(WATER).group(MobCategory.WATER_CREATURE).ice(Kind.Ice.MEGASTAR);
        new Kind("octus", 0.5, 1.0, 8, 2, 0.16, NEUTRAL, List.of(OCEAN, DEEP_OCEAN, LUKEWARM_OCEAN, DEEP_LUKEWARM_OCEAN, WARM_OCEAN), 4, 2, 4, "sea/octus").follow(16).xp(4).swims().rule(WATER).group(MobCategory.WATER_AMBIENT).ice(Kind.Ice.OCTUS);
        new Kind("riffhead", 3.0, 1.7, 300, 0, 0.07, PASSIVE, Kind.DEEPS, 3, 1, 2, "sea/riffhead").cap(4).armor(10).knockback(1).follow(60).xp(20).swims().rule(WATER).group(MobCategory.WATER_CREATURE).ice(Kind.Ice.RIFFHEAD);
        new Kind("sea_phantom", 1.35, 1.8, 30, 3, 0.16, HOSTILE, Kind.DEEPS, 8, 1, 3, "sea/sea_phantom").cap(8).knockback(0.2).follow(24).xp(5).swims().rule(WATER).ice(Kind.Ice.SEA_PHANTOM);
        new Kind("sea_sludge", 1.2, 0.5, 10, 1, 0.09, PASSIVE, Kind.OCEANS, 9, 1, 3, "sea/sea_sludge_1", "sea/sea_sludge_2", "sea/sea_sludge_3", "sea/sea_sludge_4", "sea/sea_sludge_5").armor(2).knockback(0.7).follow(16).xp(3).rule(WATER).group(MobCategory.WATER_AMBIENT).ice(Kind.Ice.SEA_SLUDGE);
        new Kind("vertebrat", 0.8, 0.6, 12, 3, 0.22, HOSTILE, List.of(COLD_OCEAN, DEEP_COLD_OCEAN, FROZEN_OCEAN, DEEP_FROZEN_OCEAN, OCEAN, DEEP_OCEAN), 4, 3, 6, "sea/vertebrat_brown", "sea/vertebrat_blue", "sea/vertebrat_orange").cap(12).knockback(0.2).follow(32).xp(3).swims().rule(WATER).ice(Kind.Ice.VERTEBRAT);
        new Kind("zapfin", 1.0, 0.9, 15, 2, 0.18, NEUTRAL, List.of(OCEAN, DEEP_OCEAN, LUKEWARM_OCEAN, DEEP_LUKEWARM_OCEAN, WARM_OCEAN), 5, 2, 4, "sea/zapfin_1", "sea/zapfin_2", "sea/zapfin_3", "sea/zapfin_4").armor(2).knockback(0.2).follow(16).xp(5).swims().rule(WATER).group(MobCategory.WATER_CREATURE).ice(Kind.Ice.ZAPFIN);
        // o dragão nasce só na gruta dele; o povo do mar mora na vila, e de vez em quando um viaja
        new Kind("ocean_dragon", 3.2, 2.6, 120, 6, 0.3, NEUTRAL, Kind.NONE, 0, 1, 1, "sea/ocean_dragon").armor(8).knockback(0.9).follow(32).xp(20).swims().persistent().group(MobCategory.WATER_CREATURE).ice(Kind.Ice.OCEAN_DRAGON);
        new Kind("mermorph", 0.9, 1.9, 20, 5, 0.18, NEUTRAL, Kind.OCEANS, 1, 1, 1, "sea/mermorph_warm_fisher", "sea/mermorph_warm_farmer", "sea/mermorph_warm_smith", "sea/mermorph_warm_mason", "sea/mermorph_warm_collector", "sea/mermorph_warm_hunter", "sea/mermorph_temperate_fisher", "sea/mermorph_temperate_farmer", "sea/mermorph_temperate_smith", "sea/mermorph_temperate_mason", "sea/mermorph_temperate_collector", "sea/mermorph_temperate_hunter", "sea/mermorph_cold_fisher", "sea/mermorph_cold_farmer", "sea/mermorph_cold_smith", "sea/mermorph_cold_mason", "sea/mermorph_cold_collector", "sea/mermorph_cold_hunter")
                .armor(4).knockback(0.8).follow(24).xp(5).swims().rule(WATER).group(MobCategory.WATER_CREATURE).ice(Kind.Ice.MERMORPH);

        // ---- Alex's Mobs (fatias 26 a 28)
        new Kind("bone_serpent", 1.2, 1.15, 25, 5, 0.3, HOSTILE, Kind.NETHER, 8, 1, 1, "alex/bone_serpent").follow(32).xp(10).rule(LAVA).chance(0.1F).cap(2).fireImmune().immune(DamageTypes.IN_WALL).ice(Kind.Ice.BONE_SERPENT);
        // no original, só à beira da borda do mundo; aqui, longe do começo dele (Farseer.mayBeBorn)
        new Kind("farseer", 0.99, 1.5, 70, 4.5, 0.35, HOSTILE, Kind.OVERWORLD, 4, 1, 1, "alex/farseer").armor(6).follow(32).xp(20).rule(SURFACE).chance(0.25F).cap(1).ice(Kind.Ice.FARSEER);
        new Kind("laviathan", 3.3, 2.4, 60, 1, 0.3, PASSIVE, Kind.NETHER, 15, 1, 1, "alex/laviathan").armor(10).knockback(1).follow(32).xp(5).rule(LAVA).chance(0.5F).cap(2).fireImmune().group(MobCategory.CREATURE).ice(Kind.Ice.LAVIATHAN);
        // só da isca que cai no vazio do End
        new Kind("void_worm", 3.4, 3.0, 160, 5, 0.3, HOSTILE, Kind.NONE, 0, 1, 1, "alex/void_worm_head").armor(4).knockback(1).follow(256).xp(70).persistent().fireImmune().immune(DamageTypes.IN_WALL, DamageTypes.FELL_OUT_OF_WORLD, DamageTypes.DROWN, DamageTypes.LAVA).ice(Kind.Ice.VOID_WORM);
        new Kind("warped_mosco", 1.99, 3.25, 100, 10, 0.3, HOSTILE, List.of(CRIMSON_FOREST, WARPED_FOREST), 1, 1, 1, "alex/warped_mosco").armor(10).knockback(1).follow(128).xp(30).rule(GROUND).chance(0.02F).cap(1).ice(Kind.Ice.WARPED_MOSCO);
        new Kind("crimson_mosquito", 1.25, 1.15, 10, 5, 0.25, HOSTILE, List.of(CRIMSON_FOREST), 15, 1, 3, "alex/crimson_mosquito", "alex/crimson_mosquito_fly").weights(9, 1).follow(32).xp(5).rule(GROUND).cap(8).ice(Kind.Ice.CRIMSON_MOSQUITO);
        new Kind("soul_vulture", 0.9, 1.3, 12, 4, 0.25, HOSTILE, List.of(SOUL_SAND_VALLEY), 30, 2, 3, "alex/soul_vulture").follow(18).xp(5).rule(GROUND).cap(6).fireImmune().ice(Kind.Ice.SOUL_VULTURE);
        new Kind("straddler", 1.65, 3.0, 28, 2, 0.3, HOSTILE, List.of(BASALT_DELTAS), 70, 1, 3, "alex/straddler").armor(5).knockback(0.8).follow(32).xp(8).rule(GROUND).cap(8).fireImmune().ice(Kind.Ice.STRADDLER);
        new Kind("stradpole", 0.5, 0.5, 4, 1, 0.3, PASSIVE, Kind.NETHER, 10, 1, 2, "alex/stradpole").rule(LAVA).chance(0.3F).cap(6).fireImmune().group(MobCategory.WATER_AMBIENT).ice(Kind.Ice.STRADPOLE);
        // a pele do enderiófago é a da dimensão onde nasce; ele sai também de quem termina a gripe do End
        new Kind("enderiophage", 0.85, 1.95, 20, 2, 0.15, HOSTILE, List.of(END_MIDLANDS, SMALL_END_ISLANDS), 2, 1, 2, "alex/enderiophage", "alex/enderiophage_overworld", "alex/enderiophage_nether").weights(1, 0, 0).follow(16).xp(5).rule(GROUND).cap(4).group(MobCategory.CREATURE).ice(Kind.Ice.ENDERIOPHAGE);
        new Kind("endergrade", 0.95, 0.85, 20, 2, 0.15, PASSIVE, Kind.END, 6, 2, 4, "alex/endergrade").follow(16).xp(3).rule(GROUND).cap(8).group(MobCategory.CREATURE).ice(Kind.Ice.ENDERGRADE);
        new Kind("cosmaw", 1.95, 1.8, 20, 1, 0.3, NEUTRAL, List.of(END_HIGHLANDS, END_MIDLANDS, END_BARRENS), 3, 1, 2, "alex/cosmaw").follow(32).xp(5).rule(GROUND).cap(4).group(MobCategory.CREATURE).ice(Kind.Ice.COSMAW);
        new Kind("mimicube", 0.9, 0.9, 30, 2, 0.45, HOSTILE, Kind.END, 4, 1, 3, "alex/mimicube").follow(32).xp(8).rule(GROUND).cap(6).ice(Kind.Ice.MIMICUBE);
        new Kind("warped_toad", 0.9, 1.4, 30, 2, 0.2, NEUTRAL, List.of(WARPED_FOREST), 20, 2, 4, "alex/warped_toad").knockback(0.25).follow(24).xp(4).rule(GROUND).cap(8).fireImmune().group(MobCategory.CREATURE).ice(Kind.Ice.WARPED_TOAD);
        new Kind("spectre", 3.15, 0.8, 50, 2, 1.0, PASSIVE, Kind.END, 2, 1, 2, "alex/spectre").knockback(1).follow(64).rule(GROUND).chance(0.5F).cap(3).group(MobCategory.CREATURE).immune(DamageTypes.IN_WALL).ice(Kind.Ice.SPECTRE);
        new Kind("murmur", 0.7, 1.45, 30, 3, 0.2, HOSTILE, Kind.OVERWORLD, 5, 1, 1, "alex/murmur").knockback(0.3).follow(48).xp(10).rule(UNLIT).maxY(-30).cap(2).immune(DamageTypes.IN_WALL).ice(Kind.Ice.MURMUR);
        new Kind("underminer", 0.8, 1.8, 20, 3, 0.2, NEUTRAL, Kind.OVERWORLD, 8, 1, 1, "alex/underminer_dwarf", "alex/underminer_0", "alex/underminer_1").weights(14, 3, 3).follow(64).xp(3).rule(UNLIT).maxY(50).cap(2).immune(DamageTypes.IN_WALL).group(MobCategory.AMBIENT).ice(Kind.Ice.UNDERMINER);
        new Kind("skreecher", 0.99, 0.95, 2, 1, 0.2, HOSTILE, List.of(DEEP_DARK), 20, 1, 2, "alex/skreecher").follow(64).xp(5).rule(GROUND).cap(4).ice(Kind.Ice.SKREECHER);
        new Kind("mungus", 0.75, 1.45, 15, 1, 0.25, PASSIVE, List.of(MUSHROOM_FIELDS), 4, 2, 4, "alex/mungus").follow(16).xp(2).rule(SURFACE).cap(8).group(MobCategory.CREATURE).ice(Kind.Ice.MUNGUS);
        // o resto do Alex's Mobs (fatia 28)
        new Kind("sunbird", 2.75, 1.5, 20, 2, 0.3, PASSIVE, List.of(WINDSWEPT_HILLS, WINDSWEPT_FOREST, WINDSWEPT_GRAVELLY_HILLS, STONY_PEAKS, JAGGED_PEAKS, FROZEN_PEAKS, SNOWY_SLOPES), 2, 1, 1, "alex/sunbird").follow(64).xp(5).rule(SURFACE).chance(0.5F).cap(2).flies().persistent().group(MobCategory.CREATURE).ice(Kind.Ice.SUNBIRD);
        new Kind("centipede", 0.9, 0.9, 35, 8, 0.22, HOSTILE, Kind.OVERWORLD, 8, 1, 1, "alex/centipede").armor(6).follow(32).knockback(0.5).xp(13).rule(CAVE).maxY(0).cap(3).immune(DamageTypes.IN_WALL).ice(Kind.Ice.CENTIPEDE);
        new Kind("guster", 1.42, 2.35, 16, 1, 0.2, HOSTILE, List.of(DESERT, BADLANDS, ERODED_BADLANDS, WOODED_BADLANDS, SOUL_SAND_VALLEY), 25, 1, 3, "alex/guster", "alex/guster_red", "alex/guster_soul").weights(1, 0, 0).follow(32).xp(5).rule(GROUND).cap(5).fireImmune().ice(Kind.Ice.GUSTER);
        new Kind("dropbear", 1.65, 1.5, 22, 2, 0.25, HOSTILE, List.of(NETHER_WASTES), 12, 1, 1, "alex/dropbear").follow(20).knockback(0.7).xp(5).rule(GROUND).cap(4).fireImmune().ice(Kind.Ice.DROPBEAR);
        new Kind("froststalker", 0.95, 1.15, 24, 4.5, 0.3, NEUTRAL, List.of(ICE_SPIKES, FROZEN_PEAKS), 8, 3, 5, "alex/froststalker").armor(2).follow(32).xp(4).rule(OPEN).cap(8).group(MobCategory.CREATURE).ice(Kind.Ice.FROSTSTALKER);
        new Kind("tusklin", 2.2, 1.9, 40, 9, 0.3, HOSTILE, List.of(ICE_SPIKES, SNOWY_PLAINS), 6, 1, 3, "alex/tusklin").follow(16).knockback(0.9).xp(5).rule(OPEN).cap(5).group(MobCategory.CREATURE).ice(Kind.Ice.TUSKLIN);
        new Kind("rocky_roller", 1.2, 1.45, 10, 2, 0.25, HOSTILE, List.of(DRIPSTONE_CAVES), 40, 1, 2, "alex/rocky_roller").armor(20).follow(20).knockback(0.7).xp(8).rule(CAVE).cap(6).ice(Kind.Ice.ROCKY_ROLLER);
        new Kind("flutter", 0.5, 0.7, 8, 1, 0.21, PASSIVE, List.of(LUSH_CAVES), 10, 1, 2, "alex/flutter").follow(32).xp(2).rule(GROUND).cap(6).group(MobCategory.AMBIENT).ice(Kind.Ice.FLUTTER);
        new Kind("bunfungus", 1.85, 2.1, 80, 8, 0.21, NEUTRAL, List.of(MUSHROOM_FIELDS), 2, 1, 1, "alex/bunfungus").follow(32).xp(5).rule(SURFACE).cap(2).persistent().group(MobCategory.CREATURE).ice(Kind.Ice.BUNFUNGUS);
        // o do original só aparece para quem risca o círculo num dia do ano; aqui ele existe, muito raro
        new Kind("sea_bear", 2.4, 1.99, 200, 6, 0.325, NEUTRAL, Kind.DEEPS, 1, 1, 1, "alex/sea_bear").follow(32).xp(10).rule(WATER).chance(0.25F).cap(1).swims().group(MobCategory.WATER_CREATURE).ice(Kind.Ice.SEA_BEAR);
        new Kind("skelewag", 2.0, 1.2, 20, 3, 0.45, HOSTILE, Kind.DEEPS, 8, 1, 1, "alex/skelewag", "alex/skelewag_1").weights(7, 3).follow(32).xp(10).rule(WATER).cap(3).swims().upright().ice(Kind.Ice.SKELEWAG);
        new Kind("cosmic_cod", 0.85, 0.4, 4, 1, 0.35, PASSIVE, List.of(END_HIGHLANDS, END_MIDLANDS, END_BARRENS), 5, 5, 9, "alex/cosmic_cod").follow(16).rule(GROUND).cap(20).group(MobCategory.AMBIENT).ice(Kind.Ice.COSMIC_COD);
        // ---- Creatures and Beasts, Ribbits, Snuffles, Familiar Fauna e Bee Queen (fatia 29)
        new Kind("end_whale", 3.0, 1.5, 160, 1, 1.0, PASSIVE, List.of(END_HIGHLANDS, END_MIDLANDS, END_BARRENS), 1, 1, 1, "small/end_whale").follow(100).xp(12).rule(GROUND).chance(0.25F).cap(1).flies().persistent().group(MobCategory.CREATURE).ice(Kind.Ice.END_WHALE);
        new Kind("cactem", 0.75, 1.0, 30, 3, 0.25, HOSTILE, Kind.DESERTS, 3, 6, 13, "small/cactem_warrior").follow(32).xp(3).rule(SURFACE).cap(13).immune(DamageTypes.CACTUS).ice(Kind.Ice.CACTEM);
        new Kind("cindershell", 1.25, 1.45, 80, 1, 0.1, PASSIVE, List.of(NETHER_WASTES), 10, 2, 4, "small/cindershell").knockback(1).follow(16).xp(3).rule(GROUND).maxY(50).cap(8).fireImmune().group(MobCategory.CREATURE).ice(Kind.Ice.CINDERSHELL);
        new Kind("lilytad", 0.7, 1.02, 20, 1, 0.2, PASSIVE, Kind.SWAMPS, 6, 1, 1, "small/lilytad_pink", "small/lilytad_light_pink", "small/lilytad_yellow").follow(16).xp(2).rule(OPEN).cap(4).group(MobCategory.CREATURE).ice(Kind.Ice.LILYTAD);
        new Kind("minipad", 0.6, 0.7, 12, 1, 0.2, PASSIVE, Kind.SWAMPS, 8, 3, 6, "small/minipad_pink", "small/minipad_light_pink", "small/minipad_yellow").follow(16).xp(2).rule(SURFACE).cap(10).group(MobCategory.CREATURE).ice(Kind.Ice.MINIPAD);
        new Kind("sporeling", 0.6, 0.85, 16, 3, 0.2, NEUTRAL, List.of(MUSHROOM_FIELDS, SWAMP, DARK_FOREST, LUSH_CAVES, NETHER_WASTES, WARPED_FOREST, CRIMSON_FOREST), 10, 3, 5, "small/sporeling_red", "small/sporeling_brown", "small/sporeling_red_nether", "small/sporeling_brown_nether", "small/sporeling_warped", "small/sporeling_crimson").follow(35).xp(3).rule(GROUND).cap(8).fireImmune().group(MobCategory.CREATURE).ice(Kind.Ice.SPORELING);
        new Kind("glacier_yeti", 1.55, 2.05, 120, 16, 0.3, NEUTRAL, List.of(SNOWY_PLAINS, ICE_SPIKES, SNOWY_TAIGA, SNOWY_SLOPES, FROZEN_PEAKS), 1, 2, 3, "small/yeti").knockback(0.7).follow(24).xp(8).rule(OPEN).cap(3).immune(DamageTypes.FREEZE).group(MobCategory.CREATURE).ice(Kind.Ice.GLACIER_YETI);
        // os cinco ofícios têm a mesma pele; o que muda é o corpo. Só nasce nas vilas dele
        new Kind("ribbit", 0.5, 0.75, 15, 1, 0.125, PASSIVE, Kind.NONE, 0, 1, 1, "small/ribbit", "small/ribbit", "small/ribbit", "small/ribbit", "small/ribbit").weights(4, 2, 2, 2, 1).follow(16).xp(2).persistent().group(MobCategory.CREATURE).ice(Kind.Ice.RIBBIT);
        new Kind("snuffle", 1.2, 1.2, 20, 2, 0.2, PASSIVE, List.of(SNOWY_PLAINS, ICE_SPIKES), 8, 4, 4, "small/snuffle_default").follow(16).xp(2).rule(OPEN).cap(8).immune(DamageTypes.FREEZE).group(MobCategory.CREATURE).ice(Kind.Ice.SNUFFLE);
        new Kind("meadow_pixie", 0.7, 0.7, 2, 1, 0.3, PASSIVE, List.of(FLOWER_FOREST, BIRCH_FOREST, OLD_GROWTH_BIRCH_FOREST, MEADOW, CHERRY_GROVE), 10, 1, 3, "small/pixie_pink", "small/pixie_blue", "small/pixie_purple").follow(16).xp(1).rule(SURFACE).cap(8).flies().group(MobCategory.AMBIENT).ice(Kind.Ice.MEADOW_PIXIE);
        new Kind("bee_guard", 0.6, 0.8, 4, 6, 0.3, NEUTRAL, List.of(FLOWER_FOREST, MEADOW), 1, 1, 1, "small/bee_guard").follow(16).xp(1).rule(OPEN).chance(0.5F).cap(2).flies().immune(DamageTypes.CACTUS).group(MobCategory.CREATURE).ice(Kind.Ice.BEE_GUARD);
        new Kind("tamed_bee", 0.6, 0.8, 4, 6, 0.3, PASSIVE, Kind.NONE, 0, 1, 1, "small/tamed_bee").follow(16).xp(1).flies().persistent().immune(DamageTypes.CACTUS).group(MobCategory.CREATURE).ice(Kind.Ice.TAMED_BEE);
        // ---- Exotic Birds (as fênix), Spider Overhaul e Realistic Spider (fatia 30). As fênix só vêm dos ninhos e dos ovos
        new Kind("fire_phoenix", 1.5, 1.5, 50, 1, 0.25, PASSIVE, Kind.NONE, 0, 1, 1, "brood/fire_phoenix").follow(16).xp(5).persistent().fireImmune().group(MobCategory.CREATURE).ice(Kind.Ice.FIRE_PHOENIX);
        new Kind("cloud_phoenix", 1.5, 1.5, 50, 1, 0.25, PASSIVE, Kind.NONE, 0, 1, 1, "brood/cloud_phoenix").follow(16).xp(5).persistent().group(MobCategory.CREATURE).ice(Kind.Ice.CLOUD_PHOENIX);
        new Kind("desert_phoenix", 1.5, 1.5, 50, 1, 0.25, PASSIVE, Kind.NONE, 0, 1, 1, "brood/desert_phoenix").follow(16).xp(5).persistent().fireImmune().group(MobCategory.CREATURE).ice(Kind.Ice.DESERT_PHOENIX);
        new Kind("ender_phoenix", 1.5, 1.5, 50, 1, 0.25, PASSIVE, Kind.NONE, 0, 1, 1, "brood/ender_phoenix").follow(16).xp(5).persistent().group(MobCategory.CREATURE).ice(Kind.Ice.ENDER_PHOENIX);
        new Kind("nether_phoenix", 1.5, 1.5, 50, 1, 0.25, PASSIVE, Kind.NONE, 0, 1, 1, "brood/nether_phoenix").follow(16).xp(5).persistent().fireImmune().group(MobCategory.CREATURE).ice(Kind.Ice.NETHER_PHOENIX);
        new Kind("skeleton_phoenix", 1.5, 1.5, 50, 1, 0.25, PASSIVE, Kind.NONE, 0, 1, 1, "brood/skeleton_phoenix").follow(16).xp(5).persistent().fireImmune().group(MobCategory.CREATURE).ice(Kind.Ice.SKELETON_PHOENIX);
        new Kind("snowy_phoenix", 1.5, 1.5, 50, 1, 0.25, PASSIVE, Kind.NONE, 0, 1, 1, "brood/snowy_phoenix").follow(16).xp(5).persistent().immune(DamageTypes.FREEZE).group(MobCategory.CREATURE).ice(Kind.Ice.SNOWY_PHOENIX);
        new Kind("twilight_phoenix", 1.5, 1.5, 50, 1, 0.25, PASSIVE, Kind.NONE, 0, 1, 1, "brood/twilight_phoenix").follow(16).xp(5).persistent().group(MobCategory.CREATURE).ice(Kind.Ice.TWILIGHT_PHOENIX);
        new Kind("water_phoenix", 1.5, 1.5, 50, 1, 0.25, PASSIVE, Kind.NONE, 0, 1, 1, "brood/water_phoenix").follow(16).xp(5).persistent().group(MobCategory.CREATURE).ice(Kind.Ice.WATER_PHOENIX);
        // o original deixa as aranhas do jogo saírem; aqui elas ficam, e as de cada lugar nascem no meio delas com peso menor
        new Kind("cavern_spider", 1.4, 0.9, 18, 2.5, 0.28, HOSTILE, Kind.join(Kind.OVERWORLD, List.of(LUSH_CAVES, DRIPSTONE_CAVES)), 25, 1, 2, "brood/cavern_spider_amethyst", "brood/cavern_spider_emerald", "brood/cavern_spider_diamond").follow(16).xp(5).rule(DARK).maxY(62).cap(6).ice(Kind.Ice.CAVERN_SPIDER);
        new Kind("desert_spider", 1.4, 0.9, 16, 2, 0.35, HOSTILE, Kind.DESERTS, 50, 1, 3, "brood/desert_spider").follow(16).xp(5).rule(DARK).minY(60).cap(6).immune(DamageTypes.CACTUS).ice(Kind.Ice.DESERT_SPIDER);
        new Kind("ice_spider", 1.4, 0.9, 18, 2, 0.28, HOSTILE, Kind.SNOWY, 50, 1, 3, "brood/ice_spider").follow(16).xp(5).rule(DARK).minY(60).cap(6).immune(DamageTypes.FREEZE).ice(Kind.Ice.ICE_SPIDER);
        new Kind("jungle_spider", 1.4, 0.9, 16, 2, 0.32, HOSTILE, Kind.JUNGLES, 50, 1, 2, "brood/jungle_spider").follow(16).xp(5).rule(DARK).minY(60).cap(6).ice(Kind.Ice.JUNGLE_SPIDER);
        new Kind("mushroom_spider", 1.4, 0.9, 14, 1, 0.25, NEUTRAL, List.of(MUSHROOM_FIELDS), 4, 1, 3, "brood/mushroom_spider").follow(16).xp(3).rule(SURFACE).cap(6).group(MobCategory.CREATURE).ice(Kind.Ice.MUSHROOM_SPIDER);
        new Kind("spider_crab", 1.4, 0.9, 28, 5, 0.24, HOSTILE, Kind.OCEANS, 4, 1, 2, "brood/spider_crab").knockback(0.3).follow(32).xp(5).rule(WATER).cap(4).ice(Kind.Ice.SPIDER_CRAB);
        new Kind("sculk_spider", 1.4, 0.9, 20, 3, 0.3, HOSTILE, List.of(DEEP_DARK), 40, 1, 1, "brood/sculk_spider").follow(24).xp(8).rule(DARK).cap(4).ice(Kind.Ice.SCULK_SPIDER);
        new Kind("taiga_spider", 1.4, 0.9, 14, 2, 0.32, HOSTILE, Kind.TAIGAS, 40, 2, 4, "brood/taiga_spider").follow(16).xp(5).rule(DARK).minY(60).cap(8).ice(Kind.Ice.TAIGA_SPIDER);
        new Kind("birch_spider", 1.12, 0.72, 12, 2, 0.28, HOSTILE, List.of(BIRCH_FOREST, OLD_GROWTH_BIRCH_FOREST), 40, 1, 2, "brood/birch_spider").follow(16).xp(4).rule(DARK).minY(60).cap(6).ice(Kind.Ice.BIRCH_SPIDER);
        new Kind("savanna_spider", 1.4, 0.9, 16, 2, 0.38, HOSTILE, List.of(SAVANNA, SAVANNA_PLATEAU, WINDSWEPT_SAVANNA), 40, 1, 2, "brood/savanna_spider").follow(16).xp(5).rule(DARK).minY(60).cap(6).ice(Kind.Ice.SAVANNA_SPIDER);
        new Kind("swamp_spider", 0.7, 0.5, 12, 2, 0.28, HOSTILE, Kind.SWAMPS, 40, 1, 2, "brood/swamp_spider").follow(16).xp(4).rule(DARK).minY(55).cap(6).ice(Kind.Ice.SWAMP_SPIDER);
        new Kind("realistic_spider", 1.7, 0.95, 32, 5, 0.3, HOSTILE, Kind.WOODS, 6, 1, 1, "brood/realistic_spider").knockback(0.4).follow(24).xp(12).rule(DARK).cap(1).ice(Kind.Ice.REALISTIC_SPIDER);

        // ---- Enderman Overhaul (fatias 31 e 32): os números de vida, dano e fala são os do original; os endermen do jogo continuam nascendo ao lado deles
        new Kind("badlands_enderman", 0.6, 3, 40, 8, 0.216, HOSTILE, List.of(BADLANDS, ERODED_BADLANDS, WOODED_BADLANDS), 10, 1, 4, "rift/badlands_enderman").follow(64).xp(5).cap(4).glows("rift/badlands_enderman").ice(Kind.Ice.BADLANDS_ENDERMAN);
        new Kind("cave_enderman", 0.6, 2.6, 40, 6, 0.2187, HOSTILE, Kind.join(Kind.OVERWORLD, List.of(DRIPSTONE_CAVES, LUSH_CAVES)), 2, 1, 1, "rift/cave_enderman").follow(24).xp(5).chance(0.5F).cap(3).glows("rift/cave_enderman").ice(Kind.Ice.CAVE_ENDERMAN);
        new Kind("coral_enderman", 0.6, 2, 30, 6, 0.13, HOSTILE, List.of(WARM_OCEAN), 5, 1, 2, "rift/coral_enderman").follow(64).xp(6).rule(WATER).chance(0.025F).cap(4).glows("rift/coral_enderman").ice(Kind.Ice.CORAL_ENDERMAN);
        new Kind("crimson_forest_enderman", 0.6, 3.1, 30, 8, 0.216, HOSTILE, Kind.CRIMSON, 2, 1, 2, "rift/crimson_forest_enderman").follow(32).xp(5).fireImmune().cap(4).glows("rift/crimson_forest_enderman").ice(Kind.Ice.CRIMSON_FOREST_ENDERMAN);
        new Kind("dark_oak_enderman", 0.7, 3.5, 50, 8, 0.243, HOSTILE, List.of(DARK_FOREST), 10, 1, 4, "rift/dark_oak_enderman").knockback(0.5).follow(64).xp(5).cap(4).glows("rift/dark_oak_enderman").ice(Kind.Ice.DARK_OAK_ENDERMAN);
        new Kind("desert_enderman", 0.6, 3.1, 40, 6, 0.225, HOSTILE, List.of(DESERT), 10, 1, 4, "rift/desert_enderman").follow(64).xp(5).cap(4).glows("rift/desert_enderman").ice(Kind.Ice.DESERT_ENDERMAN);
        new Kind("end_enderman", 0.6, 2.5, 40, 10, 0.38, HOSTILE, Kind.join(Kind.END, List.of(THE_END)), 2, 1, 2, "rift/end_enderman").knockback(0.5).follow(16).xp(8).fireImmune().cap(4).glows("rift/end_enderman").ice(Kind.Ice.END_ENDERMAN);
        new Kind("end_islands_enderman", 0.6, 4.4, 80, 10, 0.21, HOSTILE, Kind.END, 1, 1, 1, "rift/end_islands_enderman").follow(32).xp(42).fireImmune().chance(0.05F).cap(1).glows("rift/end_islands_enderman").ice(Kind.Ice.END_ISLANDS_ENDERMAN);
        new Kind("flower_fields_enderman", 0.5, 1.5, 20, 1, 0.24, PASSIVE, List.of(SUNFLOWER_PLAINS, MEADOW, CHERRY_GROVE, FLOWER_FOREST), 5, 1, 4, "rift/flower_fields_enderman").follow(64).xp(3).cap(6).glows("rift/flower_fields_enderman").ice(Kind.Ice.FLOWER_FIELDS_ENDERMAN);
        new Kind("ice_spikes_enderman", 0.6, 3.9, 60, 8, 0.216, HOSTILE, List.of(ICE_SPIKES), 10, 1, 4, "rift/ice_spikes_enderman").knockback(0.5).follow(64).xp(12).cap(4).glows("rift/ice_spikes_enderman").ice(Kind.Ice.ICE_SPIKES_ENDERMAN);
        new Kind("mushroom_fields_enderman", 0.6, 2.6, 40, 1, 0.1944, PASSIVE, List.of(MUSHROOM_FIELDS), 1, 1, 2, "rift/mushroom_fields_enderman").follow(64).xp(5).rule(SURFACE).cap(4).ice(Kind.Ice.MUSHROOM_FIELDS_ENDERMAN);
        new Kind("nether_wastes_enderman", 0.6, 2.9, 40, 7, 0.216, HOSTILE, List.of(NETHER_WASTES), 1, 2, 4, "rift/nether_wastes_enderman").follow(64).xp(6).fireImmune().cap(4).glows("rift/nether_wastes_enderman").ice(Kind.Ice.NETHER_WASTES_ENDERMAN);
        new Kind("savanna_enderman", 0.6, 2.8, 40, 7, 0.1944, HOSTILE, List.of(SAVANNA, SAVANNA_PLATEAU, WINDSWEPT_SAVANNA), 10, 1, 4, "rift/savanna_enderman").follow(32).xp(5).cap(4).glows("rift/savanna_enderman").ice(Kind.Ice.SAVANNA_ENDERMAN);
        new Kind("snowy_enderman", 0.6, 2.8, 35, 6, 0.1944, HOSTILE, List.of(SNOWY_PLAINS, SNOWY_TAIGA, SNOWY_SLOPES, SNOWY_BEACH, GROVE, FROZEN_RIVER, FROZEN_PEAKS, JAGGED_PEAKS), 10, 1, 2, "rift/snowy_enderman").follow(42).xp(8).cap(4).glows("rift/snowy_enderman").ice(Kind.Ice.SNOWY_ENDERMAN);
        new Kind("soulsand_valley_enderman", 0.6, 2.5, 30, 10, 0.35, HOSTILE, Kind.SOUL, 2, 1, 2, "rift/soulsand_valley_enderman").knockback(0.5).follow(16).xp(8).fireImmune().cap(4).glows("rift/soulsand_valley_enderman").ice(Kind.Ice.SOULSAND_VALLEY_ENDERMAN);
        new Kind("swamp_enderman", 0.6, 3.8, 50, 7, 0.216, HOSTILE, Kind.SWAMPS, 10, 1, 4, "rift/swamp_enderman").follow(32).xp(8).cap(4).glows("rift/swamp_enderman").ice(Kind.Ice.SWAMP_ENDERMAN);
        new Kind("warped_forest_enderman", 0.8, 2.4, 50, 6, 0.2475, HOSTILE, Kind.WARPED, 1, 1, 4, "rift/warped_forest_enderman").knockback(0.5).follow(32).xp(8).fireImmune().cap(4).glows("rift/warped_forest_enderman").ice(Kind.Ice.WARPED_FOREST_ENDERMAN);
        new Kind("windswept_hills_enderman", 0.6, 4.1, 50, 8, 0.2025, HOSTILE, List.of(WINDSWEPT_HILLS), 10, 1, 4, "rift/windswept_hills_enderman").knockback(0.5).follow(128).xp(16).cap(4).glows("rift/windswept_hills_enderman").ice(Kind.Ice.WINDSWEPT_HILLS_ENDERMAN);
        // os mascotes só saem da pérola antiga; o escaravelho e o espírito, de dentro de outro enderman
        new Kind("pet_enderman", 0.8, 2.8, 40, 7, 0.27, PASSIVE, Kind.NONE, 0, 1, 1, "rift/pet_enderman").follow(64).xp(5).persistent().glows("rift/pet_enderman").ice(Kind.Ice.PET_ENDERMAN);
        new Kind("hammerhead_pet_enderman", 1, 2.6, 50, 6, 0.24, PASSIVE, Kind.NONE, 0, 1, 1, "rift/hammerhead_pet_enderman").follow(64).xp(5).persistent().glows("rift/hammerhead_pet_enderman").ice(Kind.Ice.HAMMERHEAD_PET_ENDERMAN);
        new Kind("axolotl_pet_enderman", 0.8, 2.7, 30, 8, 0.3, PASSIVE, Kind.NONE, 0, 1, 1, "rift/axolotl_pet_enderman").follow(64).xp(5).persistent().glows("rift/axolotl_pet_enderman").ice(Kind.Ice.AXOLOTL_PET_ENDERMAN);
        new Kind("scarab", 0.3, 0.5, 4, 2, 0.25, HOSTILE, Kind.NONE, 0, 1, 1, "rift/scarab").follow(16).xp(3).ice(Kind.Ice.SCARAB);
        new Kind("spirit", 0.3, 0.3, 2, 2, 0.25, HOSTILE, Kind.NONE, 0, 1, 1, "rift/spirit").follow(16).xp(3).fireImmune().flies().glows("rift/spirit").ice(Kind.Ice.SPIRIT);

        // ---- Primitive Mobs (fatias 17 e 18): cada espécie tem a sua classe. Os pesos do MultiMob eram de uma lista só dele;
        // aqui, somados aos monstros do jogo, valem um quarto
        new Kind("trollager", 2.25, 3.0, 50, 8, 0.23, HOSTILE, Kind.OVERWORLD, 7, 1, 1, "prim/troll").knockback(1).follow(40).xp(5).rule(UNLIT).maxY(200).prim(Kind.Prim.TROLLAGER);
        new Kind("primitive_goblin", 0.6, 1.95, 20, 3, 0.23, HOSTILE, Kind.OVERWORLD, 12, 3, 3, "prim/goblin").follow(35).xp(5).prim(Kind.Prim.GOBLIN);
        new Kind("harpy", 0.8, 1.0, 20, 3, 0.2, HOSTILE, Kind.OVERWORLD, 25, 1, 3, "prim/harpy").xp(5).rule(OPEN).minY(100).flies().prim(Kind.Prim.HARPY);
        new Kind("brain_slime", 0.52, 0.52, 1, 1, 0.3, HOSTILE, Kind.SHORES, 20, 1, 2, "prim/brain_slime").rule(GROUND).prim(Kind.Prim.BRAIN_SLIME);
        new Kind("treasure_slime", 0.52, 0.52, 1, 1, 0.3, HOSTILE, Kind.OVERWORLD, 5, 1, 1, "prim/treasure_slime").chance(0.5F).prim(Kind.Prim.TREASURE_SLIME);
        new Kind("flame_spewer", 1.0, 1.25, 20, 6, 0.23, HOSTILE, Kind.join(Kind.OVERWORLD, Kind.NETHER), 25, 1, 1, "prim/flame_spewer").follow(48).xp(5).rule(LAVA).maxY(63).fireImmune().prim(Kind.Prim.FLAME_SPEWER);
        new Kind("haunted_tool", 0.6, 1.0, 20, 2, 0.25, HOSTILE, Kind.OVERWORLD, 17, 1, 1, "prim/haunted_tool").follow(40).xp(5).prim(Kind.Prim.HAUNTED_TOOL);
        new Kind("bewitched_tome", 0.5, 1.0, 20, 2, 0.23, HOSTILE, Kind.OVERWORLD, 10, 1, 1, "prim/bewitched_tome").follow(40).xp(5).maxY(44).prim(Kind.Prim.TOME);
        new Kind("lily_lurker", 0.5, 0.5, 20, 4, 1.0, HOSTILE, Kind.SWAMPS, 25, 1, 1, "prim/lily_lurker").follow(30).xp(5).rule(WATER).swims().prim(Kind.Prim.LILY_LURKER);
        // só sai dos baús marcados (world/MimicChests)
        new Kind("primitive_mimic", 0.9, 0.9, 40, 7, 0.4, HOSTILE, Kind.NONE, 0, 1, 1, "prim/mimic").armor(10).knockback(0.8).follow(40).xp(5).prim(Kind.Prim.MIMIC);
        new Kind("blazing_juggernaut", 0.6, 1.95, 20, 5, 0.23, HOSTILE, Kind.NETHER, 3, 1, 1, "prim/blazing_juggernaut").follow(48).xp(10).rule(GROUND).fireImmune().prim(Kind.Prim.JUGGERNAUT);
        new Kind("void_eye", 0.6, 0.6, 15, 5, 0.3, HOSTILE, Kind.join(Kind.OVERWORLD, Kind.END), 3, 1, 1, "prim/void_eye").follow(30).xp(5).maxY(20).flies().prim(Kind.Prim.VOID_EYE);
        new Kind("mother_spider", 1.4, 0.9, 30, 4, 0.3, HOSTILE, Kind.OVERWORLD, 10, 1, 1, "prim/mother_spider").xp(5).prim(Kind.Prim.MOTHER_SPIDER);
        // nasce com a mãe ou do ovo atirado
        new Kind("baby_spider", 0.5, 0.3, 8, 2, 0.3, NEUTRAL, Kind.NONE, 0, 1, 1, "prim/baby_spider").xp(1).prim(Kind.Prim.BABY_SPIDER);
        new Kind("rocket_creeper", 0.6, 1.7, 20, 2, 0.35, HOSTILE, Kind.OVERWORLD, 12, 1, 1, "prim/rocket_creeper").xp(5).minY(50).prim(Kind.Prim.ROCKET_CREEPER);
        new Kind("festive_creeper", 0.6, 1.7, 20, 2, 0.35, HOSTILE, Kind.join(Kind.OVERWORLD, Kind.NETHER), 3, 1, 1, "prim/festive_creeper").xp(5).fireImmune().prim(Kind.Prim.FESTIVE_CREEPER);
        new Kind("support_creeper", 0.6, 1.7, 20, 2, 0.25, HOSTILE, Kind.OVERWORLD, 7, 1, 1, "prim/support_creeper").xp(5).prim(Kind.Prim.SUPPORT_CREEPER);
        new Kind("skeleton_warrior", 0.6, 1.99, 25, 2, 0.25, HOSTILE, Kind.OVERWORLD, 25, 3, 3, "prim/skeleton_warrior").xp(5).burnsInSun().prim(Kind.Prim.SKELETON_WARRIOR);
        // assustado, some se ninguém o achar; por isso conta com os bichos de ambiente, e não com os animais
        new Kind("lost_miner", 0.6, 1.95, 20, 0, 0.5, PASSIVE, Kind.OVERWORLD, 1, 1, 1, "prim/lost_miner").group(net.minecraft.world.entity.MobCategory.AMBIENT).rule(CAVE).minY(20).maxY(50).chance(0.2F).prim(Kind.Prim.LOST_MINER);
        new Kind("traveling_merchant", 0.6, 1.95, 20, 0, 0.5, PASSIVE, Kind.OVERWORLD, 6, 1, 1, "prim/traveling_merchant").rule(OPEN).minY(21).chance(1.0F / 30.0F).prim(Kind.Prim.MERCHANT);
        new Kind("sheepman", 0.6, 1.95, 20, 0, 0.5, PASSIVE, Kind.NETHER, 10, 1, 2, "prim/sheepman").rule(GROUND).prim(Kind.Prim.SHEEPMAN);
        new Kind("filch_lizard", 0.6, 0.3, 8, 0, 0.25, PASSIVE, Kind.join(Kind.DESERTS, Kind.SHORES), 6, 1, 2, "prim/filch_lizard").tags(BiomeTags.IS_BADLANDS).rule(OPEN).prim(Kind.Prim.FILCH_LIZARD);
        new Kind("grovesprite", 0.5, 1.0, 20, 3, 0.23, NEUTRAL, Kind.FORESTS, 25, 1, 2, "prim/grove_log").follow(40).xp(3).rule(OPEN).prim(Kind.Prim.GROVE_SPRITE);

        // ---- Ghosts: nenhum ataca; fantasma e kodama só de noite
        new Kind("ghost", 0.6, 0.6, 20, 0, 0.3, PASSIVE, Kind.NONE, 5, 1, 2, "ghost")
                .tags(BiomeTags.IS_FOREST).rule(NIGHT).flies().fireImmune().glows("ghost")
                .pet(Kind.Pet.GHOST).immune(DamageTypes.IN_WALL).translucent(0.65F);
        // metade nasce com a planta na cabeça (só ela se enterra à noite)
        new Kind("small_ghost", 0.4, 0.4, 10, 0, 0.3, PASSIVE, List.of(FLOWER_FOREST), 4, 1, 2, "small_ghost", "small_ghost_plant")
                .tags(BiomeTags.IS_FOREST, ConventionalBiomeTags.IS_SWAMP).rule(GROUND).flies().fireImmune().glows("small_ghost", "small_ghost_plant")
                .pet(Kind.Pet.SMALL_GHOST).immune(DamageTypes.IN_WALL).translucent(0.65F);
        // 5 variantes com modelo e textura próprios; quem nasce tira entre a 2 e a 5 pela posição e a semente do mundo (a 1
        // só aparece sem sorteio); povoa as florestas na geração do mundo e depois só nasce de noite
        new Kind("kodama", 0.4, 0.8, 6, 0, 0.24, PASSIVE, List.of(OLD_GROWTH_SPRUCE_TAIGA), 25, 1, 3, "kodama_1", "kodama_2", "kodama_3", "kodama_4", "kodama_5")
                .weights(0, 1, 1, 1, 1).tags(BiomeTags.IS_FOREST).rule(NIGHT).atGeneration().pet(Kind.Pet.KODAMA);

        // ---- Gnyfty Gnomes: nunca nascem soltos; vêm da estátua que aparece nas plantações das aldeias (block/GnomeStatue).
        // Falam com a voz do aldeão uma oitava acima e afundam na água.
        new Kind("warrior_gnome", 0.6, 1.4, 30, 5, 0.28, NEUTRAL, Kind.NONE, 0, 1, 1, "warrior_gnome").follow(24)
                .pet(Kind.Pet.WARRIOR_GNOME).voice(2.0F).sounds(SoundEvents.VILLAGER_AMBIENT, SoundEvents.VILLAGER_HURT, SoundEvents.VILLAGER_DEATH);
        new Kind("archer_gnome", 0.6, 1.4, 18, 0, 0.26, NEUTRAL, Kind.NONE, 0, 1, 1, "archer_gnome").follow(24)
                .pet(Kind.Pet.ARCHER_GNOME).shows(net.minecraft.world.item.Items.BOW).voice(2.0F).sounds(SoundEvents.VILLAGER_AMBIENT, SoundEvents.VILLAGER_HURT, SoundEvents.VILLAGER_DEATH);
        new Kind("healing_gnome", 0.6, 1.4, 24, 0, 0.24, PASSIVE, Kind.NONE, 0, 1, 1, "healing_gnome").follow(24)
                .pet(Kind.Pet.HEALING_GNOME).voice(2.0F).sounds(SoundEvents.VILLAGER_AMBIENT, SoundEvents.VILLAGER_HURT, SoundEvents.VILLAGER_DEATH);

        // ---- Mythic Mounts: montarias (cavalo no original), sem saque. Velocidade: a mínima do sorteio do original (0,225; a archelon 0,15); quem nasce sorteia.
        // Os pesos altos do original vinham com chance, frequência por chunk e teto global; aqui viram peso menor + teto.
        new Kind("griffon", 1.4375, 2.3125, 35, 7, 0.225, NEUTRAL, List.of(WINDSWEPT_HILLS, WINDSWEPT_GRAVELLY_HILLS, WINDSWEPT_FOREST, SNOWY_SLOPES, JAGGED_PEAKS), 10, 1, 1,
                "griffon_1", "griffon_2", "griffon_3", "griffon_4", "griffon_5", "griffon_6")
                .knockback(1).rule(SURFACE).minY(100).chance(0.7F).flies();
        new Kind("dragon", 3.625, 3.6875, 40, 10, 0.225, HOSTILE, Kind.NONE, 5, 1, 1, "dragon_1", "dragon_2", "dragon_3", "dragon_4", "dragon_5", "dragon_6", "dragon_7")
                .tags(BiomeTags.IS_OVERWORLD).knockback(1).rule(CAVE).chance(0.1F).cap(1).flies().fireImmune();
        new Kind("firebird", 1.5, 1.375, 20, 3, 0.225, NEUTRAL, Kind.NONE, 1, 1, 1, "firebird_1", "firebird_2", "firebird_3", "firebird_4")
                .tags(BiomeTags.IS_OVERWORLD).weights(5, 5, 5, 1).knockback(1).rule(VILLAGE).minY(60).chance(0.02F).cap(1).flies().fireImmune();
        // anda, não voa; foge do jogador
        new Kind("courier_bird", 1.0, 1.5, 20, 4, 0.225, NEUTRAL, List.of(JUNGLE, SPARSE_JUNGLE, BAMBOO_JUNGLE), 12, 2, 4,
                "courier_bird_1", "courier_bird_2", "courier_bird_3", "courier_bird_4", "courier_bird_5", "courier_bird_6", "courier_bird_7")
                .knockback(0.5).rule(SURFACE);
        new Kind("nether_bat", 2.0, 1.75, 25, 4, 0.225, HOSTILE, List.of(CRIMSON_FOREST, WARPED_FOREST), 5, 1, 1, "nether_bat_1", "nether_bat_2", "nether_bat_3")
                .knockback(0.5).rule(GROUND).cap(4).flies().fireImmune();
        new Kind("giant_moth", 2.0, 1.125, 10, 2, 0.225, PASSIVE, List.of(DARK_FOREST), 10, 1, 1, "giant_moth_1", "giant_moth_2", "giant_moth_3", "giant_moth_4", "giant_moth_5")
                .rule(SURFACE).chance(0.7F).flies();
        new Kind("colelytra", 2.0, 1.8125, 14, 2, 0.225, PASSIVE, List.of(MUSHROOM_FIELDS), 10, 3, 3, "colelytra_1", "colelytra_2", "colelytra_3", "colelytra_4")
                .knockback(1).rule(SURFACE).flies();
        new Kind("nightmare", 1.75, 2.25, 35, 5, 0.225, HOSTILE, List.of(BASALT_DELTAS, SOUL_SAND_VALLEY), 10, 2, 3,
                "nightmare_1", "nightmare_2", "nightmare_3", "nightmare_4", "nightmare_5", "nightmare_6")
                .weights(5, 5, 1, 1, 5, 1).knockback(1).rule(GROUND).chance(0.25F).cap(5).fireImmune();
        new Kind("dire_wolf", 1.25, 2.6875, 30, 7, 0.225, NEUTRAL, Kind.NONE, 10, 2, 4, "dire_wolf_1", "dire_wolf_2", "dire_wolf_3", "dire_wolf_4")
                .tags(ConventionalBiomeTags.IS_OLD_GROWTH).knockback(1).rule(SURFACE);
        new Kind("acencia", 1.75, 2.1875, 28, 10, 0.225, NEUTRAL, List.of(GROVE, SNOWY_TAIGA), 10, 2, 3, "acencia_1", "acencia_2", "acencia_3", "acencia_4", "acencia_5")
                .knockback(1).rule(SURFACE);
        new Kind("riding_lizard", 1.0, 1.75, 20, 3, 0.225, HOSTILE, List.of(DESERT), 1, 2, 3, "riding_lizard_1", "riding_lizard_2", "riding_lizard_3", "riding_lizard_4")
                .knockback(0.5).rule(SURFACE).chance(0.5F).cap(3);
        // foge quando apanha; nasce em caverna, no grupo dos monstros
        new Kind("ground_lizard", 2.375, 1.75, 35, 4, 0.225, PASSIVE, Kind.NONE, 5, 1, 1, "ground_lizard_1", "ground_lizard_2", "ground_lizard_3")
                .tags(BiomeTags.IS_OVERWORLD).group(MobCategory.MONSTER).knockback(1).rule(CAVE).minY(60).cap(1);
        new Kind("nudibranch", 1.5625, 1.6875, 25, 3, 0.225, NEUTRAL, List.of(WARM_OCEAN), 20, 2, 4, "nudibranch_1", "nudibranch_2", "nudibranch_3", "nudibranch_4", "nudibranch_5")
                .knockback(1).swims();
        new Kind("archelon", 3.9375, 3.4375, 60, 6, 0.15, NEUTRAL, List.of(DEEP_LUKEWARM_OCEAN), 1, 1, 1, "archelon_1", "archelon_2", "archelon_3", "archelon_4")
                .weights(14, 4, 1, 1).knockback(1).chance(0.1F).cap(2).swims();

        mounts();

        // os monstros do original, que os golens caçam
        for (Kind kind : Kind.all()) {
            kind.enemy = kind.brain == Kind.Brain.LUMINOUS || kind.brain == Kind.Brain.MCREATOR || kind.brain == Kind.Brain.UNDEAD || kind.id.equals("creepling");
        }
    }

    // ---- grupos de itens da configuração do Mythic Mounts (itemGroups e itemGroupCategories)
    private static final Item[] FLOWERS = {Items.SUGAR, Items.DANDELION, Items.POPPY, Items.BLUE_ORCHID, Items.ALLIUM, Items.AZURE_BLUET, Items.RED_TULIP,
            Items.ORANGE_TULIP, Items.WHITE_TULIP, Items.PINK_TULIP, Items.OXEYE_DAISY, Items.CORNFLOWER, Items.LILY_OF_THE_VALLEY, Items.LILAC, Items.ROSE_BUSH,
            Items.PEONY, Items.FLOWERING_AZALEA_LEAVES};
    private static final Item[] MUSHROOMS = {Items.BROWN_MUSHROOM, Items.RED_MUSHROOM, Items.CRIMSON_FUNGUS, Items.WARPED_FUNGUS};
    // cave_vines não tem item no jogo: as bagas brilhantes são o item da trepadeira
    private static final Item[] ROOTS = {Items.GLOW_BERRIES, Items.VINE, Items.HANGING_ROOTS, Items.GLOW_LICHEN, Items.CRIMSON_ROOTS, Items.WARPED_ROOTS,
            Items.NETHER_WART, Items.CACTUS};
    private static final Item[] VEGETABLES = {Items.POTATO, Items.CARROT, Items.BEETROOT};
    private static final Item[] FRUITS = {Items.SWEET_BERRIES, Items.MELON_SLICE, Items.APPLE, Items.GLOW_BERRIES};
    // tall_seagrass também não tem item
    private static final Item[] SEAWEED = {Items.SEAGRASS, Items.KELP};
    private static final Item[] FISH = {Items.SALMON, Items.COD, Items.TROPICAL_FISH, Items.PUFFERFISH};
    private static final Item[] MEATS = {Items.RABBIT, Items.CHICKEN, Items.MUTTON, Items.BEEF, Items.PORKCHOP, Items.EGG};
    private static final Item[] SCAVENGE = {Items.EGG, Items.ROTTEN_FLESH, Items.SPIDER_EYE};

    private static final String[] HAIR = {"black", "blond", "red", "white"};

    /** As texturas dos anões: 4 rostos por 4 roupas por 4 cabelos no aldeão (e os 4 de nome próprio), 4 rostos por 4 cabelos nos outros. */
    private static String[] dwarfs(String who) {
        java.util.List<String> names = new java.util.ArrayList<>();
        for (int face = 1; face <= 4; face++) {
            for (int clothes = 1; clothes <= (who.equals("villager") ? 4 : 1); clothes++) {
                for (String hair : HAIR) names.add("dwarf/" + who + "_" + face + (who.equals("villager") ? "_" + clothes : "") + "_" + hair);
            }
        }
        if (who.equals("villager")) for (String name : java.util.List.of("wario", "sir_color", "lubo", "fuze")) names.add("dwarf/villager_" + name);
        return names.toArray(String[]::new);
    }

    /** Os quatro de nome próprio não são sorteados. */
    private static int[] dwarfWeights() {
        int[] weights = new int[68];
        java.util.Arrays.fill(weights, 0, 64, 1);
        return weights;
    }

    private static Predicate<ItemStack> items(Item[]... groups) {
        Set<Item> set = new HashSet<>();
        for (Item[] group : groups) set.addAll(List.of(group));
        return stack -> set.contains(stack.getItem());
    }

    private static Predicate<ItemStack> items(Item... items) {
        return items(new Item[][] {items});
    }

    /**
     * O que cada montaria doma, reproduz e come, as presas, o pânico e o estilo, da configuração (v12) do original.
     * Comida: a lista {@code foodItems} de cada uma, com os grupos e as categorias abertos.
     */
    private static void mounts() {
        Kind.byId("griffon").mount(4, 0.10F, items(Items.RABBIT, Items.MUTTON), items(Items.RABBIT, Items.MUTTON), items(MEATS))
                .mountWith(m -> {
                    m.style = Kind.Mount.Style.FLY;
                    m.prey = List.of(EntityTypes.SHEEP, EntityTypes.RABBIT);
                    m.volume = 0.5F;
                });
        Kind.byId("dragon").mount(9, 0.05F, items(Items.GOLD_INGOT, Items.DIAMOND, Items.EMERALD),
                        items(Items.GOLDEN_CARROT, Items.GOLDEN_APPLE, Items.GLISTERING_MELON_SLICE), items(MEATS))
                .mountWith(m -> {
                    m.style = Kind.Mount.Style.FLY;
                    m.childScale = 0.3F;
                });
        Kind.byId("firebird").mount(3, 0.10F, items(Items.GOLDEN_APPLE), items(Items.GOLDEN_APPLE), items(Items.GOLDEN_APPLE))
                .mountWith(m -> {
                    m.style = Kind.Mount.Style.FLY;
                    m.bright = true;
                });
        Kind.byId("courier_bird").mount(3, 0.10F, items(Items.SWEET_BERRIES), items(Items.SWEET_BERRIES, Items.MELON_SLICE), items(FRUITS))
                .mountWith(m -> m.flees = true);
        Kind.byId("nether_bat").mount(3, 0.10F, items(Items.PORKCHOP), items(Items.PORKCHOP, Items.APPLE, Items.ROTTEN_FLESH),
                        items(SCAVENGE, VEGETABLES, FRUITS, MUSHROOMS))
                .mountWith(m -> m.style = Kind.Mount.Style.FLY);
        Kind.byId("giant_moth").mount(2, 0.10F, items(FLOWERS), items(Items.SUGAR, Items.MELON_SLICE, Items.GLISTERING_MELON_SLICE), items(FLOWERS, FRUITS))
                .mountWith(m -> {
                    m.style = Kind.Mount.Style.FLY;
                    m.battles = false;
                    m.seeks = List.of(Blocks.TORCH, Blocks.WALL_TORCH, Blocks.REDSTONE_TORCH, Blocks.REDSTONE_WALL_TORCH, Blocks.SOUL_TORCH, Blocks.SOUL_WALL_TORCH);
                });
        // a colelytra também reproduz com qualquer ingrediente de corante (no código dela)
        Kind.byId("colelytra").mount(5, 0.10F, items(FLOWERS, MUSHROOMS), items(MUSHROOMS), items(FLOWERS, MUSHROOMS))
                .mountWith(m -> {
                    m.style = Kind.Mount.Style.FLY;
                    m.battles = false;
                });
        Kind.byId("nightmare").mount(4, 0.03F, items(Items.BONE, Items.COAL, Items.CHARCOAL), items(Items.BLAZE_ROD, Items.FIRE_CHARGE),
                        items(MUSHROOMS, ROOTS, new Item[] {Items.BONE, Items.COAL, Items.CHARCOAL, Items.BLAZE_ROD, Items.FIRE_CHARGE}))
                .mountWith(m -> {
                    m.prey = List.of(EntityTypes.SKELETON, EntityTypes.WITHER_SKELETON);
                    m.healthDie = 6;
                    m.jumpFactor = 1.5;
                    m.childScale = 0.6F;
                    m.bright = true;
                });
        Kind.byId("dire_wolf").mount(4, 0.10F, items(Items.BONE), items(Items.RABBIT, Items.CHICKEN, Items.MUTTON, Items.BEEF, Items.PORKCHOP), items(MEATS))
                .mountWith(m -> {
                    m.prey = List.of(EntityTypes.SHEEP, EntityTypes.SKELETON);
                    m.childScale = 0.4F;
                });
        Kind.byId("acencia").mount(4, 0.10F, items(Items.MUTTON, Items.SALMON), items(Items.RABBIT, Items.CHICKEN, Items.MUTTON, Items.SALMON), items(MEATS))
                .mountWith(m -> {
                    m.style = Kind.Mount.Style.CLIMB;
                    m.prey = List.of(EntityTypes.RABBIT, EntityTypes.SHEEP, EntityTypes.GOAT, EntityTypes.CHICKEN);
                    m.healthDie = 6;
                    m.jumpFactor = 1.5;
                });
        Kind.byId("riding_lizard").mount(2, 0.10F, items(Items.RABBIT, Items.CHICKEN), items(Items.RABBIT, Items.CHICKEN, Items.PUMPKIN, Items.ROTTEN_FLESH),
                        items(SCAVENGE, VEGETABLES, FRUITS, MUSHROOMS))
                .mountWith(m -> m.prey = List.of(EntityTypes.RABBIT, EntityTypes.CHICKEN));
        Kind.byId("ground_lizard").mount(9, 0.10F, items(Items.MELON, Items.PUMPKIN, Items.HAY_BLOCK), items(Items.MELON, Items.PUMPKIN, Items.HAY_BLOCK),
                        items(VEGETABLES, FRUITS, MUSHROOMS))
                .mountWith(m -> {
                    m.battles = false;
                    m.volume = 0.5F;
                });
        Kind.byId("nudibranch").mount(3, 0.10F, items(Items.SEAGRASS), items(Items.KELP), items(SEAWEED))
                .mountWith(m -> {
                    m.style = Kind.Mount.Style.SWIM;
                    m.battles = false;
                });
        Kind.byId("archelon").mount(10, 0.10F, items(Items.COD, Items.SALMON), items(Items.COD, Items.SALMON), items(SEAWEED, FISH))
                .mountWith(m -> {
                    m.style = Kind.Mount.Style.SWIM;
                    m.prey = List.of(EntityTypes.SALMON);
                    m.battles = false;
                    m.configSpeed = 0.15;
                    m.landSpeed = 0.2F;
                    m.volume = 0.75F;
                });
    }
}
