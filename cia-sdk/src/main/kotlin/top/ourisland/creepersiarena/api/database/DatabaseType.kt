package top.ourisland.creepersiarena.api.database

enum class DatabaseType {

    MYSQL,
    POSTGRESQL,
    SQLITE,
    H2;

    companion object {

        @JvmStatic
        fun parse(raw: String?): DatabaseType {
            if (raw == null) return SQLITE
            require(!raw.all(Character::isWhitespace)) {
                "Database type must not be blank"
            }
            return try {
                valueOf(raw.trim { it <= ' ' }.uppercase())
            } catch (cause: IllegalArgumentException) {
                throw IllegalArgumentException(
                    "Invalid database type: expected MYSQL, POSTGRESQL, SQLITE or H2, got $raw",
                    cause
                )
            }
        }

    }

}
