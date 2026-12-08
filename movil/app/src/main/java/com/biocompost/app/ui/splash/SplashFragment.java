package com.biocompost.app.ui.splash;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.IdRes;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.navigation.NavController;
import androidx.navigation.NavDestination;
import androidx.navigation.fragment.NavHostFragment;

import com.biocompost.app.R;
import com.biocompost.app.auth.SessionManager;
import com.biocompost.app.data.repository.AuthRepository;
import com.biocompost.app.databinding.FragmentSplashBinding;
import com.biocompost.app.util.Resource;

/**
 * Primera pantalla de la app: decide a dónde ir según la sesión guardada.
 *
 * 1. Hay un JWT de BioCompost vigente           -> Inicio (dashboard).
 * 2. El JWT venció, pero sigue abierta la sesión
 *    de Firebase en el dispositivo                -> pide un JWT nuevo sin pedir la contraseña.
 * 3. En cualquier otro caso                       -> Login.
 *
 * El servidor de Render ya se empezó a despertar en BioCompostApp (GET api/salud).
 */
public class SplashFragment extends Fragment {

    private FragmentSplashBinding binding;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        binding = FragmentSplashBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);

        SessionManager sesion = SessionManager.get(requireContext());
        AuthRepository authRepo = new AuthRepository(requireContext());

        if (sesion.haySesionVigente()) {
            // Caso 1: la sesión sigue vigente
            navegar(R.id.action_splash_to_dashboard);

        } else if (authRepo.usaFirebase() && authRepo.hayUsuarioFirebase()) {
            // Caso 2: se renueva el JWT con un ID token nuevo de Firebase
            binding.txtEstado.setText(R.string.splash_renovando);
            authRepo.renovarSesion().observe(getViewLifecycleOwner(), recurso -> {
                if (recurso == null || recurso.status == Resource.Status.LOADING) {
                    return;
                }
                if (recurso.status == Resource.Status.SUCCESS) {
                    navegar(R.id.action_splash_to_dashboard);
                } else {
                    // Sin red, cuenta desactivada, etc.: el usuario vuelve a iniciar sesión
                    navegar(R.id.action_splash_to_login);
                }
            });

        } else {
            // Caso 3: no hay sesión
            navegar(R.id.action_splash_to_login);
        }
    }

    /**
     * Navega solo si la pantalla actual sigue siendo el splash; así se evita navegar dos veces
     * (por ejemplo, si llega una respuesta tardía cuando ya se salió de esta pantalla).
     */
    private void navegar(@IdRes int accion) {
        NavController navController = NavHostFragment.findNavController(this);
        NavDestination actual = navController.getCurrentDestination();
        if (actual != null && actual.getId() == R.id.splashFragment) {
            navController.navigate(accion);
        }
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        binding = null;
    }
}
