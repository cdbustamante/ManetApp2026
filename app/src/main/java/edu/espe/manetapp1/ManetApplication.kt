package edu.espe.manetapp1

import android.app.Application
import android.util.Log

class ManetApplication : Application() {

    companion object {
        lateinit var instance: ManetApplication
            private set
    }

    override fun onCreate() {
        super.onCreate()
        instance = this
        Log.d("ManetApp", "Aplicación Inicializada correctamente")
    }
}