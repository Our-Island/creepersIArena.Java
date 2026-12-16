package top.ourisland.creepersiarena.core.database

import top.ourisland.creepersiarena.game.api.ContentId
import top.ourisland.creepersiarena.game.api.Namespace
import java.sql.PreparedStatement
import java.sql.ResultSet

object CiaKeySql {

    fun bindNullable(
        statement: PreparedStatement,
        namespaceIndex: Int,
        pathIndex: Int,
        key: ContentId?,
    ) {
        if (key == null) {
            statement.setString(namespaceIndex, null)
            statement.setString(pathIndex, null)
            return
        }
        bind(statement, namespaceIndex, pathIndex, key)
    }

    fun bind(
        statement: PreparedStatement,
        namespaceIndex: Int,
        pathIndex: Int,
        key: ContentId,
    ) {
        statement.setString(namespaceIndex, key.namespace.value)
        statement.setString(pathIndex, key.path)
    }

    fun read(
        result: ResultSet,
        namespaceColumn: String,
        pathColumn: String,
    ): ContentId =
        read(
            result.getString(namespaceColumn),
            result.getString(pathColumn),
        )

    fun read(namespace: String?, path: String?): ContentId {
        require(!(namespace == null || path == null)) {
            "CIA id namespace/path columns must both be non-null"
        }
        return ContentId(Namespace(namespace), path)
    }

    fun read(
        result: ResultSet,
        namespaceIndex: Int,
        pathIndex: Int
    ): ContentId =
        read(
            result.getString(namespaceIndex),
            result.getString(pathIndex),
        )

    fun readNullable(namespace: String?, path: String?): ContentId? =
        when {
            namespace == null && path == null ->
                null

            namespace == null || path == null ->
                throw IllegalArgumentException(
                    "CIA id namespace/path columns must either both be null or both be set",
                )

            else -> read(namespace, path)
        }

}
