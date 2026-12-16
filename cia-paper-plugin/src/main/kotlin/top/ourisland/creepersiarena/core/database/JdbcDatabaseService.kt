package top.ourisland.creepersiarena.core.database

import org.bukkit.plugin.Plugin
import org.slf4j.Logger
import top.ourisland.creepersiarena.api.database.DatabaseType
import top.ourisland.creepersiarena.api.database.IDatabaseService
import top.ourisland.creepersiarena.api.database.IDatabaseWork
import top.ourisland.creepersiarena.core.config.model.GlobalConfig
import java.io.PrintWriter
import java.net.URLEncoder
import java.nio.charset.StandardCharsets
import java.nio.file.Files
import java.nio.file.Path
import java.sql.Connection
import java.sql.DriverManager
import java.sql.SQLException
import java.util.*
import java.util.concurrent.CompletableFuture
import java.util.concurrent.CompletionException
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import javax.sql.DataSource

class JdbcDatabaseService(
    private val plugin: Plugin?,
    private val logger: Logger,
    config: GlobalConfig.Database? = null,
) : IDatabaseService {

    private val config = config ?: GlobalConfig.Database.defaults()
    val names = DatabaseNames(this.config.tablePrefix)
    private val jdbcUrl = buildJdbcUrl()
    private val properties = buildProperties()
    private val ready = AtomicBoolean()
    private val dataSource: DataSource
    private val workers: DatabaseWorkers

    init {
        loadDriver()
        workers = DatabaseWorkers(
            this.config.executorThreads,
            this.config.executorQueueSize
        )
        dataSource = createHikariDataSource()
    }

    private fun buildJdbcUrl(): String =
        with(config) {
            when (type) {
                DatabaseType.MYSQL,
                DatabaseType.POSTGRESQL -> {
                    val scheme = if (type == DatabaseType.MYSQL) "mysql" else "postgresql"
                    "jdbc:$scheme://$host:$port/${database.trim()}${query(parameters)}"
                }

                DatabaseType.SQLITE ->
                    "jdbc:sqlite:${resolveFile(file).toAbsolutePath()}"

                DatabaseType.H2 ->
                    "jdbc:h2:file:${resolveFile(file).toAbsolutePath()};" +
                            "DATABASE_TO_UPPER=false${semicolonParameters(parameters)}"
            }
        }

    private fun buildProperties() =
        Properties().apply {
            if (config.username.isNotBlank()) setProperty("user", config.username)
            if (config.password.isNotBlank()) setProperty("password", config.password)
        }

    private fun loadDriver() {
        val driver = when (config.type) {
            DatabaseType.MYSQL -> "com.mysql.cj.jdbc.Driver"
            DatabaseType.POSTGRESQL -> "org.postgresql.Driver"
            DatabaseType.SQLITE -> "org.sqlite.JDBC"
            DatabaseType.H2 -> "org.h2.Driver"
        }
        try {
            Class.forName(driver)
        } catch (_: ClassNotFoundException) {
            logger.warn(
                "[Database] JDBC driver {} is not available yet. Paper's plugin loader should " +
                        "download it before runtime class loading completes.",
                driver,
            )
        }
    }

    private fun createHikariDataSource(): DataSource {
        try {
            val configClass = Class.forName("com.zaxxer.hikari.HikariConfig")
            val hikariConfig = configClass.getConstructor().newInstance()
            fun set(
                name: String,
                type: Class<*>,
                value: Any
            ) {
                configClass
                        .getMethod(name, type)
                        .invoke(hikariConfig, value)
            }

            val size = when (config.type) {
                DatabaseType.SQLITE -> 1
                else -> config.poolSize.coerceAtLeast(1)
            }
            set(
                "setPoolName",
                String::class.java,
                "CreepersIArena-${config.type}"
            )
            set(
                "setJdbcUrl",
                String::class.java,
                jdbcUrl
            )
            set(
                "setMaximumPoolSize",
                Int::class.java,
                size
            )
            set(
                "setMinimumIdle",
                Int::class.java,
                size
            )
            set(
                "setConnectionTimeout",
                Long::class.java,
                config.connectionTimeoutMs.coerceAtLeast(1000L)
            )
            set(
                "setAutoCommit",
                Boolean::class.java,
                true
            )
            properties.stringPropertyNames().forEach {
                configClass
                        .getMethod(
                            "addDataSourceProperty",
                            String::class.java,
                            Any::class.java
                        )
                        .invoke(
                            hikariConfig,
                            it,
                            properties.getProperty(it)
                        )
            }
            return Class
                    .forName("com.zaxxer.hikari.HikariDataSource")
                    .getConstructor(configClass)
                    .newInstance(hikariConfig) as DataSource
        } catch (t: Throwable) {
            logger.warn(
                "[Database] HikariCP is unavailable; falling back to direct DriverManager " +
                        "connections. This is intended only for tests/dev runs. Cause: {}",
                t.message,
            )
            return DriverManagerDataSource(jdbcUrl, properties)
        }
    }

    private fun query(parameters: Map<String, String>): String =
        when {
            parameters.isEmpty() -> ""
            else -> parameters.entries.joinToString("&", prefix = "?") { (key, value) ->
                "${urlEncode(key)}=${urlEncode(value)}"
            }
        }

    private fun resolveFile(raw: String): Path {
        val path = Path.of(raw.trim().ifEmpty { "database/creepersiarena.db" })
        val file = when {
            path.isAbsolute -> path
            else -> requireNotNull(plugin).dataFolder.toPath().resolve(path)
        }
        return file.also(::ensureParent)
    }

    private fun ensureParent(path: Path) {
        try {
            val parent = path.parent
            if (parent != null) {
                Files.createDirectories(parent)
            }
        } catch (e: Exception) {
            logger.warn(
                "[Database] Failed to create database folder for {}: {}",
                path,
                e.message,
                e,
            )
        }
    }

    private fun semicolonParameters(parameters: Map<String, String>) =
        parameters.entries.joinToString("") { (key, value) -> ";$key=$value" }

    private fun urlEncode(raw: String): String =
        URLEncoder.encode(raw, StandardCharsets.UTF_8)

    override fun type(): DatabaseType =
        config.type

    override fun ready(): Boolean =
        ready.get()

    override fun tablePrefix(): String =
        names.tablePrefix

    override fun <T> read(work: IDatabaseWork<T>): CompletableFuture<T> =
        workers.read { runConnectionWork(work) }

    override fun <T> write(work: IDatabaseWork<T>): CompletableFuture<T> =
        workers.write { runConnectionWork(work) }

    override fun <T> transaction(work: IDatabaseWork<T>): CompletableFuture<T> =
        workers.write { runTransactionWork(work) }

    fun <T> runTransactionWork(work: IDatabaseWork<T>): T {
        try {
            connection().use {
                val autoCommit = it.autoCommit
                var failure: Throwable? = null
                it.autoCommit = false
                try {
                    val out = work.run(it)
                    it.commit()
                    return out
                } catch (t: Throwable) {
                    failure = t
                    try {
                        it.rollback()
                    } catch (rollback: SQLException) {
                        t.addSuppressed(rollback)
                    }
                    throw t
                } finally {
                    try {
                        it.autoCommit = autoCommit
                    } catch (restore: SQLException) {
                        if (failure == null) throw restore
                        failure.addSuppressed(restore)
                    }
                }
            }
        } catch (t: Throwable) {
            throw CompletionException(t)
        }
    }

    private fun <T> runConnectionWork(work: IDatabaseWork<T>): T {
        try {
            connection().use {
                return work.run(it)
            }
        } catch (e: Exception) {
            throw CompletionException(e)
        }
    }

    fun connection(): Connection {
        val connection = dataSource.connection
        try {
            configureConnection(connection)
            return connection
        } catch (failure: SQLException) {
            try {
                connection.close()
            } catch (closeFailure: SQLException) {
                failure.addSuppressed(closeFailure)
            }
            throw failure
        }
    }

    private fun configureConnection(connection: Connection) {
        if (config.type != DatabaseType.SQLITE) {
            return
        }

        connection.createStatement().use {
            it.execute("PRAGMA foreign_keys = ON")
            it.execute(
                "PRAGMA busy_timeout = ${config.busyTimeoutMs.coerceAtLeast(1)}",
            )
            if (config.journalMode.isNotBlank()) {
                it.execute("PRAGMA journal_mode = ${config.journalMode}")
            }
            if (config.synchronous.isNotBlank()) {
                it.execute("PRAGMA synchronous = ${config.synchronous}")
            }
        }
    }

    fun <T> supplyAsync(work: () -> T): CompletableFuture<T> =
        workers.read { work() }

    fun runMigration(work: () -> Unit) {
        try {
            workers.write { work() }.get(30, TimeUnit.SECONDS)
        } catch (failure: InterruptedException) {
            Thread.currentThread().interrupt()
            throw IllegalStateException("Interrupted while waiting for database task", failure)
        } catch (failure: Exception) {
            throw IllegalStateException("Database task failed", failure)
        }
    }

    fun runAsync(work: () -> Unit): CompletableFuture<Unit> =
        workers.write(work)

    fun shutdown(flush: (() -> Unit)? = null) {
        ready(false)
        val pool = dataSource as? AutoCloseable
        pool.use {
            val result = workers.use { flush?.let(it::finish) }
            if (result != null) {
                check(result.isDone) { "Final database flush timed out" }
                result.join()
            }
        }
    }

    fun ready(value: Boolean) {
        ready.set(value)
    }

    private class DriverManagerDataSource(
        private val jdbcUrl: String,
        private val properties: Properties,
    ) : DataSource {

        override fun getConnection(): Connection =
            DriverManager.getConnection(jdbcUrl, properties)

        override fun getConnection(username: String?, password: String?): Connection {
            val props = Properties()
            props.putAll(properties)
            if (username != null) {
                props.setProperty("user", username)
            }
            if (password != null) {
                props.setProperty("password", password)
            }
            return DriverManager.getConnection(jdbcUrl, props)
        }

        override fun getLogWriter(): PrintWriter? =
            DriverManager.getLogWriter()

        override fun setLogWriter(out: PrintWriter?) {
            DriverManager.setLogWriter(out)
        }

        override fun getParentLogger(): java.util.logging.Logger =
            java.util.logging.Logger.getGlobal()

        override fun <T> unwrap(iface: Class<T>): T {
            throw SQLException("Not a wrapper")
        }

        override fun isWrapperFor(iface: Class<*>): Boolean =
            false

        override fun setLoginTimeout(seconds: Int) {
            DriverManager.setLoginTimeout(seconds)
        }

        override fun getLoginTimeout(): Int =
            DriverManager.getLoginTimeout()

    }

}
