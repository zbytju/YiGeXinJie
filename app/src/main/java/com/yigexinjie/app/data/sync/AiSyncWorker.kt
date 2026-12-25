package com.yigexinjie.app.data.sync

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.yigexinjie.app.XinJieApplication

class AiSyncWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {
    override suspend fun doWork(): Result {
        val app = applicationContext as? XinJieApplication ?: return Result.success()
        val ok = app.syncEngine.processPendingQueue()
        return if (ok) Result.success() else Result.retry()
    }
}
