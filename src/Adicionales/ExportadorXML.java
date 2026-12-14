/*
 * Click nbfs://nbhost/SystemFileSystem/Templates/Licenses/license-default.txt to change this license
 * Click nbfs://nbhost/SystemFileSystem/Templates/Classes/Class.java to edit this template
 */
package Adicionales;

import Archivos.Campo;
import Archivos.Registro;
import java.io.BufferedInputStream;
import java.io.BufferedWriter;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStreamWriter;
import java.net.URI;
import java.net.URISyntaxException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import java.text.Normalizer;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.HashSet;
import java.util.Locale;
import java.util.Set;
import java.util.Vector;
import javax.xml.XMLConstants;
import javax.xml.stream.XMLOutputFactory;
import javax.xml.stream.XMLStreamException;
import javax.xml.stream.XMLStreamWriter;
import javax.xml.transform.stream.StreamSource;
import javax.xml.validation.Schema;
import javax.xml.validation.SchemaFactory;
import javax.xml.validation.Validator;
import org.xml.sax.SAXException;

/**
 * Exportador de registros a formato XML en flujo estricto acompañado de su
 * esquema XSD generado dinámicamente a partir de la metadata y validado
 * automáticamente con StreamSource sin cargar un árbol DOM en memoria.
 */
public class ExportadorXML {

    public static final int TAM_LOTE_DEFECTO = 100;
    private static final int TAM_BUFFER_IO = 8192;
    private static final String NS_XSD = XMLConstants.W3C_XML_SCHEMA_NS_URI;
    private static final String NS_XSI = XMLConstants.W3C_XML_SCHEMA_INSTANCE_NS_URI;
    private static final DateTimeFormatter FORMATO_FECHA_XSD = DateTimeFormatter.ISO_LOCAL_DATE;

    public ResultadoExportacion exportar(FuenteExportacion fuente, File archivoDestinoXml) throws IOException {
        if (fuente == null) {
            throw new IllegalArgumentException("La fuente de exportación no puede ser null.");
        }
        if (archivoDestinoXml == null) {
            throw new IllegalArgumentException("El archivo de destino XML no puede ser null.");
        }

        Vector<Campo> campos = fuente.getCampos();
        if (campos == null || campos.isEmpty()) {
            throw new IllegalArgumentException("La fuente de exportación no contiene definición de campos.");
        }

        File destinoXml = normalizarExtensionXml(archivoDestinoXml);
        File carpetaDestino = destinoXml.getAbsoluteFile().getParentFile();
        if (carpetaDestino != null && !carpetaDestino.exists()) {
            if (!carpetaDestino.mkdirs() && !carpetaDestino.exists()) {
                throw new IOException("No se pudo crear la carpeta de destino: " + carpetaDestino.getAbsolutePath());
            }
        }

        File destinoXsd = derivarArchivoXsd(destinoXml);

        String etiquetaRaiz = obtenerEtiquetaRaiz(fuente.getNombreRaiz());
        String[] etiquetasCampos = generarEtiquetasCampos(campos);
        String[] tiposNormalizados = new String[campos.size()];

        for (int i = 0; i < campos.size(); i++) {
            Campo campo = campos.get(i);
            if (campo == null || campo.getNombre() == null || campo.getTipo() == null) {
                throw new IllegalArgumentException("Definición de campo inválida en la posición " + i + ".");
            }
            tiposNormalizados[i] = campo.getTipo().trim().toLowerCase(Locale.ROOT);
            obtenerTipoBaseXsd(tiposNormalizados[i], campo.getNombre());
        }

        File tempXsd = new File(carpetaDestino, destinoXsd.getName() + ".tmp");
        File tempXml = new File(carpetaDestino, destinoXml.getName() + ".tmp");

        long inicioNs = System.nanoTime();
        long registrosExportados = 0L;

        try {
            escribirEsquemaXsd(tempXsd, etiquetaRaiz, campos, etiquetasCampos, tiposNormalizados);

            String ubicacionRelativaXsd = codificarUbicacionRelativaXsd(destinoXsd.getName());
            registrosExportados = escribirDocumentoXmlEnFlujo(
                    tempXml,
                    etiquetaRaiz,
                    ubicacionRelativaXsd,
                    fuente,
                    campos,
                    etiquetasCampos,
                    tiposNormalizados
            );

            validarXmlContraXsdEnFlujo(tempXml, tempXsd);

            Files.move(
                    tempXsd.toPath(),
                    destinoXsd.toPath(),
                    StandardCopyOption.REPLACE_EXISTING
            );
            Files.move(
                    tempXml.toPath(),
                    destinoXml.toPath(),
                    StandardCopyOption.REPLACE_EXISTING
            );

            double tiempoMs = (System.nanoTime() - inicioNs) / 1_000_000.0;
            return new ResultadoExportacion(
                    "XML + XSD",
                    registrosExportados,
                    tiempoMs,
                    destinoXml,
                    destinoXsd,
                    true,
                    "XML validado exitosamente en flujo contra " + destinoXsd.getName()
            );

        } catch (IOException | RuntimeException ex) {
            limpiarTemporalSilencioso(tempXml);
            limpiarTemporalSilencioso(tempXsd);
            if (ex instanceof IOException) {
                throw (IOException) ex;
            }
            throw new IOException("Error durante la exportación XML/XSD: " + ex.getMessage(), ex);
        } finally {
            limpiarTemporalSilencioso(tempXml);
            limpiarTemporalSilencioso(tempXsd);
        }
    }

    public void validarXmlContraXsdEnFlujo(File archivoXml, File archivoXsd) throws IOException {
        if (archivoXml == null || !archivoXml.isFile()) {
            throw new IOException("No se encontró el archivo XML a validar.");
        }
        if (archivoXsd == null || !archivoXsd.isFile()) {
            throw new IOException("No se encontró el archivo de esquema XSD para validar.");
        }

        SchemaFactory factory = SchemaFactory.newInstance(NS_XSD);
        try (InputStream inXsd = new BufferedInputStream(new FileInputStream(archivoXsd), TAM_BUFFER_IO);
             InputStream inXml = new BufferedInputStream(new FileInputStream(archivoXml), TAM_BUFFER_IO)) {

            StreamSource fuenteXsd = new StreamSource(inXsd, archivoXsd.toURI().toASCIIString());
            Schema esquema = factory.newSchema(fuenteXsd);

            Validator validador = esquema.newValidator();
            StreamSource fuenteXml = new StreamSource(inXml, archivoXml.toURI().toASCIIString());
            validador.validate(fuenteXml);

        } catch (SAXException ex) {
            throw new IOException("Validación XSD fallida: " + ex.getMessage(), ex);
        }
    }

    private void escribirEsquemaXsd(
            File destinoXsd,
            String etiquetaRaiz,
            Vector<Campo> campos,
            String[] etiquetasCampos,
            String[] tiposNormalizados
    ) throws IOException {
        XMLOutputFactory outputFactory = XMLOutputFactory.newInstance();

        try (BufferedWriter buffer = new BufferedWriter(
                new OutputStreamWriter(new FileOutputStream(destinoXsd), StandardCharsets.UTF_8),
                TAM_BUFFER_IO
        )) {
            XMLStreamWriter xsd = outputFactory.createXMLStreamWriter(buffer);
            try {
                xsd.writeStartDocument("UTF-8", "1.0");
                xsd.writeCharacters("\n");

                xsd.writeStartElement("xs", "schema", NS_XSD);
                xsd.writeNamespace("xs", NS_XSD);
                xsd.writeAttribute("elementFormDefault", "qualified");
                xsd.writeCharacters("\n  ");

                xsd.writeStartElement("xs", "element", NS_XSD);
                xsd.writeAttribute("name", etiquetaRaiz);
                xsd.writeCharacters("\n    ");

                xsd.writeStartElement("xs", "complexType", NS_XSD);
                xsd.writeCharacters("\n      ");

                xsd.writeStartElement("xs", "sequence", NS_XSD);
                xsd.writeCharacters("\n        ");

                xsd.writeStartElement("xs", "element", NS_XSD);
                xsd.writeAttribute("name", "registro");
                xsd.writeAttribute("minOccurs", "0");
                xsd.writeAttribute("maxOccurs", "unbounded");
                xsd.writeCharacters("\n          ");

                xsd.writeStartElement("xs", "complexType", NS_XSD);
                xsd.writeCharacters("\n            ");

                xsd.writeStartElement("xs", "sequence", NS_XSD);

                for (int i = 0; i < campos.size(); i++) {
                    Campo campo = campos.get(i);
                    String etiquetaCampo = etiquetasCampos[i];
                    String tipoNorm = tiposNormalizados[i];
                    String tipoBaseXsd = obtenerTipoBaseXsd(tipoNorm, campo.getNombre());
                    boolean tieneRestriccionLongitud = "texto".equals(tipoNorm) && campo.getLongitudMaxima() > 0;

                    xsd.writeCharacters("\n              ");
                    xsd.writeStartElement("xs", "element", NS_XSD);
                    xsd.writeAttribute("name", etiquetaCampo);

                    if (!tieneRestriccionLongitud) {
                        xsd.writeAttribute("type", tipoBaseXsd);
                    }

                    xsd.writeAttribute("minOccurs", campo.isObligatorio() ? "1" : "0");
                    xsd.writeAttribute("maxOccurs", "1");

                    // Documentar nombre y tipo original del campo en la metadata
                    xsd.writeCharacters("\n                ");
                    xsd.writeStartElement("xs", "annotation", NS_XSD);
                    xsd.writeCharacters("\n                  ");
                    xsd.writeStartElement("xs", "documentation", NS_XSD);
                    xsd.writeCharacters(
                            limpiarCaracteresXml10("Campo: " + campo.getNombre() + " | Tipo: " + campo.getTipo())
                    );
                    xsd.writeEndElement(); // xs:documentation
                    xsd.writeCharacters("\n                ");
                    xsd.writeEndElement(); // xs:annotation

                    if (tieneRestriccionLongitud) {
                        xsd.writeCharacters("\n                ");
                        xsd.writeStartElement("xs", "simpleType", NS_XSD);
                        xsd.writeCharacters("\n                  ");
                        xsd.writeStartElement("xs", "restriction", NS_XSD);
                        xsd.writeAttribute("base", "xs:string");
                        xsd.writeCharacters("\n                    ");
                        xsd.writeEmptyElement("xs", "maxLength", NS_XSD);
                        xsd.writeAttribute("value", Integer.toString(campo.getLongitudMaxima()));
                        xsd.writeCharacters("\n                  ");
                        xsd.writeEndElement(); // xs:restriction
                        xsd.writeCharacters("\n                ");
                        xsd.writeEndElement(); // xs:simpleType
                    }

                    xsd.writeCharacters("\n              ");
                    xsd.writeEndElement(); // xs:element (campo)
                }

                xsd.writeCharacters("\n            ");
                xsd.writeEndElement(); // xs:sequence (campos)
                xsd.writeCharacters("\n          ");
                xsd.writeEndElement(); // xs:complexType (registro)
                xsd.writeCharacters("\n        ");
                xsd.writeEndElement(); // xs:element (registro)
                xsd.writeCharacters("\n      ");
                xsd.writeEndElement(); // xs:sequence (raiz)
                xsd.writeCharacters("\n    ");
                xsd.writeEndElement(); // xs:complexType (raiz)
                xsd.writeCharacters("\n  ");
                xsd.writeEndElement(); // xs:element (raiz)
                xsd.writeCharacters("\n");
                xsd.writeEndElement(); // xs:schema
                xsd.writeCharacters("\n");
                xsd.writeEndDocument();
                xsd.flush();
            } finally {
                xsd.close();
            }
            buffer.flush();
        } catch (XMLStreamException ex) {
            throw new IOException("Error al escribir el esquema XSD: " + ex.getMessage(), ex);
        }
    }

    private long escribirDocumentoXmlEnFlujo(
            File destinoXml,
            String etiquetaRaiz,
            String ubicacionRelativaXsd,
            FuenteExportacion fuente,
            Vector<Campo> campos,
            String[] etiquetasCampos,
            String[] tiposNormalizados
    ) throws IOException {
        XMLOutputFactory outputFactory = XMLOutputFactory.newInstance();
        final int cantidadCampos = campos.size();
        long registrosExportados = 0L;

        try (BufferedWriter buffer = new BufferedWriter(
                new OutputStreamWriter(new FileOutputStream(destinoXml), StandardCharsets.UTF_8),
                TAM_BUFFER_IO
        )) {
            XMLStreamWriter xml = outputFactory.createXMLStreamWriter(buffer);
            try {
                xml.writeStartDocument("UTF-8", "1.0");
                xml.writeCharacters("\n");

                xml.writeStartElement(etiquetaRaiz);
                xml.writeNamespace("xsi", NS_XSI);
                xml.writeAttribute("xsi", NS_XSI, "noNamespaceSchemaLocation", ubicacionRelativaXsd);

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

                        xml.writeCharacters("\n  ");
                        xml.writeStartElement("registro");

                        for (int c = 0; c < cantidadCampos; c++) {
                            Object valor = datos.get(c);
                            Campo campo = campos.get(c);

                            if (valor == null) {
                                if (campo.isObligatorio()) {
                                    throw new IOException("El campo obligatorio '" + campo.getNombre() + "' contiene un valor null.");
                                }
                                // Se omite la etiqueta para cumplir con minOccurs="0" en XSD
                                continue;
                            }

                            xml.writeCharacters("\n    ");
                            xml.writeStartElement(etiquetasCampos[c]);
                            xml.writeCharacters(formatearValorXml(tiposNormalizados[c], valor));
                            xml.writeEndElement();
                        }

                        xml.writeCharacters("\n  ");
                        xml.writeEndElement(); // registro
                        registrosExportados++;
                    }
                }

                xml.writeCharacters("\n");
                xml.writeEndElement(); // etiquetaRaiz
                xml.writeCharacters("\n");
                xml.writeEndDocument();
                xml.flush();
            } finally {
                xml.close();
            }
            buffer.flush();
        } catch (XMLStreamException ex) {
            throw new IOException("Error al escribir el documento XML en flujo: " + ex.getMessage(), ex);
        }

        return registrosExportados;
    }

    private static String obtenerTipoBaseXsd(String tipoNormalizado, String nombreCampo) {
        switch (tipoNormalizado) {
            case "texto":
                return "xs:string";
            case "entero":
                return "xs:int";
            case "decimal":
                return "xs:double";
            case "booleano":
                return "xs:boolean";
            case "fecha":
                return "xs:date";
            default:
                throw new IllegalArgumentException("Tipo de campo no soportado para XSD (" + nombreCampo + "): " + tipoNormalizado);
        }
    }

    private static String formatearValorXml(String tipoNormalizado, Object valor) {
        switch (tipoNormalizado) {
            case "texto":
                return limpiarCaracteresXml10(valor.toString());

            case "entero":
                if (valor instanceof Number) {
                    return Integer.toString(((Number) valor).intValue());
                }
                return Integer.toString(Integer.parseInt(valor.toString().trim()));

            case "decimal":
                double d = (valor instanceof Number)
                        ? ((Number) valor).doubleValue()
                        : Double.parseDouble(valor.toString().trim());
                if (Double.isNaN(d)) {
                    return "NaN";
                }
                if (d == Double.POSITIVE_INFINITY) {
                    return "INF";
                }
                if (d == Double.NEGATIVE_INFINITY) {
                    return "-INF";
                }
                return Double.toString(d);

            case "booleano":
                boolean b;
                if (valor instanceof Boolean) {
                    b = ((Boolean) valor).booleanValue();
                } else {
                    String s = valor.toString().trim();
                    b = "true".equalsIgnoreCase(s) || "1".equals(s);
                }
                return b ? "true" : "false";

            case "fecha":
                if (valor instanceof LocalDate) {
                    return ((LocalDate) valor).format(FORMATO_FECHA_XSD);
                }
                return limpiarCaracteresXml10(valor.toString().trim());

            default:
                return limpiarCaracteresXml10(valor.toString());
        }
    }

    public static String obtenerEtiquetaRaiz(String nombreRaiz) {
        String base = (nombreRaiz == null) ? "" : nombreRaiz.trim();
        if (base.toLowerCase(Locale.ROOT).endsWith(".dat") && base.length() > 4) {
            base = base.substring(0, base.length() - 4);
        }
        String etiqueta = sanitizarNCName(base, "registros");
        if ("registro".equalsIgnoreCase(etiqueta)) {
            etiqueta = "tabla_" + etiqueta;
        }
        return etiqueta;
    }

    public static String[] generarEtiquetasCampos(Vector<Campo> campos) {
        if (campos == null) {
            throw new IllegalArgumentException("La lista de campos no puede ser null.");
        }

        String[] resultado = new String[campos.size()];
        Set<String> usados = new HashSet<String>();

        for (int i = 0; i < campos.size(); i++) {
            Campo campo = campos.get(i);
            String nombreOriginal = (campo != null && campo.getNombre() != null) ? campo.getNombre() : "";
            String base = sanitizarNCName(nombreOriginal, "campo");

            String candidato = base;
            if (usados.contains(candidato)) {
                int sufijoInicial = (campo != null && campo.getId() >= 0) ? campo.getId() : (i + 1);
                candidato = base + "_" + sufijoInicial;
                int contador = 2;
                while (usados.contains(candidato)) {
                    candidato = base + "_" + contador;
                    contador++;
                }
            }

            usados.add(candidato);
            resultado[i] = candidato;
        }

        return resultado;
    }

    public static String sanitizarNCName(String nombre, String respaldo) {
        String valorRespaldo = (respaldo == null || respaldo.isEmpty()) ? "elemento" : respaldo;
        if (nombre == null || nombre.trim().isEmpty()) {
            return valorRespaldo;
        }

        String descompuesto = Normalizer.normalize(nombre.trim(), Normalizer.Form.NFD);
        StringBuilder limpio = new StringBuilder(descompuesto.length());
        boolean ultimoGuionBajo = false;

        for (int i = 0; i < descompuesto.length(); i++) {
            char c = descompuesto.charAt(i);
            int categoria = Character.getType(c);
            if (categoria == Character.NON_SPACING_MARK
                    || categoria == Character.COMBINING_SPACING_MARK
                    || categoria == Character.ENCLOSING_MARK) {
                continue;
            }

            boolean esAlfanumericoAscii = (c >= 'A' && c <= 'Z')
                    || (c >= 'a' && c <= 'z')
                    || (c >= '0' && c <= '9');

            if (esAlfanumericoAscii) {
                limpio.append(c);
                ultimoGuionBajo = false;
            } else if (!ultimoGuionBajo && limpio.length() > 0) {
                limpio.append('_');
                ultimoGuionBajo = true;
            }
        }

        while (limpio.length() > 0 && limpio.charAt(limpio.length() - 1) == '_') {
            limpio.setLength(limpio.length() - 1);
        }

        if (limpio.length() == 0) {
            return valorRespaldo;
        }

        char primero = limpio.charAt(0);
        boolean iniciaConLetra = (primero >= 'A' && primero <= 'Z') || (primero >= 'a' && primero <= 'z');
        if (!iniciaConLetra) {
            limpio.insert(0, '_');
        }

        if (limpio.length() >= 3 && limpio.substring(0, 3).equalsIgnoreCase("xml")) {
            limpio.insert(0, '_');
        }

        return limpio.toString();
    }

    private static String limpiarCaracteresXml10(String texto) {
        if (texto == null || texto.isEmpty()) {
            return "";
        }

        boolean requiereLimpieza = false;
        for (int i = 0; i < texto.length(); i++) {
            if (!esCaracterValidoXml10(texto.charAt(i))) {
                requiereLimpieza = true;
                break;
            }
        }

        if (!requiereLimpieza) {
            return texto;
        }

        StringBuilder sb = new StringBuilder(texto.length());
        for (int i = 0; i < texto.length(); i++) {
            char c = texto.charAt(i);
            if (esCaracterValidoXml10(c)) {
                sb.append(c);
            }
        }
        return sb.toString();
    }

    private static boolean esCaracterValidoXml10(char c) {
        return c == 0x09
                || c == 0x0A
                || c == 0x0D
                || (c >= 0x20 && c <= 0xD7FF)
                || (c >= 0xE000 && c <= 0xFFFD);
    }

    private static File normalizarExtensionXml(File archivo) {
        String nombre = archivo.getName();
        if (nombre.toLowerCase(Locale.ROOT).endsWith(".xml")) {
            return archivo;
        }
        File padre = archivo.getParentFile();
        return (padre != null) ? new File(padre, nombre + ".xml") : new File(nombre + ".xml");
    }

    public static File derivarArchivoXsd(File archivoXml) {
        File xmlNorm = normalizarExtensionXml(archivoXml);
        String nombre = xmlNorm.getName();
        String base = nombre.substring(0, nombre.length() - 4);
        File padre = xmlNorm.getParentFile();
        return (padre != null) ? new File(padre, base + ".xsd") : new File(base + ".xsd");
    }

    private static String codificarUbicacionRelativaXsd(String nombreArchivoXsd) {
        try {
            return new URI(null, null, nombreArchivoXsd, null).toASCIIString();
        } catch (URISyntaxException ex) {
            return nombreArchivoXsd.replace(" ", "%20");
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
