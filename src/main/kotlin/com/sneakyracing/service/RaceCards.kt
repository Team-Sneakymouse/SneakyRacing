package com.sneakyracing.service

import com.destroystokyo.paper.profile.PlayerProfile
import com.sneakyutils.util.PlayerUtil
import net.kyori.adventure.text.Component
import net.kyori.adventure.text.format.NamedTextColor
import net.kyori.adventure.text.format.TextDecoration
import org.bukkit.Bukkit
import org.bukkit.Color
import org.bukkit.Location
import org.bukkit.Material
import org.bukkit.Particle
import org.bukkit.entity.Display
import org.bukkit.entity.ItemDisplay
import org.bukkit.entity.Player
import org.bukkit.entity.TextDisplay
import org.bukkit.inventory.ItemStack
import org.bukkit.inventory.meta.SkullMeta
import org.bukkit.plugin.Plugin
import org.bukkit.util.Transformation
import org.joml.Quaternionf
import org.joml.Vector3f
import java.time.LocalDate
import java.util.UUID

/** Photo Finish and The Blue Shell, two card bonuses, on [Heats] (README "Duel Disk card bonuses"). */
class RaceCards(private val plugin: Plugin) {
    private val heats = Heats()

    private class Shell(val by: UUID, val to: UUID, val body: ItemDisplay) {
        var ticks = 0
    }

    private class Spin(val yaw: Float, val pitch: Float) {
        var ticks = 0
    }

    private class Photo(val day: LocalDate, val at: Location, val faces: List<PlayerProfile>, val names: List<String>, val gap: Long) {
        private var parts: List<Display> = emptyList()

        fun take() {
            parts.forEach { it.remove() }
            parts = emptyList()
        }

        /** It goes when its chunk does, so it's hung again once that is back. */
        fun check() {
            if (at.isWorldLoaded && at.isChunkLoaded && parts.any { !it.isValid }) hang()
        }

        fun hang() {
            take()
            val text = at.world.spawn(at, TextDisplay::class.java) {
                it.isPersistent = false
                it.billboard = Display.Billboard.VERTICAL
                it.backgroundColor = Color.fromARGB(230, 245, 240, 225)
                it.text(
                    Component.text("PHOTO FINISH\n\n\n\n", NamedTextColor.BLACK, TextDecoration.BOLD)
                        .append(Component.text("${names[0]} beat ${names[1]}\nby %.1f seconds".format(gap / 1000.0),
                            NamedTextColor.DARK_GRAY).decoration(TextDecoration.BOLD, false)),
                )
            }
            parts = listOf(text) + faces.zip(listOf(-0.45f, 0.45f)).map { (face, side) ->
                at.world.spawn(at, ItemDisplay::class.java) {
                    it.isPersistent = false
                    it.billboard = Display.Billboard.VERTICAL
                    it.setItemStack(ItemStack(Material.PLAYER_HEAD).apply { editMeta(SkullMeta::class.java) { m -> m.playerProfile = face } })
                    it.transformation = Transformation(Vector3f(side, 1.05f, 0.05f), Quaternionf(), Vector3f(0.8f), Quaternionf())
                }
            }
        }
    }

    private val shells = ArrayList<Shell>()
    private val spins = HashMap<UUID, Spin>()
    private val photos = HashMap<UUID, Photo>()

    fun stop() {
        shells.forEach { it.body.remove() }
        shells.clear()
        spins.clear()
        photos.values.forEach { it.take() }
        photos.clear()
    }

    fun forget(id: UUID) {
        heats.forget(id)
        spins.remove(id)
    }

    /** [p] went through [ring], a ring of [type], at this time in milliseconds. */
    fun crossed(p: Player, ring: ItemDisplay, type: String, at: Long) {
        val second = heats.crossed(p.uniqueId, p.world.uid, ring.uniqueId, at, type == "finish") ?: return
        val winner = Bukkit.getPlayer(second.winner) ?: return
        if (second.gap >= Heats.PHOTO || !CardBonus.on(winner, CardBonus.PHOTO)) return
        photos.remove(ring.uniqueId)?.take()
        val over = ring.location.apply { yaw = 0f; pitch = 0f }.add(0.0, ring.transformation.scale.y() / 2.0 + 1.4, 0.0)
        val names = listOf(winner, p).map(PlayerUtil::getCharacterName)
        photos[ring.uniqueId] = Photo(LocalDate.now(), over, listOf(winner.playerProfile, p.playerProfile), names, second.gap).apply { hang() }
        CardBonus.stage(winner, CardBonus.PHOTO, "Won by %.1f seconds: smile!".format(second.gap / 1000.0))
    }

    /** Every [step] ticks. */
    fun tick(step: Int, now: Int) {
        if (now % 20 < step && heats.all.isNotEmpty()) aim()
        shells.removeIf { !fly(it, step) }
        spins.entries.removeIf { (id, s) -> !turn(id, s, step) }
        if (now % 100 < step && photos.isNotEmpty()) {
            val off = CardBonus.switchedOff(CardBonus.PHOTO)
            val today = LocalDate.now()
            photos.values.removeIf { photo ->
                (off || photo.day != today).also { gone -> if (gone) photo.take() else photo.check() }
            }
        }
    }

    // ---- The Blue Shell

    private fun aim() {
        val now = System.currentTimeMillis()
        heats.tidy(now)
        for (heat in heats.all) {
            val last = heat.running().lastOrNull() ?: continue
            val by = Bukkit.getPlayer(last.id) ?: continue
            val to = heats.target(heat, last.id, now)?.let { Bukkit.getPlayer(it) } ?: continue
            if (to.world != by.world || !PlayerUtil.canTarget(to) || !CardBonus.on(by, CardBonus.SHELL)) continue
            heat.shells += last.id
            shells += Shell(last.id, to.uniqueId, by.world.spawn(by.eyeLocation, ItemDisplay::class.java) {
                it.isPersistent = false
                it.setItemStack(ItemStack(Material.NAUTILUS_SHELL))
                it.billboard = Display.Billboard.VERTICAL
                it.teleportDuration = 2
                it.isGlowing = true
                it.glowColorOverride = Color.BLUE
            })
            CardBonus.stage(by, CardBonus.SHELL, "Your blue shell is on its way")
        }
    }

    /** It gets there in [FLIGHT] ticks, however far; false when it's done. */
    private fun fly(s: Shell, step: Int): Boolean {
        s.ticks += step
        val by = Bukkit.getPlayer(s.by)
        val to = Bukkit.getPlayer(s.to)
        if (by == null || to == null || !s.body.isValid || to.world != s.body.world || !PlayerUtil.canTarget(to) || !CardBonus.on(by, CardBonus.SHELL)) {
            s.body.remove()
            return false
        }
        val at = s.body.location
        val goal = to.location.add(0.0, to.height + 0.4, 0.0)
        val left = FLIGHT - s.ticks
        if (left > 0) {
            at.add(goal.toVector().subtract(at.toVector()).multiply(step.toDouble() / (left + step)))
            s.body.teleport(at)
            s.body.world.spawnParticle(Particle.DUST, at, 3, 0.1, 0.1, 0.1, 0.0, Particle.DustOptions(Color.BLUE, 1.2f))
            return true
        }
        s.body.world.spawnParticle(Particle.DUST, goal, 40, 0.6, 0.6, 0.6, 0.0, Particle.DustOptions(Color.BLUE, 2f))
        s.body.remove()
        spins[to.uniqueId] = Spin(to.yaw, to.pitch)
        return false
    }

    /** Once round in a second, and then looking where they looked. */
    private fun turn(id: UUID, s: Spin, step: Int): Boolean {
        val p = Bukkit.getPlayer(id) ?: return false
        s.ticks += step
        val over = s.ticks >= 20
        p.setRotation(Location.normalizeYaw(s.yaw + if (over) 0f else s.ticks * 18f), s.pitch)
        return !over
    }

    private companion object {
        const val FLIGHT = 60
    }
}
