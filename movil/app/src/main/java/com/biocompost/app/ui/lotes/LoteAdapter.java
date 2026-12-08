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
import com.biocompost.app.data.remote.dto.LoteDto;
import com.biocompost.app.databinding.ItemLoteBinding;
import com.biocompost.app.util.Formatos;
import com.google.android.material.chip.Chip;
import com.google.android.material.color.MaterialColors;

import java.util.ArrayList;
import java.util.List;

/**
 * Tarjetas de la lista de lotes: código, pila de origen, fecha de producción, kilos y los chips de
 * calidad y estado. Al tocar una tarjeta se abre la trazabilidad del lote.
 *
 * También es la fuente ÚNICA de los colores de calidad y estado (pintarChipCalidad y
 * pintarChipEstado), que usa además el detalle del lote (LoteDetalleFragment).
 */
public class LoteAdapter extends RecyclerView.Adapter<LoteAdapter.LoteViewHolder> {

    /** Qué hacer cuando el usuario toca un lote (la lista abre su trazabilidad). */
    public interface AlTocarLote {
        void alTocar(LoteDto lote);
    }

    private final List<LoteDto> lotes = new ArrayList<>();
    private final AlTocarLote alTocar;

    public LoteAdapter(AlTocarLote alTocar) {
        this.alTocar = alTocar;
    }

    /** Reemplaza la lista completa (cada búsqueda trae una lista nueva desde la API). */
    @SuppressLint("NotifyDataSetChanged")
    public void actualizar(List<LoteDto> nuevos) {
        lotes.clear();
        if (nuevos != null) {
            lotes.addAll(nuevos);
        }
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public LoteViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        ItemLoteBinding binding = ItemLoteBinding.inflate(
                LayoutInflater.from(parent.getContext()), parent, false);
        return new LoteViewHolder(binding);
    }

    @Override
    public void onBindViewHolder(@NonNull LoteViewHolder holder, int position) {
        LoteDto lote = lotes.get(position);
        ItemLoteBinding b = holder.binding;
        Context contexto = b.getRoot().getContext();

        // Formatos devuelve "—" si un valor llega null
        b.txtCodigo.setText(texto(lote.codigoLote));
        b.txtKilos.setText(Formatos.kg(lote.kilosProducidos));
        b.txtPila.setText(contexto.getString(R.string.lotes_item_pila, texto(lote.pila)));
        b.txtFecha.setText(contexto.getString(R.string.lotes_item_fecha, Formatos.fecha(lote.fechaProduccion)));
        pintarChipCalidad(b.chipCalidad, lote.calidad);
        pintarChipEstado(b.chipEstado, lote.estado);

        b.getRoot().setOnClickListener(v -> {
            if (alTocar != null) {
                alTocar.alTocar(lote);
            }
        });
    }

    @Override
    public int getItemCount() {
        return lotes.size();
    }

    // ------------------------------------------------------------------
    // Colores de calidad y estado (también los usa LoteDetalleFragment)
    // ------------------------------------------------------------------

    /** Color de la calidad: PREMIUM = verde, ESTANDAR = azul, REPROCESO = tierra. */
    @ColorRes
    static int colorDeCalidad(@Nullable String calidad) {
        if ("PREMIUM".equals(calidad)) {
            return R.color.verde;
        }
        if ("REPROCESO".equals(calidad)) {
            return R.color.tierra;
        }
        return R.color.azul_info; // ESTANDAR
    }

    /** Chip relleno con el color de la calidad, texto blanco y el nombre con tilde ("Estándar"). */
    static void pintarChipCalidad(@NonNull Chip chip, @Nullable String calidad) {
        chip.setText(Formatos.etiqueta(calidad));
        chip.setChipBackgroundColor(ColorStateList.valueOf(
                ContextCompat.getColor(chip.getContext(), colorDeCalidad(calidad))));
        chip.setTextColor(Color.WHITE);
        chip.setChipStrokeWidth(0f);
    }

    /**
     * Chip con borde (sin relleno) para que no se confunda con el de la calidad:
     * DISPONIBLE en el verde del tema y DESPACHADO en gris. Usa colores del tema, así se ve bien
     * en modo claro y oscuro.
     */
    static void pintarChipEstado(@NonNull Chip chip, @Nullable String estado) {
        int color = MaterialColors.getColor(chip, "DISPONIBLE".equals(estado)
                ? androidx.appcompat.R.attr.colorPrimary
                : com.google.android.material.R.attr.colorOnSurfaceVariant);
        chip.setText(Formatos.etiqueta(estado));
        chip.setTextColor(color);
        chip.setChipStrokeColor(ColorStateList.valueOf(color));
        chip.setChipBackgroundColor(ColorStateList.valueOf(Color.TRANSPARENT));
    }

    /** El texto, o "—" si llega vacío. */
    private static String texto(@Nullable String valor) {
        return valor == null || valor.trim().isEmpty() ? Formatos.SIN_DATO : valor;
    }

    /** Guarda el binding de la tarjeta para no buscar las vistas en cada onBindViewHolder. */
    public static class LoteViewHolder extends RecyclerView.ViewHolder {
        final ItemLoteBinding binding;

        LoteViewHolder(ItemLoteBinding binding) {
            super(binding.getRoot());
            this.binding = binding;
        }
    }
}
