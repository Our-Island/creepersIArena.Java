package top.ourisland.creepersiarena.api.annotation

@MustBeDocumented
@Target(AnnotationTarget.CLASS)
@Retention(AnnotationRetention.RUNTIME)
annotation class CiaJobDef(
    val id: String,
    val enabledByDefault: Boolean = true
)
