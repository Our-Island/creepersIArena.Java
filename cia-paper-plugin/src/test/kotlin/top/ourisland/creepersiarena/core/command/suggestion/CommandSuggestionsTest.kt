package top.ourisland.creepersiarena.core.command.suggestion

import com.mojang.brigadier.suggestion.Suggestion
import com.mojang.brigadier.suggestion.Suggestions
import com.mojang.brigadier.suggestion.SuggestionsBuilder
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.util.concurrent.CompletableFuture

class CommandSuggestionsTest {

    @Test
    fun staticSuggestionsAreCaseInsensitiveAndPrefixFiltered() {
        val suggestions = texts(
            CiaSuggestions.staticValues(
                SuggestionsBuilder("ZH", 0),
                listOf("default", "en_us", "zh_cn"),
            ),
        )
        assertEquals(listOf("zh_cn"), suggestions)
    }

    @Test
    fun staticSuggestionsReturnAllValuesForAnEmptyPrefix() {
        val suggestions = texts(
            CiaSuggestions.staticValues(
                SuggestionsBuilder("", 0),
                listOf("default", "en_us", "zh_cn"),
            ),
        )
        assertEquals(listOf("default", "en_us", "zh_cn"), suggestions)
    }

    @Test
    fun runtimeSuggestionsFailClosedWhenTheRuntimeIsUnavailable() {
        assertEmpty(
            RegistrySuggestions.jobIds(
                null,
                SuggestionsBuilder("", 0)
            ),
        )
        assertEmpty(
            RegistrySuggestions.modeIds(
                null,
                SuggestionsBuilder("", 0)
            ),
        )
        assertEmpty(
            RegistrySuggestions.arenaIds(
                null,
                SuggestionsBuilder("", 0)
            ),
        )
        assertEmpty(
            RegistrySuggestions.currencyIds(
                null,
                SuggestionsBuilder("", 0)
            ),
        )
        assertEmpty(
            RegistrySuggestions.storeIds(
                null,
                SuggestionsBuilder("", 0)
            ),
        )
        assertEmpty(
            RegistrySuggestions.cosmeticIds(
                null,
                SuggestionsBuilder("", 0)
            ),
        )
        assertEmpty(
            RegistrySuggestions.abilityIds(
                null,
                SuggestionsBuilder("", 0)
            ),
        )
        assertEmpty(
            RegistrySuggestions.extensionIds(
                null,
                SuggestionsBuilder("", 0)
            ),
        )
        assertEmpty(
            ConfigSuggestions.nodes(
                null,
                null,
                SuggestionsBuilder("", 0)
            ),
        )
        assertEmpty(
            ConfigSuggestions.values(
                null,
                null,
                SuggestionsBuilder("", 0)
            ),
        )
    }

    companion object {

        private fun texts(suggestions: CompletableFuture<Suggestions>): List<String> =
            suggestions.join().list.stream().map(Suggestion::getText).toList()

        private fun assertEmpty(suggestions: CompletableFuture<Suggestions>) {
            assertTrue(texts(suggestions).isEmpty())
        }

    }

}
