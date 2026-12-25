package com.sneakyracing.service

import com.sneakycardgames.api.SneakyCardGamesApi
import org.bukkit.Bukkit
import org.bukkit.entity.Player

/** The Duel Disks' card bonuses for races ([RaceCards]); SneakyCardGames is optional. Asked at the moment itself, never kept. */
object CardBonus {
    const val PHOTO = "photo-finish"
    const val SHELL = "the-blue-shell"

    private inline fun <T> ask(none: T, what: () -> T): T {
        if (!Bukkit.getPluginManager().isPluginEnabled("SneakyCardGames")) return none
        return try {
            what()
        } catch (_: LinkageError) {
            none
        }
    }

    fun on(p: Player, id: String): Boolean = ask(false) { SneakyCardGamesApi.bonusActive(p, id) }

    /** Whether staff switched [id] off for the whole server. */
    fun switchedOff(id: String): Boolean = ask(false) { SneakyCardGamesApi.bonusSwitchedOff(id) }

    fun stage(p: Player, id: String, text: String) = ask(Unit) { SneakyCardGamesApi.bonusStage(p, id, text) }
}
