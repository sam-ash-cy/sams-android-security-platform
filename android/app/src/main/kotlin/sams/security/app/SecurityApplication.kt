package sams.security.app

import android.app.Application
import sams.security.app.di.AppContainer

class SecurityApplication : Application() {
    val container: AppContainer by lazy { AppContainer(this) }
}
