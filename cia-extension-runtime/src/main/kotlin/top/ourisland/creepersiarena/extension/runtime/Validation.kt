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

    fun <T> unique(path: String, values: Iterable<T>): Set<T> = buildSet {
        for (value in values) {
            if (!add(value)) errors += "$path: duplicate $value"
        }
    }

    fun ids(kind: String, values: Iterable<ContentId>): Set<ContentId> =
        unique(kind, values).onEach { id ->
            if (id.namespace != namespace) {
                errors += "$kind/${id.path}: foreign namespace"
            }
        }

    if (namespace.value in RESERVED_NAMESPACES) {
        errors += "namespace: reserved ${namespace.value}"
    }

    val modeIds = ids("modes", modes.map { it.id().key })
    val skillIds = ids("skills", skills.map { it.id })
    val jobIds = ids("jobs", jobs.map { it.id })
    val skillOwners = skills.associate { it.id to it.job }

    for (skill in skills) {
        if (skill.job != null && skill.job !in jobIds) {
            errors += "skills/${skill.id.path}: unknown job ${skill.job}"
        }
    }

    for (job in jobs) {
        val path = "jobs/${job.id.path}"
        unique("$path/skills", job.skills.map { it.skill })
        unique("$path/slots", job.skills.map { it.slot } + job.equipment.map { it.slot })

        for (mode in job.modes) {
            if (mode.key !in modeIds) {
                errors += "$path: unknown mode ${mode.key.path}"
            }
        }
        for ((skill, slot) in job.skills) {
            if (skill !in skillIds) errors += "$path: unknown skill ${skill.path}"
            val owner = skillOwners[skill]
            if (owner != null && owner != job.id) errors += "$path: skill belongs to ${owner.path}"
            if (slot !in 0..8) errors += "$path: invalid hotbar slot $slot"
        }
        for ((key, amount, slot) in job.equipment) {
            if (!material.matches(key) || amount !in 1..64 || slot !in 0..40) {
                errors += "$path: invalid item $key at $slot"
            }
        }
    }

    val handlers = unique("effects", effects.map { it.type })
    for (type in handlers) {
        if (type.classLoader !== loader) errors += "effects/${type.name}: foreign handler type"
        if (type in occupied) errors += "effects/${type.name}: already registered"
    }
    for (type in unique("requiredEffects", requiredEffects)) {
        if (type !in handlers) errors += "effects/${type.name}: missing handler"
    }

    for (path in unique("resources", resources)) {
        val isInvalidPath = '\\' in path || path.split('/').any { it in INVALID_PATH_SEGMENTS }
        if (isInvalidPath || !resourceExists(path)) {
            errors += "resources/$path: invalid or missing resource"
        }
    }

    unique("settings", settings.map { it.key })
    for ((key, minimum, maximum, defaultValue) in settings) {
        if (key.isBlank() || minimum > maximum || defaultValue !in minimum..maximum) {
            errors += "settings/$key: invalid schema or default"
        }
    }

    require(errors.isEmpty()) { errors.sorted().joinToString("\n") }
}

private val material = Regex("[a-z0-9._-]+:[a-z0-9._/-]+")
