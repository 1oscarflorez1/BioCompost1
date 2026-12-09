package com.biocompost.app.ui.pilas;

import android.annotation.SuppressLint;
import android.content.Context;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.recyclerview.widget.RecyclerView;

import com.biocompost.app.R;
import com.biocompost.app.data.remote.dto.PilaDto;
import com.biocompost.app.databinding.ItemPilaBinding;
import com.biocompost.app.ui.common.ColoresFase;
import com.biocompost.app.util.Formatos;
import com.google.android.material.progressindicator.LinearProgressIndicator;

import java.util.ArrayList;
import java.util.List;

/**
 * Tarjetas de la lista de pilas (GET api/pilas). Cada tarjeta muestra el código, la fase, la
 * ubicación, los días de proceso, los kilos recibidos (y la ocupación si hay capacidad), el abono
 * producido, la última medición y la alerta. Al tocarla se abre el detalle de la pila.
 *
 * Al final tiene algunos textos de la pila que también usan PilaDetalleFragment y MonitoreoFormFragment.
 */
public class PilaAdapter extends RecyclerView.Adapter<PilaAdapter.PilaViewHolder> {

    /** Qué hacer cuando el usuario toca una pila (PilasFragment abre el detalle). */
    public interface AlTocarPila {
        void alTocar(PilaDto pila);
    }

    private final List<PilaDto> pilas = new ArrayList<>();
    private final AlTocarPila alTocar;

    public PilaAdapter(AlTocarPila alTocar) {
        this.alTocar = alTocar;
    }

    /** Reemplaza la lista completa (cada filtro o actualización trae todas las pilas de la fase). */
    @SuppressLint("NotifyDataSetChanged")
    public void actualizar(List<PilaDto> nuevas) {
        pilas.clear();
        if (nuevas != null) {
            pilas.addAll(nuevas);
        }
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public PilaViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        ItemPilaBinding binding = ItemPilaBinding.inflate(
                LayoutInflater.from(parent.getContext()), parent, false);
        return new PilaViewHolder(binding);
    }

    @Override
    public void onBindViewHolder(@NonNull PilaViewHolder holder, int position) {
        PilaDto pila = pilas.get(position);
        ItemPilaBinding b = holder.binding;
        Context contexto = b.getRoot().getContext();

        b.txtCodigo.setText(pila.codigo != null ? pila.codigo : Formatos.SIN_DATO);
        ColoresFase.pintarChip(b.chipFase, pila.fase);
        mostrarSiHayTexto(b.txtUbicacion, pila.ubicacion);
        b.txtInicio.setText(textoInicio(contexto, pila));

        // Kilos recibidos: con capacidad "1.234 kg de 5.000 kg" + barra; sin capacidad "1.234 kg recibidos"
        Double ocupacion = porcentajeOcupacion(pila);
        if (ocupacion != null) {
            b.txtKg.setText(contexto.getString(R.string.pila_kg_de_capacidad,
                    Formatos.kg(pila.kgRecibidos), Formatos.kg(pila.capacidadKg)));
        } else {
            b.txtKg.setText(contexto.getString(R.string.pila_kg_recibidos, Formatos.kg(pila.kgRecibidos)));
        }
        pintarOcupacion(b.progresoOcupacion, ocupacion);

        // Abono: solo si la pila ya produjo lotes
        boolean hayAbono = pila.kgAbono != null && pila.kgAbono > 0;
        b.txtAbono.setVisibility(hayAbono ? View.VISIBLE : View.GONE);
        b.txtAbono.setText(hayAbono ? contexto.getString(R.string.pila_abono, Formatos.kg(pila.kgAbono)) : null);

        // Última medición: temperatura, humedad y fecha
        if (pila.ultimoMonitoreo != null) {
            b.txtUltimaMedicion.setText(contexto.getString(R.string.pila_ultima_medicion,
                    MonitoreoAdapter.textoTemperatura(contexto, pila.ultimaTemperatura),
                    MonitoreoAdapter.textoHumedad(contexto, pila.ultimaHumedad),
                    Formatos.fecha(pila.ultimoMonitoreo)));
        } else {
            b.txtUltimaMedicion.setText(R.string.pila_sin_mediciones);
        }

        // Alerta: el texto lo calcula el backend con la última medición (null = la pila está en rango)
        boolean hayAlerta = pila.alerta != null && !pila.alerta.trim().isEmpty();
        b.franjaAlerta.setVisibility(hayAlerta ? View.VISIBLE : View.GONE);
        b.txtAlerta.setText(hayAlerta ? pila.alerta : null);

        b.getRoot().setOnClickListener(v -> {
            if (alTocar != null) {
                alTocar.alTocar(pila);
            }
        });
    }

    @Override
    public int getItemCount() {
        return pilas.size();
    }

    // ------------------------------------------------------------------
    // Textos de una pila (también los usan el detalle y el formulario de monitoreo)
    // ------------------------------------------------------------------

    /** "Inicio 05/10/2026 · 63 días" (sin los días si la API no los envía). */
    static String textoInicio(@NonNull Context contexto, @NonNull PilaDto pila) {
        String inicio = Formatos.fecha(pila.fechaInicio);
        if (pila.diasProceso == null) {
            return contexto.getString(R.string.pila_inicio, inicio);
        }
        return contexto.getString(R.string.pila_inicio_dias, inicio, textoDias(contexto, pila.diasProceso));
    }

    /** "1 día" / "63 días" (plurals de strings_pilas.xml); "—" si no hay dato. */
    static String textoDias(@NonNull Context contexto, @Nullable Integer dias) {
        if (dias == null) {
            return Formatos.SIN_DATO;
        }
        return contexto.getResources().getQuantityString(R.plurals.pila_dias, dias, dias);
    }

    /** Porcentaje de la capacidad que ya se llenó (puede pasar de 100); null si la pila no tiene capacidad. */
    @Nullable
    static Double porcentajeOcupacion(@NonNull PilaDto pila) {
        if (pila.capacidadKg == null || pila.capacidadKg <= 0) {
            return null;
        }
        double recibidos = pila.kgRecibidos != null ? pila.kgRecibidos : 0;
        return recibidos * 100 / pila.capacidadKg;
    }

    /** Muestra la barra de ocupación (llega como máximo a 100) o la oculta si no hay porcentaje. */
    static void pintarOcupacion(@NonNull LinearProgressIndicator barra, @Nullable Double porcentaje) {
        if (porcentaje == null) {
            barra.setVisibility(View.GONE);
            return;
        }
        int progreso = (int) Math.round(Math.max(0, Math.min(100, porcentaje)));
        barra.setProgressCompat(progreso, false);
        barra.setContentDescription(barra.getContext().getString(R.string.pila_ocupacion,
                Formatos.porcentaje(porcentaje)));
        barra.setVisibility(View.VISIBLE);
    }

    /** Muestra el texto, o oculta la vista si llega vacío (ubicación, observaciones...). */
    static void mostrarSiHayTexto(@NonNull TextView vista, @Nullable String texto) {
        boolean hayTexto = texto != null && !texto.trim().isEmpty();
        vista.setVisibility(hayTexto ? View.VISIBLE : View.GONE);
        vista.setText(hayTexto ? texto.trim() : null);
    }

    public static class PilaViewHolder extends RecyclerView.ViewHolder {
        final ItemPilaBinding binding;

        PilaViewHolder(ItemPilaBinding binding) {
            super(binding.getRoot());
            this.binding = binding;
        }
    }
}
