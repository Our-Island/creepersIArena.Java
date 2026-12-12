# Relational schema and migration

Keep the current schema by default. Assess each change separately and get approval for the affected
fields, data mapping and rollback procedure before migrating. The following proposal applies if a
separate target is approved.

Create separate tables under a configurable prefix such as cia_next_. Stop on table or index
collisions. Map all 99 baseline columns, preserving types, defaults, key order and nullability. Use
double precision for coordinates and original epoch milliseconds for timestamps. Preserve UUIDs,
namespace and path casing, and all migration records. Append new versions only after validation.

| Tables                                          | Keys                                     | Verification                                                                                                                          |
|-------------------------------------------------|------------------------------------------|---------------------------------------------------------------------------------------------------------------------------------------|
| players, player_preferences                     | player_uuid                              | Distinguish missing preferences from explicit opt-out. Preserve locale and first and last timestamps.                                 |
| wallet_balances                                 | Player, currency namespace and path      | Compare each BIGINT by player and currency. Sum across players with BigInteger.                                                       |
| wallet_transactions, wallet_transaction_entries | Transaction ID plus currency for entries | Index headers by player and time. Preserve actor, status, reason details, requested amount and both balances, including capped cases. |
| cosmetic_unlocks, cosmetic_selections           | Player and cosmetic ID, player and slot  | Preserve nullable selections, timestamps and sources.                                                                                 |
| store_purchases, store_entitlements             | Purchase ID, player and entitlement ID   | Index by player and purchase time. Check transaction, item, store, source and outcome. Retain discontinued items in history.          |
| matches, match_players                          | Match ID, match and player               | Preserve mode, arena, team, job, joins, departures, result and winner.                                                                |
| match_deaths                                    | death_id                                 | Index victim and killer separately by time. Preserve nullable match, killer, world, coordinates, cause and tags.                      |
| player_stat_totals                              | Player and mode ID                       | Copy original groups and compare totals within each mode. Incomplete match history cannot reconstruct historical totals.              |
| schema_migrations                               | owner_id and version                     | Compare original names, times and checksums. Inventory unknown extension tables and obtain owner mappings.                            |

Validate historical references before adding foreign keys. Isolate index names. Check storage
classes and booleans on SQLite, identifier case on H2, collation, index limits and implicit DDL
commits on MySQL, and DOUBLE PRECISION and native booleans on PostgreSQL. Avoid driver-specific
integer SUM behavior and implicit time zone conversion. The baseline covered an in-memory SQLite
copy and original H2 initialization and gameplay only.

## Verification for an approved migration

1. Stop writes. Identify engine, version, prefix, extensions and available space. Create a
   timestamped backup with a checksum and test restoration in isolation.
2. Record source schema, primary keys, counts, indexes, nulls, invalid IDs, duplicates and orphan
   references. Document existing anomalies and block cutover on unmapped columns.
3. Copy into the separate target in transactional batches ordered by primary key. Record source
   ranges and restart checkpoints. Hash canonical rows with fixed encoding, lengths and null
   markers. Never convert BIGINT to Double.
4. Compare row counts, key sets, every column, transaction entries, purchase entitlements, match
   deaths and per-mode statistics. The SQLite baseline used EXCEPT in both directions. Verify
   repeated runs, interruption recovery and mismatch detection on each engine.
5. After verification, record versions and checksums and switch the single data source. On failure,
   disable the target and reconnect to the original database or restore the verified backup. If new
   writes occurred, stop writes and reconcile exported changes before restoring. Keep source tables
   and backups until acceptance.
