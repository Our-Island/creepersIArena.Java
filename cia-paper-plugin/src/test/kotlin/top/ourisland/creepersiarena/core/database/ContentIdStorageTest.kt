package top.ourisland.creepersiarena.core.database

import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.ValueSource
import top.ourisland.creepersiarena.game.api.ContentId
import java.sql.DriverManager

class ContentIdStorageTest {

    @ParameterizedTest
    @ValueSource(strings = ["jdbc:h2:mem:", "jdbc:sqlite::memory:"])
    fun preservesSplitKeysAndDistinguishesMissingFromIncompleteIds(url: String) {
        val key = ContentId.parse("my_extension:item-a/child_2")
        DriverManager.getConnection(url).use { connection ->
            connection.createStatement().use {
                it.executeUpdate("CREATE TABLE keys_test (ns VARCHAR(64), path VARCHAR(128))")
                it.executeUpdate("INSERT INTO keys_test VALUES ('my_extension', 'item-a/child_2')")
                it.executeQuery("SELECT path, ns FROM keys_test").use { rows ->
                    assertTrue(rows.next())
                    assertEquals(
                        key,
                        CiaKeySql.read(rows, "ns", "path")
                    )
                    assertEquals(
                        key,
                        CiaKeySql.read(rows, 2, 1)
                    )
                }
            }

            connection.prepareStatement("INSERT INTO keys_test VALUES (?, ?)").use {
                CiaKeySql.bind(it, 1, 2, key)
                it.executeUpdate()
                CiaKeySql.bindNullable(it, 1, 2, null)
                it.executeUpdate()
            }

            connection.createStatement().use {
                it.executeQuery("SELECT ns, path FROM keys_test").use { rows ->
                    val keys = buildList {
                        while (rows.next()) {
                            add(
                                CiaKeySql.readNullable(
                                    rows.getString(1),
                                    rows.getString(2)
                                )
                            )
                        }
                    }
                    assertEquals(2, keys.count { it == key })
                    assertEquals(1, keys.count { it == null })
                }
            }
        }
        assertThrows(IllegalArgumentException::class.java) {
            CiaKeySql.readNullable(null, key.path)
        }
        assertThrows(IllegalArgumentException::class.java) {
            CiaKeySql.readNullable(key.namespace.value, null)
        }
    }

}
