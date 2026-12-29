package deudores;

/**
 * Algo para revisar. Un error impide generar el TXT; un aviso es una regla del BCRA que no se cumple.
 * fila puede ser null (falta la fila) y arreglo puede ser null (lo tiene que resolver el usuario).
 */
public record Problema(boolean error, String diseno, Fila fila, int campo, String mensaje, String boton, Runnable arreglo) { }
