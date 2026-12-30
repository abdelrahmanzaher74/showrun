package io.github.abdelrahmanzaher74.showrun.di

import android.content.Context
import androidx.room.Room
import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import io.github.abdelrahmanzaher74.showrun.data.KeystoreVault
import io.github.abdelrahmanzaher74.showrun.data.RouterDao
import io.github.abdelrahmanzaher74.showrun.data.ShowRunDatabase
import io.github.abdelrahmanzaher74.showrun.data.Vault
import io.github.abdelrahmanzaher74.showrun.ssh.RouterReader
import io.github.abdelrahmanzaher74.showrun.ssh.SshRouterReader
import java.time.Clock
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
interface AppModule {
    @Binds fun vault(vault: KeystoreVault): Vault

    @Binds fun reader(reader: SshRouterReader): RouterReader

    companion object {
        @Provides
        @Singleton
        fun database(@ApplicationContext context: Context): ShowRunDatabase =
            Room.databaseBuilder(context, ShowRunDatabase::class.java, "showrun.db").build()

        @Provides fun dao(database: ShowRunDatabase): RouterDao = database.routers()

        @Provides fun clock(): Clock = Clock.systemDefaultZone()
    }
}
