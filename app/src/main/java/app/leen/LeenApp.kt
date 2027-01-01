package app.leen

import android.app.Application
import app.leen.engine.Engine

class LeenApp : Application() {
    lateinit var engine: Engine
        private set

    override fun onCreate() {
        super.onCreate()
        // GeckoView runs web pages in extra processes that also create this class.
        if (getProcessName() != packageName) return
        engine = Engine(this)
    }
}
