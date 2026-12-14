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

## Phase 11 compatibility rehearsal

On 2026-12-14 a read-only SQLite snapshot supplied the historical records. The test created empty
databases with the two existing core migrations and imported the snapshot into disposable instances.
No source database was switched or migrated. The PostgreSQL creation statement uses DOUBLE PRECISION
for x, y and z. Other engines keep DOUBLE. Both spellings preserve 64-bit coordinates. No existing
table, column, migration number or checksum changed.

| Engine          | Isolated backup and restoration                                | Result |
|-----------------|----------------------------------------------------------------|--------|
| SQLite 3.50.3   | Copy after closing the last connection, reopen in another file | Passed |
| H2 2.3.232      | Closed MVStore copy, reopen under another path                 | Passed |
| MySQL 8.4.13    | Single-transaction mysqldump, import into a new database       | Passed |
| PostgreSQL 18.7 | Custom-format pg_dump, pg_restore into a new database          | Passed |

All four backup checksums verified before restoration. Each run compared column names, nulls and
typed values for all 99 fields across 14 tables. The 110 rows included two core migration records,
two players, two preference rows, four balances, 19 transactions and 19 entries, one purchase, one
unlock, one selection, 55 deaths and four statistics rows. Entitlements, matches and match
participants were empty. Every death had a null match ID. No player, transaction or selected
cosmetic reference required repair. Both currency totals were computed with BigInteger because one
total exceeded the signed 64-bit range.

After import, after recovery and after restoration the same ordered row comparison produced SHA-256
`c24aaaa2883b832bbc97ab1df37ce830e07ae785bfc4a8814af7daf99ee588f9`. The verification JVM terminated
with status 85 during an uncommitted balance update on each engine. Reopening recovered the exact
original rows. A deliberately corrupted checksum prevented readiness. Restoring it and rerunning
startup produced no duplicate records.

DatabasePreflightTest exercises a partial schema, an unsupported core version, a mismatched checksum
and the existing checksum validation switch on H2 and SQLite. PlayerPersistenceTest covers
repository rollback and reopening. These tests use disposable files. The network database rehearsal
requires separate local instances and the historical snapshot.
