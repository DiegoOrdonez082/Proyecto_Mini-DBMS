/*
 * Click nbfs://nbhost/SystemFileSystem/Templates/Licenses/license-default.txt to change this license
 * Click nbfs://nbhost/SystemFileSystem/Templates/Classes/Class.java to edit this template
 */
package Indices;

import Archivos.Encabezado;
import GestionIO.Archivo;
import java.io.IOException;
import Archivos.Campo;
import java.io.EOFException;
import java.util.ArrayList;

/**
 *
 * @author PC
 */
public class ArchivoIndice {

    // Funciones de reemplazo por mientras se ven estos conceptos.
    private static final int TAM_ENCABEZADO = 7;

    private static final char TIPO_STRING = 'S';
    private static final char TIPO_ENTERO = 'E';
    private static final char TIPO_DECIMAL = 'D';

    private ArbolB<Llave> arbol = null;
    private Archivo archivoIndice = null;
    private Encabezado enc = null;
    
    private boolean indiceVacio;

    public ArchivoIndice(Archivo archivoIndice, Encabezado enc) throws IOException {
        if (archivoIndice == null || enc == null) {
            throw new IllegalArgumentException("Los argumentos no pueden ser nulos.");
        }

        this.archivoIndice = archivoIndice;
        this.enc = enc;
        cargarArchivoIndice();
    }

    private void serializarEncabezado() throws IOException {
        // tipo [char], indiceUnico [boolean], estaVacio [boolean], grado [entero32]
        char tipo = obtenerTipoLlave();

        archivoIndice.escribirByte(tipo);
        archivoIndice.escribirByte(enc.getIndiceUnico() ? '1' : '0');

        boolean vacio = arbol.getRaiz() == null;

        archivoIndice.escribirByte(vacio ? '1' : '0');
        archivoIndice.escribirEntero32(arbol.getGrado());
    }

    private char deserializarEncabezado() throws IOException {
        char tipo = (char) (archivoIndice.leerByte() & 0xFF);

        byte unico = archivoIndice.leerByte();
        byte vacio = archivoIndice.leerByte();
        
        indiceVacio = vacio == '1';

        int grado = archivoIndice.leerEntero32();

        if (tipo != TIPO_STRING && tipo != TIPO_ENTERO && tipo != TIPO_DECIMAL) {
            throw new IOException("Tipo de llave inválido.");
        }

        if (unico != '0' && unico != '1') {
            throw new IOException("Indicador de unicidad inválido.");
        }

        if (vacio != '0' && vacio != '1') {
            throw new IOException("Indicador de árbol vacío inválido.");
        }

        if (tipo != obtenerTipoLlave() || (unico == '1') != enc.getIndiceUnico() || grado != enc.getOrdenArbol()) {
            throw new IOException("La configuración del índice no coincide con el encabezado del archivo de registros.");
        }

        arbol = new ArbolB<>(grado);

        if (vacio == '1') {
            if (archivoIndice.getPosicion() != archivoIndice.longitudArchivo()) {
                throw new IOException("Un índice vacío contiene datos adicionales.");
            }

            return tipo;
        }

        return tipo;
    }

    public void guardarArchivoIndice() throws IOException {
        if (arbol == null || archivoIndice == null || !archivoIndice.estaAbierto()) {
            throw new IOException("El índice no está disponible.");
        }
        archivoIndice.truncar();

        serializarEncabezado();

        if (arbol.getRaiz() != null) {
            serializarNodo(arbol.getRaiz(), obtenerTipoLlave());
        }
    }

    // Preorder traversal para escribir y leer el arbolB
    public void cargarArchivoIndice() throws IOException {
        if (!archivoIndice.estaAbierto()) {
            throw new IOException("El archivo de índice está cerrado.");
        }

        int longitud = archivoIndice.longitudArchivo();

        // Archivo recién creado (provisional)
        if (longitud == 0) {
            arbol = new ArbolB<>(enc.getOrdenArbol());
            return;
        }

        if (longitud < TAM_ENCABEZADO) {
            throw new IOException("Encabezado de índice incompleto.");
        }

        archivoIndice.buscar(0);

        char tipo = deserializarEncabezado();

        if (indiceVacio) {
            return;
        }

        try {
            ArbolB<Llave>.NodoB raiz = deserializarNodo(tipo, true);

            arbol.setRaiz(raiz);

            // Comprobar que no queden bytes sin leer
            if (archivoIndice.getPosicion() != archivoIndice.longitudArchivo()) {
                throw new IOException("El índice contiene datos adicionales o corruptos.");
            }

        } catch (EOFException ex) {
            throw new IOException("El archivo de índice está incompleto o corrupto.", ex);
        }
    }

    private char obtenerTipoLlave() throws IOException {
        int indice = enc.getLlavePrimaria();

        if (indice < 0 || indice >= enc.getCampos().size()) {
            throw new IOException("Índice de llave primaria inválido.");
        }

        Campo campo = enc.getCampos().get(indice);

        switch (campo.getTipo().toLowerCase()) {
            case "texto":
                return TIPO_STRING;

            case "entero":
                return TIPO_ENTERO;

            case "decimal":
                return TIPO_DECIMAL;

            default:
                throw new IOException("Tipo de llave primaria no compatible: " + campo.getTipo());
        }
    }

    private void serializarLlave(Llave llave, char tipo) throws IOException {
        // Llave con su codificación según tipo y después su offset
        Comparable valor = llave.getValor();

        switch (tipo) {
            case TIPO_STRING:
                if (!(valor instanceof String)) {
                    throw new IOException("Se esperaba una llave String.");
                }

                byte[] datos = ((String) valor).getBytes(java.nio.charset.StandardCharsets.UTF_8);

                archivoIndice.escribirEntero32(datos.length);
                archivoIndice.escribirDatos(datos);
                break;

            case TIPO_ENTERO:
                if (!(valor instanceof Integer)) {
                    throw new IOException("Se esperaba una llave Integer.");
                }
                archivoIndice.escribirEntero32((Integer) valor);
                break;

            case TIPO_DECIMAL:
                if (!(valor instanceof Double)) {
                    throw new IOException("Se esperaba una llave Double.");
                }

                archivoIndice.escribirDouble((Double) valor);
                break;

            default:
                throw new IOException("Tipo de llave desconocido.");
        }

        archivoIndice.escribirEntero32(llave.getOffset());
    }

    private Llave deserializarLlave(char tipo) throws IOException {
        Comparable valor;

        switch (tipo) {
            case TIPO_STRING:
                int longitud = archivoIndice.leerEntero32();

                if (longitud < 0 || longitud > archivoIndice.longitudArchivo() - archivoIndice.getPosicion() - 4) {
                    throw new IOException("Longitud de llave String inválida.");
                }

                byte[] datos = archivoIndice.leerBytes(longitud);

                valor = new String(datos, java.nio.charset.StandardCharsets.UTF_8);
                break;

            case TIPO_ENTERO:
                valor = archivoIndice.leerEntero32();
                break;

            case TIPO_DECIMAL:
                valor = archivoIndice.leerDouble();
                break;

            default:
                throw new IOException("Tipo de llave desconocido.");
        }

        int offset = archivoIndice.leerEntero32();
        return new Llave(valor, offset);
    }

    private void serializarNodo(ArbolB<Llave>.NodoB nodo, char tipo) throws IOException {
        // esHoja [boolean], cantidadLlaves [entero32], llaves y nodos hijos recursivos
        if (nodo == null) {
            throw new IOException("Se encontró un nodo nulo.");
        }

        int cantidad = nodo.getCantidadLlaves();

        if (cantidad != nodo.getLlaves().size() || cantidad < 1 || cantidad > arbol.getGrado() - 1) {
            throw new IOException("Estructura de nodo inválida.");
        }

        boolean hoja = nodo.esHoja();

        if (hoja && !nodo.getHijos().isEmpty()) {
            throw new IOException("Una hoja no puede tener hijos.");
        }

        if (!hoja && nodo.getHijos().size() != cantidad + 1) {
            throw new IOException("Cantidad de hijos inválida.");
        }

        // Informacion del nodo
        archivoIndice.escribirByte(hoja ? '1' : '0');
        archivoIndice.escribirEntero32(cantidad);

        // Llaves
        for (Llave llave : nodo.getLlaves()) {
            serializarLlave(llave, tipo);
        }

        // Escribir sus hijos
        if (!hoja) {
            for (ArbolB<Llave>.NodoB hijo : nodo.getHijos()) {
                serializarNodo(hijo, tipo);
            }
        }
    }

    private ArbolB<Llave>.NodoB deserializarNodo(char tipo, boolean esRaiz) throws IOException {
        byte indicadorHoja = archivoIndice.leerByte();

        if (indicadorHoja != '0' && indicadorHoja != '1') {
            throw new IOException("Indicador de hoja inválido.");
        }

        boolean hoja = indicadorHoja == '1';

        int cantidad = archivoIndice.leerEntero32();

        if (cantidad < (esRaiz ? 1 : arbol.getGrado() / 2 - 1) || cantidad > arbol.getGrado() - 1) {
            throw new IOException("Cantidad de llaves inválida.");
        }

        ArbolB<Llave>.NodoB nodo = arbol.crearNodo(hoja);

        // Reconstruir las llaves
        for (int i = 0; i < cantidad; i++) {
            nodo.agregarLlave(deserializarLlave(tipo));
        }

        nodo.setCantidadLlaves(cantidad);

        // Reconstruir los hijos
        if (!hoja) {
            for (int i = 0; i <= cantidad; i++) {
                nodo.agregarHijo(deserializarNodo(tipo, false));
            }
        }

        // Comprobación de orden
        for (int i = 1; i < cantidad; i++) {
            if (ArbolB.gt(nodo.getLlaves().get(i - 1), nodo.getLlaves().get(i))) {
                throw new IOException("Las llaves del nodo no están ordenadas.");
            }
        }

        return nodo;
    }

    public Llave indiceBuscar(Llave llave) {
        return arbol.buscar(llave);
    }

    public void indiceInsertar(Llave llave) {
        arbol.insertar(llave);
    }

    public void indiceEliminar(Llave llave) {
        arbol.eliminar(llave);
    }
    
    public int getNodosVisitados() {
        return arbol.getNodosVisitados();
    }
    
    public ArrayList<Llave> indiceBuscarRango(Llave inferior, Llave superior) {
        return arbol.buscarRango(inferior, superior);
    }

    public void cerrar() throws IOException {
        IOException error = null;

        try {
            guardarArchivoIndice();
        } catch (IOException ex) {
            error = ex;
        }

        try {
            archivoIndice.cerrar();
        } catch (IOException ex) {
            if (error == null) {
                error = ex;
            } else {
                error.addSuppressed(ex);
            }
        } finally {
            arbol = null;
            archivoIndice = null;
        }

        if (error != null) {
            throw new IOException(
                    "Error al guardar o cerrar el archivo de índice.", error
            );
        }
    }
}
