package com.dailydigest.edge

import android.app.Application
import com.dailydigest.edge.data.ConfigStore
import com.dailydigest.edge.data.DigestStore
import com.dailydigest.edge.llm.ModelManager
import com.dailydigest.edge.pipeline.DigestPipeline
import com.dailydigest.edge.tts.Narrator

/**
 * Tiny manual DI container. Everything the app needs is a singleton created here and
 * read through [AppContainer]; no DI framework to keep the build simple.
 */
class DailyDigestApp : Application() {

    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
    }
}

class AppContainer(app: DailyDigestApp) {
    val configStore = ConfigStore(app)
    val modelManager = ModelManager(app)
    val pipeline = DigestPipeline()
    val narrator = Narrator(app)
    val digestStore = DigestStore(app)
}
