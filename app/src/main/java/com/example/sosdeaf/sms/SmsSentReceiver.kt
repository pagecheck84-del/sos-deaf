package com.example.sosdeaf.sms

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

class SmsSentReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val success = resultCode == android.app.Activity.RESULT_OK
        resultListener?.invoke(success)
    }

    companion object {
        @Volatile var resultListener: ((Boolean) -> Unit)? = null
    }
}
