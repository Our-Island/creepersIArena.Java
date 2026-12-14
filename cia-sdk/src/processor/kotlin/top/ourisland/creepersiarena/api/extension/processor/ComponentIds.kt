package top.ourisland.creepersiarena.api.extension.processor

import top.ourisland.creepersiarena.api.identity.CiaKeySyntax

internal class ComponentIds(private val namespace: String) {

    private data class ComponentKey(val kind: String, val id: String)

    private val seen = mutableSetOf<ComponentKey>()

    fun errors(
        kind: String,
        id: String,
        job: String? = null
    ): List<String> = buildList {
        val componentPath = validatePath(id, kind)
        if (!seen.add(ComponentKey(kind, id))) {
            add("Duplicate $kind id: $id")
        }

        if (job != null) {
            val ownerPath = validatePath(job, "skill job")
            if (componentPath == null || ownerPath == null) return@buildList
            if (!componentPath.startsWith("$ownerPath/")) {
                add("Skill id must be nested below its owning job path: $id is not below $job")
            }
        }
    }

    private fun MutableList<String>.validatePath(value: String, label: String): String? {
        val parsed = try {
            CiaKeySyntax.parse(value)
        } catch (_: IllegalArgumentException) {
            add("Invalid $label id, expected strict namespace:path form: $value")
            return null
        }

        if (parsed.namespace != namespace) {
            add("$label id namespace must equal extension namespace '$namespace': $value")
            return null
        }

        return parsed.path
    }

}
