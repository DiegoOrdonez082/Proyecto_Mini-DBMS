/*
 * Click nbfs://nbhost/SystemFileSystem/Templates/Licenses/license-default.txt to change this license
 * Click nbfs://nbhost/SystemFileSystem/Templates/Classes/Class.java to edit this template
 */
package Adicionales;

import java.io.File;

/**
 * Resumen con los resultados y métricas de una operación de exportación.
 */
public class ResultadoExportacion {

    private final String formato;
    private final long registrosExportados;
    private final double tiempoEjecucionMs;
    private final File archivoExportado;
    private final File archivoEsquemaXsd;
    private final boolean validadoContraXsd;
    private final String detalleValidacion;

    public ResultadoExportacion(
            String formato,
            long registrosExportados,
            double tiempoEjecucionMs,
            File archivoExportado,
            File archivoEsquemaXsd,
            boolean validadoContraXsd,
            String detalleValidacion
    ) {
        this.formato = formato;
        this.registrosExportados = registrosExportados;
        this.tiempoEjecucionMs = tiempoEjecucionMs;
        this.archivoExportado = archivoExportado;
        this.archivoEsquemaXsd = archivoEsquemaXsd;
        this.validadoContraXsd = validadoContraXsd;
        this.detalleValidacion = detalleValidacion;
    }

    public String getFormato() {
        return formato;
    }

    public long getRegistrosExportados() {
        return registrosExportados;
    }

    public double getTiempoEjecucionMs() {
        return tiempoEjecucionMs;
    }

    public File getArchivoExportado() {
        return archivoExportado;
    }

    public File getArchivoEsquemaXsd() {
        return archivoEsquemaXsd;
    }

    public boolean isValidadoContraXsd() {
        return validadoContraXsd;
    }

    public String getDetalleValidacion() {
        return detalleValidacion;
    }

    public String generarResumen() {
        StringBuilder sb = new StringBuilder();
        sb.append("Formato: ").append(formato).append("\n");
        sb.append("Registros exportados: ").append(registrosExportados).append("\n");
        sb.append("Tiempo de ejecución: ").append(String.format("%.2f", tiempoEjecucionMs)).append(" ms\n");

        if (archivoExportado != null) {
            sb.append("Archivo generado: ").append(archivoExportado.getAbsolutePath()).append("\n");
        }

        if (archivoEsquemaXsd != null) {
            sb.append("Esquema XSD generado: ").append(archivoEsquemaXsd.getAbsolutePath()).append("\n");
            sb.append("Validación XSD: ").append(validadoContraXsd ? "VÁLIDO" : "INVÁLIDO");
            if (detalleValidacion != null && !detalleValidacion.isEmpty()) {
                sb.append(" (").append(detalleValidacion).append(")");
            }
        } else if (detalleValidacion != null && !detalleValidacion.isEmpty()) {
            sb.append("Detalle: ").append(detalleValidacion);
        }

        return sb.toString().trim();
    }

    @Override
    public String toString() {
        return generarResumen();
    }
}
