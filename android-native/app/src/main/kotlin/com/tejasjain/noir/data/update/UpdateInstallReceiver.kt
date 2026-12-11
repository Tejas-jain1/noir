package com.tejasjain.noir.data.update

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent

class UpdateInstallReceiver : BroadcastReceiver() {

    @EntryPoint
    @InstallIn(SingletonComponent::class)
    interface UpdateReceiverEntryPoint {
        fun apkInstaller(): AndroidApkInstaller
    }

    override fun onReceive(context: Context, intent: Intent) {
        val installer = EntryPointAccessors.fromApplication(
            context.applicationContext,
            UpdateReceiverEntryPoint::class.java
        ).apkInstaller()
        installer.handleInstallResult(intent)
    }
}
