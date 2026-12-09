package com.biocompost.app.ui.common;

import android.os.Handler;
import android.os.Looper;
import android.view.View;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.annotation.StringRes;

import com.biocompost.app.R;
import com.biocompost.app.util.ApiError;
import com.biocompost.app.util.Resource;

/**
 * Controla la vista de estado compartida (res/layout/view_state.xml): cargando, vacío y error.
 * Mientras se muestra un estado, el contenido de la pantalla se oculta, y al revés.
 *
 * Uso en un fragment:
 * <pre>
 * // onViewCreated
 * helper = new StateViewHelper(binding.estado.getRoot(), binding.contenido, viewModel::refrescar);
 * viewModel.datos.observe(getViewLifecycleOwner(), recurso -> {
 *     if (helper.renderizar(recurso, R.string.pila_vacio_titulo, R.string.pila_vacio_mensaje)) {
 *         pintar(recurso.data);
 *     }
 * });
 *
 * // onDestroyView
 * helper.liberar();
 * binding = null;
 * </pre>
 */
public class StateViewHelper {

    /** Si la carga dura más que esto, se avisa que el servidor (Render, plan gratis) puede estar despertando. */
    private static final long ESPERA_AVISO_DESPERTANDO_MS = 5_000L;

    private final View raizEstado;
    private final View contenido;
    private final Runnable alReintentar;

    private final View progreso;
    private final ImageView icono;
    private final TextView titulo;
    private final TextView mensaje;
    private final View boton;

    private final Handler manejador = new Handler(Looper.getMainLooper());
    private final Runnable avisoDespertando;

    /** true mientras se muestra "Cargando…" (evita reiniciar el contador de 5 s). */
    private boolean cargando = false;

    /**
     * @param raizEstado   la raíz del include de view_state (binding.estado.getRoot())
     * @param contenido    la vista con los datos de la pantalla (se oculta mientras hay un estado)
     * @param alReintentar acción del botón "Reintentar"; puede ser null si la pantalla no la necesita
     */
    public StateViewHelper(View raizEstado, View contenido, Runnable alReintentar) {
        this.raizEstado = raizEstado;
        this.contenido = contenido;
        this.alReintentar = alReintentar;

        progreso = raizEstado.findViewById(R.id.estado_progreso);
        icono = raizEstado.findViewById(R.id.estado_icono);
        titulo = raizEstado.findViewById(R.id.estado_titulo);
        mensaje = raizEstado.findViewById(R.id.estado_mensaje);
        boton = raizEstado.findViewById(R.id.estado_boton);

        avisoDespertando = () -> {
            if (cargando) {
                mensaje.setText(R.string.estado_despertando);
            }
        };

        boton.setOnClickListener(v -> {
            if (this.alReintentar != null) {
                this.alReintentar.run();
            }
        });
    }

    /**
     * Pinta el estado según el recurso. Devuelve true SOLO en SUCCESS: en ese caso el fragment
     * debe mostrar recurso.data. LOADING muestra cargando, EMPTY el mensaje de vacío y ERROR el error.
     */
    public <T> boolean renderizar(Resource<T> recurso, @StringRes int vacioTitulo, @StringRes int vacioMensaje) {
        if (recurso == null) {
            return false;
        }
        switch (recurso.status) {
            case LOADING:
                mostrarCargando();
                return false;
            case EMPTY:
                mostrarVacio(vacioTitulo, vacioMensaje);
                return false;
            case ERROR:
                mostrarError(recurso.error);
                return false;
            case SUCCESS:
            default:
                mostrarContenido();
                return true;
        }
    }

    /** Muestra el indicador de progreso con "Cargando…"; a los 5 s cambia a "Despertando el servidor…". */
    public void mostrarCargando() {
        if (cargando) {
            return; // ya se está mostrando: no se reinicia el contador
        }
        cargando = true;
        mostrarSoloEstado();

        progreso.setVisibility(View.VISIBLE);
        icono.setVisibility(View.GONE);
        titulo.setVisibility(View.GONE);
        mensaje.setVisibility(View.VISIBLE);
        mensaje.setText(R.string.estado_cargando);
        boton.setVisibility(View.GONE);

        manejador.postDelayed(avisoDespertando, ESPERA_AVISO_DESPERTANDO_MS);
    }

    /** Oculta la vista de estado y muestra el contenido de la pantalla. */
    public void mostrarContenido() {
        detenerCarga();
        raizEstado.setVisibility(View.GONE);
        if (contenido != null) {
            contenido.setVisibility(View.VISIBLE);
        }
    }

    /** Muestra el ícono de lista vacía con el título y el mensaje indicados. */
    public void mostrarVacio(@StringRes int tituloVacio, @StringRes int mensajeVacio) {
        detenerCarga();
        mostrarSoloEstado();

        progreso.setVisibility(View.GONE);
        icono.setVisibility(View.VISIBLE);
        icono.setImageResource(R.drawable.ic_vacio);
        titulo.setVisibility(View.VISIBLE);
        titulo.setText(tituloVacio);
        mensaje.setVisibility(View.VISIBLE);
        mensaje.setText(mensajeVacio);
        boton.setVisibility(View.GONE);
    }

    /**
     * Muestra el error: ícono (sin red / error), título según el tipo y el mensaje del backend.
     * El botón "Reintentar" aparece solo si hay acción de reintento y el error es reintentable.
     */
    public void mostrarError(ApiError error) {
        if (error == null) {
            error = ApiError.deMensaje(ApiError.Tipo.DESCONOCIDO, null);
        }
        detenerCarga();
        mostrarSoloEstado();

        progreso.setVisibility(View.GONE);
        icono.setVisibility(View.VISIBLE);
        icono.setImageResource(error.getTipo() == ApiError.Tipo.SIN_RED ? R.drawable.ic_sin_red : R.drawable.ic_error);
        titulo.setVisibility(View.VISIBLE);
        titulo.setText(tituloDelError(error.getTipo()));
        mensaje.setVisibility(View.VISIBLE);
        mensaje.setText(error.getMensaje());

        boolean puedeReintentar = alReintentar != null && error.esReintentable();
        boton.setVisibility(puedeReintentar ? View.VISIBLE : View.GONE);
    }

    /** Cancela el aviso pendiente de "Despertando el servidor…". Llamar en onDestroyView. */
    public void liberar() {
        detenerCarga();
    }

    // ------------------------------------------------------------------
    // Ayudas privadas
    // ------------------------------------------------------------------

    private void detenerCarga() {
        cargando = false;
        manejador.removeCallbacks(avisoDespertando);
    }

    private void mostrarSoloEstado() {
        raizEstado.setVisibility(View.VISIBLE);
        if (contenido != null) {
            contenido.setVisibility(View.GONE);
        }
    }

    @StringRes
    private static int tituloDelError(ApiError.Tipo tipo) {
        switch (tipo) {
            case SIN_RED:
                return R.string.estado_sin_red_titulo;
            case SERVIDOR_DORMIDO:
                return R.string.error_servidor_dormido_titulo;
            case NO_AUTORIZADO:
                return R.string.error_sesion_titulo;
            case PROHIBIDO:
                return R.string.error_prohibido_titulo;
            case NO_ENCONTRADO:
                return R.string.error_no_encontrado_titulo;
            case CONFLICTO:
                return R.string.error_conflicto_titulo;
            case VALIDACION:
                return R.string.error_validacion_titulo;
            case REGLA_NEGOCIO:
                return R.string.error_regla_negocio_titulo;
            case BD_NO_DISPONIBLE:
                return R.string.error_bd_titulo;
            default:
                return R.string.estado_error_titulo;
        }
    }
}
