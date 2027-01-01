package app.pace.training

import org.junit.Assert.assertEquals
import org.junit.Test

class ClockTest {
    @Test fun distanceAndTime(){
        assertEquals("5:50",pace(140,400.0))
        assertEquals("—",pace(0,0.0))
        assertEquals("14:00",pace(840,1000.0))
        assertEquals(0,Phase("400",metres=400).remaining(55,400.0))
        assertEquals(1,Phase("400",metres=400).remaining(55,399.99))
        assertEquals(10,Phase("Walk",60).remaining(50,6.0))
    }
    @Test fun coaching(){
        assertEquals("On target",cue(350,350))
        assertEquals("Ease off",cue(320,350))
        assertEquals("Speed up slightly",cue(390,350))
        assertEquals("",cue(390,0))
    }
}
