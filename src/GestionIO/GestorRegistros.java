/*
 * Click nbfs://nbhost/SystemFileSystem/Templates/Licenses/license-default.txt to change this license
 * Click nbfs://nbhost/SystemFileSystem/Templates/Classes/Class.java to edit this template
 */
package GestionIO;

import Archivos.*;
import Indices.ArchivoIndice;
import Indices.Llave;
import java.io.IOException;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Vector;

/**
 *
 * @author PC
 */
// MANEJA EL AVAIL LIST
public class GestorRegistros {

    private static final int TAM_MIN_HUECO = 13; // 2 (tamaño) + 1 (estado) + 4 (siguiente) + 4 (anterior) + 2 (short de boundary tag)

    private Escritor escritor;
    private Lector lector;
    private Archivo archivo;
    private SerializadorRegistro serial;
    private ArchivoIndice indice;
    private Encabezado enc;

    public GestorRegistros(Archivo file, ArchivoIndice indice, Encabezado enc) {
        if (file == null || indice == null || enc == null) {
            throw new IllegalArgumentException("Archivo, índice o encabezado no puede ser nulo.");
        }

        archivo = file;
        this.indice = indice;
        escritor = new Escritor(archivo);
        lector = new Lector(archivo);
        this.enc = enc;
        serial = new SerializadorRegistro(enc.getCampos());
    }

    public class ResultadoBuscarRango {

        private ArrayList<Llave> coincidencias;

        public ResultadoBuscarRango(ArrayList<Llave> resultados) {
            coincidencias = new ArrayList<>(resultados);
        }

        public int getCantidadPaginas(int tamanioPagina) {
            if (tamanioPagina <= 0) {
                throw new IllegalArgumentException("El tamaño de página debe ser positivo.");
            }

            return (coincidencias.size() + tamanioPagina - 1) / tamanioPagina;
        }

        public int getCantidadResultados() {
            return coincidencias.size();
        }

        public Vector<Registro> obtenerPagina(int pagina, int tamanio) throws IOException {
            int paginas = getCantidadPaginas(tamanio);

            if (pagina < 1 || pagina > paginas) {
                throw new IllegalArgumentException("La pagina consultada se excede del rango.");
            }

            int indiceInicio = (pagina - 1) * tamanio;
            int indiceFinal = Math.min(pagina * tamanio - 1, getCantidadResultados() - 1);

            Vector<Registro> registros = new Vector<>();

            try {
                for (int i = indiceInicio; i <= indiceFinal; ++i) {
                    Llave llave = coincidencias.get(i);
                    int offset = llave.getOffset();

                    Registro registro = leerRegistro(offset);
                    registros.add(registro);
                }
            } catch (IOException ex) {
                throw new IOException("Error al recopilar registros coincidentes de la página consultada.", ex);
            }

            return registros;
        }
    }

    public class ResultadoBusquedaSecuencial {

        private final int indiceCampo;
        private final Comparable inferior;
        private final Comparable superior;
        private final int tamanioPagina;
        private final boolean aplicarFiltro;

        private final LectorSecuencial lectorSecuencial;

        private final ArrayList<Integer> iniciosPaginas = new ArrayList<>();

        private Vector<Registro> registrosActuales = new Vector<>();

        private int paginaActual = 0;

        private boolean haySiguiente = false;
        private int siguienteOffset = -1;
        private int offsetSiguienteEncontrado = -1; // Para busquedas secuenciales

        public ResultadoBusquedaSecuencial(int indiceCampo, Comparable inferior, Comparable superior, int tamanioPagina, int offsetInicial) {
            this.indiceCampo = indiceCampo;
            this.inferior = inferior;
            this.superior = superior;
            this.tamanioPagina = tamanioPagina;
            this.aplicarFiltro = true;

            lectorSecuencial = new LectorSecuencial(archivo, 4096);

            iniciosPaginas.add(offsetInicial);
        }
        
        public ResultadoBusquedaSecuencial(int indiceCampo, Comparable inferior, Comparable superior, int tamanioPagina, int offsetInicial, boolean aplicarFiltro) {
            this.indiceCampo = indiceCampo;
            this.inferior = inferior;
            this.superior = superior;
            this.tamanioPagina = tamanioPagina;
            this.aplicarFiltro = aplicarFiltro;

            lectorSecuencial = new LectorSecuencial(archivo, 4096);

            iniciosPaginas.add(offsetInicial);
        }

        public Vector<Registro> obtenerPagina(int pagina) throws IOException {
            if (pagina < 1) {
                throw new IllegalArgumentException("Número de página inválido.");
            }

            // Si no hay paginas cargadas, cargar la primera
            if (paginaActual == 0) {
                cargarPagina(1);
            }

            // Recorrer las páginas intermedias si no se han recopilado, hasta llegar a la demandada
            while (iniciosPaginas.size() < pagina) {
                if (!haySiguiente) {
                    throw new IllegalArgumentException("La página solicitada no existe.");
                }

                iniciosPaginas.add(siguienteOffset);
                cargarPagina(iniciosPaginas.size());
            }

            if (paginaActual != pagina) {
                cargarPagina(pagina);
            }

            return new Vector<>(registrosActuales);
        }

        private void cargarPagina(int pagina) throws IOException {
            int offsetInicial = iniciosPaginas.get(pagina - 1); // Paginas inician en 1, hacer la resta
            lectorSecuencial.posicionar(offsetInicial);

            Vector<Registro> resultados = new Vector<>();

            // Recopilar como máximo tamanioPagina coincidencias.
            while (resultados.size() < tamanioPagina) {
                Registro registro = buscarSiguienteCoincidencia();

                if (registro == null) {
                    break;
                }

                resultados.add(registro);
            }

            // Buscar una coincidencia adicional para determinar si existe otra página.
            Registro siguiente = buscarSiguienteCoincidencia();

            if (siguiente != null) {
                haySiguiente = true;

                // El lector quedó después de la coincidencia adicional.
                // Su offset debe conservarse como inicio de la próxima página.
                siguienteOffset = offsetSiguienteEncontrado;
            } else {
                haySiguiente = false;
                siguienteOffset = -1;
            }

            registrosActuales = resultados;
            paginaActual = pagina;
        }

        private Registro buscarSiguienteCoincidencia() throws IOException {
            int longitudArchivo = archivo.longitudArchivo();

            while (lectorSecuencial.getPosicion() < longitudArchivo) {
                int offset = lectorSecuencial.getPosicion();

                short tamanio = lectorSecuencial.leerShort();
                byte estado = (byte) lectorSecuencial.leerByte();

                if (tamanio < 9 || offset + tamanio > longitudArchivo) {
                    throw new IOException("Bloque físico inválido en offset " + offset);
                }

                if (estado == '*') {
                    // Bloque eliminado: saltar al siguiente.
                    if (tamanio < TAM_MIN_HUECO) {
                        throw new IOException("Hueco físico inválido.");
                    }

                    lectorSecuencial.leerBytes(tamanio - 3);
                    continue;
                }

                if (estado != 'A') {
                    throw new IOException("Estado de registro desconocido.");
                }

                int longitud = lectorSecuencial.leerInt();
                
                if (longitud < 0 || longitud > tamanio - 9) {
                    throw new IOException("Longitud de registro inválida.");
                }
                
                byte[] datos = lectorSecuencial.leerBytes(longitud);

                // Conseguir el registro
                Registro registro = serial.deserializar(datos);

                int restante = tamanio - 7 - longitud; // 7 -> (datos de tamanio, estado, longitud y boundary tag)
                // El siguiente bloque comienza después del boundary tag
                lectorSecuencial.leerBytes(restante);
                
                if (!aplicarFiltro) {
                    offsetSiguienteEncontrado = offset;
                    return registro;
                }

                Object valor = registro.getDatos().get(indiceCampo);

                // Los valores nulos no satisfacen el intervalo.
                if (valor == null) {
                    continue;
                }

                if (cumpleRango(valor, inferior, superior)) {
                    offsetSiguienteEncontrado = offset;
                    return registro;
                }
            }

            return null;
        }

        public int getPaginaActual() {
            return paginaActual;
        }

        public boolean hayPaginaAnterior() {
            return paginaActual > 1;
        }

        public boolean hayPaginaSiguiente() {
            return haySiguiente;
        }

        public Vector<Registro> getRegistrosActuales() {
            return new Vector<>(registrosActuales);
        }
    }

    private boolean cumpleRango(Object valor, Comparable inferior, Comparable superior) {
        if (valor == null) {
            return false;
        }

        Comparable comparable = (Comparable) valor;

        return comparable.compareTo(inferior) >= 0 && comparable.compareTo(superior) <= 0;
    }

    private void validarTipoRango(String tipo, Comparable inferior, Comparable superior) {
        switch (tipo) {
            case "Texto": {
                if (!(inferior instanceof String) || !(superior instanceof String)) {
                    throw new IllegalArgumentException("Límites incompatibles con el campo");
                }
                break;
            }
            case "Entero": {
                if (!(inferior instanceof Integer) || !(superior instanceof Integer)) {
                    throw new IllegalArgumentException("Límites incompatibles con el campo");
                }
                break;
            }
            case "Decimal": {
                if (!(inferior instanceof Double) || !(superior instanceof Double)) {
                    throw new IllegalArgumentException("Límites incompatibles con el campo");
                }
                break;
            }
            case "Booleano": {
                if (!(inferior instanceof Boolean) || !(superior instanceof Boolean)) {
                    throw new IllegalArgumentException("Límites incompatibles con el campo");
                }
                break;
            }
            case "Fecha": {
                if (!(inferior instanceof LocalDate) || !(superior instanceof LocalDate)) {
                    throw new IllegalArgumentException("Límites incompatibles con el campo");
                }
                break;
            }
            default: {
                throw new IllegalArgumentException("Tipo de campo desconocido");
            }
        }
    }

    private void validarLimites(Comparable inferior, Comparable superior) {
        if (inferior.compareTo(superior) > 0) {
            throw new IllegalArgumentException("El límite inferior no puede superar al superior");
        }
    }

    public ResultadoBusquedaSecuencial buscarSecuencial(int indiceCampo, Comparable inferior, Comparable superior, int tamanioPagina) throws IOException {
        if (indiceCampo < 0 || indiceCampo >= enc.getCampos().size()) {
            throw new IllegalArgumentException("Índice de campo inválido.");
        }

        if (tamanioPagina <= 0) {
            throw new IllegalArgumentException("El tamaño de página debe ser positivo.");
        }

        Campo campo = enc.getCampos().get(indiceCampo);

        validarTipoRango(campo.getTipo(), inferior, superior);
        validarLimites(inferior, superior);

        int offsetInicial = lector.leerLongitudEncabezado();

        if (offsetInicial < 0 || offsetInicial > archivo.longitudArchivo()) {
            throw new IOException("Longitud de encabezado inválida.");
        }

        return new ResultadoBusquedaSecuencial(indiceCampo, inferior, superior, tamanioPagina, offsetInicial);
    }
    
    public ResultadoBusquedaSecuencial listarRegistros(int tamanioPagina) throws IOException {
        int offsetInicial = lector.leerLongitudEncabezado();

        if (offsetInicial < 0 || offsetInicial > archivo.longitudArchivo()) {
            throw new IOException("Longitud de encabezado inválida.");
        }
        
        return new ResultadoBusquedaSecuencial(0, null, null, tamanioPagina, offsetInicial, false);
    }

    public void resetearEncabezado(Encabezado enc) {
        this.enc = enc;
        serial.setCampos(enc.getCampos());
    }

    public void insertarRegistro(Registro registro) throws IOException {
        // Conseguir la llave primaria
        int llavePrim = enc.getLlavePrimaria();
        Vector<Object> datos = registro.getDatos();

        Llave llave = indice.indiceBuscar(new Llave((Comparable) datos.get(llavePrim), 0));
        if (llave != null) {
            throw new IllegalArgumentException("El registro a insertar ya existe.");
        }

        int offset = escribirRegistroFisico(registro);
        
        enc.setRegistrosActivos(enc.getRegistrosActivos() + 1);
        escritor.escribirEncabezado(enc);

        Llave llaveNueva = new Llave((Comparable) datos.get(llavePrim), offset);
        indice.indiceInsertar(llaveNueva);
    }
    
    private int escribirRegistroFisico(Registro registro) throws IOException {
        byte[] registroSerializado = serial.serializar(registro);
        int longitudDatos = registroSerializado.length;

        int necesario = 2 + 1 + 4 + longitudDatos + 2;
        // Tamaño short + estado byte + largo de datos short + datos

        int huecoElegido = buscarHueco(necesario);
        int offset;
        int tamanio;

        if (huecoElegido == -1) {
            offset = archivo.longitudArchivo();
            tamanio = necesario;
        } else {
            try {
                int[] datosHueco = lector.leerHueco(huecoElegido);
                int sobrante = datosHueco[0] - necesario;

                if (sobrante >= TAM_MIN_HUECO) {
                    archivo.buscar(huecoElegido);
                    archivo.escribirEntero16((short) sobrante);
                    offset = huecoElegido + sobrante;
                    tamanio = necesario;

                    // Boundary Tag del hueco restante
                    archivo.buscar(huecoElegido + sobrante - 2);
                    archivo.escribirEntero16((short) sobrante);
                } else {
                    offset = huecoElegido;
                    tamanio = datosHueco[0];
                    quitarDeLista(huecoElegido);
                    // enc.setRegistrosEliminados(enc.getRegistrosEliminados() - 1);
                }

                enc.setBytesLibres(enc.getBytesLibres() - tamanio);
            } catch (IOException ex) {
                throw new IOException("Error al tratar de insertar el registro.", ex);
            }
        }

        try {
            archivo.buscar(offset);
            archivo.escribirEntero16((short) tamanio);
            archivo.escribirByte('A');
            archivo.escribirEntero32(longitudDatos);

            archivo.escribirDatos(registroSerializado);

            // Boundary Tag final
            archivo.buscar(offset + tamanio - 2);
            archivo.escribirEntero16((short) tamanio);
        } catch (IOException ex) {
            throw new IOException("Error al tratar de escribir el nuevo registro.", ex);
        }
        
        return offset;
    }
    
    private void escribirRegistroEn(Registro registro, int offset, short tamanio) throws IOException {
        // Operacion riesgosa, forzosamente escribe el registro, asumiendo que las condiciones son validas
        byte[] registroSerializado = serial.serializar(registro);
        int longitudDatos = registroSerializado.length;

        archivo.buscar(offset);
        archivo.escribirEntero16((short) tamanio);
        archivo.escribirByte('A');
        archivo.escribirEntero32(longitudDatos);

        archivo.escribirDatos(registroSerializado);

        // Boundary Tag final
        archivo.buscar(offset + tamanio - 2);
        archivo.escribirEntero16((short) tamanio);
    }

    public void eliminarRegistro(Llave llave) throws IOException {
        Llave llaveArbol = indice.indiceBuscar(llave);
        if (llaveArbol == null) {
            throw new IllegalArgumentException("No se puede eliminar un registro inexistente.");
        }

        try {
            liberarHueco(llaveArbol.getOffset());
            enc.setRegistrosEliminados(enc.getRegistrosEliminados() + 1);
            enc.setRegistrosActivos(enc.getRegistrosActivos() - 1);

            escritor.escribirEncabezado(enc);
            indice.indiceEliminar(llaveArbol);
        } catch (IOException ex) {
            throw new IOException("Error al eliminar el registro indicado.", ex);
        }
    }
    
    private void liberarHueco(int offset) throws IOException {
        try {
            if (lector.leerEstado(offset) == '*') {
                throw new IllegalArgumentException("No se puede liberar un registro ya eliminado.");
            }

            archivo.buscar(offset);
            int bytesHueco = archivo.leerEntero16();

            // Buscar vecinos para posible fusion:
            fusionarHueco(offset, bytesHueco);
        } catch (IOException ex) {
            throw new IOException("Error al liberar el registro indicado.", ex);
        }
    }
    
    private void fusionarHueco(int offset, int tamanio) throws IOException {
        int anterior = buscarBloqueAnterior(offset);
        int siguiente = buscarBloqueSiguiente(offset, tamanio);

        int offsetFusionado = offset;
        int tamanioFusionado = tamanio;

        if (anterior != -1 && lector.leerEstado(anterior) == '*') {
            archivo.buscar(anterior);
            int tamAnterior = archivo.leerEntero16();

            tamanioFusionado += tamAnterior;
            quitarDeLista(anterior);

            offsetFusionado = anterior;
        }

        if (siguiente < archivo.longitudArchivo()
                && lector.leerEstado(siguiente) == '*') {

            int[] datosSig = lector.leerHueco(siguiente);

            tamanioFusionado += datosSig[0];
            quitarDeLista(siguiente);
        }

        insertarHueco(offsetFusionado, tamanioFusionado, tamanio);
    }
    
    private void insertarHueco(int offset, int tamanio, int bytesHueco) throws IOException {
        archivo.buscar(offset);
        archivo.escribirEntero16((short) tamanio);

        archivo.buscar(offset + tamanio - 2);
        archivo.escribirEntero16((short) tamanio);

        archivo.buscar(offset + 2);
        archivo.escribirByte('*');
        archivo.escribirEntero32(enc.getCabeza());
        archivo.escribirEntero32(-1); // Sin anterior

        if (enc.getCabeza() != -1) {
            archivo.buscar(enc.getCabeza() + 2 + 1 + 4);
            archivo.escribirEntero32(offset); // anterior a cabeza vieja
        }

        enc.setBytesLibres(enc.getBytesLibres() + bytesHueco);
        enc.setCabeza(offset);
        escritor.escribirEncabezado(enc);
    }

    private int buscarBloqueAnterior(int offset) throws IOException {
        if (offset <= lector.leerLongitudEncabezado()) {
            return -1;
        }

        archivo.buscar(offset - 2);
        int tamanioAnterior = archivo.leerEntero16();

        return offset - tamanioAnterior;
    }

    private int buscarBloqueSiguiente(int offset, int tamanio) {
        return offset + tamanio;
    }

    // No se necesita el anterior ya que el hueco mantiene un espacio para guardar el anterior
    // [tamaño][estado '*'][siguiente][anterior][basura]
    public int buscarHueco(int necesario) throws IOException {
        int actual = enc.getCabeza();
        int elegido = -1;
        int tamAnterior = -1;

        try {
            while (actual != -1) {
                int[] datosHueco = lector.leerHueco(actual);
                int tamHueco = datosHueco[0];

                if (tamHueco >= necesario) {
                    if (enc.getPoliticaAvail() == Encabezado.REUTILIZACION.FIRST_FIT) {
                        elegido = actual;
                        break;
                    } else if (elegido == -1
                            || (enc.getPoliticaAvail() == Encabezado.REUTILIZACION.WORST_FIT && tamHueco > tamAnterior)
                            || (enc.getPoliticaAvail() == Encabezado.REUTILIZACION.BEST_FIT && tamHueco < tamAnterior)) {
                        elegido = actual;
                        tamAnterior = tamHueco;
                    }
                }

                actual = datosHueco[1];
            }
        } catch (IOException ex) {
            throw new IOException("Error al buscar un hueco.", ex);
        }

        return elegido;
    }

    public void quitarDeLista(int elegido) throws IOException {
        try {
            int[] datosHueco = lector.leerHueco(elegido);
            int anterior = datosHueco[2];
            int siguiente = datosHueco[1];

            if (anterior == -1) {
                // Es la cabeza
                enc.setCabeza(siguiente);

                if (siguiente != -1) {
                    archivo.buscar(siguiente + 2 + 1 + 4);
                    archivo.escribirEntero32(-1);
                }
            } else {
                archivo.buscar(anterior + 2 + 1);
                archivo.escribirEntero32(siguiente);
            }

            if (siguiente != -1) {
                // Actualizar el anterior del nodo siguiente
                archivo.buscar(siguiente + 2 + 1 + 4);
                archivo.escribirEntero32(anterior);
            }

            escritor.escribirEncabezado(enc);
        } catch (IOException ex) {
            throw new IOException("Error al quitar el hueco de la avail list.", ex);
        }
    }

    public Registro leerRegistro(int offset) throws IOException {
        try {
            archivo.buscar(offset);

            short tamanio = archivo.leerEntero16();
            byte estado = archivo.leerByte();

            if (estado != 'A') {
                throw new IllegalArgumentException("Este registro no se puede leer porque ya esta eliminado.");
            }

            int longitud = archivo.leerEntero32();
            byte[] datos = archivo.leerBytes(longitud);

            Registro registro = serial.deserializar(datos);
            return registro;

        } catch (IOException ex) {
            throw new IOException("Error al leer el registro: ", ex);
        }
    }

    public Registro leerRegistro(Llave llave) throws IOException {
        Llave llaveArbol = indice.indiceBuscar(llave);

        if (llaveArbol == null) {
            throw new IllegalArgumentException("Este registro no existe.");
        }

        return leerRegistro(llaveArbol.getOffset());
    }
    
    public void modificarRegistro(Registro nuevoRegistro, Llave llaveAnterior) throws IOException {
        Llave llaveArbol = indice.indiceBuscar(llaveAnterior);

        if (llaveArbol == null) {
            throw new IllegalArgumentException("No se puede modificar un registro inexistente.");
        }

        int offsetAnterior = llaveArbol.getOffset();

        // Obtener tamaño del bloque anterior.
        archivo.buscar(offsetAnterior);
        int tamanioAnterior = archivo.leerEntero16();

        // Obtener nueva llave primaria.
        int llavePrim = enc.getLlavePrimaria();
        Vector<Object> datos = nuevoRegistro.getDatos();

        Comparable valorNuevo = (Comparable) datos.get(llavePrim);
        Llave llaveNueva = new Llave(valorNuevo, 0);

        // Validar nueva llave primaria
        Llave encontrada = indice.indiceBuscar(llaveNueva);
        boolean cambioLlave = llaveNueva.compareTo(llaveArbol) != 0;

        if (encontrada != null && cambioLlave) {
            throw new IllegalArgumentException("La nueva llave primaria ya existe.");
        }

        // Calcular tamaño necesario
        byte[] registroSerializado = serial.serializar(nuevoRegistro);
        int necesario = 2 + 1 + 4 + registroSerializado.length + 2;
        int offsetNuevo;

        if (necesario <= tamanioAnterior) {
            int sobrante = tamanioAnterior - necesario;

            if (sobrante >= TAM_MIN_HUECO) {
                // Crear hueco al principio
                offsetNuevo = offsetAnterior + sobrante;
                escribirRegistroEn(nuevoRegistro, offsetNuevo, (short) necesario);
                fusionarHueco(offsetAnterior, sobrante);
            } else {
                // Conservar el tamaño original
                offsetNuevo = offsetAnterior;
                necesario = tamanioAnterior;
                escribirRegistroEn(nuevoRegistro, offsetNuevo, (short) necesario);
            }
        } else {
            offsetNuevo = escribirRegistroFisico(nuevoRegistro);
            liberarHueco(offsetAnterior);
        }

        // Actualizar índice cuando corresponda.
        if (cambioLlave || offsetNuevo != offsetAnterior) {
            indice.indiceEliminar(llaveArbol);
            indice.indiceInsertar(new Llave(valorNuevo, offsetNuevo));
        }
    }

    public ResultadoBuscarRango busquedaRangoIndexada(Llave inferior, Llave superior) {
        ArrayList<Llave> resultados = indice.indiceBuscarRango(inferior, superior);

        ResultadoBuscarRango informe = new ResultadoBuscarRango(resultados);
        return informe;
    }
}
