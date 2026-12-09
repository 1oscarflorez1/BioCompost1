package com.biocompost.app.ui.pilas;

import android.content.Context;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.view.inputmethod.InputMethodManager;
import android.widget.EditText;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;
import androidx.navigation.NavDestination;
import androidx.navigation.fragment.NavHostFragment;

import com.biocompost.app.R;
import com.biocompost.app.auth.SessionManager;
import com.biocompost.app.data.remote.dto.MonitoreoDto;
import com.biocompost.app.data.remote.dto.MonitoreoRequest;
import com.biocompost.app.data.remote.dto.PilaDto;
import com.biocompost.app.databinding.FragmentMonitoreoFormBinding;
import com.biocompost.app.ui.common.ColoresFase;
import com.biocompost.app.ui.common.FormUtil;
import com.biocompost.app.ui.common.ResultadoNavegacion;
import com.biocompost.app.ui.common.RoleUi;
import com.biocompost.app.ui.common.StateViewHelper;
import com.biocompost.app.util.ApiError;
import com.biocompost.app.util.ApiErrorParser;
import com.biocompost.app.util.Formatos;
import com.biocompost.app.util.Resource;
import com.google.android.material.datepicker.MaterialDatePicker;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.snackbar.Snackbar;
import com.google.android.material.textfield.TextInputLayout;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Formulario para registrar una medición de una pila (argumento "idPila"; solo administrador):
 * POST api/monitoreos.
 *
 * Arriba muestra la pila (GET api/pilas/{id}): su código, su fase y desde cuándo se puede medir.
 * Si la pila está FINALIZADA se muestra un aviso y Guardar queda deshabilitado.
 *
 * Pasos al pulsar Guardar:
 *   1. Validación local con MonitoreoValidador (las mismas reglas del backend): el error se
 *      marca en su campo sin esperar al servidor.
 *   2. Si la temperatura o la humedad están fuera del rango recomendado, se pide confirmación
 *      (la medición se puede guardar: queda registrada con una alerta).
 *   3. Se envía. Mientras es LOADING, Guardar se deshabilita y se ve el progreso. El SUCCESS o el
 *      ERROR se atienden una sola vez (patrón esResultadoNuevo de LoginViewModel): con SUCCESS se
 *      vuelve al detalle con "Medición registrada"; con ERROR se marcan los campos (422) o se
 *      muestra un Snackbar (403, 400, sin red...).
 */
public class MonitoreoFormFragment extends Fragment {

    private FragmentMonitoreoFormBinding binding;
    private MonitoreoFormViewModel viewModel;
    /** Estado de la pantalla mientras carga la pila (el formulario depende de ella). */
    private StateViewHelper estado;
    /** Diálogo "fuera del rango recomendado" abierto; se cierra si se destruye la vista (al girar). */
    @Nullable
    private AlertDialog dialogoRango;

    /** Argumento "idPila" (-1 si no llegó). */
    private int idPila;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        binding = FragmentMonitoreoFormBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        viewModel = new ViewModelProvider(this).get(MonitoreoFormViewModel.class);
        idPila = requireArguments().getInt("idPila", -1);

        // Mientras llega la pila se muestra "Cargando…"; si falla, el error con Reintentar
        estado = new StateViewHelper(binding.estado.getRoot(), binding.contenido, viewModel::refrescar);

        // Solo el administrador registra mediciones. El botón del detalle ya está oculto para los
        // demás; si aun así alguien llega aquí, se muestra el aviso (y el backend respondería 403).
        if (!RoleUi.puedeRegistrarMonitoreo(SessionManager.get(requireContext()))) {
            estado.mostrarError(ApiError.deMensaje(ApiError.Tipo.PROHIBIDO,
                    getString(R.string.monitoreo_error_solo_admin)));
            return;
        }
        if (idPila <= 0) {
            // Sin argumento no se sabe a qué pila registrarle la medición
            estado.mostrarError(ApiError.deMensaje(ApiError.Tipo.NO_ENCONTRADO,
                    getString(R.string.monitoreo_sin_pila)));
            return;
        }

        // Fecha: no se escribe; al tocar el campo o el ícono se abre el calendario
        binding.etFecha.setOnClickListener(v -> abrirCalendario());
        binding.tilFecha.setEndIconOnClickListener(v -> abrirCalendario());
        reconectarCalendario();

        binding.btnGuardar.setOnClickListener(v -> intentarGuardar());

        // Pide la pila solo la primera vez (al girar la pantalla el ViewModel ya la tiene)
        viewModel.iniciar(idPila);

        // Observar con el ciclo de vida de la VISTA
        viewModel.getPila().observe(getViewLifecycleOwner(), this::mostrarPila);
        viewModel.getFecha().observe(getViewLifecycleOwner(),
                iso -> binding.etFecha.setText(Formatos.fecha(iso)));
        viewModel.getResultado().observe(getViewLifecycleOwner(), this::mostrarResultado);
    }

    // ------------------------------------------------------------------
    // Cabecera: la pila
    // ------------------------------------------------------------------

    /** Recibe cada estado de la pila: mientras no llegue se muestra cargando o el error con Reintentar. */
    private void mostrarPila(Resource<PilaDto> recurso) {
        if (recurso == null || binding == null) {
            return;
        }
        // renderizar() devuelve true solo en SUCCESS; en los demás casos ya mostró el estado
        if (estado.renderizar(recurso, R.string.pila_vacio_titulo, R.string.pila_vacio_mensaje)) {
            pintarCabecera(recurso.data);
        }
        actualizarBotonGuardar();
    }

    /** Código, fase e inicio de la pila; aviso si está finalizada (solo se llama con SUCCESS). */
    private void pintarCabecera(PilaDto pila) {
        binding.txtCodigo.setText(pila.codigo != null ? pila.codigo : Formatos.SIN_DATO);
        ColoresFase.pintarChip(binding.chipFase, pila.fase);
        binding.txtInicio.setText(PilaAdapter.textoInicio(requireContext(), pila));

        // Debajo de la fecha se recuerda desde cuándo se puede medir (el calendario ya no deja elegir
        // días futuros; una fecha anterior al inicio la detecta MonitoreoValidador)
        binding.tilFecha.setHelperText(pila.fechaInicio != null
                ? getString(R.string.monitoreo_ayuda_fecha, Formatos.fecha(pila.fechaInicio))
                : null);

        // Una pila FINALIZADA ya no recibe mediciones: se avisa y Guardar queda deshabilitado
        binding.avisoFinalizada.setVisibility(
                MonitoreoValidador.admiteMediciones(pila.fase) ? View.GONE : View.VISIBLE);
    }

    /** Guardar se habilita solo con la pila cargada y no finalizada, y sin un guardado en curso. */
    private void actualizarBotonGuardar() {
        PilaDto pila = viewModel.getPilaCargada();
        boolean guardando = viewModel.estaGuardando();
        binding.btnGuardar.setEnabled(pila != null && MonitoreoValidador.admiteMediciones(pila.fase) && !guardando);
        binding.progresoGuardar.setVisibility(guardando ? View.VISIBLE : View.GONE);
    }

    // ------------------------------------------------------------------
    // Fecha
    // ------------------------------------------------------------------

    /** Calendario sin días futuros; propone la fecha ya elegida (por defecto hoy). */
    private void abrirCalendario() {
        FormUtil.elegirFecha(this, R.string.monitoreo_elegir_fecha, viewModel.getFecha().getValue(),
                false, this::alElegirFecha);
    }

    /** Guarda en el ViewModel la fecha elegida ("yyyy-MM-dd"); su observador la muestra como dd/MM/yyyy. */
    private void alElegirFecha(String iso) {
        viewModel.setFecha(iso);
        if (binding != null) {
            binding.tilFecha.setError(null);
        }
    }

    /**
     * Si se giró la pantalla con el calendario abierto, Android lo vuelve a crear pero SIN la acción
     * del botón "Aceptar" (FormUtil la agrega al abrirlo): aquí se conecta de nuevo para no perder la fecha.
     */
    private void reconectarCalendario() {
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

    private void intentarGuardar() {
        PilaDto pila = viewModel.getPilaCargada();
        if (binding == null || !binding.btnGuardar.isEnabled() || pila == null) {
            return; // la pila no ha cargado o ya hay un guardado en curso
        }
        FormUtil.limpiarErrores(binding.tilFecha, binding.tilTemperatura, binding.tilHumedad,
                binding.tilPh, binding.tilObservaciones);
        MonitoreoRequest datos = leerFormulario();

        // 1. Validación local: las mismas reglas del backend
        Map<String, String> errores = MonitoreoValidador.validar(datos, Formatos.hoyIso(), pila.fechaInicio);
        // Un número mal escrito (por ejemplo "12,5,3") llega como null: se aclara el mensaje
        revisarNumero(errores, "temperatura", binding.etTemperatura);
        revisarNumero(errores, "humedad", binding.etHumedad);
        revisarNumero(errores, "ph", binding.etPh);
        if (!errores.isEmpty()) {
            if (FormUtil.marcarErrores(errores, camposDelFormulario())) {
                irAlPrimerError();
            } else {
                // Ningún error es de un campo de la pantalla (por ejemplo id_pila): se muestra el primero
                mostrarMensaje(errores.values().iterator().next());
            }
            return;
        }
        ocultarTeclado();

        // 2. Fuera del rango recomendado: se pide confirmación; si no, se envía de una vez
        if (MonitoreoValidador.fueraDeRango(datos)) {
            confirmarFueraDeRango(datos);
        } else {
            viewModel.guardar(datos);
        }
    }

    /** Arma el cuerpo de POST api/monitoreos con lo que hay en pantalla (los campos vacíos van en null). */
    private MonitoreoRequest leerFormulario() {
        MonitoreoRequest datos = new MonitoreoRequest();
        datos.idPila = idPila;
        datos.fechaMonitoreo = viewModel.getFecha().getValue();
        datos.temperatura = FormUtil.decimal(binding.etTemperatura); // acepta "55,5" o "55.5"
        datos.humedad = FormUtil.decimal(binding.etHumedad);
        datos.ph = FormUtil.decimal(binding.etPh);                   // opcional: null si quedó vacío
        datos.volteo = binding.switchVolteo.isChecked() ? "S" : "N";
        datos.observaciones = FormUtil.texto(binding.etObservaciones);
        return datos;
    }

    /** Si el campo tiene texto pero no es un número, ese es el error que se muestra. */
    private void revisarNumero(Map<String, String> errores, String campo, EditText editText) {
        if (FormUtil.texto(editText) != null && FormUtil.decimal(editText) == null) {
            errores.put(campo, getString(R.string.monitoreo_error_numero));
        }
    }

    /**
     * Medición fuera del rango recomendado: explica qué valor y pregunta si se guarda de todas formas.
     * "Revisar" solo cierra el diálogo para corregir el formulario.
     */
    private void confirmarFueraDeRango(MonitoreoRequest datos) {
        if (dialogoRango != null && dialogoRango.isShowing()) {
            return; // ya está abierto (doble toque en Guardar): no se abre un segundo diálogo
        }
        Context contexto = requireContext();
        StringBuilder mensaje = new StringBuilder();
        if (MonitoreoValidador.temperaturaAlta(datos.temperatura)) {
            mensaje.append(getString(R.string.monitoreo_rango_temperatura_alta,
                    MonitoreoAdapter.textoTemperatura(contexto, datos.temperatura),
                    MonitoreoAdapter.textoTemperatura(contexto, (double) MonitoreoValidador.TEMPERATURA_RECOMENDADA_MAXIMA)))
                    .append('\n');
        }
        if (MonitoreoValidador.humedadBaja(datos.humedad)) {
            mensaje.append(getString(R.string.monitoreo_rango_humedad_baja,
                    MonitoreoAdapter.textoHumedad(contexto, datos.humedad),
                    MonitoreoAdapter.textoHumedad(contexto, (double) MonitoreoValidador.HUMEDAD_RECOMENDADA_MINIMA)))
                    .append('\n');
        }
        if (MonitoreoValidador.humedadAlta(datos.humedad)) {
            mensaje.append(getString(R.string.monitoreo_rango_humedad_alta,
                    MonitoreoAdapter.textoHumedad(contexto, datos.humedad),
                    MonitoreoAdapter.textoHumedad(contexto, (double) MonitoreoValidador.HUMEDAD_RECOMENDADA_MAXIMA)))
                    .append('\n');
        }
        mensaje.append('\n').append(getString(R.string.monitoreo_rango_pregunta));

        dialogoRango = new MaterialAlertDialogBuilder(contexto)
                .setTitle(R.string.monitoreo_rango_titulo)
                .setMessage(mensaje.toString())
                .setPositiveButton(R.string.monitoreo_rango_guardar, (dialogo, boton) -> {
                    if (!viewModel.estaGuardando()) {
                        viewModel.guardar(datos); // evita un segundo POST si ya se está guardando
                    }
                })
                .setNegativeButton(R.string.monitoreo_rango_revisar, null)
                .show();
    }

    /** Recibe cada estado del guardado: LOADING, SUCCESS (o EMPTY) y ERROR. */
    private void mostrarResultado(Resource<MonitoreoDto> recurso) {
        if (recurso == null || binding == null) {
            return;
        }
        // Mientras es LOADING: Guardar deshabilitado y progreso visible
        actualizarBotonGuardar();

        // El SUCCESS o ERROR se atiende una sola vez (no al girar la pantalla)
        if (recurso.status == Resource.Status.LOADING || !viewModel.esResultadoNuevo(recurso)) {
            return;
        }
        if (recurso.status == Resource.Status.ERROR) {
            mostrarErrorAlGuardar(recurso.error);
        } else {
            // SUCCESS (201 con la medición) o EMPTY (201 sin cuerpo): la medición quedó registrada
            binding.btnGuardar.setEnabled(false); // evita un segundo envío mientras se cierra la pantalla
            volverAlDetalle();
        }
    }

    /** Vuelve al detalle de la pila con "Medición registrada" (el detalle muestra el Snackbar y se actualiza). */
    private void volverAlDetalle() {
        NavDestination actual = NavHostFragment.findNavController(this).getCurrentDestination();
        // Solo si esta pantalla sigue siendo la actual (evita volver dos veces)
        if (actual != null && actual.getId() == R.id.monitoreoFormFragment) {
            ResultadoNavegacion.volverConMensaje(this, getString(R.string.monitoreo_guardado));
        }
    }

    /**
     * Error al guardar:
     *   - 422: el backend indica qué campo está mal y se marca en el formulario.
     *   - 403: solo el administrador registra mediciones (el rol pudo cambiar después de iniciar sesión).
     *   - 401: no se hace nada aquí: MainActivity ya lleva al login con "Tu sesión expiró".
     *   - 400 (pila finalizada, fecha anterior al inicio...), sin red, servidor despertando: Snackbar.
     */
    private void mostrarErrorAlGuardar(@Nullable ApiError error) {
        if (error == null) {
            mostrarMensaje(getString(R.string.monitoreo_error_generico));
            return;
        }
        ApiError.Tipo tipo = error.getTipo();
        if (tipo == ApiError.Tipo.VALIDACION) {
            // 422: cada error viene con su campo ("temperatura" -> "Debe ser menor o igual a 90")
            Map<String, TextInputLayout> campos = camposDelFormulario();
            boolean marcoAlguno = FormUtil.marcarErroresDeCampo(error, campos);
            if (marcoAlguno) {
                irAlPrimerError();
            }
            // id_pila y volteo no tienen un cuadro de texto donde marcarse (la pila viene fija y el
            // volteo es un interruptor): si llegó un error de esos, o no se marcó ninguno, se muestra el detalle
            if (!marcoAlguno || !campos.keySet().containsAll(error.getErrores().keySet())) {
                mostrarMensaje(error.getMensaje());
            }
        } else if (tipo == ApiError.Tipo.PROHIBIDO) {
            mostrarMensaje(mensajeProhibido(error));
        } else if (tipo != ApiError.Tipo.NO_AUTORIZADO) {
            mostrarMensaje(error.getMensaje());
        }
    }

    /**
     * Texto del 403: el "detail" que envía el backend o, si no lo envió, la regla de esta pantalla.
     * Cuando falta "detail", ApiErrorParser deja su mensaje genérico del 403: por eso se compara con ese.
     */
    private String mensajeProhibido(@NonNull ApiError error) {
        String mensajeGenerico = ApiErrorParser.desdeCuerpo(403, null).getMensaje();
        if (mensajeGenerico.equals(error.getMensaje())) {
            return getString(R.string.monitoreo_error_solo_admin);
        }
        return error.getMensaje();
    }

    /** Desplaza el formulario hasta el primer campo en rojo (puede haber quedado fuera de la pantalla). */
    private void irAlPrimerError() {
        for (TextInputLayout campo : camposDelFormulario().values()) {
            if (campo.getError() != null) {
                binding.contenido.smoothScrollTo(0, campo.getTop());
                return;
            }
        }
    }

    /**
     * Nombre del campo en la API (snake_case) -> su TextInputLayout, en el orden de la pantalla.
     * Lo usan los errores locales (marcarErrores) y los 422 del backend (marcarErroresDeCampo).
     */
    private Map<String, TextInputLayout> camposDelFormulario() {
        Map<String, TextInputLayout> campos = new LinkedHashMap<>();
        campos.put("fecha_monitoreo", binding.tilFecha);
        campos.put("temperatura", binding.tilTemperatura);
        campos.put("humedad", binding.tilHumedad);
        campos.put("ph", binding.tilPh);
        campos.put("observaciones", binding.tilObservaciones);
        return campos;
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

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        if (dialogoRango != null) {
            dialogoRango.dismiss(); // evita que el diálogo quede "huérfano" al girar la pantalla
            dialogoRango = null;
        }
        // Liberar todo lo que apunta a la vista que se destruye
        if (estado != null) {
            estado.liberar();
            estado = null;
        }
        binding = null;
    }
}
