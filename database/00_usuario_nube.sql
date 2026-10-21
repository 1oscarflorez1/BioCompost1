-- =====================================================================
-- BioCompost - 00_usuario_nube.sql
-- SOLO para Oracle Autonomous Database (Oracle Cloud Free Tier).
-- Crea el usuario/esquema de la aplicación. Ejecutar UNA vez conectado como
-- ADMIN en: Oracle Cloud > Autonomous Database > Database actions > SQL
-- (pegar todo y pulsar "Run Script", F5).
--
-- Antes de ejecutar, reemplace [CLAVE_BIOCOMPOST] por una contraseña de
-- 12 a 30 caracteres con mayúsculas, minúsculas y números (sin comillas
-- dobles ni la palabra biocompost). Esa misma clave va en DB_PASSWORD.
-- En Docker (local) NO se usa: el contenedor crea el usuario solo.
-- =====================================================================

CREATE USER biocompost IDENTIFIED BY "[CLAVE_BIOCOMPOST]" QUOTA UNLIMITED ON DATA;

GRANT CREATE SESSION, CREATE TABLE, CREATE VIEW, CREATE SEQUENCE, CREATE PROCEDURE TO biocompost;

-- Opcional: permite entrar a "Database actions" con el usuario BIOCOMPOST
-- para ver sus tablas desde el navegador.
BEGIN
  ORDS_ADMIN.ENABLE_SCHEMA(
    p_enabled             => TRUE,
    p_schema              => 'BIOCOMPOST',
    p_url_mapping_type    => 'BASE_PATH',
    p_url_mapping_pattern => 'biocompost',
    p_auto_rest_auth      => TRUE
  );
END;
/
