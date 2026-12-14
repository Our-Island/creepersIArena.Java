package top.ourisland.creepersiarena.core.identity;

import top.ourisland.creepersiarena.game.api.ContentId;
import top.ourisland.creepersiarena.game.api.Namespace;

import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.Objects;
import org.jspecify.annotations.NonNull;

/**
 * Canonical JDBC codec for CIA resource ids stored as namespace/path column pairs.
 */
public final class CiaKeySql {

    private CiaKeySql() {
    }

    public static void bindNullable(
            @NonNull PreparedStatement statement,
            int namespaceIndex,
            int pathIndex,
            ContentId key
    ) throws SQLException {
        Objects.requireNonNull(statement, "statement is marked non-null but is null");
        if (key == null) {
            statement.setString(namespaceIndex, null);
            statement.setString(pathIndex, null);
            return;
        }
        bind(statement, namespaceIndex, pathIndex, key);
    }

    public static void bind(
            @NonNull PreparedStatement statement,
            int namespaceIndex,
            int pathIndex,
            @NonNull ContentId key
    ) throws SQLException {
        Objects.requireNonNull(statement, "statement is marked non-null but is null");
        Objects.requireNonNull(key, "key is marked non-null but is null");
        statement.setString(namespaceIndex, key.namespace().value());
        statement.setString(pathIndex, key.path());
    }

    public static ContentId read(
            @NonNull ResultSet result,
            String namespaceColumn,
            String pathColumn
    ) throws SQLException {
        Objects.requireNonNull(result, "result is marked non-null but is null");
        return read(result.getString(namespaceColumn), result.getString(pathColumn));
    }

    public static ContentId read(String namespace, String path) {
        if (namespace == null || path == null) {
            throw new IllegalArgumentException("CIA id namespace/path columns must both be non-null");
        }
        return new ContentId(new Namespace(namespace), path);
    }

    public static ContentId read(
            @NonNull ResultSet result,
            int namespaceIndex,
            int pathIndex
    ) throws SQLException {
        Objects.requireNonNull(result, "result is marked non-null but is null");
        return read(result.getString(namespaceIndex), result.getString(pathIndex));
    }

    public static ContentId readNullable(String namespace, String path) {
        if (namespace == null && path == null) {
            return null;
        }
        if (namespace == null || path == null) {
            throw new IllegalArgumentException(
                    "CIA id namespace/path columns must either both be null or both be set");
        }
        return read(namespace, path);
    }

}
