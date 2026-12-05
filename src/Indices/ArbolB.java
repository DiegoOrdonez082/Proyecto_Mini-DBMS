/*
 * Click nbfs://nbhost/SystemFileSystem/Templates/Licenses/license-default.txt to change this license
 * Click nbfs://nbhost/SystemFileSystem/Templates/Classes/Class.java to edit this template
 */
package Indices;

import java.util.ArrayList;

/**
 *
 * @author PC
 */
public class ArbolB<T extends Comparable<T>> {

    // Para comparar
    public static <T extends Comparable<T>> boolean lt(T a, T b) {
        return a.compareTo(b) < 0;
    }

    public static <T extends Comparable<T>> boolean lteq(T a, T b) {
        return a.compareTo(b) <= 0;
    }

    public static <T extends Comparable<T>> boolean gt(T a, T b) {
        return a.compareTo(b) > 0;
    }

    public static <T extends Comparable<T>> boolean gteq(T a, T b) {
        return a.compareTo(b) >= 0;
    }

    public static <T extends Comparable<T>> boolean eq(T a, T b) {
        return a.compareTo(b) == 0;
    }

    public class NodoB {

        // No se hará privado aún; se necesita ver en que cosas se usará.
        private int cantidadLlaves;
        private ArrayList<T> llaves;
        private ArrayList<NodoB> hijos;
        private boolean esHoja;

        public NodoB(boolean hoja) {
            esHoja = hoja;

            llaves = new ArrayList<>();
            hijos = new ArrayList<>();
        }

        public int buscarEnNodo(T llave) {
            int i = 0;
            while (i < cantidadLlaves && gt(llave, llaves.get(i))) {
                ++i;
            }
            return i;
        }

        // Método recursivo
        public T buscar(T llave) {
            int i = buscarEnNodo(llave);
            if (i < cantidadLlaves && eq(llave, llaves.get(i))) {
                return llaves.get(i);
            }
            if (esHoja) {
                return null;
            }
            return hijos.get(i).buscar(llave);
        }

        // Metodo insertarNoLleno()
        public void insertarNoLleno(T llave) {
            int i = cantidadLlaves - 1;

            if (esHoja) { // Es hoja: hacer inserción en la hoja
                // Empieza desde la última llave, y mientras k sea menor, mover la llave una
                // posición arriba
                while (i >= 0 && lt(llave, llaves.get(i))) {
                    // llaves.set(i + 1, llaves.get(i));
                    --i;
                }

                // i+1 es una copia de i+2 por el ciclo anterior, y la posición debida de k
                // llaves.set(i + 1, llave);
                llaves.add(i + 1, llave);
                ++cantidadLlaves;
            } else {
                while (i >= 0 && lt(llave, llaves.get(i))) {
                    --i;
                }
                ++i; // Mover i a la posición donde bajar
                // Hijo seleccionado esta lleno? Hacer split primero:
                if (hijos.get(i).cantidadLlaves == maxLlaves) {
                    split(i);

                    // Si llaves es mayor que la llave promovida, moverse al hijo derecho
                    if (gt(llave, llaves.get(i))) {
                        ++i;
                    }
                }

                hijos.get(i).insertarNoLleno(llave);
            }
        }

        public void split(int i) {
            NodoB izq = hijos.get(i);
            NodoB der = new NodoB(izq.esHoja);
            int medio = maxLlaves / 2;
            der.cantidadLlaves = minLlaves;

            // Copiar las llaves pertenecientes a nuevo hijo derecho
            for (int j = 0; j <= minLlaves - 1; ++j) {
                der.llaves.add(izq.llaves.get(medio + 1 + j));
            }

            // Si no es hoja, lidiar con hijos
            if (!izq.esHoja) {
                for (int j = 0; j <= minLlaves; ++j) {
                    der.hijos.add(izq.hijos.get(medio + 1 + j));
                }
            }

            izq.cantidadLlaves = medio;

            // Abrir espacio para hijo nuevo
            // for (int j = cantidadLlaves; j >= i + 1; --j) {
            // hijos.set(j + 1, hijos.get(j));
            // }
            // hijos.set(i + 1, der);
            hijos.add(i + 1, der);

            // Para llave promovida
            // for (int j = cantidadLlaves - 1; j >= i; --j) {
            // llaves.set(j + 1, llaves.get(j));
            // }
            // llaves.set(i, izq.llaves.get(medio));
            llaves.add(i, izq.llaves.get(medio));

            // Limpiar llaves e hijos que ya fueron movidos o promovidos
            izq.llaves.subList(medio, izq.llaves.size()).clear();
            if (!izq.esHoja) {
                izq.hijos.subList(medio + 1, izq.hijos.size()).clear();
            }

            ++cantidadLlaves;
        }

        public void prestarIzquierda(int hijo) {
            if (hijo < 1 || hijo > cantidadLlaves) {
                throw new IllegalArgumentException("Hijo proporcionado fuera de rango.");
            }

            NodoB nodoHijo = hijos.get(hijo);
            NodoB hermano = hijos.get(hijo - 1);

            nodoHijo.llaves.add(0, llaves.get(hijo - 1));

            if (!nodoHijo.esHoja) {
                nodoHijo.hijos.add(0, hermano.hijos.remove(hermano.cantidadLlaves));
            }
            llaves.set(hijo - 1, hermano.llaves.get(hermano.cantidadLlaves - 1));
            hermano.llaves.remove(hermano.cantidadLlaves - 1);
            ++nodoHijo.cantidadLlaves;
            --hermano.cantidadLlaves;
        }

        public void prestarDerecha(int hijo) {
            if (hijo < 0 || hijo > cantidadLlaves - 1) {
                throw new IllegalArgumentException("Hijo proporcionado fuera de rango.");
            }

            NodoB nodoHijo = hijos.get(hijo);
            NodoB hermano = hijos.get(hijo + 1);

            nodoHijo.llaves.add(llaves.get(hijo));

            if (!nodoHijo.esHoja) {
                nodoHijo.hijos.add(hermano.hijos.remove(0));
            }

            llaves.set(hijo, hermano.llaves.get(0));
            hermano.llaves.remove(0);

            ++nodoHijo.cantidadLlaves;
            --hermano.cantidadLlaves;
        }

        public void merge(int i) {
            if (i < 0 || i > cantidadLlaves - 1) {
                throw new IllegalArgumentException("Hijo proporcionado fuera de rango.");
            }

            NodoB y = hijos.get(i);
            NodoB z = hijos.get(i + 1);

            y.llaves.add(llaves.get(i));

            for (int j = 0; j <= z.cantidadLlaves - 1; ++j) {
                y.llaves.add(z.llaves.get(j));
            }

            if (!y.esHoja) {
                for (int j = 0; j <= z.cantidadLlaves; ++j) {
                    y.hijos.add(z.hijos.get(j));
                }
            }

            y.cantidadLlaves = y.cantidadLlaves + z.cantidadLlaves + 1;

            hijos.remove(i + 1);
            llaves.remove(i);
            --cantidadLlaves;

            // Liberar z:
            z.llaves.clear();
            z.hijos.clear();
            z.cantidadLlaves = 0;
        }

        public void asegurarMinimo(int i) {
            if (i > 0 && hijos.get(i - 1).cantidadLlaves > minLlaves) {
                prestarIzquierda(i);
            } else if (i < cantidadLlaves && hijos.get(i + 1).cantidadLlaves > minLlaves) {
                prestarDerecha(i);
            } else if (i < cantidadLlaves) {
                merge(i);
            } else {
                merge(i - 1);
            }
        }

        public T obtenerPredecesor(int i) {
            NodoB actual = hijos.get(i);
            while (!actual.esHoja) {
                actual = actual.hijos.get(actual.cantidadLlaves);
            }
            return actual.llaves.get(actual.cantidadLlaves - 1);
        }

        public T obtenerSucesor(int i) {
            NodoB actual = hijos.get(i + 1);
            while (!actual.esHoja) {
                actual = actual.hijos.get(0);
            }
            return actual.llaves.get(0);
        }

        private void eliminarDeNodoInterno(int i) {
            T llave = llaves.get(i);

            if (hijos.get(i).cantidadLlaves > minLlaves) {
                T predecesor = obtenerPredecesor(i);
                llaves.set(i, predecesor);
                hijos.get(i).eliminar(predecesor);
            } else if (hijos.get(i + 1).cantidadLlaves > minLlaves) {
                T sucesor = obtenerSucesor(i);
                llaves.set(i, sucesor);
                hijos.get(i + 1).eliminar(sucesor);
            } else {
                merge(i);
                hijos.get(i).eliminar(llave);
            }
        }

        public void eliminar(T llave) {
            int i = buscarEnNodo(llave);

            if (i < cantidadLlaves && eq(llave, llaves.get(i))) {
                if (esHoja) {
                    llaves.remove(i);
                    --cantidadLlaves;
                } else {
                    eliminarDeNodoInterno(i);
                }
            } else {
                if (esHoja) {
                    return;
                }

                boolean eraUltimoHijo = (i == cantidadLlaves);

                if (hijos.get(i).cantidadLlaves <= minLlaves) {
                    asegurarMinimo(i);
                }

                if (eraUltimoHijo && i > cantidadLlaves) {
                    hijos.get(i - 1).eliminar(llave);
                } else {
                    hijos.get(i).eliminar(llave);
                }
            }
        }
    }

    private NodoB raiz = null;
    private final int grado;
    private final int maxLlaves;
    private final int minLlaves;

    public ArbolB(int t) {
        if (t % 2 == 1) {
            throw new IllegalArgumentException("El grado necesariamente debe ser par.");
        }

        grado = t;
        maxLlaves = t - 1;
        minLlaves = t / 2 - 1;
    }

    public T buscar(T llave) {
        if (raiz == null || llave == null) {
            return null;
        }
        return raiz.buscar(llave);
    }

    public void insertar(T llave) {
        if (raiz == null) {
            raiz = new NodoB(true);
        }

        NodoB r = raiz;
        if (r.cantidadLlaves == maxLlaves) {
            NodoB splitRaiz = new NodoB(false);
            splitRaiz.hijos.add(r);
            raiz = splitRaiz;
            splitRaiz.split(0);
            splitRaiz.insertarNoLleno(llave);
        } else {
            r.insertarNoLleno(llave);
        }
    }

    public void eliminar(T llave) {
        if (raiz == null || llave == null) {
            return;
        }

        raiz.eliminar(llave);

        if (raiz.cantidadLlaves == 0) {
            if (raiz.esHoja) {
                raiz = null;
            } else {
                raiz = raiz.hijos.get(0);
            }
        }
    }
}
