# Repository working rules

Follow the user's language and Chinese style instructions. Preserve the existing working tree.

## Git and external actions

- Only create commits, push, move refs or write to a remote with explicit permission for that
  specific action in this conversation. Stop and ask when ready. Permission for one action does not
  authorize another. Read-only inspection is allowed.
- Every commit must be signed. If signing fails, hangs or times out, stop and report it. Never
  bypass signing, change signing configuration or retry unsigned.

## Code and evidence

- Omit comments unless they explain an invisible constraint or workaround. Document important public
  contracts and usage only. No commented-out code, TODO scaffolding, section dividers or changelog
  notes in source.
- Test behavior that can silently regress. Omit tests for removed code, type signatures and
  implementation details. Use CI or review tools for architecture, formatting and file audits.
  Require passing tests and a report before merging.
- Follow docs/architecture/overview.md. Shared contract changes require an updated decision,
  affected callers, parity evidence and owner review before parallel implementation. Target Paper
  and Folia 26.3 only.
- Preserve gameplay, including suspected bugs, defaults and configuration semantics. Record
  anomalies separately. Preserve event priority and ignoreCancelled with parity evidence. Require an
  approved migration for command names, permissions, configuration and message keys, resource
  merging or database fields and data.
- Keep one production runtime. No compatibility adapters. Keep Bukkit out of game API and game
  runtime. Only the Paper adapter may implement scheduling in the target design. Respect entity and
  region ownership. No runBlocking in callbacks, GlobalScope, delay as a game clock or silently
  dropped commands.
- Keep Java SPI free of Kotlin coroutine and Flow types. Remove Default Content's core dependency
  during the planned migration. Do not introduce new dependencies on core there. DSL builders
  produce immutable definitions without live Bukkit objects or registry writes.
- Keep the Folia declaration out of the production plugin until the integration gate passes. The
  isolated probe is a test plugin only.
