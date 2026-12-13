package com.authhub.app.ui

import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextClearance
import androidx.compose.ui.test.performTextInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.authhub.app.AuthHubApp
import com.authhub.app.MainActivity
import com.authhub.app.TestApp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.Shadows.shadowOf
import android.os.Looper

/**
 * End-to-end UI flow on Robolectric: onboarding → PIN creation → manual account entry with validation →
 * live code display → lock → wrong PIN → unlock. The home screen redraws every frame (countdown rings),
 * so the test drives the clock manually once codes are on screen.
 */
@RunWith(AndroidJUnit4::class)
@Config(application = TestApp::class, sdk = [34], qualifiers = "w320dp-h480dp")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class UiFlowTest {
    @get:Rule val rule = createAndroidComposeRule<MainActivity>()

    private fun pin(d: String) = d.forEach { rule.onNode(hasText(it.toString())).performClick(); frames(2) }
    private fun frames(n: Int) { if (!rule.mainClock.autoAdvance) repeat(n) { rule.mainClock.advanceTimeByFrame() } }
    private fun exists(m: SemanticsMatcher) = rule.onAllNodes(m, useUnmergedTree = true).fetchSemanticsNodes(atLeastOneRootRequired = false).isNotEmpty()
    private fun await(m: SemanticsMatcher, timeoutMs: Long = 20_000) {
        val end = System.currentTimeMillis() + timeoutMs
        while (!exists(m)) {
            assertTrue("Timed out waiting for $m", System.currentTimeMillis() < end)
            frames(3); Thread.sleep(20); shadowOf(Looper.getMainLooper()).idle()
        }
        frames(30)
    }

    @Test fun onboardingPinAddAccountLockAndUnlock() {
        val app = rule.activity.application as AuthHubApp
        rule.onNodeWithTag("onboarding").assertIsDisplayed()
        rule.onNodeWithText("Skip").performClick()
        rule.onNodeWithTag("pin_setup").assertIsDisplayed()
        pin("111111")
        rule.onNodeWithText("That PIN is too easy to guess").assertIsDisplayed()
        pin("482916")
        rule.onNodeWithText("Confirm your PIN").assertIsDisplayed()
        rule.mainClock.autoAdvance = false          // home screen animates continuously from here on
        pin("482916")
        await(hasText("No accounts yet"))

        rule.onNodeWithText("Enter a setup key instead").performClick()
        await(hasTestTag("field_issuer"))
        rule.onNodeWithTag("field_issuer").performTextInput("GitHub")
        rule.onNodeWithTag("field_label").performTextInput("octo@example.com")
        rule.onNodeWithTag("field_secret").performTextInput("not base32!")
        rule.onNodeWithTag("save").performClick(); await(hasTestTag("editor_error"))
        rule.onNodeWithTag("field_secret").performTextClearance()
        rule.onNodeWithTag("field_secret").performTextInput("JBSWY3DPEHPK3PXPJBSWY3DPEHPK3PXP")
        rule.onNodeWithTag("save").performClick()
        await(hasTestTag("account_list"))
        assertEquals(1, app.container.vault.accounts.value.size)
        val acc = app.container.vault.accounts.value.first()
        await(hasTestTag("code_${acc.id}"))
        val expected = acc.code(System.currentTimeMillis())
        assertTrue(exists(hasText(expected.substring(0, 3) + " " + expected.substring(3))) ||
            exists(hasText(acc.code(System.currentTimeMillis()).let { it.substring(0, 3) + " " + it.substring(3) })))

        rule.runOnUiThread { app.container.lock.lock() }
        await(hasTestTag("lock"))
        pin("000000")
        await(hasText("Wrong PIN", substring = true))
        pin("482916")
        await(hasTestTag("fab_add"))
        assertTrue(exists(hasText("GitHub")))
    }
}
