package com.biocompost.app.ui.lotes;

import android.content.Context;
import android.graphics.Rect;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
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
import com.biocompost.app.data.remote.dto.LoteRequest;
import com.biocompost.app.data.remote.dto.PilaDto;
import com.biocompost.app.databinding.FragmentLoteFormBinding;
import com.biocompost.app.ui.common.FormUtil;
import com.biocompost.app.ui.common.ResultadoNavegacion;
import com.biocompost.app.ui.common.RoleUi;
import com.biocompost.app.ui.common.StateViewHelper;
import com.biocompost.app.util.ApiError;
import com.biocompost.app.util.Formatos;
import com.biocompost.app.util.Resource;
import com.google.android.material.datepicker.MaterialDatePicker;
import com.google.android.material.snackbar.Snackbar;
import com.google.android.material.textfield.TextInputLayout;

import java.util.ArrayList;
import java.util.Calendar;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Formulario "Nuevo lote" (solo administrador): registra el abono que produjo una pila (POST api/lotes).
 *
 * Cómo funciona:
 *   1. Pide las pilas y deja elegir solo las que están en MADURACION o FINALIZADA
 *      ("P-2026-01 - Finalizada"). Si no hay ninguna, muestra un aviso y deshabilita Guardar.
 *   2. Al pulsar Guardar valida en el celular con LoteValidador (las mismas reglas del backend) y
 *      marca cada error en su campo.
 *   3. Envía el lote. El resultado se atiende UNA sola vez, como en el login (esResultadoNuevo):
 *        - SUCCESS: vuelve a la lista con el mensaje "Lote registrado" (ResultadoNavegacion).
 *        - 422: marca los campos que reportó el backend.
 *        - 409: el código ya existe (error en el campo Código).
 *        - 400, 403 o sin red: Snackbar con el mensaje del backend.
 * La pila, la fecha, la calidad y el estado elegidos viven en el ViewModel (sobreviven al girar).
 */
public class LoteFormFragment extends Fragment {

    private FragmentLoteFormBinding binding;
    private LoteFormViewModel viewModel;
    private StateViewHelper estado;

    /** Pilas del desplegable, en el mismo orden en que se muestran (la posición tocada indica la pila). */
    private final List<PilaDto> opcionesPila = new ArrayList<>();
    /** true si hay al menos una pila en maduración o finalizada. */
    private boolean hayPilasAptas = false;
    /** true mientras se envía el lote (el botón Guardar queda deshabilitado). */
    private boolean guardando = false;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        binding = FragmentLoteFormBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        viewModel = new ViewModelProvider(this).get(LoteFormViewModel.class);

        // Mientras llegan las pilas se muestra "Cargando…"; si fallan, el error con Reintentar
        estado = new StateViewHelper(binding.estado.getRoot(), binding.contenido, viewModel::recargarPilas);

        // Solo el administrador registra lotes. El botón de la lista ya está oculto para los demás;
        // si aun así alguien llega aquí, se muestra el aviso (y el backend respondería 403).
        if (!RoleUi.puedeCrearLote(SessionManager.get(requireContext()))) {
            estado.mostrarError(ApiError.deMensaje(ApiError.Tipo.PROHIBIDO,
                    getString(R.string.lote_error_solo_admin)));
            return;
        }

        // La primera vez se propone el código "L-<año actual>-". Al girar la pantalla no se toca:
        // el campo conserva lo que el usuario escribió.
        if (savedInstanceState == null) {
            binding.etCodigo.setText(getString(R.string.lote_codigo_sugerido, String.valueOf(anioActual())));
            // El cursor queda al final, listo para escribir el consecutivo (por ejemplo "005")
            binding.etCodigo.setSelection(binding.etCodigo.length());
        }

        configurarDesplegables();
        configurarFecha();
        binding.btnGuardar.setOnClickListener(v -> intentarGuardar());

        // Observar con el ciclo de vida de la VISTA
        viewModel.getPilasAptas().observe(getViewLifecycleOwner(), this::mostrarPilas);
        viewModel.getResultado().observe(getViewLifecycleOwner(), this::mostrarResultado);
    }

    // ------------------------------------------------------------------
    // Desplegables: pila, calidad y estado
    // ------------------------------------------------------------------

    /** Calidad y estado son listas fijas; la pila se llena cuando llegan las pilas (mostrarPilas). */
    private void configurarDesplegables() {
        // Se muestra el nombre con tilde ("Estándar") y el ViewModel guarda el código ("ESTANDAR")
        FormUtil.opcionesDesplegable(binding.campoCalidad, etiquetas(LoteValidador.CALIDADES));
        FormUtil.ponerTextoDesplegable(binding.campoCalidad, Formatos.etiqueta(viewModel.getCalidad()));
        binding.campoCalidad.setOnItemClickListener((lista, fila, posicion, id) -> {
            if (posicion >= 0 && posicion < LoteValidador.CALIDADES.size()) {
                viewModel.setCalidad(LoteValidador.CALIDADES.get(posicion));
                binding.tilCalidad.setError(null);
            }
        });

        FormUtil.opcionesDesplegable(binding.campoEstado, etiquetas(LoteValidador.ESTADOS));
        FormUtil.ponerTextoDesplegable(binding.campoEstado, Formatos.etiqueta(viewModel.getEstado()));
        binding.campoEstado.setOnItemClickListener((lista, fila, posicion, id) -> {
            if (posicion >= 0 && posicion < LoteValidador.ESTADOS.size()) {
                viewModel.setEstado(LoteValidador.ESTADOS.get(posicion));
                binding.tilEstado.setError(null);
            }
        });

        binding.campoPila.setOnItemClickListener((lista, fila, posicion, id) -> alElegirPila(posicion));
    }

    /** Llegan las pilas: se llena el desplegable o, si no hay ninguna apta, se muestra el aviso. */
    private void mostrarPilas(Resource<List<PilaDto>> recurso) {
        if (recurso == null || binding == null) {
            return;
        }
        // LOADING o ERROR: el helper muestra "Cargando…" o el error con Reintentar en lugar del
        // formulario. (El ViewModel convierte "sin pilas" en SUCCESS con la lista vacía.)
        if (!estado.renderizar(recurso, R.string.estado_vacio_titulo_generico,
                R.string.estado_vacio_mensaje_generico)) {
            return;
        }
        opcionesPila.clear();
        if (recurso.data != null) {
            opcionesPila.addAll(recurso.data);
        }
        List<String> etiquetas = new ArrayList<>();
        for (PilaDto pila : opcionesPila) {
            etiquetas.add(etiquetaPila(pila));
        }
        FormUtil.opcionesDesplegable(binding.campoPila, etiquetas);

        // Sin pilas en maduración o finalizadas: aviso y Guardar deshabilitado
        hayPilasAptas = !opcionesPila.isEmpty();
        binding.grupoSinPilas.setVisibility(hayPilasAptas ? View.GONE : View.VISIBLE);
        binding.tilPila.setEnabled(hayPilasAptas);
        actualizarBotonGuardar();

        // La pila elegida antes (por ejemplo, al girar la pantalla). Si ya no está en la lista, se quita.
        PilaDto elegida = pilaElegida();
        if (elegida == null) {
            viewModel.setIdPila(null);
        }
        FormUtil.ponerTextoDesplegable(binding.campoPila, elegida != null ? etiquetaPila(elegida) : null);
        mostrarAyudasDePila(elegida);
    }

    /** El usuario tocó una pila del desplegable. */
    private void alElegirPila(int posicion) {
        if (binding == null || posicion < 0 || posicion >= opcionesPila.size()) {
            return;
        }
        PilaDto pila = opcionesPila.get(posicion);
        viewModel.setIdPila(pila.idPila);
        binding.tilPila.setError(null);
        mostrarAyudasDePila(pila);
    }

    /**
     * Debajo de la pila: cuándo inició y cuánto residuo recibió (la fecha de producción no puede ser
     * anterior al inicio). Debajo de los kilos: cuánto abono se puede registrar todavía en esa pila.
     */
    private void mostrarAyudasDePila(@Nullable PilaDto pila) {
        if (pila == null) {
            binding.tilPila.setHelperText(getString(R.string.lote_pila_ayuda));
            binding.tilKilos.setHelperText(null);
            return;
        }
        binding.tilPila.setHelperText(getString(R.string.lote_pila_detalle,
                Formatos.fecha(pila.fechaInicio), Formatos.kg(pila.kgRecibidos)));
        double disponible = LoteValidador.kgDisponibles(pila.kgRecibidos, pila.kgAbono);
        binding.tilKilos.setHelperText(getString(R.string.lote_kilos_disponibles, Formatos.kg(disponible)));
    }

    /** "P-2026-01 - Finalizada" */
    private String etiquetaPila(PilaDto pila) {
        String codigo = pila.codigo != null ? pila.codigo : Formatos.SIN_DATO;
        return getString(R.string.lote_opcion_pila, codigo, Formatos.etiquetaFase(pila.fase));
    }

    /** La pila que guarda el ViewModel, buscada por id en la lista actual; null si no hay o ya no está. */
    @Nullable
    private PilaDto pilaElegida() {
        Integer idPila = viewModel.getIdPila();
        if (idPila == null) {
            return null;
        }
        for (PilaDto pila : opcionesPila) {
            if (idPila.equals(pila.idPila)) {
                return pila;
            }
        }
        return null;
    }

    /** Códigos de la API -> textos del desplegable ("ESTANDAR" -> "Estándar"). */
    private static List<String> etiquetas(List<String> codigos) {
        List<String> etiquetas = new ArrayList<>();
        for (String codigo : codigos) {
            etiquetas.add(Formatos.etiqueta(codigo));
        }
        return etiquetas;
    }

    // ------------------------------------------------------------------
    // Fecha de producción (calendario)
    // ------------------------------------------------------------------

    private void configurarFecha() {
        mostrarFecha();
        // Se abre el calendario al tocar el campo o el ícono
        binding.etFecha.setOnClickListener(v -> abrirSelectorFecha());
        binding.tilFecha.setEndIconOnClickListener(v -> abrirSelectorFecha());
        reconectarSelectorFecha();
    }

    /** Calendario sin días futuros (el backend los rechaza); propone la fecha ya elegida. */
    private void abrirSelectorFecha() {
        FormUtil.elegirFecha(this, R.string.lote_elegir_fecha, viewModel.getFechaProduccion(), false,
                this::alElegirFecha);
    }

    /** Fecha elegida en el calendario ("yyyy-MM-dd"): se guarda en el ViewModel y se muestra dd/MM/yyyy. */
    private void alElegirFecha(String iso) {
        if (binding == null) {
            return;
        }
        viewModel.setFechaProduccion(iso);
        binding.tilFecha.setError(null);
        mostrarFecha();
    }

    private void mostrarFecha() {
        String iso = viewModel.getFechaProduccion();
        binding.etFecha.setText(iso != null ? Formatos.fecha(iso) : "");
    }

    /**
     * Si se giró la pantalla con el calendario abierto, Android lo vuelve a crear pero SIN la acción
     * del botón "Aceptar": aquí se conecta de nuevo para no perder la fecha elegida.
     */
    private void reconectarSelectorFecha() {
        MaterialDatePicker<Long> abierto = FormUtil.selectorFechaAbierto(this);
        if (abierto != null) {
            abierto.addOnPositiveButtonClickListener(millis -> {
                if (millis != null) {
                    alElegirFecha(Formatos.isoDesdeUtcMillis(millis));
                }
            });
        }
    }

    // ------------------------------------------------------------------
    // Guardar
    // ------------------------------------------------------------------

    /** Valida en el celular y, si todo está bien, pide al ViewModel enviar el lote. */
    private void intentarGuardar() {
        if (binding == null || guardando || !hayPilasAptas) {
            return;
        }
        ocultarTeclado();
        FormUtil.limpiarErrores(binding.tilPila, binding.tilCodigo, binding.tilFecha, binding.tilKilos,
                binding.tilCalidad, binding.tilEstado, binding.tilObservaciones);

        LoteRequest datos = leerFormulario();
        PilaDto pila = pilaElegida();
        // Mismas reglas del backend, incluida la de la pila: fecha desde su inicio y abono <= residuo
        Map<String, String> errores = LoteValidador.validar(datos, Formatos.hoyIso(),
                pila != null ? pila.fechaInicio : null,
                pila != null ? pila.kgRecibidos : null,
                pila != null ? pila.kgAbono : null);
        // Errores de lo escrito en los kilos que el validador no puede ver (él recibe el número ya leído):
        String textoKilos = FormUtil.texto(binding.etKilos);
        if (LoteValidador.pareceConPuntosDeMiles(textoKilos)) {
            // "1.700" se leería como 1,7 kg: se pide escribirlo sin puntos de miles
            errores.put(LoteValidador.CAMPO_KILOS, getString(R.string.lote_error_kilos_miles));
        } else if (textoKilos != null && datos.kilosProducidos == null) {
            // Escribió algo que no es un número (por ejemplo "12,5,3")
            errores.put(LoteValidador.CAMPO_KILOS, getString(R.string.lote_error_kilos_numero));
        }
        // Código que quedó como el sugerido "L-2026-" (u otro que termina en guion): falta el consecutivo.
        // El backend lo aceptaría, por eso se revisa aquí y no en LoteValidador (que copia las reglas del backend).
        if (!errores.containsKey(LoteValidador.CAMPO_CODIGO)
                && datos.codigoLote != null && datos.codigoLote.endsWith("-")) {
            errores.put(LoteValidador.CAMPO_CODIGO, getString(R.string.lote_error_codigo_incompleto));
        }
        if (!errores.isEmpty()) {
            Map<String, TextInputLayout> campos = camposDelFormulario();
            FormUtil.marcarErrores(errores, campos);
            irAlPrimerError(errores, campos);
            return;
        }
        viewModel.guardar(datos);
    }

    /** Arma el cuerpo de POST api/lotes con lo escrito en pantalla y lo elegido (en el ViewModel). */
    private LoteRequest leerFormulario() {
        LoteRequest datos = new LoteRequest();
        datos.idPila = viewModel.getIdPila();
        String codigo = FormUtil.texto(binding.etCodigo);
        // El código se envía en mayúsculas (Locale.ROOT: igual en cualquier idioma del celular)
        datos.codigoLote = codigo != null ? codigo.toUpperCase(Locale.ROOT) : null;
        datos.fechaProduccion = viewModel.getFechaProduccion();
        datos.kilosProducidos = FormUtil.decimal(binding.etKilos);
        datos.calidad = viewModel.getCalidad();
        datos.estado = viewModel.getEstado();
        datos.observaciones = FormUtil.texto(binding.etObservaciones);
        return datos;
    }

    /** Recibe el resultado del POST: LOADING, SUCCESS o ERROR. */
    private void mostrarResultado(Resource<LoteDto> recurso) {
        if (recurso == null || binding == null) {
            return;
        }
        guardando = recurso.status == Resource.Status.LOADING;
        binding.progresoGuardar.setVisibility(guardando ? View.VISIBLE : View.GONE);
        actualizarBotonGuardar();

        // El SUCCESS o ERROR se atiende una sola vez (no al girar la pantalla)
        if (guardando || !viewModel.esResultadoNuevo(recurso)) {
            return;
        }
        if (recurso.status == Resource.Status.ERROR) {
            mostrarErrorAlGuardar(recurso.error);
        } else {
            volverALaLista(); // SUCCESS (o EMPTY: 201 sin cuerpo)
        }
    }

    /** Muestra el error del POST donde corresponde según su tipo. */
    private void mostrarErrorAlGuardar(@Nullable ApiError error) {
        if (error == null) {
            mostrarMensaje(getString(R.string.lote_error_guardar));
            return;
        }
        ApiError.Tipo tipo = error.getTipo();
        if (tipo == ApiError.Tipo.VALIDACION) {
            // 422: el backend dice qué campo está mal; si no es de ningún campo, se muestra el mensaje
            Map<String, TextInputLayout> campos = camposDelFormulario();
            if (FormUtil.marcarErroresDeCampo(error, campos)) {
                irAlPrimerError(error.getErrores(), campos);
            } else {
                mostrarMensaje(error.getMensaje());
            }
        } else if (tipo == ApiError.Tipo.CONFLICTO) {
            // 409: "Ya existe un lote de abono con ese código"
            binding.tilCodigo.setError(error.getMensaje());
            irAlCampo(binding.tilCodigo);
        } else if (tipo != ApiError.Tipo.NO_AUTORIZADO) {
            // 400 (regla del proceso, por ejemplo el abono supera el residuo de la pila), 403 (sin
            // permiso), sin red o servidor despertando. (Con 401, MainActivity ya lleva al login.)
            mostrarMensaje(error.getMensaje());
        }
    }

    /** Vuelve a la lista con "Lote registrado"; la lista muestra el mensaje y se actualiza. */
    private void volverALaLista() {
        NavController navController = NavHostFragment.findNavController(this);
        NavDestination actual = navController.getCurrentDestination();
        // Solo si esta pantalla sigue siendo la actual (evita volver dos veces)
        if (actual != null && actual.getId() == R.id.loteFormFragment) {
            ResultadoNavegacion.volverConMensaje(this, getString(R.string.lote_guardado));
        }
    }

    /** Guardar se habilita solo si hay pilas aptas y no se está enviando el lote. */
    private void actualizarBotonGuardar() {
        binding.btnGuardar.setEnabled(hayPilasAptas && !guardando);
    }

    // ------------------------------------------------------------------
    // Ayudas
    // ------------------------------------------------------------------

    /** Campo de la API -> su TextInputLayout (para los errores locales y los 422 del backend). */
    private Map<String, TextInputLayout> camposDelFormulario() {
        Map<String, TextInputLayout> campos = new LinkedHashMap<>();
        campos.put(LoteValidador.CAMPO_PILA, binding.tilPila);
        campos.put(LoteValidador.CAMPO_CODIGO, binding.tilCodigo);
        campos.put(LoteValidador.CAMPO_FECHA, binding.tilFecha);
        campos.put(LoteValidador.CAMPO_KILOS, binding.tilKilos);
        campos.put(LoteValidador.CAMPO_CALIDAD, binding.tilCalidad);
        campos.put(LoteValidador.CAMPO_ESTADO, binding.tilEstado);
        campos.put(LoteValidador.CAMPO_OBSERVACIONES, binding.tilObservaciones);
        return campos;
    }

    /**
     * Desplaza el formulario hasta el primer campo con error, de arriba hacia abajo (en pantallas
     * pequeñas puede quedar oculto). Se recorre "campos", que está en el orden del formulario.
     */
    private void irAlPrimerError(Map<String, String> errores, Map<String, TextInputLayout> campos) {
        for (Map.Entry<String, TextInputLayout> campo : campos.entrySet()) {
            if (errores.containsKey(campo.getKey())) {
                irAlCampo(campo.getValue());
                return;
            }
        }
    }

    /** Pide al NestedScrollView que muestre ese campo completo. */
    private static void irAlCampo(@NonNull View campo) {
        campo.requestRectangleOnScreen(new Rect(0, 0, campo.getWidth(), campo.getHeight()), false);
    }

    private void mostrarMensaje(@NonNull String mensaje) {
        Snackbar.make(binding.getRoot(), mensaje, Snackbar.LENGTH_LONG).show();
    }

    private void ocultarTeclado() {
        InputMethodManager teclado =
                (InputMethodManager) requireContext().getSystemService(Context.INPUT_METHOD_SERVICE);
        if (teclado != null) {
            teclado.hideSoftInputFromWindow(binding.getRoot().getWindowToken(), 0);
        }
    }

    /** Año actual según la fecha del celular (sin java.time, que no existe en Android 7). */
    private static int anioActual() {
        return Calendar.getInstance().get(Calendar.YEAR);
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        // Liberar todo lo que apunta a la vista que se destruye
        if (estado != null) {
            estado.liberar();
            estado = null;
        }
        binding = null;
    }
}
