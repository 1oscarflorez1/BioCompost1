package com.biocompost.app.ui.dashboard;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.SavedStateHandle;
import androidx.lifecycle.ViewModelProvider;
import androidx.navigation.NavBackStackEntry;
import androidx.navigation.NavController;
import androidx.navigation.NavDestination;
import androidx.navigation.fragment.NavHostFragment;
import androidx.recyclerview.widget.LinearLayoutManager;

import com.biocompost.app.R;
import com.biocompost.app.auth.SessionManager;
import com.biocompost.app.data.remote.dto.AlertaDto;
import com.biocompost.app.data.remote.dto.DashboardDto;
import com.biocompost.app.data.remote.dto.IndicadoresDto;
import com.biocompost.app.data.remote.dto.RecoleccionDto;
import com.biocompost.app.databinding.FragmentDashboardBinding;
import com.biocompost.app.ui.common.StateViewHelper;
import com.biocompost.app.ui.pilas.PilasFragment;
import com.biocompost.app.util.Formatos;
import com.biocompost.app.util.Resource;
import com.google.android.material.color.MaterialColors;
import com.google.android.material.divider.MaterialDividerItemDecoration;

import java.util.ArrayList;
import java.util.List;

/**
 * Dashboard (Inicio): indicadores, alertas de pilas y últimas recolecciones (GET api/dashboard).
 *
 * PATRÓN DE REFERENCIA para las demás pantallas. Pasos:
 *   1. ViewBinding: se infla en onCreateView y se pone en null en onDestroyView.
 *   2. ViewModel con ViewModelProvider(this): guarda los datos aunque se gire la pantalla.
 *   3. StateViewHelper: muestra cargando / vacío / error (con Reintentar) y oculta el contenido.
 *   4. Se observa con getViewLifecycleOwner() (nunca con "this") para no recibir datos sin vista.
 *   5. Navegación con Bundle y la clave exacta del argumento ("idPila", "idLote", "idRecoleccion").
 */
public class DashboardFragment extends Fragment {

    private FragmentDashboardBinding binding;
    private DashboardViewModel viewModel;
    private StateViewHelper estado;
    private AlertaAdapter alertaAdapter;
    private UltimaRecoleccionAdapter recoleccionAdapter;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        // PASO 1. Inflar la vista con ViewBinding
        binding = FragmentDashboardBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);

        // PASO 2. ViewModel ligado a este fragment
        viewModel = new ViewModelProvider(this).get(DashboardViewModel.class);

        // PASO 3. Helper de estados: raíz del <include> "estado", la vista de datos y qué hacer al reintentar
        estado = new StateViewHelper(binding.estado.getRoot(), binding.contenido, viewModel::refrescar);

        // Listas (las alertas abren el detalle de la pila)
        alertaAdapter = new AlertaAdapter(this::abrirPila);
        binding.rvAlertas.setAdapter(alertaAdapter);

        recoleccionAdapter = new UltimaRecoleccionAdapter();
        binding.rvUltimasRecolecciones.setAdapter(recoleccionAdapter);
        MaterialDividerItemDecoration divisor =
                new MaterialDividerItemDecoration(requireContext(), LinearLayoutManager.VERTICAL);
        divisor.setLastItemDecorated(false);
        binding.rvUltimasRecolecciones.addItemDecoration(divisor);

        mostrarSaludo();

        // Deslizar hacia abajo para actualizar
        binding.swipeRefresh.setColorSchemeColors(
                MaterialColors.getColor(binding.swipeRefresh, androidx.appcompat.R.attr.colorPrimary));
        binding.swipeRefresh.setOnRefreshListener(viewModel::refrescar);

        // PASO 4. Observar con el ciclo de vida de la VISTA
        viewModel.getDashboard().observe(getViewLifecycleOwner(), this::mostrar);

        // Si desde una alerta se abrió la pila y se registró una medición, al volver se actualiza
        escucharDatosDesactualizados();
    }

    /** Recibe cada estado de la petición: LOADING, SUCCESS, EMPTY o ERROR. */
    private void mostrar(Resource<DashboardDto> recurso) {
        if (recurso == null || binding == null) {
            return;
        }
        boolean cargando = recurso.status == Resource.Status.LOADING;
        if (!cargando) {
            binding.swipeRefresh.setRefreshing(false);
        }
        // Si el usuario deslizó para actualizar y ya hay datos en pantalla, se dejan visibles
        // mientras carga (el círculo del SwipeRefreshLayout ya indica que está cargando).
        if (cargando && binding.swipeRefresh.isRefreshing()
                && binding.contenido.getVisibility() == View.VISIBLE) {
            return;
        }
        // renderizar() devuelve true solo en SUCCESS; en los demás casos ya mostró el estado
        if (estado.renderizar(recurso, R.string.dashboard_vacio_titulo, R.string.dashboard_vacio_mensaje)) {
            pintar(recurso.data);
        }
    }

    /** Pinta los datos en la pantalla (solo se llama con SUCCESS). */
    private void pintar(DashboardDto datos) {
        // Indicadores (Formatos devuelve "—" si el valor llega null)
        IndicadoresDto indicadores = datos.indicadores != null ? datos.indicadores : new IndicadoresDto();
        binding.txtKpiToneladas.setText(Formatos.toneladas(indicadores.toneladasDesviadas));
        binding.txtKpiAbono.setText(Formatos.kg(indicadores.kgAbonoProducido));
        binding.txtKpiAbonoDetalle.setText(getString(R.string.dashboard_kpi_abono_detalle,
                Formatos.kg(indicadores.kgAbonoDisponible)));
        binding.txtKpiRendimiento.setText(Formatos.porcentaje(indicadores.tasaConversionPct));
        binding.txtKpiRecolecciones.setText(Formatos.entero(indicadores.recoleccionesMes));
        binding.txtKpiRecoleccionesDetalle.setText(getString(R.string.dashboard_kpi_recolecciones_detalle,
                Formatos.kg(indicadores.kgMes)));

        // Alertas de pilas
        List<AlertaDto> alertas = datos.alertas;
        if (alertas == null) {
            alertas = new ArrayList<>();
        }
        alertaAdapter.actualizar(alertas);
        if (alertas.isEmpty()) {
            binding.txtAlertasTitulo.setText(R.string.dashboard_alertas_titulo);
            binding.txtSinAlertas.setVisibility(View.VISIBLE);
            binding.rvAlertas.setVisibility(View.GONE);
        } else {
            binding.txtAlertasTitulo.setText(getString(R.string.dashboard_alertas_titulo_con_total, alertas.size()));
            binding.txtSinAlertas.setVisibility(View.GONE);
            binding.rvAlertas.setVisibility(View.VISIBLE);
        }

        // Últimas recolecciones
        List<RecoleccionDto> recolecciones = datos.ultimasRecolecciones;
        if (recolecciones == null) {
            recolecciones = new ArrayList<>();
        }
        recoleccionAdapter.actualizar(recolecciones);
        binding.txtSinRecolecciones.setVisibility(recolecciones.isEmpty() ? View.VISIBLE : View.GONE);
        binding.rvUltimasRecolecciones.setVisibility(recolecciones.isEmpty() ? View.GONE : View.VISIBLE);
    }

    /** "Hola, Carlos" con el primer nombre del usuario de la sesión. */
    private void mostrarSaludo() {
        String nombre = SessionManager.get(requireContext()).getNombre();
        if (nombre == null || nombre.trim().isEmpty()) {
            binding.txtSaludo.setText(R.string.dashboard_saludo_sin_nombre);
        } else {
            String primerNombre = nombre.trim().split("\\s+")[0];
            binding.txtSaludo.setText(getString(R.string.dashboard_saludo, primerNombre));
        }
    }

    /** PASO 5. Navegar al detalle de la pila con el argumento "idPila". */
    private void abrirPila(AlertaDto alerta) {
        NavController navController = NavHostFragment.findNavController(this);
        NavDestination actual = navController.getCurrentDestination();
        // Evita abrir dos veces el detalle si se toca rápido dos alertas
        if (alerta.idPila == null || actual == null || actual.getId() != R.id.dashboardFragment) {
            return;
        }
        Bundle args = new Bundle();
        args.putInt("idPila", alerta.idPila);
        navController.navigate(R.id.pilaDetalleFragment, args);
    }

    /**
     * Escucha el aviso que deja el detalle de la pila al registrar una medición (el mismo que usa
     * PilasFragment). Se vuelve a pedir el dashboard dejando visibles los datos anteriores mientras carga.
     */
    private void escucharDatosDesactualizados() {
        NavBackStackEntry entrada = NavHostFragment.findNavController(this).getCurrentBackStackEntry();
        if (entrada == null) {
            return;
        }
        SavedStateHandle estadoGuardado = entrada.getSavedStateHandle();
        estadoGuardado.<Boolean>getLiveData(PilasFragment.CLAVE_LISTA_DESACTUALIZADA)
                .observe(getViewLifecycleOwner(), desactualizado -> {
                    if (Boolean.TRUE.equals(desactualizado) && binding != null) {
                        estadoGuardado.remove(PilasFragment.CLAVE_LISTA_DESACTUALIZADA); // se atiende una sola vez
                        if (binding.contenido.getVisibility() == View.VISIBLE) {
                            binding.swipeRefresh.setRefreshing(true);
                        }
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
        alertaAdapter = null;
        recoleccionAdapter = null;
        binding = null;
    }
}
