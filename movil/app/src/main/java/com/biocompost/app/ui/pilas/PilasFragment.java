package com.biocompost.app.ui.pilas;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.annotation.StringRes;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.SavedStateHandle;
import androidx.lifecycle.ViewModelProvider;
import androidx.navigation.NavBackStackEntry;
import androidx.navigation.NavController;
import androidx.navigation.NavDestination;
import androidx.navigation.fragment.NavHostFragment;

import com.biocompost.app.R;
import com.biocompost.app.data.remote.dto.PilaDto;
import com.biocompost.app.databinding.FragmentPilasBinding;
import com.biocompost.app.ui.common.StateViewHelper;
import com.biocompost.app.util.Resource;
import com.google.android.material.color.MaterialColors;

import java.util.List;
import java.util.Objects;

/**
 * Pestaña Pilas: lista de pilas de compostaje con filtro por fase (GET api/pilas?fase=).
 *
 * Sigue el patrón de DashboardFragment. Lo nuevo:
 *   - Chips de fase (selección única obligatoria). La fase elegida vive en PilasViewModel: se
 *     conserva al girar la pantalla y cambiarla hace la petición de esa fase (switchMap).
 *   - Si la lista llega vacía, el título dice en qué fase no hay pilas.
 *   - Tocar una tarjeta abre el detalle de la pila con el argumento "idPila".
 *   - Si en el detalle se registra una medición, al volver la lista se actualiza sola.
 */
public class PilasFragment extends Fragment {

    /**
     * Aviso que deja PilaDetalleFragment en esta pantalla cuando se registra una medición: la tarjeta
     * de la pila muestra la última medición y la alerta, así que la lista quedó desactualizada.
     * Es pública porque el Inicio (DashboardFragment) también la escucha: sus alertas abren el detalle.
     */
    public static final String CLAVE_LISTA_DESACTUALIZADA = "pilas_lista_desactualizada";

    private FragmentPilasBinding binding;
    private PilasViewModel viewModel;
    private StateViewHelper estado;
    private PilaAdapter adapter;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        // PASO 1. Inflar la vista con ViewBinding
        binding = FragmentPilasBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);

        // PASO 2. ViewModel ligado a este fragment (guarda la fase elegida y la lista al girar)
        viewModel = new ViewModelProvider(this).get(PilasViewModel.class);

        // PASO 3. Helper de estados: aquí el contenido que se oculta es la lista
        estado = new StateViewHelper(binding.estado.getRoot(), binding.rvPilas, viewModel::refrescar);

        adapter = new PilaAdapter(this::abrirDetalle);
        binding.rvPilas.setAdapter(adapter);

        // Filtro por fase: primero se marca el chip de la fase que guarda el ViewModel y DESPUÉS se
        // escucha el cambio (así marcarlo desde el código no dispara una petición)
        marcarChipDeFase(viewModel.getFase());
        binding.chipsFase.setOnCheckedStateChangeListener((grupo, idsMarcados) -> alCambiarChip(idsMarcados));

        // Deslizar hacia abajo para actualizar
        binding.swipeRefresh.setColorSchemeColors(
                MaterialColors.getColor(binding.swipeRefresh, androidx.appcompat.R.attr.colorPrimary));
        binding.swipeRefresh.setOnRefreshListener(viewModel::refrescar);

        // PASO 4. Observar con el ciclo de vida de la VISTA
        viewModel.getPilas().observe(getViewLifecycleOwner(), this::mostrar);

        // Se escucha DESPUÉS de observar la lista: así primero se pintan los datos que ya había
        escucharListaDesactualizada();
    }

    /** Recibe cada estado de la petición: LOADING, SUCCESS, EMPTY o ERROR (igual que el dashboard). */
    private void mostrar(Resource<List<PilaDto>> recurso) {
        if (recurso == null || binding == null) {
            return;
        }
        boolean cargando = recurso.status == Resource.Status.LOADING;
        if (!cargando) {
            binding.swipeRefresh.setRefreshing(false);
        }
        // Si el usuario deslizó para actualizar y ya hay una lista en pantalla, se deja visible
        // mientras carga (el círculo del SwipeRefreshLayout ya indica que está cargando).
        if (cargando && binding.swipeRefresh.isRefreshing()
                && binding.rvPilas.getVisibility() == View.VISIBLE) {
            return;
        }
        // renderizar() devuelve true solo en SUCCESS; en los demás casos ya mostró el estado.
        // El título de la lista vacía depende de la fase: "No hay pilas en fase Termofílica".
        if (estado.renderizar(recurso, tituloVacio(viewModel.getFase()), R.string.pilas_vacio_mensaje)) {
            adapter.actualizar(recurso.data);
        }
    }

    // ------------------------------------------------------------------
    // Filtro por fase
    // ------------------------------------------------------------------

    /** El usuario tocó un chip: se lee la fase de su android:tag (el chip "Todas" no tiene tag). */
    private void alCambiarChip(List<Integer> idsMarcados) {
        if (binding == null || idsMarcados.isEmpty()) {
            return; // con selectionRequired siempre queda un chip marcado
        }
        View chip = binding.chipsFase.findViewById(idsMarcados.get(0));
        String fase = chip != null ? (String) chip.getTag() : null;
        if (viewModel.seleccionarFase(fase)) {
            binding.rvPilas.scrollToPosition(0); // la lista de la nueva fase empieza arriba
        }
    }

    /** Marca el chip cuyo android:tag es la fase indicada (null = el chip "Todas", que no tiene tag). */
    private void marcarChipDeFase(@Nullable String fase) {
        for (int i = 0; i < binding.chipsFase.getChildCount(); i++) {
            View chip = binding.chipsFase.getChildAt(i);
            if (Objects.equals(chip.getTag(), fase)) {
                binding.chipsFase.check(chip.getId());
                return;
            }
        }
    }

    /** Título de la lista vacía según la fase elegida. */
    @StringRes
    private static int tituloVacio(@Nullable String fase) {
        if (fase == null) {
            return R.string.pilas_vacio_todas;
        }
        switch (fase) {
            case "MESOFILICA":
                return R.string.pilas_vacio_mesofilica;
            case "TERMOFILICA":
                return R.string.pilas_vacio_termofilica;
            case "ENFRIAMIENTO":
                return R.string.pilas_vacio_enfriamiento;
            case "MADURACION":
                return R.string.pilas_vacio_maduracion;
            case "FINALIZADA":
                return R.string.pilas_vacio_finalizada;
            default:
                return R.string.pilas_vacio_todas;
        }
    }

    // ------------------------------------------------------------------
    // Navegación
    // ------------------------------------------------------------------

    /** PASO 5. Abre el detalle de la pila con el argumento "idPila". */
    private void abrirDetalle(PilaDto pila) {
        NavController navController = NavHostFragment.findNavController(this);
        NavDestination actual = navController.getCurrentDestination();
        // Evita abrir dos veces el detalle si se tocan dos tarjetas muy rápido
        if (pila.idPila == null || actual == null || actual.getId() != R.id.pilasFragment) {
            return;
        }
        Bundle args = new Bundle();
        args.putInt("idPila", pila.idPila);
        navController.navigate(R.id.pilaDetalleFragment, args);
    }

    /**
     * Escucha el aviso que deja el detalle al registrar una medición (mismo mecanismo que
     * ResultadoNavegacion: el SavedStateHandle de esta pantalla en la pila de navegación).
     * La lista se vuelve a pedir dejando visibles los datos anteriores mientras carga.
     */
    private void escucharListaDesactualizada() {
        NavBackStackEntry entrada = NavHostFragment.findNavController(this).getCurrentBackStackEntry();
        if (entrada == null) {
            return;
        }
        SavedStateHandle estadoGuardado = entrada.getSavedStateHandle();
        estadoGuardado.<Boolean>getLiveData(CLAVE_LISTA_DESACTUALIZADA)
                .observe(getViewLifecycleOwner(), desactualizada -> {
                    if (Boolean.TRUE.equals(desactualizada) && binding != null) {
                        estadoGuardado.remove(CLAVE_LISTA_DESACTUALIZADA); // se atiende una sola vez
                        binding.swipeRefresh.setRefreshing(true);
                        viewModel.refrescar();
                    }
                });
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        // Liberar todo lo que apunta a la vista que se destruye
        if (estado != null) {
            estado.liberar();
            estado = null;
        }
        adapter = null;
        binding = null;
    }
}
