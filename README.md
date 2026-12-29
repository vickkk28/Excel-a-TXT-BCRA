# Generador TXT · Deudores del Sistema Financiero (BCRA)

Programa de escritorio en Java para cargar los datos de deudores, revisarlos y generar los TXT con los diseños de registro 4301, 4302, 4305, 4306, 4307 y 4316 (entidades financieras).

## Qué hace

- Carga y edición en pantalla, con listas para los campos codificados. También se puede pegar un bloque copiado de Excel.
- Abre y guarda el Excel con las mismas hojas y columnas, y conserva los comentarios y la hoja "diseños".
- Calcula los totales y revisa formato, CUIT, códigos y reglas cruzadas antes de generar.
- Genera `DATOSENT.TXT` (4301, 4302, 4316) y `DEUDORES.TXT` (4305, 4306, 4307), o todo en un solo archivo.

## Formato del TXT

Se elige arriba a la derecha, al lado de **Generar TXT**, y queda guardado:

| | Ancho fijo | Norma BCRA |
|---|---|---|
| Separador | Ninguno: cada campo ocupa el largo de la hoja "diseños" | `;` |
| Importes | En pesos: `00060.000,50` | En miles, redondeados: `60` |
| Textos | Completados con espacios | Sin completar |
| Campos sin uso | Ceros o espacios, según el tipo | Vacíos |

- En ancho fijo los puntos y la coma ocupan lugar: en un campo de 12 entra hasta `9.999.999,99`.
- En los dos, los renglones terminan en CR LF, la codificación es ANSI (Windows-1252) y la denominación va en mayúsculas y sin tildes.
- "Norma BCRA" sigue la Sección 3 de *Presentación de informaciones al Banco Central*.

Los importes siempre se cargan en pesos, con o sin centavos.

## Usarlo en Windows

En GitHub, pestaña **Actions**: abrir la última ejecución y descargar **GeneradorTXT-Windows**. Se descomprime y se abre `GeneradorTXT.exe`. No hace falta tener Java instalado.

## Compilarlo

Con JDK 17 o superior:

- Windows: `compilar.bat` (deja el `.exe` en `dist\GeneradorTXT`)
- Linux / macOS: `./compilar.sh` (deja `dist/GeneradorTXT.jar`)

No usa librerías externas.

## Código

| Clase | Qué hace |
|---|---|
| `Diseno`, `Campo` | Los diseños de registro: nombre, tipo, largo y códigos de cada campo |
| `Libro`, `Fila` | Los datos cargados y el cálculo de totales |
| `Validador`, `Problema` | Errores de formato y avisos por reglas del BCRA |
| `GeneradorTxt`, `Formato` | Arman los TXT |
| `ArchivoExcel` | Lee y guarda el `.xlsx` |
| `Ventana`, `Hoja` | La interfaz (Swing) |

## Datos personales

El `.gitignore` excluye los Excel y los TXT para que no se suban datos reales de deudores. La planilla de `recursos/` está vacía.
