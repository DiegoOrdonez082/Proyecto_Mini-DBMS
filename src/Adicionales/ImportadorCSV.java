/*
 * Click nbfs://nbhost/SystemFileSystem/Templates/Licenses/license-default.txt to change this license
 * Click nbfs://nbhost/SystemFileSystem/Templates/Classes/Class.java to edit this template
 */
package Adicionales;

import Archivos.*;
import GestionIO.*;
import java.io.File;
import java.io.IOException;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.Scanner;
import java.util.Vector;

/**
 *
 * @author PC
 */
public class ImportadorCSV {

    private final Encabezado enc;
    private final GestorRegistros gestor;

    public ImportadorCSV(Encabezado enc, GestorRegistros gestor) {
        if (enc == null || gestor == null) {
            throw new IllegalArgumentException("Los argumentos no pueden ser null.");
        }

        this.enc = enc;
        this.gestor = gestor;
    }

    public String importar(File archivoCSV) throws IOException {
        int numeroFila = 0;
        int insertados = 0;
        int rechazados = 0;

        try (Scanner lector = new Scanner(archivoCSV, "UTF-8")) {
            while (lector.hasNextLine()) {
                String linea = lector.nextLine();
                numeroFila++;

                try {
                    Vector<String> valores = separar(linea);
                    Registro registro = convertirFila(valores);

                    gestor.insertarRegistro(registro);
                    insertados++;

                } catch (IllegalArgumentException ex) {
                    rechazados++;

                    System.out.println("Fila " + numeroFila + ": " + ex.getMessage());
                }
            }
        }
        String resultados = "";

        resultados += "Registros insertados: " + insertados + "\n";
        resultados += "Registros rechazados: " + rechazados;

        return resultados;
    }

    private Vector<String> separar(String linea) {
        Vector<String> datos = new Vector<>();
        StringBuilder datoActual = new StringBuilder();
        boolean dentroComillas = false;

        for (int i = 0; i < linea.length(); ++i) {
            char caracter = linea.charAt(i);

            if (caracter == '"') {
                if (dentroComillas) {
                    if (i + 1 < linea.length() && linea.charAt(i + 1) == '"') {
                        datoActual.append(caracter);
                        ++i;
                    } else {
                        dentroComillas = false;
                    }
                } else {
                    if (!datoActual.isEmpty()) {
                        throw new IllegalArgumentException("Comillas en una posición inválida.");
                    }
                    dentroComillas = true;
                }
            } else if (caracter == ',' && !dentroComillas) {
                // Liberar datoActual
                datos.add(datoActual.toString());
                datoActual.setLength(0);
            } else {
                datoActual.append(caracter);
            }
        }

        if (dentroComillas) {
            throw new IllegalArgumentException("Comillas malformateadas.");
        }

        datos.add(datoActual.toString());

        return datos;
    }

    private Registro convertirFila(Vector<String> valores) {
        Vector<Campo> campos = enc.getCampos();

        if (valores.size() != campos.size()) {
            throw new IllegalArgumentException("La cantidad de valores no coincide con la cantidad de campos.");
        }

        Vector<Object> datos = new Vector<>();

        for (int i = 0; i < campos.size(); ++i) {
            Campo campo = campos.get(i);
            String valor = valores.get(i);

            datos.add(convertirValor(campo, valor));
        }

        return new Registro(datos);
    }

    private Object convertirValor(Campo campo, String valor) {
        if (valor.isEmpty()) {
            if (campo.isObligatorio()) {
                if (!campo.getValorDefecto().isEmpty()) {
                    // Se reemplaza por el valor defecto
                    valor = campo.getValorDefecto();
                } else {
                    throw new IllegalArgumentException("El campo " + campo.getNombre() + " es obligatorio.");
                }
            } else {
                return null;
            }
        }

        String tipo = campo.getTipo().toLowerCase();

        if (tipo.equals("texto")) {
            if (campo.getLongitudMaxima() != -1 && valor.length() > campo.getLongitudMaxima()) {
                throw new IllegalArgumentException("El campo " + campo.getNombre() + " supera su longitud máxima.");
            }
        }

        try {
            switch (tipo) {
                case "texto":
                    return valor;

                case "entero":
                    return Integer.parseInt(valor);

                case "decimal":
                    return Double.parseDouble(valor);

                case "booleano":
                    switch (valor.toLowerCase()) {
                        case "1", "true": {
                            return true;
                        }
                        case "0", "false": {
                            return false;
                        }
                        default:
                            throw new IllegalArgumentException("El campo " + campo.getNombre() + " debe contener 0, 1, true o false.");
                    }
                    
                case "fecha":
                    return LocalDate.parse(valor, DateTimeFormatter.ofPattern("dd/MM/uuuu"));

                default:
                    throw new IllegalArgumentException("Tipo de campo desconocido: " + campo.getTipo());
            }

        } catch (NumberFormatException | DateTimeParseException ex) {
            throw new IllegalArgumentException("Valor inválido para el campo " + campo.getNombre() + ": " + valor, ex);
        }
    }
}
