# Guion de la sustentación — BioCompost Móvil

Corresponde a la presentación **"BioCompost Móvil — Sustentación final"** (10 diapositivas,
`BioCompost_Movil_Sustentacion_final.pdf`). El guion sigue el orden de las diapositivas y dice en cada una
**quién habla, qué dice, qué señala en pantalla y cuánto tiempo tiene**. Al final están la demostración paso a
paso, el plan B y el banco de preguntas.

El texto entre comillas es una guía para hablar con naturalidad: no lo lean palabra por palabra, pero **digan las
cifras exactas**, porque son las que están en la diapositiva y las que se pueden comprobar en el código.

## Reparto y tiempos

| Diapositiva | Tema | Presenta | Tiempo |
|---|---|---|---|
| 1 | Portada | Los tres (abre Robin) | ≈ 45 s |
| 2 | Arquitectura de la app | Oscar | ≈ 1 min 30 s |
| 3 | Las cinco pestañas y los roles | Oscar → Sergio → Robin | ≈ 2 min |
| 4 | Consumo de la API y mensajes de error | Oscar | ≈ 1 min 15 s |
| 5 | Login con Firebase | Robin | ≈ 1 min 30 s |
| 6 | Seguridad | Robin | ≈ 1 min 15 s |
| 7 | Interfaz y estados de pantalla | Sergio | ≈ 1 min 15 s |
| 8 | Pruebas y estado | Sergio | ≈ 1 min |
| 9 | Demostración en vivo | Los tres, por turnos | ≈ 6 min |
| 10 | Conclusiones y preguntas | Los tres | ≈ 1 min + preguntas |
| | **Total** | | **≈ 17 min + preguntas** |

Resumen por persona:

- **Robin Guzman:** portada, Lotes en la diapositiva 3, Firebase (5), seguridad (6), y los pasos 1, 4 y 6 de la demo.
- **Oscar Florez:** arquitectura (2), Recolecciones y Reportes en la diapositiva 3, consumo de la API (4), y los pasos 3 y 7 de la demo.
- **Sergio Rosas:** Inicio y Pilas en la diapositiva 3, interfaz (7), pruebas (8), y los pasos 2, 5 y 8 de la demo.

---

## Antes de empezar (30 minutos antes)

1. **El backend publicado debe tener el login con Firebase.** Abran `https://biocompost-api.onrender.com/docs` y
   prueben `POST /api/auth/firebase` con un `id_token` cualquiera de 20 caracteres o más:
   - **401:** listo.
   - **404:** falta fusionar la rama `feature/movil` en `main` y volver a desplegar en Render.
   - **503:** Render no tiene la llave de Firebase.
2. **Despertar Render** 10 minutos antes: abrir `/api/salud` en el navegador. El plan gratuito se duerme a los
   15 minutos sin uso y la primera petición tarda hasta un minuto.
3. **Datos de prueba originales:** ejecutar `reiniciar_datos.bat` (local) o volver a cargar los datos en la nube,
   para que las cifras del Inicio coincidan con lo que se va a decir.
4. **Celular:**
   - La app instalada (APK firmado), con la sesión cerrada, el brillo al máximo y las notificaciones en silencio.
   - Duplicación de pantalla al proyector (por ejemplo, scrcpy por USB o la función de proyección del celular).
   - Tener a mano las contraseñas de **Firebase** de Carlos (recolector) y del administrador. Son distintas de
     las del login web.
5. **Computador:**
   - La página web abierta con la sesión del administrador, en **Recolecciones** (paso 3 de la demo).
   - Postman con la colección `tests/BioCompost.postman_collection.json` y una petición
     `DELETE /api/recolecciones/{id}` preparada (paso 4).
6. **Respaldo:** el video grabado de la demo, abierto y pausado en el primer segundo, y el emulador con el backend
   local listo (ver *Plan B*).

---

## Diapositiva 1 · Portada (≈ 45 s)

**Robin:** "Buenos días, profesor y compañeros. Somos el equipo de BioCompost. En la primera entrega construimos
el sistema web de trazabilidad: desde que un residuo orgánico se pesa en una plaza de mercado, una finca o una
agroindustria, hasta que sale convertido en un lote de abono. Hoy presentamos **BioCompost Móvil**: la app Android
para que ese registro se haga en campo, desde el celular de quien pesa el residuo. Yo soy Robin Guzman y estuve
a cargo de la base de datos, Firebase y la seguridad."

**Oscar:** "Yo soy Oscar Florez; trabajé la arquitectura de la app, el consumo de la API y la integración."

**Sergio:** "Y yo soy Sergio Rosas; trabajé los indicadores, la interfaz y las pruebas."

**Robin:** "Les vamos a mostrar cómo está construida la app, cómo se conecta con el backend que ya teníamos,
cómo la protegimos y, al final, la veremos funcionando en vivo."

> **Señalar:** el subtítulo "El residuo orgánico, registrado desde el celular de quien lo pesa". Es la idea central.

---

## Diapositiva 2 · Arquitectura (Oscar, ≈ 1 min 30 s)

**Oscar:** "La decisión más importante del proyecto está en el título: **la app nunca toca Oracle**. Todo pasa por
la misma API FastAPI que usa la página web.

> **Señalar** la caja de la izquierda.

La app es Android nativa y sigue la arquitectura **MVVM**, en cuatro capas:
- El **Fragment con su XML** es lo que ve el usuario.
- El **ViewModel con LiveData** guarda el estado de la pantalla. Por eso, si se gira el celular, no se pierden los
  filtros ni lo que se estaba escribiendo.
- El **Repository** es el único que sabe pedir datos. Hay un repositorio por módulo.
- **Retrofit con OkHttp** hace las peticiones HTTPS, convierte el JSON y agrega el token en cada petición.

> **Señalar** las flechas y las otras dos cajas.

La app habla con la API por HTTPS, y solo la API habla con Oracle por SQL. La API es la misma de la web: **42
endpoints**, y para el móvil agregamos **uno solo**, `/api/auth/firebase`, que explicará Robin. Oracle sigue con
sus **7 tablas**: es una sola fuente de verdad para la web y el móvil. Lo que se registra en el celular aparece de
inmediato en la web.

> **Señalar** las cuatro cajas de abajo.

En tecnología:
- **Java 17 con vistas XML**, nativo y compatible desde Android 7.
- **Firebase Authentication**, solo para iniciar sesión.
- **Retrofit y Gson**, con **8 servicios**, uno por recurso de la API, y **26 DTO**, que son las clases que
  reciben el JSON.
- **Material Design 3** para la interfaz: tarjetas, barra inferior de navegación y estados de pantalla."

> **Si sobra tiempo:** "Escogimos Java y XML en lugar de Kotlin o Compose porque es lo que el equipo domina, y así
> los tres podíamos trabajar en paralelo sin aprender un lenguaje nuevo en medio del proyecto."

---

## Diapositiva 3 · Las cinco pestañas (≈ 2 min, cada uno su módulo)

**Oscar:** "Así se organiza la app: una barra inferior con **cinco pestañas** que siguen el recorrido del residuo,
del pesaje al lote de abono. Cada uno les cuenta la parte que construyó.

> **Señalar** Recolecciones.

En **Recolecciones** el recolector registra el pesaje en el sitio: proveedor, tipo de residuo, peso, clasificación
(apto, condicionado o rechazado) y la pila de destino. Puede buscar por proveedor o municipio y filtrar entre
**Todas** y **Mías**, o por clasificación. El formulario valida en el celular las mismas reglas del backend, por
ejemplo que el peso sea mayor que 0 y hasta 50.000 kg, o que la fecha no sea futura.

> **Señalar** Reportes.

En **Reportes** están el consolidado mensual de toneladas transformadas y el aporte por proveedor en un rango de
fechas. Cada reporte tiene un botón **Descargar** que guarda un CSV idéntico al de la web, que se abre en Excel con
las tildes bien, y no pide permisos de almacenamiento."

**Sergio:** "En **Inicio** están los indicadores y las alertas, que explico más adelante.

> **Señalar** Pilas.

En **Pilas** se filtran las pilas por fase de maduración. Al tocar una se ve su detalle: kilos recibidos, última
medición e historial. Desde ahí el administrador registra una medición de temperatura, humedad y pH. Si un valor
sale del rango recomendado, la pila queda con alerta."

**Robin:** "Y en **Lotes** se busca un lote por código o por estado. Lo más importante es la **trazabilidad**: al
abrir un lote se ve de qué pila salió, qué recolecciones llegaron a esa pila y de qué proveedores vinieron. Es la
pregunta que el proyecto responde: de dónde salió este abono.

> **Señalar** la tabla de abajo.

Los permisos son los mismos de la web. El recolector registra recolecciones y edita solo las suyas. Eliminar,
registrar mediciones y crear lotes son acciones del administrador. Para el recolector esas opciones **no aparecen
en la app**, y si alguien intenta hacerlo por fuera de la app, **la API responde 403**. La app oculta; el backend
protege."

---

## Diapositiva 4 · Consumo de la API (Oscar, ≈ 1 min 15 s)

**Oscar:** "Una app que consume una API tiene que decirle al usuario qué pasó cuando algo falla. Para eso hicimos
una clase, `ApiErrorParser`, que convierte cada respuesta en un mensaje claro en español.

> **Recorrer la tabla de arriba hacia abajo.**

- Un **422** significa datos inválidos. La API dice qué campo falló, y la app marca **ese campo exacto** en el
  formulario, por ejemplo el peso.
- Un **401** significa que la sesión venció. La app muestra «Tu sesión expiró» y vuelve sola al inicio de sesión.
- Un **403** es «No tienes permiso para esta acción».
- Un **503** significa que la API está bien pero la base de datos no responde. El usuario ve «No fue posible
  conectar con la base de datos» y un botón **Reintentar**.
- **Sin internet**, el mensaje es «Sin conexión a internet», también con Reintentar.
- El último caso es propio de nuestro despliegue. **Render** en el plan gratuito duerme el servidor después de
  15 minutos sin uso. Si la carga pasa de **5 segundos**, la app avisa «Despertando el servidor, puede tardar
  hasta un minuto». La app además despierta el servidor apenas se abre, para ganar tiempo.

Así el usuario nunca ve un código técnico ni una pantalla congelada. Esta clase tiene sus propias pruebas
automáticas, que mostrará Sergio."

---

## Diapositiva 5 · Firebase (Robin, ≈ 1 min 30 s)

**Robin:** "El enunciado pedía autenticación con Firebase, pero nosotros ya teníamos login con JWT, roles en Oracle y
42 endpoints protegidos. No queríamos rehacer la seguridad. La solución está en el título: **Firebase dice quién
eres; BioCompost decide qué puedes hacer.**

> **Recorrer los cuatro pasos.**

1. El usuario escribe su correo y contraseña, y la app inicia sesión en **Firebase Authentication**.
2. Firebase le entrega a la app un **ID token**, un token firmado por Google que prueba la identidad.
3. La app envía ese token a nuestro único endpoint nuevo, **`POST /api/auth/firebase`**. Ahí el backend verifica la
   firma con la librería oficial **firebase-admin**, confirma que el correo esté verificado y lo busca en nuestra
   tabla **USUARIOS**: debe existir y estar activo.
4. Si todo está bien, la API responde **exactamente lo mismo que el login de la web**: el JWT de BioCompost, que dura
   **8 horas**, con el usuario y su rol.

Desde ahí, la app usa ese JWT en todas las peticiones, igual que la web. Cuando vence, la app pide a Firebase un
token nuevo sin que el usuario vuelva a escribir la contraseña.

> **Señalar** la franja verde.

El resultado: los 42 endpoints, los roles y las respuestas 401 y 403 **no cambiaron**. Solo agregamos un endpoint,
con 4 pruebas automáticas nuevas. Y si mañana el administrador desactiva a un usuario en la web, ese usuario
tampoco entra por el celular, porque el permiso sale de Oracle, no de Firebase."

---

## Diapositiva 6 · Seguridad (Robin, ≈ 1 min 15 s)

**Robin:** "Entre el celular y los datos hay cinco controles.

> **Recorrer la tabla.**

1. **El registro desde la app está desactivado en Firebase.** Nadie puede crearse una cuenta con el correo de un
   administrador para hacerse pasar por él.
2. **Solo se aceptan correos verificados.** Las cuentas no se crean a mano: las crea un script del equipo,
   `crear_cuentas_firebase.py`, que solo crea cuentas para correos que existen y están activos en USUARIOS, y las
   deja verificadas.
3. **El correo debe existir y estar activo en USUARIOS.** Es lo que impide que un usuario desactivado en la web
   siga entrando por el móvil.
4. **La llave de Firebase está fuera de GitHub.** La cuenta de servicio es una credencial secreta: vive en el
   `.env` del computador y como *Secret File* en Render. El `.gitignore` la excluye.
5. **La sesión es privada y, si vence, se cierra.** La app desactiva las copias de seguridad, así que el JWT no se
   copia a la nube ni a otro teléfono. Si la API responde 401, la app borra la sesión y vuelve al login.

A eso se suma lo que ya tenía el backend: contraseñas con bcrypt, consultas con variables de enlace contra
inyección SQL y permisos por rol en cada endpoint. Además, la versión final de la app solo permite HTTPS."

---

## Diapositiva 7 · Interfaz (Sergio, ≈ 1 min 15 s)

**Sergio:** "En la interfaz nos pusimos una regla: **una pantalla nunca queda en blanco; siempre dice qué pasa.**
Toda pantalla que carga datos tiene cuatro estados, manejados por un componente común, `StateViewHelper`, así que
se ven igual en toda la app.

> **Recorrer las cuatro tarjetas.**

- **Cargando:** un indicador circular. Si tarda más de 5 segundos, explica que el servidor está despertando.
- **Vacío:** un ícono y un texto que dicen qué falta, por ejemplo "No hay recolecciones con estos filtros", en vez
  de una lista en blanco.
- **Error:** el mensaje que llega de la API, con un botón **Reintentar** cuando tiene sentido.
- **Contenido:** los datos, y se puede **deslizar hacia abajo para actualizar**.

> **Señalar** la franja de abajo.

La pantalla de **Inicio** muestra **4 indicadores calculados por Oracle**: toneladas desviadas de los vertederos,
kilos de abono producido, rendimiento del proceso y recolecciones del mes. También muestra las **alertas** de
pilas con **más de 70 °C** o con la **humedad fuera del rango de 40 a 65 %**, que son los rangos recomendados para
el compostaje. La app no calcula nada por su cuenta: muestra lo que responde la base de datos, igual que la web.
La app también tiene tema oscuro."

---

## Diapositiva 8 · Pruebas y estado (Sergio, ≈ 1 min)

**Sergio:** "Probamos en cada cambio, no solo el día de la entrega.

> **Señalar** cada cifra.

- **172 pruebas JUnit** en la app:
    - Los validadores de los tres formularios: recolección, medición y lote. Son más de 100 pruebas, y verifican que
    el celular aplique las mismas reglas que el backend.
    - El traductor de errores de la API.
    - Los archivos CSV de los reportes.
    - Los formatos de números y fechas.
- **0 errores** en el análisis estático de Android, que se llama lint.
- **28 pruebas pytest** de la API, de las cuales **4 son nuevas** para el login con Firebase: correo verificado que
  recibe el JWT, correo sin verificar, correo no registrado y servidor sin la llave configurada.

> **Señalar** las dos cajas.

En el móvil está todo listo: el login con Firebase, los roles, el Inicio, Recolecciones, Pilas con monitoreo, Lotes
con trazabilidad, Reportes con descarga en CSV y el Perfil. Hay dos cosas que dejamos **solo en la web a
propósito**: la gestión de usuarios y la de proveedores. Son tareas de oficina del administrador, no del trabajo
en campo, y así la app queda enfocada en quien pesa el residuo."

> **Para la transición:** "Ahora sí, veámosla funcionando."

---

## Diapositiva 9 · Demostración en vivo (≈ 6 min)

Proyectar el celular. Dejar la diapositiva 9 en el otro monitor o impresa, como guía de pasos.

### Paso 1 · Login con Firebase (Robin, ≈ 40 s)
- **Acción:** abrir la app → splash → login. Escribir el correo de **Carlos** (recolector) y su contraseña de
  Firebase → **Ingresar** → aparece el Inicio («Hola, Carlos»). Abrir un momento **Mi perfil** desde el menú
  para mostrar el rol, y volver al Inicio.
- **Robin:** "Inicié sesión con Firebase. Detrás, la app cambió el token de Firebase por el JWT de BioCompost. En el
  perfil se ve el rol de Carlos, Recolector: ese rol vino de Oracle, no de Firebase."
- **Si Render está dormido:** "Este es el aviso de servidor despertando que mostró Oscar." Esperar.

### Paso 2 · Inicio (Sergio, ≈ 40 s)
- **Acción:** mostrar los 4 indicadores, bajar hasta las alertas y deslizar hacia abajo para actualizar.
- **Sergio:** "Estos son los indicadores calculados en Oracle, y aquí las pilas con alerta. Si deslizo hacia abajo,
  la app vuelve a pedir los datos a la API."

### Paso 3 · Nueva recolección (Oscar, ≈ 1 min 15 s)
- **Acción:**
    1. Pestaña **Recolecciones** → botón **+**.
    2. Escoger proveedor, tipo de residuo, clasificación **Apto** (así no pide motivo) y pila. Escribir **peso 0** →
       **Guardar**. El campo se marca en rojo.
    3. Cambiar a **350** kg → **Guardar** → aparece el aviso «Recolección registrada».
    4. En el computador, **actualizar la página web**: la recolección aparece, a nombre de Carlos.
- **Oscar:** "Con peso 0 el formulario marca el campo exacto: el celular aplica la misma regla del backend. Con un
  peso válido se guarda. Y en la web, que usa la misma API y la misma base de datos, ya aparece la recolección,
  registrada a nombre de Carlos porque el recolector se toma del token."

### Paso 4 · Seguridad en el backend (Robin, ≈ 50 s)
- **Acción:** en la lista de Recolecciones, mostrar que Carlos **no tiene la opción Eliminar**. Luego, en
  **Postman**, iniciar sesión como Carlos y enviar `DELETE /api/recolecciones/{id}` → **403**.
- **Robin:** "La app le oculta a Carlos la opción de eliminar. Pero ocultar no es proteger: si alguien toma su token y
  llama la API directamente, el backend responde 403. La seguridad real está en el servidor."

### Paso 5 · Monitoreo con el administrador (Sergio, ≈ 1 min)
- **Acción:**
    1. **Perfil → Cerrar sesión** → entrar como **administrador**.
    2. **Pilas** → tocar una pila activa → **Registrar medición**.
    3. Escribir temperatura **75 °C**, humedad **55 %** y pH **7** → **Guardar**.
    4. Volver al Inicio: la pila aparece en alertas.
- **Sergio:** "Ahora entra el administrador, que sí puede registrar mediciones. Registro 75 °C, por encima del
  máximo de 70, y al volver al Inicio la pila aparece en las alertas."

### Paso 6 · Trazabilidad (Robin, ≈ 40 s)
- **Acción:** **Lotes** → tocar un lote → bajar por el detalle de trazabilidad.
- **Robin:** "Este lote salió de esta pila, y aquí están las recolecciones que llegaron a ella y los proveedores de
  donde vinieron. Del abono podemos volver hasta la plaza de mercado o la finca de origen."

### Paso 7 · Reportes (Oscar, ≈ 40 s)
- **Acción:** **Reportes** → consolidado mensual → **Descargar** → aviso «Reporte guardado en Descargas» → **Abrir**.
  Si el celular no tiene una app de hojas de cálculo, basta con mostrar el aviso.
- **Oscar:** "El consolidado mensual de toneladas transformadas. Lo descargo en CSV y se abre en la hoja de cálculo
  del celular: es el mismo archivo que genera la web."

### Paso 8 · Errores y sesión (Sergio, ≈ 40 s)
- **Acción:**
    1. Activar el **modo avión** → deslizar para actualizar → aparece «Sin conexión a internet» con **Reintentar**.
    2. Quitar el modo avión → **Reintentar** → los datos vuelven.
    3. **Perfil → Cerrar sesión** → oprimir **Atrás**: no vuelve a la app, se queda en el login.
- **Sergio:** "Sin internet, la app lo dice y ofrece reintentar. Al volver la conexión, todo carga de nuevo. Y al
  cerrar sesión, el botón Atrás no devuelve a los datos: la sesión se borró."

---

## Diapositiva 10 · Conclusiones (≈ 1 min)

**Oscar:** "Nos llevamos tres aprendizajes. El primero: **contrato primero**. Antes de programar pantallas
definimos los DTO a partir de lo que ya respondía la API, y eso nos dejó trabajar los tres en paralelo, cada uno
en su módulo, sin esperarnos."

**Sergio:** "El segundo: **reutilizar, no duplicar**. No hicimos un backend para el móvil: con un solo endpoint nuevo
la app usa todo lo que ya existía, con las mismas reglas, los mismos cálculos y las mismas pruebas."

**Robin:** "Y el tercero: **seguridad desde el diseño**. Firebase identifica a la persona, pero los permisos los
decide nuestra base de datos. Así, la web y el móvil obedecen siempre las mismas reglas. Muchas gracias. Quedamos
atentos a sus preguntas."

---

## Plan B

| Si falla… | Hacer esto |
|---|---|
| Render no despierta o responde 503 | Pasar al **emulador con el backend local**. La app debug apunta a `http://10.0.2.2:8000/` con `biocompost.baseUrl` en `movil/local.properties`, con `iniciar.bat` corriendo. |
| El login con Firebase falla en vivo | En el emulador sin `google-services.json`, la app entra en *modo desarrollo* con el login directo de la API. Decirlo con honestidad: "Este es el modo de desarrollo; el flujo de Firebase lo vimos en el video." |
| La duplicación del celular no funciona | Usar el emulador en el computador, o reproducir el **video grabado**. |
| Postman falla | Mostrar el 403 desde **Swagger** (`/docs`): **Authorize** con el token de Carlos y luego `DELETE`. |
| Se acaba el tiempo | Saltar los pasos 7 y 8. Los pasos 1, 3, 4 y 6 son los que no pueden faltar. |

---

## Banco de preguntas probables

**¿Por qué Firebase si ya tenían JWT?** *(Robin)*
"El enunciado lo pedía para el móvil, y además Firebase nos da gratis la gestión segura de contraseñas en el
celular y la renovación de la sesión. Pero no le delegamos los permisos: Firebase solo confirma la identidad, y el
rol sigue en Oracle. Así no tuvimos que cambiar ninguno de los 42 endpoints."

**¿Qué pasa si alguien roba el token del celular?** *(Robin)*
"El JWT vence a las 8 horas, no se copia en los respaldos del teléfono y solo viaja por HTTPS. Además, en cada
petición el backend revisa que el usuario siga activo: si el administrador lo desactiva, el token deja de servir
de inmediato."

**¿Las contraseñas de la web y la app son las mismas?** *(Robin)*
"No. La de la web está en Oracle cifrada con bcrypt; la de la app la guarda Firebase. Los dos logins terminan en
el mismo JWT y el mismo rol."

**¿La app funciona sin internet?** *(Oscar)*
"No guarda datos sin conexión: cada pantalla consulta la API para mostrar siempre la información real de Oracle.
Si no hay red, lo dice y ofrece reintentar. Un registro sin conexión que se sincronice después sería la siguiente
mejora."

**¿Qué es MVVM y por qué lo usaron?** *(Oscar)*
"Modelo, Vista y ViewModel. La pantalla solo dibuja; el ViewModel guarda el estado y pide los datos al repositorio.
Así el estado sobrevive al girar el celular y la lógica se puede probar sin pantalla."

**¿Por qué validan en el celular si el backend ya valida?** *(Oscar)*
"Por experiencia de usuario: el error aparece al instante, sin esperar la red. Pero el backend sigue validando
siempre. Si algo se cuela, la API responde 422 y la app marca el campo."

**¿Desde qué versión de Android funciona?** *(Sergio)*
"Desde Android 7.0, que cubre prácticamente todos los celulares en uso."

**¿Qué prueban las 172 pruebas JUnit?** *(Sergio)*
"Sobre todo los validadores de los tres formularios, con más de 100 casos, para asegurar que el celular aplica
exactamente las reglas del backend. También el traductor de errores de la API, los CSV de los reportes y los
formatos de números y fechas."

**¿Por qué no está la gestión de usuarios en la app?** *(Sergio)*
"Fue una decisión de alcance: crear usuarios y proveedores es trabajo de oficina del administrador. La app se
enfocó en el trabajo de campo: pesar, monitorear y consultar."

**¿Dónde está desplegado?** *(Oscar)*
"La API está en Render, en el plan gratuito, conectada a Oracle Autonomous Database en Oracle Cloud. La web también
está en Render, y la app de la versión final apunta siempre a esa API por HTTPS."
