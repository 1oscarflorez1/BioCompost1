package com.biocompost.app.ui.recolecciones;

import android.annotation.SuppressLint;
import android.content.Context;
import android.content.res.ColorStateList;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import androidx.recyclerview.widget.RecyclerView;

import com.biocompost.app.R;
import com.biocompost.app.auth.SessionManager;
import com.biocompost.app.data.remote.dto.RecoleccionDto;
import com.biocompost.app.databinding.ItemRecoleccionBinding;
import com.biocompost.app.ui.common.RoleUi;
import com.biocompost.app.util.Formatos;
import com.google.android.material.chip.Chip;

import java.util.ArrayList;
import java.util.List;

/**
 * Tarjetas de la lista de recolecciones (RecoleccionesFragment): proveedor, municipio, peso, fecha,
 * tipo de residuo, clasificación (chip de color), pila y recolector.
 * Los botones editar y eliminar se muestran según el rol (RoleUi); qué hacer al tocarlos lo decide el fragment.
 */
public class RecoleccionAdapter extends RecyclerView.Adapter<RecoleccionAdapter.RecoleccionViewHolder> {

    /** Acción sobre una recolección de la lista (la implementa el fragment). */
    public interface AccionRecoleccion {
        void ejecutar(RecoleccionDto recoleccion);
    }

    private final List<RecoleccionDto> recolecciones = new ArrayList<>();
    private final SessionManager sesion;
    private final AccionRecoleccion alTocar;
    private final AccionRecoleccion alEliminar;

    /**
     * @param sesion     usuario de la sesión (decide qué botones se ven)
     * @param alTocar    tocar la tarjeta o el botón editar
     * @param alEliminar tocar el botón eliminar (solo lo ve el administrador)
     */
    public RecoleccionAdapter(SessionManager sesion, AccionRecoleccion alTocar, AccionRecoleccion alEliminar) {
        this.sesion = sesion;
        this.alTocar = alTocar;
        this.alEliminar = alEliminar;
    }

    /** Reemplaza la lista completa (se llama cada vez que llega la lista o cambia un filtro). */
    @SuppressLint("NotifyDataSetChanged")
    public void actualizar(List<RecoleccionDto> nuevas) {
        recolecciones.clear();
        if (nuevas != null) {
            recolecciones.addAll(nuevas);
        }
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public RecoleccionViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        ItemRecoleccionBinding binding = ItemRecoleccionBinding.inflate(
                LayoutInflater.from(parent.getContext()), parent, false);
        return new RecoleccionViewHolder(binding);
    }

    @Override
    public void onBindViewHolder(@NonNull RecoleccionViewHolder holder, int position) {
        RecoleccionDto recoleccion = recolecciones.get(position);
        ItemRecoleccionBinding b = holder.binding;
        Context contexto = b.getRoot().getContext();

        String proveedor = textoODato(recoleccion.proveedor);
        String fecha = Formatos.fecha(recoleccion.fechaRecoleccion);

        // Datos de la tarjeta (Formatos devuelve "—" si un valor llega null)
        b.txtProveedor.setText(proveedor);
        b.txtMunicipio.setText(textoODato(recoleccion.municipio));
        b.txtPeso.setText(Formatos.kg(recoleccion.pesoKg));
        b.txtFechaTipo.setText(contexto.getString(R.string.recoleccion_fecha_tipo,
                fecha, Formatos.etiqueta(recoleccion.tipoResiduo)));
        pintarClasificacion(b.chipClasificacion, recoleccion.clasificacion);
        b.txtPila.setText(esVacio(recoleccion.pila)
                ? contexto.getString(R.string.recoleccion_sin_pila)
                : contexto.getString(R.string.recoleccion_pila, recoleccion.pila));
        b.txtRecolector.setText(contexto.getString(R.string.recoleccion_recolector,
                textoODato(recoleccion.recolector)));

        // Motivo u observaciones: solo si los hay
        boolean hayObservaciones = !esVacio(recoleccion.observaciones);
        b.txtObservaciones.setVisibility(hayObservaciones ? View.VISIBLE : View.GONE);
        b.txtObservaciones.setText(hayObservaciones ? recoleccion.observaciones.trim() : null);

        // Botones según el rol: editar (administrador o quien la registró) y eliminar (solo administrador)
        boolean puedeEditar = RoleUi.puedeEditarRecoleccion(sesion, recoleccion.idUsuario);
        b.btnEditar.setVisibility(puedeEditar ? View.VISIBLE : View.GONE);
        b.btnEliminar.setVisibility(RoleUi.puedeEliminarRecoleccion(sesion) ? View.VISIBLE : View.GONE);
        // Descripción para TalkBack que dice CUÁL recolección se edita o elimina
        b.btnEditar.setContentDescription(contexto.getString(R.string.recoleccion_editar_descripcion, proveedor, fecha));
        b.btnEliminar.setContentDescription(contexto.getString(R.string.recoleccion_eliminar_descripcion, proveedor, fecha));

        b.getRoot().setOnClickListener(v -> alTocar.ejecutar(recoleccion));
        b.btnEditar.setOnClickListener(v -> alTocar.ejecutar(recoleccion));
        b.btnEliminar.setOnClickListener(v -> alEliminar.ejecutar(recoleccion));
    }

    @Override
    public int getItemCount() {
        return recolecciones.size();
    }

    /**
     * Chip de la clasificación con su color (colors.xml): APTO verde, CONDICIONADO tierra y
     * RECHAZADO con los colores de alerta (fondo rojo claro y texto rojo oscuro).
     */
    static void pintarClasificacion(@NonNull Chip chip, @Nullable String clasificacion) {
        int fondo;
        int texto;
        if (RecoleccionValidador.APTO.equals(clasificacion)) {
            fondo = R.color.verde;
            texto = R.color.blanco;
        } else if (RecoleccionValidador.CONDICIONADO.equals(clasificacion)) {
            fondo = R.color.tierra;
            texto = R.color.blanco;
        } else {
            // RECHAZADO (la base de datos solo permite las tres clasificaciones)
            fondo = R.color.alerta_fondo;
            texto = R.color.alerta_texto;
        }
        Context contexto = chip.getContext();
        chip.setText(Formatos.etiqueta(clasificacion));
        chip.setChipBackgroundColor(ColorStateList.valueOf(ContextCompat.getColor(contexto, fondo)));
        chip.setTextColor(ContextCompat.getColor(contexto, texto));
    }

    private static boolean esVacio(@Nullable String texto) {
        return texto == null || texto.trim().isEmpty();
    }

    /** El texto, o "—" si llega vacío. */
    private static String textoODato(@Nullable String texto) {
        return esVacio(texto) ? Formatos.SIN_DATO : texto;
    }

    public static class RecoleccionViewHolder extends RecyclerView.ViewHolder {
        final ItemRecoleccionBinding binding;

        RecoleccionViewHolder(ItemRecoleccionBinding binding) {
            super(binding.getRoot());
            this.binding = binding;
        }
    }
}
