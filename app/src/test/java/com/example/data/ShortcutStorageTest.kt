package com.example.data

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.AesGcmTokenCipher
import com.example.data.local.SessionDataStore
import com.example.domain.model.AuthSession
import com.example.domain.rules.ShortcutKind
import com.example.domain.rules.ShortcutPrefs
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import javax.crypto.KeyGenerator

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ShortcutStorageTest {

    private lateinit var store: SessionDataStore

    private suspend fun signIn(userId: String) {
        store.saveSession(AuthSession(userId, "user@example.test", "access", "refresh", 0L))
    }

    @Before
    fun clean() = runBlocking {
        val context: Context = ApplicationProvider.getApplicationContext()
        val key = KeyGenerator.getInstance("AES").apply { init(256) }.generateKey()
        store = SessionDataStore(context, AesGcmTokenCipher(secretKeyProvider = { key }))
        for (user in listOf("short-one", "short-two")) {
            signIn(user)
            store.clearShortcuts()
        }
    }

    @Test
    fun `choices are kept per account and survive signing out`() = runBlocking {
        signIn("short-one")
        store.updateShortcuts(ShortcutKind.SUPPLIER) { it.pin("fj").hide("nora").used("fj", 42) }
        store.updateShortcuts(ShortcutKind.EVENT_TYPE) { it.pin("serenata") }
        store.clearSession()

        signIn("short-two")
        assertTrue(store.observeShortcuts().first().isEmpty())

        signIn("short-one")
        val saved = store.observeShortcuts().first()
        assertEquals(
            ShortcutPrefs(pinned = setOf("fj"), hidden = setOf("nora"), usedAt = mapOf("fj" to 42L)),
            saved[ShortcutKind.SUPPLIER],
        )
        assertEquals(setOf("serenata"), saved[ShortcutKind.EVENT_TYPE]?.pinned)
    }
}
