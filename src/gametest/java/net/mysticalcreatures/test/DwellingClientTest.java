package net.mysticalcreatures.test;

import java.util.List;

/** As moradas da fatia 23 nascidas de verdade no mundo: o mausoléu da rainha do pavor e os formigueiros dos myrmex. */
public class DwellingClientTest extends HomeClientTest {
    @Override
    protected List<Home> homes() {
        return List.of(new Home("mausoleum", "dread_queen", 26.0, 14.0), new Home("myrmex_nest_desert", "myrmex_queen", 24.0, 14.0), new Home("myrmex_nest_jungle", "myrmex_queen", 24.0, 14.0));
    }
}
