package io.github.abdelrahmanzaher74.showrun.ssh

import android.content.Context
import dagger.hilt.android.qualifiers.ApplicationContext
import io.github.abdelrahmanzaher74.showrun.core.IosConfig
import io.github.abdelrahmanzaher74.showrun.core.parseInterfaces
import io.github.abdelrahmanzaher74.showrun.core.parseShowVersion
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import javax.inject.Inject

/**
 * A router inside the app, for trying it without a network. The answers were read from a real IOS 15.3 router in a lab.
 * The first read finds the router with weak settings. Every later read finds it after the fixes, so a change shows up.
 */
class DemoRouter @Inject constructor(@param:ApplicationContext private val context: Context) {

    suspend fun read(alreadyRead: Boolean): Reading = withContext(Dispatchers.IO) {
        delay(READ_TAKES_MILLIS)
        val config = asset(if (alreadyRead) "after.cfg" else "before.cfg")
        Reading(
            version = parseShowVersion(asset("version.txt")),
            interfaces = parseInterfaces(asset("interfaces.txt"), IosConfig.parse(config).descriptions()),
            config = config,
        )
    }

    private fun asset(name: String) = context.assets.open("demo/$name").bufferedReader().use { it.readText() }

    private companion object {
        const val READ_TAKES_MILLIS = 900L
    }
}
