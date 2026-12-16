/*
 * Click nbfs://nbhost/SystemFileSystem/Templates/Licenses/license-default.txt to change this license
 * Click nbfs://nbhost/SystemFileSystem/Templates/Classes/Class.java to edit this template
 */
package GestionIO;

import Adicionales.MetricasEspacio;
import Adicionales.MetricasOperacion;
import Archivos.*;
import Indices.*;
import java.io.IOException;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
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
    private Map<Integer, ArchivoIndice> indicesSecundarios;

    private MetricasOperacion metricas = new MetricasOperacion();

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
        this.indicesSecundarios = new LinkedHashMap<>();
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
            metricas.iniciarTiempo();
            
            try {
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
            } finally {
                metricas.detenerTiempo();
            }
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
        
        private final Set<Integer> offsetsResultados = new HashSet<>();
        private boolean recorridoCompleto = false;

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
            metricas.iniciarTiempo();
            
            try {
                int offsetInicial = iniciosPaginas.get(pagina - 1); // Paginas inician en 1, hacer la resta
                lectorSecuencial.posicionar(offsetInicial);

                Vector<Registro> resultados = new Vector<>();
                
                // Busqueda exacta con llave primaria: Asume que solo hay un registro coincidente
                if (aplicarFiltro && inferior.compareTo(superior) == 0 &&
                        enc.getIndiceCampoPorId(enc.getLlavePrimaria()) == indiceCampo) {
                    Registro registro = buscarSiguienteCoincidencia();

                    if (registro != null) {
                        resultados.add(registro);
                    }
                    
                    haySiguiente = false;
                    siguienteOffset = -1;
                    
                    registrosActuales = resultados;
                    paginaActual = pagina;
                    return;
                }

                // Recopilar como máximo tamanioPagina coincidencias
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
            } finally {
                metricas.detenerTiempo();
            }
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
                metricas.incrementarRegistrosLeidos();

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
                    
                    if (offsetsResultados.add(offset)) {
                        metricas.incrementarResultadosEncontrados();
                    }
                    return registro;
                }
            }

            recorridoCompleto = true;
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
        
        public boolean isRecorridoCompleto() {
            return recorridoCompleto;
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

        metricas.reiniciar();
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
        if (registro == null) {
            throw new IllegalArgumentException("El registro no puede ser nulo.");
        }

        Vector<Object> datos = registro.getDatos();

        if (datos.size() != enc.getCampos().size()) {
            throw new IllegalArgumentException("La cantidad de valores no coincide con la estructura del archivo.");
        }

        // Conseguir la llave primaria
        int llavePrim = enc.getIndiceCampoPorId(enc.getLlavePrimaria());

        Llave llave = indice.indiceBuscar(new Llave((Comparable) datos.get(llavePrim), 0));
        if (llave != null) {
            throw new IllegalArgumentException("El registro a insertar ya existe.");
        }

        // Validar índices secundarios únicos antes de escribir físicamente
        validarUnicidadSecundarios(registro, -1);

        int offset = escribirRegistroFisico(registro);

        enc.setRegistrosActivos(enc.getRegistrosActivos() + 1);
        escritor.escribirEncabezado(enc);

        Llave llaveNueva = new Llave((Comparable) datos.get(llavePrim), offset);
        indice.indiceInsertar(llaveNueva);

        // Actualizar índices secundarios
        insertarLlavesSecundarias(registro, offset);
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
        // Operación riesgosa, forzosamente escribe el registro, asumiendo que las condiciones son válidas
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
            int offset = llaveArbol.getOffset();

            // Leer los valores antes de liberar el bloque.
            Registro registro = leerRegistro(offset);

            liberarHueco(llaveArbol.getOffset());
            enc.setRegistrosEliminados(enc.getRegistrosEliminados() + 1);
            enc.setRegistrosActivos(enc.getRegistrosActivos() - 1);

            escritor.escribirEncabezado(enc);
            indice.indiceEliminar(llaveArbol);

            // Eliminar de todos los índices secundarios
            eliminarLlavesSecundarias(registro, offset);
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

            // Buscar vecinos para posible fusión:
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
            metricas.incrementarRegistrosLeidos();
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
        if (nuevoRegistro == null) {
            throw new IllegalArgumentException("El nuevo registro no puede ser nulo.");
        }

        if (nuevoRegistro.getDatos().size() != enc.getCampos().size()) {
            throw new IllegalArgumentException("La cantidad de valores no coincide con la estructura del archivo.");
        }

        Llave llaveArbol = indice.indiceBuscar(llaveAnterior);

        if (llaveArbol == null) {
            throw new IllegalArgumentException("No se puede modificar un registro inexistente.");
        }

        int offsetAnterior = llaveArbol.getOffset();

        // Recuperar el registro original antes de modificarlo
        Registro registroAnterior = leerRegistro(offsetAnterior);

        // Obtener tamaño del bloque anterior
        archivo.buscar(offsetAnterior);
        int tamanioAnterior = archivo.leerEntero16();

        // Obtener nueva llave primaria
        int llavePrim = enc.getIndiceCampoPorId(enc.getLlavePrimaria());
        Vector<Object> datos = nuevoRegistro.getDatos();

        Comparable valorNuevo = (Comparable) datos.get(llavePrim);
        Llave llaveNueva = new Llave(valorNuevo, 0);

        // Validar nueva llave primaria
        Llave encontrada = indice.indiceBuscar(llaveNueva);
        boolean cambioLlave = llaveNueva.compareTo(llaveArbol) != 0;

        if (encontrada != null && cambioLlave) {
            throw new IllegalArgumentException("La nueva llave primaria ya existe.");
        }

        // Validar índices secundarios únicos
        validarUnicidadSecundarios(nuevoRegistro, offsetAnterior);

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

        // Actualizar índice cuando corresponda
        if (cambioLlave || offsetNuevo != offsetAnterior) {
            indice.indiceEliminar(llaveArbol);
            indice.indiceInsertar(new Llave(valorNuevo, offsetNuevo));
        }

        // Actualizar índices secundarios.
        actualizarLlavesSecundarias(registroAnterior, nuevoRegistro, offsetAnterior, offsetNuevo);
    }

    public ResultadoBuscarRango busquedaRangoIndexada(Llave inferior, Llave superior) {
        iniciarMedicion();
        
        try {
            ArrayList<Llave> resultados = indice.indiceBuscarRango(inferior, superior);

            metricas.setResultadosEncontrados(resultados.size());
            metricas.setNodosVisitados(indice.getNodosVisitados());
            ResultadoBuscarRango informe = new ResultadoBuscarRango(resultados);
            return informe;
        } finally {
            finalizarMedicion();
        }
    }

    public void agregarIndiceSecundario(int idCampo, ArchivoIndice indice) throws IOException {
        if (indice == null) {
            throw new IllegalArgumentException("El índice no puede ser nulo.");
        }

        if (enc.getCampoPorId(idCampo) == null) {
            throw new IllegalArgumentException("El campo indicado no existe.");
        }

        if (idCampo == enc.getLlavePrimaria()) {
            throw new IllegalArgumentException("La llave primaria no puede ser un índice secundario.");
        }

        if (indice.getIdCampo() != idCampo) {
            throw new IllegalArgumentException("El índice no corresponde al campo indicado.");
        }

        if (indicesSecundarios.containsKey(idCampo)) {
            throw new IllegalArgumentException("Ya existe un índice secundario para ese campo.");
        }

        indicesSecundarios.put(idCampo, indice);
    }

    public void quitarIndiceSecundario(int idCampo) throws IOException {
        ArchivoIndice indice = indicesSecundarios.remove(idCampo);

        if (indice != null) {
            indice.cerrar();
        }
    }

    private Object obtenerValorCampo(Registro registro, int idCampo) {
        int posicion = enc.getIndiceCampoPorId(idCampo);

        if (posicion < 0 || posicion >= registro.getDatos().size()) {
            throw new IllegalArgumentException(
                    "No se encontró el campo indicado en el registro."
            );
        }

        return registro.getDatos().get(posicion);
    }

    private Llave crearLlaveSecundaria(ArchivoIndice indiceSecundario, Object valor, int offset) {
        if (valor == null) {
            return null;
        }

        if (!(valor instanceof Comparable)) {
            throw new IllegalArgumentException("El valor del índice secundario no es comparable.");
        }

        Comparable valorComparable = (Comparable) valor;

        if (indiceSecundario.isIndiceUnico()) {
            return new Llave(valorComparable, offset);
        }

        return new LlaveNoUnica(valorComparable, offset);
    }

    private void validarUnicidadSecundarios(Registro registro, int offsetActual) {
        for (Map.Entry<Integer, ArchivoIndice> entrada : indicesSecundarios.entrySet()) {
            int idCampo = entrada.getKey();
            ArchivoIndice indiceSecundario = entrada.getValue();

            if (!indiceSecundario.isIndiceUnico()) {
                continue;
            }

            Object valor = obtenerValorCampo(registro, idCampo);

            // Los valores null no generan llaves
            if (valor == null) {
                continue;
            }

            Llave llave = new Llave((Comparable) valor, 0);

            Llave encontrada = indiceSecundario.indiceBuscar(llave);

            if (encontrada != null && encontrada.getOffset() != offsetActual) {
                throw new IllegalArgumentException(
                        "Ya existe un registro con el valor '"
                        + valor + "' en el campo indexado con ID " + idCampo + "."
                );
            }
        }
    }

    private void insertarLlavesSecundarias(Registro registro, int offset) {
        for (Map.Entry<Integer, ArchivoIndice> entrada : indicesSecundarios.entrySet()) {
            int idCampo = entrada.getKey();
            ArchivoIndice indiceSecundario = entrada.getValue();

            Object valor = obtenerValorCampo(registro, idCampo);

            if (valor == null) {
                continue;
            }

            Llave llave = crearLlaveSecundaria(
                    indiceSecundario,
                    valor,
                    offset
            );

            indiceSecundario.indiceInsertar(llave);
        }
    }

    private void eliminarLlavesSecundarias(Registro registro, int offset) {
        for (Map.Entry<Integer, ArchivoIndice> entrada : indicesSecundarios.entrySet()) {
            int idCampo = entrada.getKey();
            ArchivoIndice indiceSecundario = entrada.getValue();

            Object valor = obtenerValorCampo(registro, idCampo);

            if (valor == null) {
                continue;
            }

            Llave llave = crearLlaveSecundaria(
                    indiceSecundario,
                    valor,
                    offset
            );

            indiceSecundario.indiceEliminar(llave);
        }
    }

    private void actualizarLlavesSecundarias(Registro anterior, Registro nuevo, int offsetAnterior, int offsetNuevo) {
        for (Map.Entry<Integer, ArchivoIndice> entrada : indicesSecundarios.entrySet()) {
            int idCampo = entrada.getKey();
            ArchivoIndice indiceSecundario = entrada.getValue();

            Object valorAnterior = obtenerValorCampo(anterior, idCampo);
            Object valorNuevo = obtenerValorCampo(nuevo, idCampo);

            boolean cambioValor = !Objects.equals(valorAnterior, valorNuevo);

            boolean cambioOffset = offsetAnterior != offsetNuevo;

            if (!cambioValor && !cambioOffset) {
                continue;
            }

            // Eliminar la llave anterior si existía
            if (valorAnterior != null) {

                Llave llaveAnterior = crearLlaveSecundaria(
                        indiceSecundario,
                        valorAnterior,
                        offsetAnterior
                );

                indiceSecundario.indiceEliminar(llaveAnterior);
            }

            // Insertar la nueva llave si el valor no es null
            if (valorNuevo != null) {

                Llave llaveNueva = crearLlaveSecundaria(
                        indiceSecundario,
                        valorNuevo,
                        offsetNuevo
                );

                indiceSecundario.indiceInsertar(llaveNueva);
            }
        }
    }

    public void cerrar() throws IOException {
        IOException error = null;

        // Cerrar índice primario
        if (indice != null) {
            try {
                indice.cerrar();
            } catch (IOException ex) {
                error = ex;
            }
        }

        // Intentar cerrar TODOS los índices secundarios
        for (ArchivoIndice indiceSecundario : indicesSecundarios.values()) {
            if (indiceSecundario == null) {
                continue;
            }

            try {
                indiceSecundario.cerrar();
            } catch (IOException ex) {
                if (error == null) {
                    error = ex;
                } else {
                    error.addSuppressed(ex);
                }
            }
        }

        if (error != null) {
            throw new IOException("No se pudieron cerrar correctamente todos los archivos de índices.", error);
        }
    }
    
    public MetricasOperacion getMetricas() {
        return metricas;
    }
    
    private void iniciarMedicion() {
        metricas.reiniciar();
        metricas.iniciarTiempo();
    }

    private void finalizarMedicion() {
        metricas.detenerTiempo();
    }
    
    public MetricasEspacio obtenerMetricasEspacio() throws IOException {
        MetricasEspacio metricas = new MetricasEspacio();

        long tamanioTotal = archivo.longitudArchivo();
        int registrosActivos = enc.getRegistrosActivos();
        long bytesLibres = enc.getBytesLibres();

        int cantidadHuecos = 0;
        int huecoMasGrande = 0;

        int actual = enc.getCabeza();

        while (actual != -1) {
            int[] datosHueco = lector.leerHueco(actual);

            int tamanio = datosHueco[0];
            int siguiente = datosHueco[1];

            if (tamanio < 13 || tamanio > tamanioTotal - actual) {
                throw new IOException("Se encontró un hueco inválido en el offset: " + actual);
            }

            if (tamanio > huecoMasGrande) {
                huecoMasGrande = tamanio;
            }

            ++cantidadHuecos;
            if (cantidadHuecos > archivo.longitudArchivo() / TAM_MIN_HUECO) {
                throw new IOException("Ciclo detectado dentro de la avail list.");
            }
            actual = siguiente;
        }

        double porcentajeFragmentacion = 0;
        double porcentajeEspacioLibre = 0;

        if (bytesLibres > 0) {
            porcentajeFragmentacion = (1.0 - (double) huecoMasGrande / bytesLibres) * 100.0;
        }

        if (tamanioTotal > 0) {
            porcentajeEspacioLibre = (double) bytesLibres / tamanioTotal * 100.0;
        }

        metricas.setTamanioTotal(tamanioTotal);
        metricas.setRegistrosActivos(registrosActivos);
        metricas.setCantidadHuecos(cantidadHuecos);
        metricas.setBytesLibres(bytesLibres);
        metricas.setHuecoMasGrande(huecoMasGrande);
        metricas.setPorcentajeFragmentacion(porcentajeFragmentacion);
        metricas.setPorcentajeEspacioLibre(porcentajeEspacioLibre);

        return metricas;
    }
}
