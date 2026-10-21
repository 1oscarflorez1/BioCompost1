// URL base de la API REST (backend FastAPI).
// - En el computador (localhost): la API corre en el puerto 8000 del mismo equipo.
// - Publicado en la web: la API desplegada en Render (cambie la URL si su servicio tiene otro nombre).
const API_LOCAL = 'http://127.0.0.1:8000/api';
const API_NUBE = 'https://biocompost-api.onrender.com/api';

const API_URL = ['localhost', '127.0.0.1'].includes(location.hostname) ? API_LOCAL : API_NUBE;
