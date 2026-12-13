package top.ourisland.creepersiarena.defaultcontent.game.mode.battle;

import top.ourisland.creepersiarena.api.annotation.CiaModeDef;
import top.ourisland.creepersiarena.api.game.GameSession;
import top.ourisland.creepersiarena.api.game.mode.GameRuntime;
import top.ourisland.creepersiarena.api.game.mode.IGameMode;
import top.ourisland.creepersiarena.api.game.mode.ModeLogic;
import top.ourisland.creepersiarena.defaultcontent.game.mode.battle.config.BattleModeConfig;

@CiaModeDef(id = "cia:battle")
public final class BattleMode implements IGameMode {

    @Override
    public ModeLogic createLogic(GameSession session, GameRuntime runtime) {
        var config = BattleModeConfig.from(runtime.cfg());
        var match = new BattleMatch(runtime, session, config);
        var definition = new BattleDefinition(match);
        return new ModeLogic(definition, definition, definition, match);
    }

}
