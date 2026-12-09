package com.biocompost.app.ui.pilas;

import android.app.Application;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.lifecycle.AndroidViewModel;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.Transformations;

import com.biocompost.app.data.remote.dto.PilaDto;
import com.biocompost.app.data.repository.PilaRepository;
import com.biocompost.app.util.Resource;

import java.util.List;
import java.util.Objects;

/**
 * ViewModel de la lista de pilas. Sigue el patrón de DashboardViewModel, pero aquí el disparador
 * de switchMap es el FILTRO: la fase elegida en los chips.
 *   - Cambiar la fase hace la petición de esa fase: GET api/pilas?fase=TERMOFILICA.
 *   - Refrescar vuelve a poner la MISMA fase (switchMap también reacciona y pide otra vez).
 *   - Como el ViewModel sobrevive al girar la pantalla, la fase elegida no se pierde.
 */
public class PilasViewModel extends AndroidViewModel {

    private final PilaRepository repo;

    /** Fase elegida: MESOFILICA, TERMOFILICA, ENFRIAMIENTO, MADURACION, FINALIZADA o null (= todas). */
    private final MutableLiveData<String> fase = new MutableLiveData<>();

    /** Lo que observa el fragment. */
    private final LiveData<Resource<List<PilaDto>>> pilas;

    public PilasViewModel(@NonNull Application application) {
        super(application);
        repo = new PilaRepository(application);

        // 1. Primero se conecta el filtro con el repositorio (fase null = no se envía el filtro)...
        pilas = Transformations.switchMap(fase, faseElegida -> repo.listar(faseElegida));

        // 2. ...y después se hace la primera carga: todas las pilas.
        // La petición sale cuando el fragment empieza a observar.
        fase.setValue(null);
    }

    public LiveData<Resource<List<PilaDto>>> getPilas() {
        return pilas;
    }

    /** Código de la fase elegida, o null si se están viendo todas. */
    @Nullable
    public String getFase() {
        return fase.getValue();
    }

    /**
     * Cambia el filtro por fase (null = todas).
     *
     * @return true si la fase cambió y se pidió la lista nueva; false si ya era esa fase
     *         (por ejemplo, cuando Android vuelve a marcar el mismo chip al girar la pantalla)
     */
    public boolean seleccionarFase(@Nullable String nuevaFase) {
        if (Objects.equals(nuevaFase, fase.getValue())) {
            return false;
        }
        fase.setValue(nuevaFase);
        return true;
    }

    /** Vuelve a pedir la lista con la misma fase (deslizar hacia abajo o botón Reintentar). */
    public void refrescar() {
        fase.setValue(fase.getValue());
    }
}
