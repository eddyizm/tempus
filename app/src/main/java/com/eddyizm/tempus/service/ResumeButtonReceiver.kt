package com.eddyizm.tempus.service

import android.content.Context
import android.content.Intent
import androidx.media3.common.util.UnstableApi
import androidx.media3.session.MediaButtonReceiver
import com.eddyizm.tempus.repository.QueueRepository

/**
 * Starts the app for a Play from a headset or the car, unless there is no saved queue to continue. The service is
 * started in the foreground, and Android crashes the app when nothing plays there in time.
 */
@UnstableApi
class ResumeButtonReceiver : MediaButtonReceiver() {

    override fun shouldStartForegroundService(context: Context, intent: Intent): Boolean =
        QueueRepository().count() > 0
}
