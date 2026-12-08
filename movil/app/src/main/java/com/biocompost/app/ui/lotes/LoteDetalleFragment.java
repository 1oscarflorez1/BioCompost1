package com.biocompost.app.ui.lotes;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;
import androidx.navigation.NavController;
import androidx.navigation.NavDestination;
import androidx.navigation.fragment.NavHostFragment;
import androidx.recyclerview.widget.LinearLayoutManager;

import com.biocompost.app.R;
import com.biocompost.app.data.remote.dto.LoteDto;
import com.biocompost.app.data.remote.dto.TrazaRecoleccionDto;
import com.biocompost.app.data.remote.dto.TrazabilidadDto;
import com.biocompost.app.databinding.FragmentLoteDetalleBinding;
import com.biocompost.app.ui.common.StateViewHelper;
import com.biocompost.app.util.ApiError;
import com.biocompost.app.util.Formatos;
import com.biocompost.app.util.Resource;
import com.google.android.material.color.MaterialColors;
import com.google.android.material.divider.MaterialDividerItemDecoration;

import java.util.ArrayList;
import java.util.List;

/**
 * Detalle de un lote = su TRAZABILIDAD (GET api/lotes/{id}/trazabilidad), "del residuo de la
 * báscula al bulto de abono": lote -> pila de origen -> recolecciones -> proveedores.
 * Recibe el argumento "idLote" (nav_graph.xml).
 *
 * Sigue el patrón de DashboardFragment (ViewBinding, ViewModel con switchMap, StateViewHelper y
 * deslizar para actualizar). El botón "Ver pila" abre el detalle de la pila de origen ("idPila").
 */
public class LoteDetalleFragment extends Fragment {

    /** Claves de los argumentos (las mismas de nav_graph.xml). */
    private static final String ARG_ID_LOTE = "idLote";
    private static final String ARG_ID_PILA = "idPila";

    private FragmentLoteDetalleBinding binding;
    private LoteDetalleViewModel viewModel;
    private StateViewHelper estado;
    private TrazaRecoleccionAdapter adapter;

    /** Pila de la que salió el lote (la usa el botón "Ver pila"); null mientras no hay datos. */
    @Nullable
    private Integer idPilaOrigen;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        // PASO 1. Inflar la vista con ViewBinding
        binding = FragmentLoteDetalleBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);

        // PASO 2. ViewModel ligado a este fragment
        viewModel = new ViewModelProvider(this).get(LoteDetalleViewModel.class);

        // PASO 3. Helper de estados: raíz del <include> "estado", el contenido y qué hacer al reintentar
        estado = new StateViewHelper(binding.estado.getRoot(), binding.contenido, viewModel::refrescar);

        // Lista de recolecciones de origen, con una línea entre filas
        adapter = new TrazaRecoleccionAdapter();
        binding.rvRecolecciones.setAdapter(adapter);
        MaterialDividerItemDecoration divisor =
                new MaterialDividerItemDecoration(requireContext(), LinearLayoutManager.VERTICAL);
        divisor.setLastItemDecorated(false);
        binding.rvRecolecciones.addItemDecoration(divisor);

        binding.btnVerPila.setOnClickListener(v -> abrirPila());

        // Deslizar hacia abajo para actualizar
        binding.swipeRefresh.setColorSchemeColors(
                MaterialColors.getColor(binding.swipeRefresh, androidx.appcompat.R.attr.colorPrimary));
        binding.swipeRefresh.setOnRefreshListener(viewModel::refrescar);

        // Argumento "idLote": nav_graph.xml pone -1 cuando no se envió
        Bundle argumentos = getArguments();
        int idLote = argumentos != null ? argumentos.getInt(ARG_ID_LOTE, -1) : -1;
        if (idLote <= 0) {
            binding.swipeRefresh.setEnabled(false);
            estado.mostrarError(ApiError.deMensaje(ApiError.Tipo.NO_ENCONTRADO,
                    getString(R.string.lote_sin_argumento)));
            return;
        }

        // PASO 4. Pedir la trazabilidad (solo la primera vez) y observar con el ciclo de vida de la VISTA
        viewModel.cargar(idLote);
        viewModel.getTrazabilidad().observe(getViewLifecycleOwner(), this::mostrar);
    }

    /** Recibe cada estado de la petición: LOADING, SUCCESS, EMPTY o ERROR (igual que el dashboard). */
    private void mostrar(Resource<TrazabilidadDto> recurso) {
        if (recurso == null || binding == null) {
            return;
        }
        boolean cargando = recurso.status == Resource.Status.LOADING;
        if (!cargando) {
            binding.swipeRefresh.setRefreshing(false);
        }
        // Si el usuario deslizó para actualizar y ya hay datos en pantalla, se dejan visibles
        if (cargando && binding.swipeRefresh.isRefreshing()
                && binding.contenido.getVisibility() == View.VISIBLE) {
            return;
        }
        // renderizar() devuelve true solo en SUCCESS; en los demás casos ya mostró el estado
        if (estado.renderizar(recurso, R.string.lote_detalle_vacio_titulo, R.string.lote_detalle_vacio_mensaje)) {
            pintar(recurso.data);
        }
    }

    /** Pinta la trazabilidad (solo se llama con SUCCESS). Formatos devuelve "—" si un valor llega null. */
    private void pintar(TrazabilidadDto datos) {
        // 1. El lote
        LoteDto lote = datos.lote != null ? datos.lote : new LoteDto();
        binding.txtCodigo.setText(texto(lote.codigoLote));
        LoteAdapter.pintarChipCalidad(binding.chipCalidad, lote.calidad);
        LoteAdapter.pintarChipEstado(binding.chipEstado, lote.estado);
        binding.txtKilos.setText(Formatos.kg(lote.kilosProducidos));
        binding.txtFechaProduccion.setText(Formatos.fecha(lote.fechaProduccion));
        boolean sinObservaciones = lote.observaciones == null || lote.observaciones.trim().isEmpty();
        binding.txtObservaciones.setText(sinObservaciones
                ? getString(R.string.lote_sin_observaciones) : lote.observaciones);

        // 2. Pila de origen
        idPilaOrigen = lote.idPila;
        binding.txtPilaCodigo.setText(texto(lote.pila));
        binding.btnVerPila.setEnabled(idPilaOrigen != null);

        // 3. Resumen de la pila (si el rendimiento llega null, Formatos.porcentaje muestra "—")
        List<TrazaRecoleccionDto> recolecciones = datos.recolecciones;
        if (recolecciones == null) {
            recolecciones = new ArrayList<>();
        }
        binding.txtResiduo.setText(Formatos.kg(datos.kgResiduoPila));
        binding.txtAbonoPila.setText(Formatos.kg(datos.kgAbonoPila));
        binding.txtRendimiento.setText(Formatos.porcentaje(datos.rendimientoPct));
        binding.txtProveedores.setText(Formatos.entero(datos.numProveedores));
        binding.txtNumRecolecciones.setText(Formatos.entero(recolecciones.size()));

        // 4. Recolecciones de origen
        binding.txtRecoleccionesTitulo.setText(
                getString(R.string.traza_recolecciones_titulo, recolecciones.size()));
        adapter.actualizar(recolecciones);
        binding.txtSinRecolecciones.setVisibility(recolecciones.isEmpty() ? View.VISIBLE : View.GONE);
        binding.rvRecolecciones.setVisibility(recolecciones.isEmpty() ? View.GONE : View.VISIBLE);
    }

    /** PASO 5. "Ver pila": abre el detalle de la pila de origen con el argumento "idPila". */
    private void abrirPila() {
        NavController navController = NavHostFragment.findNavController(this);
        NavDestination actual = navController.getCurrentDestination();
        // Evita abrir dos veces el detalle de la pila con un doble toque
        if (idPilaOrigen == null || actual == null || actual.getId() != R.id.loteDetalleFragment) {
            return;
        }
        Bundle args = new Bundle();
        args.putInt(ARG_ID_PILA, idPilaOrigen);
        navController.navigate(R.id.pilaDetalleFragment, args);
    }

    /** El texto, o "—" si llega vacío. */
    private static String texto(@Nullable String valor) {
        return valor == null || valor.trim().isEmpty() ? Formatos.SIN_DATO : valor;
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
