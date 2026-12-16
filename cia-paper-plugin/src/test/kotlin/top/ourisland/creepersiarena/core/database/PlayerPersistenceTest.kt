package top.ourisland.creepersiarena.core.database

import net.kyori.adventure.text.Component
import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.EnumSource
import org.slf4j.LoggerFactory
import top.ourisland.creepersiarena.api.database.DatabaseType
import top.ourisland.creepersiarena.api.economy.*
import top.ourisland.creepersiarena.api.economy.cosmetic.CosmeticId
import top.ourisland.creepersiarena.api.economy.cosmetic.CosmeticSlot
import top.ourisland.creepersiarena.api.economy.cosmetic.ICosmetic
import top.ourisland.creepersiarena.api.economy.store.StoreId
import top.ourisland.creepersiarena.api.economy.store.StoreItemId
import top.ourisland.creepersiarena.api.game.death.DeathCauseId
import top.ourisland.creepersiarena.api.game.death.DeathMessageLabel
import top.ourisland.creepersiarena.core.ability.AbilityContextFactory
import top.ourisland.creepersiarena.core.ability.AbilityGate
import top.ourisland.creepersiarena.core.ability.AbilityService
import top.ourisland.creepersiarena.core.config.model.GlobalConfig
import top.ourisland.creepersiarena.core.economy.CurrencyRegistry
import top.ourisland.creepersiarena.core.economy.WalletRepository
import top.ourisland.creepersiarena.core.economy.WalletService
import top.ourisland.creepersiarena.core.economy.cosmetic.CosmeticRegistry
import top.ourisland.creepersiarena.core.economy.cosmetic.CosmeticService
import top.ourisland.creepersiarena.core.economy.store.StorePurchaseRepository
import top.ourisland.creepersiarena.core.game.death.DeathRecord
import top.ourisland.creepersiarena.core.game.death.PersistentStatsRepository
import top.ourisland.creepersiarena.core.identity.NamespaceRegistry
import top.ourisland.creepersiarena.core.player.PlayerDataParticipant
import top.ourisland.creepersiarena.core.player.PlayerDataService
import top.ourisland.creepersiarena.core.player.PlayerPreferenceRepository
import top.ourisland.creepersiarena.core.player.PlayerRepository
import top.ourisland.creepersiarena.game.api.GameModeId
import java.nio.file.Path
import java.util.*
import java.util.concurrent.CountDownLatch
import java.util.concurrent.ExecutionException
import java.util.concurrent.TimeUnit
import kotlin.io.path.writeText

class PlayerPersistenceTest {

    @TempDir
    lateinit var dir: Path

    private val logger = LoggerFactory.getLogger(javaClass)
    private val namespaces = NamespaceRegistry()
    private val owner = namespaces.coreOwner()
    private val player = UUID.randomUUID()
    private val coin = CurrencyId.parse("core:coin")
    private val trail = CosmeticId.parse("core:trail")
    private val slot = CosmeticSlot.PARTICLE_TRAIL

    private fun withDatabase(type: DatabaseType, action: (JdbcDatabaseService) -> Unit) {
        val settings = GlobalConfig.Database.defaults().copy(
            file = dir.resolve("game").toAbsolutePath().toString(),
            type = type,
            tablePrefix = "fixture_",
        )
        val database = JdbcDatabaseService(null, logger, settings)
        try {
            val migrations = DatabaseMigrationRegistry()
            migrations.registerMigration(owner, CoreSchemaMigration())
            migrations.registerMigration(owner, CorePreferenceSchemaMigration())
            DatabaseMigrationRunner(database, migrations, settings, logger).runAll()
            action(database)
        } finally {
            database.shutdown()
        }
    }

    private fun JdbcDatabaseService.drain() {
        runAsync {}.get(10, TimeUnit.SECONDS)
    }

    @ParameterizedTest
    @EnumSource(DatabaseType::class, names = ["SQLITE", "H2"])
    fun walletHistoryCosmeticsAndPreferencesSurviveReconnectAndRestart(type: DatabaseType) {
        val file = dir.resolve("config.yml")
        file.writeText(
            /* language=YAML */ "game: { abilities: { core: { currency: { enabled: true, default-active: true } } } }"
        )
        val gate = AbilityGate(
            AbilityService(logger, file, null, namespaces),
            AbilityContextFactory(null),
        )
        val currencies = CurrencyRegistry(logger, namespaces)
        currencies.registerCurrency(owner, object : ICurrency {
            override fun id() = coin
            override fun displayName() = Component.empty()
            override fun icon() = error("Unexpected icon request")
        })
        val registry = CosmeticRegistry(logger, namespaces)
        registry.registerCosmetic(owner, object : ICosmetic {
            override fun id() = trail
            override fun slot() = slot
            override fun displayName() = Component.empty()
            override fun icon() = error("Unexpected icon request")
        })
        val reason = WalletChangeReason.command("test")
        val preferences = PlayerPreferenceRepository.PlayerPreferences(
            particlesEnabled = false,
            scoreboardEnabled = true
        )
        withDatabase(type) { db ->
            val data = PlayerDataService(logger, db)
            val wallet = WalletService(logger, db, data, currencies, gate)
            data.registerParticipant(wallet)
            val cosmetics = CosmeticService(logger, db, data, registry, gate)
            data.registerParticipant(cosmetics)
            data.loadAsync(player, "one")
            db.drain()
            assertTrue(wallet.loaded(player))
            val cost = CurrencyCost.of(CurrencyAmount(coin, 50))
            assertEquals(50L, wallet.withdraw(player, cost, reason).missingAmounts[coin])
            wallet.set(player, CurrencyAmount(coin, Long.MAX_VALUE - 1), reason)
            val result = wallet.deposit(player, CurrencyAmount(coin, 10), reason)
            assertEquals(Long.MAX_VALUE, result.afterBalances[coin])
            assertTrue(wallet.withdraw(player, cost, reason).success)

            assertFalse(cosmetics.select(player, slot, trail))
            cosmetics.unlock(player, trail)
            assertTrue(cosmetics.select(player, slot, trail))
            StorePurchaseRepository(db, logger).recordPurchaseAsync(
                player,
                StoreId.parse("core:shop"),
                StoreItemId.parse("core:trail"),
                null,
                "PURCHASED",
            )
            data.saveAndUnloadAsync(player)
            assertFalse(data.loaded(player))
            data.loadAsync(player, "two")
            db.drain()
            assertEquals(Long.MAX_VALUE - 50, wallet.balance(player, coin))
            assertEquals(trail, cosmetics.selected(player, slot))
            cosmetics.clearSelection(player, slot)
            data.flushDirtyAsync()
            db.drain()
            PlayerPreferenceRepository(db).save(player, preferences)
            PlayerRepository(db).setLanguage(player, "en_us")
            db.shutdown()
            val rejected = wallet.deposit(player, CurrencyAmount(coin, 1), reason)
            assertFalse(rejected.success)
            assertEquals(Long.MAX_VALUE - 50, wallet.balance(player, coin))
            assertFalse(cosmetics.select(player, slot, trail))
            assertNull(cosmetics.selected(player, slot))
        }

        withDatabase(type) { db ->
            val repository = WalletRepository(db)
            val failed = db.transaction<Unit> {
                repository.saveBalance(it, player, coin, 0)
                error("Rollback")
            }
            assertThrows(ExecutionException::class.java) { failed.get(10, TimeUnit.SECONDS) }
            assertEquals(Long.MAX_VALUE - 50, repository.loadBalances(player)[coin])
            assertEquals(preferences, PlayerPreferenceRepository(db).load(player))
            assertEquals("en_us", PlayerRepository(db).language(player))
            val data = PlayerDataService(logger, db)
            val cosmetics = CosmeticService(logger, db, data, registry, gate)
            data.registerParticipant(cosmetics)
            data.loadAsync(player, "three")
            db.drain()
            assertTrue(cosmetics.isUnlocked(player, trail))
            assertNull(cosmetics.selected(player, slot))
            db.connection().use { connection ->
                connection.createStatement().use { statement ->
                    val entries = db.names.walletTransactionEntries
                    statement.executeQuery(
                        "SELECT balance_before, balance_after FROM $entries WHERE delta_amount = 10"
                    ).use {
                        assertTrue(it.next())
                        assertEquals(Long.MAX_VALUE - 1, it.getLong(1))
                        assertEquals(Long.MAX_VALUE, it.getLong(2))
                        assertFalse(it.next())
                    }
                    val purchases = db.names.storePurchases
                    statement.executeQuery("SELECT result FROM $purchases").use {
                        assertTrue(it.next())
                        assertEquals("PURCHASED", it.getString(1))
                    }
                }
            }
        }
    }

    @ParameterizedTest
    @EnumSource(DatabaseType::class, names = ["SQLITE", "H2"])
    fun unscopedDeathsKeepDetailsAndSkipTotals(type: DatabaseType): Unit =
        withDatabase(type) { db ->
            val stats = PersistentStatsRepository(db)
            val killer = UUID.randomUUID()
            val death = DeathRecord(
                GameModeId.parse("cia:battle"), player, killer, DeathCauseId.parse("core:attack"),
                DeathMessageLabel.KILL, "world", -1.5, 64.0, 32.5, 123456789L,
            )
            stats.record(death).get(10, TimeUnit.SECONDS)
            stats.record(death.copy(mode = null)).get(10, TimeUnit.SECONDS)
            stats.record(death.copy(killer = null, label = DeathMessageLabel.SUICIDE))
                    .get(10, TimeUnit.SECONDS)
            db.connection().use { connection ->
                connection.createStatement().use { statement ->
                    val deaths = db.names.matchDeaths
                    statement.executeQuery("SELECT * FROM $deaths").use { rows ->
                        var count = 0
                        while (rows.next()) {
                            assertNull(rows.getString("match_id"))
                            assertEquals(player.toString(), rows.getString("victim_uuid"))
                            assertEquals("core", rows.getString("cause_namespace"))
                            assertEquals("attack", rows.getString("cause_path"))
                            assertEquals(-1.5, rows.getDouble("x"))
                            assertEquals(123456789L, rows.getLong("occurred_at"))
                            count++
                        }
                        assertEquals(3, count)
                    }
                    val totals = db.names.playerStatTotals
                    statement.executeQuery("SELECT * FROM $totals").use { rows ->
                        val scores = buildMap {
                            while (rows.next()) {
                                val id = UUID.fromString(rows.getString("player_uuid"))
                                put(id, listOf("kills", "deaths", "kill_score").map(rows::getInt))
                            }
                        }
                        assertEquals(
                            mapOf(player to listOf(0, 2, 0), killer to listOf(1, 0, 1)),
                            scores
                        )
                    }
                }
            }
        }

    @Test
    fun staleLoadsCannotPublishAfterReconnect(): Unit =
        withDatabase(DatabaseType.H2) { db ->
            val data = PlayerDataService(logger, db)
            val entered = CountDownLatch(1)
            val release = CountDownLatch(1)
            val events = mutableListOf<String>()
            data.registerParticipant(object : PlayerDataParticipant {
                override fun load(playerId: UUID) {
                    events += "load"
                    entered.countDown()
                    check(release.await(10, TimeUnit.SECONDS))
                }

                override fun unload(playerId: UUID) {
                    events += "unload"
                    check(!data.loaded(playerId))
                }
            })
            data.loadAsync(player, "first")
            try {
                assertTrue(entered.await(10, TimeUnit.SECONDS))
                data.saveAndUnloadAsync(player)
                data.loadAsync(player, "second")
                data.loadAsync(player, "duplicate")
                assertFalse(data.loaded(player))
            } finally {
                release.countDown()
            }
            db.drain()
            assertTrue(data.loaded(player))
            assertEquals(listOf("load", "unload", "load"), events)
        }

}
