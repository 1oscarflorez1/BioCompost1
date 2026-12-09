# BioCompost Móvil (Android)

App Android nativa de BioCompost para el trabajo en campo: registrar recolecciones, consultar pilas y
lotes, ver alertas e indicadores. Consume **la misma API REST** que el frontend web, así que todas las reglas
de negocio y los permisos siguen en el backend.

```
App Android (Java + XML) → Firebase Authentication (solo el inicio de sesión)
                         → API REST FastAPI (/api/...) → Oracle Database
```

- Lenguaje: **Java 17 + vistas XML** (sin Kotlin ni Compose). Paquete raíz `com.biocompost.app`.
- Librerías (versiones fijas en `gradle/libs.versions.toml`): Material 3, AppCompat, ConstraintLayout,
  Navigation (sin Safe Args), ViewModel + LiveData, SwipeRefreshLayout, Retrofit + Gson, OkHttp, Firebase Auth.
- `minSdk 24` (Android 7.0), `targetSdk 36`, `compileSdk 37`. ViewBinding activado.

> Reglas del equipo: identificadores, comentarios y textos en español; código claro; **no agregar
> dependencias** ni cambiar versiones en `libs.versions.toml` sin acordarlo con todos.

---

## 1. Requisitos

| Herramienta | Detalle |
|---|---|
| Android Studio | Una versión compatible con **Android Gradle Plugin 9.3** (Android Studio 2026.1.3 o más nuevo; con esa se fijaron las versiones). Si el asistente ofrece "actualizar AGP", no lo acepte sin acordarlo con el equipo |
| JDK | El que trae Android Studio (JetBrains Runtime). El código se compila con nivel de lenguaje Java 17 |
| Android SDK | *Android SDK Platform 37* (Android Studio la ofrece instalar al sincronizar) |
| Emulador o celular | Android 7.0 o superior. En el celular, active *Opciones de desarrollador > Depuración USB* |
| Backend | Opcional: la app debug apunta por defecto a `https://biocompost-api.onrender.com/` |

## 2. Abrir el proyecto

1. Android Studio → **Open** → seleccione la carpeta **`movil/`** (no la raíz del repositorio).
2. Espere la sincronización de Gradle (la primera vez descarga Gradle 9.6.1 y las librerías).
3. Elija un emulador o celular y pulse **Run ▶** (configuración `app`).

### `local.properties` (no se sube a GitHub)

Android Studio crea `movil/local.properties` con `sdk.dir=...` (la ruta del SDK). Ahí mismo puede agregar,
**solo para el build debug**, la dirección del backend:

```properties
# Backend local desde el EMULADOR (10.0.2.2 es el "localhost" del computador)
biocompost.baseUrl=http://10.0.2.2:8000/
```

| Caso | Valor de `biocompost.baseUrl` |
|---|---|
| Sin la línea (por defecto) | Se usa Render: `https://biocompost-api.onrender.com/` |
| Emulador + backend local (`uvicorn main:app --reload`) | `http://10.0.2.2:8000/` |
| Celular por USB + backend local | Ejecute `adb reverse tcp:8000 tcp:8000` y use `http://127.0.0.1:8000/` |
| Celular por Wi-Fi | Use la dirección `https://…trycloudflare.com/` de `compartir.bat` (opción A de `docs/despliegue.md`) |

El build **release** siempre usa Render. Por seguridad, el tráfico sin cifrar (`http://`) solo se permite en
el build debug y únicamente hacia `10.0.2.2`, `localhost` y `127.0.0.1`; por eso una IP de la red local como
`http://192.168.x.x` no funciona.

> Render (plan gratis) se suspende tras 15 min sin uso: la primera petición puede tardar ~50 s. La app lo
> "despierta" al abrir (`GET /api/salud`) y, si la carga pasa de 5 s, muestra *"Despertando el servidor…"*.

## 3. Modo desarrollo (sin Firebase)

Mientras **no exista** `movil/app/google-services.json`, Firebase no se inicializa y:

- En el build **debug**, la pantalla de login muestra *"Modo desarrollo: Firebase no está configurado; se usa el
  login directo de la API"* y entra con `POST /api/auth/login` usando los usuarios de `database/03_data.sql`:

  | Correo | Contraseña | Rol |
  |---|---|---|
  | `admin@biocompost.com` | `Admin2026*` | ADMINISTRADOR |
  | `carlos.rodriguez@biocompost.com` | `Recolector2026*` | RECOLECTOR |
  | `diana.torres@biocompost.com` | `Recolector2026*` | RECOLECTOR |
  | `pedro.salazar@biocompost.com` | `Recolector2026*` | (inactivo: debe responder 403) |

- En el build **release**, el login responde *"El inicio de sesión no está configurado"*.

Así cada integrante puede programar su módulo desde el primer día, sin esperar la configuración de Firebase.

## 4. Cómo funciona el inicio de sesión con Firebase

1. La app inicia sesión en **Firebase Authentication** con correo y contraseña.
2. Envía el *ID token* de Firebase a **`POST /api/auth/firebase`** (`{"id_token": "..."}`).
3. El backend lo verifica con `firebase-admin`, busca el correo en la tabla `USUARIOS` (debe existir, estar
   activo y tener el correo verificado en Firebase) y responde **igual que `/api/auth/login`**:
   `access_token` de BioCompost + usuario con `rol` (`ADMINISTRADOR` o `RECOLECTOR`).
4. Desde ahí la app usa ese `access_token` en `Authorization: Bearer …`. Los permisos salen del **rol en Oracle**,
   nunca de Firebase. Cuando el token de BioCompost vence (8 h), la app lo renueva al abrir pidiendo a Firebase
   un ID token nuevo, sin volver a escribir la contraseña.

| Respuesta de `/api/auth/firebase` | Significado |
|---|---|
| 200 | Sesión iniciada |
| 401 | Token de Firebase inválido o vencido |
| 403 | Correo no verificado, no registrado en BioCompost o usuario inactivo |
| 503 | El servidor no tiene configurada la llave de Firebase |

## 5. Configurar Firebase (responsable: Robin)

### 5.1 Proyecto y app Android

1. Entre a <https://console.firebase.google.com> → **Agregar proyecto** (por ejemplo `biocompost`). Google
   Analytics no es necesario.
2. En el proyecto: **Agregar app → Android** → nombre del paquete **`com.biocompost.app`** (exacto). La huella
   SHA-1 no hace falta para correo y contraseña.
3. Descargue **`google-services.json`** y cópielo en **`movil/app/google-services.json`**. Sincronice Gradle:
   el plugin de Google Services se aplica solo cuando ese archivo existe.

   `google-services.json` no contiene secretos (solo identifica el proyecto), así que puede subirse al
   repositorio. Tenga en cuenta que, con el archivo presente, la app usa **siempre** Firebase: el backend al
   que apunte (Render o el local) debe tener la llave del paso 5.3, o el login responderá 503. Para volver al
   modo desarrollo en su computador, saque el archivo de `movil/app/` (sin hacer commit de ese cambio).

### 5.2 Autenticación

1. **Authentication → Comenzar → Sign-in method** → habilite **Correo electrónico/contraseña** (sin
   "vínculo de correo electrónico").
2. **Authentication → Settings (Configuración) → User actions (Acciones del usuario)** → **desactive**
   *Enable create (sign-up)* / *Habilitar la creación*. Así nadie puede crearse una cuenta desde una app; las
   cuentas solo se crean con el script del paso 5.4. (Aunque alguien lo lograra, la API lo rechazaría con 403
   porque su correo no está en `USUARIOS`.)

### 5.3 Llave de la cuenta de servicio (backend)

1. **Configuración del proyecto (engranaje) → Cuentas de servicio → SDK de Firebase Admin → Generar nueva
   clave privada**. Se descarga un JSON (`…-firebase-adminsdk-….json`).
2. **Es una credencial secreta**: nunca la suba a GitHub ni la comparta por chats públicos. El `.gitignore`
   de la raíz ya ignora `firebase-credenciales.json` y `*firebase-adminsdk*.json`.
3. **Backend local:** guárdela en la raíz del repositorio como `firebase-credenciales.json` y agregue al
   `.env` de la raíz:

   ```env
   FIREBASE_CREDENTIALS_FILE=firebase-credenciales.json
   ```

   Instale las dependencias (incluye `firebase-admin`): en `backend/`, con el entorno virtual activo,
   `pip install -r requirements.txt`. Reinicie `uvicorn`.
4. **Render:** servicio **biocompost-api → Environment**:
   - **Secret Files → Add Secret File**: nombre `firebase-credenciales.json`, contenido = el JSON completo.
   - **Environment Variables → Add**: `FIREBASE_CREDENTIALS_FILE` = `/etc/secrets/firebase-credenciales.json`.
   - **Save Changes → Manual Deploy**. (Esta variable no está en `render.yaml`: se agrega a mano en el panel.)
   - Alternativa sin archivo: variable `FIREBASE_CREDENTIALS` con el contenido del JSON como texto.
5. Comprobación: en `…/docs`, `POST /api/auth/firebase` con un `id_token` cualquiera de 20+ caracteres debe
   responder **401** (llave cargada). Si responde **503**, el servidor no encontró la llave o falta
   `firebase-admin`: revise los *Logs*.

### 5.4 Crear las cuentas de los usuarios

Las cuentas de Firebase se crean **con el script**, no desde la consola (las creadas a mano en la consola
quedan con el correo sin verificar y la API las rechaza con 403). Con Oracle en ejecución y la llave en el
`.env`, desde `backend/` con el entorno virtual activo:

```bash
python scripts/crear_cuentas_firebase.py admin@biocompost.com carlos.rodriguez@biocompost.com diana.torres@biocompost.com
```

- Solo crea cuentas para correos que existan en `USUARIOS` y estén **activos**; los demás se omiten.
- Pide una **contraseña temporal** (mín. 8 caracteres, letras y números) que se asigna a todas las cuentas de
  esa ejecución; ejecútelo varias veces si quiere contraseñas distintas. Nunca la imprime.
- Si la cuenta ya existe en Firebase, lo informa y no la modifica.
- La contraseña de Firebase es independiente de la del login web. Entréguela a cada persona por un medio
  privado.
- Usuario nuevo: el administrador lo crea en la web (**Usuarios**) y luego se ejecuta el script con su correo.
- Para cambiar la contraseña de una cuenta de prueba: elimínela en **Authentication → Users** y vuelva a
  ejecutar el script.

---

## 6. Estructura del código y responsables

```
app/src/main/java/com/biocompost/app/
├── BioCompostApp.java          Application: despierta el servidor al abrir la app
├── MainActivity.java           Toolbar, navegación inferior, menú (perfil / cerrar sesión), sesión expirada
├── util/                       Resource, ApiError, ApiErrorParser, Event, Formatos
├── auth/                       SessionManager, SessionEvents, AuthInterceptor, FirebaseAuthManager
├── data/
│   ├── remote/                 ApiClient (Retrofit) y una interfaz por recurso: AuthApi, DashboardApi, ...
│   │   └── dto/                Clases que Gson llena con el JSON de la API (un archivo por clase)
│   └── repository/             BaseRepository + un repositorio por módulo (devuelven LiveData<Resource<T>>)
└── ui/
    ├── common/                 StateViewHelper (cargando/vacío/error), RoleUi, FormUtil (formularios),
    │                           ResultadoNavegacion (mensaje al volver), ColoresFase
    ├── splash/  login/  perfil/  dashboard/      Listas (base común)
    ├── recolecciones/          Oscar Florez
    ├── reportes/               Oscar Florez
    ├── pilas/                  Sergio Rosas  (pilas, detalle y monitoreo)
    └── lotes/                  Robin Guzman  (lotes, trazabilidad y nuevo lote)
app/src/main/res/               layout/, navigation/nav_graph.xml, menu/, drawable/ (íconos ic_*), values/
app/src/debug/res/xml/          network_security_config.xml (http solo hacia el backend local)
```

| Responsable | Pantallas (`ui/`) | Datos que usa (`data/`) |
|---|---|---|
| **Oscar Florez** | `recolecciones/`, `reportes/` | `RecoleccionApi`, `ProveedorApi`, `ReporteApi`, `RecoleccionRepository`, `ProveedorRepository`, `ReporteRepository` |
| **Sergio Rosas** | `pilas/` | `PilaApi`, `MonitoreoApi`, `PilaRepository` |
| **Robin Guzman** | `lotes/` + configuración de Firebase | `LoteApi`, `LoteRepository`; revisa `FirebaseAuthManager` y `AuthRepository` |
| Base común (ya lista) | `splash/`, `login/`, `perfil/`, `dashboard/`, `common/` | `util/`, `auth/`, `ApiClient`, `BaseRepository`, `AuthApi`, `DashboardApi` |

Los cambios en la base común (`util/`, `auth/`, `ui/common/`, `MainActivity`, `nav_graph.xml`, tema) afectan
todas las pantallas: acuérdelos con el equipo antes de hacerlos.

## 7. Estado de las pantallas

| Pantalla | Clase | Estado | Responsable | Endpoints |
|---|---|---|---|---|
| Inicio de la app | `ui.splash.SplashFragment` | Lista | Base | `GET /api/salud` (despertar), renovación con Firebase |
| Iniciar sesión | `ui.login.LoginFragment` + `LoginViewModel` | Lista | Base | `POST /api/auth/firebase` (o `/api/auth/login` en modo desarrollo) |
| Inicio (dashboard) | `ui.dashboard.DashboardFragment` + `DashboardViewModel` | Lista · **patrón de referencia** | Base | `GET /api/dashboard` |
| Perfil | `ui.perfil.PerfilFragment` | Lista | Base | (datos de la sesión guardada) |
| Recolecciones | `ui.recolecciones.RecoleccionesFragment` | Lista · búsqueda por proveedor o municipio, filtros Todas/Mías y por clasificación; eliminar solo admin | Oscar | `GET` y `DELETE /api/recolecciones` |
| Nueva / editar recolección | `ui.recolecciones.RecoleccionFormFragment` (arg. `idRecoleccion`, -1 = nueva) | Lista · `RecoleccionValidador` | Oscar | `GET /api/proveedores?activo=S`, `GET /api/pilas?solo_activas=true`, `POST`/`PUT /api/recolecciones` |
| Reportes | `ui.reportes.ReportesFragment` | Lista · consolidado mensual y aporte por proveedor; botón **Descargar** en cada uno (CSV igual al de la web, `ReporteCsv`) | Oscar | `GET /api/reportes/anios`, `/mensual`, `/proveedores` |
| Pilas | `ui.pilas.PilasFragment` | Lista · filtro por fase | Sergio | `GET /api/pilas?fase=` |
| Detalle de pila | `ui.pilas.PilaDetalleFragment` (arg. `idPila`) | Lista · historial de mediciones | Sergio | `GET /api/pilas/{id}`, `GET /api/monitoreos?id_pila=` |
| Registrar monitoreo | `ui.pilas.MonitoreoFormFragment` (arg. `idPila`) | Lista · solo admin · `MonitoreoValidador` | Sergio | `POST /api/monitoreos` |
| Lotes | `ui.lotes.LotesFragment` | Lista · búsqueda y filtro por estado | Robin | `GET /api/lotes?texto=&estado=` |
| Detalle / trazabilidad | `ui.lotes.LoteDetalleFragment` (arg. `idLote`) | Lista · botón "Ver pila" | Robin | `GET /api/lotes/{id}/trazabilidad` |
| Nuevo lote | `ui.lotes.LoteFormFragment` | Lista · solo admin · `LoteValidador` | Robin | `GET /api/pilas`, `POST /api/lotes` |

Requisitos del curso cubiertos en el móvil: CRUD de recolecciones (crear, consultar, editar y eliminar),
búsqueda y filtros en varios módulos (recolecciones, pilas, lotes), control de acceso por rol visible en la
interfaz y aplicado en el backend, manejo de errores con mensajes en español y reportes consolidados.

## 8. Cómo está hecha cada pantalla (para explicarla en la sustentación)

Todas siguen la estructura de `DashboardFragment` y `DashboardViewModel` (están comentados paso a paso):

1. **Nombre y paquete de la clase** fijos: `nav_graph.xml` depende de ellos.
2. **ViewModel** (`AndroidViewModel`) con un `MutableLiveData` disparador y `Transformations.switchMap` hacia el
   repositorio; cada cambio del disparador (refrescar, filtrar) hace una petición nueva:

   ```java
   pilas = Transformations.switchMap(faseSeleccionada, fase -> repo.listar(fase));
   ```

3. **Layout** con ViewBinding e `<include android:id="@+id/estado" layout="@layout/view_state"/>`. En el
   fragment, `StateViewHelper` muestra cargando / vacío / error con botón Reintentar:
   `if (helper.renderizar(recurso, R.string.…_vacio_titulo, R.string.…_vacio_mensaje)) { pintar(recurso.data); }`.
4. **Ciclo de vida**: observe con `getViewLifecycleOwner()`; en `onDestroyView` llame `helper.liberar()` y
   ponga `binding = null`.
5. **Navegación** sin Safe Args, con `Bundle` y estas claves exactas: `"idRecoleccion"`, `"idPila"`, `"idLote"`:

   ```java
   Bundle args = new Bundle();
   args.putInt("idPila", pila.idPila);
   NavHostFragment.findNavController(this).navigate(R.id.pilaDetalleFragment, args);
   // En el destino: int idPila = requireArguments().getInt("idPila", -1);
   ```

6. **Permisos en la interfaz** con `RoleUi` (por ejemplo, ocultar "Eliminar" si
   `!RoleUi.puedeEliminarRecoleccion(SessionManager.get(requireContext()))`). La seguridad real está en el
   backend: si algo se cuela, responde 403 y la app muestra el mensaje.
7. **Errores**: muestre `error.getMensaje()` (ya viene en español). En formularios, un 422 trae el error de cada
   campo: `til_peso.setError(error.getErrorDeCampo("peso_kg"))`.
8. **Formatos y fechas**: use `Formatos` (`kg`, `toneladas`, `fecha`, `etiquetaFase`, …). Las fechas se envían
   como `yyyy-MM-dd` (`Formatos.hoyIso()`, `Formatos.isoDesdeUtcMillis()` para `MaterialDatePicker`).
   **No use `java.time`** (no existe en Android 7).
9. **Textos** en un archivo por módulo (`strings_recolecciones.xml`, `strings_pilas.xml`, `strings_lotes.xml`,
   `strings_reportes.xml`) con su prefijo, para evitar conflictos al unir ramas.
10. **Formularios** (`ui/common/FormUtil`): selector de fecha sin desfase de zona horaria y sin días futuros,
    números con coma o punto, desplegables y marcado de errores por campo. Cada formulario valida primero con su
    **validador en Java puro** (`RecoleccionValidador`, `MonitoreoValidador`, `LoteValidador`), que repite las
    reglas del backend (y tiene sus pruebas JUnit); si el backend igual responde 422, el error se marca en el campo.
11. **Volver de un formulario**: al guardar, `ResultadoNavegacion.volverConMensaje(...)` regresa a la pantalla
    anterior, que muestra el Snackbar ("Recolección registrada") y se actualiza sola.

**Descargar reportes (CSV)**: cada reporte tiene un botón "Descargar" que guarda lo que está en pantalla con el
mismo formato del CSV de la web (`;`, comillas, BOM UTF-8). `ReporteCsv` (Java puro, con pruebas) arma el texto y
`ui/common/DescargaArchivos` lo guarda sin pedir permisos: en Android 10+ directo en **Descargas** (MediaStore) y en
Android 7-9 con el selector "Guardar como"; al terminar, un diálogo ofrece "Abrir" (Excel, Hojas de cálculo) o "Compartir" (WhatsApp, correo, Drive); si no hay app para abrir CSV, ofrece compartir.

Las pruebas unitarias locales (JUnit 4) van en `app/src/test/java/com/biocompost/app/…`: los validadores de los
tres formularios, el rango de fechas y los CSV de reportes, `ApiErrorParser` y `Formatos`. Se ejecutan con clic derecho →
**Run** o con `gradlew testDebugUnitTest`.

## 9. Problemas frecuentes

| Síntoma | Causa / solución |
|---|---|
| El login dice "Modo desarrollo…" | No existe `app/google-services.json` (normal mientras se desarrolla) |
| "El inicio de sesión con Firebase no está configurado en el servidor" (503) | Al backend le falta `FIREBASE_CREDENTIALS_FILE` (paso 5.3) o `firebase-admin` |
| "La cuenta de Firebase no tiene el correo verificado" (403) | La cuenta se creó desde la consola: elimínela y créela con el script (paso 5.4) |
| "El correo no está registrado en BioCompost…" (403) | El correo no existe en `USUARIOS`: créelo primero en la web |
| "Correo o contraseña incorrectos" | Contraseña de Firebase errada (es distinta de la del login web) |
| No conecta con el backend local | Use `http://10.0.2.2:8000/` en el emulador y verifique que `uvicorn` esté corriendo |
| La primera carga tarda casi un minuto | Render estaba suspendido; espere o pulse Reintentar |
| "Tu sesión expiró. Inicia sesión de nuevo" | El token de BioCompost venció o el usuario fue desactivado |
