package com.biocompost.app.ui.reportes;

import android.app.Application;

import androidx.annotation.NonNull;
import androidx.lifecycle.AndroidViewModel;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MediatorLiveData;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.Transformations;

import com.biocompost.app.data.remote.dto.ReporteMensualDto;
import com.biocompost.app.data.remote.dto.ReporteProveedorDto;
import com.biocompost.app.data.repository.ReporteRepository;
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
 */
public class ReportesViewModel extends AndroidViewModel {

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

    public ReportesViewModel(@NonNull Application application) {
        super(application);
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
