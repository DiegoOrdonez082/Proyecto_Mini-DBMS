/*
 * Click nbfs://nbhost/SystemFileSystem/Templates/Licenses/license-default.txt to change this license
 * Click nbfs://nbhost/SystemFileSystem/Templates/Classes/Class.java to edit this template
 */
package GestionIO;

import Archivos.*;
import Indices.*;
import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Vector;
import java.util.Map;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;

/**
 *
 * @author PC
 */
public class Reconstructor {

    private Archivo archivoOriginal;
    private File rutaOriginal;
    private File rutaTemporal;

    private Archivo archivoTemporal;
    private Escritor escritorTemporal;

    private GestorRegistros gestorOriginal;
    private GestorRegistros gestorTemporal;

    private Encabezado encNuevo;
    private Encabezado encOriginal;

    private ArchivoIndice indiceOriginal;
    private File rutaIndiceTemporal;
    private Archivo archivoIndiceTemporal;
    private ArchivoIndice indiceTemporal;

    private Encabezado encTemporal;

    private File rutaIndiceOriginal;
    private File rutaRespaldo;
    private File rutaRespaldoIndice;

    private Map<Integer, ArchivoIndice> indicesSecundariosOriginales;
    private Map<Integer, ArchivoIndice> indicesSecundariosTemporales;
    
    private Map<Integer, File> rutasIndicesSecundariosOriginales;
    private Map<Integer, File> rutasIndicesSecundariosTemporales;
    private Map<Integer, Boolean> unicidadIndicesSecundarios;

    private Map<Integer, File> rutasRespaldoIndicesSecundarios;
    private Map<Integer, Archivo> archivosIndicesSecundariosTemporales;
    
    private boolean sustitucionIniciada = false;

    public Reconstructor(Archivo archivoOriginal, ArchivoIndice indiceOriginal, Encabezado encNuevo,
            Map<Integer, ArchivoIndice> indicesSecundariosOriginales) throws IOException {

        if (archivoOriginal == null || indiceOriginal == null || encNuevo == null || indicesSecundariosOriginales == null) {
            throw new IllegalArgumentException("Los argumentos no pueden ser nulos.");
        }

        this.archivoOriginal = archivoOriginal;
        this.rutaOriginal = archivoOriginal.getFile();
        this.encNuevo = encNuevo;

        try {
            Lector lectorEncabezado = new Lector(archivoOriginal);
            this.encOriginal = lectorEncabezado.leerEncabezado();
        } catch (IOException ex) {
            throw new IOException("Error al cargar el encabezado del archivo original: " + ex.getMessage());
        }

        this.indiceOriginal = indiceOriginal;
        this.gestorOriginal = new GestorRegistros(archivoOriginal, indiceOriginal, encOriginal);
        this.rutaIndiceOriginal = indiceOriginal.getFile();

        this.rutaRespaldo = new File(
                rutaOriginal.getParent(),
                rutaOriginal.getName() + ".bak"
        );

        this.rutaRespaldoIndice = new File(
                rutaIndiceOriginal.getParent(),
                rutaIndiceOriginal.getName() + ".bak"
        );

        this.indicesSecundariosOriginales
                = new LinkedHashMap<>(indicesSecundariosOriginales);

        this.indicesSecundariosTemporales = new LinkedHashMap<>();
        this.rutasRespaldoIndicesSecundarios = new HashMap<>();

        this.archivosIndicesSecundariosTemporales = new LinkedHashMap<>();
        
        this.rutasIndicesSecundariosOriginales = new LinkedHashMap<>();
        this.rutasIndicesSecundariosTemporales = new LinkedHashMap<>();
        this.unicidadIndicesSecundarios = new LinkedHashMap<>();

        validarIndicesSecundarios();
    }

    public class ResultadoReconstruccion {

        private final Archivo archivo;
        private final ArchivoIndice indice;
        private final GestorRegistros gestor;
        private final Encabezado encabezado;
        private final Map<Integer, ArchivoIndice> indicesSecundarios;

        public ResultadoReconstruccion(
                Archivo archivo,
                ArchivoIndice indice,
                GestorRegistros gestor,
                Encabezado encabezado,
                Map<Integer, ArchivoIndice> indicesSecundarios) {

            this.archivo = archivo;
            this.indice = indice;
            this.gestor = gestor;
            this.encabezado = encabezado;
            this.indicesSecundarios = indicesSecundarios;
        }

        public Archivo getArchivo() {
            return archivo;
        }

        public ArchivoIndice getIndice() {
            return indice;
        }

        public GestorRegistros getGestor() {
            return gestor;
        }

        public Encabezado getEncabezado() {
            return encabezado;
        }

        public Map<Integer, ArchivoIndice> getIndicesSecundarios() {
            return indicesSecundarios;
        }
    }

    private void sustituirArchivos() throws IOException {
        Path original = rutaOriginal.toPath();
        Path indiceOriginalPath = rutaIndiceOriginal.toPath();

        Path temporal = rutaTemporal.toPath();
        Path indiceTemporalPath = rutaIndiceTemporal.toPath();

        Path respaldo = rutaRespaldo.toPath();
        Path respaldoIndice = rutaRespaldoIndice.toPath();

        // Registrar las rutas de respaldo de los índices secundarios
        for (Map.Entry<Integer, File> entrada : rutasIndicesSecundariosOriginales.entrySet()) {

            int idCampo = entrada.getKey();
            File rutaIndice = entrada.getValue();

            File rutaBackup = new File(
                    rutaIndice.getParentFile(),
                    rutaIndice.getName() + ".bak"
            );

            rutasRespaldoIndicesSecundarios.put(idCampo, rutaBackup);
        }

        // Evitar sobrescribir respaldos anteriores.
        if (Files.exists(respaldo) || Files.exists(respaldoIndice)) {
            throw new IOException(
                    "Ya existen archivos de respaldo de una reconstrucción anterior."
            );
        }

        for (File backup : rutasRespaldoIndicesSecundarios.values()) {

            if (Files.exists(backup.toPath())) {
                throw new IOException(
                        "Ya existe un respaldo para uno de los índices secundarios."
                );
            }
        }

        List<Path> respaldosCreados = new ArrayList<>();
        List<Path> archivosInstalados = new ArrayList<>();

        sustitucionIniciada = true;
        
        try {
            // 1. Respaldar archivo de datos e índice primario.
            Files.move(original, respaldo);
            respaldosCreados.add(respaldo);

            Files.move(indiceOriginalPath, respaldoIndice);
            respaldosCreados.add(respaldoIndice);

            // 2. Respaldar todos los índices secundarios originales.
            for (Map.Entry<Integer, File> entrada : rutasIndicesSecundariosOriginales.entrySet()) {
                int idCampo = entrada.getKey();

                Path rutaIndice = entrada.getValue().toPath();

                Path rutaBackup
                        = rutasRespaldoIndicesSecundarios.get(idCampo).toPath();

                Files.move(rutaIndice, rutaBackup);
                respaldosCreados.add(rutaBackup);
            }

            // 3. Instalar archivo de datos e índice primario nuevos.
            Files.move(temporal, original);
            archivosInstalados.add(original);

            Files.move(indiceTemporalPath, indiceOriginalPath);
            archivosInstalados.add(indiceOriginalPath);

            // 4. Instalar únicamente los índices secundarios conservados.
            for (Map.Entry<Integer, File> entrada
                    : rutasIndicesSecundariosTemporales.entrySet()) {

                int idCampo = entrada.getKey();

                Path rutaTemporalSecundaria
                        = entrada.getValue().toPath();

                Path rutaOriginalSecundaria
                        = rutasIndicesSecundariosOriginales.get(idCampo).toPath();

                Files.move(rutaTemporalSecundaria, rutaOriginalSecundaria);

                archivosInstalados.add(rutaOriginalSecundaria);
            }

        } catch (IOException ex) {

            // Retirar todos los archivos nuevos instalados.
            for (Path archivo : archivosInstalados) {

                try {
                    Files.deleteIfExists(archivo);

                } catch (IOException eliminacion) {
                    ex.addSuppressed(eliminacion);
                }
            }

            // Restaurar los archivos originales.
            for (int i = respaldosCreados.size() - 1; i >= 0; i--) {

                Path backup = respaldosCreados.get(i);

                try {
                    Path destino = null;

                    if (backup.equals(respaldo)) {

                        destino = original;

                    } else if (backup.equals(respaldoIndice)) {

                        destino = indiceOriginalPath;

                    } else {

                        // Encontrar el destino del índice secundario.
                        for (Map.Entry<Integer, File> entrada
                                : rutasRespaldoIndicesSecundarios.entrySet()) {

                            if (entrada.getValue().toPath().equals(backup)) {

                                destino = rutasIndicesSecundariosOriginales
                                        .get(entrada.getKey())
                                        .toPath();

                                break;
                            }
                        }
                    }

                    if (destino != null && Files.exists(backup)) {
                        Files.move(backup, destino);
                    }

                } catch (IOException restauracion) {
                    ex.addSuppressed(restauracion);
                }
            }

            throw new IOException(
                    "No se pudo completar la sustitución de los archivos.",
                    ex
            );
        }
    }
    
    private void restaurarRespaldos(Exception error) {
        // Restaurar índices secundarios en orden inverso.
        List<Map.Entry<Integer, File>> secundarios
                = new ArrayList<>(rutasRespaldoIndicesSecundarios.entrySet());

        for (int i = secundarios.size() - 1; i >= 0; i--) {

            Map.Entry<Integer, File> entrada = secundarios.get(i);

            int idCampo = entrada.getKey();

            File respaldo = entrada.getValue();
            File original = rutasIndicesSecundariosOriginales.get(idCampo);

            restaurarArchivo(respaldo, original, error);
        }

        // Restaurar índice primario.
        restaurarArchivo(rutaRespaldoIndice, rutaIndiceOriginal, error);

        // Restaurar archivo de datos.
        restaurarArchivo(rutaRespaldo, rutaOriginal, error);
    }
    
    private void restaurarArchivo(File respaldo, File destino, Exception error) {
        if (respaldo == null || destino == null) {
            return;
        }

        Path rutaRespaldo = respaldo.toPath();
        Path rutaDestino = destino.toPath();

        try {

            // Si no existe respaldo, no hay nada que restaurar.
            if (!Files.exists(rutaRespaldo)) {
                return;
            }

            // Retirar el archivo reconstruido, si llegó a instalarse.
            Files.deleteIfExists(rutaDestino);

            // Recuperar el original.
            Files.move(rutaRespaldo, rutaDestino);

        } catch (IOException ex) {

            error.addSuppressed(
                    new IOException(
                            "No se pudo restaurar el archivo: "
                            + destino.getName(),
                            ex
                    )
            );
        }
    }
    
    private void limpiarTemporales(Exception error) {
        // Cerrar índice primario temporal
        if (indiceTemporal != null) {
            try {
                indiceTemporal.cerrar();

            } catch (IOException ex) {
                error.addSuppressed(ex);
            }

            indiceTemporal = null;

        }
        
        if (archivoIndiceTemporal != null) {
            try {
                if (archivoIndiceTemporal.estaAbierto()) {
                    archivoIndiceTemporal.cerrar();
                }

            } catch (IOException ex) {
                error.addSuppressed(ex);
            }
        }

        // Cerrar archivo de datos temporal
        if (archivoTemporal != null) {

            try {
                if (archivoTemporal.estaAbierto()) {
                    archivoTemporal.cerrar();
                }

            } catch (IOException ex) {
                error.addSuppressed(ex);
            }
        }

        // Cerrar y eliminar los índices secundarios temporales
        cerrarYEliminarIndicesSecundariosTemporales(error);

        // Eliminar archivo de datos temporal
        if (rutaTemporal != null) {

            try {
                Files.deleteIfExists(rutaTemporal.toPath());

            } catch (IOException ex) {
                error.addSuppressed(ex);
            }
        }

        // Eliminar índice primario temporal.
        if (rutaIndiceTemporal != null) {

            try {
                Files.deleteIfExists(rutaIndiceTemporal.toPath());

            } catch (IOException ex) {
                error.addSuppressed(ex);
            }
        }

        archivoTemporal = null;
        archivoIndiceTemporal = null;
        escritorTemporal = null;
        gestorTemporal = null;
    }
    
    private void eliminarRespaldos() throws IOException {
        IOException error = null;
        // Eliminar respaldo del archivo de datos.
        try {
            Files.deleteIfExists(rutaRespaldo.toPath());
        } catch (IOException ex) {
            error = ex;
        }

        // Eliminar respaldo del índice primario.
        try {
            Files.deleteIfExists(rutaRespaldoIndice.toPath());

        } catch (IOException ex) {

            if (error == null) {
                error = ex;
            } else {
                error.addSuppressed(ex);
            }
        }

        // Eliminar respaldos de índices secundarios.
        for (File respaldo : rutasRespaldoIndicesSecundarios.values()) {

            try {
                Files.deleteIfExists(respaldo.toPath());

            } catch (IOException ex) {

                if (error == null) {
                    error = ex;
                } else {
                    error.addSuppressed(ex);
                }
            }
        }

        if (error != null) {
            throw new IOException(
                    "La reconstrucción terminó correctamente, pero no se pudieron eliminar todos los respaldos.",
                    error
            );
        }
    }

    public ResultadoReconstruccion reconstruir() throws IOException {
        try {
            // Crear archivo de datos temporal.
            crearArchivoTemporal();

            // Crear índice primario temporal.
            crearIndiceTemporal();

            // Crear índices secundarios temporales.
            crearIndicesSecundariosTemporales();

            // Copiar y transformar los registros.
            copiarRegistros();

            // Reconstruir los índices secundarios.
            reconstruirIndicesSecundarios();

            // Guardar y cerrar el índice primario temporal.
            indiceTemporal.cerrar();
            indiceTemporal = null;

            // Cerrar el archivo de datos temporal.
            archivoTemporal.cerrar();

            // Cerrar todos los archivos originales.
            cerrarOriginales();

            // Sustituir los archivos originales por los nuevos.
            sustituirArchivos();

            // Abrir los archivos reconstruidos.
            ResultadoReconstruccion resultado
                    = abrirArchivosReconstruidos();

            // Eliminar respaldos después de comprobar que todos los archivos nuevos pudieron abrirse.
            try {
                eliminarRespaldos();

            } catch (IOException ex) {

                // La reconstrucción ya tuvo éxito.
                // No debemos revertirla por un problema al borrar respaldos.
                System.err.println(
                        "Advertencia: " + ex.getMessage()
                );

                for (Throwable suprimida : ex.getSuppressed()) {
                    System.err.println(suprimida.getMessage());
                }
            }

            return resultado;

        } catch (IOException | RuntimeException ex) {
            // Si la sustitución había comenzado, intentar recuperar los archivos originales desde sus respaldos.
            if (sustitucionIniciada) {
                restaurarRespaldos(ex);
            }

            // Cerrar y eliminar los temporales que hayan quedado.
            limpiarTemporales(ex);

            throw ex;
        }
    }
    
    public void reconstruirIndicePrimario(int grado) throws IOException {
        if (grado < 4 || grado > 16 || grado % 2 != 0) {
            throw new IllegalArgumentException("El grado debe ser par y estar entre 4 y 16.");
        }

        ArchivoIndice indiceNuevo = null;

        boolean respaldoCreado = false;
        boolean indiceInstalado = false;

        int gradoAnterior = encOriginal.getOrdenArbol();

        try {
            // 1. Preparar un encabezado con el nuevo grado.
            Encabezado encIndice = prepararEncabezado(encOriginal);
            encIndice.setOrdenArbol(grado);

            // 2. Crear el archivo temporal.
            File directorio = rutaIndiceOriginal.getAbsoluteFile().getParentFile();

            rutaIndiceTemporal = File.createTempFile(
                    rutaOriginal.getName() + ".",
                    ".idx.tmp",
                    directorio
            );

            archivoIndiceTemporal = new Archivo(rutaIndiceTemporal);

            if (!archivoIndiceTemporal.estaAbierto()) {
                throw new IOException("No se pudo abrir el índice temporal.");
            }

            // 3. Construir el índice nuevo.
            indiceNuevo = new ArchivoIndice(
                    archivoIndiceTemporal,
                    encIndice,
                    encIndice.getLlavePrimaria(),
                    true
            );

            indiceNuevo.reconstruirIndice(archivoOriginal);

            // 4. Guardar y cerrar el índice temporal.
            indiceNuevo.cerrar();
            indiceNuevo = null;

            // 5. Cerrar la referencia al índice original.
            indiceOriginal.cerrar();
            indiceOriginal = null;

            // 6. Comprobar que no exista un respaldo anterior.
            if (Files.exists(rutaRespaldoIndice.toPath())) {
                throw new IOException(
                        "Ya existe un respaldo del índice primario."
                );
            }

            // 7. Respaldar el índice original.
            Files.move(rutaIndiceOriginal.toPath(), rutaRespaldoIndice.toPath());

            respaldoCreado = true;

            // 8. Instalar el índice reconstruido.
            Files.move(rutaIndiceTemporal.toPath(), rutaIndiceOriginal.toPath());

            indiceInstalado = true;

            // 9. Actualizar el grado del encabezado del archivo de datos.
            encOriginal.setOrdenArbol(grado);

            Escritor escritor = new Escritor(archivoOriginal);
            escritor.escribirEncabezado(encOriginal);

            // El encabezado de trabajo también debe reflejar el nuevo grado.
            encNuevo.setOrdenArbol(grado);

            // 10. Verificar que el índice instalado pueda abrirse correctamente.
            Archivo archivoVerificacion = new Archivo(rutaIndiceOriginal);

            try {
                ArchivoIndice verificacion = new ArchivoIndice(
                        archivoVerificacion,
                        encIndice,
                        encIndice.getLlavePrimaria(),
                        true
                );

                verificacion.cerrar();

            } catch (IOException | RuntimeException ex) {

                if (archivoVerificacion.estaAbierto()) {
                    try {
                        archivoVerificacion.cerrar();
                    } catch (IOException cierre) {
                        ex.addSuppressed(cierre);
                    }
                }

                throw ex;
            }

            // 11. Eliminar el respaldo después de verificar el índice.
            try {
                Files.deleteIfExists(rutaRespaldoIndice.toPath());
            } catch (IOException ex) {
                // La reconstrucción ya terminó correctamente.
                System.err.println(
                        "Advertencia: no se pudo eliminar el respaldo del índice: "
                        + ex.getMessage()
                );
            }

        } catch (IOException | RuntimeException ex) {

            // Cerrar cualquier índice temporal que siga abierto.
            if (indiceNuevo != null) {
                try {
                    indiceNuevo.cerrar();
                } catch (IOException cierre) {
                    ex.addSuppressed(cierre);
                }
            }

            if (archivoIndiceTemporal != null
                    && archivoIndiceTemporal.estaAbierto()) {
                try {
                    archivoIndiceTemporal.cerrar();
                } catch (IOException cierre) {
                    ex.addSuppressed(cierre);
                }
            }

            // Retirar el índice nuevo si llegó a instalarse.
            if (indiceInstalado) {
                try {
                    Files.deleteIfExists(rutaIndiceOriginal.toPath());
                } catch (IOException eliminacion) {
                    ex.addSuppressed(eliminacion);
                }
            }

            // Restaurar el índice original.
            if (respaldoCreado) {
                try {
                    if (Files.exists(rutaRespaldoIndice.toPath())) {
                        Files.move(
                                rutaRespaldoIndice.toPath(),
                                rutaIndiceOriginal.toPath()
                        );
                    }
                } catch (IOException restauracion) {
                    ex.addSuppressed(restauracion);
                }
            }

            // Restaurar el grado anterior del encabezado de datos.
            encOriginal.setOrdenArbol(gradoAnterior);

            try {
                new Escritor(archivoOriginal).escribirEncabezado(encOriginal);
            } catch (IOException restauracion) {
                ex.addSuppressed(restauracion);
            }

            // Eliminar el temporal si todavía existe.
            try {
                if (rutaIndiceTemporal != null) {
                    Files.deleteIfExists(rutaIndiceTemporal.toPath());
                }
            } catch (IOException eliminacion) {
                ex.addSuppressed(eliminacion);
            }

            // Sincronizar el encabezado de trabajo con el estado anterior.
            encNuevo.setOrdenArbol(gradoAnterior);

            throw ex;
        }
    }

    private void cerrarOriginales() throws IOException {
        IOException error = null;

        try {
            indiceOriginal.cerrar();
        } catch (IOException ex) {
            error = ex;
        }

        for (ArchivoIndice indice : indicesSecundariosOriginales.values()) {
            try {
                indice.cerrar();
            } catch (IOException ex) {
                if (error == null) {
                    error = ex;
                } else {
                    error.addSuppressed(ex);
                }
            }
        }

        try {
            archivoOriginal.cerrar();
        } catch (IOException ex) {
            if (error == null) {
                error = ex;
            } else {
                error.addSuppressed(ex);
            }
        }

        if (error != null) {
            throw new IOException("No se pudieron cerrar los archivos originales.", error);
        }
    }

    private ResultadoReconstruccion abrirArchivosReconstruidos() throws IOException {
        Archivo nuevoArchivo = null;
        Archivo nuevoArchivoIndice = null;
        ArchivoIndice nuevoIndice = null;

        Map<Integer, ArchivoIndice> nuevosIndicesSecundarios = new LinkedHashMap<>();

        try {
            // Abrir el archivo de datos reconstruido.
            nuevoArchivo = new Archivo(rutaOriginal);

            if (!nuevoArchivo.estaAbierto()) {
                throw new IOException("No se pudo abrir el archivo reconstruido.");
            }

            // Abrir el índice primario reconstruido.
            nuevoArchivoIndice = new Archivo(rutaIndiceOriginal);

            if (!nuevoArchivoIndice.estaAbierto()) {
                throw new IOException("No se pudo abrir el índice reconstruido.");
            }

            nuevoIndice = new ArchivoIndice(
                    nuevoArchivoIndice,
                    encTemporal,
                    encTemporal.getLlavePrimaria(),
                    true
            );

            // Crear el gestor que administrará el índice primario.
            GestorRegistros nuevoGestor = new GestorRegistros(
                    nuevoArchivo,
                    nuevoIndice,
                    encTemporal
            );

            // Abrir los índices secundarios que sobrevivieron.
            for (Integer idCampo : rutasIndicesSecundariosTemporales.keySet()) {
                // La ruta original es ahora la ubicación del índice reconstruido.
                File rutaIndice = rutasIndicesSecundariosOriginales.get(idCampo);

                if (rutaIndice == null) {
                    throw new IOException(
                            "No se encontró la ruta original del índice secundario "
                            + idCampo
                    );
                }

                Archivo archivoIndice = new Archivo(rutaIndice);

                if (!archivoIndice.estaAbierto()) {
                    throw new IOException(
                            "No se pudo abrir el índice secundario del campo "
                            + idCampo
                    );
                }

                try {

                    Boolean unico = unicidadIndicesSecundarios.get(idCampo);

                    if (unico == null) {
                        throw new IOException(
                                "No se encontró la propiedad de unicidad del índice "
                                + idCampo
                        );
                    }

                    ArchivoIndice indiceSecundario = new ArchivoIndice(
                            archivoIndice,
                            encTemporal,
                            idCampo,
                            unico
                    );

                    // Registrar el índice en el nuevo gestor.
                    nuevoGestor.agregarIndiceSecundario(
                            idCampo,
                            indiceSecundario
                    );

                    nuevosIndicesSecundarios.put(
                            idCampo,
                            indiceSecundario
                    );

                } catch (IOException | RuntimeException ex) {

                    // Si falla la construcción, cerrar el archivo recién abierto.
                    try {
                        if (archivoIndice.estaAbierto()) {
                            archivoIndice.cerrar();
                        }
                    } catch (IOException cierre) {
                        ex.addSuppressed(cierre);
                    }

                    throw ex;
                }
            }

            return new ResultadoReconstruccion(
                    nuevoArchivo,
                    nuevoIndice,
                    nuevoGestor,
                    encTemporal,
                    nuevosIndicesSecundarios
            );

        } catch (IOException | RuntimeException ex) {

            // Cerrar todos los índices secundarios que ya se habían abierto.
            for (ArchivoIndice indiceSecundario
                    : nuevosIndicesSecundarios.values()) {

                try {
                    indiceSecundario.cerrar();

                } catch (IOException cierre) {
                    ex.addSuppressed(cierre);
                }
            }

            // Cerrar el índice primario.
            if (nuevoIndice != null) {

                try {
                    nuevoIndice.cerrar();

                } catch (IOException cierre) {
                    ex.addSuppressed(cierre);
                }

            } else if (nuevoArchivoIndice != null) {

                try {
                    if (nuevoArchivoIndice.estaAbierto()) {
                        nuevoArchivoIndice.cerrar();
                    }

                } catch (IOException cierre) {
                    ex.addSuppressed(cierre);
                }
            }

            // Cerrar el archivo de datos.
            if (nuevoArchivo != null) {

                try {
                    if (nuevoArchivo.estaAbierto()) {
                        nuevoArchivo.cerrar();
                    }

                } catch (IOException cierre) {
                    ex.addSuppressed(cierre);
                }
            }

            throw ex;
        }
    }

    public void crearArchivoTemporal() throws IOException {
        File directorio = rutaOriginal.getAbsoluteFile().getParentFile();

        rutaTemporal = File.createTempFile(rutaOriginal.getName() + ".", ".tmp", directorio);

        archivoTemporal = new Archivo(rutaTemporal);

        if (!archivoTemporal.estaAbierto()) {
            rutaTemporal.delete();
            throw new IOException("No se pudo crear el archivo temporal.");
        }

        try {
            archivoTemporal.truncar();
            encTemporal = prepararEncabezado(encNuevo);
            escritorTemporal = new Escritor(archivoTemporal);
            escritorTemporal.escribirEncabezado(encTemporal);
            validarEncabezado();

        } catch (IOException | RuntimeException ex) {
            archivoTemporal.cerrar();
            rutaTemporal.delete();

            archivoTemporal = null;
            escritorTemporal = null;

            throw ex;
        }
    }

    private void crearIndiceTemporal() throws IOException {
        File directorio = rutaOriginal.getAbsoluteFile().getParentFile();

        rutaIndiceTemporal = File.createTempFile(rutaOriginal.getName() + ".", ".idx.tmp", directorio);

        archivoIndiceTemporal = new Archivo(rutaIndiceTemporal);

        if (!archivoIndiceTemporal.estaAbierto()) {
            rutaIndiceTemporal.delete();
            throw new IOException("No se pudo crear el índice temporal.");
        }

        try {
            indiceTemporal = new ArchivoIndice(archivoIndiceTemporal, encTemporal, encTemporal.getLlavePrimaria(), true);
            gestorTemporal = new GestorRegistros(archivoTemporal, indiceTemporal, encTemporal);

        } catch (IOException | RuntimeException ex) {
            try {
                if (archivoIndiceTemporal.estaAbierto()) {
                    archivoIndiceTemporal.cerrar();
                }
            } catch (IOException cierre) {
                ex.addSuppressed(cierre);
            }

            try {
                Files.deleteIfExists(rutaIndiceTemporal.toPath());
            } catch (IOException eliminacion) {
                ex.addSuppressed(eliminacion);
            }

            archivoIndiceTemporal = null;
            indiceTemporal = null;
            gestorTemporal = null;

            throw ex;
        }
    }

    private void copiarRegistros() throws IOException {
        Lector lector = new Lector(archivoOriginal);

        int posicion = lector.leerLongitudEncabezado();
        long longitudArchivo = archivoOriginal.longitudArchivo();

        if (posicion < 0 || posicion > longitudArchivo) {
            throw new IOException("La longitud del encabezado original no es válida.");
        }

        int registrosCopiados = 0;

        while (posicion < longitudArchivo) {

            // Leer información básica del bloque.
            int tamanio = lector.leerTamanioBloque(posicion);
            char estado = (char) lector.leerEstado(posicion);

            // Comprobar que el bloque cabe dentro del archivo.
            if (tamanio < 5 || (long) posicion + tamanio > longitudArchivo) {
                throw new IOException("Se encontró un bloque físico inválido en el offset " + posicion);
            }

            if (estado == 'A') {
                // 2 bytes de tamaño + 1 de estado + 4 de longitud + 2 de boundary tag para bloque activo
                if (tamanio < 9) {
                    throw new IOException("Se encontró un registro activo demasiado pequeño.");
                }

                // Leer el registro lógico original
                Registro original = gestorOriginal.leerRegistro(posicion);

                if (original == null) {
                    throw new IOException("No se pudo leer el registro en el offset " + posicion);
                }

                // Adaptarlo a los cambios de los campos
                Registro transformado = transformarRegistro(original);

                // Insertarlo en el archivo temporal
                gestorTemporal.insertarRegistro(transformado);

                registrosCopiados++;

            } else if (estado == '*') {
                // Los bloques libres se omiten
                // El archivo temporal no conservará los espacios disponibles
                if (tamanio < 13) {
                    throw new IOException("Se encontró un bloque libre demasiado pequeño.");
                }

            } else {
                throw new IOException("Estado de bloque desconocido en el offset " + posicion);
            }

            // Avanzar al siguiente bloque
            posicion += tamanio;
        }

        if (posicion != longitudArchivo) {
            throw new IOException("El recorrido físico del archivo terminó en una posición inválida.");
        }

        // Comprobar que se copiaron todos los registros
        if (registrosCopiados != encOriginal.getRegistrosActivos()) {
            throw new IOException("La cantidad de registros copiados no coincide con el encabezado original.");
        }

        if (encTemporal.getRegistrosActivos() != registrosCopiados) {
            throw new IOException("La cantidad de registros del archivo temporal es inconsistente.");
        }
        
    }

    private Encabezado prepararEncabezado(Encabezado original) {
        Encabezado nuevo = new Encabezado();

        nuevo.setNombreArchivo(original.getNombreArchivo());
        nuevo.setLlavePrimaria(original.getLlavePrimaria());
        nuevo.setPoliticaAvail(original.getPoliticaAvail());

        nuevo.setCampos(new Vector<>(original.getCampos()));

        nuevo.setOrdenArbol(original.getOrdenArbol());
        nuevo.setIndiceUnico(original.getIndiceUnico());
        nuevo.setNombreArchivoIndice(original.getNombreArchivoIndice());

        nuevo.setCabeza(-1);
        nuevo.setRegistrosActivos(0);
        nuevo.setRegistrosEliminados(0);
        nuevo.setBytesLibres(0);

        nuevo.setSiguienteIdCampo(original.getSiguienteIdCampo());

        return nuevo;
    }

    private void validarEncabezado() throws IOException {
        Lector lector = new Lector(archivoTemporal);

        Encabezado encLeido = lector.leerEncabezado();

        if (!encLeido.getNombreArchivo().equals(encNuevo.getNombreArchivo())
                || encLeido.getLlavePrimaria() != encNuevo.getLlavePrimaria()
                || encLeido.getOrdenArbol() != encNuevo.getOrdenArbol()
                || encLeido.getIndiceUnico() != encNuevo.getIndiceUnico()
                || !encLeido.getNombreArchivoIndice().equals(
                        encNuevo.getNombreArchivoIndice())
                || !encLeido.getCampos().equals(encNuevo.getCampos())) {

            throw new IOException("El encabezado reconstruido no coincide.");
        }

        if (encLeido.getCabeza() != -1 || encLeido.getRegistrosActivos() != 0 || encLeido.getRegistrosEliminados() != 0
                || encLeido.getBytesLibres() != 0 || encLeido.getSiguienteIdCampo() != encNuevo.getSiguienteIdCampo()) {

            throw new IOException("Los metadatos físicos no fueron inicializados.");
        }
    }

    private void validarValor(Campo campo, Object valor) {
        if (valor == null) {
            if (campo.isObligatorio()) {
                throw new IllegalArgumentException("El campo obligatorio '" + campo.getNombre()
                        + "' contiene un valor nulo.");
            }
            return;
        }

        String tipo = campo.getTipo();

        boolean tipoValido;

        switch (tipo) {
            case "Entero":
                tipoValido = valor instanceof Integer;
                break;

            case "Decimal":
                tipoValido = valor instanceof Double;
                break;

            case "Texto":
                tipoValido = valor instanceof String;
                break;

            case "Fecha":
                tipoValido = valor instanceof LocalDate;
                break;

            case "Booleano":
                tipoValido = valor instanceof Boolean;
                break;

            default:
                throw new IllegalArgumentException("Tipo de campo desconocido: " + tipo);
        }

        if (!tipoValido) {
            throw new IllegalArgumentException("El valor del campo '" + campo.getNombre()
                    + "' no corresponde con su tipo.");
        }

        // Validar longitud máxima de texto en UTF-8
        if (tipo.equals("Texto")) {
            String texto = (String) valor;

            int longitud = texto.getBytes(StandardCharsets.UTF_8).length;

            if (longitud > campo.getLongitudMaxima()) {
                throw new IllegalArgumentException("El valor del campo '" + campo.getNombre() + "' supera su nueva longitud máxima.");
            }
        }
    }

    private Registro transformarRegistro(Registro original) {
        Vector<Object> datosOriginales = original.getDatos();
        Vector<Campo> camposOriginales = encOriginal.getCampos();
        Vector<Campo> camposNuevos = encNuevo.getCampos();

        Vector<Object> datosNuevos = new Vector<>();

        for (Campo campoNuevo : camposNuevos) {
            int indiceOriginal = buscarCampoPorId(campoNuevo.getId(), camposOriginales);

            if (indiceOriginal != -1) {
                // El campo ya existía
                Campo campoOriginal = camposOriginales.get(indiceOriginal);

                // No se permite conversiones entre tipos
                if (!campoOriginal.getTipo().equals(campoNuevo.getTipo())) {
                    throw new IllegalArgumentException("No se puede cambiar el tipo del campo: " + campoNuevo.getNombre());
                }

                Object valor = datosOriginales.get(indiceOriginal);

                // Si el campo ahora es obligatorio y el valor anterior era null, sustituirlo por su valor por defecto.
                if (valor == null && campoNuevo.isObligatorio()) {
                    valor = obtenerValorDefecto(campoNuevo);
                }
                
                validarValor(campoNuevo, valor);

                datosNuevos.add(valor);
            } else {
                // El campo es nuevo.
                if (campoNuevo.isObligatorio()) {
                    Object defecto = obtenerValorDefecto(campoNuevo);
                    validarValor(campoNuevo, defecto);
                    datosNuevos.add(defecto);
                } else {
                    datosNuevos.add(null);
                }
            }
        }

        return new Registro(datosNuevos);
    }

    private Object obtenerValorDefecto(Campo campo) {
        String defecto = campo.getValorDefecto();

        if (defecto == null) {
            throw new IllegalArgumentException(
                    "El campo obligatorio '" + campo.getNombre()
                    + "' no tiene un valor por defecto."
            );
        }

        try {
            switch (campo.getTipo()) {
                case "Entero":
                    return Integer.valueOf(defecto);

                case "Decimal":
                    return Double.valueOf(defecto);

                case "Texto":
                    return defecto;

                case "Fecha":
                    return LocalDate.parse(defecto, DateTimeFormatter.ofPattern("dd/MM/uuuu"));

                case "Booleano":
                    if (defecto.equalsIgnoreCase("true")) {
                        return true;
                    }

                    if (defecto.equalsIgnoreCase("false")) {
                        return false;
                    }

                    throw new IllegalArgumentException(
                            "Valor booleano por defecto inválido."
                    );

                default:
                    throw new IllegalArgumentException(
                            "Tipo de campo desconocido."
                    );
            }
        } catch (RuntimeException ex) {
            throw new IllegalArgumentException("El valor por defecto del campo '"
                    + campo.getNombre() + "' no es válido.",
                    ex
            );
        }
    }

    private int buscarCampoPorId(int id, Vector<Campo> campos) {
        for (int i = 0; i < campos.size(); i++) {
            if (campos.get(i).getId() == id) {
                return i;
            }
        }

        return -1;
    }

    private String obtenerNombreIndice(File archivoDatos, int idCampo) {
        String nombre = archivoDatos.getName();

        int punto = nombre.lastIndexOf('.');

        if (punto != -1) {
            nombre = nombre.substring(0, punto);
        }

        return nombre + "_" + idCampo + ".idx";
    }

    private static File obtenerRutaIndiceSecundario(File archivoDatos, int idCampo) {
        String nombre = archivoDatos.getName();

        int punto = nombre.lastIndexOf('.');

        if (punto != -1) {
            nombre = nombre.substring(0, punto);
        }

        return new File(archivoDatos.getAbsoluteFile().getParentFile(), nombre + "_" + idCampo + ".idx");
    }

    public static ArchivoIndice crearIndiceSecundario(Archivo archivoDatos, Encabezado enc, int idCampo) throws IOException {

        if (archivoDatos == null || enc == null || !archivoDatos.estaAbierto()) {
            throw new IllegalArgumentException("Los argumentos no pueden ser nulos y el archivo debe estar abierto.");
        }

        Campo campo = enc.getCampoPorId(idCampo);

        if (campo == null) {
            throw new IOException("El campo indicado no existe.");
        }

        if (idCampo == enc.getLlavePrimaria()) {
            throw new IOException("El campo indicado ya es la llave primaria.");
        }

        // Generar la ruta del índice secundario.
        File rutaIndice = obtenerRutaIndiceSecundario(
                archivoDatos.getFile(), idCampo
        );

        if (rutaIndice.exists()) {
            throw new IOException("Ya existe un índice para este campo.");
        }

        Archivo archivoIndice = null;

        try {
            if (!rutaIndice.createNewFile()) {
                throw new IOException("No se pudo crear el archivo de índice.");
            }

            archivoIndice = new Archivo(rutaIndice);

            if (!archivoIndice.estaAbierto()) {
                throw new IOException("No se pudo abrir el archivo de índice.");
            }

            // Crear el índice como no único
            ArchivoIndice indice = new ArchivoIndice(archivoIndice, enc, idCampo, false);

            // Construir el árbol usando los registros existentes.
            indice.reconstruirIndice(archivoDatos);

            // Devolverlo abierto para que el programa pueda utilizarlo.
            return indice;

        } catch (IOException | RuntimeException ex) {

            // No utilizar indice.cerrar(), porque guardaría el árbol posiblemente incompleto si ocurrió un error al construirlo.
            if (archivoIndice != null) {
                try {
                    archivoIndice.cerrar();
                } catch (IOException cierre) {
                    ex.addSuppressed(cierre);
                }
            }

            try {
                Files.deleteIfExists(rutaIndice.toPath());
            } catch (IOException eliminacion) {
                ex.addSuppressed(eliminacion);
            }

            throw ex;
        }
    }

    private void crearIndicesSecundariosTemporales() throws IOException {
        File directorio = rutaOriginal.getAbsoluteFile().getParentFile();

        try {
            for (Map.Entry<Integer, ArchivoIndice> entrada : indicesSecundariosOriginales.entrySet()) {
                int idCampo = entrada.getKey();

                // Comprobar si el índice todavía debe existir.
                if (!debeConservarIndiceSecundario(idCampo)) {
                    continue;
                }

                File rutaTemporalIndice = File.createTempFile(
                        rutaOriginal.getName() + "." + idCampo + ".",
                        ".idx.tmp",
                        directorio
                );

                // Guardar inmediatamente la ruta física.
                rutasIndicesSecundariosTemporales.put(
                        idCampo,
                        rutaTemporalIndice
                );

                Archivo archivo = new Archivo(rutaTemporalIndice);

                if (!archivo.estaAbierto()) {
                    throw new IOException(
                            "No se pudo abrir el índice secundario temporal del campo "
                            + idCampo
                    );
                }

                archivosIndicesSecundariosTemporales.put(idCampo, archivo);

                try {
                    boolean unico = unicidadIndicesSecundarios.get(idCampo);

                    ArchivoIndice indice = new ArchivoIndice(
                            archivo,
                            encTemporal,
                            idCampo,
                            unico
                    );

                    indicesSecundariosTemporales.put(idCampo, indice);

                } catch (IOException | RuntimeException ex) {

                    try {
                        if (archivo.estaAbierto()) {
                            archivo.cerrar();
                        }
                    } catch (IOException cierre) {
                        ex.addSuppressed(cierre);
                    }

                    throw ex;
                }
            }

        } catch (IOException | RuntimeException ex) {
            cerrarYEliminarIndicesSecundariosTemporales(ex);

            throw ex;
        }
    }

    private void reconstruirIndicesSecundarios() throws IOException {
        IOException error = null;

        for (Map.Entry<Integer, ArchivoIndice> entrada : indicesSecundariosTemporales.entrySet()) {
            int idCampo = entrada.getKey();
            ArchivoIndice indice = entrada.getValue();

            try {
                indice.reconstruirIndice(archivoTemporal);

            } catch (IOException | RuntimeException ex) {

                if (error == null) {
                    error = new IOException(
                            "Error al reconstruir el índice secundario del campo "
                            + idCampo,
                            ex
                    );
                } else {
                    error.addSuppressed(ex);
                }

            } finally {

                try {
                    indice.cerrar();

                } catch (IOException ex) {

                    if (error == null) {
                        error = new IOException(
                                "No se pudo cerrar el índice secundario del campo "
                                + idCampo,
                                ex
                        );
                    } else {
                        error.addSuppressed(ex);
                    }
                }
            }
        }

        if (error != null) {
            throw error;
        }
    }

    private void cerrarYEliminarIndicesSecundariosTemporales(Exception error) {
        // Cerrar los archivos físicos que todavía permanezcan abiertos
        for (Map.Entry<Integer, Archivo> entrada : archivosIndicesSecundariosTemporales.entrySet()) {
            Archivo archivo = entrada.getValue();

            if (archivo == null) {
                continue;
            }

            try {
                if (archivo.estaAbierto()) {
                    archivo.cerrar();
                }

            } catch (IOException ex) {
                error.addSuppressed(ex);
            }
        }

        // Eliminar los archivos utilizando las rutas almacenadas
        for (Map.Entry<Integer, File> entrada : rutasIndicesSecundariosTemporales.entrySet()) {
            File ruta = entrada.getValue();

            if (ruta == null) {
                continue;
            }

            try {
                Files.deleteIfExists(ruta.toPath());

            } catch (IOException ex) {
                error.addSuppressed(ex);
            }
        }

        archivosIndicesSecundariosTemporales.clear();
        indicesSecundariosTemporales.clear();
        rutasIndicesSecundariosTemporales.clear();
    }

    private void validarIndicesSecundarios() throws IOException {
        for (Map.Entry<Integer, ArchivoIndice> entrada : indicesSecundariosOriginales.entrySet()) {
            int idCampo = entrada.getKey();
            ArchivoIndice indice = entrada.getValue();

            if (indice == null) {
                throw new IOException("Se encontró un índice secundario nulo.");
            }

            Campo campo = encOriginal.getCampoPorId(idCampo);

            if (campo == null) {
                throw new IOException("El índice secundario referencia un campo inexistente: " + idCampo);
            }

            if (idCampo == encOriginal.getLlavePrimaria()) {
                throw new IOException("La llave primaria no puede aparecer como índice secundario.");
            }

            if (indice.getIdCampo() != idCampo) {
                throw new IOException("El índice secundario no corresponde con su ID de campo.");
            }

            File ruta = indice.getFile();

            if (ruta == null || !ruta.isFile()) {
                throw new IOException("No se encontró el archivo del índice secundario del campo: " + campo.getNombre());
            }

            rutasIndicesSecundariosOriginales.put(idCampo, ruta);
            unicidadIndicesSecundarios.put(idCampo, indice.isIndiceUnico());
        }
    }

    private boolean debeConservarIndiceSecundario(int idCampo) throws IOException {
        Campo campoNuevo = encNuevo.getCampoPorId(idCampo);

        // El campo fue eliminado.
        if (campoNuevo == null) {
            return false;
        }

        // Ahora es la llave primaria.
        if (idCampo == encNuevo.getLlavePrimaria()) {
            return false;
        }

        // Los índices actuales solo admiten estos tipos.
        String tipo = campoNuevo.getTipo();

        if (!tipo.equals("Texto")
                && !tipo.equals("Entero")
                && !tipo.equals("Decimal")) {

            throw new IOException(
                    "No se puede conservar el índice secundario del campo '"
                    + campoNuevo.getNombre()
                    + "' porque su nuevo tipo no admite índices."
            );
        }

        return true;
    }
}
