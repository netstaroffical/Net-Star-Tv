package com.example

import android.app.Application
import com.example.data.repository.NetStarRepository

class NetStarApp : Application() {
    lateinit var repository: NetStarRepository
        private set

    override fun onCreate() {
        super.onCreate()
        repository = NetStarRepository(this)
    }
}
