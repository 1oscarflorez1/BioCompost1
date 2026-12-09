package com.biocompost.app.ui.lotes;

import android.annotation.SuppressLint;
import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.view.LayoutInflater;
import android.view.ViewGroup;

import androidx.annotation.ColorRes;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import androidx.recyclerview.widget.RecyclerView;

import com.biocompost.app.R;
import com.biocompost.app.data.remote.dto.TrazaRecoleccionDto;
import com.biocompost.app.databinding.ItemTrazaRecoleccionBinding;
import com.biocompost.app.util.Formatos;
import com.google.android.material.chip.Chip;

import java.util.ArrayList;
import java.util.List;

/**
 * Recolecciones de origen de un lote (solo lectura): de qué proveedor, municipio y fecha llegó cada
 * residuo a la pila, cuánto pesó y cómo se clasificó. Es el último paso de la trazabilidad.
 */
public class TrazaRecoleccionAdapter
        extends RecyclerView.Adapter<TrazaRecoleccionAdapter.TrazaViewHolder> {

    private final List<TrazaRecoleccionDto> recolecciones = new ArrayList<>();

    /** Reemplaza la lista completa (llega toda junta en la respuesta de la trazabilidad). */
    @SuppressLint("NotifyDataSetChanged")
    public void actualizar(List<TrazaRecoleccionDto> nuevas) {
        recolecciones.clear();
        if (nuevas != null) {
            recolecciones.addAll(nuevas);
        }
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public TrazaViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        ItemTrazaRecoleccionBinding binding = ItemTrazaRecoleccionBinding.inflate(
                LayoutInflater.from(parent.getContext()), parent, false);
        return new TrazaViewHolder(binding);
    }

    @Override
    public void onBindViewHolder(@NonNull TrazaViewHolder holder, int position) {
        TrazaRecoleccionDto recoleccion = recolecciones.get(position);
        ItemTrazaRecoleccionBinding b = holder.binding;
        Context contexto = b.getRoot().getContext();

        b.txtProveedor.setText(texto(recoleccion.proveedor));
        // "Plaza de mercado · Cali": Formatos.etiqueta convierte el código PLAZA_MERCADO en texto legible
        b.txtOrigen.setText(contexto.getString(R.string.traza_proveedor_origen,
                Formatos.etiqueta(recoleccion.tipoProveedor), texto(recoleccion.municipio)));
        // "15/10/2026 · Frutas" (la fecha puede llegar con hora; Formatos.fecha toma solo el día)
        b.txtDetalle.setText(contexto.getString(R.string.traza_fecha_residuo,
                Formatos.fecha(recoleccion.fechaRecoleccion), Formatos.etiqueta(recoleccion.tipoResiduo)));
        b.txtPeso.setText(Formatos.kg(recoleccion.pesoKg));
        pintarChipClasificacion(b.chipClasificacion, recoleccion.clasificacion);
    }

    @Override
    public int getItemCount() {
        return recolecciones.size();
    }

    /**
     * Color de la clasificación: APTO = verde, CONDICIONADO = tierra, RECHAZADO = rojo de alerta.
     * (Una pila solo recibe recolecciones aptas o condicionadas; el rojo queda por si acaso.)
     */
    @ColorRes
    static int colorDeClasificacion(@Nullable String clasificacion) {
        if ("APTO".equals(clasificacion)) {
            return R.color.verde;
        }
        if ("RECHAZADO".equals(clasificacion)) {
            return R.color.alerta_texto;
        }
        return R.color.tierra; // CONDICIONADO
    }

    /** Chip relleno con el color de la clasificación, texto blanco y el nombre legible ("Apto"). */
    static void pintarChipClasificacion(@NonNull Chip chip, @Nullable String clasificacion) {
        chip.setText(Formatos.etiqueta(clasificacion));
        chip.setChipBackgroundColor(ColorStateList.valueOf(
                ContextCompat.getColor(chip.getContext(), colorDeClasificacion(clasificacion))));
        chip.setTextColor(Color.WHITE);
        chip.setChipStrokeWidth(0f);
    }

    /** El texto, o "—" si llega vacío. */
    private static String texto(@Nullable String valor) {
        return valor == null || valor.trim().isEmpty() ? Formatos.SIN_DATO : valor;
    }

    /** Guarda el binding de la fila para no buscar las vistas en cada onBindViewHolder. */
    public static class TrazaViewHolder extends RecyclerView.ViewHolder {
        final ItemTrazaRecoleccionBinding binding;

        TrazaViewHolder(ItemTrazaRecoleccionBinding binding) {
            super(binding.getRoot());
            this.binding = binding;
        }
    }
}
