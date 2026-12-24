package net.mysticalcreatures.test;

import java.util.List;

/** As moradas da fatia 24 nascidas de verdade no mundo: o ninho do Ignivorus, o do Varasuchus e a casa da Ivy. */
public class SaintHomeClientTest extends HomeClientTest {
    @Override
    protected List<Home> homes() {
        return List.of(new Home("ignivorus_roost", "ignivorus", 26.0, 15.0), new Home("varasuchus_roost", "varasuchus", 22.0, 13.0), new Home("ivy_house", "ivy", 14.0, 7.0));
    }
}
