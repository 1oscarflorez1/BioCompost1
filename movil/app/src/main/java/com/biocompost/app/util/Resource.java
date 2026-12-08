package com.biocompost.app.util;

/**
 * Resultado de una petición a la API, tal como lo ve la pantalla.
 *
 * Los repositorios devuelven {@code LiveData<Resource<T>>} con esta secuencia:
 * primero LOADING y luego SUCCESS (con datos), EMPTY (respuesta vacía) o ERROR (con el detalle en error).
 *
 * Uso típico en un fragment:
 * <pre>
 * viewModel.pilas.observe(getViewLifecycleOwner(), recurso -> {
 *     if (helper.renderizar(recurso, R.string.pila_vacio_titulo, R.string.pila_vacio_mensaje)) {
 *         adaptador.mostrar(recurso.data);
 *     }
 * });
 * </pre>
 */
public final class Resource<T> {

    public enum Status {
        LOADING,
        SUCCESS,
        EMPTY,
        ERROR
    }

    public final Status status;
    /** Solo tiene valor cuando status es SUCCESS. */
    public final T data;
    /** Solo tiene valor cuando status es ERROR. */
    public final ApiError error;

    private Resource(Status status, T data, ApiError error) {
        this.status = status;
        this.data = data;
        this.error = error;
    }

    public static <T> Resource<T> loading() {
        return new Resource<>(Status.LOADING, null, null);
    }

    public static <T> Resource<T> success(T data) {
        return new Resource<>(Status.SUCCESS, data, null);
    }

    public static <T> Resource<T> empty() {
        return new Resource<>(Status.EMPTY, null, null);
    }

    public static <T> Resource<T> error(ApiError e) {
        return new Resource<>(Status.ERROR, null, e);
    }
}
