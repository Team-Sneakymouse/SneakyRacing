package com.sneakyracing.service

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test
import java.util.UUID

class HeatsTest {
    private val world = UUID.randomUUID()
    private val rings = List(5) { UUID.randomUUID() }
    private val a = UUID.randomUUID()
    private val b = UUID.randomUUID()
    private val heats = Heats()

    private fun go(who: UUID, ring: Int, at: Long, finish: Boolean = false) = heats.crossed(who, world, rings[ring], at, finish)

    private fun lap(who: UUID, from: Long, step: Long) {
        for (i in 0..4) go(who, i, from + i * step)
    }

    @Test
    fun theSecondOneBackAtTheStartHasLostByTheGap() {
        lap(a, 0, 5000)
        lap(b, 100, 5000)
        assertNull(go(a, 0, 30_000))
        val second = go(b, 0, 30_400)!!
        assertEquals(a, second.winner)
        assertEquals(b, second.loser)
        assertEquals(400, second.gap)
    }

    @Test
    fun aFinishRingEndsARaceFromAToB() {
        go(a, 0, 0); go(b, 0, 0)
        go(a, 1, 5000); go(b, 1, 5100)
        assertNull(go(a, 2, 9000, finish = true))
        assertNotNull(go(b, 2, 9100, finish = true))
    }

    @Test
    fun whoeverStartsMuchLaterRacesSomebodyElse() {
        go(a, 0, 0)
        go(b, 0, Heats.JOIN + 1)
        assertEquals(2, heats.all.size)
    }

    @Test
    fun onlyTheLastOneAimsAtTheFirst() {
        go(a, 0, 0); go(b, 0, 10)
        go(a, 1, 5000); go(a, 2, 10_000); go(b, 1, 11_000)
        val heat = heats.all.single()
        assertNull(heats.target(heat, b, Heats.JOIN - 1))
        assertNull(heats.target(heat, a, Heats.JOIN + 1))
        assertEquals(a, heats.target(heat, b, Heats.JOIN + 1))
        heat.shells += b
        assertNull(heats.target(heat, b, Heats.JOIN + 2))
    }

    @Test
    fun aLoneRacerHasNobodyToBeat() {
        lap(a, 0, 5000)
        assertNull(go(a, 0, 30_000))
    }

    @Test
    fun whoIsNearerTheRingGoesThroughFirst() {
        assertEquals(0.25, RingPlaneMath.crossedAt(-1.0, 3.0), 1e-9)
        assertEquals(1.0, RingPlaneMath.crossedAt(0.0, 0.0), 1e-9)
    }
}
