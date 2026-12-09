package com.biocompost.app.ui.lotes;

import android.app.Application;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.lifecycle.AndroidViewModel;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.Transformations;

import com.biocompost.app.data.remote.dto.LoteDto;
import com.biocompost.app.data.remote.dto.LoteRequest;
import com.biocompost.app.data.remote.dto.PilaDto;
import com.biocompost.app.data.repository.LoteRepository;
import com.biocompost.app.data.repository.PilaRepository;
import com.biocompost.app.util.Formatos;
import com.biocompost.app.util.Resource;

import java.util.ArrayList;
import java.util.List;

/**
 * ViewModel del formulario "Nuevo lote". Usa dos veces el patrón disparador + switchMap:
 *   1. Pilas del desplegable (GET api/pilas), dejando solo las que están en MADURACION o FINALIZADA.
 *   2. Guardado (POST api/lotes). Como en LoginViewModel, esResultadoNuevo() hace que el SUCCESS o el
 *      ERROR se atiendan una sola vez (no se repiten al girar la pantalla).
 *
 * También guarda lo que el usuario eligió en los desplegables y en el calendario (pila, fecha,
 * calidad y estado) para que no se pierda al girar. Los textos escritos los conserva Android solo.
 */
public class LoteFormViewModel extends AndroidViewModel {

    private final LoteRepository loteRepo;
    private final PilaRepository pilaRepo;

    // ----- 1. Pilas del desplegable -----

    /** Cambia cada vez que se quieren pedir las pilas (su valor no importa, solo que cambie). */
    private final MutableLiveData<Long> disparadorPilas = new MutableLiveData<>();
    private final LiveData<Resource<List<PilaDto>>> pilasAptas;

    // ----- 2. Guardado -----

    /** Datos del lote que se envían; cada valor nuevo hace un POST. */
    private final MutableLiveData<LoteRequest> solicitud = new MutableLiveData<>();
    private final LiveData<Resource<LoteDto>> resultado;
    /** Último resultado (SUCCESS / ERROR) que la pantalla ya atendió. */
    private Resource<LoteDto> ultimoAtendido;

    // ----- Opciones elegidas (sobreviven al girar la pantalla) -----

    private Integer idPila;
    /** "yyyy-MM-dd"; por defecto hoy (normalmente el lote se registra el día que se produce). */
    private String fechaProduccion = Formatos.hoyIso();
    private String calidad = LoteValidador.CALIDAD_POR_DEFECTO;
    private String estado = LoteValidador.ESTADO_POR_DEFECTO;

    public LoteFormViewModel(@NonNull Application application) {
        super(application);
        loteRepo = new LoteRepository(application);
        pilaRepo = new PilaRepository(application);

        // 1. Primero se conectan los disparadores con los repositorios (como en el dashboard)...
        LiveData<Resource<List<PilaDto>>> todasLasPilas =
                Transformations.switchMap(disparadorPilas, momento -> pilaRepo.listar(null));
        pilasAptas = Transformations.map(todasLasPilas, LoteFormViewModel::soloPilasAptas);
        resultado = Transformations.switchMap(solicitud, datos -> loteRepo.crear(datos));

        // 2. ...y después se piden las pilas (la petición sale cuando el fragment empieza a observar)
        recargarPilas();
    }

    /** Pilas que pueden producir un lote (SUCCESS con lista vacía si no hay ninguna). */
    public LiveData<Resource<List<PilaDto>>> getPilasAptas() {
        return pilasAptas;
    }

    /** Resultado del POST: LOADING -> SUCCESS o ERROR. */
    public LiveData<Resource<LoteDto>> getResultado() {
        return resultado;
    }

    /** Vuelve a pedir las pilas (botón Reintentar si falló la carga). */
    public void recargarPilas() {
        disparadorPilas.setValue(System.currentTimeMillis());
    }

    /** Envía el lote (los datos ya pasaron por LoteValidador). */
    public void guardar(@NonNull LoteRequest datos) {
        solicitud.setValue(datos);
    }

    /**
     * Devuelve true solo la primera vez que se le pasa un resultado. Al girar la pantalla el
     * LiveData entrega otra vez el último valor; con esto no se repite el Snackbar ni la navegación.
     */
    public boolean esResultadoNuevo(Resource<LoteDto> recurso) {
        if (recurso == ultimoAtendido) {
            return false;
        }
        ultimoAtendido = recurso;
        return true;
    }

    // ----- Opciones elegidas -----

    @Nullable
    public Integer getIdPila() {
        return idPila;
    }

    public void setIdPila(@Nullable Integer idPila) {
        this.idPila = idPila;
    }

    @Nullable
    public String getFechaProduccion() {
        return fechaProduccion;
    }

    /** @param iso fecha elegida en el calendario, "yyyy-MM-dd" */
    public void setFechaProduccion(@Nullable String iso) {
        this.fechaProduccion = iso;
    }

    @NonNull
    public String getCalidad() {
        return calidad;
    }

    public void setCalidad(@NonNull String calidad) {
        this.calidad = calidad;
    }

    @NonNull
    public String getEstado() {
        return estado;
    }

    public void setEstado(@NonNull String estado) {
        this.estado = estado;
    }

    /**
     * Deja solo las pilas que pueden producir abono (MADURACION o FINALIZADA, ver LoteValidador).
     * Si no queda ninguna (o la API no devolvió pilas) entrega SUCCESS con la lista VACÍA: así el
     * formulario muestra el aviso "No hay pilas en maduración o finalizadas" y deshabilita Guardar.
     * LOADING y ERROR pasan sin cambios.
     */
    static Resource<List<PilaDto>> soloPilasAptas(Resource<List<PilaDto>> recurso) {
        if (recurso == null || recurso.status == Resource.Status.LOADING
                || recurso.status == Resource.Status.ERROR) {
            return recurso;
        }
        List<PilaDto> aptas = new ArrayList<>();
        if (recurso.data != null) {
            for (PilaDto pila : recurso.data) {
                if (pila != null && LoteValidador.pilaPuedeProducirLote(pila.fase)) {
                    aptas.add(pila);
                }
            }
        }
        return Resource.success(aptas);
    }
}
