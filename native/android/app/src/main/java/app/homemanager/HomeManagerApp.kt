package app.homemanager

import android.app.Application
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.ProcessLifecycleOwner
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class HomeManagerApp : Application() {
    lateinit var container: AppContainer
        private set

    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private var syncJob: Job? = null

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
        appScope.launch { container.session.restore() }

        // Sync only while the app is on screen (no background work, so no battery cost).
        ProcessLifecycleOwner.get().lifecycle.addObserver(object : DefaultLifecycleObserver {
            override fun onStart(owner: LifecycleOwner) {
                val sync = container.sync ?: return
                syncJob?.cancel()
                syncJob = sync.start(appScope)
            }

            override fun onStop(owner: LifecycleOwner) {
                syncJob?.cancel()
                syncJob = null
            }
        })
    }
}
