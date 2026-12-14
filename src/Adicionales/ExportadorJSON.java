/*
 * Click nbfs://nbhost/SystemFileSystem/Templates/Licenses/license-default.txt to change this license
 * Click nbfs://nbhost/SystemFileSystem/Templates/Classes/Class.java to edit this template
 */
package Adicionales;

import Archivos.Campo;
import Archivos.Registro;
import java.io.BufferedWriter;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.OutputStreamWriter;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.Locale;
import java.util.Vector;

/**
 * Exportador de registros a formato JSON (RFC 8259) en flujo estricto
 * utilizando BufferedWriter en UTF-8 sin acumular registros en memoria.
 */
public class ExportadorJSON {

    public static final int TAM_LOTE_DEFECTO = 100;
    private static final int TAM_BUFFER_IO = 8192;
    private static final char[] HEX = "0123456789abcdef".toCharArray();
    private static final DateTimeFormatter FORMATO_FECHA_ISO = DateTimeFormatter.ISO_LOCAL_DATE;

    public ResultadoExportacion exportar(FuenteExportacion fuente, File archivoDestino) throws IOException {
        if (fuente == null) {
            throw new IllegalArgumentException("La fuente de exportación no puede ser null.");
        }
        if (archivoDestino == null) {
            throw new IllegalArgumentException("El archivo de destino JSON no puede ser null.");
        }

        Vector<Campo> campos = fuente.getCampos();
        if (campos == null || campos.isEmpty()) {
            throw new IllegalArgumentException("La fuente de exportación no contiene definición de campos.");
        }

        File destinoFinal = normalizarExtensionJson(archivoDestino);
        File carpetaDestino = destinoFinal.getAbsoluteFile().getParentFile();
        if (carpetaDestino != null && !carpetaDestino.exists()) {
            if (!carpetaDestino.mkdirs() && !carpetaDestino.exists()) {
                throw new IOException("No se pudo crear la carpeta de destino: " + carpetaDestino.getAbsolutePath());
            }
        }

        final int cantidadCampos = campos.size();
        String[] clavesEscapadas = new String[cantidadCampos];
        String[] tiposNormalizados = new String[cantidadCampos];

        for (int i = 0; i < cantidadCampos; i++) {
            Campo campo = campos.get(i);
            if (campo == null || campo.getNombre() == null || campo.getTipo() == null) {
                throw new IllegalArgumentException("Definición de campo inválida en la posición " + i + ".");
            }
            clavesEscapadas[i] = escaparJson(campo.getNombre());
            tiposNormalizados[i] = campo.getTipo().trim().toLowerCase(Locale.ROOT);
            validarTipoSoportado(tiposNormalizados[i], campo.getNombre());
        }

        File archivoTemp = new File(carpetaDestino, destinoFinal.getName() + ".tmp");
        long inicioNs = System.nanoTime();
        long registrosExportados = 0L;

        try {
            try (BufferedWriter escritor = new BufferedWriter(
                    new OutputStreamWriter(new FileOutputStream(archivoTemp), StandardCharsets.UTF_8),
                    TAM_BUFFER_IO
            )) {
                escritor.write("[");

                boolean primerRegistro = true;
                Vector<Registro> lote;

                while ((lote = fuente.siguienteLote()) != null) {
                    for (int r = 0; r < lote.size(); r++) {
                        Registro registro = lote.get(r);
                        if (registro == null) {
                            continue;
                        }

                        Vector<Object> datos = registro.getDatos();
                        if (datos == null || datos.size() != cantidadCampos) {
                            throw new IOException("La cantidad de valores del registro no coincide con los campos definidos.");
                        }

                        if (!primerRegistro) {
                            escritor.write(",");
                        }
                        escritor.write("\n  {\n");

                        for (int c = 0; c < cantidadCampos; c++) {
                            escritor.write("    \"");
                            escritor.write(clavesEscapadas[c]);
                            escritor.write("\": ");

                            escribirValorJson(escritor, tiposNormalizados[c], datos.get(c));

                            if (c < cantidadCampos - 1) {
                                escritor.write(",");
                            }
                            escritor.write("\n");
                        }

                        escritor.write("  }");
                        primerRegistro = false;
                        registrosExportados++;
                    }
                }

                if (!primerRegistro) {
                    escritor.write("\n");
                }
                escritor.write("]\n");
                escritor.flush();
            }

            Files.move(
                    archivoTemp.toPath(),
                    destinoFinal.toPath(),
                    StandardCopyOption.REPLACE_EXISTING
            );

            double tiempoMs = (System.nanoTime() - inicioNs) / 1_000_000.0;
            return new ResultadoExportacion(
                    "JSON",
                    registrosExportados,
                    tiempoMs,
                    destinoFinal,
                    null,
                    false,
                    "Exportación JSON en flujo completada correctamente"
            );

        } catch (IOException | RuntimeException ex) {
            limpiarTemporalSilencioso(archivoTemp);
            if (ex instanceof IOException) {
                throw (IOException) ex;
            }
            throw new IOException("Error durante la exportación JSON: " + ex.getMessage(), ex);
        } finally {
            limpiarTemporalSilencioso(archivoTemp);
        }
    }

    private static File normalizarExtensionJson(File archivo) {
        String nombre = archivo.getName();
        if (nombre.toLowerCase(Locale.ROOT).endsWith(".json")) {
            return archivo;
        }
        File padre = archivo.getParentFile();
        return (padre != null) ? new File(padre, nombre + ".json") : new File(nombre + ".json");
    }

    private static void validarTipoSoportado(String tipo, String nombreCampo) {
        switch (tipo) {
            case "texto":
            case "entero":
            case "decimal":
            case "booleano":
            case "fecha":
                return;
            default:
                throw new IllegalArgumentException("Tipo de campo no soportado para exportación JSON (" + nombreCampo + "): " + tipo);
        }
    }

    private static void escribirValorJson(Writer escritor, String tipo, Object valor) throws IOException {
        if (valor == null) {
            escritor.write("null");
            return;
        }

        switch (tipo) {
            case "texto":
                escritor.write('"');
                escribirTextoEscapadoJson(escritor, valor.toString());
                escritor.write('"');
                break;

            case "entero":
                if (valor instanceof Number) {
                    escritor.write(Integer.toString(((Number) valor).intValue()));
                } else {
                    escritor.write(Integer.toString(Integer.parseInt(valor.toString().trim())));
                }
                break;

            case "decimal":
                double decimal = (valor instanceof Number)
                        ? ((Number) valor).doubleValue()
                        : Double.parseDouble(valor.toString().trim());
                if (Double.isFinite(decimal)) {
                    escritor.write(Double.toString(decimal));
                } else {
                    escritor.write("null");
                }
                break;

            case "booleano":
                boolean bool;
                if (valor instanceof Boolean) {
                    bool = ((Boolean) valor).booleanValue();
                } else {
                    String s = valor.toString().trim();
                    bool = "true".equalsIgnoreCase(s) || "1".equals(s);
                }
                escritor.write(bool ? "true" : "false");
                break;

            case "fecha":
                if (valor instanceof LocalDate) {
                    escritor.write('"');
                    escritor.write(((LocalDate) valor).format(FORMATO_FECHA_ISO));
                    escritor.write('"');
                } else {
                    escritor.write('"');
                    escribirTextoEscapadoJson(escritor, valor.toString());
                    escritor.write('"');
                }
                break;

            default:
                escritor.write('"');
                escribirTextoEscapadoJson(escritor, valor.toString());
                escritor.write('"');
                break;
        }
    }

    public static String escaparJson(String texto) {
        if (texto == null || texto.isEmpty()) {
            return "";
        }
        StringBuilder sb = new StringBuilder(texto.length() + 8);
        try {
            for (int i = 0; i < texto.length(); i++) {
                char c = texto.charAt(i);
                switch (c) {
                    case '"':
                        sb.append("\\\"");
                        break;
                    case '\\':
                        sb.append("\\\\");
                        break;
                    case '\b':
                        sb.append("\\b");
                        break;
                    case '\f':
                        sb.append("\\f");
                        break;
                    case '\n':
                        sb.append("\\n");
                        break;
                    case '\r':
                        sb.append("\\r");
                        break;
                    case '\t':
                        sb.append("\\t");
                        break;
                    default:
                        if (c < 0x20) {
                            sb.append("\\u00");
                            sb.append(HEX[(c >> 4) & 0x0F]);
                            sb.append(HEX[c & 0x0F]);
                        } else {
                            sb.append(c);
                        }
                        break;
                }
            }
        } catch (RuntimeException ex) {
            throw ex;
        }
        return sb.toString();
    }

    private static void escribirTextoEscapadoJson(Writer escritor, String texto) throws IOException {
        if (texto == null || texto.isEmpty()) {
            return;
        }
        for (int i = 0; i < texto.length(); i++) {
            char c = texto.charAt(i);
            switch (c) {
                case '"':
                    escritor.write("\\\"");
                    break;
                case '\\':
                    escritor.write("\\\\");
                    break;
                case '\b':
                    escritor.write("\\b");
                    break;
                case '\f':
                    escritor.write("\\f");
                    break;
                case '\n':
                    escritor.write("\\n");
                    break;
                case '\r':
                    escritor.write("\\r");
                    break;
                case '\t':
                    escritor.write("\\t");
                    break;
                default:
                    if (c < 0x20) {
                        escritor.write("\\u00");
                        escritor.write(HEX[(c >> 4) & 0x0F]);
                        escritor.write(HEX[c & 0x0F]);
                    } else {
                        escritor.write(c);
                    }
                    break;
            }
        }
    }

    private static void limpiarTemporalSilencioso(File temporal) {
        if (temporal != null) {
            try {
                Files.deleteIfExists(temporal.toPath());
            } catch (IOException ignorado) {
                // Limpieza defensiva silenciosa
            }
        }
    }
}
