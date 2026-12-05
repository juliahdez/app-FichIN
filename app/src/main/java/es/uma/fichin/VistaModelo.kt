package es.uma.fichin

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import es.uma.fichin.datos.Repositorio
import es.uma.fichin.modelo.*
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.Job
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.CancellationException
import es.uma.fichin.datos.Registro

/**
 * Modelo de vista de la aplicación.
 *
 * Sostiene el estado de las pantallas y lanza el trabajo en viewModelScope, de
 * modo que las corrutinas se cancelan solas cuando la pantalla desaparece
 * (sesión 2.4.5, concurrencia estructurada). Si el usuario sale mientras una
 * descarga está en marcha, esa descarga se cancela: no termina después y
 * escribe datos de la sesión anterior.
 *
 * Está completo. En P2.2 sólo hay que leerlo.
 */
class VistaModelo(private val repositorio: Repositorio) : ViewModel() {

    private val _estadoLogin = MutableStateFlow<EstadoUi<RespuestaLogin>>(EstadoUi.Reposo)
    val estadoLogin: StateFlow<EstadoUi<RespuestaLogin>> = _estadoLogin.asStateFlow()

    private val _estadoLista = MutableStateFlow<EstadoUi<List<Fichaje>>>(EstadoUi.Reposo)
    val estadoLista: StateFlow<EstadoUi<List<Fichaje>>> = _estadoLista.asStateFlow()

    private val _estadoDetalle = MutableStateFlow<EstadoUi<Fichaje>>(EstadoUi.Reposo)
    val estadoDetalle: StateFlow<EstadoUi<Fichaje>> = _estadoDetalle.asStateFlow()

    private val _estadoRegistro =
        MutableStateFlow<EstadoUi<Fichaje>>(EstadoUi.Reposo)

    val estadoRegistro: StateFlow<EstadoUi<Fichaje>> =
        _estadoRegistro.asStateFlow()

    private val _nombreEmpleado = MutableStateFlow<String?>(null)

    val nombreEmpleado: StateFlow<String?> =
        _nombreEmpleado.asStateFlow()

    private var trabajoPerfil: Job? = null

    private var cerrandoSesion = false
    private var trabajoSesion =
        SupervisorJob(viewModelScope.coroutineContext[Job])

    private var trabajoLista: Job? = null
    private var trabajoDetalle: Job? = null

    private fun lanzarEnSesion(
        bloque: suspend CoroutineScope.() -> Unit
    ): Job = viewModelScope.launch(
        trabajoSesion,
        block = bloque
    )


    fun entrar(usuario: String, clave: String) {
        if (cerrandoSesion ||
            _estadoLogin.value is EstadoUi.Cargando
        ) return

        _estadoLogin.value = EstadoUi.Cargando

        lanzarEnSesion {
            _estadoLogin.value =
                repositorio.iniciarSesion(usuario, clave)
        }
    }

    fun cargarFichajes() {
        if (cerrandoSesion ||
            _estadoRegistro.value is EstadoUi.Cargando
        ) return

        trabajoLista?.cancel()

        trabajoLista = lanzarEnSesion {
            _estadoLista.value = EstadoUi.Cargando
            _estadoLista.value = repositorio.obtenerFichajes()
        }
    }

    fun cargarPerfil() {
        if (cerrandoSesion) return

        trabajoPerfil?.cancel()
        _nombreEmpleado.value = null

        trabajoPerfil = lanzarEnSesion {
            val resultado = repositorio.obtenerPerfil()

            if (resultado is EstadoUi.Exito) {
                _nombreEmpleado.value = resultado.datos.nombre
            }
        }
    }

    fun registrarFichaje(
        tipo: String,
        latitud: Double,
        longitud: Double
    ) {
        if (cerrandoSesion ||
            _estadoRegistro.value is EstadoUi.Cargando
        ) return

        _estadoRegistro.value = EstadoUi.Cargando

        val anterior = trabajoLista
        anterior?.cancel()

        lanzarEnSesion {
            anterior?.join()

            val resultado = repositorio.registrarFichaje(
                tipo, latitud, longitud
            )

            if (resultado is EstadoUi.Exito) {
                _estadoLista.value = EstadoUi.Cargando
                _estadoLista.value = repositorio.obtenerFichajes()
            }

            _estadoRegistro.value = resultado
        }
    }

    fun cargarDetalle(id: Int) {
        if (cerrandoSesion) return

        trabajoDetalle?.cancel()
        _estadoDetalle.value = EstadoUi.Cargando

        trabajoDetalle = lanzarEnSesion {
            _estadoDetalle.value =
                repositorio.obtenerFichaje(id)
        }
    }


    /**
     * Cierre de sesión.
     *
     * Pide al repositorio que borre la sesión y devuelve las dos pantallas a
     * Reposo. Lo segundo no es decorativo: si el estado de acceso se quedara
     * en Exito, la navegación volvería a entrar sola en la lista.
     *
     * PARA EL CUADERNO: además del estado del modelo de vista y del token,
     * ¿qué otros rastros del usuario quedan en el dispositivo? Haz la lista
     * antes de seguir y compruébala en la sección 5.5.
     */
    fun salir(onCerrada: () -> Unit) {
        if (cerrandoSesion) return
        cerrandoSesion = true

        _nombreEmpleado.value = null
        _estadoLista.value = EstadoUi.Cargando
        _estadoDetalle.value = EstadoUi.Reposo
        _estadoRegistro.value = EstadoUi.Reposo

        viewModelScope.launch {
            try {
                trabajoSesion.cancelAndJoin()
                repositorio.cerrarSesion()

            } catch (e: CancellationException) {
                throw e

            } catch (e: Exception) {
                Registro.error(
                    "VistaModelo",
                    "Error en cierre: ${e.javaClass.simpleName}"
                )

            } finally {
                _estadoLogin.value = EstadoUi.Reposo
                _estadoLista.value = EstadoUi.Reposo
                _estadoDetalle.value = EstadoUi.Reposo
                _estadoRegistro.value = EstadoUi.Reposo

                trabajoSesion =
                    SupervisorJob(viewModelScope.coroutineContext[Job])

                trabajoLista = null
                trabajoDetalle = null
                trabajoPerfil = null

                cerrandoSesion = false
            }

            onCerrada()
        }
    }
}
