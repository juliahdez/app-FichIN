package es.uma.fichin.datos

import es.uma.fichin.modelo.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import retrofit2.HttpException
import java.io.IOException
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.coroutines.CancellationException
import javax.net.ssl.SSLException

/* ==========================================================================
   EL REPOSITORIO
   Teoría: sesión 2.5.4 (arquitectura por capas) y 2.4.5 (corrutinas).

   Es la ÚNICA puerta de acceso a los datos. La interfaz no sabe si la
   información viene de la red o de la base de datos local, y no debe saberlo.
   Cuando en el Bloque III se añada cifrado o anclaje de certificados se hará
   aquí y en el cliente de red, nunca en las pantallas.

   Fíjate en que todo el trabajo va dentro de withContext(Dispatchers.IO): es
   la regla de la sesión 2.4.5, nada de red ni de disco en el hilo principal.
   ========================================================================== */

class Repositorio(
    private val api: ApiServicio,
    private val sesion: SesionLocal,
    private val dao: FichajeDao
) {

    /**
     * Inicia sesión contra el backend y guarda el token si todo va bien.
     *
     * Devuelve un EstadoUi en lugar de lanzar excepciones: el fallo es un
     * estado más del flujo normal, como se vio en la sesión 2.4.5.
     */
    suspend fun iniciarSesion(usuario: String, clave: String): EstadoUi<RespuestaLogin> =
        withContext(Dispatchers.IO) {
            try {
                val respuesta = api.login(PeticionLogin(usuario, clave))

                /* ----------------------------------------------------------
                   EL REGISTRO DELIBERADO

                   Esta línea es el ejemplo de la sesión 2.4.3 puesto en una
                   aplicación de verdad. RespuestaLogin es una clase de datos,
                   así que su toString() lo genera el compilador e incluye
                   TODOS los campos... incluido el token.

                   Nadie ha escrito «imprime el token»: han escrito «imprime
                   el objeto». El resultado es el mismo.

                   En la sección 5.1 lo verás en logcat. Después prueba a
                   comentar esta línea, vuelve a ejecutar y comprueba que el
                   token desaparece: así demuestras la causa en lugar de
                   suponerla.
                   ---------------------------------------------------------- */
                Registro.d("Repositorio", "Login correcto:")

                sesion.guardarSesion(respuesta.token, respuesta.usuario)
                EstadoUi.Exito(respuesta)

            } catch (e: HttpException) {
                /*
                 * El servidor ha respondido, pero con un código de error.
                 * 401 es contraseña incorrecta y 404 usuario inexistente: los
                 * tratamos IGUAL a propósito, para no confirmar qué cuentas
                 * existen. Es la idea de la sesión 2.4.5 sobre los mensajes
                 * que cuentan de más.
                 */
                when (e.code()) {
                    401, 404 -> EstadoUi.Error(MotivoError.CredencialesNoValidas)
                    else -> EstadoUi.Error(MotivoError.Desconocido)
                }
            } catch (e: IOException) {
                // No ha habido respuesta: red caída, backend apagado, dirección mal puesta
                EstadoUi.Error(MotivoError.SinConexion)

            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                /*
                 * Cualquier otra cosa. Fíjate en lo que NO se hace: no se
                 * devuelve e.message a la interfaz. Esos mensajes llevan rutas,
                 * consultas y direcciones de servidor.
                 */
                EstadoUi.Error(MotivoError.Desconocido)
            }
        }

    /**
     * Descarga los elementos del usuario, guarda una copia local y los devuelve.
     * Si la red falla, devuelve la copia local en lugar de un error.
     */
    suspend fun obtenerFichajes(): EstadoUi<List<Fichaje>> =
        withContext(Dispatchers.IO) {

            val token = sesion.obtenerToken()
                ?: return@withContext EstadoUi.Error(
                    MotivoError.SesionCaducada
                )

            val propietario = sesion.obtenerUsuario()
                ?: return@withContext EstadoUi.Error(
                    MotivoError.SesionCaducada
                )

            try {
                val respuesta = api.fichajes("Bearer $token")

                val elementosCifrados = respuesta.elementos.map { fichaje ->
                    ElementoEntidad(
                        id = fichaje.id,
                        propietario = propietario,
                        paquete = CriptoCache.cifrar(
                            fichaje,
                            propietario
                        )
                    )
                }

                dao.sustituirDe(propietario, elementosCifrados)

                EstadoUi.Exito(respuesta.elementos)

            } catch (e: CancellationException) {
                throw e

            } catch (e: HttpException) {
                when (e.code()) {
                    401 -> EstadoUi.Error(MotivoError.SesionCaducada)
                    else -> EstadoUi.Error(MotivoError.Desconocido)
                }

            } catch (e: SSLException) {
                EstadoUi.Error(MotivoError.Desconocido)

            } catch (e: IOException) {

                try {
                    val copiaLocal = dao.obtenerDe(propietario)

                    if (copiaLocal.isEmpty()) {
                        EstadoUi.Error(MotivoError.SinConexion)
                    } else {
                        EstadoUi.Exito(
                            copiaLocal.map { fila ->
                                CriptoCache.descifrar(
                                    fila.id,
                                    propietario,
                                    fila.paquete
                                )
                            }
                        )
                    }

                } catch (e: CancellationException) {
                    throw e

                } catch (e: Exception) {
                    EstadoUi.Error(MotivoError.Desconocido)
                }

            } catch (e: Exception) {
                EstadoUi.Error(MotivoError.Desconocido)
            }
        }

    suspend fun obtenerPerfil(): EstadoUi<Perfil> = withContext(Dispatchers.IO) {
        val token = sesion.obtenerToken()
            ?: return@withContext EstadoUi.Error(MotivoError.SesionCaducada)
        try {
            EstadoUi.Exito(api.perfil("Bearer $token"))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            EstadoUi.Error(MotivoError.Desconocido)
        }
    }

    suspend fun obtenerFichaje(id: Int): EstadoUi<Fichaje> =
        withContext(Dispatchers.IO) {
            val token = sesion.obtenerToken()
                ?: return@withContext EstadoUi.Error(
                    MotivoError.SesionCaducada
                )

            if (id <= 0) {
                return@withContext EstadoUi.Error(
                    MotivoError.Desconocido
                )
            }

            try {
                EstadoUi.Exito(api.fichaje("Bearer $token", id))

            } catch (e: CancellationException) {
                throw e

            } catch (e: HttpException) {
                when (e.code()) {
                    401 -> EstadoUi.Error(
                        MotivoError.SesionCaducada
                    )
                    else -> EstadoUi.Error(
                        MotivoError.Desconocido
                    )
                }

            } catch (e: IOException) {
                EstadoUi.Error(MotivoError.SinConexion)

            } catch (e: Exception) {
                EstadoUi.Error(MotivoError.Desconocido)
            }
        }

    /**
     * Cierra la sesión.
     *
     * Borra el token y el usuario de las preferencias, que es lo que hace que
     * la aplicación deje de estar autenticada.
     *
     * PARA EL CUADERNO: ¿basta con esto para que no quede nada del usuario en
     * el dispositivo? Escribe tu respuesta ANTES de seguir y compruébala en la
     * sección 5.5 de la práctica. Fíjate en qué funciones ofrece el DAO y en
     * cuáles se están llamando de verdad.
     */

    suspend fun registrarFichaje(
        tipo: String,
        latitud: Double,
        longitud: Double
    ): EstadoUi<Fichaje> =
        withContext(Dispatchers.IO) {

            val token = sesion.obtenerToken()
                ?: return@withContext EstadoUi.Error(
                    MotivoError.SesionCaducada
                )

            try {
                val respuesta = api.registrarFichaje(
                    autorizacion = "Bearer $token",
                    peticion = PeticionFichaje(
                        tipo = tipo,
                        latitud = latitud,
                        longitud = longitud
                    )
                )

                EstadoUi.Exito(respuesta)

            } catch (e: HttpException) {
                when (e.code()) {
                    401 -> EstadoUi.Error(MotivoError.SesionCaducada)
                    else -> EstadoUi.Error(MotivoError.Desconocido)
                }

            } catch (e: IOException) {
                EstadoUi.Error(MotivoError.SinConexion)
            } catch (e: CancellationException) {
                throw e

            } catch (e: Exception) {
                EstadoUi.Error(MotivoError.Desconocido)
            }
        }

    suspend fun cerrarSesion() {
        withContext(Dispatchers.IO) {
            val token = sesion.obtenerToken()
            val propietario = sesion.obtenerUsuario()

            try {
                if (token != null) {
                    withTimeoutOrNull(3000L) {
                        try {
                            api.revocarSesion("Bearer $token")
                        } catch (e: IOException) {
                            // Servidor no disponible.
                        } catch (e: HttpException) {
                            // Sesión ya caducada o rechazada.
                        }
                    }
                }
            } finally {
                try {
                    if (propietario != null) {
                        dao.borrarDe(propietario)
                    }
                } finally {
                    sesion.cerrarSesion()
                }
            }
        }
    }
}
