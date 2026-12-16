package top.ourisland.creepersiarena.defaultcontent.game.mode.steal.rules

import top.ourisland.creepersiarena.api.game.team.TeamId

internal enum class StealTeam(val id: TeamId) {

    RED(TeamId.parse("red")),
    BLUE(TeamId.parse("blue"));

    companion object {

        fun fromId(id: TeamId?): StealTeam? =
            entries.find { it.id == id }

    }

}
