package top.ourisland.creepersiarena.core.command.handler.player

import org.bukkit.command.CommandSender
import org.bukkit.entity.Player
import top.ourisland.creepersiarena.api.game.mode.context.JoinSource
import top.ourisland.creepersiarena.api.game.team.TeamId
import top.ourisland.creepersiarena.api.job.JobId
import top.ourisland.creepersiarena.core.bootstrap.BootstrapRuntime
import top.ourisland.creepersiarena.core.command.CommandParsers.asPlayer
import top.ourisland.creepersiarena.core.command.handler.CommandHandlerContext
import top.ourisland.creepersiarena.core.command.message.CommandMessenger
import top.ourisland.creepersiarena.core.command.message.CommandPanel
import top.ourisland.creepersiarena.core.command.message.CommandUsage
import top.ourisland.creepersiarena.core.command.service.LeaveService
import top.ourisland.creepersiarena.core.command.service.request
import top.ourisland.creepersiarena.core.job.JobManager
import top.ourisland.creepersiarena.game.runtime.player.PlayerAction

class PlayerGameHandlers(
    context: CommandHandlerContext,
) {

    private val rt: BootstrapRuntime = context.runtime
    private val messenger: CommandMessenger = context.messenger

    fun join(sender: CommandSender) {
        val playerOpt = asPlayer(sender)
        if (playerOpt.isEmpty) return
        val p = playerOpt.get()

        rt.request(
            p,
            PlayerAction.Join(JoinSource.HUB_REQUEST),
            {
                messenger.warn(p, "There is no active game right now.")
            }
        ) { member, _, accepted ->
            if (accepted) messenger.success(p, "Joined the game.")
            else messenger.warnMini(
                p,
                "You can only join from <aqua>HUB</aqua>. " +
                        "<dark_gray>(current: ${member.state})</dark_gray>"
            )
        }
    }

    fun leave(sender: CommandSender) {
        val playerOpt = asPlayer(sender)
        if (playerOpt.isEmpty) return
        val p = playerOpt.get()

        val leave = rt.requireService(LeaveService::class.java)
        leave.leave(p)
    }

    fun job(sender: CommandSender, jobId: JobId) {
        val playerOpt = asPlayer(sender)
        if (playerOpt.isEmpty) return
        val player = playerOpt.get()

        val jobs = rt.requireService(JobManager::class.java)
        if (jobs.getJob(jobId) == null) {
            messenger.errorMini(sender, "Unknown job: ${messenger.id(jobId.asString())}")
            messenger.hint(sender, "Use /cia job and press Tab to see available jobs.")
            return
        }

        fun denied() =
            messenger.warn(
                player,
                "You can only choose a job in hub or respawn."
            )
        rt.request(player, PlayerAction.SelectJob(jobId), { denied() }) { _, _, accepted ->
            if (accepted)
                messenger.successMini(player, "Job selected: ${messenger.id(jobId.asString())}")
            else denied()
        }
    }

    fun jobUsage(sender: CommandSender) =
        jobOverview(sender)

    fun jobOverview(sender: CommandSender) {
        if (sender !is Player) return listJobs(sender)
        rt.request(
            sender,
            PlayerAction.RefreshKit,
            { listJobs(sender) }
        ) { _, _, accepted ->
            if (!accepted) return@request listJobs(sender)
            messenger.success(sender, "Refreshed job selector.")
            messenger.hint(sender, "Use the selector item, or run /cia job <job_id> directly.")
        }
    }

    private fun listJobs(sender: CommandSender) {
        val jobs = rt.getService(JobManager::class.java)
        if (jobs == null || jobs.registeredJobs().isEmpty()) {
            messenger.warn(sender, "No jobs are registered.")
            return
        }

        val panel = CommandPanel.builder("Available Jobs")
        jobs.registeredJobs()
                .sortedBy { job -> job.id().asString() }
                .forEach { job ->
                    panel.row(
                        "<click:suggest_command:'/cia job ${
                            CommandMessenger.escapeForAttribute(
                                job.id()
                                        .asString()
                            )
                        }'>" +
                                messenger.id(job.id().asString()) + "</click> " +
                                "<dark_gray>|</dark_gray> owner " + messenger.id(
                            job.owner()
                                    .extensionId()
                                    .value
                        )
                    )
                }
        panel.row("")
        panel.row("<gray>Tip:</gray> <gold>Click</gold> <gray>a job id or run</gray> <aqua>/cia job <job_id></aqua><gray>.</gray>")
        messenger.panel(sender, panel.build())
    }

    fun team(sender: CommandSender, teamId: TeamId?) {
        val playerOpt = asPlayer(sender)
        if (playerOpt.isEmpty) return
        val p = playerOpt.get()

        fun denied() =
            messenger.warn(
                p,
                "The active mode does not allow team selection here."
            )
        rt.request(p, PlayerAction.SelectTeam(teamId), { denied() }) { _, _, accepted ->
            if (!accepted) denied()
            else {
                val team = teamId?.let { messenger.id(it.toString()) } ?: "<gold>random</gold>"
                messenger.successMini(p, "Team selected: $team")
            }
        }
    }

    fun teamUsage(sender: CommandSender) {
        messenger.panel(
            sender,
            CommandPanel.builder("Team Selection")
                    .row(
                        CommandUsage(
                            "/cia team random", "Use random team assignment."
                        ).toMiniRow()
                    )
                    .row(
                        CommandUsage(
                            "/cia team <team-id>",
                            "Select a concrete team when the active mode allows it."
                        ).toMiniRow()
                    )
                    .build()
        )
    }

    fun invalidTeam(sender: CommandSender, token: String) {
        messenger.errorMini(sender, "Invalid team id: ${messenger.id(token)}")
        messenger.hint(sender, "Use /cia team random or press Tab after /cia team.")
    }

}
