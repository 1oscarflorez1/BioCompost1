package com.biocompost.app.ui.pilas;

import android.annotation.SuppressLint;
import android.content.Context;
import android.content.res.ColorStateList;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.recyclerview.widget.RecyclerView;

import com.biocompost.app.R;
import com.biocompost.app.data.remote.dto.MonitoreoDto;
import com.biocompost.app.databinding.ItemMonitoreoBinding;
import com.biocompost.app.util.Formatos;
import com.google.android.material.color.MaterialColors;

import java.util.ArrayList;
import java.util.List;

/**
 * Historial de mediciones de una pila (GET api/monitoreos?id_pila=) en el detalle de la pila.
 *
 * La API ya las envía de la más reciente a la más antigua (ORDER BY fecha_monitoreo DESC,
 * id_monitoreo DESC en backend/services/monitoreos_service.py), por eso se muestran en ese orden.
 *
 * También tiene los formatos "55,5 °C" y "50 %", que usan la tarjeta de la pila y el formulario.
 */
public class MonitoreoAdapter extends RecyclerView.Adapter<MonitoreoAdapter.MonitoreoViewHolder> {

    private final List<MonitoreoDto> monitoreos = new ArrayList<>();

    /** Reemplaza la lista completa (cada actualización trae todas las mediciones de la pila). */
    @SuppressLint("NotifyDataSetChanged")
    public void actualizar(List<MonitoreoDto> nuevos) {
        monitoreos.clear();
        if (nuevos != null) {
            monitoreos.addAll(nuevos);
        }
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public MonitoreoViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        ItemMonitoreoBinding binding = ItemMonitoreoBinding.inflate(
                LayoutInflater.from(parent.getContext()), parent, false);
        return new MonitoreoViewHolder(binding);
    }

    @Override
    public void onBindViewHolder(@NonNull MonitoreoViewHolder holder, int position) {
        MonitoreoDto monitoreo = monitoreos.get(position);
        ItemMonitoreoBinding b = holder.binding;
        Context contexto = b.getRoot().getContext();

        b.txtFecha.setText(Formatos.fecha(monitoreo.fechaMonitoreo));
        b.grupoVolteo.setVisibility("S".equals(monitoreo.volteo) ? View.VISIBLE : View.GONE);

        // Valores medidos; el pH es opcional (Formatos muestra "—" si llega null)
        b.txtTemperatura.setText(textoTemperatura(contexto, monitoreo.temperatura));
        b.txtHumedad.setText(textoHumedad(contexto, monitoreo.humedad));
        b.txtPh.setText(Formatos.numero(monitoreo.ph, 1));

        // El valor que está fuera del rango recomendado se resalta en rojo
        pintarValor(b.txtTemperatura, MonitoreoValidador.temperaturaAlta(monitoreo.temperatura), holder.colorNormal);
        pintarValor(b.txtHumedad, MonitoreoValidador.humedadBaja(monitoreo.humedad)
                || MonitoreoValidador.humedadAlta(monitoreo.humedad), holder.colorNormal);

        // Alerta: el texto lo calcula el backend (por ejemplo "Temperatura alta (72.0 °C)")
        boolean hayAlerta = monitoreo.alerta != null && !monitoreo.alerta.trim().isEmpty();
        b.franjaAlerta.setVisibility(hayAlerta ? View.VISIBLE : View.GONE);
        b.txtAlerta.setText(hayAlerta ? monitoreo.alerta : null);

        boolean hayObservaciones = monitoreo.observaciones != null && !monitoreo.observaciones.trim().isEmpty();
        b.txtObservaciones.setVisibility(hayObservaciones ? View.VISIBLE : View.GONE);
        b.txtObservaciones.setText(hayObservaciones ? monitoreo.observaciones.trim() : null);

        b.txtUsuario.setText(contexto.getString(R.string.monitoreo_registro_de,
                monitoreo.usuario != null ? monitoreo.usuario : Formatos.SIN_DATO));
    }

    @Override
    public int getItemCount() {
        return monitoreos.size();
    }

    // ------------------------------------------------------------------
    // Formatos de las mediciones (también los usan PilaAdapter y MonitoreoFormFragment)
    // ------------------------------------------------------------------

    /** 55.5 -> "55,5 °C" (máximo un decimal, como en el web); "—" si no hay dato. */
    static String textoTemperatura(@NonNull Context contexto, @Nullable Double valor) {
        if (valor == null) {
            return Formatos.SIN_DATO;
        }
        return contexto.getString(R.string.monitoreo_valor_temperatura, Formatos.numero(valor, 1));
    }

    /** 50.0 -> "50 %" (máximo un decimal); "—" si no hay dato. */
    static String textoHumedad(@NonNull Context contexto, @Nullable Double valor) {
        if (valor == null) {
            return Formatos.SIN_DATO;
        }
        return contexto.getString(R.string.monitoreo_valor_humedad, Formatos.numero(valor, 1));
    }

    /**
     * Rojo del tema (colorError, se lee bien en claro y en oscuro) si el valor está fuera de rango;
     * si no, el color original. Siempre se asigna porque las filas se reutilizan.
     */
    private static void pintarValor(TextView valor, boolean fueraDeRango, ColorStateList colorNormal) {
        if (fueraDeRango) {
            valor.setTextColor(MaterialColors.getColor(valor, androidx.appcompat.R.attr.colorError));
        } else {
            valor.setTextColor(colorNormal);
        }
    }

    public static class MonitoreoViewHolder extends RecyclerView.ViewHolder {
        final ItemMonitoreoBinding binding;
        /** Color original de los valores (se guarda porque las filas se reutilizan). */
        final ColorStateList colorNormal;

        MonitoreoViewHolder(ItemMonitoreoBinding binding) {
            super(binding.getRoot());
            this.binding = binding;
            this.colorNormal = binding.txtTemperatura.getTextColors();
        }
    }
}
