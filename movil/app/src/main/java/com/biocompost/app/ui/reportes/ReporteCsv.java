package com.biocompost.app.ui.reportes;

import com.biocompost.app.data.remote.dto.ReporteMensualDto;
import com.biocompost.app.data.remote.dto.ReporteMesDto;
import com.biocompost.app.data.remote.dto.ReporteProveedorDto;
import com.biocompost.app.util.Formatos;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Arma los archivos CSV de los dos reportes, IGUALES a los que descarga la página web
 * (frontend/js/reportes.js y UI.exportarCSV en frontend/js/ui.js):
 *   - Separador ";" y cada celda entre comillas dobles (las comillas internas se duplican).
 *   - Líneas separadas con CRLF ("\r\n") y BOM UTF-8 al inicio, para que Excel muestre las tildes.
 *   - Números "planos": punto decimal, sin separador de miles y sin notación científica.
 *
 * Es Java puro (sin clases de Android): se prueba en ReporteCsvTest. Guardar el archivo lo hace
 * ui/common/DescargaArchivos.
 */
public final class ReporteCsv {

    /** Marca de orden de bytes (U+FEFF): le indica a Excel que el archivo está en UTF-8. Se arma con
     * (char) 0xFEFF para no dejar el carácter escrito en el código (lint lo marca como error). */
    public static final String BOM = String.valueOf((char) 0xFEFF);
    public static final String SEPARADOR = ";";
    public static final String FIN_DE_LINEA = "\r\n";

    /** Máximo de decimales de los números (la API ya los envía redondeados; esto solo limpia errores de coma flotante). */
    private static final int MAX_DECIMALES = 6;

    private static final String[] COLUMNAS_MENSUAL = {
            "Mes", "Recolecciones", "Residuo desviado (t)", "Residuo rechazado (t)",
            "Lotes producidos", "Abono producido (kg)"
    };

    private static final String[] COLUMNAS_PROVEEDORES = {
            "Proveedor", "Tipo", "Municipio", "Recolecciones", "Aprovechado (kg)", "Rechazado (kg)",
            "% del total"
    };

    private ReporteCsv() {
        // Solo métodos estáticos
    }

    /** Un archivo listo para guardar: nombre sugerido ("reporte_mensual_2026.csv") y su contenido. */
    public static final class Archivo {
        public final String nombre;
        public final String contenido;

        public Archivo(String nombre, String contenido) {
            this.nombre = nombre;
            this.contenido = contenido;
        }
    }

    // ------------------------------------------------------------------
    // Consolidado mensual
    // ------------------------------------------------------------------

    /** Nombre del archivo del consolidado: "reporte_mensual_2026.csv" (igual que en la web). */
    public static String nombreMensual(Integer anio) {
        return "reporte_mensual_" + (anio != null ? anio : "") + ".csv";
    }

    /** CSV del consolidado mensual: una fila por mes, en el orden en que los envió la API. */
    public static String mensual(ReporteMensualDto reporte) {
        List<String[]> filas = new ArrayList<>();
        List<ReporteMesDto> meses = reporte != null && reporte.meses != null
                ? reporte.meses : Collections.<ReporteMesDto>emptyList();
        for (ReporteMesDto mes : meses) {
            if (mes == null) {
                continue;
            }
            filas.add(new String[]{
                    texto(mes.mes), // "2026-03" tal cual llega (la web tampoco lo convierte)
                    entero(mes.numRecolecciones),
                    numero(mes.toneladasDesviadas),
                    numero(mes.toneladasRechazadas),
                    entero(mes.numLotes),
                    numero(mes.kgAbonoProducido)
            });
        }
        return armar(COLUMNAS_MENSUAL, filas);
    }

    // ------------------------------------------------------------------
    // Aporte por proveedor
    // ------------------------------------------------------------------

    /** Nombre del archivo del aporte por proveedor: "reporte_proveedores_2026-01-01_2026-12-07.csv". */
    public static String nombreProveedores(String desde, String hasta) {
        return "reporte_proveedores_" + texto(desde) + "_" + texto(hasta) + ".csv";
    }

    /**
     * CSV del aporte por proveedor. "% del total" es lo que aportó cada proveedor (kg aprovechados)
     * sobre la suma de todos los de la lista, con un decimal (0.0 si la suma es cero), como en la web.
     */
    public static String proveedores(List<ReporteProveedorDto> lista) {
        List<ReporteProveedorDto> proveedores = lista != null
                ? lista : Collections.<ReporteProveedorDto>emptyList();
        double total = 0;
        for (ReporteProveedorDto p : proveedores) {
            if (p != null && p.kgAprovechados != null) {
                total += p.kgAprovechados;
            }
        }
        List<String[]> filas = new ArrayList<>();
        for (ReporteProveedorDto p : proveedores) {
            if (p == null) {
                continue;
            }
            double aprovechados = p.kgAprovechados != null ? p.kgAprovechados : 0;
            filas.add(new String[]{
                    texto(p.proveedor),
                    tipo(p.tipoProveedor),
                    texto(p.municipio),
                    entero(p.numRecolecciones),
                    numero(p.kgAprovechados),
                    numero(p.kgRechazados),
                    porcentaje(aprovechados, total)
            });
        }
        return armar(COLUMNAS_PROVEEDORES, filas);
    }

    // ------------------------------------------------------------------
    // Formato de cada celda (públicos para las pruebas)
    // ------------------------------------------------------------------

    /** Encierra el texto entre comillas y duplica las comillas internas: Dijo "hola" -> "Dijo ""hola""". */
    public static String celda(String valor) {
        return "\"" + texto(valor).replace("\"", "\"\"") + "\"";
    }

    /**
     * Número como lo escribe la web: 1250.5, 1250, 0.3 (sin ceros sobrantes, punto decimal, sin
     * separador de miles ni notación científica). Vacío si no hay dato.
     */
    public static String numero(Double valor) {
        if (valor == null || valor.isNaN() || valor.isInfinite()) {
            return "";
        }
        // BigDecimal.valueOf usa la representación más corta del double ("1250.5", no 1250.4999...)
        BigDecimal limpio = BigDecimal.valueOf(valor).setScale(MAX_DECIMALES, RoundingMode.HALF_UP);
        if (limpio.signum() == 0) {
            return "0"; // también evita "-0" y "0E-6"
        }
        return limpio.stripTrailingZeros().toPlainString();
    }

    /** Porcentaje de parte sobre total con un decimal ("12.5"), como toFixed(1) de JavaScript. */
    public static String porcentaje(double parte, double total) {
        if (total == 0 || Double.isNaN(total) || Double.isInfinite(total)) {
            return "0.0";
        }
        double valor = parte / total * 100;
        if (Double.isNaN(valor) || Double.isInfinite(valor)) {
            return "0.0";
        }
        // new BigDecimal(double) usa el valor binario exacto, igual que toFixed: así redondean igual
        BigDecimal redondeado = new BigDecimal(valor).setScale(1, RoundingMode.HALF_UP);
        if (redondeado.signum() == 0) {
            return "0.0";
        }
        return redondeado.toPlainString();
    }

    private static String entero(Integer valor) {
        return valor != null ? String.valueOf(valor) : "";
    }

    /** Mismo texto que muestra la app para el tipo ("PLAZA_MERCADO" -> "Plaza de mercado"); vacío si no hay. */
    private static String tipo(String codigo) {
        return codigo == null || codigo.trim().isEmpty() ? "" : Formatos.etiqueta(codigo);
    }

    private static String texto(String valor) {
        return valor != null ? valor : "";
    }

    /** Encabezado + filas, cada celda entre comillas, separadas por ";" y "\r\n", con BOM al inicio. */
    private static String armar(String[] columnas, List<String[]> filas) {
        StringBuilder csv = new StringBuilder(BOM);
        agregarLinea(csv, columnas);
        for (String[] fila : filas) {
            csv.append(FIN_DE_LINEA);
            agregarLinea(csv, fila);
        }
        return csv.toString();
    }

    private static void agregarLinea(StringBuilder csv, String[] celdas) {
        for (int i = 0; i < celdas.length; i++) {
            if (i > 0) {
                csv.append(SEPARADOR);
            }
            csv.append(celda(celdas[i]));
        }
    }
}
