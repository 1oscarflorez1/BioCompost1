package com.biocompost.app.ui.reportes;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import com.biocompost.app.data.remote.dto.ReporteMensualDto;
import com.biocompost.app.data.remote.dto.ReporteMesDto;
import com.biocompost.app.data.remote.dto.ReporteProveedorDto;

import org.junit.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

/**
 * Pruebas de ReporteCsv: los CSV deben salir iguales a los que descarga la página web
 * (separador ";", celdas entre comillas, CRLF, BOM UTF-8 y números con punto decimal).
 */
public class ReporteCsvTest {

    private static final String BOM = String.valueOf((char) 0xFEFF);
    private static final String ENCABEZADO_MENSUAL = "\"Mes\";\"Recolecciones\";\"Residuo desviado (t)\";"
            + "\"Residuo rechazado (t)\";\"Lotes producidos\";\"Abono producido (kg)\"";
    private static final String ENCABEZADO_PROVEEDORES = "\"Proveedor\";\"Tipo\";\"Municipio\";"
            + "\"Recolecciones\";\"Aprovechado (kg)\";\"Rechazado (kg)\";\"% del total\"";

    // ------------------------------------------------------------------
    // Consolidado mensual
    // ------------------------------------------------------------------

    @Test
    public void mensual_encabezadoYFilasConBomYCrlf() {
        ReporteMensualDto reporte = new ReporteMensualDto();
        reporte.anio = 2026;
        reporte.meses = Arrays.asList(
                mes("2026-01", 12, 3.25, 0.1, 2, 1250.5),
                mes("2026-02", 8, 1.0, 0.0, 0, 0.0));

        String csv = ReporteCsv.mensual(reporte);

        assertEquals(BOM + ENCABEZADO_MENSUAL
                + "\r\n\"2026-01\";\"12\";\"3.25\";\"0.1\";\"2\";\"1250.5\""
                + "\r\n\"2026-02\";\"8\";\"1\";\"0\";\"0\";\"0\"", csv);
    }

    @Test
    public void mensual_sinMeses_soloEncabezado() {
        ReporteMensualDto reporte = new ReporteMensualDto();
        reporte.anio = 2026;
        reporte.meses = new ArrayList<>();

        assertEquals(BOM + ENCABEZADO_MENSUAL, ReporteCsv.mensual(reporte));
        assertEquals(BOM + ENCABEZADO_MENSUAL, ReporteCsv.mensual(null));
    }

    @Test
    public void mensual_valoresNulos_quedanVacios() {
        ReporteMensualDto reporte = new ReporteMensualDto();
        reporte.meses = Collections.singletonList(mes("2026-03", null, null, null, null, null));

        assertEquals(BOM + ENCABEZADO_MENSUAL + "\r\n\"2026-03\";\"\";\"\";\"\";\"\";\"\"",
                ReporteCsv.mensual(reporte));
    }

    @Test
    public void mensual_nombreDeArchivo() {
        assertEquals("reporte_mensual_2026.csv", ReporteCsv.nombreMensual(2026));
    }

    // ------------------------------------------------------------------
    // Aporte por proveedor
    // ------------------------------------------------------------------

    @Test
    public void proveedores_encabezadoFilasYPorcentaje() {
        List<ReporteProveedorDto> lista = Arrays.asList(
                proveedor("Plaza Alameda", "PLAZA_MERCADO", "Cali", 10, 750.0, 25.5),
                proveedor("Restaurante Sabor", "RESTAURANTE", "Jamundí", 5, 250.0, 0.0));

        String csv = ReporteCsv.proveedores(lista);

        assertEquals(BOM + ENCABEZADO_PROVEEDORES
                + "\r\n\"Plaza Alameda\";\"Plaza de mercado\";\"Cali\";\"10\";\"750\";\"25.5\";\"75.0\""
                + "\r\n\"Restaurante Sabor\";\"Restaurante\";\"Jamundí\";\"5\";\"250\";\"0\";\"25.0\"", csv);
    }

    @Test
    public void proveedores_comillasYPuntoYComaEnElNombre() {
        List<ReporteProveedorDto> lista = Collections.singletonList(
                proveedor("Finca \"La Esperanza\"; sede 2", "FINCA", "Palmira", 1, 10.0, 0.0));

        String csv = ReporteCsv.proveedores(lista);

        assertTrue(csv.contains("\"Finca \"\"La Esperanza\"\"; sede 2\";"));
        // El ";" del nombre queda DENTRO de las comillas: la fila sigue teniendo 7 columnas
        String fila = csv.split("\r\n")[1];
        assertEquals(7, fila.split("\";\"", -1).length);
    }

    @Test
    public void proveedores_totalCero_porcentajeCero() {
        List<ReporteProveedorDto> lista = Arrays.asList(
                proveedor("A", "FINCA", "Cali", 1, 0.0, 3.0),
                proveedor("B", "FINCA", "Cali", 1, null, null));

        String csv = ReporteCsv.proveedores(lista);

        assertTrue(csv.endsWith("\"A\";\"Finca\";\"Cali\";\"1\";\"0\";\"3\";\"0.0\""
                + "\r\n\"B\";\"Finca\";\"Cali\";\"1\";\"\";\"\";\"0.0\""));
    }

    @Test
    public void proveedores_tipoNulo_quedaVacio() {
        List<ReporteProveedorDto> lista = Collections.singletonList(
                proveedor("A", null, null, 1, 10.0, 0.0));

        assertTrue(ReporteCsv.proveedores(lista).endsWith("\"A\";\"\";\"\";\"1\";\"10\";\"0\";\"100.0\""));
    }

    @Test
    public void proveedores_listaVacia_soloEncabezado() {
        assertEquals(BOM + ENCABEZADO_PROVEEDORES, ReporteCsv.proveedores(new ArrayList<>()));
        assertEquals(BOM + ENCABEZADO_PROVEEDORES, ReporteCsv.proveedores(null));
    }

    @Test
    public void proveedores_nombreDeArchivoConElRango() {
        assertEquals("reporte_proveedores_2026-01-01_2026-12-07.csv",
                ReporteCsv.nombreProveedores("2026-01-01", "2026-12-07"));
    }

    // ------------------------------------------------------------------
    // Formato de celdas y números
    // ------------------------------------------------------------------

    @Test
    public void celda_duplicaComillasYTextoNuloQuedaVacio() {
        assertEquals("\"Dijo \"\"hola\"\"\"", ReporteCsv.celda("Dijo \"hola\""));
        assertEquals("\"a;b\"", ReporteCsv.celda("a;b"));
        assertEquals("\"\"", ReporteCsv.celda(null));
    }

    @Test
    public void numero_puntoDecimalSinMilesNiNotacionCientifica() {
        assertEquals("1250.5", ReporteCsv.numero(1250.5));
        assertEquals("1250", ReporteCsv.numero(1250.0));
        assertEquals("1234567.89", ReporteCsv.numero(1234567.89));
        assertEquals("10000000", ReporteCsv.numero(1.0E7));
        assertEquals("0.001", ReporteCsv.numero(0.001));
        assertEquals("0.0001", ReporteCsv.numero(1.0E-4));
        assertEquals("-2.5", ReporteCsv.numero(-2.5));
        assertFalse(ReporteCsv.numero(123456789.123).contains("E"));
        assertFalse(ReporteCsv.numero(123456789.123).contains(","));
    }

    @Test
    public void numero_limpiaErroresDeComaFlotante() {
        assertEquals("0.3", ReporteCsv.numero(0.1 + 0.2));
        assertEquals("40.37", ReporteCsv.numero(40.370000000000005));
    }

    @Test
    public void numero_ceroYValoresSinDato() {
        assertEquals("0", ReporteCsv.numero(0.0));
        assertEquals("0", ReporteCsv.numero(-0.0));
        assertEquals("0", ReporteCsv.numero(1.0E-9));
        assertEquals("", ReporteCsv.numero(null));
        assertEquals("", ReporteCsv.numero(Double.NaN));
        assertEquals("", ReporteCsv.numero(Double.POSITIVE_INFINITY));
    }

    @Test
    public void porcentaje_unDecimalConPunto() {
        assertEquals("33.3", ReporteCsv.porcentaje(1, 3));
        assertEquals("66.7", ReporteCsv.porcentaje(2, 3));
        assertEquals("100.0", ReporteCsv.porcentaje(5, 5));
        assertEquals("12.5", ReporteCsv.porcentaje(1, 8));
        assertEquals("0.0", ReporteCsv.porcentaje(0, 10));
        assertEquals("0.0", ReporteCsv.porcentaje(1, 100000)); // 0.001 % redondea a 0.0
    }

    @Test
    public void porcentaje_totalCero() {
        assertEquals("0.0", ReporteCsv.porcentaje(0, 0));
        assertEquals("0.0", ReporteCsv.porcentaje(5, 0));
    }

    // ------------------------------------------------------------------
    // Ayudas
    // ------------------------------------------------------------------

    private static ReporteMesDto mes(String mes, Integer recolecciones, Double tDesviadas,
                                     Double tRechazadas, Integer lotes, Double kgAbono) {
        ReporteMesDto dto = new ReporteMesDto();
        dto.mes = mes;
        dto.numRecolecciones = recolecciones;
        dto.toneladasDesviadas = tDesviadas;
        dto.toneladasRechazadas = tRechazadas;
        dto.numLotes = lotes;
        dto.kgAbonoProducido = kgAbono;
        return dto;
    }

    private static ReporteProveedorDto proveedor(String nombre, String tipo, String municipio,
                                                 Integer recolecciones, Double aprovechados,
                                                 Double rechazados) {
        ReporteProveedorDto dto = new ReporteProveedorDto();
        dto.proveedor = nombre;
        dto.tipoProveedor = tipo;
        dto.municipio = municipio;
        dto.numRecolecciones = recolecciones;
        dto.kgAprovechados = aprovechados;
        dto.kgRechazados = rechazados;
        return dto;
    }
}
