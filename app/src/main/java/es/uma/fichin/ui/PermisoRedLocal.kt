package es.uma.fichin.ui

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver

@Composable
fun PermisoRedLocal(
    actividad: FragmentActivity,
    contenido: @Composable () -> Unit
) {
    // En versiones anteriores a Android 17 no se solicita.
    if (Build.VERSION.SDK_INT < 37) {
        contenido()
        return
    }

    val permiso = Manifest.permission.ACCESS_LOCAL_NETWORK

    fun tienePermiso(): Boolean =
        ContextCompat.checkSelfPermission(
            actividad, permiso
        ) == PackageManager.PERMISSION_GRANTED

    var concedido by remember {
        mutableStateOf(tienePermiso())
    }

    val solicitud = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) {
        concedido = tienePermiso()
    }

    DisposableEffect(actividad) {
        val observador = LifecycleEventObserver { _, evento ->
            if (evento == Lifecycle.Event.ON_RESUME) {
                concedido = tienePermiso()
            }
        }

        actividad.lifecycle.addObserver(observador)

        onDispose {
            actividad.lifecycle.removeObserver(observador)
        }
    }

    if (concedido) {
        contenido()
    } else {
        Column(
            modifier = Modifier.fillMaxSize().padding(24.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                "FichIN",
                style = MaterialTheme.typography.headlineLarge
            )

            Spacer(Modifier.height(16.dp))

            Text(
                "FichIN necesita acceder a la red local " +
                        "para conectarse al servidor de fichajes."
            )

            Spacer(Modifier.height(24.dp))

            Button(
                onClick = { solicitud.launch(permiso) }
            ) {
                Text("Permitir acceso")
            }

            TextButton(
                onClick = {
                    actividad.startActivity(
                        Intent(
                            Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                            Uri.fromParts(
                                "package",
                                actividad.packageName,
                                null
                            )
                        )
                    )
                }
            ) {
                Text("Abrir ajustes")
            }
        }
    }
}