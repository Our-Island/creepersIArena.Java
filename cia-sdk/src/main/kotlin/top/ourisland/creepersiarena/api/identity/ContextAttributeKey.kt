package top.ourisland.creepersiarena.api.identity

import top.ourisland.creepersiarena.game.api.ContentId

class ContextAttributeKey<T> internal constructor(
    private val scope: ExtensionContextAttributes,
    override val key: ContentId,
    @get:JvmName("type") val type: Class<T>
) : CiaResourceId {

    @get:JvmName("owner")
    val owner: RegistrationOwner get() = scope.owner

    init {
        require(owner.namespace() == key.namespace) {
            "Context attribute key namespace ${key.namespace} is not owned by $owner"
        }
    }

    override fun equals(other: Any?): Boolean =
        other is ContextAttributeKey<*>
                && scope === other.scope
                && key == other.key
                && type == other.type

    override fun hashCode(): Int =
        31 * (31 * System.identityHashCode(scope) + key.hashCode()) + type.hashCode()

    override fun toString(): String =
        "$key<${type.name}>"

}
