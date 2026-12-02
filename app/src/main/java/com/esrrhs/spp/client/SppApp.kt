package com.esrrhs.spp.client

import android.app.Application
import android.content.Context
import android.content.res.Resources
import com.esrrhs.spp.client.util.DirectProxySelector
import com.esrrhs.spp.client.util.LanguagePack

/**
 * Application entry point.
 */
class SppApp : Application() {

    override fun attachBaseContext(base: Context) {
        super.attachBaseContext(LanguagePack.wrapContext(base))
    }

    override fun getResources(): Resources =
        LanguagePack.wrapResources(this, super.getResources())

    override fun onCreate() {
        super.onCreate()
        DirectProxySelector.install()
    }
}
