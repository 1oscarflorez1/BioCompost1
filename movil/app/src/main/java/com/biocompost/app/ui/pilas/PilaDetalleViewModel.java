package com.biocompost.app.ui.pilas;

import android.app.Application;

import androidx.annotation.NonNull;
import androidx.lifecycle.AndroidViewModel;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.Transformations;

import com.biocompost.app.data.remote.dto.MonitoreoDto;
import com.biocompost.app.data.remote.dto.PilaDto;
import com.biocompost.app.data.repository.PilaRepository;
import com.biocompost.app.util.Resource;

import java.util.List;

/**
 * ViewModel del detalle de una pila. Sigue el patrón de DashboardViewModel con DOS peticiones:
 *   1. La pila (GET api/pilas/{id}): la cabecera y el estado de toda la pantalla.
 *   2. Sus mediciones (GET api/monitoreos?id_pila={id}): la sección de mediciones.
 *
 * Cada petición tiene su disparador. refrescar() cambia los dos (deslizar hacia abajo, Reintentar
 * de la pantalla o después de registrar una medición); recargarMonitoreos() solo el de las
 * mediciones (Reintentar de esa sección), así la cabecera no vuelve a cargar.
 */
public class PilaDetalleViewModel extends AndroidViewModel {

    private final PilaRepository repo;

    /** Pila que se está viendo (argumento "idPila"); -1 mientras el fragment no la indique. */
    private int idPila = -1;

    // Cambian cada vez que se quiere recargar (su valor no importa, solo que cambie)
    private final MutableLiveData<Long> disparadorPila = new MutableLiveData<>();
    private final MutableLiveData<Long> disparadorMonitoreos = new MutableLiveData<>();

    // Lo que observa el fragment
    private final LiveData<Resource<PilaDto>> pila;
    private final LiveData<Resource<List<MonitoreoDto>>> monitoreos;

    public PilaDetalleViewModel(@NonNull Application application) {
        super(application);
        repo = new PilaRepository(application);

        // Se conecta cada disparador con su petición. La primera carga la hace iniciar().
        pila = Transformations.switchMap(disparadorPila, momento -> repo.obtener(idPila));
        monitoreos = Transformations.switchMap(disparadorMonitoreos, momento -> repo.listarMonitoreos(idPila));
    }

    /**
     * El fragment la llama en onViewCreated con el argumento "idPila". Solo la primera vez pide
     * los datos: al girar la pantalla el ViewModel ya los tiene.
     */
    public void iniciar(int id) {
        if (idPila == id) {
            return;
        }
        idPila = id;
        refrescar();
    }

    public LiveData<Resource<PilaDto>> getPila() {
        return pila;
    }

    public LiveData<Resource<List<MonitoreoDto>>> getMonitoreos() {
        return monitoreos;
    }

    /** Vuelve a pedir la pila y sus mediciones. */
    public void refrescar() {
        long ahora = System.currentTimeMillis();
        disparadorPila.setValue(ahora);
        disparadorMonitoreos.setValue(ahora);
    }

    /** Vuelve a pedir solo las mediciones (botón Reintentar de esa sección). */
    public void recargarMonitoreos() {
        disparadorMonitoreos.setValue(System.currentTimeMillis());
    }
}
