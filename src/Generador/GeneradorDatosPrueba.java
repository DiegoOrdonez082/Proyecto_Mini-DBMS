/*
 * Click nbfs://nbhost/SystemFileSystem/Templates/Licenses/license-default.txt to change this license
 * Click nbfs://nbhost/SystemFileSystem/Templates/Classes/Class.java to edit this template
 */
package Generador;

import Archivos.Campo;
import Archivos.Encabezado;
import Archivos.Registro;
import GestionIO.Archivo;
import GestionIO.Lector;
import Indices.ArchivoIndice;
import GestionIO.GestorRegistros;

import java.io.File;
import java.io.IOException;
import java.text.Normalizer;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Random;
import java.util.Vector;

public class GeneradorDatosPrueba {

    private static final Random RANDOM = new Random();

    private static final String[] ARCHIVOS = {
        "Aeropuertos.dat",
        "Vuelos.dat",
        "Pasajeros.dat",
        "Reservas.dat"
    };

    private static final int[] CANTIDADES = {
        50, 1000, 5000, 10000
    };

    /*
     * Códigos IATA reales para los aeropuertos de prueba.
     * Se usan como identificadores cuando la PK de Aeropuertos
     * es de tipo Texto.
     */
    private static final String[] CODIGOS_AEROPUERTO = {
        "TGU", "SAP", "LCE", "RTB", "GUA",
        "SAL", "SJO", "PTY", "MEX", "CUN",
        "GDL", "MTY", "LAX", "JFK", "MIA",
        "ATL", "DFW", "ORD", "IAH", "DEN",
        "SFO", "SEA", "YYZ", "YVR", "LHR",
        "CDG", "MAD", "BCN", "FCO", "FRA",
        "AMS", "LIS", "GRU", "GIG", "EZE",
        "SCL", "BOG", "LIM", "UIO", "MDE",
        "HAV", "SDQ", "PUJ", "NAS", "MCO",
        "BOS", "LAS", "PHX", "HNL", "NRT"
    };

    private static final String[] CIUDADES = {
        "Tegucigalpa", "San Pedro Sula", "La Ceiba", "Roatan",
        "Ciudad de Guatemala", "San Salvador", "San Jose",
        "Ciudad de Panama", "Ciudad de Mexico", "Cancun",
        "Guadalajara", "Monterrey", "Los Angeles", "Nueva York",
        "Miami", "Atlanta", "Dallas", "Chicago", "Houston",
        "Denver", "San Francisco", "Seattle", "Toronto",
        "Vancouver", "Londres", "Paris", "Madrid", "Barcelona",
        "Roma", "Frankfurt", "Amsterdam", "Lisboa", "Sao Paulo",
        "Rio de Janeiro", "Buenos Aires", "Santiago", "Bogota",
        "Lima", "Quito", "Medellin", "La Habana",
        "Santo Domingo", "Punta Cana", "Nassau", "Orlando",
        "Boston", "Las Vegas", "Phoenix", "Honolulu", "Tokio"
    };

    private static final String[] PAISES = {
        "Honduras", "Guatemala", "El Salvador", "Costa Rica",
        "Panama", "Mexico", "Estados Unidos", "Canada",
        "Reino Unido", "Francia", "Espana", "Italia",
        "Alemania", "Portugal", "Brasil", "Argentina",
        "Chile", "Colombia", "Peru", "Ecuador",
        "Cuba", "Republica Dominicana", "Bahamas", "Japon"
    };

    private static final String[] NOMBRES = {
        "Daniel", "Sofia", "Carlos", "Valeria", "Andres",
        "Camila", "Jose", "Isabella", "Miguel", "Lucia",
        "David", "Mariana", "Alejandro", "Gabriela",
        "Fernando", "Elena", "Diego", "Paula", "Luis",
        "Daniela"
    };

    private static final String[] APELLIDOS = {
        "Martinez", "Lopez", "Garcia", "Rodriguez", "Hernandez",
        "Gonzalez", "Perez", "Sanchez", "Ramirez", "Torres",
        "Flores", "Rivera", "Gomez", "Diaz", "Cruz"
    };

    /*
     * Catálogos de llaves primarias ya generadas.
     * Se utilizan para crear referencias entre archivos.
     */
    private static final Map<String, List<Object>> CATALOGOS
            = new HashMap<>();

    private GeneradorDatosPrueba() {
    }

    /**
     * Ejecuta la carga completa de los cuatro archivos.
     */
    public static void cargarDatosPrueba(File carpeta) throws Exception {

        if (carpeta == null || !carpeta.isDirectory()) {
            throw new IOException("La carpeta seleccionada no es válida.");
        }

        CATALOGOS.clear();

        /*
         * Primera pasada: comprobar que todos los archivos existen
         * y que ninguno contiene registros activos.
         */
        for (String nombre : ARCHIVOS) {

            File archivoDatos = new File(carpeta, nombre);

            if (!archivoDatos.isFile()) {
                throw new IOException(
                        "No se encontró el archivo: " + nombre
                );
            }

            Archivo archivo = new Archivo(archivoDatos);

            try {
                Lector lector = new Lector(archivo);
                Encabezado enc = lector.leerEncabezado();

                if (enc.getRegistrosActivos() > 0) {
                    throw new IOException(
                            "El archivo " + nombre
                            + " ya contiene registros activos. "
                            + "No se cargaron datos de prueba."
                    );
                }

            } finally {
                if (archivo.estaAbierto()) {
                    archivo.cerrar();
                }
            }
        }

        /*
         * Segunda pasada: cargar en orden para que los catálogos
         * de identificadores estén disponibles al crear referencias.
         */
        for (int i = 0; i < ARCHIVOS.length; i++) {

            cargarArchivo(
                    new File(carpeta, ARCHIVOS[i]),
                    CANTIDADES[i],
                    nombreBase(ARCHIVOS[i])
            );
        }
    }

    private static String nombreBase(String nombre) {
        return nombre.substring(0, nombre.lastIndexOf('.'));
    }

    /**
     * Abre un archivo, carga su encabezado e índice primario, y agrega la
     * cantidad solicitada de registros.
     */
    private static void cargarArchivo(
            File archivoDatos,
            int cantidad,
            String nombreTabla
    ) throws Exception {

        Archivo archivo = new Archivo(archivoDatos);
        Archivo archivoIndice = null;
        ArchivoIndice indice = null;

        try {
            Lector lector = new Lector(archivo);
            Encabezado enc = lector.leerEncabezado();

            /*
             * Se utiliza la misma convención de ruta que MenuRegistros:
             * nombreArchivoIndice + ".idx".
             */
            String nombreIndice = enc.getNombreArchivoIndice();

            if (nombreIndice == null || nombreIndice.isBlank()) {
                nombreIndice = nombreBase(archivoDatos.getName());
            }

            if (!nombreIndice.toLowerCase(Locale.ROOT).endsWith(".idx")) {
                nombreIndice += ".idx";
            }

            File rutaIndice = new File(
                    archivoDatos.getAbsoluteFile().getParentFile(),
                    nombreIndice
            );

            archivoIndice = new Archivo(rutaIndice);

            indice = new ArchivoIndice(
                    archivoIndice,
                    enc,
                    enc.getLlavePrimaria(),
                    true
            );

            GestorRegistros gestor = new GestorRegistros(
                    archivo,
                    indice,
                    enc
            );

            List<Object> llavesGeneradas = new ArrayList<>();

            for (int i = 0; i < cantidad; i++) {

                Vector<Object> datos = new Vector<>();

                for (Campo campo : enc.getCampos()) {

                    boolean esLlavePrimaria
                            = campo.getId() == enc.getLlavePrimaria();

                    Object valor = generarValor(
                            campo,
                            nombreTabla,
                            i,
                            esLlavePrimaria
                    );

                    datos.add(valor);

                    if (esLlavePrimaria) {
                        llavesGeneradas.add(valor);
                    }
                }

                Registro registro = new Registro(datos);

                gestor.insertarRegistro(registro);
            }

            /*
             * Guardar las llaves primarias para que los siguientes
             * archivos puedan utilizarlas como referencias.
             */
            CATALOGOS.put(nombreTabla, llavesGeneradas);

            System.out.println(
                    nombreTabla + ": " + cantidad
                    + " registros insertados."
            );

        } finally {

            /*
             * ArchivoIndice.cerrar() guarda el árbol y cierra
             * su archivo físico.
             */
            if (indice != null) {
                indice.cerrar();
            } else if (archivoIndice != null
                    && archivoIndice.estaAbierto()) {
                archivoIndice.cerrar();
            }

            if (archivo.estaAbierto()) {
                archivo.cerrar();
            }
        }
    }

    /**
     * Genera un valor compatible con el tipo del campo.
     */
    private static Object generarValor(
            Campo campo,
            String tabla,
            int fila,
            boolean esLlavePrimaria
    ) throws IOException {

        String nombre = normalizar(campo.getNombre());

        if (esLlavePrimaria) {
            return generarLlavePrimaria(campo, tabla, fila);
        }

        // Resolver primero las referencias entre archivos.
        Object referencia = generarReferencia(nombre);

        if (referencia != null) {
            return referencia;
        }

        switch (campo.getTipo().toLowerCase(Locale.ROOT)) {

            case "texto":
                return generarTexto(campo, tabla, nombre, fila);

            case "entero":

                if (nombre.equals("duracionmin")) {
                    return 45 + RANDOM.nextInt(556);
                }

                if (nombre.equals("capacidad")) {
                    return 60 + RANDOM.nextInt(141);
                }

                return 1 + RANDOM.nextInt(1000);

            case "decimal":

                if (nombre.equals("tarifabase")) {
                    return redondear(50 + RANDOM.nextDouble() * 450);
                }

                if (nombre.equals("precio")) {
                    return redondear(50 + RANDOM.nextDouble() * 700);
                }

                return redondear(10 + RANDOM.nextDouble() * 100);

            case "fecha":

                if (nombre.equals("fechasalida")) {
                    return LocalDate.now().plusDays(
                            RANDOM.nextInt(180)
                    );
                }

                if (nombre.equals("fechanacimiento")) {
                    return LocalDate.now().minusDays(
                            18 * 365L + RANDOM.nextInt(50 * 365)
                    );
                }

                if (nombre.equals("fechareserva")) {
                    return LocalDate.now().minusDays(
                            RANDOM.nextInt(365)
                    );
                }

                return LocalDate.now();

            case "booleano":
                return RANDOM.nextBoolean();

            default:
                throw new IOException(
                        "Tipo de campo no reconocido: "
                        + campo.getTipo()
                );
        }
    }

    private static double redondear(double valor) {
        return Math.round(valor * 100.0) / 100.0;
    }

    /**
     * Genera llaves primarias únicas.
     */
    private static Object generarLlavePrimaria(
            Campo campo,
            String tabla,
            int fila
    ) throws IOException {

        switch (campo.getTipo().toLowerCase(Locale.ROOT)) {

            case "entero":
                return fila + 1;

            case "texto":

                if (tabla.equals("Aeropuertos")) {
                    return CODIGOS_AEROPUERTO[fila];
                }

                throw new IOException(
                        "No se definió una generación de PK "
                        + "de texto para " + tabla
                );

            default:
                throw new IOException(
                        "Tipo de llave primaria no compatible: "
                        + campo.getTipo()
                );
        }
    }

    /**
     * Intenta resolver referencias por nombre de campo.
     *
     * Ejemplos: OrigenID / DestinoID -> Aeropuertos VueloID -> Vuelos
     * PasajeroID -> Pasajeros
     */
    private static Object generarReferencia(String nombre) {

        String tablaReferencia = null;

        switch (nombre) {

            case "origenid":
            case "destinoid":
                tablaReferencia = "Aeropuertos";
                break;

            case "pasajeroid":
                tablaReferencia = "Pasajeros";
                break;

            case "vueloid":
                tablaReferencia = "Vuelos";
                break;
        }

        if (tablaReferencia == null) {
            return null;
        }

        List<Object> valores = CATALOGOS.get(tablaReferencia);

        if (valores == null || valores.isEmpty()) {
            return null;
        }

        return valores.get(RANDOM.nextInt(valores.size()));
    }

    /**
     * Genera textos según el nombre del campo.
     */
    private static String generarTexto(
            Campo campo,
            String tabla,
            String nombre,
            int fila
    ) {

        String valor;

        switch (tabla) {

            case "Aeropuertos":

                switch (nombre) {
                    case "nombre":
                        valor = "Aeropuerto Internacional de "
                                + CIUDADES[fila];
                        break;

                    case "ciudad":
                        valor = CIUDADES[fila];
                        break;

                    case "pais":
                        valor = PAISES[fila % PAISES.length];
                        break;

                    case "zonahoraria":
                        valor = generarZonaHoraria(fila);
                        break;

                    default:
                        valor = "Aeropuerto " + fila;
                }

                break;

            case "Vuelos":

                switch (nombre) {
                    case "numerovuelo":
                        valor = "HR" + String.format("%05d", fila + 1);
                        break;

                    case "estadovuelo":
                        valor = elegir(
                                "Programado",
                                "Abordando",
                                "En vuelo",
                                "Aterrizado",
                                "Cancelado"
                        );
                        break;

                    default:
                        valor = "Vuelo " + fila;
                }

                break;

            case "Pasajeros":

                switch (nombre) {
                    case "nombrecompleto":
                        valor = elegir(NOMBRES) + " "
                                + elegir(APELLIDOS) + " "
                                + elegir(APELLIDOS);
                        break;

                    case "documento":
                        valor = "DOC" + String.format("%07d", fila + 1);
                        break;

                    case "nacionalidad":
                        valor = PAISES[fila % PAISES.length];
                        break;

                    case "correo":
                        valor = "pasajero" + (fila + 1)
                                + "@correo.com";
                        break;

                    default:
                        valor = "Pasajero " + fila;
                }

                break;

            case "Reservas":

                switch (nombre) {
                    case "asiento":
                        valor = "A" + String.format(
                                "%03d",
                                1 + fila % 200
                        );
                        break;

                    case "clase":
                        valor = elegir("Economica", "Ejecutiva");
                        break;

                    case "estadoreserva":
                        valor = elegir(
                                "Confirmada",
                                "Abordada",
                                "Cancelada"
                        );
                        break;

                    case "observaciones":
                        valor = generarObservacion(fila);
                        break;

                    default:
                        valor = "Reserva " + fila;
                }

                break;

            default:
                valor = "Dato " + fila;
        }

        return limitarTexto(valor, campo.getLongitudMaxima());
    }

    private static String generarZonaHoraria(int fila) {

        String[] zonas = {
            "UTC-06:00",
            "UTC-05:00",
            "UTC-04:00",
            "UTC-03:00",
            "UTC-02:00",
            "UTC-01:00",
            "UTC+00:00",
            "UTC+01:00",
            "UTC+02:00",
            "UTC+03:00",
            "UTC+05:00",
            "UTC+08:00",
            "UTC+09:00"
        };

        return zonas[fila % zonas.length];
    }

    private static String generarObservacion(int fila) {

        String[] frases = {
            "Reserva realizada por el portal web.",
            "El pasajero solicito asistencia especial.",
            "Cambio de asiento solicitado por el pasajero.",
            "Reserva realizada mediante agencia de viajes.",
            "Pasajero con equipaje adicional.",
            "Reserva modificada por cambio de itinerario.",
            "Pasajero solicito una comida especial.",
            "Reserva confirmada mediante el sistema."
        };

        int longitudObjetivo = RANDOM.nextInt(301);

        StringBuilder texto = new StringBuilder();

        String frase = frases[fila % frases.length];

        while (texto.length() < longitudObjetivo) {

            if (texto.length() > 0) {
                texto.append(" ");
            }

            texto.append(frase);
        }

        if (texto.length() > longitudObjetivo) {
            texto.setLength(longitudObjetivo);
        }

        return texto.toString();
    }

    private static String limitarTexto(
            String texto,
            int longitudMaxima
    ) {

        if (longitudMaxima <= 0
                || texto.length() <= longitudMaxima) {
            return texto;
        }

        return texto.substring(0, longitudMaxima);
    }

    private static String elegir(String... opciones) {
        return opciones[RANDOM.nextInt(opciones.length)];
    }

    private static String normalizar(String texto) {

        return Normalizer.normalize(
                texto.toLowerCase(Locale.ROOT),
                Normalizer.Form.NFD
        ).replaceAll("\\p{M}", "")
                .replaceAll("[^a-z0-9]", "");
    }
}
