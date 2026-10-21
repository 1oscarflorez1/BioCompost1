# Despliegue en la web (hosting gratuito)

La aplicación se publica con la misma arquitectura de tres capas, cada una en un servicio gratuito:

```
Navegador ──► Frontend (Render, sitio estático) ──► API FastAPI (Render, web service) ──► Oracle Autonomous Database (Oracle Cloud)
```

| Capa | Plataforma | Plan | Dirección |
|---|---|---|---|
| Frontend | [Render](https://render.com) – Static Site | Gratis | `https://biocompost-web.onrender.com` |
| Backend (API) | Render – Web Service (Python) | Gratis | `https://biocompost-api.onrender.com` (Swagger en `/docs`) |
| Base de datos | [Oracle Cloud Free Tier](https://www.oracle.com/cloud/free/) – Autonomous Database | Always Free | Solo accesible por la API (conexión cifrada con wallet) |

El repositorio ya trae lo necesario: `render.yaml` (crea los dos servicios de Render),
`database/00_usuario_nube.sql` (crea el usuario en la nube), `.env.nube.example` y `cargar_datos_nube.bat`
(cargan las tablas desde el computador). El código detecta solo dónde corre: en `localhost` usa la API local y
Oracle en Docker; publicado, usa la API de Render y Oracle Cloud.

> **Nunca suba a GitHub** la carpeta `wallet/` ni el archivo `.env.nube`: contienen las llaves de la base de
> datos (ya están en `.gitignore`).

---

## Paso 1. Crear la base de datos en Oracle Cloud (≈ 20 min)

1. **Cuenta.** Entre a <https://www.oracle.com/cloud/free/> → *Start for free*. Oracle pide correo, celular y
   una tarjeta débito o crédito **solo para verificar la identidad** (los servicios *Always Free* no se cobran).
   Como *Home Region* elija **Colombia Central (Bogota)** (o la más cercana); no se puede cambiar después.
2. **Crear la base.** Menú ☰ → *Oracle Database* → *Autonomous Database* → **Create Autonomous Database**:
   - *Display name* y *Database name*: `biocompost`
   - *Workload type*: **Transaction Processing**
   - Active el interruptor **Always Free**
   - *Password* del usuario ADMIN: anótela en un lugar seguro.
   - *Network access*: deje **Secure access from everywhere** (opción por defecto).
   - Pulse **Create** y espere a que el estado diga **Available** (2–5 minutos).
3. **Crear el usuario de la aplicación.** En la página de la base → **Database actions → SQL** (entra como ADMIN).
   Abra `database/00_usuario_nube.sql`, cambie `[CLAVE_BIOCOMPOST]` por una clave nueva (12 a 30 caracteres,
   con mayúsculas, minúsculas y números), péguelo y pulse **Run Script** (F5). Esta clave es la `DB_PASSWORD`.
4. **Descargar el wallet** (las llaves de conexión). En la página de la base → **Database connection** →
   **Download wallet** → escriba una contraseña para el wallet → descargue `Wallet_biocompost.zip`.
   Descomprímalo en una carpeta llamada **`wallet`** dentro de la carpeta del proyecto (`BioCompost1\wallet`).
   Dentro debe ver, entre otros, `tnsnames.ora` y `ewallet.pem`.

## Paso 2. Crear las tablas y cargar los datos (≈ 5 min)

1. Copie `.env.nube.example` como **`.env.nube`** (en la raíz del proyecto) y complete:
   `DB_PASSWORD` (paso 1.3), `DB_WALLET_PASSWORD` (paso 1.4) y `DB_DSN`. El `DB_DSN` es uno de los nombres que
   aparecen en `wallet\tnsnames.ora`; use el que termina en **`_tp`** (por ejemplo `biocompost_tp`).
2. Doble clic en **`cargar_datos_nube.bat`** → confirme con `S`. Debe terminar mostrando los registros de las
   7 tablas (ROLES 2, USUARIOS 4, PROVEEDORES 8, …) y "Base de datos lista".

   *Alternativa sin el computador:* en *Database actions* inicie sesión con el usuario `BIOCOMPOST` y ejecute,
   en la hoja SQL, el contenido de `01_tables.sql`, `02_constraints.sql` y `03_data.sql` (en ese orden, F5).

## Paso 3. Publicar la API y el frontend en Render (≈ 15 min)

1. **Cuenta.** Entre a <https://render.com> → *Get Started* → **GitHub**, con la cuenta dueña del repositorio
   (`1oscarflorez1`), y autorice a Render a leer el repositorio `BioCompost1`.
2. **Crear los servicios.** En el panel de Render: **New + → Blueprint** → elija el repositorio `BioCompost1`.
   Render lee `render.yaml` y muestra los servicios `biocompost-api` y `biocompost-web`. Le pedirá tres valores:

   | Variable | Valor |
   |---|---|
   | `DB_PASSWORD` | la clave del usuario `biocompost` (paso 1.3) |
   | `DB_DSN` | el mismo de `.env.nube`, por ejemplo `biocompost_tp` |
   | `DB_WALLET_PASSWORD` | la contraseña del wallet (paso 1.4) |

   Pulse **Apply**. `JWT_SECRET` lo genera Render solo.
3. **Subir el wallet como archivos secretos.** Entre al servicio **biocompost-api → Environment → Secret Files**
   y agregue dos archivos, copiando su contenido desde la carpeta `wallet` (ábralos con el Bloc de notas):
   - *Filename* `tnsnames.ora` → contenido de `wallet\tnsnames.ora`
   - *Filename* `ewallet.pem` → contenido de `wallet\ewallet.pem`

   Guarde (*Save Changes*) y luego **Manual Deploy → Deploy latest commit**. Render deja esos archivos en
   `/etc/secrets`, que es la carpeta indicada en `DB_WALLET_DIR`.
4. **Verificar.**
   - API: <https://biocompost-api.onrender.com/api/salud> debe responder `{"api":"ok","base_datos":"ok"}`.
   - Swagger: <https://biocompost-api.onrender.com/docs>
   - Aplicación: <https://biocompost-web.onrender.com> → login con los usuarios de prueba del README.

> **Si Render le pone otro nombre** a un servicio (por ejemplo `biocompost-api-x1y2`, porque el nombre ya
> existía): cambie la URL en `frontend/js/config.js` (`API_NUBE`) y la variable `CORS_ORIGINS` del servicio
> `biocompost-api` por la dirección real del frontend, y suba el cambio a GitHub (Render se actualiza solo).

## Paso 4. Antes de presentar

- **Despertar el servidor.** En el plan gratuito de Render la API se apaga tras 15 minutos sin uso y la
  primera petición tarda hasta 1 minuto (el login muestra un aviso). Abra la página 2–3 minutos antes.
- **Base de datos detenida.** Oracle detiene una base *Always Free* que lleva 7 días sin uso. Si
  `/api/salud` dice `"sin conexión"`, entre a Oracle Cloud → su base → **Start**.
- **Datos de demostración.** Para volver a los datos originales en la nube, ejecute de nuevo `cargar_datos_nube.bat`.
- **Hora.** Oracle Cloud trabaja en hora UTC (5 horas adelante de Colombia); solo se nota en la fecha y hora
  de registro de los datos nuevos cerca de la medianoche.

## Cómo se actualiza

Cada `git push` a la rama `main` vuelve a desplegar automáticamente la API y el frontend en Render. La base de
datos en Oracle Cloud conserva sus datos entre despliegues.

## Ver la base de la nube en SQL Developer

*Nueva conexión* → *Tipo de conexión*: **Cloud Wallet** → *Archivo de configuración*: el `Wallet_biocompost.zip`
→ *Usuario* `biocompost` y su clave → *Servicio* `biocompost_tp` → **Probar** → **Conectar**.

## Solución de problemas

| Síntoma | Causa probable y solución |
|---|---|
| `/api/salud` → `"base_datos":"sin conexión"` | `DB_DSN` mal escrito, faltan los *Secret Files* o la base está detenida (Paso 4) |
| En los *Logs* de Render: `DPY-4011` o error de wallet | La contraseña `DB_WALLET_PASSWORD` no es la del wallet, o `ewallet.pem` quedó incompleto al copiarlo |
| `ORA-01017` (usuario o contraseña inválidos) | `DB_PASSWORD` no coincide con la clave del paso 1.3 |
| El login dice "No hay conexión con el servidor" | La API está despertando (espere un minuto) o `API_NUBE` en `config.js` no es la URL real de la API |
| La consola del navegador muestra un error de CORS | `CORS_ORIGINS` debe ser exactamente la URL del frontend, con `https://` y sin `/` al final |
| `cargar_datos_nube.bat` falla con `ORA-01950` | Al usuario le falta cuota: como ADMIN ejecute `ALTER USER biocompost QUOTA UNLIMITED ON DATA;` |

## Límites del plan gratuito

| Servicio | Límite | Efecto en el proyecto |
|---|---|---|
| Render Web Service (free) | 512 MB de RAM, se suspende tras 15 min sin uso, 750 h al mes | Primera petición lenta; suficiente para la demostración |
| Render Static Site | Gratis, sin suspensión | El frontend siempre carga rápido |
| Oracle Autonomous Database (Always Free) | 1 OCPU, 20 GB, se detiene tras 7 días sin uso | Sobra para los datos del proyecto |
