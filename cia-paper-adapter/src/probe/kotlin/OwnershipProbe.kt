package probe

import net.kyori.adventure.text.Component
import org.bukkit.Bukkit
import org.bukkit.Location
import org.bukkit.Material
import org.bukkit.block.Block
import org.bukkit.damage.DamageSource
import org.bukkit.damage.DamageType
import org.bukkit.entity.*
import org.bukkit.event.EventHandler
import org.bukkit.event.EventPriority
import org.bukkit.event.Listener
import org.bukkit.event.block.BlockBreakEvent
import org.bukkit.event.entity.EntityDamageByEntityEvent
import org.bukkit.event.player.PlayerJoinEvent
import org.bukkit.event.player.PlayerQuitEvent
import org.bukkit.plugin.java.JavaPlugin
import top.ourisland.creepersiarena.defaultcontent.game.mode.steal.runtime.ModeScenario
import top.ourisland.creepersiarena.defaultcontent.game.mode.steal.runtime.mining.MiningRound
import top.ourisland.creepersiarena.defaultcontent.game.mode.steal.runtime.mining.StealMiningListener
import top.ourisland.creepersiarena.game.api.*
import top.ourisland.creepersiarena.game.runtime.GameDefinitionRegistry
import top.ourisland.creepersiarena.game.runtime.GameSessionManager
import top.ourisland.creepersiarena.game.runtime.RunningSession
import top.ourisland.creepersiarena.paper.adapter.*
import top.ourisland.creepersiarena.paper.api.Decision
import top.ourisland.creepersiarena.paper.api.Disposition
import top.ourisland.creepersiarena.paper.api.TaskResult
import java.lang.reflect.Proxy
import java.util.*
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.ConcurrentLinkedQueue
import kotlin.time.Duration.Companion.milliseconds
import kotlinx.coroutines.*
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.future.await

class OwnershipProbe : JavaPlugin(), Listener {

    private data class Mine(val x: Int) : GameCommand

    private data class State(val mined: Set<Int>) : GameState

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val logins = Channel<UUID>(Channel.UNLIMITED)
    private val shooters = ConcurrentHashMap<UUID, UUID>()
    private val observed = ConcurrentHashMap.newKeySet<Int>()
    private val teams = ConcurrentHashMap<UUID, Int>()
    private val decisions = ConcurrentHashMap<UUID, Boolean>()
    private val miner = UUID(0, 1)
    private val simulated = MiningRound(0).apply { join(miner, true) }
    private val live = MiningRound(3)
    private lateinit var modes: ModeScenario
    private val quits = Channel<UUID>(2)
    private val submitted = ConcurrentLinkedQueue<Deferred<Receipt>>()
    private lateinit var lifecycle: LifecycleProbe
    private lateinit var scheduler: PaperScheduler
    private lateinit var session: RunningSession
    private val mode = GameModeId(ContentId(Namespace("probe"), "mine"))

    private inner class Mining : GameModeDefinition<State> {

        override fun id() =
            mode

        override fun createSession(context: Creation) = object : GameSessionLogic<State> {

            private val phase = PhaseInstanceId(UUID.randomUUID())

            override fun initialState() =
                State(emptySet())

            override fun reduce(state: State, input: Envelope): Transition<State> {
                val x = (input.command as Mine).x
                val next = State(state.mined + x)

                return Transition(
                    next,
                    emptyList(),
                    next != state
                )
            }

            override fun snapshot(state: State, revision: Long) =
                SessionSnapshot(
                    context.session,
                    revision,
                    phase,
                    emptyMap()
                )

        }

    }

    override fun onEnable() {
        check(System.getProperty("cia.disposableWorld") == "true")
        scheduler = PaperScheduler(this)
        PaperEventBridge.register(this, scheduler)
        lifecycle = LifecycleProbe(scope, scheduler, this)
        PaperEventBridge.register(this, lifecycle.listener)
        PaperEventBridge.register(this, this)
        PaperEventBridge.register(this, MiningEvents())
        modes = ModeScenario(scheduler)
        modes.listeners.forEach { PaperEventBridge.register(this, it) }
        val world = server.worlds.first()
        val targets = listOf(0, 8192).map {
            Position(
                world = world.uid,
                x = it.toDouble(), y = 200.0, z = 0.0,
                yaw = 0f, pitch = 0f
            )
        }

        scheduler.global(10) {
            val chunks = targets.map { world.getChunkAtAsync(it.region.chunkX, 0) }
            scope.launch {
                try {
                    chunks.forEach { it.await() }
                    withTimeout(60_000.milliseconds) {
                        exercise(targets)
                        if (java.lang.Boolean.getBoolean("cia.probePlayers")) {
                            exercisePlayers(targets)
                        }
                    }
                    slF4JLogger.info("OWNERSHIP PASS")
                } catch (error: Throwable) {
                    if (error is CancellationException) {
                        ensureActive()
                    }
                    slF4JLogger.error("OWNERSHIP FAIL", error)
                }
            }
        }
    }

    @EventHandler(priority = EventPriority.MONITOR)
    fun onJoin(event: PlayerJoinEvent) {
        logins.trySend(event.player.uniqueId).getOrThrow()
    }

    @EventHandler(priority = EventPriority.MONITOR)
    fun onQuit(event: PlayerQuitEvent) {
        val id = event.player.uniqueId
        live.leave(id)
        quits.trySend(id)
    }

    private suspend fun exercisePlayers(targets: List<Position>) {
        val effects = PaperEffects(scheduler)
        val players = targets.associateWith { logins.receive() }
        check(players.values.toSet().size == targets.size)

        val blue = players.values.first()
        val tokens = players.values.associateWith { live.join(it, it == blue) }
        val results = effects.fanOut(players.entries) { (position, id) ->
            val floor = position.copy(y = position.y - 1)
            check(effects.block(floor, Material.STONE) == TaskResult.COMPLETED)
            val spawn = position.copy(x = position.x + 0.5, z = position.z + 0.5)
            check(effects.teleport(id, spawn) == TaskResult.COMPLETED)
            check(effects.inventory(id, 0, Material.APPLE, 3) == TaskResult.COMPLETED)
            val message = Component.text("Probe ready")
            check(effects.message(id, message) == TaskResult.COMPLETED)
            effects.player(id) { player ->
                val snapshot = player.playerSnapshot()
                check(snapshot.online && snapshot.entity.position.region == position.region)
                check(player.inventory.getItem(0)?.amount == 3)
                val block = position.resolve().block.getRelative(1, 0, 0)
                check(Bukkit.isOwnedByCurrentRegion(block))
                block.setType(Material.REDSTONE_ORE, false)
                val cancelled = BlockBreakEvent(block, player).apply { isCancelled = true }
                cancelled.callEvent()
                check(cancelled.isDropItems && block.type == Material.REDSTONE_ORE)
                val event = BlockBreakEvent(block, player)
                event.callEvent()
                check(event.isCancelled && !event.isDropItems && event.expToDrop == 0)
                check((block.type == Material.AIR) == (id == blue))
                block.setType(Material.DEEPSLATE_REDSTONE_ORE, false)
                BlockBreakEvent(block, player).callEvent()
                check(block.type == Material.DEEPSLATE_REDSTONE_ORE)
                block.setType(Material.AIR, false)
            }
        }

        check(results.all { it == TaskResult.COMPLETED })
        check(live.score == 1)
        check(live.finish())
        val home = targets.first().copy(x = 0.5, z = 0.5)
        check(effects.teleport(players.values.last(), home) == TaskResult.COMPLETED)
        check(effects.player(blue) {
            val participants = players.values.map { id -> checkNotNull(Bukkit.getPlayer(id)) }
            check(participants.all { player -> Bukkit.isOwnedByCurrentRegion(player) })
            check(Bukkit.getOnlinePlayers().size == participants.size)
            modes.exercise(participants, home.resolve())
            modes.beginRecovery()
        } == TaskResult.COMPLETED)
        var previous = 0L
        listOf(4L, 6L, 8L, 29L, 33L, 52L).forEach { elapsed ->
            val task = scheduler.entity(blue, elapsed - previous) {
                modes.checkRecovery(elapsed.toInt())
            }
            check(task.completion().await() == TaskResult.COMPLETED)
            previous = elapsed
        }
        slF4JLogger.info("MODE MATRIX PASS")
        lifecycle.exercise(players.values, targets)
        val pending = players.values.map { id ->
            scheduler.entity(id, 400) { error("Disconnected player task ran") }
        }
        slF4JLogger.info("PLAYERS READY")
        pending.forEach { check(it.completion().await() == TaskResult.RETIRED) }
        repeat(tokens.size) {
            val id = quits.receive()
            check(live.miner(id) == null)
        }
        lifecycle.verifyDepartures(players.values)
        check(live.finish() && live.score == 1)
    }

    private suspend fun exercise(targets: List<Position>) {
        val registry = GameDefinitionRegistry().apply { register(Mining()) }
        val manager = GameSessionManager(
            scope,
            registry,
            { listOf(ArenaId("test")) },
            { _, _ -> null },
            slF4JLogger
        )
        session = manager.start(mode)
        val effects = PaperEffects(scheduler)
        val first = session.snapshot()
        val old = session.prepare(Mine(0))
        val results = effects.fanOut(targets) { target ->
            effects.world(target) { location ->
                val block = location.block
                val player = participant()
                checkDamage(location)

                block.setType(Material.REDSTONE_ORE, false)
                val event = BlockBreakEvent(block, player)
                event.expToDrop = 3
                event.callEvent()
                check(event.isCancelled && !event.isDropItems && event.expToDrop == 0)
                check(block.type == Material.AIR)
                val other = targets.first { it != target }.region
                val owns = Bukkit.isOwnedByCurrentRegion(location.world, other.chunkX, other.chunkZ)
                slF4JLogger.info("x={} ownsOther={}", block.x, owns)
            }
        }

        check(results.all { it == TaskResult.COMPLETED })
        check(observed == setOf(0, 8192))
        check(simulated.finish() && simulated.score == 2)
        check(submitted.size == 2)
        check(submitted.awaitAll().map { it.revision }.sorted() == listOf(1L, 2L))
        val claims = List(2) {
            session.submit(request(first, 42))
        }
        check(claims.map { it.await().outcome } == listOf(Outcome.ACCEPTED, Outcome.REJECTED))
        check(session.send(old).outcome == Outcome.REJECTED)
        session = manager.start(mode)
        check(session.send(old).outcome == Outcome.STALE)
        manager.close()

        val spawned = CompletableDeferred<UUID>()
        effects.world(targets.first()) {
            it.chunk.addPluginChunkTicket(this)
            spawned.complete(scheduler.bind(it.world.spawn(it, ArmorStand::class.java)))
        }
        val id = spawned.await()
        val pending = scheduler.entity(id, 100) { error("Retired task ran") }
        check(effects.entity(id) { it.remove() } == TaskResult.COMPLETED)
        check(pending.completion().await() == TaskResult.RETIRED)
        check(scheduler.async { }.completion().await() == TaskResult.COMPLETED)
    }

    private fun request(view: GameSnapshot, x: Int) =
        Envelope(
            CommandId(UUID.randomUUID()),
            view.session(),
            view.revision(),
            view.phase(),
            null,
            Mine(x)
        )

    private fun participant() =
        Proxy.newProxyInstance(
            classLoader,
            arrayOf(Player::class.java)
        ) { _, method, _ ->
            when (method.name) {
                "getUniqueId" -> miner
                "getName" -> "ProbeMiner"
                else -> error(method.name)
            }
        } as Player

    private inline fun <reified E : Entity> Location.withEntity(action: (E) -> Unit) {
        val entity = world.spawn(this, E::class.java)
        try {
            action(entity)
        } finally {
            val id = entity.uniqueId
            teams.remove(id)
            shooters.remove(id)
            decisions.remove(id)
            entity.remove()
        }
    }

    private fun checkDamage(location: Location) {
        location.withEntity<Cow> { victim ->
            teams[victim.uniqueId] = 1

            location.withEntity<Cow> { attacker ->
                teams[attacker.uniqueId] = 1
                val melee = DamageSource.builder(DamageType.MOB_ATTACK)
                        .withCausingEntity(attacker)
                        .withDirectEntity(attacker)
                        .build()
                checkHit(victim, melee, cancelled = true)

                location.withEntity<Snowball> { projectile ->
                    shooters[projectile.uniqueId] = attacker.uniqueId
                    val thrown = DamageSource.builder(DamageType.THROWN)
                            .withCausingEntity(attacker)
                            .withDirectEntity(projectile)
                            .build()
                    checkHit(victim, thrown, cancelled = true)
                }

                teams[attacker.uniqueId] = 2
                checkHit(victim, melee, cancelled = false)
            }
        }
    }

    private fun checkHit(
        victim: Cow,
        source: DamageSource,
        cancelled: Boolean
    ) {
        val before = victim.health
        victim.damage(1.0, source)

        val observed = decisions.remove(victim.uniqueId)
        check(observed == cancelled) {
            "Expected cancelled=$cancelled for ${source.damageType}, observed $observed"
        }
        check(
            if (cancelled) {
                victim.health == before
            } else {
                victim.health < before
            }
        )
    }

    @EventHandler(priority = EventPriority.MONITOR)
    fun observeDamage(event: EntityDamageByEntityEvent) {
        val id = event.entity.uniqueId
        if (id in teams.keys)
            decisions[id] = event.isCancelled
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    fun onDamage(event: EntityDamageByEntityEvent) {
        val target = teams[event.entity.uniqueId] ?: return
        val id = event.damager.uniqueId
        val source = teams[shooters[id] ?: id] ?: return

        PaperEventBridge.decide(
            event,
            session,
            source == target,
            { _, friendly ->
                val result = if (friendly) Disposition.CANCEL else Disposition.UNCHANGED
                Decision(result, null)
            }
        ) {}
    }

    private inner class MiningEvents : StealMiningListener<MiningRound>() {

        override fun activeGame(player: Player) = when {
            player.uniqueId == miner -> simulated
            !modes.running && live.miner(player.uniqueId) != null -> live
            else -> null
        }

        override fun target(game: MiningRound, block: Block): Boolean {
            check(Bukkit.isOwnedByCurrentRegion(block))
            return block.y == 200
        }

        override fun round(game: MiningRound) =
            game

        override fun feedback(game: MiningRound, player: Player, decision: MiningRound.Decision) {
            if (game !== simulated || decision !is MiningRound.Claim) return

            val ore = decision.ore
            val block = checkNotNull(Bukkit.getWorld(ore.world)).getBlockAt(ore.x, ore.y, ore.z)
            val competitor = BlockBreakEvent(block, player)
            competitor.callEvent()
            check(competitor.isCancelled && !competitor.isDropItems)
            check(block.type == Material.REDSTONE_ORE)

            val input = session.prepare(Mine(ore.x))
            val receipt = session.submit(input)
            submitted.add(scope.async { receipt.await() })
        }

        override fun removed(player: Player) =
            Unit

    }

    @EventHandler(priority = EventPriority.MONITOR)
    fun observeBreak(event: BlockBreakEvent) {
        if (event.player.uniqueId != miner)
            return
        if (event.isCancelled && event.block.type == Material.AIR)
            observed.add(event.block.x)
    }

    override fun onDisable() {
        scope.cancel()
        if (::scheduler.isInitialized)
            scheduler.close()
    }

}
