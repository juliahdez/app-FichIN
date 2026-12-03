package es.uma.fichin.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import es.uma.fichin.VistaModelo
import es.uma.fichin.modelo.EstadoUi
import androidx.navigation.NavType
import androidx.navigation.navArgument
import androidx.navigation.navDeepLink
import androidx.compose.runtime.remember
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.platform.LocalContext
import android.widget.Toast
import es.uma.fichin.modelo.MotivoError
import androidx.navigation.compose.currentBackStackEntryAsState

/**
 * Navegación entre pantallas. ESTÁ TERMINADA: no hace falta tocarla en P2.2.
 *
 * En la práctica P2.3 se ampliará con argumentos de ruta y enlaces profundos,
 * y se comprobará que la navegación no es un control de seguridad (sesión 2.5.3).
 */
@Composable
fun Navegacion(vistaModelo: VistaModelo, hayDeSesion: Boolean = false) {
    val navController = rememberNavController()
    val entradaActual by navController.currentBackStackEntryAsState()
    val rutaActual = entradaActual?.destination?.route

    if (rutaActual == "lista" || rutaActual == "detalle/{id}") {
        VentanaSegura()
    }
    val inicio = remember { if (hayDeSesion) "lista" else "login" }
    val estadoLogin by vistaModelo.estadoLogin.collectAsState()
    val estadoLista by vistaModelo.estadoLista.collectAsState()
    val estadoDetalle by vistaModelo.estadoDetalle.collectAsState()
    val estadoRegistro by vistaModelo.estadoRegistro.collectAsState()
    val nombreEmpleado by vistaModelo.nombreEmpleado.collectAsState()
    val contexto = LocalContext.current

    val sesionCaducada = listOf(
        estadoLista,
        estadoDetalle,
        estadoRegistro
    ).any {
        it is EstadoUi.Error &&
                it.motivo == MotivoError.SesionCaducada
    }

    LaunchedEffect(sesionCaducada) {
        if (sesionCaducada) {
            Toast.makeText(
                contexto,
                "Tu sesión ha caducado. Vuelve a iniciar sesión.",
                Toast.LENGTH_LONG
            ).show()

            vistaModelo.salir {
                navController.navigate("login") {
                    popUpTo(navController.graph.id) {
                        inclusive = true
                    }
                    launchSingleTop = true
                }
            }
        }
    }

    NavHost(navController = navController, startDestination = inicio) {

        composable("login") {
            PantallaLogin(
                estado = estadoLogin,
                onEntrar = { usuario, clave -> vistaModelo.entrar(usuario, clave) }
            )
            if (estadoLogin is EstadoUi.Exito) {
                navController.navigate("lista") {
                    popUpTo("login") { inclusive = true }
                }
            }
        }

        composable("lista") {
            PantallaLista(
                estado = estadoLista,
                onRecargar = { vistaModelo.cargarFichajes() },
                onSalir = {
                    vistaModelo.salir {
                        navController.navigate("login") {
                            popUpTo("lista") {
                                inclusive = true
                            }
                        }
                    }
                },
                onAbrir = { identificador -> navController.navigate("detalle/$identificador") },
                estadoRegistro = estadoRegistro,
                onFichar = { tipo, latitud, longitud ->
                    vistaModelo.registrarFichaje(tipo, latitud, longitud)
                },
                nombreEmpleado = nombreEmpleado,
                onCargarPerfil = { vistaModelo.cargarPerfil() },
            )
        }

        composable(
            route = "detalle/{id}",
            arguments = listOf(navArgument("id") { type = NavType.IntType }),
            deepLinks = listOf(navDeepLink { uriPattern = "fichin://detalle/{id}" })

        ) { entrada ->
            val id = entrada.arguments?.getInt("id") ?: 0

            if (!hayDeSesion || id <= 0) {
                LaunchedEffect(hayDeSesion, id) {
                    navController.navigate(
                        if (hayDeSesion) "lista" else "login"
                    ) {
                        popUpTo(navController.graph.id) {
                            inclusive = true
                        }
                        launchSingleTop = true
                    }
                }
            } else {
                PantallaDetalle(
                    id = id,
                    estado = estadoDetalle,
                    onCargar = { vistaModelo.cargarDetalle(it) },
                    onVolver = { navController.popBackStack() }
                )
            }
        }
    }
}
