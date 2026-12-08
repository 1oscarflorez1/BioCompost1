package com.biocompost.app.ui.common;

import com.biocompost.app.auth.SessionManager;

import java.util.Objects;

/**
 * Reglas de la INTERFAZ según el rol (mostrar u ocultar botones).
 *
 * La seguridad real la aplica el backend: si un usuario intenta algo sin permiso, la API responde 403
 * y la app muestra el mensaje. Estas reglas solo evitan mostrar acciones que de todas formas fallarían.
 * Siempre se compara el CÓDIGO del rol (SessionManager.getRol()), nunca el nombre visible.
 *
 * Ejemplo:
 * <pre>
 * SessionManager sesion = SessionManager.get(requireContext());
 * binding.btnEliminar.setVisibility(RoleUi.puedeEliminarRecoleccion(sesion) ? View.VISIBLE : View.GONE);
 * </pre>
 */
public final class RoleUi {

    private RoleUi() {
    }

    public static boolean esAdmin(SessionManager s) {
        return s != null && s.esAdmin();
    }

    /** El administrador edita cualquier recolección; el recolector solo las que registró él. */
    public static boolean puedeEditarRecoleccion(SessionManager s, Integer idUsuarioDeLaRecoleccion) {
        if (s == null) {
            return false;
        }
        if (s.esAdmin()) {
            return true;
        }
        return idUsuarioDeLaRecoleccion != null && Objects.equals(idUsuarioDeLaRecoleccion, s.getIdUsuario());
    }

    /** Eliminar recolecciones: solo el administrador. */
    public static boolean puedeEliminarRecoleccion(SessionManager s) {
        return esAdmin(s);
    }

    /** Registrar monitoreos de una pila: solo el administrador. */
    public static boolean puedeRegistrarMonitoreo(SessionManager s) {
        return esAdmin(s);
    }

    /** Crear lotes de abono: solo el administrador. */
    public static boolean puedeCrearLote(SessionManager s) {
        return esAdmin(s);
    }
}
