package com.biocompost.app.ui.reportes;

import android.annotation.SuppressLint;
import android.view.LayoutInflater;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.biocompost.app.data.remote.dto.ReporteMesDto;
import com.biocompost.app.databinding.ItemReporteMesBinding;
import com.biocompost.app.util.Formatos;

import java.util.ArrayList;
import java.util.List;

/**
 * Detalle del consolidado mensual (solo lectura): un mes por fila, en el orden que envía la API,
 * con recolecciones, toneladas desviadas, toneladas rechazadas, lotes producidos y kilos de abono.
 */
public class ReporteMesAdapter extends RecyclerView.Adapter<ReporteMesAdapter.MesViewHolder> {

    private final List<ReporteMesDto> meses = new ArrayList<>();

    /** Reemplaza la lista completa. Son máximo 12 meses, por eso basta con notifyDataSetChanged(). */
    @SuppressLint("NotifyDataSetChanged")
    public void actualizar(List<ReporteMesDto> nuevos) {
        meses.clear();
        if (nuevos != null) {
            meses.addAll(nuevos);
        }
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public MesViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        ItemReporteMesBinding binding = ItemReporteMesBinding.inflate(
                LayoutInflater.from(parent.getContext()), parent, false);
        return new MesViewHolder(binding);
    }

    @Override
    public void onBindViewHolder(@NonNull MesViewHolder holder, int position) {
        ReporteMesDto mes = meses.get(position);
        ItemReporteMesBinding b = holder.binding;

        // Las etiquetas están en el layout; aquí solo se escriben los valores
        // (Formatos devuelve "—" si un valor llega null)
        b.txtMes.setText(Formatos.mes(mes.mes)); // "2026-10" -> "oct 2026"
        b.txtRecolecciones.setText(Formatos.entero(mes.numRecolecciones));
        b.txtDesviadas.setText(Formatos.toneladas(mes.toneladasDesviadas));
        b.txtRechazadas.setText(Formatos.toneladas(mes.toneladasRechazadas));
        b.txtLotes.setText(Formatos.entero(mes.numLotes));
        b.txtAbono.setText(Formatos.kg(mes.kgAbonoProducido));
    }

    @Override
    public int getItemCount() {
        return meses.size();
    }

    /** Guarda el binding de la fila para no buscar las vistas en cada onBindViewHolder. */
    public static class MesViewHolder extends RecyclerView.ViewHolder {
        final ItemReporteMesBinding binding;

        MesViewHolder(ItemReporteMesBinding binding) {
            super(binding.getRoot());
            this.binding = binding;
        }
    }
}
