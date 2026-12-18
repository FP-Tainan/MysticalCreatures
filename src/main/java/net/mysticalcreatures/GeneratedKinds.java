package net.mysticalcreatures;

import java.util.List;

/** Gerado por tools/port.js: não editar à mão. */
final class GeneratedKinds {
    static final List<String> SOUND_EVENTS = List.of("goblin.ambient", "goblin.hurt", "goblin.death", "goblin_raider.ambient", "goblin_raider.hurt", "goblin_raider.death", "goblin_runt.ambient", "goblin_runt.hurt", "goblin_runt.death", "goblin_brat.ambient", "goblin_brat.hurt", "goblin_brat.death", "goblin_whelp.ambient", "goblin_whelp.hurt", "goblin_whelp.death", "cave_goblin.hurt", "cave_goblin.death", "goblin_knight.ambient", "goblin_knight.hurt", "goblin_knight.death", "goblin_champion.ambient", "goblin_champion.hurt", "goblin_champion.death", "goblin_leader.ambient", "goblin_leader.hurt", "goblin_leader.death", "goblin_shaman.ambient", "goblin_shaman.hurt", "goblin_shaman.death", "goblin_blacksmith.ambient", "goblin_blacksmith.hurt", "goblin_blacksmith.death", "goblin_engineer.ambient", "goblin_engineer.hurt", "goblin_engineer.death", "goblin_wanderer.ambient", "goblin_wanderer.hurt", "goblin_wanderer.death", "grobot.ambient", "grobot.hurt", "grobot.death", "glitteron.ambient", "glitteron.death", "chubby_glitteron.ambient", "chubby_glitteron.death", "corpse_eater.ambient", "corpse_eater.hurt", "corpse_eater.death", "forest_mojo.ambient", "forest_mojo.hurt", "forest_mojo.death", "desert_mojo.ambient", "desert_mojo.hurt", "desert_mojo.death", "hound.ambient", "hound.hurt", "hound.death", "wisp.ambient", "wisp.death", "nether_wisp.ambient", "nether_wisp.death", "ender_wisp.ambient", "ender_wisp.death", "ghost.ambient", "ghost.hurt", "ghost.death", "small_ghost.ambient", "small_ghost.hurt", "small_ghost.death", "kodama.ambient", "mossy_kodama.ambient", "elder_kodama.ambient", "griffon.ambient", "griffon.hurt", "griffon.death", "dragon.ambient", "dragon.hurt", "dragon.death", "firebird.ambient", "firebird.hurt", "firebird.death", "courier_bird.ambient", "courier_bird.hurt", "courier_bird.death", "nether_bat.ambient", "nether_bat.hurt", "nether_bat.death", "giant_moth.ambient", "giant_moth.hurt", "giant_moth.death", "colelytra.ambient", "colelytra.hurt", "colelytra.death", "nightmare.ambient", "nightmare.hurt", "nightmare.death", "dire_wolf.ambient", "dire_wolf.hurt", "dire_wolf.death", "acencia.ambient", "acencia.hurt", "acencia.death", "riding_lizard.ambient", "riding_lizard.hurt", "riding_lizard.death", "ground_lizard.ambient", "ground_lizard.hurt", "ground_lizard.death", "nudibranch.ambient", "nudibranch.hurt", "nudibranch.death", "archelon.ambient", "archelon.hurt", "archelon.death");

    private GeneratedKinds() {}

    static void bootstrap() {
        new Kind("yeti", 1.1, 3, 56, 9, 0.25, Kind.Temper.HOSTILE, Kind.SNOWY, 4, 1, 1, "yeti");
        new Kind("arid_yeti", 1.1, 3, 56, 9, 0.25, Kind.Temper.HOSTILE, Kind.DESERTS, 3, 1, 1, "arid_yeti");
        new Kind("tree_ent", 1.1, 4, 72, 11, 0.25, Kind.Temper.NEUTRAL, Kind.FORESTS, 4, 1, 1, "tree_ent_1", "tree_ent_2");
        new Kind("gilded_ent", 1.1, 4, 72, 11, 0.25, Kind.Temper.NEUTRAL, Kind.DARK, 1, 1, 1, "gilded_ent");
        new Kind("mummy", 0.7, 2.1, 31, 5, 0.28, Kind.Temper.HOSTILE, Kind.DESERTS, 20, 1, 2, "mummy_1", "mummy_2", "mummy_3");
        new Kind("red_mummy", 0.7, 2.1, 31, 5, 0.28, Kind.Temper.HOSTILE, Kind.DESERTS, 6, 1, 1, "red_mummy_1", "red_mummy_2", "red_mummy_3", "red_mummy_4");
        new Kind("bone_stalker", 2.2, 3.1, 105, 16, 0.22, Kind.Temper.HOSTILE, Kind.DARK, 20, 1, 1, "bone_stalker");
        new Kind("bogged_bone_stalker", 2.2, 3.1, 105, 16, 0.22, Kind.Temper.HOSTILE, Kind.SWAMPS, 20, 1, 1, "bogged_bone_stalker");
        new Kind("ember", 0.5, 0.7, 15, 3, 0.28, Kind.Temper.HOSTILE, Kind.NETHER, 15, 1, 3, "ember").fireImmune();
        new Kind("soul_ember", 0.5, 0.7, 15, 3, 0.28, Kind.Temper.HOSTILE, Kind.SOUL, 15, 1, 3, "soul_ember").fireImmune();
        new Kind("the_furnace", 2.5, 4.8, 178, 20, 0.22, Kind.Temper.HOSTILE, Kind.NETHER, 1, 1, 1, "the_furnace").fireImmune();
        new Kind("soul_furnace", 2.5, 4.8, 178, 20, 0.22, Kind.Temper.HOSTILE, Kind.SOUL, 1, 1, 1, "soul_furnace").fireImmune();
        new Kind("horseless_headsman", 1.5, 2.5, 63, 10, 0.25, Kind.Temper.HOSTILE, Kind.DARK, 4, 1, 1, "horseless_headsman");
        new Kind("hermit_king", 1.5, 1.4, 39, 6, 0.28, Kind.Temper.NEUTRAL, Kind.SHORES, 4, 1, 1, "hermit_king");
        new Kind("golden_hermit_king", 1.5, 1.4, 39, 6, 0.28, Kind.Temper.NEUTRAL, Kind.SHORES, 1, 1, 1, "golden_hermit_king");
        new Kind("sand_crab", 1.3, 0.7, 23, 4, 0.28, Kind.Temper.NEUTRAL, Kind.DESERTS, 8, 1, 2, "sand_crab");
        new Kind("piglin_executioner", 1.5, 2.8, 69, 10, 0.25, Kind.Temper.HOSTILE, Kind.CRIMSON, 4, 1, 1, "piglin_executioner");
        new Kind("basalt_executioner", 1.5, 2.8, 69, 10, 0.25, Kind.Temper.HOSTILE, Kind.BASALT, 6, 1, 1, "basalt_executioner").fireImmune();
        new Kind("pumpkin_minion", 0.8, 2.1, 34, 5, 0.28, Kind.Temper.HOSTILE, Kind.PLAINS, 8, 2, 4, "pumpkin_minion").burnsInSun();
        new Kind("scarecrow", 1.5, 2.8, 69, 10, 0.25, Kind.Temper.HOSTILE, Kind.PLAINS, 1, 1, 1, "scarecrow").burnsInSun();
        new Kind("scarecrow_minion", 1, 2.3, 42, 7, 0.28, Kind.Temper.HOSTILE, Kind.PLAINS, 8, 1, 3, "scarecrow_minion").burnsInSun();
        new Kind("vile_gator", 3.5, 1.8, 98, 15, 0.22, Kind.Temper.HOSTILE, Kind.SWAMPS, 8, 1, 1, "vile_gator");
        new Kind("frigid_gator", 3.5, 1.8, 98, 15, 0.22, Kind.Temper.HOSTILE, Kind.SNOWY, 4, 1, 1, "frigid_gator");
        new Kind("witch_doctor", 1.3, 2.5, 56, 9, 0.25, Kind.Temper.HOSTILE, Kind.JUNGLES, 5, 1, 1, "witch_doctor");
        new Kind("woodland_witch_doctor", 1.3, 2.5, 56, 9, 0.25, Kind.Temper.HOSTILE, Kind.DARK, 5, 1, 1, "woodland_witch_doctor");
        new Kind("orc_grunt", 1.3, 2.2, 50, 8, 0.25, Kind.Temper.HOSTILE, Kind.WILDS, 10, 1, 3, "orc_grunt_1", "orc_grunt_2", "orc_grunt_3");
        new Kind("orc_ranger", 1.3, 5, 101, 15, 0.22, Kind.Temper.HOSTILE, Kind.WILDS, 6, 1, 2, "orc_ranger_1", "orc_ranger_2", "orc_ranger_3");
        new Kind("orc_shaman", 1.2, 2.2, 47, 7, 0.25, Kind.Temper.HOSTILE, Kind.WILDS, 3, 1, 1, "orc_shaman_1", "orc_shaman_2");
        new Kind("orc_warlord", 2.1, 3.2, 104, 15, 0.22, Kind.Temper.HOSTILE, Kind.MOUNTAINS, 1, 1, 1, "orc_warlord_1", "orc_warlord_2");
        new Kind("imp", 0.9, 1.8, 33, 5, 0.28, Kind.Temper.HOSTILE, Kind.NETHER, 14, 2, 4, "imp").fireImmune();
        new Kind("imp_guard", 1.1, 1.9, 39, 6, 0.28, Kind.Temper.HOSTILE, Kind.NETHER, 6, 1, 2, "imp_guard").fireImmune();
        new Kind("chort", 1, 1.6, 32, 5, 0.28, Kind.Temper.HOSTILE, Kind.CRIMSON, 6, 1, 2, "chort").fireImmune();
        new Kind("demon", 1.2, 2.4, 50, 8, 0.25, Kind.Temper.HOSTILE, Kind.NETHER, 3, 1, 1, "demon").fireImmune().glows("demon");
        new Kind("demon_minion", 0.8, 1.7, 29, 5, 0.28, Kind.Temper.HOSTILE, Kind.SOUL, 4, 1, 2, "demon_minion").fireImmune();
        new Kind("demon_lord", 2.1, 3.6, 116, 17, 0.22, Kind.Temper.HOSTILE, Kind.NETHER, 1, 1, 1, "demon_lord").fireImmune().glows("demon_lord");
        new Kind("ancient_demon_lord", 2.5, 4.3, 161, 20, 0.22, Kind.Temper.HOSTILE, Kind.BASALT, 1, 1, 1, "ancient_demon_lord").fireImmune().glows("ancient_demon_lord");
        new Kind("creepling", 1, 1.4, 30, 5, 0.28, Kind.Temper.HOSTILE, Kind.WOODS, 8, 1, 3, "creepling").glows("creepling");
        new Kind("halloweed", 1.4, 4.4, 96, 14, 0.22, Kind.Temper.HOSTILE, Kind.PLAINS, 6, 1, 2, "halloweed").burnsInSun();
        new Kind("goblin", 0.6, 2.1, 28, 5, 0.28, Kind.Temper.HOSTILE, Kind.WOODS, 14, 2, 4, "goblin");
        new Kind("goblin_raider", 0.7, 2.1, 31, 5, 0.28, Kind.Temper.HOSTILE, Kind.WOODS, 10, 1, 3, "goblin_raider");
        new Kind("goblin_runt", 1, 1.6, 32, 5, 0.28, Kind.Temper.HOSTILE, Kind.WOODS, 10, 2, 4, "goblin_runt");
        new Kind("goblin_brat", 1.1, 1.2, 28, 5, 0.28, Kind.Temper.HOSTILE, Kind.SWAMPS, 8, 2, 3, "goblin_brat");
        new Kind("goblin_whelp", 0.8, 1.1, 22, 4, 0.28, Kind.Temper.HOSTILE, Kind.MOUNTAINS, 8, 2, 3, "goblin_whelp");
        new Kind("cave_goblin", 0.7, 1.3, 23, 4, 0.28, Kind.Temper.HOSTILE, Kind.OVERWORLD, 8, 1, 3, "cave_goblin_1", "cave_goblin_2", "cave_goblin_3", "cave_goblin_4");
        new Kind("goblin_knight", 1.4, 2.3, 55, 8, 0.25, Kind.Temper.HOSTILE, Kind.WOODS, 4, 1, 1, "goblin_knight");
        new Kind("goblin_champion", 1.4, 2.4, 57, 9, 0.25, Kind.Temper.HOSTILE, Kind.MOUNTAINS, 2, 1, 1, "goblin_champion");
        new Kind("goblin_leader", 1.4, 2.2, 53, 8, 0.25, Kind.Temper.HOSTILE, Kind.WOODS, 1, 1, 1, "goblin_leader");
        new Kind("goblin_shaman", 1.1, 1.7, 36, 6, 0.28, Kind.Temper.HOSTILE, Kind.SWAMPS, 3, 1, 1, "goblin_shaman").glows("goblin_shaman");
        new Kind("goblin_blacksmith", 1.2, 2, 44, 7, 0.28, Kind.Temper.NEUTRAL, Kind.MOUNTAINS, 2, 1, 1, "goblin_blacksmith");
        new Kind("goblin_engineer", 0.6, 1.5, 23, 4, 0.28, Kind.Temper.NEUTRAL, Kind.MOUNTAINS, 2, 1, 1, "goblin_engineer");
        new Kind("goblin_wanderer", 0.9, 1.3, 26, 0, 0.28, Kind.Temper.PASSIVE, Kind.PLAINS, 2, 1, 1, "goblin_wanderer").glows("goblin_wanderer");
        new Kind("grobot", 0.8, 1.1, 22, 4, 0.28, Kind.Temper.NEUTRAL, Kind.MOUNTAINS, 2, 1, 1, "grobot");
        new Kind("glitteron", 0.4, 0.4, 12, 0, 0.28, Kind.Temper.PASSIVE, Kind.JUNGLES, 6, 1, 2, "glitteron").glows("glitteron");
        new Kind("chubby_glitteron", 1.8, 1.4, 45, 0, 0.25, Kind.Temper.PASSIVE, Kind.JUNGLES, 3, 1, 1, "chubby_glitteron").glows("chubby_glitteron");
        new Kind("corpse_eater", 1.9, 2.3, 71, 11, 0.25, Kind.Temper.HOSTILE, Kind.DARK, 8, 1, 2, "corpse_eater").burnsInSun().glows("corpse_eater");
        new Kind("forest_mojo", 2.6, 2, 83, 12, 0.25, Kind.Temper.HOSTILE, Kind.JUNGLES, 8, 1, 3, "forest_mojo");
        new Kind("desert_mojo", 1.8, 2.7, 78, 12, 0.25, Kind.Temper.HOSTILE, Kind.DESERTS, 8, 1, 3, "desert_mojo");
        new Kind("hound", 3.3, 2, 102, 15, 0.22, Kind.Temper.HOSTILE, Kind.WOODS, 6, 1, 3, "hound");
        new Kind("wisp", 0.9, 1.6, 30, 0, 0.28, Kind.Temper.PASSIVE, Kind.SWAMPS, 8, 1, 3, "wisp").flies().glows("wisp");
        new Kind("nether_wisp", 0.9, 1.6, 30, 0, 0.28, Kind.Temper.PASSIVE, Kind.NETHER, 6, 1, 3, "nether_wisp").flies().fireImmune().glows("nether_wisp");
        new Kind("ender_wisp", 0.9, 1.6, 30, 0, 0.28, Kind.Temper.PASSIVE, Kind.END, 6, 1, 3, "ender_wisp").flies().glows("ender_wisp");
        new Kind("ghost", 0.4, 0.8, 14, 3, 0.28, Kind.Temper.NEUTRAL, Kind.DARK, 6, 1, 1, "ghost").flies().burnsInSun().glows("ghost");
        new Kind("small_ghost", 0.4, 0.6, 13, 0, 0.28, Kind.Temper.PASSIVE, Kind.DARK, 8, 1, 3, "small_ghost").flies().burnsInSun().glows("small_ghost");
        new Kind("kodama", 0.4, 0.7, 14, 0, 0.28, Kind.Temper.PASSIVE, Kind.WOODS, 6, 2, 4, "kodama");
        new Kind("mossy_kodama", 0.4, 0.8, 14, 0, 0.28, Kind.Temper.PASSIVE, Kind.JUNGLES, 6, 2, 4, "mossy_kodama");
        new Kind("elder_kodama", 0.4, 0.7, 14, 0, 0.28, Kind.Temper.PASSIVE, Kind.DARK, 3, 1, 2, "elder_kodama");
        new Kind("warrior_gnome", 0.8, 1.6, 28, 5, 0.28, Kind.Temper.NEUTRAL, Kind.FORESTS, 5, 1, 3, "warrior_gnome");
        new Kind("archer_gnome", 0.6, 1.3, 21, 4, 0.28, Kind.Temper.NEUTRAL, Kind.FORESTS, 5, 1, 3, "archer_gnome");
        new Kind("healing_gnome", 0.6, 1.3, 21, 0, 0.28, Kind.Temper.PASSIVE, Kind.FORESTS, 4, 1, 2, "healing_gnome");
        new Kind("griffon", 4, 2.5, 150, 20, 0.22, Kind.Temper.NEUTRAL, Kind.MOUNTAINS, 3, 1, 1, "griffon_1", "griffon_2", "griffon_3", "griffon_4", "griffon_5", "griffon_6").flies();
        new Kind("dragon", 4, 5, 250, 20, 0.22, Kind.Temper.NEUTRAL, Kind.MOUNTAINS, 1, 1, 1, "dragon_1", "dragon_2", "dragon_3", "dragon_4", "dragon_5", "dragon_6", "dragon_7").flies().fireImmune();
        new Kind("firebird", 4, 2.1, 128, 19, 0.22, Kind.Temper.NEUTRAL, Kind.DESERTS, 2, 1, 1, "firebird_1", "firebird_2", "firebird_3", "firebird_4").flies().fireImmune();
        new Kind("courier_bird", 1.6, 3.5, 88, 0, 0.25, Kind.Temper.PASSIVE, Kind.PLAINS, 4, 1, 2, "courier_bird_1", "courier_bird_2", "courier_bird_3", "courier_bird_4", "courier_bird_5", "courier_bird_6", "courier_bird_7").flies();
        new Kind("nether_bat", 3.1, 2, 97, 14, 0.22, Kind.Temper.NEUTRAL, Kind.NETHER, 4, 1, 2, "nether_bat_1", "nether_bat_2", "nether_bat_3").flies().fireImmune();
        new Kind("giant_moth", 3, 3.1, 140, 0, 0.22, Kind.Temper.PASSIVE, Kind.DARK, 4, 1, 2, "giant_moth_1", "giant_moth_2", "giant_moth_3", "giant_moth_4", "giant_moth_5").flies();
        new Kind("colelytra", 3.2, 2.4, 118, 0, 0.22, Kind.Temper.PASSIVE, Kind.JUNGLES, 4, 1, 2, "colelytra_1", "colelytra_2", "colelytra_3", "colelytra_4").flies();
        new Kind("nightmare", 1.7, 3.3, 89, 13, 0.25, Kind.Temper.NEUTRAL, Kind.SOUL, 3, 1, 1, "nightmare_1", "nightmare_2", "nightmare_3", "nightmare_4", "nightmare_5", "nightmare_6").fireImmune();
        new Kind("dire_wolf", 1.6, 2.6, 68, 10, 0.25, Kind.Temper.NEUTRAL, Kind.COLD, 4, 1, 2, "dire_wolf_1", "dire_wolf_2", "dire_wolf_3", "dire_wolf_4");
        new Kind("acencia", 2, 2, 66, 10, 0.25, Kind.Temper.NEUTRAL, Kind.JUNGLES, 3, 1, 1, "acencia_1", "acencia_2", "acencia_3", "acencia_4", "acencia_5");
        new Kind("riding_lizard", 2.1, 4.3, 136, 20, 0.22, Kind.Temper.NEUTRAL, Kind.DESERTS, 4, 1, 2, "riding_lizard_1", "riding_lizard_2", "riding_lizard_3", "riding_lizard_4");
        new Kind("ground_lizard", 4, 2.6, 156, 20, 0.22, Kind.Temper.NEUTRAL, Kind.SWAMPS, 4, 1, 2, "ground_lizard_1", "ground_lizard_2", "ground_lizard_3");
        new Kind("nudibranch", 1.3, 2.8, 61, 0, 0.25, Kind.Temper.PASSIVE, Kind.SHORES, 3, 1, 2, "nudibranch_1", "nudibranch_2", "nudibranch_3", "nudibranch_4", "nudibranch_5");
        new Kind("archelon", 4, 4.3, 250, 0, 0.22, Kind.Temper.PASSIVE, Kind.SHORES, 2, 1, 1, "archelon_1", "archelon_2", "archelon_3", "archelon_4");
    }
}
