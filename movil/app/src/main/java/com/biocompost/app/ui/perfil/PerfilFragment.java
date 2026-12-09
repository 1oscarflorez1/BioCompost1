package com.biocompost.app.ui.perfil;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.navigation.fragment.NavHostFragment;

import com.biocompost.app.BuildConfig;
import com.biocompost.app.R;
import com.biocompost.app.auth.SessionManager;
import com.biocompost.app.data.repository.AuthRepository;
import com.biocompost.app.databinding.FragmentPerfilBinding;

/**
 * Perfil del usuario. No hace peticiones: muestra los datos que se guardaron al iniciar sesión
 * (SessionManager) y permite cerrar la sesión.
 */
public class PerfilFragment extends Fragment {

    private FragmentPerfilBinding binding;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        binding = FragmentPerfilBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);

        SessionManager sesion = SessionManager.get(requireContext());
        AuthRepository authRepo = new AuthRepository(requireContext());

        // Datos del usuario
        binding.txtNombre.setText(valorOGuion(sesion.getNombre()));
        binding.txtCorreo.setText(valorOGuion(sesion.getCorreo()));
        binding.txtRol.setText(valorOGuion(sesion.getRolNombre()));  // nombre visible del rol
        binding.chipRol.setText(valorOGuion(sesion.getRol()));       // código: decide los permisos
        binding.txtPermisos.setText(sesion.esAdmin()
                ? R.string.perfil_permisos_admin
                : R.string.perfil_permisos_recolector);

        // Datos de la conexión
        binding.txtMetodo.setText(authRepo.usaFirebase()
                ? R.string.perfil_metodo_firebase
                : R.string.perfil_metodo_directo);
        binding.txtServidor.setText(BuildConfig.BASE_URL);

        binding.btnCerrarSesion.setOnClickListener(v -> {
            authRepo.cerrarSesion();
            NavHostFragment.findNavController(this).navigate(R.id.action_global_login);
        });
    }

    private String valorOGuion(String valor) {
        if (valor == null || valor.trim().isEmpty()) {
            return getString(R.string.perfil_sin_dato);
        }
        return valor;
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        binding = null;
    }
}
