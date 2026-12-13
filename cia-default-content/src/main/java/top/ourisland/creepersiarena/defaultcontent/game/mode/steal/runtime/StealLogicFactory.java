package top.ourisland.creepersiarena.defaultcontent.game.mode.steal.runtime;

import top.ourisland.creepersiarena.api.game.GameSession;
import top.ourisland.creepersiarena.api.game.mode.GameRuntime;
import top.ourisland.creepersiarena.api.game.mode.ModeLogic;
import top.ourisland.creepersiarena.defaultcontent.game.mode.steal.config.StealArenaConfig;
import top.ourisland.creepersiarena.defaultcontent.game.mode.steal.config.StealModeConfig;

/**
 * Builds the collaborating runtime objects for one steal-mode game session.
 */
public final class StealLogicFactory {

    private StealLogicFactory() {
    }

    public static ModeLogic create(GameSession session, GameRuntime runtime) {
        var modeConfig = StealModeConfig.from(runtime.cfg());
        var arenaConfig = StealArenaConfig.from(session.arena());
        var match = new StealMatch(runtime, session, modeConfig, arenaConfig);
        return new ModeLogic(
                new StealRules(runtime, session, match),
                new StealDefinition(match),
                new StealPlayerFlow(runtime, match, match.getLobby()),
                match
        );
    }

}
