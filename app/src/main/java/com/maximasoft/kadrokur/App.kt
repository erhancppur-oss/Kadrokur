package com.maximasoft.kadrokur

import android.app.Application
import com.google.firebase.crashlytics.FirebaseCrashlytics
import com.maximasoft.kadrokur.data.Repo
import com.maximasoft.kadrokur.kit.RemoveAds
import com.maximasoft.kadrokur.kit.Sfx
import com.maximasoft.kadrokur.work.Notifier

class App : Application() {
    override fun onCreate() {
        super.onCreate()
        installAppCheck()
        FirebaseCrashlytics.getInstance().isCrashlyticsCollectionEnabled = !BuildConfig.DEBUG
        Prefs.init(this)
        RemoveAds.init(this)
        Sfx.init(this)
        Repo.init(this)
        Notifier.createChannels(this)
    }
}
