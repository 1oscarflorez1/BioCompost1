package com.biocompost.app.util;

import java.math.RoundingMode;
import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.TimeZone;

/**
 * Formatos para mostrar datos en pantalla, iguales a los del frontend web (formato de Colombia:
 * coma decimal y punto de miles). Todos los métodos aceptan null y en ese caso devuelven "—".
 *
 * IMPORTANTE: no use java.time (no existe en Android 7, minSdk 24). Aquí se usan
 * SimpleDateFormat y TimeZone.
 *
 * Ejemplos:
 *   Formatos.fecha("2026-10-05")            -> "05/10/2026"
 *   Formatos.fecha("2026-10-05T14:30:00")   -> "05/10/2026"
 *   Formatos.kg(1234.5)                     -> "1.234,5 kg"
 *   Formatos.toneladas(40.37)               -> "40,37 t"
 *   Formatos.porcentaje(34.8)               -> "34,8 %"
 *   Formatos.mes("2026-10")                 -> "oct 2026"
 *   Formatos.etiquetaFase("TERMOFILICA")    -> "Termofílica"
 *   Formatos.etiqueta("PLAZA_MERCADO")      -> "Plaza de mercado"
 */
public final class Formatos {

    /** Lo que se muestra cuando no hay dato. */
    public static final String SIN_DATO = "—";

    private static final Locale COLOMBIA = Locale.forLanguageTag("es-CO");

    private static final String[] MESES = {
            "ene", "feb", "mar", "abr", "may", "jun", "jul", "ago", "sep", "oct", "nov", "dic"
    };

    /** Códigos cuyo texto lleva tilde o palabras extra (el resto se arma automáticamente en etiqueta()). */
    private static final Map<String, String> ETIQUETAS_CON_TILDE = new HashMap<>();

    static {
        ETIQUETAS_CON_TILDE.put("MESOFILICA", "Mesofílica");
        ETIQUETAS_CON_TILDE.put("TERMOFILICA", "Termofílica");
        ETIQUETAS_CON_TILDE.put("ENFRIAMIENTO", "Enfriamiento");
        ETIQUETAS_CON_TILDE.put("MADURACION", "Maduración");
        ETIQUETAS_CON_TILDE.put("FINALIZADA", "Finalizada");
        ETIQUETAS_CON_TILDE.put("ESTIERCOL", "Estiércol");
        ETIQUETAS_CON_TILDE.put("ESTANDAR", "Estándar");
        // Igual que la página web (ETIQUETAS en frontend/js/ui.js), con "de" en medio
        ETIQUETAS_CON_TILDE.put("PLAZA_MERCADO", "Plaza de mercado");
    }

    private Formatos() {
    }

    // ------------------------------------------------------------------
    // Fechas
    // ------------------------------------------------------------------

    /**
     * "yyyy-MM-dd" (o "yyyy-MM-ddTHH:mm:ss") -> "dd/MM/yyyy".
     * Solo toma los 10 primeros caracteres, así no hay corrimientos por zona horaria.
     */
    public static String fecha(String iso) {
        if (esVacio(iso)) {
            return SIN_DATO;
        }
        String texto = iso.trim();
        if (texto.length() > 10) {
            texto = texto.substring(0, 10);
        }
        String[] partes = texto.split("-");
        if (partes.length != 3 || partes[0].length() != 4) {
            return iso; // formato desconocido: se muestra tal cual
        }
        return partes[2] + "/" + partes[1] + "/" + partes[0];
    }

    /** "2026-10" -> "oct 2026" (también acepta "2026-10-05"). */
    public static String mes(String yyyyMm) {
        if (esVacio(yyyyMm)) {
            return SIN_DATO;
        }
        String[] partes = yyyyMm.trim().split("-");
        if (partes.length >= 2) {
            try {
                int numeroMes = Integer.parseInt(partes[1]);
                if (numeroMes >= 1 && numeroMes <= 12) {
                    return MESES[numeroMes - 1] + " " + partes[0];
                }
            } catch (NumberFormatException e) {
                // se devuelve el texto original
            }
        }
        return yyyyMm;
    }

    /** Fecha de hoy en la zona horaria del celular, como la espera la API: "yyyy-MM-dd". */
    public static String hoyIso() {
        SimpleDateFormat formato = new SimpleDateFormat("yyyy-MM-dd", Locale.US);
        formato.setTimeZone(TimeZone.getDefault());
        return formato.format(new Date());
    }

    /**
     * Convierte la selección de un MaterialDatePicker (milisegundos en UTC) a "yyyy-MM-dd".
     * Se usa UTC porque el selector entrega la medianoche UTC del día elegido; con la zona local
     * de Colombia (UTC-5) la fecha quedaría un día antes.
     */
    public static String isoDesdeUtcMillis(long millis) {
        SimpleDateFormat formato = new SimpleDateFormat("yyyy-MM-dd", Locale.US);
        formato.setTimeZone(TimeZone.getTimeZone("UTC"));
        return formato.format(new Date(millis));
    }

    // ------------------------------------------------------------------
    // Números
    // ------------------------------------------------------------------

    /** 1234.5 -> "1.234,5 kg" (hasta 2 decimales). */
    public static String kg(Double valor) {
        return valor == null ? SIN_DATO : numero(valor, 2) + " kg";
    }

    /** 40.3725 -> "40,37 t" (hasta 2 decimales). */
    public static String toneladas(Double valor) {
        return valor == null ? SIN_DATO : numero(valor, 2) + " t";
    }

    /** 34.83 -> "34,8 %" (hasta 1 decimal). El valor ya viene en porcentaje (no se multiplica por 100). */
    public static String porcentaje(Double valor) {
        return valor == null ? SIN_DATO : numero(valor, 1) + " %";
    }

    /** 12345 -> "12.345". */
    public static String entero(Integer valor) {
        return valor == null ? SIN_DATO : numero(valor.doubleValue(), 0);
    }

    /**
     * Número con punto de miles, coma decimal y como máximo maxDecimales decimales
     * (no rellena con ceros: 2.0 -> "2", 2.5 -> "2,5").
     */
    public static String numero(Double valor, int maxDecimales) {
        if (valor == null || valor.isNaN() || valor.isInfinite()) {
            return SIN_DATO;
        }
        // Se fijan los separadores para que el resultado sea igual en cualquier versión de Android
        DecimalFormatSymbols simbolos = DecimalFormatSymbols.getInstance(COLOMBIA);
        simbolos.setDecimalSeparator(',');
        simbolos.setGroupingSeparator('.');
        simbolos.setMinusSign('-');

        DecimalFormat formato = new DecimalFormat("#,##0", simbolos);
        formato.setMinimumFractionDigits(0);
        formato.setMaximumFractionDigits(Math.max(0, maxDecimales));
        formato.setRoundingMode(RoundingMode.HALF_UP);

        String texto = formato.format(valor.doubleValue());
        return "-0".equals(texto) ? "0" : texto; // evita mostrar "-0" al redondear negativos pequeños
    }

    // ------------------------------------------------------------------
    // Códigos de la base de datos
    // ------------------------------------------------------------------

    /** "MESOFILICA" -> "Mesofílica", "TERMOFILICA" -> "Termofílica", "MADURACION" -> "Maduración"... */
    public static String etiquetaFase(String fase) {
        return etiqueta(fase);
    }

    /**
     * Convierte un código de la base de datos en texto legible:
     * "PLAZA_MERCADO" -> "Plaza de mercado", "FRUTAS" -> "Frutas", "ESTIERCOL" -> "Estiércol".
     */
    public static String etiqueta(String codigo) {
        if (esVacio(codigo)) {
            return SIN_DATO;
        }
        String limpio = codigo.trim();
        String conTilde = ETIQUETAS_CON_TILDE.get(limpio.toUpperCase(Locale.ROOT));
        if (conTilde != null) {
            return conTilde;
        }
        String texto = limpio.replace('_', ' ').toLowerCase(COLOMBIA);
        return Character.toUpperCase(texto.charAt(0)) + texto.substring(1);
    }

    private static boolean esVacio(String texto) {
        return texto == null || texto.trim().isEmpty();
    }
}
