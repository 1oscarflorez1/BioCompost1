package com.biocompost.app.ui.recolecciones;

import android.content.Context;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputMethodManager;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.annotation.StringRes;
import androidx.appcompat.app.AlertDialog;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;
import androidx.navigation.NavController;
import androidx.navigation.NavDestination;
import androidx.navigation.fragment.NavHostFragment;
import androidx.recyclerview.widget.RecyclerView;

import com.biocompost.app.R;
import com.biocompost.app.auth.SessionManager;
import com.biocompost.app.data.remote.dto.MensajeDto;
import com.biocompost.app.data.remote.dto.RecoleccionDto;
import com.biocompost.app.databinding.FragmentRecoleccionesBinding;
import com.biocompost.app.ui.common.FormUtil;
import com.biocompost.app.ui.common.ResultadoNavegacion;
import com.biocompost.app.ui.common.RoleUi;
import com.biocompost.app.ui.common.StateViewHelper;
import com.biocompost.app.util.ApiError;
import com.biocompost.app.util.Formatos;
import com.biocompost.app.util.Resource;
import com.google.android.material.chip.ChipGroup;
import com.google.android.material.color.MaterialColors;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.snackbar.Snackbar;

import java.util.List;
import java.util.Objects;

/**
 * Lista de recolecciones (pestaña Recolecciones): GET api/recolecciones y DELETE api/recolecciones/{id}.
 *
 * Sigue el patrón de DashboardFragment, con estas diferencias:
 *   - Búsqueda por proveedor o municipio y filtros "Todas | Mías" y por clasificación: se aplican
 *     en el celular (RecoleccionesViewModel), sin otra petición.
 *     Si el filtro deja la lista vacía se muestra un mensaje propio del filtro.
 *   - El botón flotante abre el formulario vacío; tocar una tarjeta lo abre para editarla
 *     (argumento "idRecoleccion"), solo si el usuario puede editarla.
 *   - Eliminar (solo administrador) pide confirmación y su resultado se atiende una sola vez.
 *   - Al volver del formulario recibe su mensaje (ResultadoNavegacion), lo muestra y recarga la lista.
 */
public class RecoleccionesFragment extends Fragment {

    private FragmentRecoleccionesBinding binding;
    private RecoleccionesViewModel viewModel;
    private StateViewHelper estado;
    private RecoleccionAdapter adapter;
    private SessionManager sesion;

    /** Diálogo "¿Eliminar la recolección?" abierto; se cierra en onDestroyView (por ejemplo, al girar). */
    @Nullable
    private AlertDialog dialogoEliminar;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        // PASO 1. Inflar la vista con ViewBinding
        binding = FragmentRecoleccionesBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);

        // PASO 2. ViewModel ligado a este fragment (guarda la lista y los filtros al girar)
        viewModel = new ViewModelProvider(this).get(RecoleccionesViewModel.class);
        sesion = SessionManager.get(requireContext());

        // PASO 3. Helper de estados. Solo oculta la lista: los filtros siguen visibles para poder cambiarlos
        estado = new StateViewHelper(binding.estado.getRoot(), binding.rvRecolecciones, viewModel::refrescar);

        // Lista: tocar una tarjeta (o el lápiz) abre el formulario; la caneca pide confirmación
        adapter = new RecoleccionAdapter(sesion, this::abrirParaEditar, this::confirmarEliminar);
        binding.rvRecolecciones.setAdapter(adapter);

        configurarBusqueda();
        configurarFiltros();

        // Botón flotante: recolección nueva. Al bajar por la lista se encoge (solo el ícono) para tapar menos.
        binding.fabNueva.setOnClickListener(v -> abrirFormulario(null));
        binding.rvRecolecciones.addOnScrollListener(new RecyclerView.OnScrollListener() {
            @Override
            public void onScrolled(@NonNull RecyclerView lista, int dx, int dy) {
                if (binding == null) {
                    return;
                }
                if (dy > 0) {
                    binding.fabNueva.shrink();
                } else if (dy < 0) {
                    binding.fabNueva.extend();
                }
            }
        });

        // Deslizar hacia abajo para actualizar
        binding.swipeRefresh.setColorSchemeColors(
                MaterialColors.getColor(binding.swipeRefresh, androidx.appcompat.R.attr.colorPrimary));
        binding.swipeRefresh.setOnRefreshListener(viewModel::refrescar);

        // PASO 4. Observar con el ciclo de vida de la VISTA. La lista se observa primero: así, al volver
        // del formulario, ya está en pantalla cuando llega el mensaje y se recarga sin ocultarla.
        viewModel.getRecolecciones().observe(getViewLifecycleOwner(), this::mostrar);
        viewModel.getEliminacion().observe(getViewLifecycleOwner(), this::mostrarEliminacion);

        // Mensaje que deja el formulario al guardar ("Recolección registrada" o "Recolección actualizada")
        ResultadoNavegacion.alRecibirMensaje(this, mensaje -> {
            Snackbar.make(binding.getRoot(), mensaje, Snackbar.LENGTH_LONG).show();
            recargarSinOcultarLaLista();
        });
    }

    // ------------------------------------------------------------------
    // Búsqueda y filtros (chips)
    // ------------------------------------------------------------------

    /**
     * Búsqueda: cada letra filtra la lista que ya llegó (no hace otra petición, por eso no hay espera).
     * La X del campo borra el texto y también pasa por aquí. "Buscar" del teclado solo lo oculta.
     */
    private void configurarBusqueda() {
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
                if (binding == null) {
                    return;
                }
                String anterior = viewModel.getTexto();
                viewModel.setTexto(FormUtil.texto(binding.etBuscar));
                if (!Objects.equals(anterior, viewModel.getTexto())) {
                    binding.rvRecolecciones.scrollToPosition(0);
                }
            }
        });
        binding.etBuscar.setOnEditorActionListener((campo, accion, evento) -> {
            if (accion != EditorInfo.IME_ACTION_SEARCH) {
                return false;
            }
            ocultarTeclado();
            return true;
        });
    }

    /** Marca los chips con lo que guarda el ViewModel y después escucha los cambios. */
    private void configurarFiltros() {
        // Primero se marca el chip (sin listener todavía), para no tomarlo como un cambio del usuario
        binding.grupoAutor.check(viewModel.isSoloMias() ? R.id.chip_autor_mias : R.id.chip_autor_todas);
        binding.grupoClasificacion.check(idChipDeClasificacion(viewModel.getClasificacion()));

        binding.grupoAutor.setOnCheckedStateChangeListener((grupo, idsMarcados) -> {
            boolean soloMias = idsMarcados.contains(R.id.chip_autor_mias);
            if (soloMias != viewModel.isSoloMias()) {
                viewModel.setSoloMias(soloMias);
                binding.rvRecolecciones.scrollToPosition(0);
            }
        });
        binding.grupoClasificacion.setOnCheckedStateChangeListener((grupo, idsMarcados) -> {
            String clasificacion = clasificacionDelChip(grupo, idsMarcados);
            if (!Objects.equals(clasificacion, viewModel.getClasificacion())) {
                viewModel.setClasificacion(clasificacion);
                binding.rvRecolecciones.scrollToPosition(0);
            }
        });
    }

    /** Código del chip marcado (va en su android:tag); null si es "Todas". */
    @Nullable
    private static String clasificacionDelChip(ChipGroup grupo, List<Integer> idsMarcados) {
        if (idsMarcados.isEmpty()) {
            return null;
        }
        View chip = grupo.findViewById(idsMarcados.get(0));
        return chip != null && chip.getTag() != null ? chip.getTag().toString() : null;
    }

    /** Id del chip cuyo tag es esa clasificación ("Todas" si es null). */
    private int idChipDeClasificacion(@Nullable String clasificacion) {
        if (clasificacion != null) {
            for (int i = 0; i < binding.grupoClasificacion.getChildCount(); i++) {
                View chip = binding.grupoClasificacion.getChildAt(i);
                if (clasificacion.equals(chip.getTag())) {
                    return chip.getId();
                }
            }
        }
        return R.id.chip_clasificacion_todas;
    }

    // ------------------------------------------------------------------
    // Lista
    // ------------------------------------------------------------------

    /** Recibe cada estado de la lista: LOADING, SUCCESS, EMPTY o ERROR (igual que el dashboard). */
    private void mostrar(Resource<List<RecoleccionDto>> recurso) {
        if (recurso == null || binding == null) {
            return;
        }
        boolean cargando = recurso.status == Resource.Status.LOADING;
        if (!cargando) {
            binding.swipeRefresh.setRefreshing(false);
        }
        // Si el círculo de "actualizando" está visible y ya hay datos en pantalla, se dejan visibles
        // mientras carga (deslizó hacia abajo, eliminó una recolección o volvió del formulario).
        if (cargando && binding.swipeRefresh.isRefreshing()
                && binding.rvRecolecciones.getVisibility() == View.VISIBLE) {
            return;
        }
        // renderizar() devuelve true solo en SUCCESS; EMPTY aquí significa que la API no trajo ninguna
        if (estado.renderizar(recurso, R.string.recolecciones_vacio_titulo, R.string.recolecciones_vacio_mensaje)) {
            pintar(recurso.data);
        }
    }

    /** Pinta la lista ya filtrada (solo se llama con SUCCESS). */
    private void pintar(List<RecoleccionDto> lista) {
        adapter.actualizar(lista);
        if (lista == null || lista.isEmpty()) {
            // La API sí devolvió recolecciones, pero ninguna cumple los filtros elegidos
            estado.mostrarVacio(tituloVacioDelFiltro(), mensajeVacioDelFiltro());
        }
    }

    /** Título cuando el filtro deja la lista vacía. */
    @StringRes
    private int tituloVacioDelFiltro() {
        if (viewModel.getTexto() != null) {
            return R.string.recolecciones_vacio_busqueda_titulo;
        }
        String clasificacion = viewModel.getClasificacion();
        if (viewModel.isSoloMias()) {
            return clasificacion == null
                    ? R.string.recolecciones_vacio_mias_titulo
                    : R.string.recolecciones_vacio_mias_clasificacion_titulo;
        }
        if (RecoleccionValidador.APTO.equals(clasificacion)) {
            return R.string.recolecciones_vacio_apto_titulo;
        }
        if (RecoleccionValidador.CONDICIONADO.equals(clasificacion)) {
            return R.string.recolecciones_vacio_condicionado_titulo;
        }
        if (RecoleccionValidador.RECHAZADO.equals(clasificacion)) {
            return R.string.recolecciones_vacio_rechazado_titulo;
        }
        return R.string.recolecciones_vacio_titulo; // sin filtros la lista no queda vacía; solo por seguridad
    }

    /** Mensaje cuando el filtro deja la lista vacía. */
    @StringRes
    private int mensajeVacioDelFiltro() {
        if (viewModel.getTexto() != null) {
            return R.string.recolecciones_vacio_busqueda_mensaje;
        }
        boolean hayClasificacion = viewModel.getClasificacion() != null;
        if (viewModel.isSoloMias()) {
            return hayClasificacion
                    ? R.string.recolecciones_vacio_mias_clasificacion_mensaje
                    : R.string.recolecciones_vacio_mias_mensaje;
        }
        return hayClasificacion ? R.string.recolecciones_vacio_clasificacion_mensaje : R.string.recolecciones_vacio_mensaje;
    }

    /** Recarga la lista dejando visibles los datos actuales; el círculo de arriba indica que está cargando. */
    private void recargarSinOcultarLaLista() {
        // Si la lista está oculta (vacía o con error), ya se ve "Cargando…": no se muestra también el círculo
        if (binding.rvRecolecciones.getVisibility() == View.VISIBLE) {
            binding.swipeRefresh.setRefreshing(true);
        }
        viewModel.refrescar();
    }

    private void ocultarTeclado() {
        InputMethodManager teclado =
                (InputMethodManager) requireContext().getSystemService(Context.INPUT_METHOD_SERVICE);
        if (teclado != null) {
            teclado.hideSoftInputFromWindow(binding.getRoot().getWindowToken(), 0);
        }
    }

    // ------------------------------------------------------------------
    // Abrir el formulario
    // ------------------------------------------------------------------

    /** Tocar una tarjeta o el lápiz: abre el formulario si el usuario puede editar esa recolección. */
    private void abrirParaEditar(RecoleccionDto recoleccion) {
        if (recoleccion.idRecoleccion == null) {
            return;
        }
        if (!RoleUi.puedeEditarRecoleccion(sesion, recoleccion.idUsuario)) {
            // El recolector solo edita las suyas (si lo intentara, el backend respondería 403)
            Snackbar.make(binding.getRoot(), R.string.recolecciones_solo_editar_propias, Snackbar.LENGTH_LONG).show();
            return;
        }
        abrirFormulario(recoleccion.idRecoleccion);
    }

    /**
     * PASO 5. Abre el formulario: con idRecoleccion null es una recolección nueva (el argumento queda
     * en -1, su valor por defecto en nav_graph.xml); con un id, el formulario la carga para editarla.
     */
    private void abrirFormulario(@Nullable Integer idRecoleccion) {
        NavController navController = NavHostFragment.findNavController(this);
        NavDestination actual = navController.getCurrentDestination();
        // Evita abrir dos veces el formulario si se toca rápido dos veces
        if (actual == null || actual.getId() != R.id.recoleccionesFragment) {
            return;
        }
        if (idRecoleccion == null) {
            navController.navigate(R.id.recoleccionFormFragment);
        } else {
            Bundle args = new Bundle();
            args.putInt("idRecoleccion", idRecoleccion);
            navController.navigate(R.id.recoleccionFormFragment, args);
        }
    }

    // ------------------------------------------------------------------
    // Eliminar (el botón solo lo ve el administrador)
    // ------------------------------------------------------------------

    /** Pide confirmación nombrando el peso, el proveedor y la fecha de la recolección. */
    private void confirmarEliminar(RecoleccionDto recoleccion) {
        boolean dialogoAbierto = dialogoEliminar != null && dialogoEliminar.isShowing();
        if (recoleccion.idRecoleccion == null || dialogoAbierto || viewModel.estaEliminando()) {
            return; // ya se está confirmando o eliminando otra
        }
        int idRecoleccion = recoleccion.idRecoleccion;
        String proveedor = recoleccion.proveedor != null ? recoleccion.proveedor : Formatos.SIN_DATO;
        String mensaje = getString(R.string.recoleccion_eliminar_mensaje,
                Formatos.kg(recoleccion.pesoKg), proveedor, Formatos.fecha(recoleccion.fechaRecoleccion));

        dialogoEliminar = new MaterialAlertDialogBuilder(requireContext())
                .setTitle(R.string.recoleccion_eliminar_titulo)
                .setMessage(mensaje)
                .setNegativeButton(R.string.accion_cancelar, null)
                .setPositiveButton(R.string.accion_eliminar, (dialogo, boton) -> viewModel.eliminar(idRecoleccion))
                .show();
    }

    /** Recibe el resultado del DELETE: LOADING muestra el círculo; SUCCESS o ERROR se atienden una sola vez. */
    private void mostrarEliminacion(Resource<MensajeDto> recurso) {
        if (recurso == null || binding == null) {
            return;
        }
        if (recurso.status == Resource.Status.LOADING) {
            binding.swipeRefresh.setRefreshing(true); // el círculo indica que se está eliminando
            return;
        }
        // Al girar la pantalla el LiveData entrega otra vez el último resultado: no se repite
        if (!viewModel.esEliminacionNueva(recurso)) {
            return;
        }
        if (recurso.status == Resource.Status.ERROR) {
            // 403, 404, sin red...: el mensaje ya viene en español
            ApiError error = recurso.error;
            String mensaje = error != null ? error.getMensaje() : getString(R.string.recoleccion_error_eliminar);
            Snackbar.make(binding.getRoot(), mensaje, Snackbar.LENGTH_LONG).show();
            if (error != null && error.getTipo() == ApiError.Tipo.NO_ENCONTRADO) {
                recargarSinOcultarLaLista(); // ya no existía: se recarga para quitarla de la lista
            } else {
                binding.swipeRefresh.setRefreshing(false);
            }
        } else {
            // SUCCESS (o EMPTY, si respondió sin cuerpo): el servidor la eliminó
            Snackbar.make(binding.getRoot(), R.string.recoleccion_eliminada, Snackbar.LENGTH_LONG).show();
            recargarSinOcultarLaLista();
        }
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        // Liberar todo lo que apunta a la vista que se destruye
        if (dialogoEliminar != null) {
            dialogoEliminar.dismiss();
            dialogoEliminar = null;
        }
        if (estado != null) {
            estado.liberar();
            estado = null;
        }
        adapter = null;
        binding = null;
    }
}
