package com.biocompost.app.util;

/**
 * Envoltura para datos de LiveData que deben usarse UNA sola vez (navegar, mostrar un Snackbar...).
 *
 * LiveData vuelve a entregar el último valor cuando la pantalla se recrea (por ejemplo, al girar el
 * celular). Con Event, la segunda vez obtenerSiNoSeUso() devuelve null y la acción no se repite.
 *
 * <pre>
 * viewModel.mensaje.observe(getViewLifecycleOwner(), evento -> {
 *     String texto = evento.obtenerSiNoSeUso();
 *     if (texto != null) {
 *         Snackbar.make(binding.getRoot(), texto, Snackbar.LENGTH_LONG).show();
 *     }
 * });
 * </pre>
 */
public class Event<T> {

    private final T contenido;
    private boolean usado = false;

    public Event(T contenido) {
        this.contenido = contenido;
    }

    /** Devuelve el contenido la primera vez; después devuelve null. */
    public T obtenerSiNoSeUso() {
        if (usado) {
            return null;
        }
        usado = true;
        return contenido;
    }

    /** Devuelve el contenido aunque ya se haya usado (no lo marca como usado). */
    public T verContenido() {
        return contenido;
    }
}
