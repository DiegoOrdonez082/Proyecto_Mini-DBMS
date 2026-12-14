/*
 * Click nbfs://nbhost/SystemFileSystem/Templates/Licenses/license-default.txt to change this license
 * Click nbfs://nbhost/SystemFileSystem/Templates/Classes/Interface.java to edit this template
 */
package Adicionales;

import Archivos.Campo;
import Archivos.Encabezado;
import Archivos.Registro;
import GestionIO.GestorRegistros;
import Indices.Llave;
import java.io.IOException;
import java.util.Vector;

/**
 * Fuente de datos en flujo por lotes para exportar registros sin cargar
 * el archivo completo ni todos los resultados en memoria.
 */
public interface FuenteExportacion {

    String getNombreRaiz();

    Vector<Campo> getCampos();

    /**
     * Devuelve el siguiente lote (página) de registros a exportar,
     * o null cuando ya no quedan más registros en el flujo.
     */
    Vector<Registro> siguienteLote() throws IOException;

    public static FuenteExportacion desdeSecuencial(
            final String nombreRaiz,
            final Vector<Campo> campos,
            final GestorRegistros.ResultadoBusquedaSecuencial cursor
    ) {
        if (campos == null || cursor == null) {
            throw new IllegalArgumentException("Los campos y el cursor secuencial no pueden ser null.");
        }

        final Vector<Campo> copiaCampos = new Vector<Campo>(campos);

        return new FuenteExportacion() {
            private boolean iniciado = false;
            private boolean terminado = false;

            @Override
            public String getNombreRaiz() {
                return nombreRaiz;
            }

            @Override
            public Vector<Campo> getCampos() {
                return copiaCampos;
            }

            @Override
            public Vector<Registro> siguienteLote() throws IOException {
                if (terminado) {
                    return null;
                }

                Vector<Registro> lote;
                if (!iniciado) {
                    iniciado = true;
                    lote = cursor.obtenerPagina(1);
                } else {
                    if (!cursor.hayPaginaSiguiente()) {
                        terminado = true;
                        return null;
                    }
                    lote = cursor.obtenerPagina(cursor.getPaginaActual() + 1);
                }

                if (lote == null || lote.isEmpty()) {
                    terminado = true;
                    return null;
                }

                if (!cursor.hayPaginaSiguiente()) {
                    terminado = true;
                }

                return lote;
            }
        };
    }

    public static FuenteExportacion desdeRangoIndexado(
            final String nombreRaiz,
            final Vector<Campo> campos,
            final GestorRegistros.ResultadoBuscarRango cursor,
            final int tamLote
    ) {
        if (campos == null || cursor == null) {
            throw new IllegalArgumentException("Los campos y el cursor indexado no pueden ser null.");
        }
        if (tamLote <= 0) {
            throw new IllegalArgumentException("El tamaño de lote debe ser mayor que cero.");
        }

        final Vector<Campo> copiaCampos = new Vector<Campo>(campos);
        final int totalPaginas = cursor.getCantidadPaginas(tamLote);

        return new FuenteExportacion() {
            private int paginaActual = 1;

            @Override
            public String getNombreRaiz() {
                return nombreRaiz;
            }

            @Override
            public Vector<Campo> getCampos() {
                return copiaCampos;
            }

            @Override
            public Vector<Registro> siguienteLote() throws IOException {
                if (paginaActual > totalPaginas) {
                    return null;
                }

                Vector<Registro> lote = cursor.obtenerPagina(paginaActual, tamLote);
                paginaActual++;

                if (lote == null || lote.isEmpty()) {
                    return null;
                }

                return lote;
            }
        };
    }

    public static FuenteExportacion archivoCompleto(
            Encabezado enc,
            GestorRegistros gestor,
            int tamLote
    ) throws IOException {
        if (enc == null || gestor == null) {
            throw new IllegalArgumentException("El encabezado y el gestor de registros no pueden ser null.");
        }
        if (tamLote <= 0) {
            throw new IllegalArgumentException("El tamaño de lote debe ser mayor que cero.");
        }

        return desdeSecuencial(
                enc.getNombreArchivo(),
                enc.getCampos(),
                gestor.listarRegistros(tamLote)
        );
    }

    public static FuenteExportacion busquedaIndexada(
            Encabezado enc,
            GestorRegistros gestor,
            Llave inferior,
            Llave superior,
            int tamLote
    ) {
        if (enc == null || gestor == null) {
            throw new IllegalArgumentException("El encabezado y el gestor de registros no pueden ser null.");
        }
        if (inferior == null || superior == null) {
            throw new IllegalArgumentException("Los límites de búsqueda indexada no pueden ser null.");
        }
        if (tamLote <= 0) {
            throw new IllegalArgumentException("El tamaño de lote debe ser mayor que cero.");
        }

        return desdeRangoIndexado(
                enc.getNombreArchivo(),
                enc.getCampos(),
                gestor.busquedaRangoIndexada(inferior, superior),
                tamLote
        );
    }

    public static FuenteExportacion busquedaSecuencial(
            Encabezado enc,
            GestorRegistros gestor,
            int indiceCampo,
            Comparable inferior,
            Comparable superior,
            int tamLote
    ) throws IOException {
        if (enc == null || gestor == null) {
            throw new IllegalArgumentException("El encabezado y el gestor de registros no pueden ser null.");
        }
        if (tamLote <= 0) {
            throw new IllegalArgumentException("El tamaño de lote debe ser mayor que cero.");
        }

        return desdeSecuencial(
                enc.getNombreArchivo(),
                enc.getCampos(),
                gestor.buscarSecuencial(indiceCampo, inferior, superior, tamLote)
        );
    }
}
