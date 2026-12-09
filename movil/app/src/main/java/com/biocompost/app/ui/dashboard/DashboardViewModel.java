package com.biocompost.app.ui.dashboard;

import android.app.Application;

import androidx.annotation.NonNull;
import androidx.lifecycle.AndroidViewModel;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.Transformations;

import com.biocompost.app.data.remote.dto.DashboardDto;
import com.biocompost.app.data.repository.DashboardRepository;
import com.biocompost.app.util.Resource;

/**
 * ViewModel del dashboard. PATRÓN DE REFERENCIA para los ViewModel de las demás pantallas.
 *
 * Idea: un LiveData "disparador" + Transformations.switchMap.
 *   - Cada vez que cambia el disparador, switchMap llama al repositorio y empieza a mostrar
 *     la NUEVA petición (LOADING -> SUCCESS / EMPTY / ERROR).
 *   - Para refrescar basta con cambiar el valor del disparador (aquí, la hora actual).
 *   - En una pantalla con filtros, el disparador puede ser el filtro, por ejemplo:
 *       pilas = Transformations.switchMap(faseSeleccionada, fase -> repo.listar(fase));
 *
 * Como el ViewModel sobrevive al girar la pantalla, los datos no se vuelven a pedir al rotar.
 */
public class DashboardViewModel extends AndroidViewModel {

    private final DashboardRepository repo;

    /** Cambia cada vez que se quiere recargar (su valor no importa, solo que cambie). */
    private final MutableLiveData<Long> disparador = new MutableLiveData<>();

    /** Lo que observa el fragment. */
    private final LiveData<Resource<DashboardDto>> dashboard;

    public DashboardViewModel(@NonNull Application application) {
        super(application);
        repo = new DashboardRepository(application);

        // 1. Primero se conecta el disparador con el repositorio...
        dashboard = Transformations.switchMap(disparador, momento -> repo.obtener());

        // 2. ...y después se hace la primera carga. La petición sale cuando el fragment empieza a observar.
        refrescar();
    }

    public LiveData<Resource<DashboardDto>> getDashboard() {
        return dashboard;
    }

    /** Vuelve a pedir GET api/dashboard (deslizar para actualizar o botón Reintentar). */
    public void refrescar() {
        disparador.setValue(System.currentTimeMillis());
    }
}
