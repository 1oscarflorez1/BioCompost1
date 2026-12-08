package com.biocompost.app.ui.common;

import android.widget.ArrayAdapter;
import android.widget.AutoCompleteTextView;
import android.widget.EditText;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.annotation.StringRes;
import androidx.fragment.app.Fragment;

import com.biocompost.app.util.ApiError;
import com.biocompost.app.util.Formatos;
import com.google.android.material.datepicker.CalendarConstraints;
import com.google.android.material.datepicker.DateValidatorPointBackward;
import com.google.android.material.datepicker.MaterialDatePicker;
import com.google.android.material.textfield.TextInputLayout;

import java.text.ParseException;
import java.text.SimpleDateFormat;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TimeZone;

/**
 * Utilidades comunes para los formularios (recolección, monitoreo y lote).
 *
 * Reúne lo que se repetiría en cada pantalla:
 *   - elegir una fecha con MaterialDatePicker sin el desfase de zona horaria,
 *   - leer textos y números (acepta coma o punto decimal),
 *   - llenar los desplegables (ExposedDropdownMenu),
 *   - marcar en cada campo los errores 422 que devuelve el backend.
 */
public final class FormUtil {

    /** Etiqueta del selector de fecha (evita abrir dos selectores si se toca dos veces). */
    private static final String TAG_SELECTOR_FECHA = "selector_fecha";

    private FormUtil() {
        // Solo métodos estáticos
    }

    /** Recibe la fecha elegida en formato "yyyy-MM-dd". */
    public interface AlElegirFecha {
        void alElegir(String iso);
    }

    // ------------------------------------------------------------------
    // Fechas
    // ------------------------------------------------------------------

    /**
     * Abre un selector de fecha de Material.
     *
     * @param isoActual      fecha ya elegida ("yyyy-MM-dd") o null para proponer hoy
     * @param permitirFuturo false para no dejar elegir días posteriores a hoy (el backend los rechaza)
     */
    public static void elegirFecha(@NonNull Fragment fragment, @StringRes int titulo, @Nullable String isoActual,
                                   boolean permitirFuturo, @NonNull AlElegirFecha alElegir) {
        if (fragment.getChildFragmentManager().findFragmentByTag(TAG_SELECTOR_FECHA) != null) {
            return; // ya hay un selector abierto
        }
        // MaterialDatePicker trabaja con la medianoche UTC de cada día. "Hoy" se calcula con la
        // fecha LOCAL del teléfono: a las 8 p. m. en Colombia ya es el día siguiente en UTC.
        Long hoy = utcMillisDesdeIso(Formatos.hoyIso());
        Long seleccion = utcMillisDesdeIso(isoActual);

        MaterialDatePicker.Builder<Long> builder = MaterialDatePicker.Builder.datePicker()
                .setTitleText(titulo)
                .setSelection(seleccion != null ? seleccion : hoy);
        if (!permitirFuturo && hoy != null) {
            builder.setCalendarConstraints(new CalendarConstraints.Builder()
                    .setEnd(hoy)
                    .setValidator(DateValidatorPointBackward.before(hoy))
                    .build());
        }
        MaterialDatePicker<Long> selector = builder.build();
        selector.addOnPositiveButtonClickListener(millis -> {
            if (millis != null) {
                alElegir.alElegir(Formatos.isoDesdeUtcMillis(millis));
            }
        });
        selector.show(fragment.getChildFragmentManager(), TAG_SELECTOR_FECHA);
    }

    /**
     * El calendario que abrió elegirFecha() y sigue abierto, o null si no hay ninguno.
     *
     * Al girar la pantalla Android vuelve a crear el calendario, pero SIN la acción del botón
     * "Aceptar". Cada formulario lo busca aquí (en onViewCreated) y le conecta de nuevo esa acción;
     * así la etiqueta del selector solo se escribe en esta clase.
     */
    @Nullable
    @SuppressWarnings("unchecked")
    public static MaterialDatePicker<Long> selectorFechaAbierto(@NonNull Fragment fragment) {
        Fragment abierto = fragment.getChildFragmentManager().findFragmentByTag(TAG_SELECTOR_FECHA);
        return abierto instanceof MaterialDatePicker ? (MaterialDatePicker<Long>) abierto : null;
    }

    /** Convierte "yyyy-MM-dd" (o con hora) a la medianoche UTC de ese día. null si no es válida. */
    @Nullable
    public static Long utcMillisDesdeIso(@Nullable String iso) {
        if (iso == null || iso.trim().length() < 10) {
            return null;
        }
        SimpleDateFormat formato = new SimpleDateFormat("yyyy-MM-dd", Locale.US);
        formato.setTimeZone(TimeZone.getTimeZone("UTC"));
        formato.setLenient(false);
        try {
            return formato.parse(iso.trim().substring(0, 10)).getTime();
        } catch (ParseException e) {
            return null;
        }
    }

    // ------------------------------------------------------------------
    // Lectura de campos
    // ------------------------------------------------------------------

    /** Texto del campo sin espacios al inicio y al final; null si quedó vacío. */
    @Nullable
    public static String texto(@Nullable EditText campo) {
        if (campo == null || campo.getText() == null) {
            return null;
        }
        String valor = campo.getText().toString().trim();
        return valor.isEmpty() ? null : valor;
    }

    /**
     * Número decimal escrito por el usuario. Acepta "520,5" o "520.5".
     * Devuelve null si el campo está vacío o no es un número.
     */
    @Nullable
    public static Double decimal(@Nullable EditText campo) {
        String valor = texto(campo);
        if (valor == null) {
            return null;
        }
        try {
            double numero = Double.parseDouble(valor.replace(',', '.'));
            return Double.isNaN(numero) || Double.isInfinite(numero) ? null : numero;
        } catch (NumberFormatException e) {
            return null;
        }
    }

    /** Escribe un número en un campo con coma decimal y sin ceros sobrantes (para editar). */
    public static void ponerDecimal(@NonNull EditText campo, @Nullable Double valor) {
        if (valor == null) {
            campo.setText("");
            return;
        }
        String texto = valor == Math.rint(valor)
                ? String.valueOf(valor.longValue())
                : String.valueOf(valor).replace('.', ',');
        campo.setText(texto);
    }

    // ------------------------------------------------------------------
    // Desplegables (ExposedDropdownMenu)
    // ------------------------------------------------------------------

    /**
     * Llena un desplegable con las etiquetas visibles. Para saber qué eligió el usuario,
     * guarde la posición en setOnItemClickListener y use la misma posición en su lista de datos.
     */
    public static void opcionesDesplegable(@NonNull AutoCompleteTextView campo, @NonNull List<String> etiquetas) {
        ArrayAdapter<String> adapter = new ArrayAdapter<>(campo.getContext(),
                android.R.layout.simple_list_item_1, etiquetas);
        campo.setAdapter(adapter);
    }

    /** Muestra un texto en el desplegable sin volver a filtrar la lista de opciones. */
    public static void ponerTextoDesplegable(@NonNull AutoCompleteTextView campo, @Nullable String texto) {
        campo.setText(texto != null ? texto : "", false);
    }

    // ------------------------------------------------------------------
    // Errores de validación
    // ------------------------------------------------------------------

    /** Quita el mensaje de error de los campos indicados. */
    public static void limpiarErrores(@NonNull TextInputLayout... campos) {
        for (TextInputLayout campo : campos) {
            if (campo != null) {
                campo.setError(null);
            }
        }
    }

    /**
     * Marca en rojo cada campo que el backend reportó en un 422
     * ("errores": [{"campo": "peso_kg", "mensaje": "Debe ser mayor que 0"}]).
     *
     * @param campos mapa nombre del campo en la API (snake_case) -> su TextInputLayout
     * @return true si marcó al menos un campo; si es false, muestre error.getMensaje() en un Snackbar
     */
    public static boolean marcarErroresDeCampo(@Nullable ApiError error, @NonNull Map<String, TextInputLayout> campos) {
        if (error == null) {
            return false;
        }
        return marcarErrores(error.getErrores(), campos);
    }

    /**
     * Marca en rojo los campos de un mapa campo -> mensaje. Lo usan los validadores locales
     * (RecoleccionValidador, MonitoreoValidador, LoteValidador), que usan los mismos nombres
     * de campo que la API, y marcarErroresDeCampo() con los errores del backend.
     *
     * @return true si marcó al menos un campo
     */
    public static boolean marcarErrores(@Nullable Map<String, String> errores,
                                        @NonNull Map<String, TextInputLayout> campos) {
        if (errores == null) {
            return false;
        }
        boolean marcoAlguno = false;
        for (Map.Entry<String, String> entrada : errores.entrySet()) {
            TextInputLayout campo = campos.get(entrada.getKey());
            if (campo != null) {
                campo.setError(entrada.getValue());
                marcoAlguno = true;
            }
        }
        return marcoAlguno;
    }
}
