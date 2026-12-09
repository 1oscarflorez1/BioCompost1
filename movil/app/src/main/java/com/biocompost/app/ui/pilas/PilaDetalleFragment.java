package com.biocompost.app.ui.pilas;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;
import androidx.navigation.NavBackStackEntry;
import androidx.navigation.NavController;
import androidx.navigation.NavDestination;
import androidx.navigation.fragment.NavHostFragment;
import androidx.recyclerview.widget.LinearLayoutManager;

import com.biocompost.app.R;
import com.biocompost.app.auth.SessionManager;
import com.biocompost.app.data.remote.dto.MonitoreoDto;
import com.biocompost.app.data.remote.dto.PilaDto;
import com.biocompost.app.databinding.FragmentPilaDetalleBinding;
import com.biocompost.app.ui.common.ColoresFase;
import com.biocompost.app.ui.common.ResultadoNavegacion;
import com.biocompost.app.ui.common.RoleUi;
import com.biocompost.app.ui.common.StateViewHelper;
import com.biocompost.app.util.ApiError;
import com.biocompost.app.util.Formatos;
import com.biocompost.app.util.Resource;
import com.google.android.material.color.MaterialColors;
import com.google.android.material.divider.MaterialDividerItemDecoration;
import com.google.android.material.snackbar.Snackbar;

import java.util.List;

/**
 * Detalle de una pila (argumento "idPila"): cabecera con sus datos y el historial de mediciones
 * (GET api/pilas/{id} y GET api/monitoreos?id_pila={id}).
 *
 * Sigue el patrón de DashboardFragment, con dos StateViewHelper:
 *   - El principal depende de la PILA: cargando / error ocupan toda la pantalla.
 *   - El de la sección de mediciones solo oculta esa lista: la cabecera sigue visible si las
 *     mediciones cargan, llegan vacías o fallan (con su propio botón Reintentar).
 * El botón "Registrar medición" abre el formulario (solo administrador y si la pila no está
 * finalizada). Al volver con "Medición registrada" se actualizan la pila y sus mediciones.
 */
public class PilaDetalleFragment extends Fragment {

    private FragmentPilaDetalleBinding binding;
    private PilaDetalleViewModel viewModel;
    /** Estado de toda la pantalla: lo controla la pila. */
    private StateViewHelper estado;
    /** Estado en línea de la sección de mediciones: solo oculta rv_monitoreos. */
    private StateViewHelper estadoMediciones;
    private MonitoreoAdapter monitoreoAdapter;

    /** Argumento "idPila" (-1 si no llegó). */
    private int idPila;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        // PASO 1. Inflar la vista con ViewBinding
        binding = FragmentPilaDetalleBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);

        // PASO 2. ViewModel ligado a este fragment y el argumento de navegación
        viewModel = new ViewModelProvider(this).get(PilaDetalleViewModel.class);
        idPila = requireArguments().getInt("idPila", -1);

        // PASO 3. Dos helpers de estado: el principal oculta todo el contenido; el de mediciones, solo su lista
        estado = new StateViewHelper(binding.estado.getRoot(), binding.contenido, viewModel::refrescar);
        estadoMediciones = new StateViewHelper(binding.estadoMediciones.getRoot(), binding.rvMonitoreos,
                viewModel::recargarMonitoreos);

        // Lista de mediciones con una línea entre filas (sin línea después de la última)
        monitoreoAdapter = new MonitoreoAdapter();
        binding.rvMonitoreos.setAdapter(monitoreoAdapter);
        MaterialDividerItemDecoration divisor =
                new MaterialDividerItemDecoration(requireContext(), LinearLayoutManager.VERTICAL);
        divisor.setLastItemDecorated(false);
        binding.rvMonitoreos.addItemDecoration(divisor);

        binding.fabRegistrar.setOnClickListener(v -> abrirFormulario());

        // Deslizar hacia abajo para actualizar la pila y sus mediciones
        binding.swipeRefresh.setColorSchemeColors(
                MaterialColors.getColor(binding.swipeRefresh, androidx.appcompat.R.attr.colorPrimary));
        binding.swipeRefresh.setOnRefreshListener(viewModel::refrescar);

        if (idPila <= 0) {
            // Sin argumento no hay nada que pedir: se explica y no se deja reintentar
            binding.swipeRefresh.setEnabled(false);
            estado.mostrarError(ApiError.deMensaje(ApiError.Tipo.NO_ENCONTRADO, getString(R.string.pila_sin_argumento)));
            return;
        }
        viewModel.iniciar(idPila);

        // PASO 4. Observar con el ciclo de vida de la VISTA
        viewModel.getPila().observe(getViewLifecycleOwner(), this::mostrarPila);
        viewModel.getMonitoreos().observe(getViewLifecycleOwner(), this::mostrarMonitoreos);

        // Mensaje que deja el formulario al guardar ("Medición registrada"). Se escucha DESPUÉS de
        // observar los datos: así primero se pintan los que ya había y luego se actualizan.
        ResultadoNavegacion.alRecibirMensaje(this, mensaje -> {
            Snackbar.make(binding.getRoot(), mensaje, Snackbar.LENGTH_LONG).show();
            binding.swipeRefresh.setRefreshing(true); // deja los datos visibles mientras se actualizan
            viewModel.refrescar();
            avisarALaLista();
        });
    }

    // ------------------------------------------------------------------
    // Pila (controla el estado de toda la pantalla)
    // ------------------------------------------------------------------

    /** Recibe cada estado de la pila: LOADING, SUCCESS, EMPTY o ERROR (igual que el dashboard). */
    private void mostrarPila(Resource<PilaDto> recurso) {
        if (recurso == null || binding == null) {
            return;
        }
        boolean cargando = recurso.status == Resource.Status.LOADING;
        if (!cargando) {
            binding.swipeRefresh.setRefreshing(false);
        }
        // Si deslizó para actualizar y ya hay datos en pantalla, se dejan visibles mientras carga
        if (cargando && binding.swipeRefresh.isRefreshing()
                && binding.contenido.getVisibility() == View.VISIBLE) {
            return;
        }
        if (estado.renderizar(recurso, R.string.pila_vacio_titulo, R.string.pila_vacio_mensaje)) {
            pintarPila(recurso.data);
        } else {
            binding.fabRegistrar.setVisibility(View.GONE); // sin pila no se puede registrar nada
        }
    }

    /** Pinta la cabecera (solo se llama con SUCCESS). */
    private void pintarPila(PilaDto pila) {
        binding.txtCodigo.setText(pila.codigo != null ? pila.codigo : Formatos.SIN_DATO);
        ColoresFase.pintarChip(binding.chipFase, pila.fase);
        PilaAdapter.mostrarSiHayTexto(binding.txtUbicacion, pila.ubicacion);

        // Alerta de la última medición (el backend no la calcula para las pilas finalizadas)
        boolean hayAlerta = pila.alerta != null && !pila.alerta.trim().isEmpty();
        binding.franjaAlerta.setVisibility(hayAlerta ? View.VISIBLE : View.GONE);
        binding.txtAlerta.setText(hayAlerta ? pila.alerta : null);

        // Fechas y días de proceso
        binding.txtFechaInicio.setText(Formatos.fecha(pila.fechaInicio));
        binding.filaFechaFin.setVisibility(pila.fechaFin != null ? View.VISIBLE : View.GONE);
        binding.txtFechaFin.setText(Formatos.fecha(pila.fechaFin));
        binding.txtDias.setText(PilaAdapter.textoDias(requireContext(), pila.diasProceso));
        binding.txtRecolecciones.setText(Formatos.entero(pila.numRecolecciones));

        // Residuo recibido: con capacidad "1.234 kg de 5.000 kg", la barra y el porcentaje de ocupación
        Double ocupacion = PilaAdapter.porcentajeOcupacion(pila);
        if (ocupacion != null) {
            binding.txtKgRecibidos.setText(getString(R.string.pila_kg_de_capacidad,
                    Formatos.kg(pila.kgRecibidos), Formatos.kg(pila.capacidadKg)));
            binding.txtOcupacion.setText(getString(R.string.pila_ocupacion, Formatos.porcentaje(ocupacion)));
            binding.txtOcupacion.setVisibility(View.VISIBLE);
        } else {
            binding.txtKgRecibidos.setText(Formatos.kg(pila.kgRecibidos));
            binding.txtOcupacion.setVisibility(View.GONE);
        }
        PilaAdapter.pintarOcupacion(binding.progresoOcupacion, ocupacion);

        binding.txtAbono.setText(Formatos.kg(pila.kgAbono));

        // Observaciones (el grupo con su etiqueta se oculta si la pila no tiene)
        boolean hayObservaciones = pila.observaciones != null && !pila.observaciones.trim().isEmpty();
        binding.grupoObservaciones.setVisibility(hayObservaciones ? View.VISIBLE : View.GONE);
        binding.txtObservaciones.setText(hayObservaciones ? pila.observaciones.trim() : null);

        // "Registrar medición": solo el administrador y solo si la pila no está finalizada.
        // (La seguridad real la aplica el backend: si no es administrador responde 403.)
        boolean puedeRegistrar = RoleUi.puedeRegistrarMonitoreo(SessionManager.get(requireContext()))
                && MonitoreoValidador.admiteMediciones(pila.fase);
        binding.fabRegistrar.setVisibility(puedeRegistrar ? View.VISIBLE : View.GONE);
    }

    // ------------------------------------------------------------------
    // Mediciones (estado en línea: no oculta la cabecera)
    // ------------------------------------------------------------------

    /** Recibe cada estado de las mediciones y lo muestra solo dentro de su sección. */
    private void mostrarMonitoreos(Resource<List<MonitoreoDto>> recurso) {
        if (recurso == null || binding == null) {
            return;
        }
        // Al deslizar para actualizar, la lista anterior se deja visible mientras carga
        if (recurso.status == Resource.Status.LOADING && binding.swipeRefresh.isRefreshing()
                && binding.rvMonitoreos.getVisibility() == View.VISIBLE) {
            return;
        }
        // Título "Mediciones (N)": con datos, N = cuántas llegaron; sin mediciones, (0); cargando o con error, sin número
        if (estadoMediciones.renderizar(recurso,
                R.string.pila_mediciones_vacio_titulo, R.string.pila_mediciones_vacio_mensaje)) {
            monitoreoAdapter.actualizar(recurso.data);
            binding.txtMedicionesTitulo.setText(getString(R.string.pila_mediciones_total, recurso.data.size()));
        } else if (recurso.status == Resource.Status.EMPTY) {
            binding.txtMedicionesTitulo.setText(getString(R.string.pila_mediciones_total, 0));
        } else {
            binding.txtMedicionesTitulo.setText(R.string.pila_mediciones);
        }
    }

    // ------------------------------------------------------------------
    // Navegación
    // ------------------------------------------------------------------

    /** PASO 5. Abre el formulario de monitoreo con el argumento "idPila". */
    private void abrirFormulario() {
        NavController navController = NavHostFragment.findNavController(this);
        NavDestination actual = navController.getCurrentDestination();
        // Evita abrir dos veces el formulario si se toca el botón dos veces seguidas
        if (actual == null || actual.getId() != R.id.pilaDetalleFragment) {
            return;
        }
        Bundle args = new Bundle();
        args.putInt("idPila", idPila);
        navController.navigate(R.id.monitoreoFormFragment, args);
    }

    /**
     * Le deja a la pantalla anterior el aviso de que se actualice (ver PilasFragment.CLAVE_LISTA_DESACTUALIZADA).
     * Lo escuchan la lista de pilas (la tarjeta muestra la última medición y la alerta) y el Inicio
     * (la alerta de la pila puede haber desaparecido).
     */
    private void avisarALaLista() {
        NavBackStackEntry anterior = NavHostFragment.findNavController(this).getPreviousBackStackEntry();
        if (anterior != null) {
            anterior.getSavedStateHandle().set(PilasFragment.CLAVE_LISTA_DESACTUALIZADA, true);
        }
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        // Liberar todo lo que apunta a la vista que se destruye
        if (estado != null) {
            estado.liberar();
            estado = null;
        }
        if (estadoMediciones != null) {
            estadoMediciones.liberar();
            estadoMediciones = null;
        }
        monitoreoAdapter = null;
        binding = null;
    }
}
