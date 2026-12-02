package hardening.app

import android.app.Application
import hardening.app.di.AppContainer

class HardeningApplication : Application() {
    val container: AppContainer by lazy { AppContainer(this) }
}
