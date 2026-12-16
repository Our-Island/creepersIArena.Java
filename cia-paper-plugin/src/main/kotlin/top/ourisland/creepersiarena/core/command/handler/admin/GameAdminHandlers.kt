package top.ourisland.creepersiarena.core.command.handler.admin

import org.bukkit.command.CommandSender
import org.slf4j.Logger
import top.ourisland.creepersiarena.core.command.AdminRuntimeState
import top.ourisland.creepersiarena.core.command.handler.CommandHandlerContext
import top.ourisland.creepersiarena.core.command.message.CommandMessenger
import top.ourisland.creepersiarena.core.command.message.CommandPanel
import top.ourisland.creepersiarena.core.command.message.CommandUsage
import top.ourisland.creepersiarena.core.command.service.GameSelection
import top.ourisland.creepersiarena.core.command.service.selectGame
import top.ourisland.creepersiarena.core.config.ConfigManager
import top.ourisland.creepersiarena.core.game.arena.ArenaManager
import top.ourisland.creepersiarena.game.api.ArenaId
import top.ourisland.creepersiarena.game.api.GameModeId
import top.ourisland.creepersiarena.game.runtime.player.GameCoordinator
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.launch

internal class GameAdminHandlers(
    context: CommandHandlerContext,
    private val coordinator: GameCoordinator,
    private val playerModes: () -> Set<GameModeId>,
    private val activeMode: () -> GameModeId?,
    private val adminState: AdminRuntimeState,
    private val scope: CoroutineScope,
    private val arenas: ArenaManager,
    private val config: ConfigManager,
    private val replies: AdminReplies,
    private val log: Logger,
) {

    private val messenger: CommandMessenger = context.messenger

    fun gameUsage(sender: CommandSender) {
        messenger.panel(
            sender,
            CommandPanel.builder("Game Commands")
                    .row(
                        CommandUsage(
                            "/ciaa game mode <mode>",
                            "Switch mode and restart the game flow."
                        ).toMiniRow()
                    )
                    .row(
                        CommandUsage(
                            "/ciaa game arena <arena>",
                            "Set the next arena."
                        ).toMiniRow()
                    )
                    .row(
                        CommandUsage(
                            "/ciaa game skip [arena]",
                            "End the current game and start the next one."
                        ).toMiniRow()
                    )
                    .row(
                        CommandUsage(
                            "/ciaa game cooldown <factor>",
                            "Set runtime cooldown multiplier."
                        ).toMiniRow()
                    )
                    .row(
                        CommandUsage(
                            "/ciaa game regen <factor>",
                            "Set resting regeneration speed multiplier."
                        ).toMiniRow()
                    )
                    .row(
                        CommandUsage(
                            "/ciaa game mutation [true|false|trigger]",
                            "Inspect, toggle, or trigger mutation."
                        ).toMiniRow()
                    )
                    .row(
                        CommandUsage(
                            "/ciaa game entrance <true|false>",
                            "Enable or disable arena entrance."
                        ).toMiniRow()
                    )
                    .build()
        )
    }

    fun mode(sender: CommandSender, modeId: GameModeId) {
        if (modeId !in playerModes()) {
            messenger.errorMini(sender, "Unknown mode: ${messenger.id(modeId.asString())}")
            messenger.hint(sender, "Use /ciaa game mode and press Tab to see available modes.")
            return
        }

        adminState.forcedNextMode = modeId
        adminState.forcedNextArenaId = null

        switchGame(sender, modeId) {
            messenger.successMini(sender, "Mode switched to: ${messenger.id(modeId.asString())}")
            messenger.hint(
                sender,
                "The active game was ended and a new auto-start flow was requested.",
            )
        }
    }

    private fun switchGame(
        sender: CommandSender,
        mode: GameModeId,
        arena: ArenaId? = null,
        onStarted: (ArenaId?) -> Unit,
    ) {
        val reply = replies.replyTo(sender)
        scope.launch(start = CoroutineStart.UNDISPATCHED) {
            val result = selectGame(mode, arena) { selectedMode, selectedArena ->
                coordinator.start(selectedMode, selectedArena)
            }
            if (result is GameSelection.Failed) log.error("Game switch failed", result.cause)
            reply {
                result.fallback?.let { rejected ->
                    messenger.warnMini(
                        sender,
                        "Failed to start arena ${messenger.id(arena.toString())} " +
                                "<dark_gray>(${CommandMessenger.escape(rejected.message)})</dark_gray>; " +
                                "falling back to auto arena."
                    )
                }
                when (result) {
                    is GameSelection.Started -> onStarted(result.arena)
                    is GameSelection.Failed ->
                        messenger.error(sender, result.cause.message ?: "Game switch failed.")
                }
            }
        }
    }

    fun modeUsage(sender: CommandSender) {
        messenger.usage(sender, "/ciaa game mode <namespace:mode>")
    }

    fun arena(sender: CommandSender, arenaId: ArenaId) {

        val inst = arenas[arenaId]
        if (inst == null) {
            messenger.errorMini(
                sender,
                "Arena not found: ${messenger.id(arenaId.toString())}"
            )
            messenger.hint(
                sender,
                "Use /ciaa game arena and press Tab to see loaded arenas."
            )
            return
        }

        val curMode = activeMode()
        if (curMode != null && inst.type() != curMode) {
            messenger.errorMini(
                sender,
                "Arena mode mismatch. Active: ${messenger.id(curMode.asString())} <gray>arena:</gray> ${
                    messenger.id(
                        inst.type().asString()
                    )
                }"
            )
            return
        }

        adminState.forcedNextArenaId = arenaId

        messenger.successMini(
            sender,
            "Next arena set to: ${messenger.id(arenaId.toString())}"
        )
    }

    fun arenaUsage(sender: CommandSender) {
        messenger.usage(sender, "/ciaa game arena <arena_id>")
    }

    fun invalidArena(sender: CommandSender, message: String) {
        messenger.error(sender, message)
    }

    fun skip(sender: CommandSender, overrideArena: ArenaId?) {
        val mode = adminState.forcedNextMode ?: activeMode()
        ?: config.globalConfig.game.defaultMode
        if (mode == null) {
            messenger.error(sender, "No active or configured default game mode.")
            return
        }
        if (mode !in playerModes()) {
            messenger.errorMini(
                sender,
                "Unknown mode: ${messenger.id(mode.asString())}"
            )
            return
        }

        val arena = overrideArena ?: adminState.forcedNextArenaId
        switchGame(sender, mode, arena) { selected ->
            val label = messenger.id(mode.asString())
            val location = if (selected == null) "with <gold>auto arena</gold>."
            else "on ${messenger.id(selected.toString())}"
            messenger.successMini(
                sender,
                "Skipped current game. Started $label $location"
            )
        }
    }

}
