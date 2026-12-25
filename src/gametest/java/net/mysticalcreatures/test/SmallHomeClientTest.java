package net.mysticalcreatures.test;

import java.util.List;

/** A vila do brejo dos ribbits nascida de verdade no mundo. */
public class SmallHomeClientTest extends HomeClientTest {
    @Override
    protected List<Home> homes() {
        return List.of(new Home("swamp_village", "ribbit", 30.0, 18.0));
    }
}
