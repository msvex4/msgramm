package app.msgramm

import android.app.Application
import app.msgramm.td.TdRepository

class MsgrammApp : Application() {
    lateinit var repo: TdRepository
        private set

    override fun onCreate() {
        super.onCreate()
        repo = TdRepository(this)
        repo.start()
    }
}
