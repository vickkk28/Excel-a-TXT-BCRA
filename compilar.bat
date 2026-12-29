@echo off
rem Compila, prueba y arma el programa para Windows (necesita JDK 17 o superior en el PATH)
cd /d "%~dp0"
if exist build rmdir /s /q build
if exist dist rmdir /s /q dist
mkdir build\clases build\pruebas build\entrada dist
javac --release 17 -encoding UTF-8 -d build\clases src\deudores\*.java || goto error
xcopy /e /i /q recursos build\clases\recursos >nul || goto error
javac --release 17 -encoding UTF-8 -cp build\clases -d build\pruebas test\*.java || goto error
java -cp "build\clases;build\pruebas" deudores.Pruebas || goto error
jar --create --file build\entrada\GeneradorTXT.jar --main-class deudores.Main -C build\clases . || goto error
copy build\entrada\GeneradorTXT.jar dist\ >nul
jpackage --type app-image --name GeneradorTXT --input build\entrada --main-jar GeneradorTXT.jar --main-class deudores.Main --icon recursos\icono.ico --dest dist || goto error
echo.
echo Listo: dist\GeneradorTXT\GeneradorTXT.exe
exit /b 0
:error
echo.
echo Hubo un error, no se pudo armar.
exit /b 1
