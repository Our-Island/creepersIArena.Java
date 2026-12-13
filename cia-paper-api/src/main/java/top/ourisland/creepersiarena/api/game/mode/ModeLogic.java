package top.ourisland.creepersiarena.api.game.mode;

public record ModeLogic(
        IModeRules rules,
        IModeTimeline timeline,
        IModePlayerFlow playerFlow,
        Events events
) {

    public ModeLogic(IModeRules rules, IModeTimeline timeline) {
        this(rules, timeline, IModePlayerFlow.DEFAULT);
    }

    public ModeLogic(IModeRules rules, IModeTimeline timeline, IModePlayerFlow playerFlow) {
        this(rules, timeline, playerFlow, null);
    }

    public ModeLogic {
        if (playerFlow == null) {
            playerFlow = IModePlayerFlow.DEFAULT;
        }
    }

    /** The endpoint belongs to this session and expires when the host stops it. */
    public interface Events {

    }

}
