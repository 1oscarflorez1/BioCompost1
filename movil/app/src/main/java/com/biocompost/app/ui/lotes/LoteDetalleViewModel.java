package com.biocompost.app.ui.lotes;

import android.app.Application;

import androidx.annotation.NonNull;
import androidx.lifecycle.AndroidViewModel;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.Transformations;

import com.biocompost.app.data.remote.dto.TrazabilidadDto;
import com.biocompost.app.data.repository.LoteRepository;
import com.biocompost.app.util.Resource;

/**
 * ViewModel del detalle de un lote. Sigue el patrón de DashboardViewModel: el disparador guarda el
 * id del lote y switchMap pide GET api/lotes/{id}/trazabilidad cada vez que se le pone un valor.
 *
 * Como sobrevive al girar la pantalla, la trazabilidad no se vuelve a pedir al rotar.
 */
public class LoteDetalleViewModel extends AndroidViewModel {

    private final LoteRepository repo;

    /** id del lote que se muestra. Ponerle un valor (aunque sea el mismo) hace una petición nueva. */
    private final MutableLiveData<Integer> disparador = new MutableLiveData<>();

    /** Lo que observa el fragment. */
    private final LiveData<Resource<TrazabilidadDto>> trazabilidad;

    public LoteDetalleViewModel(@NonNull Application application) {
        super(application);
        repo = new LoteRepository(application);
        // Se conecta el disparador con el repositorio; la primera carga la pide el fragment con cargar(id)
        trazabilidad = Transformations.switchMap(disparador, idLote -> repo.trazabilidad(idLote));
    }

    public LiveData<Resource<TrazabilidadDto>> getTrazabilidad() {
        return trazabilidad;
    }

    /**
     * Primera carga del lote. Si ese lote ya se cargó (por ejemplo, al girar la pantalla se vuelve
     * a llamar con el mismo id), no se repite la petición.
     */
    public void cargar(int idLote) {
        Integer actual = disparador.getValue();
        if (actual == null || actual != idLote) {
            disparador.setValue(idLote);
        }
    }

    /** Vuelve a pedir la trazabilidad del mismo lote (deslizar hacia abajo o botón Reintentar). */
    public void refrescar() {
        Integer actual = disparador.getValue();
        if (actual != null) {
            disparador.setValue(actual);
        }
    }
}
