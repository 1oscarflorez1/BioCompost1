package com.biocompost.app.ui.reportes;

import android.content.ActivityNotFoundException;
import android.net.Uri;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;
import androidx.core.util.Pair;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;
import androidx.recyclerview.widget.LinearLayoutManager;

import com.biocompost.app.R;
import com.biocompost.app.data.remote.dto.ReporteMensualDto;
import com.biocompost.app.data.remote.dto.ReporteMesDto;
import com.biocompost.app.data.remote.dto.ReporteProveedorDto;
import com.biocompost.app.data.remote.dto.TotalesReporteDto;
import com.biocompost.app.databinding.FragmentReportesBinding;
import com.biocompost.app.ui.common.DescargaArchivos;
import com.biocompost.app.ui.common.FormUtil;
import com.biocompost.app.ui.common.StateViewHelper;
import com.biocompost.app.util.Event;
import com.biocompost.app.util.Formatos;
import com.biocompost.app.util.Resource;
import com.google.android.material.color.MaterialColors;
import com.google.android.material.datepicker.CalendarConstraints;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.datepicker.DateValidatorPointBackward;
import com.google.android.material.datepicker.MaterialDatePicker;
import com.google.android.material.divider.MaterialDividerItemDecoration;
import com.google.android.material.snackbar.Snackbar;

import java.util.ArrayList;
import java.util.List;

/**
 * Reportes (pestaña inferior): consolidado mensual del año elegido y aporte por proveedor en un
 * rango de fechas (GET api/reportes/anios, api/reportes/mensual y api/reportes/proveedores).
 *
 * Sigue el patrón de DashboardFragment, con estas diferencias:
 *   - Hay dos StateViewHelper: el principal lo controla el consolidado mensual (cargando / vacío /
 *     error en toda la pantalla) y el de la sección de proveedores solo oculta la lista de proveedores.
 *   - El año (desplegable) y el rango de fechas (calendario de rango) se guardan en el ViewModel,
 *     así sobreviven al girar la pantalla.
 *   - Deslizar hacia abajo vuelve a pedir los tres reportes.
 *   - Cada reporte tiene un botón "Descargar" que guarda en CSV lo que está en pantalla (el año o el
 *     rango elegido). Android 10+ lo guarda directo en Descargas; Android 7-9 abre "Guardar como".
 */
public class ReportesFragment extends Fragment {

    /** Etiqueta del calendario de rango: evita abrir dos y permite encontrarlo después de girar. */
    private static final String TAG_SELECTOR_RANGO = "selector_rango_reportes";

    private FragmentReportesBinding binding;
    private ReportesViewModel viewModel;
    /** Estado de toda la pantalla: lo controla el consolidado mensual. */
    private StateViewHelper estado;
    /** Estado en línea de la sección "Aporte por proveedor": solo oculta la lista de proveedores. */
    private StateViewHelper estadoProveedores;
    private ReporteMesAdapter mesAdapter;
    private ReporteProveedorAdapter proveedorAdapter;

    /** Años del desplegable, en el mismo orden en que se muestran (la posición tocada indica el año). */
    private final List<Integer> opcionesAnio = new ArrayList<>();

    /** Diálogo "Reporte guardado" (Abrir / Compartir): se cierra con la vista para no filtrar la ventana. */
    @Nullable
    private AlertDialog dialogoDescarga;

    /**
     * Android 7-9: selector "Guardar como" del sistema para el CSV. Se registra como campo (antes de
     * crear la vista) para que la respuesta llegue aunque se gire la pantalla con el selector abierto;
     * el CSV que espera la respuesta lo guarda el ViewModel.
     */
    private final ActivityResultLauncher<String> selectorGuardarComo = registerForActivityResult(
            new ActivityResultContracts.CreateDocument(DescargaArchivos.MIME_CSV),
            uri -> new ViewModelProvider(this).get(ReportesViewModel.class).guardarEnUbicacion(uri));

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        // PASO 1. Inflar la vista con ViewBinding
        binding = FragmentReportesBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);

        // PASO 2. ViewModel ligado a este fragment (guarda el año, el rango y los reportes al girar)
        viewModel = new ViewModelProvider(this).get(ReportesViewModel.class);

        // PASO 3. Dos helpers de estado: el principal oculta todo el contenido; el de proveedores,
        // solo su lista (así el consolidado sigue visible si el reporte por proveedor carga o falla)
        estado = new StateViewHelper(binding.estado.getRoot(), binding.contenido, viewModel::refrescar);
        estadoProveedores = new StateViewHelper(binding.estadoProveedores.getRoot(), binding.rvProveedores,
                viewModel::recargarProveedores);
        // Mientras llegan los años todavía no se ha pedido el consolidado: se muestra "Cargando…".
        // (Al girar la pantalla, el consolidado que ya tiene el ViewModel reemplaza este estado enseguida.)
        estado.mostrarCargando();

        // Listas
        mesAdapter = new ReporteMesAdapter();
        binding.rvMeses.setAdapter(mesAdapter);
        binding.rvMeses.addItemDecoration(crearDivisor());
        proveedorAdapter = new ReporteProveedorAdapter();
        binding.rvProveedores.setAdapter(proveedorAdapter);
        binding.rvProveedores.addItemDecoration(crearDivisor());

        // Año (desplegable) y rango de fechas (chip que abre el calendario)
        binding.campoAnio.setOnItemClickListener((lista, fila, posicion, id) -> alElegirAnio(posicion));
        binding.chipRango.setOnClickListener(v -> abrirSelectorRango());
        reconectarSelectorRango();

        // Descargar cada reporte en CSV (se habilitan cuando su reporte tiene datos)
        binding.btnDescargarMensual.setOnClickListener(v -> descargar(viewModel.archivoMensual()));
        binding.btnDescargarProveedores.setOnClickListener(v -> descargar(viewModel.archivoProveedores()));

        // Deslizar hacia abajo para actualizar: vuelve a pedir años, consolidado y proveedores
        binding.swipeRefresh.setColorSchemeColors(
                MaterialColors.getColor(binding.swipeRefresh, androidx.appcompat.R.attr.colorPrimary));
        binding.swipeRefresh.setOnRefreshListener(viewModel::refrescar);

        // PASO 4. Observar con el ciclo de vida de la VISTA.
        // getAniosDisponibles() se observa siempre: al llegar los años, el ViewModel elige el año por defecto.
        viewModel.getAniosDisponibles().observe(getViewLifecycleOwner(), this::mostrarAnios);
        viewModel.getAnioElegido().observe(getViewLifecycleOwner(), this::mostrarAnioElegido);
        viewModel.getRango().observe(getViewLifecycleOwner(), this::mostrarRango);
        viewModel.getMensual().observe(getViewLifecycleOwner(), this::mostrarMensual);
        viewModel.getProveedores().observe(getViewLifecycleOwner(), this::mostrarProveedores);
        viewModel.getResultadoDescarga().observe(getViewLifecycleOwner(), this::mostrarResultadoDescarga);
    }

    // ------------------------------------------------------------------
    // Año del reporte
    // ------------------------------------------------------------------

    /** Llena el desplegable con los años que tienen información (el más reciente primero). */
    private void mostrarAnios(List<Integer> anios) {
        if (anios == null || binding == null) {
            return;
        }
        opcionesAnio.clear();
        opcionesAnio.addAll(anios);
        List<String> etiquetas = new ArrayList<>();
        for (Integer anio : anios) {
            etiquetas.add(String.valueOf(anio));
        }
        FormUtil.opcionesDesplegable(binding.campoAnio, etiquetas);
    }

    /** Muestra en el desplegable el año que guarda el ViewModel. */
    private void mostrarAnioElegido(Integer anio) {
        if (anio == null || binding == null) {
            return;
        }
        FormUtil.ponerTextoDesplegable(binding.campoAnio, String.valueOf(anio));
    }

    /** El usuario tocó un año del desplegable. */
    private void alElegirAnio(int posicion) {
        if (binding == null || posicion < 0 || posicion >= opcionesAnio.size()) {
            return;
        }
        int anio = opcionesAnio.get(posicion);
        Integer actual = viewModel.getAnioElegido().getValue();
        if (actual != null && actual == anio) {
            return; // eligió el mismo año: no hay nada que volver a pedir
        }
        // Mientras llegan los datos del nuevo año se deja el contenido en pantalla con el círculo
        // de "actualizando" (es la misma regla de mostrarMensual() para deslizar hacia abajo).
        // Debe ir ANTES de elegirAnio(): el LOADING del nuevo año llega en ese mismo instante.
        binding.swipeRefresh.setRefreshing(true);
        viewModel.elegirAnio(anio);
    }

    // ------------------------------------------------------------------
    // Rango de fechas del aporte por proveedor
    // ------------------------------------------------------------------

    /** Escribe el rango en el chip: "01/01/2026 – 07/12/2026". */
    private void mostrarRango(ReportesViewModel.RangoFechas rango) {
        if (rango == null || binding == null) {
            return;
        }
        String desde = Formatos.fecha(rango.desde);
        String hasta = Formatos.fecha(rango.hasta);
        binding.chipRango.setText(getString(R.string.reportes_rango, desde, hasta));
        binding.chipRango.setContentDescription(getString(R.string.reportes_rango_descripcion, desde, hasta));
    }

    /**
     * Abre el calendario de rango con el rango actual seleccionado. No deja elegir días futuros.
     *
     * MaterialDatePicker trabaja con la medianoche UTC de cada día: las fechas "yyyy-MM-dd" se
     * convierten con FormUtil.utcMillisDesdeIso() y la selección vuelve a texto con
     * Formatos.isoDesdeUtcMillis(). Así la fecha no se corre un día por la zona horaria de Colombia.
     */
    private void abrirSelectorRango() {
        ReportesViewModel.RangoFechas rango = viewModel.getRango().getValue();
        if (rango == null || getChildFragmentManager().findFragmentByTag(TAG_SELECTOR_RANGO) != null) {
            return; // todavía no hay rango o ya hay un calendario abierto (doble toque)
        }
        // "Hoy" según la fecha LOCAL del celular (a las 8 p. m. en Colombia ya es el día siguiente en UTC)
        Long hoy = FormUtil.utcMillisDesdeIso(Formatos.hoyIso());
        Long desde = FormUtil.utcMillisDesdeIso(rango.desde);
        Long hasta = FormUtil.utcMillisDesdeIso(rango.hasta);

        MaterialDatePicker.Builder<Pair<Long, Long>> builder = MaterialDatePicker.Builder.dateRangePicker()
                .setTitleText(R.string.reportes_rango_selector_titulo);
        if (desde != null && hasta != null) {
            builder.setSelection(new Pair<>(desde, hasta));
        }
        if (hoy != null) {
            // El calendario llega hasta el mes actual y los días posteriores a hoy quedan deshabilitados
            builder.setCalendarConstraints(new CalendarConstraints.Builder()
                    .setEnd(hoy)
                    .setValidator(DateValidatorPointBackward.before(hoy))
                    .build());
        }
        MaterialDatePicker<Pair<Long, Long>> selector = builder.build();
        escucharSelectorRango(selector);
        selector.show(getChildFragmentManager(), TAG_SELECTOR_RANGO);
    }

    /** Al pulsar "Aceptar" en el calendario, el ViewModel guarda el rango y pide el reporte. */
    private void escucharSelectorRango(MaterialDatePicker<Pair<Long, Long>> selector) {
        selector.addOnPositiveButtonClickListener(seleccion -> {
            if (seleccion == null || seleccion.first == null || seleccion.second == null) {
                return;
            }
            viewModel.elegirRango(Formatos.isoDesdeUtcMillis(seleccion.first),
                    Formatos.isoDesdeUtcMillis(seleccion.second));
        });
    }

    /**
     * Si se giró la pantalla con el calendario abierto, Android lo vuelve a crear pero SIN el
     * listener de "Aceptar": aquí se conecta de nuevo para no perder la selección.
     */
    @SuppressWarnings("unchecked")
    private void reconectarSelectorRango() {
        Fragment abierto = getChildFragmentManager().findFragmentByTag(TAG_SELECTOR_RANGO);
        if (abierto instanceof MaterialDatePicker) {
            escucharSelectorRango((MaterialDatePicker<Pair<Long, Long>>) abierto);
        }
    }

    // ------------------------------------------------------------------
    // Consolidado mensual (controla el estado de toda la pantalla)
    // ------------------------------------------------------------------

    /** Recibe cada estado del consolidado: LOADING, SUCCESS, EMPTY o ERROR (igual que el dashboard). */
    private void mostrarMensual(Resource<ReporteMensualDto> recurso) {
        if (recurso == null || binding == null) {
            return;
        }
        // "Descargar" solo con datos cargados (mientras actualiza queda deshabilitado)
        binding.btnDescargarMensual.setEnabled(viewModel.hayMensualParaDescargar());
        boolean cargando = recurso.status == Resource.Status.LOADING;
        if (!cargando) {
            binding.swipeRefresh.setRefreshing(false);
        }
        // Si ya hay datos en pantalla y el círculo de "actualizando" está visible (deslizó hacia abajo
        // o cambió de año), los datos se dejan visibles mientras carga.
        if (cargando && binding.swipeRefresh.isRefreshing()
                && binding.contenido.getVisibility() == View.VISIBLE) {
            return;
        }
        // renderizar() devuelve true solo en SUCCESS; en los demás casos ya mostró el estado
        if (estado.renderizar(recurso, R.string.reportes_vacio_titulo, R.string.reportes_vacio_mensaje)) {
            pintarMensual(recurso.data);
        }
    }

    /** Pinta los totales del año y la lista de meses (solo se llama con SUCCESS). */
    private void pintarMensual(ReporteMensualDto datos) {
        // El año del título es el que respondió la API: así siempre corresponde a los datos mostrados
        Integer anio = datos.anio != null ? datos.anio : viewModel.getAnioElegido().getValue();
        String textoAnio = anio != null ? String.valueOf(anio) : Formatos.SIN_DATO;
        binding.txtConsolidadoTitulo.setText(getString(R.string.reportes_consolidado_titulo, textoAnio));

        // Totales del año (Formatos devuelve "—" si un valor llega null)
        TotalesReporteDto totales = datos.totales != null ? datos.totales : new TotalesReporteDto();
        binding.txtTotalDesviadas.setText(Formatos.toneladas(totales.toneladasDesviadas));
        binding.txtTotalRecolecciones.setText(Formatos.entero(totales.numRecolecciones));
        binding.txtTotalRechazadas.setText(Formatos.toneladas(totales.toneladasRechazadas));
        binding.txtTotalLotes.setText(Formatos.entero(totales.numLotes));
        binding.txtTotalAbono.setText(Formatos.kg(totales.kgAbonoProducido));

        // Meses: la API solo envía los que tuvieron movimiento, ya ordenados
        List<ReporteMesDto> meses = datos.meses;
        if (meses == null) {
            meses = new ArrayList<>();
        }
        mesAdapter.actualizar(meses);
        if (meses.isEmpty()) {
            binding.txtSinMeses.setText(getString(R.string.reportes_sin_movimientos, textoAnio));
            binding.txtSinMeses.setVisibility(View.VISIBLE);
            binding.rvMeses.setVisibility(View.GONE);
        } else {
            binding.txtSinMeses.setVisibility(View.GONE);
            binding.rvMeses.setVisibility(View.VISIBLE);
        }
    }

    // ------------------------------------------------------------------
    // Aporte por proveedor (estado en línea: no oculta el consolidado)
    // ------------------------------------------------------------------

    /** Recibe cada estado del reporte por proveedor y lo muestra solo dentro de su sección. */
    private void mostrarProveedores(Resource<List<ReporteProveedorDto>> recurso) {
        if (recurso == null || binding == null) {
            return;
        }
        binding.btnDescargarProveedores.setEnabled(viewModel.hayProveedoresParaDescargar());
        if (estadoProveedores.renderizar(recurso,
                R.string.reportes_proveedores_vacio_titulo, R.string.reportes_proveedores_vacio_mensaje)) {
            proveedorAdapter.actualizar(recurso.data);
        }
    }

    // ------------------------------------------------------------------
    // Descargar en CSV
    // ------------------------------------------------------------------

    /**
     * Guarda el CSV del reporte tocado. Android 10+: directo en Descargas (sin permisos).
     * Android 7-9: el usuario elige dónde en "Guardar como" (tampoco pide permiso de almacenamiento).
     */
    private void descargar(@Nullable ReporteCsv.Archivo archivo) {
        if (viewModel.ocupado()) {
            return; // doble toque: ya se está guardando o ya hay un "Guardar como" abierto
        }
        if (archivo == null) {
            mostrarMensaje(getString(R.string.reportes_descarga_sin_datos));
            return;
        }
        if (DescargaArchivos.guardaDirectoEnDescargas()) {
            viewModel.guardarEnDescargas(archivo);
            return;
        }
        viewModel.esperarUbicacion(archivo);
        try {
            selectorGuardarComo.launch(archivo.nombre);
        } catch (ActivityNotFoundException e) {
            viewModel.guardarEnUbicacion(null); // descarta el CSV pendiente
            mostrarMensaje(getString(R.string.reportes_descarga_sin_selector));
        }
    }

    /**
     * Resultado de la descarga. Si se guardó, un diálogo ofrece "Abrir" (Excel, Hojas de cálculo...)
     * o "Compartir" (WhatsApp, Gmail, Drive...). Si falló, un Snackbar con el error.
     */
    private void mostrarResultadoDescarga(Event<ReportesViewModel.ResultadoDescarga> evento) {
        ReportesViewModel.ResultadoDescarga resultado = evento != null ? evento.obtenerSiNoSeUso() : null;
        if (resultado == null || binding == null) {
            return;
        }
        Uri uri = resultado.uri;
        if (uri == null) {
            mostrarMensaje(getString(R.string.reportes_descarga_error));
            return;
        }
        cerrarDialogoDescarga();
        dialogoDescarga = new MaterialAlertDialogBuilder(requireContext())
                .setTitle(R.string.reportes_descarga_guardada)
                .setMessage(resultado.enDescargas
                        ? R.string.reportes_descarga_mensaje_descargas : R.string.reportes_descarga_mensaje)
                .setPositiveButton(R.string.reportes_descarga_abrir, (d, w) -> abrirArchivo(uri))
                .setNeutralButton(R.string.reportes_descarga_compartir, (d, w) -> compartirArchivo(uri))
                .setNegativeButton(R.string.reportes_descarga_cerrar, null)
                .show();
    }

    /** Abre el CSV; si no hay una app para abrirlo, ofrece compartirlo (por ejemplo a Drive o al correo). */
    private void abrirArchivo(@NonNull Uri uri) {
        if (binding == null || DescargaArchivos.abrir(requireContext(), uri, DescargaArchivos.MIME_CSV)) {
            return;
        }
        Snackbar.make(binding.getRoot(), R.string.reportes_descarga_sin_app_abrir, Snackbar.LENGTH_LONG)
                .setAction(R.string.reportes_descarga_compartir, v -> compartirArchivo(uri))
                .show();
    }

    private void compartirArchivo(@NonNull Uri uri) {
        if (binding != null && !DescargaArchivos.compartir(requireContext(), uri, DescargaArchivos.MIME_CSV,
                getString(R.string.reportes_descarga_titulo_compartir))) {
            mostrarMensaje(getString(R.string.reportes_descarga_sin_app_compartir));
        }
    }

    private void cerrarDialogoDescarga() {
        if (dialogoDescarga != null) {
            dialogoDescarga.dismiss();
            dialogoDescarga = null;
        }
    }

    private void mostrarMensaje(@NonNull String mensaje) {
        if (binding != null) {
            Snackbar.make(binding.getRoot(), mensaje, Snackbar.LENGTH_LONG).show();
        }
    }

    /** Línea divisoria entre filas (sin línea después de la última). */
    private MaterialDividerItemDecoration crearDivisor() {
        MaterialDividerItemDecoration divisor =
                new MaterialDividerItemDecoration(requireContext(), LinearLayoutManager.VERTICAL);
        divisor.setLastItemDecorated(false);
        return divisor;
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        // Liberar todo lo que apunta a la vista que se destruye
        cerrarDialogoDescarga();
        if (estado != null) {
            estado.liberar();
            estado = null;
        }
        if (estadoProveedores != null) {
            estadoProveedores.liberar();
            estadoProveedores = null;
        }
        mesAdapter = null;
        proveedorAdapter = null;
        binding = null;
    }
}
