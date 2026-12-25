package io.github.manakit

import io.github.manakit.model.ManaIntent
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ManaIntentTest {
    @Test
    fun `decodes AniList intent bitmask`() {
        // Observed in dangobums/mana-extensions sources.json: AniList intents = 4202041
        val intents = ManaIntent.decode(4202041)
        assertTrue(ManaIntent.PREFERENCE_MENU_BUILDER in intents)
        assertTrue(ManaIntent.PAGE_LINK_RESOLVER in intents)
        assertTrue(ManaIntent.LIBRARY_PAGE_LINK_PROVIDER in intents)
        assertTrue(ManaIntent.AUTHENTICATABLE in intents)
        assertTrue(ManaIntent.OAUTH_AUTH in intents)
        assertTrue(ManaIntent.PROVIDES_SEARCH in intents)
        assertTrue(ManaIntent.PROVIDES_SEARCH_FORM in intents)
        assertTrue(ManaIntent.PROVIDES_SEARCH_SORT_OPTIONS in intents)
        assertTrue(ManaIntent.CAN_HANDLE_URL in intents)
        assertFalse(ManaIntent.PROVIDES_CHAPTERS in intents)
    }

    @Test
    fun `decodes Komga intent bitmask`() {
        // Observed in dangobums/mana-extensions sources.json: Komga intents = 115555577
        val intents = ManaIntent.decode(115555577)
        assertTrue(ManaIntent.PREFERENCE_MENU_BUILDER in intents)
        assertTrue(ManaIntent.BASIC_AUTH in intents)
        assertTrue(ManaIntent.BASIC_AUTH_USES_EMAIL in intents)
        assertTrue(ManaIntent.PROVIDES_CHAPTERS in intents)
        assertTrue(ManaIntent.COVER_TRANSPORT in intents)
        assertTrue(ManaIntent.PAGE_TRANSPORT in intents)
        assertTrue(ManaIntent.ALLOWS_MULTIPLE_INSTANCES in intents)
    }
}
