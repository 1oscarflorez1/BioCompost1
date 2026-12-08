package com.biocompost.app.ui.recolecciones;

import android.app.Application;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.lifecycle.AndroidViewModel;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MediatorLiveData;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.Transformations;

import com.biocompost.app.auth.SessionManager;
import com.biocompost.app.data.remote.dto.MensajeDto;
import com.biocompost.app.data.remote.dto.RecoleccionDto;
import com.biocompost.app.data.repository.RecoleccionRepository;
import com.biocompost.app.util.Resource;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Objects;

/**
 * ViewModel de la lista de recolecciones. Sigue el patrón de DashboardViewModel (disparador +
 * switchMap) y agrega dos cosas:
 *
 *   1. Filtros EN EL CELULAR: la API devuelve todas las recolecciones (GET api/recolecciones) y aquí
 *      se filtran por texto (proveedor o municipio), por autor ("Mías") y por clasificación.
 *      Cambiar un filtro no hace otra petición.
 *   2. Eliminar (DELETE api/recolecciones/{id}): otro switchMap; su resultado se atiende una sola
 *      vez con esEliminacionNueva(), igual que esResultadoNuevo() del login.
 *
 * Como el ViewModel sobrevive al girar la pantalla, la lista y los filtros no se pierden.
 */
public class RecoleccionesViewModel extends AndroidViewModel {

    private final RecoleccionRepository repo;
    private final SessionManager sesion;

    // ----- Lista -----

    /** Cambia cada vez que se quiere recargar la lista (su valor no importa, solo que cambie). */
    private final MutableLiveData<Long> disparador = new MutableLiveData<>();

    /** Respuesta de la API tal como llega (todas las recolecciones, sin filtrar). */
    private final LiveData<Resource<List<RecoleccionDto>>> respuesta;

    /** Lo que observa el fragment: la respuesta de la API con los filtros aplicados. */
    private final MediatorLiveData<Resource<List<RecoleccionDto>>> recolecciones = new MediatorLiveData<>();

    // ----- Filtros (los cambian la búsqueda y los chips de la pantalla) -----

    /** Texto buscado en minúsculas; null = sin búsqueda. */
    @Nullable
    private String texto = null;

    /** true = solo las que registró el usuario de la sesión. */
    private boolean soloMias = false;

    /** APTO, CONDICIONADO o RECHAZADO; null = todas las clasificaciones. */
    @Nullable
    private String clasificacion = null;

    // ----- Eliminar -----

    /** Id de la recolección que se quiere eliminar: cada valor nuevo hace un DELETE. */
    private final MutableLiveData<Integer> idAEliminar = new MutableLiveData<>();
    private final LiveData<Resource<MensajeDto>> eliminacion;

    /** Último resultado de eliminar (SUCCESS / ERROR) que la pantalla ya atendió. */
    private Resource<MensajeDto> ultimaEliminacionAtendida;

    public RecoleccionesViewModel(@NonNull Application application) {
        super(application);
        repo = new RecoleccionRepository(application);
        sesion = SessionManager.get(application);

        // 1. Primero se conecta cada disparador con su petición...
        respuesta = Transformations.switchMap(disparador, momento -> repo.listar(null, null));
        eliminacion = Transformations.switchMap(idAEliminar, id -> repo.eliminar(id));

        // MediatorLiveData = un LiveData que escucha a otro: cada respuesta nueva de la API se filtra
        recolecciones.addSource(respuesta, recurso -> aplicarFiltros());

        // 2. ...y después se hace la primera carga. La petición sale cuando el fragment empieza a observar.
        refrescar();
    }

    /** Lista filtrada: LOADING, SUCCESS (puede quedar vacía por el filtro), EMPTY (la API no trajo nada) o ERROR. */
    public LiveData<Resource<List<RecoleccionDto>>> getRecolecciones() {
        return recolecciones;
    }

    /** Resultado de eliminar una recolección. */
    public LiveData<Resource<MensajeDto>> getEliminacion() {
        return eliminacion;
    }

    /** Vuelve a pedir GET api/recolecciones (deslizar hacia abajo, Reintentar o al volver del formulario). */
    public void refrescar() {
        disparador.setValue(System.currentTimeMillis());
    }

    // ------------------------------------------------------------------
    // Filtros
    // ------------------------------------------------------------------

    @Nullable
    public String getTexto() {
        return texto;
    }

    /** Campo de búsqueda: busca el texto en el nombre del proveedor o en el municipio (null = sin búsqueda). */
    public void setTexto(@Nullable String nuevoTexto) {
        String limpio = nuevoTexto == null || nuevoTexto.trim().isEmpty()
                ? null
                : nuevoTexto.trim().toLowerCase(Locale.ROOT);
        if (Objects.equals(limpio, texto)) {
            return; // no cambió (por ejemplo, al girar la pantalla el campo vuelve a poner el mismo texto)
        }
        texto = limpio;
        aplicarFiltros();
    }

    public boolean isSoloMias() {
        return soloMias;
    }

    /** Chip "Todas" (false) o "Mías" (true). */
    public void setSoloMias(boolean soloMias) {
        this.soloMias = soloMias;
        aplicarFiltros();
    }

    @Nullable
    public String getClasificacion() {
        return clasificacion;
    }

    /** Chip de clasificación: APTO, CONDICIONADO, RECHAZADO o null para "Todas". */
    public void setClasificacion(@Nullable String clasificacion) {
        this.clasificacion = clasificacion;
        aplicarFiltros();
    }

    /**
     * Vuelve a calcular la lista que ve el fragment con la última respuesta de la API y los filtros
     * elegidos. LOADING, EMPTY y ERROR pasan tal cual; en SUCCESS se dejan solo las que cumplen los filtros.
     */
    private void aplicarFiltros() {
        Resource<List<RecoleccionDto>> recurso = respuesta.getValue();
        if (recurso == null) {
            return; // todavía no se ha pedido la lista
        }
        if (recurso.status != Resource.Status.SUCCESS || recurso.data == null) {
            recolecciones.setValue(recurso);
            return;
        }
        Integer idUsuario = sesion.getIdUsuario();
        List<RecoleccionDto> filtradas = new ArrayList<>();
        for (RecoleccionDto recoleccion : recurso.data) {
            if (texto != null && !contieneTexto(recoleccion.proveedor) && !contieneTexto(recoleccion.municipio)) {
                continue; // ni el proveedor ni el municipio tienen el texto buscado
            }
            if (soloMias && !Objects.equals(recoleccion.idUsuario, idUsuario)) {
                continue; // la registró otro usuario
            }
            if (clasificacion != null && !clasificacion.equals(recoleccion.clasificacion)) {
                continue; // tiene otra clasificación
            }
            filtradas.add(recoleccion);
        }
        // Puede quedar vacía: el fragment lo distingue del EMPTY de la API y muestra un mensaje del filtro
        recolecciones.setValue(Resource.success(filtradas));
    }

    /** true si el valor contiene el texto buscado, sin importar mayúsculas ("cali" encuentra "Cali"). */
    private boolean contieneTexto(@Nullable String valor) {
        return valor != null && texto != null && valor.toLowerCase(Locale.ROOT).contains(texto);
    }

    // ------------------------------------------------------------------
    // Eliminar (solo administrador; si otro rol lo intenta, el backend responde 403)
    // ------------------------------------------------------------------

    /** Hace DELETE api/recolecciones/{id}. */
    public void eliminar(int idRecoleccion) {
        idAEliminar.setValue(idRecoleccion);
    }

    /** true mientras hay un DELETE en curso (para no lanzar otro al mismo tiempo). */
    public boolean estaEliminando() {
        Resource<MensajeDto> actual = eliminacion.getValue();
        return actual != null && actual.status == Resource.Status.LOADING;
    }

    /**
     * Devuelve true solo la primera vez que se le pasa un resultado. Al girar la pantalla el LiveData
     * entrega otra vez el último valor; con esto no se repite el Snackbar ni la recarga.
     */
    public boolean esEliminacionNueva(Resource<MensajeDto> recurso) {
        if (recurso == ultimaEliminacionAtendida) {
            return false;
        }
        ultimaEliminacionAtendida = recurso;
        return true;
    }
}
