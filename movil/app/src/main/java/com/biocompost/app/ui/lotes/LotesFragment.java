package com.biocompost.app.ui.lotes;

import android.content.Context;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.KeyEvent;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputMethodManager;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;
import androidx.navigation.NavController;
import androidx.navigation.NavDestination;
import androidx.navigation.fragment.NavHostFragment;

import com.biocompost.app.R;
import com.biocompost.app.auth.SessionManager;
import com.biocompost.app.data.remote.dto.LoteDto;
import com.biocompost.app.databinding.FragmentLotesBinding;
import com.biocompost.app.ui.common.FormUtil;
import com.biocompost.app.ui.common.ResultadoNavegacion;
import com.biocompost.app.ui.common.RoleUi;
import com.biocompost.app.ui.common.StateViewHelper;
import com.biocompost.app.util.Resource;
import com.google.android.material.color.MaterialColors;
import com.google.android.material.snackbar.Snackbar;

import java.util.List;

/**
 * Lista de lotes de abono (pestaña Lotes, GET api/lotes). Tocar un lote abre su trazabilidad y el
 * botón "Nuevo lote" (solo administrador) abre el formulario.
 *
 * Sigue el patrón de DashboardFragment (ViewBinding, ViewModel, StateViewHelper, deslizar para
 * actualizar). Lo nuevo de esta pantalla:
 *   - Búsqueda por código de lote o de pila: se busca al pulsar "Buscar" en el teclado o 400 ms
 *     después de la última tecla (un Handler que se cancela en onDestroyView).
 *   - Chips de estado: Todos, Disponible, Despachado.
 *   - El filtro (texto + estado) vive en LotesViewModel y es el disparador de switchMap.
 *   - Al volver del formulario, ResultadoNavegacion entrega "Lote registrado": se muestra y se
 *     actualiza la lista.
 */
public class LotesFragment extends Fragment {

    /** Tiempo sin escribir antes de buscar (así no se hace una petición por cada letra). */
    private static final long ESPERA_BUSQUEDA_MS = 400L;

    /** Clave del argumento del detalle (la misma de nav_graph.xml). */
    private static final String ARG_ID_LOTE = "idLote";

    private FragmentLotesBinding binding;
    private LotesViewModel viewModel;
    private StateViewHelper estado;
    private LoteAdapter adapter;

    /** Programa la búsqueda mientras el usuario escribe; se cancela en onDestroyView. */
    private final Handler manejador = new Handler(Looper.getMainLooper());
    private final Runnable busquedaPendiente = this::buscarAhora;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        // PASO 1. Inflar la vista con ViewBinding
        binding = FragmentLotesBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);

        // PASO 2. ViewModel ligado a este fragment (guarda el filtro y la lista al girar la pantalla)
        viewModel = new ViewModelProvider(this).get(LotesViewModel.class);

        // PASO 3. Helper de estados: raíz del <include> "estado", la lista y qué hacer al reintentar
        estado = new StateViewHelper(binding.estado.getRoot(), binding.contenido, viewModel::refrescar);

        adapter = new LoteAdapter(this::abrirLote);
        binding.contenido.setAdapter(adapter);

        // Filtros: búsqueda por texto y chips de estado
        configurarBusqueda();
        binding.grupoEstado.setOnCheckedStateChangeListener((grupo, idsMarcados) ->
                aplicarFiltro(viewModel.getFiltro().conEstado(estadoDelChip(grupo.getCheckedChipId()))));

        // "Nuevo lote" solo para el administrador (la seguridad real la aplica el backend con 403)
        boolean puedeCrear = RoleUi.puedeCrearLote(SessionManager.get(requireContext()));
        binding.btnNuevoLote.setVisibility(puedeCrear ? View.VISIBLE : View.GONE);
        binding.btnNuevoLote.setOnClickListener(v -> abrirFormulario());

        // Deslizar hacia abajo para actualizar
        binding.swipeRefresh.setColorSchemeColors(
                MaterialColors.getColor(binding.swipeRefresh, androidx.appcompat.R.attr.colorPrimary));
        binding.swipeRefresh.setOnRefreshListener(viewModel::refrescar);

        // PASO 4. Observar con el ciclo de vida de la VISTA
        viewModel.getLotes().observe(getViewLifecycleOwner(), this::mostrar);

        // Mensaje que deja el formulario al guardar ("Lote registrado"). Va después de observar la
        // lista: así primero se ven los lotes que ya había y luego se actualiza con el círculo.
        ResultadoNavegacion.alRecibirMensaje(this, mensaje -> {
            mostrarMensaje(mensaje);
            if (binding.contenido.getVisibility() == View.VISIBLE) {
                binding.swipeRefresh.setRefreshing(true);
            }
            viewModel.refrescar();
        });
    }

    /** Recibe cada estado de la petición: LOADING, SUCCESS, EMPTY o ERROR (igual que el dashboard). */
    private void mostrar(Resource<List<LoteDto>> recurso) {
        if (recurso == null || binding == null) {
            return;
        }
        boolean cargando = recurso.status == Resource.Status.LOADING;
        if (!cargando) {
            binding.swipeRefresh.setRefreshing(false);
        }
        // Si ya hay lotes en pantalla y el círculo de "actualizando" está visible (deslizó hacia
        // abajo o cambió el filtro), los lotes se dejan visibles mientras carga.
        if (cargando && binding.swipeRefresh.isRefreshing()
                && binding.contenido.getVisibility() == View.VISIBLE) {
            return;
        }
        // Lista vacía: sin búsqueda ni estado elegido es que aún no hay lotes; si hay filtro, se pide cambiarlo
        LotesViewModel.Filtro filtro = viewModel.getFiltro();
        boolean sinFiltro = filtro.texto == null && filtro.estado == null;
        int tituloVacio = sinFiltro ? R.string.lotes_sin_lotes_titulo : R.string.lotes_vacio_titulo;
        int mensajeVacio = sinFiltro ? R.string.lotes_sin_lotes_mensaje : R.string.lotes_vacio_mensaje;
        // renderizar() devuelve true solo en SUCCESS; en los demás casos ya mostró el estado
        if (estado.renderizar(recurso, tituloVacio, mensajeVacio)) {
            adapter.actualizar(recurso.data);
        }
    }

    // ------------------------------------------------------------------
    // Filtros
    // ------------------------------------------------------------------

    /** Búsqueda: 400 ms después de la última tecla o al pulsar "Buscar" en el teclado. */
    private void configurarBusqueda() {
        // 1. Mientras escribe: cada tecla reinicia la espera de 400 ms. La X del campo borra el
        //    texto y también pasa por aquí (vuelven a aparecer todos los lotes).
        binding.etBuscar.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence texto, int inicio, int cantidad, int despues) {
                // No se necesita
            }

            @Override
            public void onTextChanged(CharSequence texto, int inicio, int antes, int cantidad) {
                // No se necesita
            }

            @Override
            public void afterTextChanged(Editable texto) {
                manejador.removeCallbacks(busquedaPendiente);
                manejador.postDelayed(busquedaPendiente, ESPERA_BUSQUEDA_MS);
            }
        });

        // 2. Tecla "Buscar" del teclado en pantalla (o Enter de un teclado físico, por ejemplo el del
        //    computador en el emulador): busca enseguida y oculta el teclado
        binding.etBuscar.setOnEditorActionListener((campo, accion, evento) -> {
            boolean esEnter = evento != null && evento.getKeyCode() == KeyEvent.KEYCODE_ENTER;
            if (accion != EditorInfo.IME_ACTION_SEARCH && !esEnter) {
                return false;
            }
            // El Enter físico llega dos veces (al bajar y al subir la tecla): se busca solo al bajarla
            if (evento == null || evento.getAction() == KeyEvent.ACTION_DOWN) {
                manejador.removeCallbacks(busquedaPendiente);
                buscarAhora();
                ocultarTeclado();
            }
            return true;
        });
    }

    /** Aplica el texto del campo de búsqueda (conserva el estado elegido en los chips). */
    private void buscarAhora() {
        if (binding == null) {
            return; // la vista ya no existe
        }
        aplicarFiltro(viewModel.getFiltro().conTexto(FormUtil.texto(binding.etBuscar)));
    }

    /** Pide la lista con el filtro nuevo, si es distinto del que ya se muestra. */
    private void aplicarFiltro(LotesViewModel.Filtro nuevo) {
        if (nuevo.equals(viewModel.getFiltro())) {
            return; // no cambió nada (por ejemplo, al girar la pantalla): no se repite la petición
        }
        // Si ya hay lotes en pantalla se dejan visibles con el círculo de "actualizando" (misma regla
        // de mostrar()). Va ANTES de filtrar(): el LOADING de la búsqueda llega en ese mismo instante.
        if (binding.contenido.getVisibility() == View.VISIBLE) {
            binding.swipeRefresh.setRefreshing(true);
        }
        viewModel.filtrar(nuevo);
    }

    /** Código del estado según el chip marcado; null = "Todos". */
    @Nullable
    private static String estadoDelChip(int idChip) {
        // Con AGP 8+ los R.id no son constantes: se usa if en lugar de switch
        if (idChip == R.id.chip_disponible) {
            return "DISPONIBLE";
        }
        if (idChip == R.id.chip_despachado) {
            return "DESPACHADO";
        }
        return null;
    }

    // ------------------------------------------------------------------
    // Navegación
    // ------------------------------------------------------------------

    /** PASO 5. Abre la trazabilidad del lote con el argumento "idLote". */
    private void abrirLote(LoteDto lote) {
        NavController navController = NavHostFragment.findNavController(this);
        NavDestination actual = navController.getCurrentDestination();
        // Evita abrir dos veces el detalle si se tocan rápido dos lotes
        if (lote.idLote == null || actual == null || actual.getId() != R.id.lotesFragment) {
            return;
        }
        Bundle args = new Bundle();
        args.putInt(ARG_ID_LOTE, lote.idLote);
        navController.navigate(R.id.loteDetalleFragment, args);
    }

    /** Abre el formulario "Nuevo lote" (al guardar, vuelve aquí con un mensaje). */
    private void abrirFormulario() {
        NavController navController = NavHostFragment.findNavController(this);
        NavDestination actual = navController.getCurrentDestination();
        if (actual == null || actual.getId() != R.id.lotesFragment) {
            return; // doble toque: ya se está abriendo
        }
        navController.navigate(R.id.loteFormFragment);
    }

    // ------------------------------------------------------------------
    // Ayudas
    // ------------------------------------------------------------------

    /** Snackbar encima del botón flotante (si está visible), para que no lo tape. */
    private void mostrarMensaje(@NonNull String mensaje) {
        Snackbar snackbar = Snackbar.make(binding.getRoot(), mensaje, Snackbar.LENGTH_LONG);
        if (binding.btnNuevoLote.getVisibility() == View.VISIBLE) {
            snackbar.setAnchorView(binding.btnNuevoLote);
        }
        snackbar.show();
    }

    private void ocultarTeclado() {
        InputMethodManager teclado =
                (InputMethodManager) requireContext().getSystemService(Context.INPUT_METHOD_SERVICE);
        if (teclado != null) {
            teclado.hideSoftInputFromWindow(binding.etBuscar.getWindowToken(), 0);
        }
        binding.etBuscar.clearFocus();
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        // La búsqueda pendiente usaría una vista que ya no existe
        manejador.removeCallbacks(busquedaPendiente);
        // Liberar todo lo que apunta a la vista que se destruye
        if (estado != null) {
            estado.liberar();
            estado = null;
        }
        adapter = null;
        binding = null;
    }
}
