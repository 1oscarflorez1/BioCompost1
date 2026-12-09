package com.biocompost.app.ui.reportes;

import android.app.Application;
import android.net.Uri;
import android.os.Build;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.annotation.RequiresApi;
import androidx.lifecycle.AndroidViewModel;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MediatorLiveData;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.SavedStateHandle;
import androidx.lifecycle.Transformations;

import com.biocompost.app.data.remote.dto.ReporteMensualDto;
import com.biocompost.app.data.remote.dto.ReporteProveedorDto;
import com.biocompost.app.data.repository.ReporteRepository;
import com.biocompost.app.ui.common.DescargaArchivos;
import com.biocompost.app.util.Event;
import com.biocompost.app.util.Formatos;
import com.biocompost.app.util.Resource;

import java.util.ArrayList;
import java.util.Calendar;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

/**
 * ViewModel de Reportes. Sigue el patrón de DashboardViewModel (disparador + switchMap), con tres
 * peticiones:
 *   1. Años con información (GET api/reportes/anios): llenan el desplegable y deciden el año por defecto.
 *   2. Consolidado mensual del año elegido (GET api/reportes/mensual?anio=).
 *   3. Aporte por proveedor en el rango de fechas elegido (GET api/reportes/proveedores).
 *
 * El año y el rango elegidos son los disparadores de switchMap: cambiarlos hace la petición nueva
 * y, como viven en el ViewModel, sobreviven al girar la pantalla.
 *
 * También arma los CSV de "Descargar" (ReporteCsv) con los datos que están en pantalla y guarda el
 * archivo con DescargaArchivos; el resultado llega como Event para mostrar el Snackbar una sola vez.
 * El CSV que espera a "Guardar como" (Android 7-9) se guarda en el SavedStateHandle: así no se
 * pierde aunque Android cierre la app mientras el usuario elige dónde guardarlo.
 */
public class ReportesViewModel extends AndroidViewModel {

    /** Claves del CSV pendiente de "Guardar como" en el SavedStateHandle. */
    private static final String CLAVE_PENDIENTE_NOMBRE = "reportes_csv_pendiente_nombre";
    private static final String CLAVE_PENDIENTE_CONTENIDO = "reportes_csv_pendiente_contenido";

    private final ReporteRepository repo;

    // ----- Disparadores: cada vez que cambia su valor, switchMap hace una petición nueva -----

    /** Cambia cada vez que se quiere recargar la lista de años (su valor no importa, solo que cambie). */
    private final MutableLiveData<Long> disparadorAnios = new MutableLiveData<>();

    /** Año elegido en el desplegable: dispara el consolidado mensual. */
    private final MutableLiveData<Integer> anioElegido = new MutableLiveData<>();

    /** Rango de fechas elegido: dispara el aporte por proveedor. */
    private final MutableLiveData<RangoFechas> rango = new MutableLiveData<>();

    // ----- Lo que observa el fragment -----

    /** Años del desplegable, del más reciente al más antiguo (cuando tiene valor, nunca está vacía). */
    private final MediatorLiveData<List<Integer>> aniosDisponibles = new MediatorLiveData<>();
    private final LiveData<Resource<ReporteMensualDto>> mensual;
    private final LiveData<Resource<List<ReporteProveedorDto>>> proveedores;

    // ----- Descarga de los reportes en CSV -----

    /** Resultado de cada descarga. Event: el Snackbar se muestra una sola vez, aunque se gire la pantalla. */
    private final MutableLiveData<Event<ResultadoDescarga>> resultadoDescarga = new MutableLiveData<>();

    /**
     * Android 7-9: aquí espera el CSV mientras el usuario elige dónde guardarlo en "Guardar como"
     * (nombre y contenido, unos pocos KB). Se guarda en el SavedStateHandle y no en un campo normal
     * para que sobreviva al girar la pantalla y también si Android cierra la app con el selector abierto.
     */
    private final SavedStateHandle estadoGuardado;

    /** true mientras se escribe un archivo: evita guardar dos veces con un doble toque. */
    private boolean descargando;

    /** El fragment lo crea con su fábrica por defecto, que entrega el SavedStateHandle de la pantalla. */
    public ReportesViewModel(@NonNull Application application, @NonNull SavedStateHandle estadoGuardado) {
        super(application);
        this.estadoGuardado = estadoGuardado;
        repo = new ReporteRepository(application);

        // 1. Primero se conecta cada disparador con su petición (como en el dashboard)...
        //    El orden importa: si un disparador ya tuviera valor al crear su switchMap, la petición
        //    saldría de inmediato y otra vez cuando el fragment empiece a observar (dos peticiones).
        LiveData<Resource<List<Integer>>> respuestaAnios =
                Transformations.switchMap(disparadorAnios, momento -> repo.anios());
        mensual = Transformations.switchMap(anioElegido, anio -> repo.mensual(anio));
        // El backend devuelve TODOS los proveedores (también los que no aportaron nada en el rango):
        // soloConAportes() deja los que tienen recolecciones, para mostrar el mensaje de vacío si no hay
        proveedores = Transformations.map(
                Transformations.switchMap(rango,
                        rangoActual -> repo.porProveedor(rangoActual.desde, rangoActual.hasta)),
                ReportesViewModel::soloConAportes);

        // MediatorLiveData = un LiveData que escucha a otro. Cuando llega la respuesta de los años,
        // alRecibirAnios() llena el desplegable y, la primera vez, elige el año por defecto.
        // Por eso el fragment SIEMPRE debe observar getAniosDisponibles().
        aniosDisponibles.addSource(respuestaAnios, this::alRecibirAnios);

        // 2. ...y después se hace la primera carga (la petición sale cuando el fragment empieza a observar).
        disparadorAnios.setValue(System.currentTimeMillis());
    }

    public LiveData<List<Integer>> getAniosDisponibles() {
        return aniosDisponibles;
    }

    public LiveData<Integer> getAnioElegido() {
        return anioElegido;
    }

    public LiveData<RangoFechas> getRango() {
        return rango;
    }

    public LiveData<Resource<ReporteMensualDto>> getMensual() {
        return mensual;
    }

    public LiveData<Resource<List<ReporteProveedorDto>>> getProveedores() {
        return proveedores;
    }

    public LiveData<Event<ResultadoDescarga>> getResultadoDescarga() {
        return resultadoDescarga;
    }

    // ------------------------------------------------------------------
    // Descarga en CSV (los mismos archivos que descarga la página web)
    // ------------------------------------------------------------------

    /** true si el consolidado en pantalla cargó bien y tiene al menos un mes (habilita "Descargar"). */
    public boolean hayMensualParaDescargar() {
        Resource<ReporteMensualDto> recurso = mensual.getValue();
        return recurso != null && recurso.status == Resource.Status.SUCCESS && recurso.data != null
                && recurso.data.meses != null && !recurso.data.meses.isEmpty();
    }

    /** true si el aporte por proveedor en pantalla cargó bien y tiene filas (habilita "Descargar"). */
    public boolean hayProveedoresParaDescargar() {
        Resource<List<ReporteProveedorDto>> recurso = proveedores.getValue();
        return recurso != null && recurso.status == Resource.Status.SUCCESS && recurso.data != null
                && !recurso.data.isEmpty() && rango.getValue() != null;
    }

    /** CSV del consolidado que está en pantalla (el año de la respuesta), o null si no hay datos. */
    @Nullable
    public ReporteCsv.Archivo archivoMensual() {
        if (!hayMensualParaDescargar()) {
            return null;
        }
        ReporteMensualDto datos = mensual.getValue().data;
        Integer anio = datos.anio != null ? datos.anio : anioElegido.getValue();
        return new ReporteCsv.Archivo(ReporteCsv.nombreMensual(anio), ReporteCsv.mensual(datos));
    }

    /**
     * CSV del aporte por proveedor que está en pantalla (solo los proveedores con recolecciones en
     * el rango elegido, igual que la lista), o null si no hay datos.
     */
    @Nullable
    public ReporteCsv.Archivo archivoProveedores() {
        if (!hayProveedoresParaDescargar()) {
            return null;
        }
        RangoFechas actual = rango.getValue();
        return new ReporteCsv.Archivo(ReporteCsv.nombreProveedores(actual.desde, actual.hasta),
                ReporteCsv.proveedores(proveedores.getValue().data));
    }

    /** Android 10+: guarda el archivo directo en la carpeta Descargas. */
    @RequiresApi(api = Build.VERSION_CODES.Q)
    public void guardarEnDescargas(@NonNull ReporteCsv.Archivo archivo) {
        if (descargando) {
            return;
        }
        descargando = true;
        DescargaArchivos.guardarEnDescargas(getApplication(), archivo.nombre, DescargaArchivos.MIME_CSV,
                archivo.contenido, uri -> alTerminarDescarga(uri, true));
    }

    /**
     * true mientras se escribe un archivo o hay un "Guardar como" abierto esperando respuesta.
     * El fragment no abre otro selector en ese caso: con un doble toque se abrirían dos, y el
     * segundo dejaría un archivo vacío en la carpeta elegida.
     */
    public boolean ocupado() {
        return descargando || estadoGuardado.contains(CLAVE_PENDIENTE_NOMBRE);
    }

    /** Android 7-9: guarda el CSV mientras el usuario elige dónde guardarlo. */
    public void esperarUbicacion(@NonNull ReporteCsv.Archivo archivo) {
        estadoGuardado.set(CLAVE_PENDIENTE_NOMBRE, archivo.nombre);
        estadoGuardado.set(CLAVE_PENDIENTE_CONTENIDO, archivo.contenido);
    }

    /**
     * Android 7-9: respuesta de "Guardar como". Con null el usuario canceló y no se muestra nada.
     *
     * Cuando llega un uri, el sistema YA creó el archivo (vacío) en la carpeta elegida. Si no hay
     * CSV pendiente o ya se está escribiendo otro, se borra ese archivo vacío antes de avisar que
     * falló, para no dejar un reporte_*.csv en blanco junto al bueno.
     */
    public void guardarEnUbicacion(@Nullable Uri uri) {
        String contenido = estadoGuardado.get(CLAVE_PENDIENTE_CONTENIDO);
        estadoGuardado.remove(CLAVE_PENDIENTE_NOMBRE);
        estadoGuardado.remove(CLAVE_PENDIENTE_CONTENIDO);
        if (uri == null) {
            return;
        }
        if (contenido == null || descargando) {
            // No se usa alTerminarDescarga(): si hay otra escritura en curso, "descargando" debe seguir en true
            DescargaArchivos.descartar(getApplication(), uri,
                    nada -> resultadoDescarga.setValue(new Event<>(new ResultadoDescarga(null, false))));
            return;
        }
        descargando = true;
        DescargaArchivos.escribirEnUri(getApplication(), uri, contenido,
                guardado -> alTerminarDescarga(guardado, false));
    }

    /** Llega en el hilo principal cuando termina de escribirse el archivo (uri = null si falló). */
    private void alTerminarDescarga(@Nullable Uri uri, boolean enDescargas) {
        descargando = false;
        resultadoDescarga.setValue(new Event<>(new ResultadoDescarga(uri, enDescargas)));
    }

    /**
     * Cambia el año del reporte: pide el consolidado de ese año y vuelve a poner el rango de
     * proveedores en el rango por defecto del año (así se piden los dos reportes de nuevo).
     */
    public void elegirAnio(int anio) {
        Integer actual = anioElegido.getValue();
        if (actual != null && actual == anio) {
            return; // es el mismo año: no hace falta pedir nada
        }
        anioElegido.setValue(anio);
        rango.setValue(RangoFechas.porDefecto(anio, Formatos.hoyIso()));
    }

    /**
     * Rango elegido en el calendario ("yyyy-MM-dd"): se vuelve a pedir solo el aporte por proveedor.
     * El calendario de rango ya garantiza que desde no es posterior a hasta.
     */
    public void elegirRango(@NonNull String desde, @NonNull String hasta) {
        rango.setValue(new RangoFechas(desde, hasta));
    }

    /** Deslizar hacia abajo o "Reintentar" del estado principal: vuelve a pedir los tres reportes. */
    public void refrescar() {
        // Los años (por si apareció información de un año nuevo)
        disparadorAnios.setValue(System.currentTimeMillis());
        // El consolidado del año que se está viendo. Volver a poner el MISMO valor también
        // dispara switchMap, así que sale una petición nueva.
        Integer anio = anioElegido.getValue();
        if (anio != null) {
            anioElegido.setValue(anio);
        }
        recargarProveedores();
    }

    /** "Reintentar" de la sección de proveedores: vuelve a pedir ese reporte con el mismo rango. */
    public void recargarProveedores() {
        RangoFechas actual = rango.getValue();
        if (actual != null) {
            rango.setValue(actual);
        }
    }

    /**
     * Llega la respuesta de GET api/reportes/anios.
     *   - SUCCESS: se usan esos años, del más reciente al más antiguo.
     *   - EMPTY o ERROR: si el desplegable ya tenía años se dejan; si no, se usa el año actual.
     * La primera vez se elige el primer año de la lista (el más reciente).
     */
    private void alRecibirAnios(Resource<List<Integer>> recurso) {
        if (recurso == null || recurso.status == Resource.Status.LOADING) {
            return; // todavía no llega la respuesta
        }
        List<Integer> anios = new ArrayList<>();
        if (recurso.status == Resource.Status.SUCCESS && recurso.data != null) {
            for (Integer anio : recurso.data) {
                if (anio != null && !anios.contains(anio)) {
                    anios.add(anio);
                }
            }
        }
        if (anios.isEmpty()) {
            if (aniosDisponibles.getValue() != null) {
                return; // falló al refrescar: se conservan los años que ya estaban en el desplegable
            }
            anios.add(anioActual());
        }
        // El año que se está viendo siempre debe aparecer en el desplegable
        Integer elegido = anioElegido.getValue();
        if (elegido != null && !anios.contains(elegido)) {
            anios.add(elegido);
        }
        Collections.sort(anios, Collections.reverseOrder()); // el más reciente primero
        aniosDisponibles.setValue(anios);

        if (elegido == null) {
            elegirAnio(anios.get(0)); // primera carga: por defecto, el año más reciente
        }
    }

    /**
     * Quita del reporte los proveedores sin recolecciones en el rango (num_recolecciones = 0).
     * Si no queda ninguno, devuelve EMPTY y la sección muestra "No hay aportes... en el rango elegido".
     * LOADING y ERROR pasan sin cambios.
     */
    private static Resource<List<ReporteProveedorDto>> soloConAportes(Resource<List<ReporteProveedorDto>> recurso) {
        if (recurso == null || recurso.status != Resource.Status.SUCCESS || recurso.data == null) {
            return recurso;
        }
        List<ReporteProveedorDto> conAportes = new ArrayList<>();
        for (ReporteProveedorDto fila : recurso.data) {
            if (fila != null && fila.numRecolecciones != null && fila.numRecolecciones > 0) {
                conAportes.add(fila);
            }
        }
        return conAportes.isEmpty() ? Resource.empty() : Resource.success(conAportes);
    }

    /** Año actual según la fecha del celular. */
    private static int anioActual() {
        return Calendar.getInstance().get(Calendar.YEAR);
    }

    /** Resultado de una descarga: el archivo guardado (null si falló) y si quedó en Descargas. */
    public static final class ResultadoDescarga {
        @Nullable
        public final Uri uri;
        /** true: se guardó directo en Descargas (Android 10+); false: donde lo eligió el usuario. */
        public final boolean enDescargas;

        public ResultadoDescarga(@Nullable Uri uri, boolean enDescargas) {
            this.uri = uri;
            this.enDescargas = enDescargas;
        }
    }

    /**
     * Rango de fechas del reporte por proveedor, como lo pide la API ("yyyy-MM-dd").
     * Es Java puro (sin clases de Android): el rango por defecto se prueba en RangoFechasTest.
     */
    public static final class RangoFechas {

        public final String desde;
        public final String hasta;

        public RangoFechas(@NonNull String desde, @NonNull String hasta) {
            this.desde = desde;
            this.hasta = hasta;
        }

        /**
         * Rango por defecto de un año: del 1 de enero hasta hoy, o hasta el 31 de diciembre si el
         * año ya terminó (el menor de los dos). Las fechas "yyyy-MM-dd" se comparan como texto:
         * "2026-12-07" va antes que "2026-12-31".
         *
         * @param hoyIso la fecha de hoy "yyyy-MM-dd" (en la app, Formatos.hoyIso())
         */
        @NonNull
        public static RangoFechas porDefecto(int anio, @NonNull String hoyIso) {
            String desde = String.format(Locale.US, "%04d-01-01", anio);
            String finDeAnio = String.format(Locale.US, "%04d-12-31", anio);
            String hasta = hoyIso.compareTo(finDeAnio) < 0 ? hoyIso : finDeAnio;
            if (hasta.compareTo(desde) < 0) {
                // El año todavía no empieza (por ejemplo, el reloj del celular está atrasado):
                // se usa un solo día para no enviar un rango invertido (la API respondería 400)
                hasta = desde;
            }
            return new RangoFechas(desde, hasta);
        }
    }
}
