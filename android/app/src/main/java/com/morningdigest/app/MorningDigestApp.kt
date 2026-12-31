package com.morningdigest.app

import android.app.Application
import com.morningdigest.app.data.DigestRepository
import com.morningdigest.app.worker.DigestNotifier
import com.morningdigest.app.worker.DigestScheduler

class MorningDigestApp : Application() {
    override fun onCreate() {
        super.onCreate()
        DigestNotifier.ensureChannel(this)
        val repo = DigestRepository(this)
        DigestScheduler.scheduleDaily(
            context = this,
            hour = repo.getNotifyHour(),
            minute = repo.getNotifyMinute()
        )
    }
}
