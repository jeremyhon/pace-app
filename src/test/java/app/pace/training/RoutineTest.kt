package app.pace.training

import org.junit.Assert.*
import org.junit.Test

class RoutineTest {
    @Test fun circuitDoesNotTreatKgAsReps(){
        val plan=routine(listOf("Two rounds|Rest as needed","Push-ups|8","Bench press|10 × 10 kg each","Rows|10 per side × 11.5 kg","Plank|30 sec","Walk|Remaining time"))
        assertEquals(9,plan.size)
        assertEquals(10,plan[1].reps)
        assertEquals(10.0,plan[1].load!!,0.0)
        assertTrue(plan[2].side)
        assertEquals(30,plan[3].seconds)
        assertEquals(2,plan[4].round)
        assertEquals("Walk",plan.last().name)
    }
    @Test fun regularSets(){
        val plan=routine(listOf("Warm up|3 min easy movement","Bench press|3 × 10 · 11.5 kg each","Pull-ups or negatives|2 × 3–5","Reverse lunges|2 × 8 per side"))
        assertEquals(8,plan.size)
        assertEquals(180,plan[0].seconds)
        assertEquals(10,plan[3].reps)
        assertEquals(11.5,plan[3].load!!,0.0)
        assertEquals(3,plan[4].reps)
        assertTrue(plan.last().side)
    }
    @Test fun timedStatics(){
        val sets=routine(listOf("Sit-ups|60 sec, then 2 sets at half reps"))
        assertEquals(3,sets.size)
        assertEquals(60,sets.first().seconds)
        assertTrue(sets.last().half)
        assertEquals(0,sets.last().seconds)
    }
    @Test fun countdownAndLoad(){
        assertEquals(60,remaining(60000,1))
        assertEquals(1,remaining(60000,59999))
        assertEquals(0,remaining(60000,62000))
        assertEquals(4.0,weightAt(-1),0.0)
        assertEquals(41.5,weightAt(26),0.0)
        assertEquals(11.5,weightAt(5),0.0)
    }
}
