package top.ourisland.creepersiarena.api.identity

object CiaConfigPaths {

    @JvmStatic
    fun section(id: CiaResourceId): String =
        "${id.namespace().value}.${id.path().replace('/', '.')}"

}
