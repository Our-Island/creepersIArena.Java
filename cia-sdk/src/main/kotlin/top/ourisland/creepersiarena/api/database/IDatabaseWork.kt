package top.ourisland.creepersiarena.api.database

import java.sql.Connection

fun interface IDatabaseWork<T> {

    @Throws(Exception::class)
    fun run(connection: Connection): T

}
