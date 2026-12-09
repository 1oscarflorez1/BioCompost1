package com.biocompost.app.ui.reportes;

import android.annotation.SuppressLint;
import android.content.Context;
import android.view.LayoutInflater;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.biocompost.app.R;
import com.biocompost.app.data.remote.dto.ReporteProveedorDto;
import com.biocompost.app.databinding.ItemReporteProveedorBinding;
import com.biocompost.app.util.Formatos;

import java.util.ArrayList;
import java.util.List;

/**
 * Aporte por proveedor (solo lectura), en el orden que envía la API (de más a menos kilos
 * aprovechados): nombre, municipio, tipo de proveedor, recolecciones y kilos aprovechados y
 * rechazados en el rango de fechas elegido.
 */
public class ReporteProveedorAdapter extends RecyclerView.Adapter<ReporteProveedorAdapter.ProveedorViewHolder> {

    private final List<ReporteProveedorDto> proveedores = new ArrayList<>();

    /** Reemplaza la lista completa. Son pocos proveedores, por eso basta con notifyDataSetChanged(). */
    @SuppressLint("NotifyDataSetChanged")
    public void actualizar(List<ReporteProveedorDto> nuevos) {
        proveedores.clear();
        if (nuevos != null) {
            proveedores.addAll(nuevos);
        }
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public ProveedorViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        ItemReporteProveedorBinding binding = ItemReporteProveedorBinding.inflate(
                LayoutInflater.from(parent.getContext()), parent, false);
        return new ProveedorViewHolder(binding);
    }

    @Override
    public void onBindViewHolder(@NonNull ProveedorViewHolder holder, int position) {
        ReporteProveedorDto proveedor = proveedores.get(position);
        ItemReporteProveedorBinding b = holder.binding;
        Context contexto = b.getRoot().getContext();

        b.txtProveedor.setText(proveedor.proveedor != null ? proveedor.proveedor : Formatos.SIN_DATO);

        // "Cali · Plaza de mercado": Formatos.etiqueta convierte el código PLAZA_MERCADO en texto legible
        String municipio = proveedor.municipio != null ? proveedor.municipio : Formatos.SIN_DATO;
        b.txtUbicacion.setText(contexto.getString(R.string.reporte_proveedor_ubicacion,
                municipio, Formatos.etiqueta(proveedor.tipoProveedor)));

        b.txtRecolecciones.setText(Formatos.entero(proveedor.numRecolecciones));
        b.txtAprovechados.setText(Formatos.kg(proveedor.kgAprovechados));
        b.txtRechazados.setText(Formatos.kg(proveedor.kgRechazados));
    }

    @Override
    public int getItemCount() {
        return proveedores.size();
    }

    /** Guarda el binding de la fila para no buscar las vistas en cada onBindViewHolder. */
    public static class ProveedorViewHolder extends RecyclerView.ViewHolder {
        final ItemReporteProveedorBinding binding;

        ProveedorViewHolder(ItemReporteProveedorBinding binding) {
            super(binding.getRoot());
            this.binding = binding;
        }
    }
}
