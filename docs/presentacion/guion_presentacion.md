# Guion hablado por integrante — BioCompost

Corresponde a la presentación **"BioCompost — Sustentación"** (21 diapositivas). Cada integrante tiene aquí todo
lo que dice: sus diapositivas, su turno en la demostración en vivo, su frase de cierre y los temas de preguntas
que le corresponden. El texto entre comillas es una guía para hablar con naturalidad: no lo lean palabra por
palabra, pero digan las cifras exactas.

| Orden | Quién | Qué presenta | Diapositivas | Tiempo |
|---|---|---|---|---|
| 1 | Robin Guzman | Problema, alcance, arquitectura, decisión técnica, modelo de datos y seguridad | 1–7 | ≈ 6 min |
| 2 | Oscar Florez | Backend, API REST, validación, proveedores y recolecciones, interfaz y despliegue | 8–13 | ≈ 5 min |
| 3 | Sergio Rosas | Compostaje, trazabilidad, indicadores, pruebas y cumplimiento del enunciado | 14–18 | ≈ 4,5 min |
| 4 | Los tres, por turnos | Demostración en vivo (Robin → Oscar → Sergio) | 19 | ≈ 6 min |
| 5 | Los tres | Conclusiones y preguntas | 20–21 | ≈ 1 min + preguntas |

---

## Antes de empezar (30 minutos antes, en el computador que se proyecta)

1. Docker Desktop abierto ("Engine running").
2. Doble clic en `iniciar.bat` (Oracle, API y frontend).
3. Doble clic en `reiniciar_datos.bat`: deja los datos de prueba originales (Carlos vuelve a ser recolector y las
   cifras coinciden con las diapositivas).
4. Doble clic en `consola_oracle.bat` y dejar esa ventana abierta (la usa Oscar en la demostración).
5. Pestañas abiertas: el login (`http://localhost:5500/login.html`) con la sesión cerrada y Swagger
   (`http://127.0.0.1:8000/docs`).
6. Zoom del navegador al 110–125 %. Hay internet (Bootstrap y Chart.js se cargan desde la red).

---

## Robin Guzman — Base de datos y seguridad

### Diapositiva 1 · Portada (≈ 40 s, con una frase de cada uno)
**Robin:** "Buenos días, profesor y compañeros. Somos el equipo de BioCompost. Mi nombre es Robin Guzman y estuve a
cargo de la base de datos y la seguridad del sistema."
**Oscar:** "Yo soy Oscar Florez y trabajé el backend, la API REST y la interfaz."
**Sergio:** "Y yo soy Sergio Rosas; desarrollé el control de las pilas de compostaje, los indicadores, los reportes
y las pruebas."
**Robin:** "Les vamos a contar el problema, cómo diseñamos la solución y cómo cumple cada requisito del enunciado.
Al final haremos la demostración en vivo de la aplicación funcionando."

### Diapositiva 2 · El problema (≈ 50 s)
"En el Valle del Cauca las plazas de mercado, las fincas y los trapiches generan todos los días residuos
orgánicos: cáscaras de frutas y hortalizas, estiércol de ganado y de cerdos, y bagazo de caña. La mayoría termina
en el relleno sanitario, aunque podría convertirse en compost, un abono valioso para el mismo campo.

Para que una planta de compostaje funcione bien necesita responder cuatro preguntas: cuánto residuo recibe y en
qué estado llega, de qué proveedor viene, cómo avanza cada pila y cuánto abono produce. Cuando eso se lleva en
papel o en hojas de cálculo sueltas se pierde la trazabilidad y la planta no puede demostrar su impacto
ambiental. Por eso construimos BioCompost."

### Diapositiva 3 · Objetivo y alcance (≈ 50 s)
"El objetivo fue construir una aplicación web Full Stack que siga el residuo desde que se pesa en la báscula
hasta que sale convertido en un bulto de abono.

La organizamos en cinco módulos: uno, autenticación y perfiles, con dos roles; dos, proveedores, que son los
puntos de recolección; tres, recolecciones, donde se registra cada pesaje con su origen y su clasificación;
cuatro, el control de las pilas de compostaje, con su monitoreo y los lotes de abono; y cinco, el dashboard con
los reportes. Debajo de cada módulo ven las tablas de Oracle que usa. En total son siete tablas, 42 endpoints,
dos roles y nueve pantallas. Veamos cómo se conectan las piezas."

### Diapositiva 4 · Arquitectura (≈ 50 s)
"Usamos la arquitectura de tres capas que exige el proyecto. La primera es el frontend, con HTML5, CSS3,
JavaScript y Bootstrap. La segunda es una API REST en Python con FastAPI. La tercera es Oracle Database.

La regla más importante: la interfaz nunca se conecta directamente a la base de datos. El navegador solo habla
con la API, enviando un token que identifica al usuario; la API valida los datos, revisa los permisos y es la
única que consulta Oracle. El recorrido de un dato es: el formulario lo envía con fetch, FastAPI lo valida y lo
guarda en Oracle, y la respuesta vuelve como JSON para actualizar la pantalla. Llegar a esto nos exigió una
decisión importante."

### Diapositiva 5 · Decisión técnica (≈ 55 s)
"En el primer avance intentamos usar Oracle APEX en la nube a través de servicios ORDS. Para que el firewall de
Oracle no nos bloqueara, el backend ejecutaba el programa curl desde Python. Funcionaba a ratos: muchas veces el
servidor devolvía una página de bloqueo en lugar de datos y no pudimos avanzar. Además, no cumplía el requisito de
conectarse con el controlador oficial oracledb.

Entonces cambiamos el enfoque: Oracle Database corre en un contenedor de Docker y el backend se conecta
directamente con oracledb, en modo thin, sin instalar Oracle Client. Usamos un pool de conexiones y las
credenciales están en un archivo .env que no se sube a GitHub. Con un solo comando cualquier integrante tiene la
misma base de datos. Aprendimos que cuando una tecnología no funciona hay que cambiarla a tiempo."

### Diapositiva 6 · Modelo de datos (≈ 60 s)
"Diseñamos la base de datos antes de programar. Tiene siete tablas, relacionadas de uno a muchos y normalizadas
en tercera forma normal.

La fila de abajo, en naranja, es la columna vertebral: un proveedor origina recolecciones, las recolecciones
alimentan una pila y la pila produce lotes de abono. Gracias a esa cadena, de cualquier bulto de abono sabemos de
qué fincas o plazas vino. Arriba están los roles y los usuarios, que registran recolecciones y mediciones; y cada
pila tiene sus mediciones de temperatura, humedad, pH y volteos.

También definimos qué pasa al borrar: si se elimina una pila, sus mediciones se borran con ella y sus
recolecciones quedan sin pila; pero si ya produjo lotes, Oracle no lo permite. Los modelos entidad-relación,
lógico y físico están en la carpeta docs, y los scripts del 01 al 04 en la carpeta database."

### Diapositiva 7 · Seguridad (≈ 60 s)
"La seguridad funciona en tres pasos. Primero, las contraseñas se guardan cifradas con bcrypt y la API nunca las
devuelve. Segundo, al iniciar sesión la API entrega un token JWT firmado con una clave secreta del archivo .env,
que vence a las ocho horas. Tercero, en cada petición el backend revisa que el usuario siga activo y que su rol
tenga permiso: sin sesión responde 401 y sin permiso, 403.

Tenemos dos roles: el administrador de planta gestiona todo; el recolector registra recolecciones, solo edita
las suyas y únicamente consulta lo demás. Cada rol tiene un código interno fijo para los permisos y un nombre
visible que el administrador puede editar, así renombrarlo nunca quita accesos. Le doy la palabra a Oscar."

### Demostración · Turno 1: acceso y roles (≈ 1,5 min)
1. *(Pulsar **Ingresar** con los campos vacíos)* "Empecemos por la seguridad. Si intento entrar sin escribir nada,
   el navegador marca los campos en rojo y ni siquiera llama a la API."
2. *(Entrar con `pedro.salazar@biocompost.com`)* "Pedro es un usuario que el administrador desactivó. Aunque su
   contraseña es correcta, el sistema le niega la entrada."
3. *(Entrar con `carlos.rodriguez@biocompost.com`, recolector)* "Ahora soy Carlos, un recolector. Fíjense en el
   menú: no aparece 'Usuarios y roles'."
4. *(Escribir en la barra de direcciones `.../pages/usuarios.html`)* "Y si intento entrar por la dirección, el
   sistema muestra acceso restringido. Aunque llamara a la API directamente, el backend respondería 403."
5. *(Opcional, si hay tiempo y con sesión de administrador)* "El administrador puede cambiar el nombre de un rol;
   el código interno no cambia, así que nadie pierde permisos."
6. "Oscar, sigues tú con la sesión de Carlos."

### Conclusión (diapositiva 20)
"Aprendimos que diseñar bien la base de datos antes de programar nos ahorró muchos problemas, y que cuando una
tecnología no funciona hay que cambiarla a tiempo, como hicimos con la conexión a Oracle."

### Preguntas (diapositiva 21)
"Muchas gracias por su atención. Todo el código, los scripts, la documentación y las pruebas están en nuestro
repositorio de GitHub. Quedamos atentos a sus preguntas."
**Responde Robin:** base de datos, modelo E-R, restricciones de Oracle, Docker, el cambio de ORDS a oracledb,
contraseñas, JWT y roles.

---

## Oscar Florez — Backend, API e interfaz

### Diapositiva 8 · Backend con FastAPI (≈ 55 s)
"Gracias, Robin. El backend está escrito en Python con FastAPI y lo separamos por responsabilidades, como pide el
enunciado. Una petición recorre estas capas de izquierda a derecha: los routers definen cada endpoint, sus
filtros, el código HTTP y qué rol puede usarlo; los schemas, hechos con Pydantic, validan los datos que llegan;
los services tienen las reglas de negocio y las consultas SQL, siempre con variables de enlace para evitar
inyección SQL; y la carpeta database maneja el pool de oracledb: hace COMMIT si todo sale bien y ROLLBACK si algo
falla. Aparte están core, con la configuración del .env, la seguridad y el manejo de errores, y models, con los
catálogos del dominio. En total son 42 endpoints documentados automáticamente en Swagger."

### Diapositiva 9 · API REST (≈ 50 s)
"Cada módulo expone los cinco servicios REST que pide el enunciado. A la izquierda está el ejemplo de las pilas:
listar con filtros, consultar por id, crear, actualizar y eliminar. El mismo patrón se repite en usuarios, roles,
proveedores, recolecciones, monitoreos y lotes, más las rutas de login, dashboard y reportes.

A la derecha, los códigos HTTP: 201 al crear, 401 sin sesión, 403 sin permiso, 404 si el registro no existe, 409
si un dato está duplicado, como un NIT repetido, y 422 si un dato tiene formato inválido, como un peso negativo.
Si la base de datos no responde, la API devuelve 503 con un mensaje claro. Diferenciamos el 422, un dato mal
escrito, del 400, una regla de negocio, como agregar residuo a una pila que ya terminó."

### Diapositiva 10 · Validación (≈ 45 s)
"Validamos los datos tres veces. El primer filtro es el navegador: obligatorios, rangos y formatos con HTML5; el
campo con error se marca en rojo y no se llama a la API. El segundo es el backend: aunque alguien se salte el
formulario, por ejemplo desde Postman, Pydantic rechaza un peso negativo, una fecha futura o un tipo de residuo
inexistente, y se aplican las reglas de negocio. El tercero es Oracle, con sus restricciones PK, FK, UNIQUE y
CHECK. En todos los casos el usuario recibe un mensaje claro en español, sin errores técnicos, por ejemplo: 'Ya
existe un proveedor con ese documento'."

### Diapositiva 11 · Proveedores y recolecciones (≈ 50 s)
"El módulo de proveedores registra plazas de mercado, fincas y agroindustrias con su dirección, municipio,
contacto y tipo de residuo. Tiene CRUD completo, búsqueda por nombre, NIT o contacto, y filtros por tipo,
residuo, municipio y estado. Si un proveedor tiene recolecciones no se puede borrar, porque se perdería la
trazabilidad: se desactiva.

El módulo de recolecciones registra cada pesaje: proveedor, fecha, kilos, tipo de residuo y clasificación: apto,
condicionado o rechazado. Las reglas: un residuo rechazado no entra a ninguna pila; si es condicionado o
rechazado hay que escribir el motivo; no se reciben residuos de proveedores inactivos; no se agrega material a
una pila finalizada; y el recolector solo edita lo que él registró."

### Diapositiva 12 · Interfaz (≈ 45 s)
"El frontend usa HTML5, CSS3, JavaScript y Bootstrap 5. Toda la información se carga con fetch enviando el token
del usuario, y los gráficos se dibujan con Chart.js. Hay mensajes de éxito, advertencia y error, confirmación
antes de eliminar, tablas con búsqueda y filtros, y exportación a CSV. La interfaz responde a los roles: lo que
el rol no permite ni siquiera aparece; hay un menú de usuario con cierre de sesión, y si cambian el nombre o el
rol de alguien, su sesión se actualiza sola. En el celular el menú se vuelve tipo hamburguesa, útil para el
recolector en campo. Son nueve pantallas."

### Diapositiva 13 · Despliegue (≈ 45 s)
"La aplicación también está publicada en internet con servicios gratuitos, con las mismas tres capas: el
frontend es un sitio estático en Render, la API corre como servicio web en Render y la base de datos es una
Oracle Autonomous Database en el plan gratuito de Oracle Cloud, con conexión cifrada mediante un wallet. Cada git
push a main se despliega solo, y las contraseñas y el wallet están como variables secretas, nunca en GitHub. En el
plan gratuito el servidor se suspende tras quince minutos sin uso, así que la primera petición puede tardar un
minuto. Le doy la palabra a Sergio."

> Si el despliegue no está listo el día de la presentación, oculten la diapositiva 13 o preséntenla como el plan
> de publicación ("la aplicación quedará publicada en…").

### Demostración · Turno 2: registro de un pesaje (≈ 2 min)
*(Sigue la sesión de Carlos, recolector)*
1. *(Recolecciones → Registrar recolección; elegir **Plaza de Mercado El Porvenir**)* "Hoy llegó un camión de la
   Plaza de Mercado El Porvenir con 520 kilos de frutas. Elijo el proveedor y el tipo de residuo se llena solo:
   frutas."
2. *(Escribir peso `-5` y pulsar Guardar)* "Si me equivoco y escribo un peso negativo, el campo se marca en rojo."
3. *(Cambiar la clasificación a **Rechazado**)* "Si lo clasifico como rechazado, la pila se bloquea y me exige el
   motivo: un residuo rechazado no entra a compostaje."
4. *(Volver a **Apto**, peso `520`, pila **P-2026-06**, Guardar)* "Lo dejo como apto, lo asigno a la pila
   P-2026-06 y guardo. Aparece de primero en la lista."
5. *(Ventana de `consola_oracle.bat`; escribir la consulta)*
   `SELECT id_recoleccion, fecha_recoleccion, peso_kg, tipo_residuo FROM recolecciones ORDER BY id_recoleccion DESC FETCH FIRST 1 ROWS ONLY;`
   "Y la prueba de que llegó a Oracle: consulto directamente la base de datos y ahí están los 520 kilos que
   acabamos de registrar desde la página."
6. *(Pestaña de Swagger)* "Por último, Swagger: aquí están los 42 endpoints documentados. Si envío una recolección
   con un tipo de residuo inventado, la API responde 422 y explica qué campo está mal." *(Tenerlo ejecutado de
   antemano para no escribir en vivo.)*
7. "Sergio, te paso la planta."

### Conclusión (diapositiva 20)
"Entendimos la importancia de validar en el backend: la interfaz ayuda al usuario, pero la seguridad real está en
la API y en la base de datos."

### Preguntas
**Responde Oscar:** estructura del backend, endpoints y códigos HTTP, validación, reglas de proveedores y
recolecciones, frontend, GitHub y despliegue.

---

## Sergio Rosas — Compostaje, indicadores y pruebas

### Diapositiva 14 · Control de pilas (≈ 55 s)
"Gracias, Oscar. El módulo cuatro controla las pilas de compostaje. Cada pila pasa por cinco fases: la
mesofílica, cuando arranca la descomposición y la temperatura sube hasta unos 45 grados; la termofílica, entre 45
y 70 grados, cuando se eliminan los patógenos; luego el enfriamiento; la maduración, cuando el compost se
estabiliza cerca de la temperatura ambiente; y finalmente la pila queda finalizada y se registran los lotes de
abono.

En cada pila se registran temperatura, humedad, pH y volteos, con su curva en el tiempo. Si la temperatura pasa
de 70 grados o la humedad sale del rango de 40 a 65 por ciento, se genera una alerta automática que también se ve
en el dashboard. Y el filtro de pilas por fase de maduración, que era un requisito, lo resuelve la API."

### Diapositiva 15 · Trazabilidad (≈ 50 s)
"Esta es la razón de ser del sistema. Tomemos el lote de abono L-2026-001, de 1.700 kilos. El sistema nos dice
que salió de la pila P-2026-01, que esa pila se alimentó con diez recolecciones que suman 8.880 kilos de residuo,
y que vinieron de cuatro proveedores distintos: de un bulto de abono llegamos hasta la finca o la plaza de
origen.

Además calculamos el rendimiento: la pila produjo 3.100 kilos de abono a partir de 8.880 kilos de residuo, un
34,9 por ciento. Es lo esperado, porque en el compostaje el material pierde agua y masa. El sistema también
valida que el abono nunca supere el residuo que recibió la pila."

### Diapositiva 16 · Indicadores y reportes (≈ 50 s)
"El dashboard muestra indicadores que Oracle calcula en cada consulta, así que siempre reflejan los datos reales.
Con los datos de prueba, que simulan una planta entre mayo y octubre de 2026, el sistema muestra 40,37 toneladas
de residuo desviadas del vertedero, 6.400 kilos de abono producido, un rendimiento del 34,8 por ciento y 48
recolecciones.

Abajo está el reporte que pedía el proyecto: el consolidado de toneladas transformadas por mes, que compara el
residuo que entró con el abono que salió. Los meses sin abono son normales, porque una pila tarda varios meses en
madurar. También hay un reporte por proveedor, y ambos se pueden exportar a CSV."

### Diapositiva 17 · Pruebas (≈ 50 s)
"Probamos el sistema de tres maneras. Primero, 24 pruebas automatizadas con pytest contra la base Oracle real:
login, CRUD completo, datos inválidos, reglas de negocio, duplicados, control por rol, filtros, reportes y
trazabilidad; todas pasan y dejan la base como estaba. Segundo, una colección de Postman con 34 peticiones y 41
verificaciones, sin fallos. Tercero, una prueba de resiliencia: apagamos la base de datos, la API respondió 503
con un mensaje claro y al encenderla se recuperó sola. Así cubrimos los ocho tipos de prueba de la sección once
del enunciado."

### Diapositiva 18 · Cumplimiento del enunciado (≈ 45 s)
"Para cerrar la parte técnica, este es el resumen frente al enunciado: arquitectura de tres capas sin acceso
directo a la base; cinco módulos, siete tablas, CRUD y dos roles; filtros en todos los módulos, dashboard y dos
reportes; backend por capas con oracledb y credenciales en .env; frontend responsive con fetch; modelos
entidad-relación, lógico y físico con sus scripts; JWT, bcrypt y validación en tres niveles; aportes de los tres
en GitHub; y las pruebas de la sección once. Ahora se lo mostramos funcionando en vivo."

### Demostración · Introducción (diapositiva 19, antes del turno de Robin)
"Para la demostración seguiremos una historia: hoy llegó a la planta un camión de la Plaza de Mercado El Porvenir
con 520 kilos de frutas. Vamos a seguirlo dentro del sistema. Robin empieza por el acceso."

### Demostración · Turno 3: del residuo al abono (≈ 2,5 min)
1. *(Cerrar sesión y entrar como **administrador** `admin@biocompost.com`)* "Entro como administrador de planta."
2. *(Dashboard)* "Las recolecciones del mes ya incluyen la que acabamos de registrar, y aquí está la alerta de la
   pila P-2026-05: temperatura y humedad fuera de rango."
3. *(Pilas de compostaje → botón **Termofílica**)* "Este es el filtro de pilas por fase de maduración que pedía el
   proyecto."
4. *(Ícono de gráfico de P-2026-05 → Monitoreo)* "Esta es la curva de temperatura de la pila, con la línea de 70
   grados: la última medición la superó, por eso hay alerta."
5. *(Lotes de abono → ícono de trazabilidad de **L-2026-001**)* "Y la trazabilidad del lote: cuatro proveedores,
   diez recolecciones, 8.880 kilos, la pila P-2026-01 y un rendimiento del 34,9 por ciento."
6. *(Reportes → consolidado mensual 2026 → **Exportar CSV**)* "Por último, el consolidado mensual de toneladas
   transformadas, que se puede exportar a CSV."
7. "Con esto vieron el recorrido completo: del formulario a FastAPI, de FastAPI a Oracle y de vuelta a la
   pantalla. Volvemos a las diapositivas para cerrar."

### Conclusión (diapositiva 20)
"Y vimos el valor de los datos: con información confiable, una planta de compostaje puede demostrar cuántas
toneladas dejó de enviar al vertedero y cuánto abono produjo. Como trabajo futuro proponemos una aplicación móvil
para registrar el pesaje sin conexión, sensores de temperatura en las pilas, un código QR en cada bulto de abono y
la estimación del CO₂ evitado."

### Preguntas
**Responde Sergio:** fases del compostaje, alertas, trazabilidad, rendimiento, indicadores, reportes y pruebas.

---

## Banco de preguntas probables

| Pregunta | Responde | Respuesta corta |
|---|---|---|
| ¿Por qué el frontend no se conecta directo a Oracle? | Robin | Por seguridad: las credenciales quedarían expuestas en el navegador. Solo la API conoce la base, valida y autoriza. |
| ¿Cómo guardan las contraseñas? | Robin | Con bcrypt, que agrega una sal aleatoria y es lento a propósito. La contraseña nunca se guarda ni se devuelve. |
| ¿Qué pasa cuando vence el token? | Robin | La API responde 401 y la interfaz lleva al login. |
| Si desactivan a un usuario con la sesión abierta, ¿sigue entrando? | Robin | No: en cada petición el backend consulta que el usuario siga activo. |
| ¿Por qué no se crean ni borran roles? | Robin | Cada rol necesita permisos programados en el backend; se edita su nombre, pero su código interno es fijo. |
| ¿Funciona sin Docker? | Robin | Sí: con Oracle XE instalado basta cambiar `DB_DSN` en `.env` y ejecutar `init_db.py`. |
| ¿Cómo evitan la inyección SQL? | Oscar | Todas las consultas usan variables de enlace de oracledb; el texto del usuario nunca se pega al SQL. |
| ¿Por qué 422 y no 400 en la validación? | Oscar | 422 es el estándar de FastAPI para datos con formato o rango inválido; 400 lo usamos para reglas de negocio. |
| ¿Por qué no usaron un ORM? | Oscar | Para escribir y explicar el SQL de Oracle directamente; las mismas consultas están en `04_queries.sql`. |
| ¿Dónde están las credenciales? | Oscar | En `.env` (y en las variables secretas de Render), fuera de GitHub; en el repositorio solo está `.env.example`. |
| ¿Cómo se calcula "toneladas desviadas"? | Sergio | Suma del peso de las recolecciones aptas y condicionadas, que son las que entran a compostaje. |
| ¿Por qué el rendimiento es de 34,8 %? | Sergio | En el compostaje se evapora agua y la materia orgánica se descompone; el compost pesa menos que el residuo inicial. |
| ¿Por qué la alerta a 70 °C? | Sergio | Por encima de ese valor se inhiben los microorganismos benéficos; los límites están en `models/catalogos.py`. |
| ¿Qué le falta para producción? | Sergio | Servidor propio con HTTPS, copias de seguridad, renovación de tokens y registro de auditoría. |

## Plan B

| Problema | Qué hacer |
|---|---|
| Las páginas se ven sin colores ni diseño | No hay internet: conectarse a otra red; Swagger sigue funcionando |
| "No hay conexión con el servidor" | Se cerró la ventana de la API: volver a ejecutar `iniciar.bat` |
| "No fue posible conectar con la base de datos" | Oracle está arrancando: esperar un minuto o ejecutar `iniciar.bat` |
| No se puede entrar como Carlos | No se ejecutó `reiniciar_datos.bat`: ejecutarlo |
| Poco tiempo | Priorizar: login → registrar la recolección → dashboard → trazabilidad del lote |
