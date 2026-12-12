package com.eddyizm.tempus.car

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.util.Log
import androidx.core.content.ContextCompat
import java.util.concurrent.Executors

private const val TAG = "CarConnectionWatcher"
private const val CAR_CONNECTION_ACTION = "androidx.car.app.connection.action.CAR_CONNECTION_UPDATED"
private const val CAR_CONNECTION_STATE = "CarConnectionState"
private val CAR_CONNECTION_URI: Uri = Uri.parse("content://androidx.car.app.connection")

/**
 * Android Auto connection state. [onChange] runs on the main thread each time it changes,
 * between [start] and [release].
 */
class CarConnectionWatcher(context: Context, private val onChange: (Boolean) -> Unit) {
    private val appContext = context.applicationContext
    private val mainHandler = Handler(Looper.getMainLooper())
    private val queryExecutor = Executors.newSingleThreadExecutor()
    private var released = false

    private var isConnected = false

    private val receiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) = refresh()
    }

    fun start() {
        ContextCompat.registerReceiver(
            appContext,
            receiver,
            IntentFilter(CAR_CONNECTION_ACTION),
            ContextCompat.RECEIVER_EXPORTED
        )
        refresh()
    }

    fun release() {
        if (released) return
        released = true
        appContext.unregisterReceiver(receiver)
        queryExecutor.shutdown()
    }

    private fun refresh() {
        if (released) return
        queryExecutor.execute {
            val connected = queryConnected()
            mainHandler.post {
                if (released || connected == isConnected) return@post
                isConnected = connected
                onChange(connected)
            }
        }
    }

    private fun queryConnected(): Boolean = try {
        appContext.contentResolver
            .query(CAR_CONNECTION_URI, arrayOf(CAR_CONNECTION_STATE), null, null, null)
            .use { cursor ->
                if (cursor == null) {
                    Log.d(TAG, "car connection provider not available")
                    return@use false
                }
                val column = cursor.getColumnIndex(CAR_CONNECTION_STATE)
                column != -1 && cursor.moveToNext() && cursor.getInt(column) != 0
            }
    } catch (e: Exception) {
        Log.w(TAG, "car connection query failed", e)
        false
    }
}
