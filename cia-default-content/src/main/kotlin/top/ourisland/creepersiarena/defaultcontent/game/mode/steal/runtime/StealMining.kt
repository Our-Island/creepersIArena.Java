package top.ourisland.creepersiarena.defaultcontent.game.mode.steal.runtime

import top.ourisland.creepersiarena.defaultcontent.game.mode.steal.model.StealTeam
import top.ourisland.creepersiarena.defaultcontent.game.mode.steal.runtime.mining.MiningRound
import top.ourisland.creepersiarena.game.api.*
import top.ourisland.creepersiarena.game.api.player.RosterView

internal class StealMining(
    private val session: GameSessionId,
    private val target: Int,
) : AutoCloseable {

    private var revision = -1L
    private var phase: PhaseInstanceId? = null
    private var current: MiningRound? = null
    private var closed = false
    private val participants = mutableSetOf<Participation>()

    @Synchronized
    fun round(view: RosterView<*>): MiningRound? {
        if (closed || view.session() != session || view.revision() < revision) return null
        val state = view.mode as? StealSessionState ?: return null
        revision = view.revision()
        val players = state.match.players
        if (phase != state.phase) {
            current?.finish()
            participants.clear()
            phase = state.phase
            current = null
            if (state.match.stage !is Stage.Playing) return null

            val round = MiningRound(state.config.mineCooldownSeconds)
            players.alive.forEach {
                val member = view.members[PlayerId(it)] ?: return@forEach
                if (member.dead || member.state != PlayerState.IN_GAME) return@forEach
                participants += member.participation ?: return@forEach
                round.join(it, players.teams[it] == StealTeam.BLUE)
            }
            current = round
            return round
        }

        val round = current ?: return null
        participants.removeIf {
            val member = view.members[it.player]
            val id = it.player.value
            val left = member == null
                    || member.participation != it
                    || member.dead
                    || member.state != PlayerState.IN_GAME
                    || id !in players.alive
            if (left) round.leave(id)
            left
        }
        return round
    }

    @Synchronized
    fun advance(view: RosterView<*>): MiningRound.Frame? {
        val round = round(view) ?: return null
        val match = (view.mode as StealSessionState).match
        val ending = match.stage.remaining <= 1 || match.players.elimination() != null
        return round.advance(target, ending)
    }

    @Synchronized
    override fun close() {
        closed = true
        current?.finish()
        current = null
        participants.clear()
    }

}
