package com.biocompost.app.auth;

import android.content.Context;
import android.util.Log;

import com.google.firebase.FirebaseApp;
import com.google.firebase.FirebaseNetworkException;
import com.google.firebase.FirebaseTooManyRequestsException;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseAuthInvalidCredentialsException;
import com.google.firebase.auth.FirebaseAuthInvalidUserException;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.auth.GetTokenResult;

/**
 * Envoltura de Firebase Authentication (correo y contraseña).
 *
 * IMPORTANTE: si la app se compiló sin app/google-services.json, Firebase NO está inicializado
 * y FirebaseAuth.getInstance() lanzaría IllegalStateException. Por eso cada método revisa
 * primero estaConfigurado() y, si no lo está, responde con alError(...).
 *
 * Los resultados llegan en el hilo principal (así funcionan los listeners de Firebase).
 */
public final class FirebaseAuthManager {

    /** Respuesta asíncrona de Firebase. */
    public interface Resultado<T> {
        void alExito(T valor);

        void alError(String mensaje);
    }

    public static final String MENSAJE_NO_CONFIGURADO = "Firebase no está configurado en esta app";
    public static final String MENSAJE_CREDENCIALES = "Correo o contraseña incorrectos";
    public static final String MENSAJE_SIN_RED = "Sin conexión a internet";
    public static final String MENSAJE_DEMASIADOS_INTENTOS = "Demasiados intentos. Espera unos minutos";
    public static final String MENSAJE_GENERICO = "No fue posible iniciar sesión con Firebase";

    private static final String TAG = "FirebaseAuthManager";

    private static FirebaseAuthManager instancia;

    private final Context contexto;

    private FirebaseAuthManager(Context contexto) {
        this.contexto = contexto;
    }

    public static synchronized FirebaseAuthManager get(Context ctx) {
        if (instancia == null) {
            instancia = new FirebaseAuthManager(ctx.getApplicationContext());
        }
        return instancia;
    }

    /** true solo si la app tiene google-services.json (Firebase se inicializó). */
    public boolean estaConfigurado() {
        return !FirebaseApp.getApps(contexto).isEmpty();
    }

    /** true si hay un usuario de Firebase con sesión abierta en el dispositivo. */
    public boolean hayUsuario() {
        return estaConfigurado() && FirebaseAuth.getInstance().getCurrentUser() != null;
    }

    /** Inicia sesión en Firebase y entrega el ID token para enviarlo a POST api/auth/firebase. */
    public void iniciarSesion(String correo, String contrasena, Resultado<String> resultadoIdToken) {
        if (!estaConfigurado()) {
            resultadoIdToken.alError(MENSAJE_NO_CONFIGURADO);
            return;
        }
        // Firebase lanza IllegalArgumentException si alguno viene vacío
        if (correo == null || correo.trim().isEmpty() || contrasena == null || contrasena.isEmpty()) {
            resultadoIdToken.alError(MENSAJE_CREDENCIALES);
            return;
        }

        FirebaseAuth.getInstance()
                .signInWithEmailAndPassword(correo.trim(), contrasena)
                .addOnCompleteListener(tarea -> {
                    if (!tarea.isSuccessful()) {
                        resultadoIdToken.alError(traducirError(tarea.getException()));
                        return;
                    }
                    FirebaseUser usuario = tarea.getResult() != null ? tarea.getResult().getUser() : null;
                    if (usuario == null) {
                        resultadoIdToken.alError(MENSAJE_GENERICO);
                        return;
                    }
                    pedirIdToken(usuario, false, resultadoIdToken);
                });
    }

    /** Pide el ID token del usuario actual. forzar = true lo renueva aunque no haya vencido. */
    public void obtenerIdToken(boolean forzar, Resultado<String> resultado) {
        if (!estaConfigurado()) {
            resultado.alError(MENSAJE_NO_CONFIGURADO);
            return;
        }
        FirebaseUser usuario = FirebaseAuth.getInstance().getCurrentUser();
        if (usuario == null) {
            resultado.alError("No hay una sesión de Firebase abierta");
            return;
        }
        pedirIdToken(usuario, forzar, resultado);
    }

    public void cerrarSesion() {
        if (estaConfigurado()) {
            FirebaseAuth.getInstance().signOut();
        }
    }

    private void pedirIdToken(FirebaseUser usuario, boolean forzar, Resultado<String> resultado) {
        usuario.getIdToken(forzar).addOnCompleteListener(tarea -> {
            GetTokenResult token = tarea.isSuccessful() ? tarea.getResult() : null;
            if (token != null && token.getToken() != null) {
                resultado.alExito(token.getToken());
            } else {
                resultado.alError(traducirError(tarea.getException()));
            }
        });
    }

    /** Convierte la excepción de Firebase en un mensaje claro para el usuario. */
    private static String traducirError(Exception error) {
        if (error != null) {
            Log.w(TAG, "Error de Firebase Authentication: " + error.getClass().getSimpleName());
        }
        if (error instanceof FirebaseAuthInvalidCredentialsException
                || error instanceof FirebaseAuthInvalidUserException) {
            return MENSAJE_CREDENCIALES;
        }
        if (error instanceof FirebaseNetworkException) {
            return MENSAJE_SIN_RED;
        }
        if (error instanceof FirebaseTooManyRequestsException) {
            return MENSAJE_DEMASIADOS_INTENTOS;
        }
        return MENSAJE_GENERICO;
    }
}
