package io.github.abdelrahmanzaher74.showrun

import android.graphics.Bitmap
import android.graphics.Canvas
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.ViewRootForTest
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasScrollToNodeAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import io.github.abdelrahmanzaher74.showrun.core.Audit
import io.github.abdelrahmanzaher74.showrun.core.ConfigDiff
import io.github.abdelrahmanzaher74.showrun.core.HostKey
import io.github.abdelrahmanzaher74.showrun.core.IosConfig
import io.github.abdelrahmanzaher74.showrun.core.PortState
import io.github.abdelrahmanzaher74.showrun.core.RouterInterface
import io.github.abdelrahmanzaher74.showrun.core.Tally
import io.github.abdelrahmanzaher74.showrun.core.cleanConfig
import io.github.abdelrahmanzaher74.showrun.core.maskSecrets
import io.github.abdelrahmanzaher74.showrun.core.parseInterfaces
import io.github.abdelrahmanzaher74.showrun.core.tally
import io.github.abdelrahmanzaher74.showrun.data.Backup
import io.github.abdelrahmanzaher74.showrun.data.Problem
import io.github.abdelrahmanzaher74.showrun.data.Router
import io.github.abdelrahmanzaher74.showrun.ui.BackupContent
import io.github.abdelrahmanzaher74.showrun.ui.BackupState
import io.github.abdelrahmanzaher74.showrun.ui.EditContent
import io.github.abdelrahmanzaher74.showrun.ui.EditState
import io.github.abdelrahmanzaher74.showrun.ui.FindingContent
import io.github.abdelrahmanzaher74.showrun.ui.KeyChangedContent
import io.github.abdelrahmanzaher74.showrun.ui.RouterContent
import io.github.abdelrahmanzaher74.showrun.ui.RoutersContent
import io.github.abdelrahmanzaher74.showrun.ui.ShowRunTheme
import io.github.abdelrahmanzaher74.showrun.ui.TrustContent
import io.github.abdelrahmanzaher74.showrun.ui.WelcomeContent
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File
import java.time.Instant
import java.util.Base64

/** Draws every screen on the computer, checks what matters on it, and saves a picture in build/screenshots. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(application = android.app.Application::class, qualifiers = "w390dp-h844dp-440dpi")
class ScreensTest {
    @get:Rule val compose = createComposeRule()

    private fun show(dark: Boolean = false, screen: @Composable () -> Unit) = compose.setContent { ShowRunTheme(dark, screen) }

    private fun picture(name: String) {
        val screen = (compose.onRoot().fetchSemanticsNode().root as ViewRootForTest).view
        val bitmap = Bitmap.createBitmap(screen.width, screen.height, Bitmap.Config.ARGB_8888)
        compose.runOnIdle { screen.draw(Canvas(bitmap)) }
        val file = File("build/screenshots/$name.png").apply { parentFile?.mkdirs() }
        file.outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    @Test
    fun welcome() {
        var demo = 0
        show { WelcomeContent(onDemo = { demo++ }, onAdd = {}) }
        picture("welcome")
        compose.onNodeWithText("Open the demo router").performClick()
        assertEquals(1, demo)
    }

    @Test
    fun routers() {
        show { RoutersContent(sampleRouters, emptySet(), {}, {}, {}) }
        compose.onNodeWithText("0/1 is shut down").assertIsDisplayed()
        compose.onNodeWithText("No answer").assertIsDisplayed()
        picture("routers")
    }

    @Test
    fun routersDark() {
        show(dark = true) { RoutersContent(sampleRouters, emptySet(), {}, {}, {}) }
        picture("routers-dark")
    }

    @Test
    fun addRouter() {
        var state by mutableStateOf(EditState(name = "HQ", host = "192.168.1.1", username = "admin", password = "lab-password"))
        show { EditContent(state, {}, { state = state.it() }, {}, {}) }
        compose.onNodeWithText("Test and save").assertIsEnabled()
        picture("add-router")

        state = state.copy(oldOffer = "diffie-hellman-group1-sha1")
        compose.onNodeWithText("Test and save").assertIsNotEnabled()
        compose.onNodeWithText("Allow it for this router only").performScrollTo()
        picture("old-encryption")
        compose.onNodeWithText("Allow it for this router only").performClick()
        assertTrue(state.oldEncryption && state.complete)
        picture("old-encryption-allowed")
    }

    @Test
    fun trustKey() {
        show { TrustContent("HQ", "192.168.1.1", hqKey, {}, {}) }
        compose.onNodeWithText("30819F30 0D06092A 864886F7 0D010101", substring = true).performScrollTo()
        picture("trust-key")
        compose.onNodeWithText("Trust this router").assertIsEnabled()
    }

    @Test
    fun keyChanged() {
        val router = hq.copy(problem = Problem.KEY_CHANGED, trustedKey = hqKey, trustedAt = LAB_TIME, offeredKey = HostKey(hqKey.blob.copyOf().also { it[60] = 7 }))
        show { KeyChangedContent(router, {}, {}) }
        compose.onNodeWithText("Your password was not sent.").performScrollTo().assertIsDisplayed()
        picture("key-changed")
    }

    @Test
    fun routerPorts() {
        showRouter(hq, tab = 0)
        compose.onNodeWithText("Main link to BR1").assertIsDisplayed()
        compose.onNode(hasContentDescription("Port 0/1: Shut down")).assertExists()
        picture("router")
    }

    @Test
    fun security() {
        var opened = -1
        showRouter(demo, tab = 1) { opened = it }
        picture("security")
        compose.onNodeWithText("The well-known community 'public' is in use").performClick()
        assertEquals(1, opened)
        compose.onNode(hasScrollToNodeAction()).performScrollToNode(hasText("4 low"))
        compose.onNodeWithText("4 low").performClick()
        compose.onNode(hasScrollToNodeAction()).performScrollToNode(hasText("An idle session never closes"))
        compose.onNodeWithText("An idle session never closes").assertExists()
    }

    @Test
    fun backups() {
        showRouter(demo, tab = 2)
        compose.onNodeWithText("9 added, 4 removed").assertIsDisplayed()
        picture("backups")
    }

    @Test
    fun changeWasSaved() {
        val snackbar = SnackbarHostState()
        show {
            RouterContent(demo, Audit.run(fixed), false, snackbar, {}, {}, {}, {}, {}, {}, {}, startTab = 1)
            LaunchedEffect(Unit) { snackbar.showSnackbar("The config changed: 9 added, 4 removed", "Show") }
        }
        compose.onNodeWithText("Show").assertIsDisplayed()
        picture("change-saved")
    }

    @Test
    fun finding() {
        show { FindingContent(Audit.run(weak).first(), {}) }
        compose.onNodeWithText("transport input ssh", substring = true).assertExists()
        picture("finding")
    }

    @Test
    fun changes() {
        val state = BackupState("R1", demo.backups[0], demo.backups[1], ConfigDiff.between(weak, fixed), maskSecrets(fixed))
        show { BackupContent(state, {}) }
        picture("changes")
        compose.onNodeWithText("Show the whole config").performScrollTo().performClick()
        compose.onNodeWithText("hostname R1").assertExists()
        compose.onNodeWithText("\$1\$lab", substring = true).assertDoesNotExist()
    }

    @Test
    fun problem() {
        showRouter(sampleRouters[2], tab = 0)
        compose.onNode(hasContentDescription("Port 0/0: Unknown")).assertExists()
        compose.onNodeWithContentDescription("Read again").assertIsEnabled()
        picture("no-answer")
    }

    /** A small phone, with the letters a third larger than normal. */
    @Test
    @Config(qualifiers = "w360dp-h640dp-320dpi", fontScale = 1.3f)
    fun smallPhoneWithLargeLetters() {
        var page by mutableIntStateOf(0)
        show {
            when (page) {
                0 -> RoutersContent(sampleRouters, emptySet(), {}, {}, {})
                1 -> RouterContent(demo, Audit.run(weak), false, SnackbarHostState(), {}, {}, {}, {}, {}, {}, {})
                2 -> TrustContent("HQ", "192.168.1.1", hqKey, {}, {})
                else -> WelcomeContent({}, {})
            }
        }
        repeat(4) { page = it; compose.waitForIdle(); picture("small-$it") }
        compose.onNodeWithText("Add my own router").performScrollTo().assertIsDisplayed()
    }

    private fun showRouter(router: Router, tab: Int, onFinding: (Int) -> Unit = {}) = show {
        RouterContent(router, Audit.run(weak), false, SnackbarHostState(), {}, {}, {}, {}, {}, onFinding, {}, startTab = tab)
    }

    private fun resource(name: String) = checkNotNull(ScreensTest::class.java.classLoader?.getResource(name)).readText()
    private val weak = cleanConfig(resource("before.cfg"))
    private val fixed = cleanConfig(resource("after.cfg"))

    /** The public key of the lab router HQ, which exists only in GNS3. */
    private val hqKey = HostKey(Base64.getDecoder().decode(resource("hq-key.txt").trim()))

    private fun router(id: Long, name: String, host: String, interfaces: List<RouterInterface>, tally: Tally, problem: Problem? = null) = Router(
        id = id, name = name, host = host, port = 22, username = "admin", oldEncryption = true, demo = false, model = "3725", ios = "12.4(15)T14",
        uptime = "4 minutes", readAt = LAB_TIME, problem = problem, problemDetail = null, interfaces = interfaces,
        backups = listOf(Backup(id, LAB_TIME, tally, 0, 0, true)), trustedKey = null, trustedAt = null, offeredKey = null,
    )

    private fun fast(number: String, address: String, description: String, state: PortState = PortState.UP) =
        RouterInterface("FastEthernet$number", address, state, description)

    private val hq = router(
        1, "HQ", "192.168.1.1", tally = Tally(0, 1, 4),
        interfaces = listOf(
            fast("0/0", "192.168.1.1", "HQ LAN"), fast("0/1", "10.0.12.1", "Main link to BR1", PortState.SHUT), fast("1/0", "10.0.13.1", "Main link to BR2"),
            RouterInterface("Loopback0", "1.1.1.1", PortState.UP), RouterInterface("Loopback100", "203.0.113.1", PortState.UP, "Stands in for the Internet"),
        ),
    )

    private val sampleRouters by lazy { listOf(
        hq,
        router(2, "BR1", "192.168.20.1", listOf(fast("0/0", "192.168.20.1", "BR1 LAN"), fast("0/1", "10.0.12.2", "Main link to HQ"), fast("1/0", "10.0.23.1", "Backup link to BR2")), Tally(0, 1, 4)),
        router(3, "BR2", "192.168.30.1", listOf(fast("0/0", "192.168.30.1", "BR2 LAN"), fast("0/1", "10.0.13.2", "Main link to HQ"), fast("1/0", "10.0.23.2", "Backup link to BR1")), Tally(0, 1, 4), Problem.NO_ANSWER),
        demo.copy(backups = demo.backups.drop(1)),
    ) }

    private val demo = router(
        5, "R1", "demo", parseInterfaces(resource("interfaces.txt"), IosConfig.parse(weak).descriptions()), Audit.run(weak).tally(),
    ).copy(
        demo = true, model = "7206VXR", ios = "15.3(3)XB12", readAt = LAB_TIME.plusSeconds(300),
        backups = listOf(Backup(2, LAB_TIME.plusSeconds(60), Tally(0, 0, 3), 9, 4, false), Backup(1, LAB_TIME, Tally(2, 5, 4), 0, 0, true)),
    )

    private companion object {
        val LAB_TIME: Instant = Instant.parse("2026-12-30T00:58:00Z")
    }
}
