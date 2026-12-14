package top.ourisland.creepersiarena.api.database

import java.util.concurrent.CompletableFuture

interface IDatabaseService {

    fun type(): DatabaseType

    fun ready(): Boolean

    fun tablePrefix(): String

    fun <T> read(work: IDatabaseWork<T>): CompletableFuture<T>

    fun <T> write(work: IDatabaseWork<T>): CompletableFuture<T>

    fun <T> transaction(work: IDatabaseWork<T>): CompletableFuture<T>

}
