package com.lumen.tv.work

import android.content.Context
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.lumen.tv.data.Catalog
import com.lumen.tv.data.Store
import com.lumen.tv.data.XtreamApi
import java.util.Calendar
import java.util.concurrent.TimeUnit

/** Récupère chaque nuit le catalogue sur le serveur et compte les nouveautés. */
class RefreshWorker(ctx: Context, params: WorkerParameters) : CoroutineWorker(ctx, params) {
    override suspend fun doWork(): Result {
        val store = Store(applicationContext)
        val acc = store.account() ?: return Result.success()
        return try {
            val old = store.loadCatalog()
            val fresh = XtreamApi(acc).catalog()
            Refresh.commit(store, old, fresh)
            Result.success()
        } catch (e: Exception) {
            Result.retry()
        }
    }
}

object Refresh {
    /** Enregistre le nouveau catalogue et calcule ce qui a été ajouté depuis la dernière mise à jour. */
    fun commit(store: Store, old: Catalog?, fresh: Catalog) {
        if (old != null) {
            val since = old.fetchedAt / 1000
            val oldMovies = old.movies.mapTo(HashSet()) { it.id }
            val oldSeries = old.series.associate { it.id to it.lastModified }
            store.newMovies = fresh.movies.count { it.id !in oldMovies || it.added > since }
            store.newSeries = fresh.series.count { s -> val lm = oldSeries[s.id]; lm == null || s.lastModified > lm }
        }
        store.saveCatalog(fresh)
        store.lastSync = System.currentTimeMillis()
    }

    fun schedule(ctx: Context) {
        val now = Calendar.getInstance()
        val next = (now.clone() as Calendar).apply {
            set(Calendar.HOUR_OF_DAY, 4)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            if (before(now)) add(Calendar.DAY_OF_YEAR, 1)
        }
        val req = PeriodicWorkRequestBuilder<RefreshWorker>(24, TimeUnit.HOURS)
            .setInitialDelay(next.timeInMillis - now.timeInMillis, TimeUnit.MILLISECONDS)
            .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
            .build()
        WorkManager.getInstance(ctx).enqueueUniquePeriodicWork("lumen-refresh", ExistingPeriodicWorkPolicy.KEEP, req)
    }
}
