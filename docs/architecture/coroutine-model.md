# Coroutine ownership

PluginScope owns independent CoreServiceScope, ExtensionScope, PlayerConnectionScope and
GameSessionScope instances. Each session owns PhaseScope and a GameParticipationScope for each
participant. Give each Job one parent. When work spans owners, assign it to the shorter lifetime and
register a cancellation handle with the other owner until completion. Disconnect cancels connection
and participation. Leaving ends only participation. Assign cross-phase countdowns to the session or
participant.

Runtime lifecycle operations are idempotent. Start once and never restart after closure. Cancel
requests cancellation, close initiates and awaits ordered cleanup, and join only waits. Use
SupervisorJob for independent services. Actor failure enters FAILED. CPU dispatchers process
immutable data only. Run JDBC on a dedicated bounded executor. Keep each transaction on one
connection and worker without suspension. Route platform effects through scheduling ports. Never
call runBlocking or wait on region locks.

## Shutdown

Stop intake and periodic triggers. End sessions and player UI, unload extensions in reverse
dependency order, drain accepted writes, close pools and executors and terminate the root scope
last. Cleanup uses a separate completion channel. Disable work that would require future region
ticks before the shutdown callback and provide synchronous release handles.

The host supplies timeout budgets. On timeout, fail shutdown and report the owner, task, stack and
outstanding effects. Keep class loaders open while their code runs.
