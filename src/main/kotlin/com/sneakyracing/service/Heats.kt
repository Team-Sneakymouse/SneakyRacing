package com.sneakyracing.service

import java.util.UUID

/**
 * Who races whom through the rings. There's no race to sign up for: goggles wearers who go through the same first ring within
 * [JOIN] of each other are in one heat, and whoever comes back to that ring after [LEAST] others (or reaches a ring of type
 * "finish") is in. Times are in milliseconds. Pure.
 */
class Heats {
    class Racer(val id: UUID, var last: Long) {
        val rings = HashSet<UUID>()
        var place = 0
    }

    class Heat(val world: UUID, val start: UUID, val began: Long) {
        val racers = LinkedHashMap<UUID, Racer>()

        /** Once per race: whose blue shell has gone. */
        val shells = HashSet<UUID>()
        var finished = 0
        var wonBy: UUID? = null
        var wonAt = 0L

        /** Those still going, the first one first: more rings, or as many but sooner. */
        fun running(): List<Racer> = racers.values.filter { it.place == 0 }.sortedWith(compareByDescending<Racer> { it.rings.size }.thenBy { it.last })
    }

    /** [loser] came second, [gap] after the winner. */
    class Second(val winner: UUID, val loser: UUID, val gap: Long)

    private val heats = ArrayList<Heat>()
    val all: List<Heat> get() = heats

    /** [id] went through [ring]; the finish of the second of a heat, else null. */
    fun crossed(id: UUID, world: UUID, ring: UUID, now: Long, finishRing: Boolean = false): Second? {
        tidy(now)
        val heat = heats.firstOrNull { it.racers[id]?.place == 0 }
        val racer = heat?.racers?.get(id)
        if (heat == null || racer == null || heat.world != world || (ring == heat.start && racer.rings.size < LEAST)) {
            forget(id)
            val joins = heats.firstOrNull { it.world == world && it.start == ring && now - it.began <= JOIN && it.finished == 0 && id !in it.racers }
                ?: Heat(world, ring, now).also { heats += it }
            joins.racers[id] = Racer(id, now)
            return null
        }
        if (ring != heat.start && !finishRing) {
            if (racer.rings.add(ring)) racer.last = now
            return null
        }
        racer.last = now
        racer.place = ++heat.finished
        if (racer.place == 1) {
            heat.wonBy = id
            heat.wonAt = now
        }
        return if (racer.place == 2) Second(heat.wonBy!!, id, now - heat.wonAt) else null
    }

    /** They left the race (goggles off, gone). */
    fun forget(id: UUID) {
        for (h in heats) if (h.racers[id]?.place == 0) h.racers.remove(id)
        heats.removeIf { it.racers.isEmpty() }
    }

    fun tidy(now: Long) {
        for (h in heats) h.racers.values.removeIf { it.place == 0 && now - it.last > IDLE }
        heats.removeIf { h -> h.racers.values.none { it.place == 0 } && now - h.wonAt > JOIN || h.racers.isEmpty() }
    }

    /** Who [last] may send a blue shell to: the leader, once nobody can join any more and [last] is behind everybody. */
    fun target(heat: Heat, last: UUID, now: Long): UUID? {
        if (now - heat.began <= JOIN || last in heat.shells || heat.finished > 0) return null
        val order = heat.running()
        if (order.size < 2 || order.last().id != last || order.first().rings.size <= order.last().rings.size) return null
        return order.first().id
    }

    companion object {
        const val JOIN = 15_000L
        const val LEAST = 3
        const val IDLE = 120_000L

        /** A win by less than this gets a photo. */
        const val PHOTO = 1_000L
    }
}
