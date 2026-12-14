package top.ourisland.creepersiarena.paper.api

import org.bukkit.NamespacedKey
import org.bukkit.persistence.PersistentDataContainer
import org.bukkit.persistence.PersistentDataType
import top.ourisland.creepersiarena.api.identity.CiaResourceId
import top.ourisland.creepersiarena.game.api.ContentId
import java.util.function.Function

object CiaIdPdcCodec {

    @JvmStatic
    fun write(container: PersistentDataContainer, field: NamespacedKey, id: CiaResourceId) {
        container.set(field, PersistentDataType.STRING, id.asString())
    }

    @JvmStatic
    fun <T : CiaResourceId> read(
        container: PersistentDataContainer,
        field: NamespacedKey,
        factory: Function<ContentId, T>
    ): T? {
        val raw = container.get(field, PersistentDataType.STRING) ?: return null
        return factory.apply(ContentId.parse(raw))
    }

}
