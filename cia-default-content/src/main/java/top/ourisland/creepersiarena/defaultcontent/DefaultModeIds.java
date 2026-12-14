package top.ourisland.creepersiarena.defaultcontent;

import top.ourisland.creepersiarena.game.api.GameModeId;

public final class DefaultModeIds {

    public static final String BATTLE_VALUE = "cia:battle";
    public static final String STEAL_VALUE = "cia:steal";

    public static final GameModeId BATTLE = new GameModeId(DefaultContentIds.key("battle"));
    public static final GameModeId STEAL = new GameModeId(DefaultContentIds.key("steal"));

    private DefaultModeIds() {
    }

}
