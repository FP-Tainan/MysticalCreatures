package net.mysticalcreatures.test;

import java.util.List;

/** As moradas do fundo do mar nascidas de verdade no mundo: a vila dos mermorfos e a gruta do dragão do oceano. */
public class SeaHomeClientTest extends HomeClientTest {
    @Override
    protected List<Home> homes() {
        return List.of(new Home("mermorph_reef", "mermorph", 24.0, 13.0), new Home("dragon_grotto", "ocean_dragon", 18.0, 9.0));
    }
}
