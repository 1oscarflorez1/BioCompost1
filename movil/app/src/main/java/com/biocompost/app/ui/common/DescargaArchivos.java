package com.biocompost.app.ui.common;

import android.content.ActivityNotFoundException;
import android.content.ClipData;
import android.content.ContentResolver;
import android.content.ContentValues;
import android.content.Context;
import android.content.Intent;
import android.database.Cursor;
import android.net.Uri;
import android.os.Build;
import android.os.Environment;
import android.os.Handler;
import android.os.Looper;
import android.provider.DocumentsContract;
import android.provider.MediaStore;
import android.provider.OpenableColumns;

import androidx.annotation.ChecksSdkIntAtLeast;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.annotation.RequiresApi;

import java.io.FileNotFoundException;
import java.io.IOException;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Guarda un archivo de texto (por ejemplo un CSV de Reportes) en el celular, sin pedir permisos.
 *
 *   - Android 10 o más nuevo (API 29+): guardarEnDescargas() lo escribe directo en la carpeta
 *     "Descargas" con MediaStore (la app es dueña del archivo, no necesita permiso de almacenamiento).
 *   - Android 7 a 9 (API 24-28): la pantalla abre el selector "Guardar como" del sistema
 *     (ActivityResultContracts.CreateDocument) y luego escribirEnUri() escribe en el archivo elegido.
 *
 * La escritura se hace en un hilo aparte (nunca en el hilo principal) y el resultado vuelve al hilo
 * principal con AlTerminar. Quien llama debe revisar que su vista siga existiendo antes de usarla.
 */
public final class DescargaArchivos {

    public static final String MIME_CSV = "text/csv";

    /** Un solo hilo: las descargas se escriben una detrás de otra. */
    private static final ExecutorService HILO_ESCRITURA = Executors.newSingleThreadExecutor();
    private static final Handler HILO_PRINCIPAL = new Handler(Looper.getMainLooper());

    private DescargaArchivos() {
        // Solo métodos estáticos
    }

    /** Respuesta de una descarga (llega en el hilo principal). */
    public interface AlTerminar {
        /** @param uri el archivo guardado, o null si falló */
        void alTerminar(@Nullable Uri uri);
    }

    /** true si el archivo se puede guardar directo en "Descargas" (Android 10+). */
    @ChecksSdkIntAtLeast(api = Build.VERSION_CODES.Q)
    public static boolean guardaDirectoEnDescargas() {
        return Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q;
    }

    /**
     * Android 10+: crea el archivo en Descargas. Mientras se escribe queda "pendiente" (IS_PENDING = 1,
     * otras apps no lo ven); al terminar se publica. Si algo falla, se borra el archivo a medio escribir.
     * Si ya existe uno con el mismo nombre, Android agrega " (1)" al nombre.
     */
    @RequiresApi(api = Build.VERSION_CODES.Q)
    public static void guardarEnDescargas(@NonNull Context context, @NonNull String nombre,
                                          @NonNull String mime, @NonNull String contenido,
                                          @NonNull AlTerminar alTerminar) {
        ContentResolver resolver = context.getApplicationContext().getContentResolver();
        HILO_ESCRITURA.execute(() -> {
            Uri uri = null;
            try {
                ContentValues datos = new ContentValues();
                datos.put(MediaStore.MediaColumns.DISPLAY_NAME, nombre);
                datos.put(MediaStore.MediaColumns.MIME_TYPE, mime);
                datos.put(MediaStore.MediaColumns.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS);
                datos.put(MediaStore.MediaColumns.IS_PENDING, 1);
                uri = resolver.insert(MediaStore.Downloads.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY), datos);
                if (uri == null) {
                    throw new IOException("MediaStore no creó el archivo");
                }
                escribir(resolver, uri, contenido);

                ContentValues listo = new ContentValues();
                listo.put(MediaStore.MediaColumns.IS_PENDING, 0);
                resolver.update(uri, listo, null, null);
                responder(alTerminar, uri);
            } catch (Exception e) {
                if (uri != null) {
                    borrarSinFallar(resolver, uri);
                }
                responder(alTerminar, null);
            }
        });
    }

    /**
     * Android 7-9: escribe el contenido en el archivo que el usuario eligió en "Guardar como".
     * Si falla, se borra el archivo (quedaría vacío o a medio escribir), igual que en Android 10+.
     */
    public static void escribirEnUri(@NonNull Context context, @NonNull Uri uri, @NonNull String contenido,
                                     @NonNull AlTerminar alTerminar) {
        ContentResolver resolver = context.getApplicationContext().getContentResolver();
        HILO_ESCRITURA.execute(() -> {
            boolean abierto = false;
            try {
                try (OutputStream salida = abrirParaEscribir(resolver, uri)) {
                    abierto = true; // ya se abrió para escribir ("wt" lo vació): si falla, queda incompleto
                    salida.write(contenido.getBytes(StandardCharsets.UTF_8));
                    salida.flush();
                }
            } catch (Exception e) {
                // Si ni siquiera se abrió, solo se borra si está vacío (podría ser un archivo
                // que ya existía y el usuario eligió reemplazar: ese no se toca)
                if (abierto || estaVacio(resolver, uri)) {
                    borrarDocumentoSinFallar(resolver, uri);
                }
                responder(alTerminar, null);
                return;
            }
            responder(alTerminar, uri); // se responde después de cerrar el archivo (una sola vez)
        });
    }

    /**
     * Android 7-9: "Guardar como" ya creó el archivo (vacío) pero no se va a escribir (por ejemplo,
     * se perdió el CSV pendiente). Lo borra en el hilo de escritura, solo si sigue vacío, y luego
     * responde con null (el resultado es un error).
     */
    public static void descartar(@NonNull Context context, @NonNull Uri uri, @NonNull AlTerminar alTerminar) {
        ContentResolver resolver = context.getApplicationContext().getContentResolver();
        HILO_ESCRITURA.execute(() -> {
            if (estaVacio(resolver, uri)) {
                borrarDocumentoSinFallar(resolver, uri);
            }
            responder(alTerminar, null);
        });
    }

    /**
     * Abre el archivo con la app que el usuario tenga para ese tipo (Excel, Hojas de cálculo...).
     *
     * @return false si no hay ninguna app que lo abra
     */
    public static boolean abrir(@NonNull Context context, @NonNull Uri uri, @NonNull String mime) {
        Intent intent = new Intent(Intent.ACTION_VIEW)
                .setDataAndType(uri, mime)
                .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
        try {
            context.startActivity(intent);
            return true;
        } catch (ActivityNotFoundException e) {
            return false;
        }
    }

    /**
     * Abre el menú "Compartir" de Android con el archivo (WhatsApp, Gmail, Drive...).
     * Devuelve false si no hay ninguna aplicación para compartir.
     */
    public static boolean compartir(@NonNull Context context, @NonNull Uri uri, @NonNull String mime,
                                    @NonNull String titulo) {
        Intent envio = new Intent(Intent.ACTION_SEND)
                .setType(mime)
                .putExtra(Intent.EXTRA_STREAM, uri)
                .putExtra(Intent.EXTRA_SUBJECT, titulo)
                .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
        // ClipData: así el permiso de lectura también llega a la app que se elija en el menú
        envio.setClipData(ClipData.newRawUri(titulo, uri));
        try {
            context.startActivity(Intent.createChooser(envio, titulo));
            return true;
        } catch (ActivityNotFoundException e) {
            return false;
        }
    }

    /** Escribe el texto en UTF-8 y cierra el archivo. */
    private static void escribir(ContentResolver resolver, Uri uri, String contenido) throws IOException {
        try (OutputStream salida = abrirParaEscribir(resolver, uri)) {
            salida.write(contenido.getBytes(StandardCharsets.UTF_8));
            salida.flush();
        }
    }

    /** "wt" borra lo que tuviera el archivo; si el proveedor no acepta ese modo, se usa "w". */
    @NonNull
    private static OutputStream abrirParaEscribir(ContentResolver resolver, Uri uri) throws IOException {
        OutputStream salida;
        try {
            salida = resolver.openOutputStream(uri, "wt");
        } catch (FileNotFoundException | IllegalArgumentException | UnsupportedOperationException e) {
            salida = resolver.openOutputStream(uri, "w");
        }
        if (salida == null) {
            throw new IOException("No se pudo abrir el archivo para escribir");
        }
        return salida;
    }

    private static void borrarSinFallar(ContentResolver resolver, Uri uri) {
        try {
            resolver.delete(uri, null, null);
        } catch (Exception ignorada) {
            // No se pudo borrar el archivo pendiente: Android lo limpia solo después de unos días
        }
    }

    /**
     * true solo si el proveedor dice que el archivo pesa 0 bytes (si no se puede saber, false:
     * es preferible dejar un archivo vacío que borrar uno con datos).
     */
    private static boolean estaVacio(ContentResolver resolver, Uri uri) {
        try (Cursor cursor = resolver.query(uri, new String[]{OpenableColumns.SIZE}, null, null, null)) {
            return cursor != null && cursor.moveToFirst() && !cursor.isNull(0) && cursor.getLong(0) == 0L;
        } catch (Exception e) {
            return false;
        }
    }

    /** Borra un archivo de "Guardar como" (un documento de DocumentsProvider); si no se puede, se deja. */
    private static void borrarDocumentoSinFallar(ContentResolver resolver, Uri uri) {
        try {
            DocumentsContract.deleteDocument(resolver, uri);
        } catch (Exception noEsDocumento) {
            try {
                resolver.delete(uri, null, null); // por si el uri no es de un DocumentsProvider
            } catch (Exception ignorada) {
                // El proveedor no permite borrarlo: queda el archivo vacío, el usuario puede borrarlo a mano
            }
        }
    }

    private static void responder(AlTerminar alTerminar, @Nullable Uri uri) {
        HILO_PRINCIPAL.post(() -> alTerminar.alTerminar(uri));
    }
}
