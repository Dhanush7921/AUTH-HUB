package com.authhub.app

import android.app.Application
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.ProcessLifecycleOwner
import com.authhub.app.auth.AuthRepository
import com.authhub.app.auth.LoginAlertWorker
import com.authhub.app.data.AppLock
import com.authhub.app.data.SecureFileStore
import com.authhub.app.data.Settings
import com.authhub.app.data.VaultRepository
import com.authhub.app.security.KeystoreSealer
import com.authhub.app.security.Sealer
import java.io.File

class AppContainer(app: Application, sealer: Sealer) {
    val settings = Settings(app)
    val store = SecureFileStore(File(app.noBackupFilesDir, "secure"), sealer)
    val vault = VaultRepository(store)
    val lock = AppLock(store, settings)
    val auth = AuthRepository(app, store)
}

open class AuthHubApp : Application() {
    lateinit var container: AppContainer

    open fun createSealer(): Sealer = KeystoreSealer(this)

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this, createSealer())
        ProcessLifecycleOwner.get().lifecycle.addObserver(object : DefaultLifecycleObserver {
            override fun onStop(owner: LifecycleOwner) = container.lock.onBackground()
            override fun onStart(owner: LifecycleOwner) = container.lock.onForeground()
        })
        if (container.auth.signedIn && container.settings.loginAlerts) LoginAlertWorker.schedule(this)
    }
}
