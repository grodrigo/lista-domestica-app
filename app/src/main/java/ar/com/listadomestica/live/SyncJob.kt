package ar.com.listadomestica.live

import android.app.job.JobInfo
import android.app.job.JobParameters
import android.app.job.JobScheduler
import android.app.job.JobService
import android.content.ComponentName
import android.content.Context
import ar.com.listadomestica.Shopping
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

/**
 * Con la app cerrada, envía lo que se tildó en el widget y trae lo que cambiaron los demás.
 * Android la corre cuando hay conexión. Con la app abierta no hace falta: ya está [LiveSync.follow].
 */
class SyncJob : JobService() {
    private var work: Job? = null

    override fun onStartJob(params: JobParameters): Boolean {
        val shopping = Shopping.get(this)
        work = shopping.scope.launch {
            val sent = shopping.liveSync.refresh()
            jobFinished(params, !sent)
        }
        return true
    }

    override fun onStopJob(params: JobParameters): Boolean {
        work?.cancel()
        return true
    }

    companion object {
        suspend fun schedule(context: Context) {
            val shopping = Shopping.get(context)
            if (shopping.live === NoLiveLists || shopping.dao.allLists().none { it.remoteId != null }) return
            context.getSystemService(JobScheduler::class.java).schedule(
                JobInfo.Builder(1, ComponentName(context, SyncJob::class.java))
                    .setRequiredNetworkType(JobInfo.NETWORK_TYPE_ANY).build()
            )
        }
    }
}
