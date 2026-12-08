package com.biocompost.app.ui.common;

import androidx.annotation.NonNull;
import androidx.fragment.app.Fragment;
import androidx.navigation.NavBackStackEntry;
import androidx.navigation.NavController;
import androidx.navigation.fragment.NavHostFragment;

/**
 * Devuelve un mensaje de un formulario a la pantalla anterior (por ejemplo "Recolección registrada").
 *
 * Es la forma que recomienda Navigation: el formulario deja el mensaje en el SavedStateHandle de
 * la pantalla anterior y vuelve atrás; la lista lo recibe, muestra el Snackbar y se actualiza.
 *
 *   Formulario (al guardar):  ResultadoNavegacion.volverConMensaje(this, getString(R.string.x_guardado));
 *   Lista (en onViewCreated): ResultadoNavegacion.alRecibirMensaje(this, mensaje -> { Snackbar...; viewModel.refrescar(); });
 */
public final class ResultadoNavegacion {

    /** Clave del mensaje en el SavedStateHandle. */
    public static final String CLAVE_MENSAJE = "resultado_mensaje";

    private ResultadoNavegacion() {
        // Solo métodos estáticos
    }

    /** Recibe el mensaje que dejó el formulario. */
    public interface AlRecibirMensaje {
        void alRecibir(@NonNull String mensaje);
    }

    /** Deja el mensaje para la pantalla anterior y regresa a ella. */
    public static void volverConMensaje(@NonNull Fragment formulario, @NonNull String mensaje) {
        NavController navController = NavHostFragment.findNavController(formulario);
        NavBackStackEntry anterior = navController.getPreviousBackStackEntry();
        if (anterior != null) {
            anterior.getSavedStateHandle().set(CLAVE_MENSAJE, mensaje);
        }
        navController.popBackStack();
    }

    /**
     * Escucha el mensaje que deja un formulario al volver. Llamar en onViewCreated.
     * El mensaje se borra después de entregarlo, así no se repite al girar la pantalla.
     */
    public static void alRecibirMensaje(@NonNull Fragment pantalla, @NonNull AlRecibirMensaje alRecibir) {
        NavBackStackEntry actual = NavHostFragment.findNavController(pantalla).getCurrentBackStackEntry();
        if (actual == null) {
            return;
        }
        actual.getSavedStateHandle().<String>getLiveData(CLAVE_MENSAJE)
                .observe(pantalla.getViewLifecycleOwner(), mensaje -> {
                    if (mensaje != null) {
                        actual.getSavedStateHandle().remove(CLAVE_MENSAJE);
                        alRecibir.alRecibir(mensaje);
                    }
                });
    }
}
