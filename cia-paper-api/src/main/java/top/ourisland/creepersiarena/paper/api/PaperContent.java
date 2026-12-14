package top.ourisland.creepersiarena.paper.api;

import org.bukkit.event.Listener;
import org.bukkit.plugin.Plugin;
import top.ourisland.creepersiarena.api.identity.RegistrationOwner;

public interface PaperContent {

    enum Installation {
        COPY_IF_MISSING,
        MERGE_YAML,
        MERGE_PROPERTIES
    }

    RegistrationOwner owner();

    Plugin plugin();

    /** Request a declared extension resource during onLoad. Existing user values take priority. */
    void resource(String source, String target, Installation installation);

    void components(String packageName);

    void listen(Listener... listeners);

}
