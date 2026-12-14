package top.ourisland.creepersiarena.paper.api

import org.bukkit.event.Listener
import org.bukkit.plugin.Plugin
import top.ourisland.creepersiarena.api.identity.RegistrationOwner

interface PaperContent {

    enum class Installation {

        COPY_IF_MISSING,
        MERGE_YAML,
        MERGE_PROPERTIES

    }

    fun owner(): RegistrationOwner

    fun plugin(): Plugin

    /** Request a resource during onLoad. Existing user values take priority. */
    fun resource(
        source: String,
        target: String,
        installation: Installation
    )

    fun components(packageName: String)

    fun listen(vararg listeners: Listener)

}
