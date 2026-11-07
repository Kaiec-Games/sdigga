package com.kaiec.stickerapp

import android.app.Application
import com.kaiec.stickerapp.data.StickerRepository

class SnippApp : Application() {
    override fun onCreate() {
        super.onCreate()
        StickerRepository.init(this)
    }
}
