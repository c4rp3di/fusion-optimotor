# OptimoTor

Tor para el navegador Optimo, en una app aparte y mínima: un botón, sin VPN, sin ajustes que no hagan falta. Usa el mismo motor que Orbot (`tor-android`, del Guardian Project) y deja en el móvil un proxy local que Optimo ya sabe usar («Proxy o Tor»).

## Cómo se usa
- **Con Optimo (lo normal):** en Optimo, escudo › Anonimato › Proxy o Tor › **Tor (SOCKS)**. Optimo conecta OptimoTor solo, retiene las páginas hasta que Tor esté listo y la desconecta al dejar de usar Tor o al cerrarse. Se puede apagar con «Conectar OptimoTor solo».
- **A mano:** abre OptimoTor y pulsa **Conectar** (hasta un minuto la primera vez).
- «Comprobar mi IP y país» en Optimo debe decir «Sales por Tor: sí». Para direcciones **.onion** usa el ajuste **SOCKS**: el túnel HTTP de Tor solo admite conexiones https (CONNECT) y no abre bien las `http://`.

No lo uses a la vez que Orbot (se pisarían los puertos).

## Pantalla principal
Estado y progreso de arranque, **salida a internet** (IP y país por los que sales, con la anterior tras «Nueva identidad»), actividad (tiempo conectado, circuitos, bytes recibidos y enviados; solo se miden con la pantalla abierta) y los puertos reales. La IP se consulta **a través de Tor** (`check.torproject.org`), nunca por la conexión directa; el país lo da el fichero geoip de la propia librería.

**Nueva identidad** pide circuitos nuevos (NEWNYM), espera unos segundos y vuelve a consultar la salida para decirte si cambió. Tor limita el cambio a uno cada ~10 s. La notificación lleva los botones *Nueva identidad* y *Detener*.

## Ajustes (se aplican al reconectar; al guardar, reconecta sola si estaba en marcha)
- **Puertos SOCKS y HTTP**: vacío = automático (9050 y 8118 si están libres). Optimo detecta los puertos reales al conectar.
- **País de salida**: fija el país del último nodo (`ExitNodes {xx}` + `StrictNodes 1`). Menos nodos: puede ir más lento o no conectar. Tor es más seguro sin fijarlo.
- **Puentes**: solo puentes normales (`IP:puerto` y huella opcional); obfs4/Snowflake necesitan componentes que no se incluyen.
- **Notificación**: mostrar o no la IP y el país.
Se escriben en el `torrc` que lee la librería al arrancar (`TorService.getTorrc`).

## Qué hace y qué no
- Un servicio en primer plano con notificación mantiene vivo Tor mientras lo necesites.
- Solo Tor como proxy local: no crea VPN y no toca otras apps. Si el proxy no está en marcha Optimo no navega (nunca sale con tu IP real).
- Es Tor, no Tor Browser: oculta la IP; la huella del navegador la reduce Optimo (escudo › Anonimato).
- La velocidad es la de la red Tor. Solo arm64 y arm de 32 bits (sin x86).

## Control desde Optimo
- **INICIAR**: `com.optimo.tor/.ControlActivity` (actividad invisible) con intent explícito y la acción `com.optimo.tor.INICIAR`, desde Optimo en primer plano. Es la única vía que Android permite para arrancar el servicio en primer plano desde otra app.
- **DETENER, IDENTIDAD, ESTADO**: broadcast explícito a `com.optimo.tor` (receptor `ControlReceiver`, protegido por el permiso). Funcionan aunque Optimo se esté cerrando. ESTADO responde sin que el servicio esté en marcha.
- **Respuesta**: broadcast `com.optimo.tor.EVENTO` a `com.optimo.navegador`, protegido por el permiso, con `estado` (`APAGADO`, `INICIANDO`, `CONECTADO`, `DETENIENDO`, `ERROR`), `progreso`, `socks`, `http`, `ip` y `pais`.

El permiso `com.optimo.tor.permission.CONTROL` es de tipo **signature**: ambas apps deben ir firmadas con la misma clave (la de Optimo, `apk-build/debug.keystore`). **Instala OptimoTor antes que Optimo**; si Optimo estaba instalado de antes, reinstálalo/actualízalo después para que Android le conceda el permiso.

## Compilación
GitHub Actions (`.github/workflows/build.yml`): Java 17, AGP 9.3.0, Gradle 9.5.0, Kotlin integrado en AGP, compileSdk 37.2 (lo exige tor-android), targetSdk 34, minSdk 26. Una sola dependencia: `info.guardianproject:tor-android:0.4.9.18.1` (la última publicada; ya incluye `jtorctl`, no se añade aparte).

La API usada (`TorService.ACTION_STATUS/ACTION_ERROR/EXTRA_STATUS/STATUS_*`, `LocalBinder.getService()`, `getInfo`, `getTorControlConnection().signal("NEWNYM")`, `getSocksPort()`, `getHttpTunnelPort()`) está contrastada con el código fuente de la librería (`TorService.java`, 0.4.9.18.x). Cómo funciona por dentro: al crearse (`bindService` con `BIND_AUTO_CREATE`) arranca Tor en un hilo, difunde `STARTING`, y `ON` cuando hay primer circuito; `SOCKSPort 9050` y `HTTPTunnelPort 8118` si están libres, y si no `auto`; control por socket Unix sin contraseña.

Estado: **sin compilar ni probar**. Si falla:
- Si el build falla por la versión de AGP o de Gradle, pasa el informe de Actions.
- Android 8 y 9 (API 26–28): la 0.4.9.18.1 tiene un fallo conocido de `FileObserver` que cierra la app; lo corrige la 0.4.9.18.2 cuando se publique (cambiar el número de versión en `app/build.gradle`).

## Pruebas pendientes
- [ ] Compila y el APK instala (0.2.0).
- [ ] Conectar: progreso 0→100 y «Conectado»; aparecen IP y país de salida.
- [ ] Nueva identidad: cambia la IP (o dice que sigue igual); dos pulsaciones seguidas avisan de esperar.
- [ ] Ajustes: puerto SOCKS propio (p. ej. 9055) → al guardar reconecta y la pantalla muestra ese puerto; con uno ocupado, error claro.
- [ ] País de salida (p. ej. Alemania) → la IP de salida es de ese país; «Cualquiera» lo quita.
- [ ] Puente inválido → aviso; sin puentes funciona como antes. (Con un puente real: conecta por él.)
- [ ] Notificación: botones *Nueva identidad* y *Detener*; con la opción apagada no muestra la IP.
- [ ] Desde Optimo: elegir «Tor (SOCKS)» conecta OptimoTor solo; abrir una web antes de terminar espera y carga al conectar.
- [ ] Desde Optimo: quitar el proxy, o cerrar Optimo (atrás/salir y también desde «apps recientes»), desconecta OptimoTor.
- [ ] Android 13+: permiso de notificaciones; Android 14+: el servicio no se cierra.
