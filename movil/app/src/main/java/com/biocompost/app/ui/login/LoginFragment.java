package com.biocompost.app.ui.login;

import android.content.Context;
import android.os.Bundle;
import android.text.Editable;
import android.util.Patterns;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputMethodManager;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;
import androidx.navigation.NavController;
import androidx.navigation.NavDestination;
import androidx.navigation.fragment.NavHostFragment;

import com.biocompost.app.BuildConfig;
import com.biocompost.app.R;
import com.biocompost.app.data.remote.dto.TokenRespuesta;
import com.biocompost.app.databinding.FragmentLoginBinding;
import com.biocompost.app.util.ApiError;
import com.biocompost.app.util.Resource;
import com.google.android.material.snackbar.Snackbar;
import com.google.android.material.textfield.TextInputEditText;

/**
 * Pantalla de inicio de sesión.
 *
 * - Con Firebase configurado: correo + contraseña de Firebase -> POST api/auth/firebase.
 * - Sin Firebase y en build debug ("modo desarrollo"): POST api/auth/login directo.
 * Toda la lógica de red está en AuthRepository; aquí solo se valida el formulario y se
 * muestra el resultado.
 */
public class LoginFragment extends Fragment {

    private FragmentLoginBinding binding;
    private LoginViewModel viewModel;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        binding = FragmentLoginBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        viewModel = new ViewModelProvider(this).get(LoginViewModel.class);

        // Aviso visible solo mientras no exista google-services.json (y solo en debug)
        boolean modoDesarrollo = !viewModel.usaFirebase() && BuildConfig.DEBUG;
        binding.txtModoDesarrollo.setVisibility(modoDesarrollo ? View.VISIBLE : View.GONE);

        binding.btnIngresar.setOnClickListener(v -> intentarIngresar());

        // La tecla "Listo" del teclado en la contraseña también intenta ingresar
        binding.etContrasena.setOnEditorActionListener((v, accion, evento) -> {
            if (accion == EditorInfo.IME_ACTION_DONE) {
                intentarIngresar();
                return true;
            }
            return false;
        });

        viewModel.getResultado().observe(getViewLifecycleOwner(), this::mostrarResultado);
    }

    /** Valida el formulario y, si está bien, pide al ViewModel iniciar sesión. */
    private void intentarIngresar() {
        if (!binding.btnIngresar.isEnabled()) {
            return; // ya hay una petición en curso
        }
        String correo = texto(binding.etCorreo).trim();
        String contrasena = texto(binding.etContrasena);

        boolean valido = true;
        if (!Patterns.EMAIL_ADDRESS.matcher(correo).matches()) {
            binding.tilCorreo.setError(getString(R.string.login_error_correo));
            valido = false;
        } else {
            binding.tilCorreo.setError(null);
        }
        if (contrasena.isEmpty()) {
            binding.tilContrasena.setError(getString(R.string.login_error_contrasena));
            valido = false;
        } else {
            binding.tilContrasena.setError(null);
        }
        if (!valido) {
            return;
        }

        ocultarTeclado();
        viewModel.iniciarSesion(correo, contrasena);
    }

    private void mostrarResultado(Resource<TokenRespuesta> recurso) {
        if (recurso == null || binding == null) {
            return;
        }
        boolean cargando = recurso.status == Resource.Status.LOADING;
        binding.btnIngresar.setEnabled(!cargando);
        binding.etCorreo.setEnabled(!cargando);
        binding.etContrasena.setEnabled(!cargando);
        binding.progreso.setVisibility(cargando ? View.VISIBLE : View.GONE);
        binding.txtConectando.setVisibility(cargando ? View.VISIBLE : View.GONE);

        // El SUCCESS o ERROR se atiende una sola vez (no al girar la pantalla)
        if (cargando || !viewModel.esResultadoNuevo(recurso)) {
            return;
        }

        if (recurso.status == Resource.Status.SUCCESS) {
            irAlInicio();
        } else {
            mostrarError(recurso.error);
        }
    }

    private void irAlInicio() {
        NavController navController = NavHostFragment.findNavController(this);
        NavDestination actual = navController.getCurrentDestination();
        if (actual != null && actual.getId() == R.id.loginFragment) {
            navController.navigate(R.id.action_login_to_dashboard);
        }
    }

    private void mostrarError(@Nullable ApiError error) {
        String mensaje = getString(R.string.login_error_generico);
        if (error != null) {
            if (error.getMensaje() != null) {
                mensaje = error.getMensaje();
            }
            // Un 422 puede traer el error de cada campo
            String errorCorreo = error.getErrorDeCampo("correo");
            if (errorCorreo != null) {
                binding.tilCorreo.setError(errorCorreo);
            }
            String errorContrasena = error.getErrorDeCampo("contrasena");
            if (errorContrasena != null) {
                binding.tilContrasena.setError(errorContrasena);
            }
        }
        Snackbar.make(binding.getRoot(), mensaje, Snackbar.LENGTH_LONG).show();
    }

    private static String texto(TextInputEditText campo) {
        Editable valor = campo.getText();
        return valor == null ? "" : valor.toString();
    }

    private void ocultarTeclado() {
        InputMethodManager teclado =
                (InputMethodManager) requireContext().getSystemService(Context.INPUT_METHOD_SERVICE);
        if (teclado != null) {
            teclado.hideSoftInputFromWindow(binding.getRoot().getWindowToken(), 0);
        }
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        binding = null;
    }
}
