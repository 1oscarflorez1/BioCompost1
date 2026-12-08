package com.biocompost.app.ui.recolecciones;

import android.app.Application;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.lifecycle.AndroidViewModel;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MediatorLiveData;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.Transformations;

import com.biocompost.app.R;
import com.biocompost.app.data.remote.dto.PilaDto;
import com.biocompost.app.data.remote.dto.ProveedorDto;
import com.biocompost.app.data.remote.dto.RecoleccionDto;
import com.biocompost.app.data.remote.dto.RecoleccionRequest;
import com.biocompost.app.data.repository.PilaRepository;
import com.biocompost.app.data.repository.ProveedorRepository;
import com.biocompost.app.data.repository.RecoleccionRepository;
import com.biocompost.app.util.ApiError;
import com.biocompost.app.util.Formatos;
import com.biocompost.app.util.Resource;

import java.util.ArrayList;
import java.util.List;

/**
 * ViewModel del formulario de recolección (nueva o edición). Sigue el patrón de DashboardViewModel:
 *
 *   1. Carga: un "disparador" + switchMap pide los proveedores activos, las pilas activas y, al
 *      editar, la recolección. "datos" junta las respuestas en un solo Resource para la pantalla.
 *   2. Estado del formulario: guarda lo elegido (proveedor, pila, fecha, tipo y clasificación) para
 *      que no se pierda al girar la pantalla. El peso y las observaciones los conservan sus campos de texto.
 *   3. Guardar: otro switchMap hace POST (nueva) o PUT (edición); el resultado se atiende una sola vez
 *      con esResultadoNuevo(), como en el login.
 */
public class RecoleccionFormViewModel extends AndroidViewModel {

    /** Valor del argumento "idRecoleccion" para una recolección nueva (defaultValue en nav_graph.xml). */
    public static final int SIN_ID = -1;

    private final RecoleccionRepository recoleccionRepo;
    private final ProveedorRepository proveedorRepo;
    private final PilaRepository pilaRepo;

    // ----- 1. Carga de los datos del formulario -----

    /** Cambia cada vez que se quieren (re)cargar los datos (su valor no importa, solo que cambie). */
    private final MutableLiveData<Long> disparador = new MutableLiveData<>();
    private final LiveData<Resource<List<ProveedorDto>>> proveedores;
    private final LiveData<Resource<List<PilaDto>>> pilas;
    private final LiveData<Resource<RecoleccionDto>> recoleccion;

    /** Lo que observa el fragment: LOADING, SUCCESS (todo listo), EMPTY (no hay proveedores) o ERROR. */
    private final MediatorLiveData<Resource<DatosFormulario>> datos = new MediatorLiveData<>();

    // ----- 2. Estado del formulario (sobrevive al girar la pantalla) -----

    private boolean iniciado = false;
    private int idRecoleccion = SIN_ID;
    /** true cuando ya se copiaron al formulario los datos de la recolección que se edita. */
    private boolean precargado = false;

    @Nullable
    private Integer idProveedor;
    /** null = "Sin pila". */
    @Nullable
    private Integer idPila;
    /** "yyyy-MM-dd". */
    @Nullable
    private String fechaIso;
    @Nullable
    private String tipoResiduo;
    private String clasificacion = RecoleccionValidador.APTO;

    // ----- 3. Guardar -----

    /** Cada cuerpo nuevo hace un POST o un PUT. */
    private final MutableLiveData<RecoleccionRequest> solicitud = new MutableLiveData<>();
    private final LiveData<Resource<RecoleccionDto>> resultadoGuardar;

    /** Último resultado (SUCCESS / ERROR) que la pantalla ya atendió. */
    private Resource<RecoleccionDto> ultimoAtendido;

    public RecoleccionFormViewModel(@NonNull Application application) {
        super(application);
        recoleccionRepo = new RecoleccionRepository(application);
        proveedorRepo = new ProveedorRepository(application);
        pilaRepo = new PilaRepository(application);

        // Cada vez que cambia el disparador se piden de nuevo los datos (como en el dashboard).
        // Las peticiones salen cuando el fragment empieza a observar "datos".
        proveedores = Transformations.switchMap(disparador, momento -> proveedorRepo.listarActivos());
        pilas = Transformations.switchMap(disparador, momento -> pilaRepo.listarActivas());
        recoleccion = Transformations.switchMap(disparador, momento -> recoleccionRepo.obtener(idRecoleccion));

        // "datos" escucha las respuestas y las junta. La de la recolección se agrega en iniciar(), solo al editar.
        datos.addSource(proveedores, recurso -> combinar());
        datos.addSource(pilas, recurso -> combinar());

        // Guardar: nueva -> POST api/recolecciones; edición -> PUT api/recolecciones/{id}
        resultadoGuardar = Transformations.switchMap(solicitud, cuerpo -> esEdicion()
                ? recoleccionRepo.actualizar(idRecoleccion, cuerpo)
                : recoleccionRepo.crear(cuerpo));
    }

    /**
     * Lo llama el fragment en onViewCreated con el argumento "idRecoleccion" (-1 = nueva). Solo la
     * primera vez prepara el formulario y pide los datos; al girar la pantalla no hace nada.
     */
    public void iniciar(int idRecoleccion) {
        if (iniciado) {
            return;
        }
        iniciado = true;
        this.idRecoleccion = idRecoleccion;
        if (esEdicion()) {
            datos.addSource(recoleccion, recurso -> combinar());
        } else {
            fechaIso = Formatos.hoyIso(); // recolección nueva: por defecto, la fecha de hoy
        }
        recargar();
    }

    /** true si se edita una recolección existente; false si es nueva. */
    public boolean esEdicion() {
        return idRecoleccion > 0;
    }

    /** Pide de nuevo proveedores, pilas y (al editar) la recolección. Lo usa el botón Reintentar. */
    public void recargar() {
        disparador.setValue(System.currentTimeMillis());
    }

    public LiveData<Resource<DatosFormulario>> getDatos() {
        return datos;
    }

    /**
     * Junta las respuestas en un solo Resource:
     *   - si alguna falló -> ERROR (con Reintentar);
     *   - si alguna sigue cargando -> LOADING;
     *   - si no hay proveedores para elegir -> EMPTY;
     *   - si no -> SUCCESS con las opciones de los desplegables (y la recolección, al editar).
     */
    private void combinar() {
        Resource<List<ProveedorDto>> respuestaProveedores = proveedores.getValue();
        Resource<List<PilaDto>> respuestaPilas = pilas.getValue();
        Resource<RecoleccionDto> respuestaRecoleccion = esEdicion() ? recoleccion.getValue() : null;

        // 1. Si alguna petición falló, se muestra ese error
        ApiError error = primerError(respuestaProveedores, respuestaPilas, respuestaRecoleccion);
        if (error != null) {
            datos.setValue(Resource.error(error));
            return;
        }
        // 2. Mientras alguna siga cargando, la pantalla muestra "Cargando…"
        if (sigueCargando(respuestaProveedores) || sigueCargando(respuestaPilas)
                || (esEdicion() && sigueCargando(respuestaRecoleccion))) {
            datos.setValue(Resource.loading());
            return;
        }
        // 3. Al editar, sin la recolección no hay nada que mostrar (EMPTY = respondió sin datos)
        RecoleccionDto actual = respuestaRecoleccion != null ? respuestaRecoleccion.data : null;
        if (esEdicion() && actual == null) {
            Application app = getApplication();
            datos.setValue(Resource.error(ApiError.deMensaje(ApiError.Tipo.NO_ENCONTRADO,
                    app.getString(R.string.recoleccion_no_encontrada))));
            return;
        }
        // 4. Opciones de los desplegables (con EMPTY, data es null: lista vacía)
        List<ProveedorDto> opcionesProveedor = new ArrayList<>();
        if (respuestaProveedores != null && respuestaProveedores.data != null) {
            opcionesProveedor.addAll(respuestaProveedores.data);
        }
        List<PilaDto> opcionesPila = new ArrayList<>();
        if (respuestaPilas != null && respuestaPilas.data != null) {
            opcionesPila.addAll(respuestaPilas.data);
        }
        if (actual != null) {
            agregarProveedorActual(opcionesProveedor, actual);
            agregarPilaActual(opcionesPila, actual);
        }
        if (opcionesProveedor.isEmpty()) {
            datos.setValue(Resource.empty()); // no hay proveedores activos: no se puede registrar nada
            return;
        }
        datos.setValue(Resource.success(new DatosFormulario(opcionesProveedor, opcionesPila, actual)));
    }

    /** El error de la primera petición que falló, o null si ninguna falló. */
    @Nullable
    private static ApiError primerError(Resource<?>... respuestas) {
        for (Resource<?> respuesta : respuestas) {
            if (respuesta != null && respuesta.status == Resource.Status.ERROR) {
                return respuesta.error != null ? respuesta.error : ApiError.deMensaje(ApiError.Tipo.DESCONOCIDO, null);
            }
        }
        return null;
    }

    private static boolean sigueCargando(@Nullable Resource<?> respuesta) {
        return respuesta == null || respuesta.status == Resource.Status.LOADING;
    }

    /**
     * Al editar, el proveedor de la recolección pudo quedar inactivo y ya no viene en la lista de
     * activos. Se agrega para poder conservarlo: el backend acepta mantener el proveedor que ya tenía
     * (recolecciones_service._validar_proveedor lo compara con el actual).
     */
    private static void agregarProveedorActual(List<ProveedorDto> opciones, RecoleccionDto actual) {
        if (actual.idProveedor == null) {
            return;
        }
        for (ProveedorDto proveedor : opciones) {
            if (actual.idProveedor.equals(proveedor.idProveedor)) {
                return; // sigue activo: ya está en la lista
            }
        }
        ProveedorDto inactivo = new ProveedorDto();
        inactivo.idProveedor = actual.idProveedor;
        inactivo.nombre = actual.proveedor;
        inactivo.municipio = actual.municipio;
        inactivo.activo = "N";
        opciones.add(inactivo);
    }

    /**
     * Igual con la pila: la lista solo trae pilas activas (solo_activas=true quita las FINALIZADAS).
     * Si la recolección ya estaba en una pila que finalizó, se agrega para poder conservarla
     * (recolecciones_service._validar_pila acepta la pila que ya tenía).
     */
    private static void agregarPilaActual(List<PilaDto> opciones, RecoleccionDto actual) {
        if (actual.idPila == null) {
            return;
        }
        for (PilaDto pila : opciones) {
            if (actual.idPila.equals(pila.idPila)) {
                return; // sigue activa: ya está en la lista
            }
        }
        PilaDto finalizada = new PilaDto();
        finalizada.idPila = actual.idPila;
        finalizada.codigo = actual.pila;
        finalizada.fase = "FINALIZADA"; // si no vino en la lista de activas, es porque ya finalizó
        opciones.add(finalizada);
    }

    // ------------------------------------------------------------------
    // Estado del formulario
    // ------------------------------------------------------------------

    /** true si ya se copiaron al formulario los datos de la recolección que se edita. */
    public boolean yaSePrecargo() {
        return precargado;
    }

    /** Copia lo elegido en la recolección que se edita (proveedor, pila, fecha, tipo y clasificación). */
    public void precargar(@NonNull RecoleccionDto actual) {
        precargado = true;
        idProveedor = actual.idProveedor;
        idPila = actual.idPila;
        // La API envía "yyyy-MM-dd"; si llegara con hora, se toma solo la fecha
        String fecha = actual.fechaRecoleccion;
        fechaIso = fecha != null && fecha.length() > 10 ? fecha.substring(0, 10) : fecha;
        tipoResiduo = actual.tipoResiduo;
        clasificacion = actual.clasificacion != null ? actual.clasificacion : RecoleccionValidador.APTO;
    }

    @Nullable
    public Integer getIdProveedor() {
        return idProveedor;
    }

    public void setIdProveedor(@Nullable Integer idProveedor) {
        this.idProveedor = idProveedor;
    }

    @Nullable
    public Integer getIdPila() {
        return idPila;
    }

    /** null = "Sin pila". */
    public void setIdPila(@Nullable Integer idPila) {
        this.idPila = idPila;
    }

    @Nullable
    public String getFechaIso() {
        return fechaIso;
    }

    public void setFechaIso(@Nullable String fechaIso) {
        this.fechaIso = fechaIso;
    }

    @Nullable
    public String getTipoResiduo() {
        return tipoResiduo;
    }

    public void setTipoResiduo(@Nullable String tipoResiduo) {
        this.tipoResiduo = tipoResiduo;
    }

    public String getClasificacion() {
        return clasificacion;
    }

    /** APTO, CONDICIONADO o RECHAZADO. Un residuo RECHAZADO no ingresa a ninguna pila: se quita la pila. */
    public void setClasificacion(@NonNull String clasificacion) {
        this.clasificacion = clasificacion;
        if (RecoleccionValidador.RECHAZADO.equals(clasificacion)) {
            idPila = null;
        }
    }

    // ------------------------------------------------------------------
    // Guardar
    // ------------------------------------------------------------------

    public LiveData<Resource<RecoleccionDto>> getResultadoGuardar() {
        return resultadoGuardar;
    }

    /** Envía el formulario (ya validado): POST si es nueva, PUT si se edita. */
    public void guardar(@NonNull RecoleccionRequest cuerpo) {
        solicitud.setValue(cuerpo);
    }

    /**
     * Devuelve true solo la primera vez que se le pasa un resultado. Al girar la pantalla el
     * LiveData entrega otra vez el último valor; con esto no se repite el Snackbar ni la navegación.
     */
    public boolean esResultadoNuevo(Resource<RecoleccionDto> recurso) {
        if (recurso == ultimoAtendido) {
            return false;
        }
        ultimoAtendido = recurso;
        return true;
    }

    // ------------------------------------------------------------------
    // Datos que necesita la pantalla
    // ------------------------------------------------------------------

    /** Lo que el formulario necesita para mostrarse: las opciones de los desplegables y, al editar, la recolección. */
    public static final class DatosFormulario {

        /** Proveedores activos (más el actual de la recolección, si ya está inactivo). */
        public final List<ProveedorDto> proveedores;

        /** Pilas activas (más la actual de la recolección, si ya finalizó). */
        public final List<PilaDto> pilas;

        /** La recolección que se edita; null si es nueva. */
        @Nullable
        public final RecoleccionDto recoleccion;

        DatosFormulario(List<ProveedorDto> proveedores, List<PilaDto> pilas, @Nullable RecoleccionDto recoleccion) {
            this.proveedores = proveedores;
            this.pilas = pilas;
            this.recoleccion = recoleccion;
        }
    }
}
