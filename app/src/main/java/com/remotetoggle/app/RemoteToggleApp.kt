package com.remotetoggle.app

import android.app.Application
import com.remotetoggle.app.data.local.PreferencesRepository
import com.remotetoggle.app.data.remote.FirebaseRepository

class RemoteToggleApp : Application() {

    lateinit var preferencesRepository: PreferencesRepository
        private set

    lateinit var firebaseRepository: FirebaseRepository
        private set

    override fun onCreate() {
        super.onCreate()
        preferencesRepository = PreferencesRepository(this)
        firebaseRepository = FirebaseRepository(this)
    }
}
