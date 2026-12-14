package top.ourisland.creepersiarena.extension.runtime

import top.ourisland.creepersiarena.extension.api.Descriptor
import top.ourisland.creepersiarena.extension.api.ExtensionDefinition
import top.ourisland.creepersiarena.game.api.ContentId
import top.ourisland.creepersiarena.game.api.GameEffect

private val RESERVED_NAMESPACES = setOf("core", "minecraft")
private val INVALID_PATH_SEGMENTS = setOf("", ".", "..")

internal fun ExtensionDefinition.validate(
    descriptor: Descriptor,
    loader: ClassLoader,
    occupied: Set<Class<out GameEffect>>,
    resourceExists: (String) -> Boolean,
    registrationErrors: List<String>,
) {
    val errors = registrationErrors.toMutableList()
    val namespace = descriptor.namespace

    fun <T> unique(path: String, values: Iterable<T>): Set<T> =
        buildSet {
            values.forEach {
                if (!add(it)) errors += "$path: duplicate $it"
            }
        }

    fun ids(kind: String, values: Iterable<ContentId>): Set<ContentId> =
        unique(kind, values).onEach {
            if (it.namespace != namespace) {
                errors += "$kind/${it.path}: foreign namespace"
            }
        }

    if (namespace.value in RESERVED_NAMESPACES) {
        errors += "namespace: reserved ${namespace.value}"
    }

    val modeIds = ids("modes", modes.map { it.id().key })
    val skillIds = ids("skills", skills.map { it.id })
    val jobIds = ids("jobs", jobs.map { it.id })
    val skillOwners = skills.associate { it.id to it.job }

    skills.forEach {
        if (it.job != null && it.job !in jobIds) {
            errors += "skills/${it.id.path}: unknown job ${it.job}"
        }
    }

    jobs.forEach { job ->
        val path = "jobs/${job.id.path}"
        unique(
            "$path/skills",
            job.skills.map { it.skill }
        )
        unique(
            "$path/slots",
            job.skills.map { it.slot } + job.equipment.map { it.slot }
        )

        job.modes.forEach {
            if (it.key !in modeIds) {
                errors += "$path: unknown mode ${it.key.path}"
            }
        }
        job.skills.forEach { (skill, slot) ->
            if (skill !in skillIds)
                errors += "$path: unknown skill ${skill.path}"
            val owner = skillOwners[skill]
            if (owner != null && owner != job.id)
                errors += "$path: skill belongs to ${owner.path}"
            if (slot !in 0..8)
                errors += "$path: invalid hotbar slot $slot"
        }
        job.equipment.forEach { (key, amount, slot) ->
            if (!material.matches(key) || amount !in 1..64 || slot !in 0..40) {
                errors += "$path: invalid item $key at $slot"
            }
        }
    }

    val handlers = unique("effects", effects.map { it.type })
    handlers.forEach {
        if (it.classLoader !== loader)
            errors += "effects/${it.name}: foreign handler type"
        if (it in occupied)
            errors += "effects/${it.name}: already registered"
    }
    unique("requiredEffects", requiredEffects).forEach {
        if (it !in handlers)
            errors += "effects/${it.name}: missing handler"
    }

    unique("resources", resources).forEach { path ->
        val isInvalidPath = '\\' in path || path.split('/').any { it in INVALID_PATH_SEGMENTS }
        if (isInvalidPath || !resourceExists(path)) {
            errors += "resources/$path: invalid or missing resource"
        }
    }

    unique("settings", settings.map { it.key })
    settings.forEach { (key, minimum, maximum, defaultValue) ->
        if (key.isBlank() || minimum > maximum || defaultValue !in minimum..maximum) {
            errors += "settings/$key: invalid schema or default"
        }
    }

    require(errors.isEmpty()) { errors.sorted().joinToString("\n") }
}

private val material = Regex("[a-z0-9._-]+:[a-z0-9._/-]+")
