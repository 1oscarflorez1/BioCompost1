package com.biocompost.app;

import android.app.Application;

import com.biocompost.app.data.repository.AuthRepository;

/**
 * Clase Application (se registra en el AndroidManifest con android:name=".BioCompostApp").
 *
 * Al abrir la app hace una petición a GET api/salud sin esperar la respuesta: así el backend en
 * Render (plan gratis, se suspende tras 15 min sin uso) empieza a despertar mientras el usuario ve
 * el splash o escribe su correo.
 */
public class BioCompostApp extends Application {

    @Override
    public void onCreate() {
        super.onCreate();
        new AuthRepository(this).despertarServidor();
    }
}
