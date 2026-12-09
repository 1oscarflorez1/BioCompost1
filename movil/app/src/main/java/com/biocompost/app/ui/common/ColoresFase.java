package com.biocompost.app.ui.common;

import android.content.res.ColorStateList;
import android.graphics.Color;

import androidx.annotation.ColorRes;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;

import com.biocompost.app.R;
import com.biocompost.app.util.Formatos;
import com.google.android.material.chip.Chip;

/**
 * Color de cada fase de maduración de una pila (definidos en colors.xml).
 * Es la única fuente de estos colores: la usan el dashboard, las pilas y los lotes.
 */
public final class ColoresFase {

    private ColoresFase() {
        // Solo métodos estáticos
    }

    /** Color de la fase: MESOFILICA, TERMOFILICA, ENFRIAMIENTO, MADURACION o FINALIZADA. */
    @ColorRes
    public static int colorDe(@Nullable String fase) {
        if (fase == null) {
            return R.color.fase_finalizada;
        }
        switch (fase) {
            case "MESOFILICA":
                return R.color.fase_mesofilica;
            case "TERMOFILICA":
                return R.color.fase_termofilica;
            case "ENFRIAMIENTO":
                return R.color.fase_enfriamiento;
            case "MADURACION":
                return R.color.fase_maduracion;
            default:
                return R.color.fase_finalizada;
        }
    }

    /** Pinta un Chip con el color de la fase, texto blanco y el nombre de la fase con tildes. */
    public static void pintarChip(@NonNull Chip chip, @Nullable String fase) {
        chip.setText(Formatos.etiquetaFase(fase));
        chip.setChipBackgroundColor(ColorStateList.valueOf(
                ContextCompat.getColor(chip.getContext(), colorDe(fase))));
        chip.setTextColor(Color.WHITE);
        chip.setChipStrokeWidth(0f);
    }
}
