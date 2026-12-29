#!/bin/sh
# Compila, prueba y arma dist/GeneradorTXT.jar (necesita JDK 17 o superior)
set -e
cd "$(dirname "$0")"
rm -rf build dist && mkdir -p build/clases build/pruebas dist
javac --release 17 -encoding UTF-8 -d build/clases src/deudores/*.java
cp -r recursos build/clases/
javac --release 17 -encoding UTF-8 -cp build/clases -d build/pruebas test/*.java
java -cp build/clases:build/pruebas deudores.Pruebas
jar --create --file dist/GeneradorTXT.jar --main-class deudores.Main -C build/clases .
echo "Listo: dist/GeneradorTXT.jar"
