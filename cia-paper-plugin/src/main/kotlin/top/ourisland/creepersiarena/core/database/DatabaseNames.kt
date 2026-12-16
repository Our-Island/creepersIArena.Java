package top.ourisland.creepersiarena.core.database

class DatabaseNames(raw: String?) {

    private val prefix = raw?.takeUnless { it.isBlank() } ?: "cia_"

    init {
        require(prefix.matches(Regex("[A-Za-z0-9_]+"))) {
            "Invalid database table prefix: $raw"
        }
    }

    val tablePrefix = prefix

    val schemaMigrations = "${prefix}schema_migrations"

    val players = "${prefix}players"

    val walletBalances = "${prefix}wallet_balances"

    val playerPreferences = "${prefix}player_preferences"

    val walletTransactions = "${prefix}wallet_transactions"

    val walletTransactionEntries = "${prefix}wallet_transaction_entries"

    val cosmeticUnlocks = "${prefix}cosmetic_unlocks"

    val cosmeticSelections = "${prefix}cosmetic_selections"

    val storePurchases = "${prefix}store_purchases"

    val storeEntitlements = "${prefix}store_entitlements"

    val matches = "${prefix}matches"

    val matchPlayers = "${prefix}match_players"

    val matchDeaths = "${prefix}match_deaths"

    val playerStatTotals = "${prefix}player_stat_totals"

}
