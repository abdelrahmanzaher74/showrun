package io.github.abdelrahmanzaher74.showrun

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assume.assumeTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** The real app on a device, from the first screen to the last. */
@OptIn(ExperimentalTestApi::class)
@RunWith(AndroidJUnit4::class)
class WholeAppTest {
    @get:Rule val compose = createAndroidComposeRule<MainActivity>()

    private fun waitFor(text: String) = compose.waitUntilAtLeastOneExists(hasText(text, substring = true), 30_000)

    private fun deleteOpenRouter() {
        compose.onNodeWithContentDescription("More").performClick()
        compose.onNodeWithText("Delete").performClick()
        waitFor("The router itself is not touched")
        compose.onNodeWithText("Delete").performClick()
        waitFor("Open the demo router")
    }

    @Test
    fun demoFromFindingToFix() {
        waitFor("Open the demo router")
        compose.onNodeWithText("Open the demo router").performClick()
        waitFor("7206VXR")

        compose.onNodeWithText("Security").performClick()
        waitFor("Telnet is allowed")
        compose.onNodeWithText("Telnet is allowed", substring = true).performClick()
        waitFor("Copy the fix")
        compose.onNodeWithText("Copy the fix").performClick()
        compose.onNodeWithContentDescription("Back").performClick()

        compose.onNodeWithContentDescription("Read again").performClick()
        waitFor("The config changed: 9 added, 4 removed")
        compose.onNodeWithText("Show").performClick()
        waitFor("What changed on R1")
        compose.onNodeWithText("transport input telnet ssh", substring = true).assertExists()
        compose.onNodeWithContentDescription("Back").performClick()

        compose.onNodeWithText("Backups").performClick()
        waitFor("First backup")
        deleteOpenRouter()
    }

    /** Needs :fakerouter on the computer that runs the emulator. Start the test with -e routerPassword <password>. */
    @Test
    fun addsAnOldRouterOverSsh() {
        val password = InstrumentationRegistry.getArguments().getString("routerPassword")
        assumeTrue(password != null)
        waitFor("Add my own router")
        compose.onNodeWithText("Add my own router").performClick()
        fun field(label: String) = compose.onNode(hasText(label) and hasSetTextAction())
        field("Name").performTextInput("LAB")
        field("Address").performTextInput("10.0.2.2")
        field("Port").performTextReplacement("2222")
        field("Username").performTextInput("admin")
        field("Password").performTextInput(password!!)
        compose.onNodeWithText("Test and save").performClick()

        waitFor("This router has only old encryption")
        compose.onNodeWithText("Allow it for this router only").performScrollTo().performClick()
        compose.onNodeWithText("Test and save").performClick()

        waitFor("Is this your router?")
        compose.onNodeWithText("SHA256:", substring = true).assertIsDisplayed()
        compose.onNodeWithText("Trust this router").performClick()
        waitFor("7206VXR")
        compose.waitUntilAtLeastOneExists(hasContentDescription("Port 1/1: Shut down"), 5_000)
        deleteOpenRouter()
    }
}
