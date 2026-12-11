package com.tongwen.app

import android.app.Application
import com.tongwen.app.data.Db
import com.tongwen.app.data.Prefs

class TongwenApp : Application() {
    override fun onCreate() {
        super.onCreate()
        App.ctx = this
    }
}

object App {
    lateinit var ctx: Application

    val prefs: Prefs get() = Prefs.get(ctx)
    val db: Db get() = Db.get(ctx)
}
