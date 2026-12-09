package com.biocompost.app.ui.dashboard;

import android.annotation.SuppressLint;
import android.content.Context;
import android.content.res.ColorStateList;
import android.view.LayoutInflater;
import android.view.ViewGroup;

import androidx.annotation.ColorRes;
import androidx.annotation.NonNull;
import androidx.core.content.ContextCompat;
import androidx.recyclerview.widget.RecyclerView;

import com.biocompost.app.R;
import com.biocompost.app.ui.common.ColoresFase;
import com.biocompost.app.data.remote.dto.AlertaDto;
import com.biocompost.app.databinding.ItemAlertaBinding;
import com.biocompost.app.util.Formatos;

import java.util.ArrayList;
import java.util.List;

/** Lista de alertas de pilas del dashboard (temperatura > 70 °C o humedad fuera de 40-65 %). */
public class AlertaAdapter extends RecyclerView.Adapter<AlertaAdapter.AlertaViewHolder> {

    /** Qué hacer cuando el usuario toca una alerta (el dashboard abre el detalle de la pila). */
    public interface AlTocarAlerta {
        void alTocar(AlertaDto alerta);
    }

    private final List<AlertaDto> alertas = new ArrayList<>();
    private final AlTocarAlerta alTocar;

    public AlertaAdapter(AlTocarAlerta alTocar) {
        this.alTocar = alTocar;
    }

    /** Reemplaza la lista completa. Son pocas alertas, por eso basta con notifyDataSetChanged(). */
    @SuppressLint("NotifyDataSetChanged")
    public void actualizar(List<AlertaDto> nuevas) {
        alertas.clear();
        if (nuevas != null) {
            alertas.addAll(nuevas);
        }
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public AlertaViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        ItemAlertaBinding binding = ItemAlertaBinding.inflate(
                LayoutInflater.from(parent.getContext()), parent, false);
        return new AlertaViewHolder(binding);
    }

    @Override
    public void onBindViewHolder(@NonNull AlertaViewHolder holder, int position) {
        AlertaDto alerta = alertas.get(position);
        ItemAlertaBinding b = holder.binding;
        Context contexto = b.getRoot().getContext();

        b.txtCodigo.setText(alerta.codigo != null ? alerta.codigo : "—");
        b.txtFase.setText(Formatos.etiquetaFase(alerta.fase));
        b.puntoFase.setBackgroundTintList(
                ColorStateList.valueOf(ContextCompat.getColor(contexto, colorDeFase(alerta.fase))));
        b.txtAlerta.setText(alerta.alerta != null ? alerta.alerta : "—");
        b.txtFecha.setText(contexto.getString(R.string.dashboard_alerta_fecha, Formatos.fecha(alerta.fecha)));

        b.getRoot().setOnClickListener(v -> {
            if (alTocar != null) {
                alTocar.alTocar(alerta);
            }
        });
    }

    @Override
    public int getItemCount() {
        return alertas.size();
    }

    /** Color de cada fase: la fuente única está en ui/common/ColoresFase. */
    @ColorRes
    static int colorDeFase(String fase) {
        return ColoresFase.colorDe(fase);
    }

    public static class AlertaViewHolder extends RecyclerView.ViewHolder {
        final ItemAlertaBinding binding;

        AlertaViewHolder(ItemAlertaBinding binding) {
            super(binding.getRoot());
            this.binding = binding;
        }
    }
}
