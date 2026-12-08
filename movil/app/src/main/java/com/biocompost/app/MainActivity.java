package com.biocompost.app;

import android.os.Build;
import android.os.Bundle;
import android.view.Menu;
import android.view.MenuItem;
import android.view.View;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.navigation.NavController;
import androidx.navigation.NavDestination;
import androidx.navigation.NavOptions;
import androidx.navigation.fragment.NavHostFragment;
import androidx.navigation.ui.AppBarConfiguration;
import androidx.navigation.ui.NavigationUI;

import com.biocompost.app.auth.SessionEvents;
import com.biocompost.app.data.repository.AuthRepository;
import com.biocompost.app.databinding.ActivityMainBinding;
import com.biocompost.app.util.Event;
import com.google.android.material.snackbar.Snackbar;

/**
 * Única Activity de la app. Todas las pantallas son fragments dentro de nav_host_fragment
 * (ver res/navigation/nav_graph.xml).
 *
 * Se encarga de:
 * - La barra superior (toolbar) con el título de cada pantalla, la flecha "atrás" y el menú (perfil / cerrar sesión).
 * - La barra de navegación inferior (Inicio, Recolecciones, Pilas, Lotes, Reportes).
 * - Ocultar ambas barras en el splash y en el login (y la inferior mientras el teclado está abierto).
 * - Llevar al login cuando la API responde 401 (sesión expirada).
 */
public class MainActivity extends AppCompatActivity {

    private ActivityMainBinding binding;
    private NavController navController;
    private AppBarConfiguration appBarConfiguration;

    /** true mientras el teclado está en pantalla (lo actualiza ajustarABarrasDelSistema). */
    private boolean tecladoVisible = false;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        binding = ActivityMainBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());

        ajustarABarrasDelSistema();
        setSupportActionBar(binding.toolbar);

        NavHostFragment navHostFragment =
                (NavHostFragment) getSupportFragmentManager().findFragmentById(R.id.nav_host_fragment);
        if (navHostFragment == null) {
            throw new IllegalStateException("activity_main.xml debe tener el NavHostFragment nav_host_fragment");
        }
        navController = navHostFragment.getNavController();

        // Pantallas "de primer nivel": no muestran la flecha "atrás" en la barra superior
        appBarConfiguration = new AppBarConfiguration.Builder(
                R.id.dashboardFragment,
                R.id.recoleccionesFragment,
                R.id.pilasFragment,
                R.id.lotesFragment,
                R.id.reportesFragment,
                R.id.loginFragment,
                R.id.splashFragment)
                .build();
        NavigationUI.setupActionBarWithNavController(this, navController, appBarConfiguration);
        // setupWithNavController marca la pestaña de la pantalla actual; el cambio de pestaña lo
        // hace irAPestana() (ver la explicación en ese método)
        NavigationUI.setupWithNavController(binding.bottomNav, navController);
        binding.bottomNav.setOnItemSelectedListener(item -> irAPestana(item.getItemId()));

        navController.addOnDestinationChangedListener(
                (controller, destino, argumentos) -> alCambiarDePantalla(destino));

        SessionEvents.sesionExpirada().observe(this, this::alExpirarSesion);
    }

    @Override
    public boolean onSupportNavigateUp() {
        return NavigationUI.navigateUp(navController, appBarConfiguration) || super.onSupportNavigateUp();
    }

    // ------------------------------------------------------------------
    // Menú de la barra superior
    // ------------------------------------------------------------------

    @Override
    public boolean onCreateOptionsMenu(Menu menu) {
        getMenuInflater().inflate(R.menu.menu_main, menu);
        return true;
    }

    @Override
    public boolean onPrepareOptionsMenu(Menu menu) {
        // En el splash y en el login no hay sesión: se oculta el menú
        boolean mostrar = !estaEnPantallaDeAcceso();
        for (int i = 0; i < menu.size(); i++) {
            menu.getItem(i).setVisible(mostrar);
        }
        return super.onPrepareOptionsMenu(menu);
    }

    @Override
    public boolean onOptionsItemSelected(@NonNull MenuItem item) {
        // Con AGP 8+ los R.id no son constantes: se usa if en lugar de switch
        int id = item.getItemId();
        if (id == R.id.action_perfil) {
            // launchSingleTop: si ya está en el perfil, no se abre otra copia
            NavOptions opciones = new NavOptions.Builder().setLaunchSingleTop(true).build();
            navController.navigate(R.id.perfilFragment, null, opciones);
            return true;
        }
        if (id == R.id.action_cerrar_sesion) {
            new AuthRepository(this).cerrarSesion();
            navController.navigate(R.id.action_global_login);
            return true;
        }
        return super.onOptionsItemSelected(item);
    }

    // ------------------------------------------------------------------
    // Navegación
    // ------------------------------------------------------------------

    private void alCambiarDePantalla(NavDestination destino) {
        boolean esAcceso = esPantallaDeAcceso(destino.getId());
        binding.toolbar.setVisibility(esAcceso ? View.GONE : View.VISIBLE);
        actualizarBarraInferior();
        invalidateOptionsMenu();
    }

    /**
     * La barra inferior se oculta en el splash y el login, y también mientras el teclado está abierto:
     * si no, queda flotando encima del teclado, tapa el formulario y un toque en ella cambia de
     * pestaña y se pierde lo escrito.
     */
    private void actualizarBarraInferior() {
        boolean ocultar = estaEnPantallaDeAcceso() || tecladoVisible;
        binding.bottomNav.setVisibility(ocultar ? View.GONE : View.VISIBLE);
    }

    /**
     * Cambia de pestaña en la barra inferior. El historial queda siempre así: Inicio (dashboard) al
     * fondo y, encima, la pestaña elegida. Por eso "atrás" en una pestaña vuelve a Inicio y "atrás"
     * en Inicio cierra la app.
     *
     * No se usa el comportamiento por defecto de NavigationUI porque:
     * - regresa al destino inicial del grafo, que es el splash (ya no está en el historial), y
     * - guarda el historial de cada pestaña para restaurarlo después; "Cerrar sesión" no borra
     *   esas copias guardadas y, al entrar con otro usuario, una pestaña podía reaparecer con
     *   las pantallas y los datos de la sesión anterior.
     */
    private boolean irAPestana(int idDestino) {
        NavDestination actual = navController.getCurrentDestination();
        if (actual != null && actual.getId() == idDestino) {
            return true; // ya está en esa pestaña
        }
        // Inicio siempre está al fondo del historial: basta con regresar a él (conserva sus datos)
        if (idDestino == R.id.dashboardFragment && navController.popBackStack(R.id.dashboardFragment, false)) {
            return true;
        }
        NavOptions opciones = new NavOptions.Builder()
                .setLaunchSingleTop(true)
                .setPopUpTo(R.id.dashboardFragment, false) // quita la pestaña anterior (sin guardarla)
                .build();
        navController.navigate(idDestino, null, opciones);
        return true;
    }

    private boolean estaEnPantallaDeAcceso() {
        if (navController == null) {
            return true;
        }
        NavDestination actual = navController.getCurrentDestination();
        return actual == null || esPantallaDeAcceso(actual.getId());
    }

    private static boolean esPantallaDeAcceso(int idDestino) {
        return idDestino == R.id.splashFragment || idDestino == R.id.loginFragment;
    }

    // ------------------------------------------------------------------
    // Sesión expirada (la API respondió 401 a una petición con token)
    // ------------------------------------------------------------------

    private void alExpirarSesion(Event<Boolean> evento) {
        // obtenerSiNoSeUso() marca el aviso como usado: al girar el celular no se repite
        if (evento == null || evento.obtenerSiNoSeUso() == null) {
            return;
        }
        // Si ya está en el login o en el splash, el aviso es de una petición vieja: se ignora
        if (estaEnPantallaDeAcceso()) {
            return;
        }
        new AuthRepository(this).cerrarSesion();
        navController.navigate(R.id.action_global_login);
        Snackbar.make(binding.getRoot(), R.string.sesion_expirada, Snackbar.LENGTH_LONG).show();
    }

    // ------------------------------------------------------------------
    // Barras del sistema
    // ------------------------------------------------------------------

    /**
     * Desde Android 15 (targetSdk 35 o más) la app se dibuja detrás de la barra de estado y de la
     * barra de navegación del sistema. Este listener agrega relleno a la vista raíz para que la
     * toolbar no quede debajo de la hora/batería y la barra inferior no quede debajo de los botones
     * del sistema; también deja espacio para el teclado (equivale a adjustResize).
     * En Android 11 a 14 el sistema ya hace ese ajuste y aquí los valores llegan en 0.
     */
    private void ajustarABarrasDelSistema() {
        ViewCompat.setOnApplyWindowInsetsListener(binding.getRoot(), (vista, insets) -> {
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) {
                // Android 10 o anterior: el sistema ya deja libres las barras y el teclado. En esas
                // versiones la librería calcula ime() y displayCutout() con los datos de la ventana
                // completa (no llegan en 0) y el espacio quedaría duplicado (franja vacía sobre el teclado).
                return insets;
            }
            Insets barras = insets.getInsets(
                    WindowInsetsCompat.Type.systemBars() | WindowInsetsCompat.Type.displayCutout());
            Insets teclado = insets.getInsets(WindowInsetsCompat.Type.ime());
            vista.setPadding(barras.left, barras.top, barras.right, Math.max(barras.bottom, teclado.bottom));

            // Con el teclado abierto se oculta la barra inferior (ver actualizarBarraInferior)
            boolean visibleAhora = insets.isVisible(WindowInsetsCompat.Type.ime());
            if (visibleAhora != tecladoVisible) {
                tecladoVisible = visibleAhora;
                actualizarBarraInferior();
            }
            return WindowInsetsCompat.CONSUMED;
        });
    }
}
