package top.ourisland.creepersiarena.api.identity

object CiaKeySyntax {

    private val namespacePattern = Regex("[a-z0-9][a-z0-9_-]*")
    private val pathPattern = Regex("[a-z0-9][a-z0-9_-]*(/[a-z0-9][a-z0-9_-]*)*")

    @JvmRecord
    data class Parsed(val namespace: String, val path: String)

    @JvmStatic
    fun parse(raw: String): Parsed {
        val separator = raw.indexOf(':')
        require(separator in 1 until raw.lastIndex && separator == raw.lastIndexOf(':')) {
            "Expected namespaced CIA id: $raw"
        }
        val namespace = raw.substring(0, separator)
        val path = raw.substring(separator + 1)
        requireNamespace(namespace)
        requirePath(path)
        return Parsed(namespace, path)
    }

    @JvmStatic
    fun requireNamespace(value: String) {
        require(namespacePattern.matches(value)) { "Invalid CIA namespace: $value" }
    }

    @JvmStatic
    fun requirePath(value: String) {
        require(pathPattern.matches(value)) { "Invalid CIA resource path: $value" }
    }

}
