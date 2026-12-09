package com.biocompost.app.ui.pilas;

import android.app.Application;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.lifecycle.AndroidViewModel;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.Transformations;

import com.biocompost.app.data.remote.dto.MonitoreoDto;
import com.biocompost.app.data.remote.dto.MonitoreoRequest;
import com.biocompost.app.data.remote.dto.PilaDto;
import com.biocompost.app.data.repository.PilaRepository;
import com.biocompost.app.util.Formatos;
import com.biocompost.app.util.Resource;

/**
 * ViewModel del formulario de monitoreo. Guarda lo que debe sobrevivir al girar la pantalla:
 *   - La pila (GET api/pilas/{id}): la cabecera, si está finalizada y su fecha de inicio.
 *   - La fecha elegida en el calendario (por defecto hoy). Los demás campos los conserva Android
 *     solo, porque son EditText con id.
 *   - El guardado (POST api/monitoreos): igual que LoginViewModel, cada vez que cambia la
 *     solicitud, switchMap hace la petición y "resultado" pasa por LOADING -> SUCCESS o ERROR.
 */
public class MonitoreoFormViewModel extends AndroidViewModel {

    private final PilaRepository repo;

    /** Pila a la que se le registra la medición (argumento "idPila"); -1 mientras no se indique. */
    private int idPila = -1;

    /** Cambia cada vez que se quiere recargar la pila (su valor no importa, solo que cambie). */
    private final MutableLiveData<Long> disparadorPila = new MutableLiveData<>();
    private final LiveData<Resource<PilaDto>> pila;

    /** Fecha de la medición "yyyy-MM-dd". Por defecto, hoy. */
    private final MutableLiveData<String> fecha = new MutableLiveData<>(Formatos.hoyIso());

    /** Datos que se envían al pulsar Guardar: cada valor nuevo hace un POST. */
    private final MutableLiveData<MonitoreoRequest> solicitud = new MutableLiveData<>();
    private final LiveData<Resource<MonitoreoDto>> resultado;

    /** Último resultado (SUCCESS / ERROR) que la pantalla ya atendió. */
    private Resource<MonitoreoDto> ultimoAtendido;

    public MonitoreoFormViewModel(@NonNull Application application) {
        super(application);
        repo = new PilaRepository(application);

        // Primero se conectan los disparadores con el repositorio (la pila se pide en iniciar())
        pila = Transformations.switchMap(disparadorPila, momento -> repo.obtener(idPila));
        resultado = Transformations.switchMap(solicitud, datos -> repo.registrarMonitoreo(datos));
    }

    /** El fragment la llama con el argumento "idPila". Solo la primera vez pide la pila (no al girar). */
    public void iniciar(int id) {
        if (idPila == id) {
            return;
        }
        idPila = id;
        refrescar();
    }

    /** Vuelve a pedir la pila (botón Reintentar). */
    public void refrescar() {
        disparadorPila.setValue(System.currentTimeMillis());
    }

    public LiveData<Resource<PilaDto>> getPila() {
        return pila;
    }

    /** La pila ya cargada, o null si todavía no llega (o falló). */
    @Nullable
    public PilaDto getPilaCargada() {
        Resource<PilaDto> recurso = pila.getValue();
        return recurso != null && recurso.status == Resource.Status.SUCCESS ? recurso.data : null;
    }

    public LiveData<String> getFecha() {
        return fecha;
    }

    /** Guarda la fecha elegida en el calendario ("yyyy-MM-dd"). */
    public void setFecha(@NonNull String iso) {
        fecha.setValue(iso);
    }

    public LiveData<Resource<MonitoreoDto>> getResultado() {
        return resultado;
    }

    /** Envía la medición: POST api/monitoreos (solo ADMINISTRADOR). */
    public void guardar(@NonNull MonitoreoRequest datos) {
        solicitud.setValue(datos);
    }

    /** true mientras el POST está en curso (el botón Guardar se deshabilita). */
    public boolean estaGuardando() {
        Resource<MonitoreoDto> recurso = resultado.getValue();
        return recurso != null && recurso.status == Resource.Status.LOADING;
    }

    /**
     * Devuelve true solo la primera vez que se le pasa un resultado. Al girar la pantalla el
     * LiveData entrega otra vez el último valor; con esto no se repite el Snackbar ni la navegación.
     */
    public boolean esResultadoNuevo(Resource<MonitoreoDto> recurso) {
        if (recurso == ultimoAtendido) {
            return false;
        }
        ultimoAtendido = recurso;
        return true;
    }
}
