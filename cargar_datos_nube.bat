@echo off
REM ==========================================================
REM  BioCompost - Crea las tablas y carga los datos de prueba en la
REM  base de Oracle Cloud (Autonomous Database), usando .env.nube y el
REM  wallet de la carpeta "wallet". Ver docs/despliegue.md (paso 3).
REM ==========================================================
title BioCompost - Cargar datos en la nube
cd /d "%~dp0"

if not exist ".env.nube" (
  echo [X] Falta el archivo .env.nube. Copie .env.nube.example como .env.nube y complete los datos.
  pause
  exit /b 1
)
if not exist "wallet\tnsnames.ora" (
  echo [X] Falta el wallet. Descomprima el wallet de Oracle Cloud en la carpeta "wallet".
  pause
  exit /b 1
)

echo Esto BORRA y vuelve a crear las tablas en la base de Oracle Cloud.
choice /C SN /M "Desea continuar"
if errorlevel 2 exit /b 0

set "ARCHIVO_ENV=.env.nube"
cd backend
.venv\Scripts\python init_db.py
pause
