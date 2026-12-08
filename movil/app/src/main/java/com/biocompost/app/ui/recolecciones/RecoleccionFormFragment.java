package com.biocompost.app.ui.recolecciones;

import android.content.Context;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.view.inputmethod.InputMethodManager;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.ActionBar;
import androidx.appcompat.app.AppCompatActivity;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;

import com.biocompost.app.R;
import com.biocompost.app.data.remote.dto.PilaDto;
import com.biocompost.app.data.remote.dto.ProveedorDto;
import com.biocompost.app.data.remote.dto.RecoleccionDto;
import com.biocompost.app.data.remote.dto.RecoleccionRequest;
import com.biocompost.app.databinding.FragmentRecoleccionFormBinding;
import com.biocompost.app.ui.common.FormUtil;
import com.biocompost.app.ui.common.ResultadoNavegacion;
import com.biocompost.app.ui.common.StateViewHelper;
import com.biocompost.app.ui.lotes.LoteValidador;
import com.biocompost.app.util.ApiError;
import com.biocompost.app.util.Formatos;
import com.biocompost.app.util.Resource;
import com.google.android.material.datepicker.MaterialDatePicker;
import com.google.android.material.snackbar.Snackbar;
import com.google.android.material.textfield.TextInputLayout;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Formulario para registrar (argumento "idRecoleccion" = -1) o editar (idRecoleccion > 0) una
 * recolección: POST api/recolecciones o PUT api/recolecciones/{id}.
 *
 * Pasos:
 *   1. Carga los proveedores activos, las pilas activas y, al editar, la recolección. Mientras tanto
 *      StateViewHelper muestra "Cargando…" (o el error con Reintentar) y Guardar está deshabilitado.
 *   2. Lo elegido en los desplegables y la fecha se guarda en el ViewModel (sobrevive al girar);
 *      el peso y las observaciones los conservan sus propios campos de texto.
 *   3. Al guardar, RecoleccionValidador revisa las mismas reglas del backend; si todo está bien se envía.
 *   4. El resultado se atiende UNA sola vez (esResultadoNuevo, como en el login): si se guardó, vuelve
 *      a la lista con un mensaje (ResultadoNavegacion); si no, marca los campos o muestra un Snackbar.
 */
public class RecoleccionFormFragment extends Fragment {

    private FragmentRecoleccionFormBinding binding;
    private RecoleccionFormViewModel viewModel;
    private StateViewHelper estado;

    /** Opciones de los desplegables en el orden en que se muestran: la posición tocada dice cuál se eligió. */
    private final List<ProveedorDto> opcionesProveedor = new ArrayList<>();
    /** Pilas del desplegable. La posición 0 es "Sin pila" (null). */
    private final List<PilaDto> opcionesPila = new ArrayList<>();

    /** true cuando ya llegaron proveedores, pilas y (al editar) la recolección. */
    private boolean datosListos = false;
    /** true mientras se envía el POST o el PUT. */
    private boolean guardando = false;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        binding = FragmentRecoleccionFormBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);

        // ViewModel: recibe el argumento solo la primera vez (al girar la pantalla ya está iniciado)
        viewModel = new ViewModelProvider(this).get(RecoleccionFormViewModel.class);
        viewModel.iniciar(leerIdRecoleccion());

        if (viewModel.esEdicion()) {
            ponerTituloDeEdicion();
            binding.btnGuardar.setText(R.string.recoleccion_guardar_cambios);
        }

        // Estados de la carga: "Cargando…", no hay proveedores o error con Reintentar
        estado = new StateViewHelper(binding.estado.getRoot(), binding.contenido, viewModel::recargar);

        configurarCampos();
        reconectarSelectorFecha();
        binding.btnGuardar.setOnClickListener(v -> intentarGuardar());

        // Observar con el ciclo de vida de la VISTA
        viewModel.getDatos().observe(getViewLifecycleOwner(), this::mostrarDatos);
        viewModel.getResultadoGuardar().observe(getViewLifecycleOwner(), this::mostrarResultadoGuardar);
    }

    /** Argumento "idRecoleccion" (nav_graph.xml): -1 = nueva; otro valor = editar esa recolección. */
    private int leerIdRecoleccion() {
        Bundle args = getArguments();
        return args != null
                ? args.getInt("idRecoleccion", RecoleccionFormViewModel.SIN_ID)
                : RecoleccionFormViewModel.SIN_ID;
    }

    /** Al editar, la barra superior dice "Editar recolección" (nav_graph.xml trae "Nueva recolección"). */
    private void ponerTituloDeEdicion() {
        ActionBar barra = ((AppCompatActivity) requireActivity()).getSupportActionBar();
        if (barra != null) {
            barra.setTitle(R.string.recoleccion_titulo_editar);
        }
    }

    /** Listas fijas, qué hacer al elegir en cada desplegable y el calendario de la fecha. */
    private void configurarCampos() {
        // Tipo de residuo y clasificación son listas fijas ("ESTIERCOL" se muestra "Estiércol")
        FormUtil.opcionesDesplegable(binding.campoTipoResiduo, etiquetas(RecoleccionValidador.TIPOS_RESIDUO));
        FormUtil.opcionesDesplegable(binding.campoClasificacion, etiquetas(RecoleccionValidador.CLASIFICACIONES));

        binding.campoProveedor.setOnItemClickListener((lista, fila, posicion, id) -> alElegirProveedor(posicion));
        binding.campoPila.setOnItemClickListener((lista, fila, posicion, id) -> alElegirPila(posicion));
        binding.campoTipoResiduo.setOnItemClickListener((lista, fila, posicion, id) -> alElegirTipoResiduo(posicion));
        binding.campoClasificacion.setOnItemClickListener(
                (lista, fila, posicion, id) -> alElegirClasificacion(posicion));

        // Fecha: tocar el campo o el ícono del calendario abre el selector
        binding.etFecha.setOnClickListener(v -> abrirCalendario());
        binding.tilFecha.setEndIconOnClickListener(v -> abrirCalendario());
    }

    // ------------------------------------------------------------------
    // Carga de los datos del formulario
    // ------------------------------------------------------------------

    /** Recibe el estado de la carga: LOADING, SUCCESS, EMPTY (no hay proveedores activos) o ERROR. */
    private void mostrarDatos(Resource<RecoleccionFormViewModel.DatosFormulario> recurso) {
        if (recurso == null || binding == null) {
            return;
        }
        datosListos = recurso.status == Resource.Status.SUCCESS;
        actualizarBotonGuardar();
        // renderizar() devuelve true solo en SUCCESS; en los demás casos ya mostró el estado
        if (estado.renderizar(recurso, R.string.recoleccion_sin_proveedores_titulo,
                R.string.recoleccion_sin_proveedores_mensaje)) {
            pintar(recurso.data);
        }
    }

    /** Llena los desplegables y muestra lo elegido (solo se llama con SUCCESS). */
    private void pintar(RecoleccionFormViewModel.DatosFormulario datos) {
        // Al editar, la PRIMERA vez se copian al formulario los datos de la recolección.
        // Después ya no (al girar, el peso y las observaciones que escribió el usuario se conservan).
        RecoleccionDto actual = datos.recoleccion;
        if (actual != null && !viewModel.yaSePrecargo()) {
            viewModel.precargar(actual);
            FormUtil.ponerDecimal(binding.etPeso, actual.pesoKg);
            binding.etObservaciones.setText(actual.observaciones);
        }

        // Proveedores: "Galería Alameda (Cali)"
        opcionesProveedor.clear();
        opcionesProveedor.addAll(datos.proveedores);
        List<String> etiquetasProveedor = new ArrayList<>();
        for (ProveedorDto proveedor : opcionesProveedor) {
            etiquetasProveedor.add(etiquetaProveedor(proveedor));
        }
        FormUtil.opcionesDesplegable(binding.campoProveedor, etiquetasProveedor);

        // Pilas: la primera opción es "Sin pila" y después "PILA-003 · Termofílica"
        opcionesPila.clear();
        opcionesPila.add(null);
        opcionesPila.addAll(datos.pilas);
        List<String> etiquetasPila = new ArrayList<>();
        for (PilaDto pila : opcionesPila) {
            etiquetasPila.add(etiquetaPila(pila));
        }
        FormUtil.opcionesDesplegable(binding.campoPila, etiquetasPila);

        mostrarSeleccion();
    }

    /** Pone en cada campo lo que guarda el ViewModel (también después de girar la pantalla). */
    private void mostrarSeleccion() {
        // Si lo elegido ya no está entre las opciones, se borra para que el usuario lo elija de nuevo
        ProveedorDto proveedor = buscarProveedor(viewModel.getIdProveedor());
        if (proveedor == null) {
            viewModel.setIdProveedor(null);
        }
        PilaDto pila = buscarPila(viewModel.getIdPila());
        if (pila == null) {
            viewModel.setIdPila(null);
        }
        FormUtil.ponerTextoDesplegable(binding.campoProveedor, proveedor != null ? etiquetaProveedor(proveedor) : null);
        FormUtil.ponerTextoDesplegable(binding.campoPila, etiquetaPila(pila));
        String tipo = viewModel.getTipoResiduo();
        FormUtil.ponerTextoDesplegable(binding.campoTipoResiduo, tipo != null ? Formatos.etiqueta(tipo) : null);
        FormUtil.ponerTextoDesplegable(binding.campoClasificacion, Formatos.etiqueta(viewModel.getClasificacion()));
        binding.etFecha.setText(Formatos.fecha(viewModel.getFechaIso()));
        aplicarReglasDeClasificacion();
    }

    /**
     * Reglas que dependen de la clasificación (las mismas del backend):
     *   - RECHAZADO: no ingresa a ninguna pila (Pila queda en "Sin pila" y deshabilitada).
     *   - CONDICIONADO o RECHAZADO: las observaciones son obligatorias (el motivo).
     */
    private void aplicarReglasDeClasificacion() {
        String clasificacion = viewModel.getClasificacion();
        boolean rechazado = RecoleccionValidador.RECHAZADO.equals(clasificacion);
        binding.tilPila.setEnabled(!rechazado);
        binding.tilPila.setHelperText(getString(rechazado
                ? R.string.recoleccion_ayuda_pila_rechazado
                : R.string.recoleccion_ayuda_pila));
        if (rechazado) {
            FormUtil.ponerTextoDesplegable(binding.campoPila, etiquetaPila(null)); // "Sin pila"
        }
        boolean motivoObligatorio = !RecoleccionValidador.APTO.equals(clasificacion);
        binding.tilObservaciones.setHint(getString(motivoObligatorio
                ? R.string.recoleccion_campo_motivo
                : R.string.recoleccion_campo_observaciones));
    }

    // ------------------------------------------------------------------
    // Lo que elige el usuario
    // ------------------------------------------------------------------

    /** Eligió un proveedor. Si aún no eligió el tipo de residuo, se propone el que entrega ese proveedor. */
    private void alElegirProveedor(int posicion) {
        if (posicion < 0 || posicion >= opcionesProveedor.size()) {
            return;
        }
        ProveedorDto proveedor = opcionesProveedor.get(posicion);
        viewModel.setIdProveedor(proveedor.idProveedor);
        binding.tilProveedor.setError(null);

        if (viewModel.getTipoResiduo() == null && RecoleccionValidador.TIPOS_RESIDUO.contains(proveedor.tipoResiduo)) {
            viewModel.setTipoResiduo(proveedor.tipoResiduo);
            FormUtil.ponerTextoDesplegable(binding.campoTipoResiduo, Formatos.etiqueta(proveedor.tipoResiduo));
            binding.tilTipoResiduo.setError(null);
        }
    }

    private void alElegirPila(int posicion) {
        if (posicion < 0 || posicion >= opcionesPila.size()) {
            return;
        }
        PilaDto pila = opcionesPila.get(posicion); // null = "Sin pila"
        viewModel.setIdPila(pila != null ? pila.idPila : null);
        binding.tilPila.setError(null);
    }

    private void alElegirTipoResiduo(int posicion) {
        if (posicion < 0 || posicion >= RecoleccionValidador.TIPOS_RESIDUO.size()) {
            return;
        }
        viewModel.setTipoResiduo(RecoleccionValidador.TIPOS_RESIDUO.get(posicion));
        binding.tilTipoResiduo.setError(null);
    }

    /** Cambió la clasificación: se aplican sus reglas y se limpian los errores que dependen de ella. */
    private void alElegirClasificacion(int posicion) {
        if (posicion < 0 || posicion >= RecoleccionValidador.CLASIFICACIONES.size()) {
            return;
        }
        viewModel.setClasificacion(RecoleccionValidador.CLASIFICACIONES.get(posicion)); // RECHAZADO quita la pila
        FormUtil.limpiarErrores(binding.tilClasificacion, binding.tilObservaciones, binding.tilPila);
        aplicarReglasDeClasificacion();
    }

    /** Abre el calendario con la fecha elegida. No deja elegir días futuros (el backend los rechaza). */
    private void abrirCalendario() {
        FormUtil.elegirFecha(this, R.string.recoleccion_campo_fecha, viewModel.getFechaIso(), false,
                this::alElegirFecha);
    }

    /** Guarda en el ViewModel la fecha elegida ("yyyy-MM-dd") y la muestra como dd/MM/yyyy. */
    private void alElegirFecha(String iso) {
        viewModel.setFechaIso(iso);
        if (binding != null) {
            binding.etFecha.setText(Formatos.fecha(iso));
            binding.tilFecha.setError(null);
        }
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

    /** Valida el formulario con las reglas del backend y, si está bien, lo envía. */
    private void intentarGuardar() {
        if (binding == null || !binding.btnGuardar.isEnabled()) {
            return; // todavía cargan los datos o ya se está guardando
        }
        limpiarErrores();
        RecoleccionRequest cuerpo = leerFormulario();

        // 1. Validación local: las mismas reglas del backend (RecoleccionEntrada)
        Map<String, String> errores = new LinkedHashMap<>(RecoleccionValidador.validar(cuerpo, Formatos.hoyIso()));
        // Errores de lo escrito en el peso que el validador no puede ver (él recibe el número ya leído)
        String textoPeso = FormUtil.texto(binding.etPeso);
        if (LoteValidador.pareceConPuntosDeMiles(textoPeso)) {
            // "1.250" se leería como 1,25 kg: se pide escribirlo sin puntos de miles (misma regla del lote)
            errores.put("peso_kg", getString(R.string.recoleccion_error_peso_miles));
        } else if (cuerpo.pesoKg == null && textoPeso != null) {
            // Escribió algo que no es un número (por ejemplo "1.250,5")
            errores.put("peso_kg", getString(R.string.recoleccion_error_peso_numero));
        }
        if (!errores.isEmpty()) {
            FormUtil.marcarErrores(errores, camposDelFormulario());
            irAlPrimerError();
            return;
        }

        // 2. Todo bien: POST (nueva) o PUT (edición)
        ocultarTeclado();
        viewModel.guardar(cuerpo);
    }

    /** Arma el cuerpo de la petición con lo que guarda el ViewModel y lo escrito en pantalla. */
    private RecoleccionRequest leerFormulario() {
        RecoleccionRequest cuerpo = new RecoleccionRequest();
        cuerpo.idProveedor = viewModel.getIdProveedor();
        cuerpo.idPila = viewModel.getIdPila(); // null = sin pila (Gson no lo envía y el backend deja null)
        cuerpo.fechaRecoleccion = viewModel.getFechaIso();
        cuerpo.pesoKg = FormUtil.decimal(binding.etPeso); // acepta "320,5" o "320.5"; null si no es número
        cuerpo.tipoResiduo = viewModel.getTipoResiduo();
        cuerpo.clasificacion = viewModel.getClasificacion();
        cuerpo.observaciones = FormUtil.texto(binding.etObservaciones); // null si quedó vacío
        return cuerpo;
    }

    /** Recibe el resultado del POST / PUT: LOADING deshabilita Guardar; SUCCESS o ERROR se atienden una vez. */
    private void mostrarResultadoGuardar(Resource<RecoleccionDto> recurso) {
        if (recurso == null || binding == null) {
            return;
        }
        guardando = recurso.status == Resource.Status.LOADING;
        actualizarBotonGuardar();

        // El SUCCESS o ERROR se atiende una sola vez (no al girar la pantalla)
        if (guardando || !viewModel.esResultadoNuevo(recurso)) {
            return;
        }
        if (recurso.status == Resource.Status.ERROR) {
            mostrarErrorAlGuardar(recurso.error);
        } else {
            // SUCCESS (o EMPTY, si respondió sin cuerpo): se guardó. La lista muestra el mensaje y se recarga.
            binding.btnGuardar.setEnabled(false); // evita un segundo envío mientras se cierra la pantalla
            int mensaje = viewModel.esEdicion() ? R.string.recoleccion_actualizada : R.string.recoleccion_registrada;
            ResultadoNavegacion.volverConMensaje(this, getString(mensaje));
        }
    }

    /**
     * Error al guardar:
     *   - 422: el backend dice qué campo está mal y se marca en rojo, como la validación local.
     *     Las reglas entre campos llegan con el campo "general" y se muestran en un Snackbar.
     *   - 400, 403, 404, 409, sin red...: Snackbar con el mensaje (ya viene en español).
     */
    private void mostrarErrorAlGuardar(@Nullable ApiError error) {
        if (error == null) {
            Snackbar.make(binding.getRoot(), R.string.recoleccion_error_guardar, Snackbar.LENGTH_LONG).show();
            return;
        }
        boolean marcoAlguno = FormUtil.marcarErroresDeCampo(error, camposDelFormulario());
        String errorGeneral = error.getErrorDeCampo("general");
        if (errorGeneral != null) {
            Snackbar.make(binding.getRoot(), errorGeneral, Snackbar.LENGTH_LONG).show();
        } else if (!marcoAlguno) {
            Snackbar.make(binding.getRoot(), error.getMensaje(), Snackbar.LENGTH_LONG).show();
        }
        if (marcoAlguno) {
            irAlPrimerError();
        }
    }

    /** Guardar solo se puede usar cuando ya cargaron los datos y no hay otro envío en curso. */
    private void actualizarBotonGuardar() {
        binding.btnGuardar.setEnabled(datosListos && !guardando);
        binding.progresoGuardar.setVisibility(guardando ? View.VISIBLE : View.GONE);
    }

    /**
     * Nombre del campo en la API -> su TextInputLayout, en el orden en que aparecen en pantalla.
     * Lo usan los errores locales (marcarErrores) y los 422 del backend (marcarErroresDeCampo).
     */
    private Map<String, TextInputLayout> camposDelFormulario() {
        Map<String, TextInputLayout> campos = new LinkedHashMap<>();
        campos.put("id_proveedor", binding.tilProveedor);
        campos.put("fecha_recoleccion", binding.tilFecha);
        campos.put("peso_kg", binding.tilPeso);
        campos.put("tipo_residuo", binding.tilTipoResiduo);
        campos.put("clasificacion", binding.tilClasificacion);
        campos.put("id_pila", binding.tilPila);
        campos.put("observaciones", binding.tilObservaciones);
        return campos;
    }

    private void limpiarErrores() {
        FormUtil.limpiarErrores(binding.tilProveedor, binding.tilFecha, binding.tilPeso, binding.tilTipoResiduo,
                binding.tilClasificacion, binding.tilPila, binding.tilObservaciones);
    }

    /** Desplaza el formulario hasta el primer campo en rojo (en un celular pequeño puede quedar fuera de la vista). */
    private void irAlPrimerError() {
        for (TextInputLayout campo : camposDelFormulario().values()) {
            if (campo.getError() != null) {
                binding.contenido.smoothScrollTo(0, campo.getTop());
                return;
            }
        }
    }

    // ------------------------------------------------------------------
    // Ayudas
    // ------------------------------------------------------------------

    /** Códigos de la base de datos -> texto legible ("ESTIERCOL" -> "Estiércol"). */
    private static List<String> etiquetas(List<String> codigos) {
        List<String> textos = new ArrayList<>();
        for (String codigo : codigos) {
            textos.add(Formatos.etiqueta(codigo));
        }
        return textos;
    }

    /** "Galería Alameda (Cali)". Si el proveedor está inactivo (solo pasa al editar) se aclara. */
    private String etiquetaProveedor(@NonNull ProveedorDto proveedor) {
        String nombre = proveedor.nombre != null ? proveedor.nombre : Formatos.SIN_DATO;
        String etiqueta = proveedor.municipio != null
                ? getString(R.string.recoleccion_opcion_proveedor, nombre, proveedor.municipio)
                : nombre;
        return "N".equals(proveedor.activo)
                ? getString(R.string.recoleccion_opcion_proveedor_inactivo, etiqueta)
                : etiqueta;
    }

    /** "PILA-003 · Termofílica", o "Sin pila" para la primera opción (null). */
    private String etiquetaPila(@Nullable PilaDto pila) {
        if (pila == null) {
            return getString(R.string.recoleccion_sin_pila);
        }
        String codigo = pila.codigo != null ? pila.codigo : Formatos.SIN_DATO;
        return pila.fase != null
                ? getString(R.string.recoleccion_opcion_pila, codigo, Formatos.etiquetaFase(pila.fase))
                : codigo;
    }

    @Nullable
    private ProveedorDto buscarProveedor(@Nullable Integer idProveedor) {
        if (idProveedor == null) {
            return null;
        }
        for (ProveedorDto proveedor : opcionesProveedor) {
            if (idProveedor.equals(proveedor.idProveedor)) {
                return proveedor;
            }
        }
        return null;
    }

    @Nullable
    private PilaDto buscarPila(@Nullable Integer idPila) {
        if (idPila == null) {
            return null;
        }
        for (PilaDto pila : opcionesPila) {
            if (pila != null && idPila.equals(pila.idPila)) {
                return pila;
            }
        }
        return null;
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
        // Liberar todo lo que apunta a la vista que se destruye
        if (estado != null) {
            estado.liberar();
            estado = null;
        }
        binding = null;
    }
}
