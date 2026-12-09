package com.biocompost.app.auth;

import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;

import com.biocompost.app.util.Event;

/**
 * Avisa a la app que la sesión expiró (la API respondió 401 a una petición con token).
 * MainActivity observa sesionExpirada() y lleva al usuario al login.
 */
public final class SessionEvents {

    private static final MutableLiveData<Event<Boolean>> SESION_EXPIRADA = new MutableLiveData<>();

    private SessionEvents() {
    }

    public static LiveData<Event<Boolean>> sesionExpirada() {
        return SESION_EXPIRADA;
    }

    /** Se puede llamar desde cualquier hilo (por ejemplo, el hilo de red de OkHttp). */
    public static void notificarSesionExpirada() {
        SESION_EXPIRADA.postValue(new Event<>(Boolean.TRUE));
    }
}
