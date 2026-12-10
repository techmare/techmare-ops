package ma.techmare.ops.work

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import ma.techmare.ops.MainActivity
import ma.techmare.ops.R
import ma.techmare.ops.data.Api
import ma.techmare.ops.data.ApiError
import ma.techmare.ops.data.Fr
import ma.techmare.ops.data.Store
import ma.techmare.ops.data.i
import ma.techmare.ops.data.l
import ma.techmare.ops.data.objs
import ma.techmare.ops.data.s
import java.util.concurrent.TimeUnit

/** Every ~15 minutes: new orders, failed deliveries, buy-in requests and reviews → local notifications. Telegram is unchanged. */
object Checks {
    private const val NAME = "ops-checks"
    fun schedule(ctx: Context, store: Store) {
        if (!store.checksOn || store.token == null) { cancel(ctx); return }
        val wm = runCatching { WorkManager.getInstance(ctx) }.getOrNull() ?: return
        val req = PeriodicWorkRequestBuilder<CheckWorker>(store.checkMinutes.toLong().coerceAtLeast(15), TimeUnit.MINUTES)
            .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build()).build()
        wm.enqueueUniquePeriodicWork(NAME, ExistingPeriodicWorkPolicy.KEEP, req)
    }
    fun cancel(ctx: Context) { runCatching { WorkManager.getInstance(ctx).cancelUniqueWork(NAME) } }
    fun runNow(ctx: Context) { runCatching { WorkManager.getInstance(ctx).enqueue(OneTimeWorkRequestBuilder<CheckWorker>().build()) } }

    /** Pure decision for testability: which orders are new since the last check (first run only sets the baseline). */
    fun newSince(last: Int, ids: List<Int>): List<Int> = if (last < 0) emptyList() else ids.filter { it > last }.sorted()
}

class CheckWorker(ctx: Context, params: WorkerParameters) : CoroutineWorker(ctx, params) {
    private val store = Store(ctx)
    private val api = Api(store)

    override suspend fun doWork(): Result {
        if (store.token == null) return Result.success()
        try {
            val me = api.obj("/me")
            val perms = me.optJSONArray("perms")?.let { a -> (0 until a.length()).map { a.getString(it) }.toSet() } ?: emptySet()
            if ("orders" in perms) {
                val fresh = api.arr("/orders?status=nouvelle").objs()
                val maxId = fresh.maxOfOrNull { it.i("id") } ?: 0
                val newIds = Checks.newSince(store.lastOrderId, fresh.map { it.i("id") })
                fresh.filter { it.i("id") in newIds }.forEach { o ->
                    notify("order", o.i("id"), "Nouvelle commande ${o.s("ref")}", "${o.s("customer_name")} · ${o.s("city")} · ${Fr.dh(o.l("total"))}", "order:${o.i("id")}")
                }
                store.lastOrderId = maxOf(store.lastOrderId, maxId)
                val failed = api.arr("/orders?status=échec").objs().size
                if (store.lastFailed in 0 until failed) notify("failed", 2, "Livraison échouée", "$failed commande${if (failed > 1) "s" else ""} en échec de livraison", "orders:échec")
                store.lastFailed = failed
            }
            if ("buyins" in perms) {
                val n = api.arr("/sell?status=new").length()
                if (store.lastBuyins in 0 until n) notify("buyin", 3, "Demande de rachat", "$n demande${if (n > 1) "s" else ""} en attente de réponse", "buyins")
                store.lastBuyins = n
            }
            if ("reviews" in perms) {
                val n = api.arr("/reviews?status=pending").length()
                if (store.lastReviews in 0 until n) notify("review", 4, "Nouvel avis", "$n avis à modérer", "reviews")
                store.lastReviews = n
            }
        } catch (e: ApiError) {
            return if (e.offline) Result.retry() else Result.success()
        }
        return Result.success()
    }

    private fun notify(kind: String, id: Int, title: String, body: String, target: String) {
        store.addNotif(kind, title, body, target)
        val ctx = applicationContext
        if (Build.VERSION.SDK_INT >= 33 && ContextCompat.checkSelfPermission(ctx, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) return
        val nm = ctx.getSystemService(NotificationManager::class.java)
        val channel = if (kind == "order" || kind == "failed") "orders" else "other"
        if (Build.VERSION.SDK_INT >= 26) {
            nm.createNotificationChannel(NotificationChannel("orders", "Commandes", NotificationManager.IMPORTANCE_HIGH))
            nm.createNotificationChannel(NotificationChannel("other", "Rachats et avis", NotificationManager.IMPORTANCE_DEFAULT))
        }
        val open = PendingIntent.getActivity(ctx, target.hashCode(), Intent(ctx, MainActivity::class.java).putExtra("target", target).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        val n = NotificationCompat.Builder(ctx, channel).setSmallIcon(R.drawable.ic_notif).setColor(0xFFA84B29.toInt())
            .setContentTitle(title).setContentText(body).setContentIntent(open).setAutoCancel(true).build()
        runCatching { NotificationManagerCompat.from(ctx).notify(id, n) }
    }
}
