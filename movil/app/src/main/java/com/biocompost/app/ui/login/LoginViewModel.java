package com.biocompost.app.ui.login;

import android.app.Application;

import androidx.annotation.NonNull;
import androidx.lifecycle.AndroidViewModel;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.Transformations;

import com.biocompost.app.data.remote.dto.TokenRespuesta;
import com.biocompost.app.data.repository.AuthRepository;
import com.biocompost.app.util.Resource;

/**
 * ViewModel del login.
 *
 * Cada vez que cambian las credenciales (el usuario pulsa "Ingresar"), switchMap llama al
 * repositorio y "resultado" pasa a mostrar la nueva petición: LOADING -> SUCCESS o ERROR.
 * El ViewModel sobrevive al girar la pantalla, así que una petición en curso no se pierde.
 */
public class LoginViewModel extends AndroidViewModel {

    private final AuthRepository authRepo;
    private final MutableLiveData<Credenciales> credenciales = new MutableLiveData<>();
    private final LiveData<Resource<TokenRespuesta>> resultado;

    /** Último resultado (SUCCESS / ERROR) que la pantalla ya atendió. */
    private Resource<TokenRespuesta> ultimoAtendido;

    public LoginViewModel(@NonNull Application application) {
        super(application);
        authRepo = new AuthRepository(application);
        resultado = Transformations.switchMap(credenciales,
                datos -> authRepo.iniciarSesion(datos.correo, datos.contrasena));
    }

    public LiveData<Resource<TokenRespuesta>> getResultado() {
        return resultado;
    }

    /** Lanza el inicio de sesión (Firebase + API, o login directo en modo desarrollo). */
    public void iniciarSesion(String correo, String contrasena) {
        credenciales.setValue(new Credenciales(correo, contrasena));
    }

    /** true si la app usa Firebase (existe google-services.json). */
    public boolean usaFirebase() {
        return authRepo.usaFirebase();
    }

    /**
     * Devuelve true solo la primera vez que se le pasa un resultado. Al girar la pantalla el
     * LiveData entrega otra vez el último valor; con esto no se repite el Snackbar ni la navegación.
     */
    public boolean esResultadoNuevo(Resource<TokenRespuesta> recurso) {
        if (recurso == ultimoAtendido) {
            return false;
        }
        ultimoAtendido = recurso;
        return true;
    }

    /** Correo y contraseña escritos por el usuario. */
    private static final class Credenciales {
        final String correo;
        final String contrasena;

        Credenciales(String correo, String contrasena) {
            this.correo = correo;
            this.contrasena = contrasena;
        }
    }
}
