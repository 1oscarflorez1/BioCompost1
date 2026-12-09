package com.biocompost.app.ui.lotes;

import android.app.Application;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.lifecycle.AndroidViewModel;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.Transformations;

import com.biocompost.app.data.remote.dto.LoteDto;
import com.biocompost.app.data.repository.LoteRepository;
import com.biocompost.app.util.Resource;

import java.util.List;
import java.util.Objects;

/**
 * ViewModel de la lista de lotes. Sigue el patrón de DashboardViewModel, pero aquí el disparador de
 * switchMap es el FILTRO (texto + estado): cada vez que cambia, se pide GET api/lotes con ese filtro.
 *
 * Como el filtro vive en el ViewModel, al girar la pantalla no se pierde ni se repite la petición.
 */
public class LotesViewModel extends AndroidViewModel {

    private final LoteRepository repo;

    /** Filtro aplicado. Es el disparador: cambiarlo (o volver a poner el mismo) hace una petición nueva. */
    private final MutableLiveData<Filtro> filtro = new MutableLiveData<>();

    /** Lo que observa el fragment. */
    private final LiveData<Resource<List<LoteDto>>> lotes;

    public LotesViewModel(@NonNull Application application) {
        super(application);
        repo = new LoteRepository(application);

        // 1. Primero se conecta el filtro con el repositorio (en el móvil no se filtra por calidad: null)...
        lotes = Transformations.switchMap(filtro, f -> repo.listar(f.texto, f.estado, null));

        // 2. ...y después la primera carga: todos los lotes, sin búsqueda.
        //    La petición sale cuando el fragment empieza a observar.
        filtro.setValue(new Filtro(null, null));
    }

    public LiveData<Resource<List<LoteDto>>> getLotes() {
        return lotes;
    }

    /** Filtro que se está mostrando (nunca es null). */
    @NonNull
    public Filtro getFiltro() {
        Filtro actual = filtro.getValue();
        return actual != null ? actual : new Filtro(null, null);
    }

    /** Aplica otro filtro. Si es igual al actual no hace nada (así no se repite la misma petición). */
    public void filtrar(@NonNull Filtro nuevo) {
        if (!nuevo.equals(filtro.getValue())) {
            filtro.setValue(nuevo);
        }
    }

    /** Vuelve a pedir la lista con el mismo filtro (deslizar, Reintentar o al volver del formulario). */
    public void refrescar() {
        // Volver a poner el MISMO valor también dispara switchMap: sale una petición nueva
        filtro.setValue(getFiltro());
    }

    /**
     * Filtro de la lista: texto de búsqueda (código de lote o de pila) y estado del lote
     * (DISPONIBLE o DESPACHADO). null significa "sin ese filtro".
     *
     * Es inmutable: para cambiar un dato se crea otro filtro con conTexto() o conEstado().
     * equals() permite saber si el filtro nuevo es igual al que ya se está mostrando.
     */
    public static final class Filtro {

        @Nullable
        public final String texto;
        @Nullable
        public final String estado;

        public Filtro(@Nullable String texto, @Nullable String estado) {
            // Un texto vacío o con solo espacios equivale a "sin búsqueda"
            this.texto = texto == null || texto.trim().isEmpty() ? null : texto.trim();
            this.estado = estado;
        }

        /** Mismo estado, otro texto de búsqueda. */
        @NonNull
        public Filtro conTexto(@Nullable String nuevoTexto) {
            return new Filtro(nuevoTexto, estado);
        }

        /** Mismo texto, otro estado (null = todos). */
        @NonNull
        public Filtro conEstado(@Nullable String nuevoEstado) {
            return new Filtro(texto, nuevoEstado);
        }

        @Override
        public boolean equals(Object otro) {
            if (this == otro) {
                return true;
            }
            if (!(otro instanceof Filtro)) {
                return false;
            }
            Filtro otroFiltro = (Filtro) otro;
            return Objects.equals(texto, otroFiltro.texto) && Objects.equals(estado, otroFiltro.estado);
        }

        @Override
        public int hashCode() {
            return Objects.hash(texto, estado);
        }
    }
}
