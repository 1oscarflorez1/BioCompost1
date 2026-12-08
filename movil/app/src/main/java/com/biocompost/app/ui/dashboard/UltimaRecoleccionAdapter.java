package com.biocompost.app.ui.dashboard;

import android.annotation.SuppressLint;
import android.content.Context;
import android.content.res.ColorStateList;
import android.view.LayoutInflater;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.core.content.ContextCompat;
import androidx.recyclerview.widget.RecyclerView;

import com.biocompost.app.R;
import com.biocompost.app.data.remote.dto.RecoleccionDto;
import com.biocompost.app.databinding.ItemRecoleccionResumenBinding;
import com.biocompost.app.util.Formatos;

import java.util.ArrayList;
import java.util.List;

/** Las 5 recolecciones más recientes que trae GET api/dashboard (solo lectura). */
public class UltimaRecoleccionAdapter extends RecyclerView.Adapter<UltimaRecoleccionAdapter.RecoleccionViewHolder> {

    private final List<RecoleccionDto> recolecciones = new ArrayList<>();

    /** Reemplaza la lista completa. Son solo 5 elementos, por eso basta con notifyDataSetChanged(). */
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
        ItemRecoleccionResumenBinding binding = ItemRecoleccionResumenBinding.inflate(
                LayoutInflater.from(parent.getContext()), parent, false);
        return new RecoleccionViewHolder(binding);
    }

    @Override
    public void onBindViewHolder(@NonNull RecoleccionViewHolder holder, int position) {
        RecoleccionDto recoleccion = recolecciones.get(position);
        ItemRecoleccionResumenBinding b = holder.binding;
        Context contexto = b.getRoot().getContext();

        b.txtProveedor.setText(recoleccion.proveedor != null ? recoleccion.proveedor : "—");
        b.txtFecha.setText(contexto.getString(R.string.dashboard_recoleccion_detalle,
                Formatos.fecha(recoleccion.fechaRecoleccion),
                Formatos.etiqueta(recoleccion.tipoResiduo)));
        b.txtPeso.setText(Formatos.kg(recoleccion.pesoKg));
        b.txtClasificacion.setText(Formatos.etiqueta(recoleccion.clasificacion));

        // APTO conserva el color del layout; CONDICIONADO y RECHAZADO se resaltan
        if ("APTO".equals(recoleccion.clasificacion)) {
            b.txtClasificacion.setTextColor(holder.colorNormal);
        } else {
            b.txtClasificacion.setTextColor(ContextCompat.getColor(contexto, R.color.alerta_texto));
        }
    }

    @Override
    public int getItemCount() {
        return recolecciones.size();
    }

    public static class RecoleccionViewHolder extends RecyclerView.ViewHolder {
        final ItemRecoleccionResumenBinding binding;
        /** Color original de la clasificación (se guarda porque las filas se reutilizan). */
        final ColorStateList colorNormal;

        RecoleccionViewHolder(ItemRecoleccionResumenBinding binding) {
            super(binding.getRoot());
            this.binding = binding;
            this.colorNormal = binding.txtClasificacion.getTextColors();
        }
    }
}
