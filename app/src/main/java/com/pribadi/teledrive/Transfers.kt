package com.pribadi.teledrive

import android.app.*
import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.net.Uri
import android.os.IBinder
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.util.concurrent.ConcurrentLinkedQueue

private class TransferCancelled : Exception()

// Antrean unggah/unduh yang berjalan di service latar belakang (tetap jalan saat layar mati)
object Transfers {
    sealed class Job {
        class Up(val uris: List<Uri>, val folder: String) : Job()
        class Down(val entry: Entry, val to: Uri) : Job()
        class Text(val name: String, val data: ByteArray, val folder: String) : Job()
    }

    val queue = ConcurrentLinkedQueue<Job>()
    val status = MutableStateFlow<String?>(null)
    val tick = MutableStateFlow(0)
    val messages = MutableSharedFlow<String>(extraBufferCapacity = 8)
    @Volatile var cancel = false

    fun enqueue(ctx: Context, job: Job) {
        queue.add(job)
        val uris = when (job) { is Job.Up -> job.uris; is Job.Down -> listOf(job.to); is Job.Text -> emptyList() }
        val i = Intent(ctx, TransferService::class.java)
        if (uris.isNotEmpty()) i.clipData = ClipData.newRawUri("transfer", uris.first()).apply { uris.drop(1).forEach { addItem(ClipData.Item(it)) } }
        i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or if (job is Job.Down) Intent.FLAG_GRANT_WRITE_URI_PERMISSION else 0)
        if (status.value == null) status.value = "Menyiapkan…"
        ContextCompat.startForegroundService(ctx, i)
    }
}

class TransferService : Service() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val gate = Mutex()

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == "cancel") {
            Transfers.cancel = true
            if (Transfers.status.value == null) stopSelf()
            return START_NOT_STICKY
        }
        ServiceCompat.startForeground(this, 1, notification("Menyiapkan…"), ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC)
        scope.launch {
            gate.withLock { drain() }
            stopSelf(startId)
        }
        return START_NOT_STICKY
    }

    // Android 15 membatasi service sinkronisasi data; hentikan dengan rapi
    override fun onTimeout(startId: Int, fgsType: Int) {
        Transfers.cancel = true
        stopSelf()
    }

    override fun onDestroy() {
        scope.cancel()
        super.onDestroy()
    }

    private fun drain() {
        val drive = Drive.of(applicationContext)
        var ok = 0
        var cancelled = false
        fun report(text: String) {
            if (Transfers.cancel) throw TransferCancelled()
            Transfers.status.value = text
            getSystemService(NotificationManager::class.java).notify(1, notification(text))
        }
        while (true) {
            val job = Transfers.queue.poll() ?: break
            if (Transfers.cancel) { cancelled = true; continue }
            try {
                when (job) {
                    is Transfers.Job.Up -> job.uris.forEachIndexed { i, uri ->
                        val prefix = if (job.uris.size > 1) "(${i + 1}/${job.uris.size}) " else ""
                        drive.upload(uri, job.folder) { report(prefix + it) }
                        ok++
                        Transfers.tick.value++
                    }
                    is Transfers.Job.Down -> {
                        drive.download(job.entry, job.to) { report(it) }
                        ok++
                    }
                    is Transfers.Job.Text -> {
                        drive.uploadBytes(job.name, job.data, job.folder)
                        ok++
                        Transfers.tick.value++
                    }
                }
            } catch (e: TransferCancelled) {
                cancelled = true
            } catch (e: Exception) {
                Transfers.messages.tryEmit("Gagal: ${e.message}")
            }
        }
        val msg = when {
            cancelled -> "Transfer dibatalkan"
            ok > 0 -> "Selesai: $ok file"
            else -> null
        }
        Transfers.cancel = false
        Transfers.status.value = null
        msg?.let {
            Transfers.messages.tryEmit(it)
            getSystemService(NotificationManager::class.java).notify(2, done(it))
        }
    }

    private fun channel(id: String, name: String, importance: Int) {
        val nm = getSystemService(NotificationManager::class.java)
        if (nm.getNotificationChannel(id) == null) nm.createNotificationChannel(NotificationChannel(id, name, importance))
    }

    private fun open() = PendingIntent.getActivity(
        this, 0, Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP), PendingIntent.FLAG_IMMUTABLE,
    )

    private fun notification(text: String): Notification {
        channel("transfer", "Transfer file", NotificationManager.IMPORTANCE_LOW)
        val cancel = PendingIntent.getService(
            this, 1, Intent(this, TransferService::class.java).setAction("cancel"), PendingIntent.FLAG_IMMUTABLE,
        )
        return NotificationCompat.Builder(this, "transfer")
            .setSmallIcon(android.R.drawable.stat_sys_upload).setContentTitle("TeleDrive").setContentText(text)
            .setOngoing(true).setOnlyAlertOnce(true).setProgress(0, 0, true).setContentIntent(open())
            .addAction(0, "Batalkan", cancel)
            .setForegroundServiceBehavior(NotificationCompat.FOREGROUND_SERVICE_IMMEDIATE).build()
    }

    private fun done(text: String): Notification {
        channel("done", "Transfer selesai", NotificationManager.IMPORTANCE_LOW)
        return NotificationCompat.Builder(this, "done")
            .setSmallIcon(android.R.drawable.stat_sys_upload_done).setContentTitle("TeleDrive").setContentText(text)
            .setAutoCancel(true).setContentIntent(open()).build()
    }
}
