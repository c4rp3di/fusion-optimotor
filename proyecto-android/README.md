# OptimoTor

Tor para el navegador Optimo, en una app aparte y mínima: un botón, sin VPN, sin ajustes que no hagan falta. Usa el mismo motor que Orbot (`tor-android`, del Guardian Project) y deja en el móvil un proxy local que Optimo ya sabe usar («Proxy o Tor»).

## Cómo se usa
1. Instala el APK y ábrelo. Pulsa **Conectar** y espera a «Conectado» (hasta un minuto la primera vez).
2. En Optimo: escudo › Anonimato › Proxy o Tor › **Tor con Orbot (HTTP)**. OptimoTor usa los mismos puertos que Orbot, **8118 (HTTP) y 9050 (SOCKS)**, si están libres (los elige la librería; si no lo están, usa otros y los muestra en pantalla: entonces pon ese proxy con «Otro proxy…»).
3. «Comprobar mi IP y país» en Optimo debe decir «Sales por Tor: sí».
4. **Nueva identidad** cambia de circuito (otra IP de salida).

No lo uses a la vez que Orbot (se pisarían los puertos).

## Qué hace y qué no
- Un servicio en primer plano con notificación («Conectado · proxy en 127.0.0.1:8118», botón Detener) mantiene vivo Tor mientras lo necesites.
- Solo Tor como proxy local: no crea VPN y no toca otras apps. Optimo es quien decide usarlo, y si el proxy no está en marcha Optimo no navega (nunca sale con tu IP real).
- Es Tor, no Tor Browser: oculta la IP; la huella del navegador la reduce Optimo (escudo › Anonimato).
- La velocidad es la de la red Tor, igual que con Orbot.
- Solo arm64 y arm de 32 bits (sin x86).

## Control desde Optimo (para el siguiente paso)
Una pantalla invisible, `com.optimo.tor/.ControlActivity`, se abre con **intent explícito** y una acción, desde Optimo en primer plano:

| Acción | Efecto |
|---|---|
| `com.optimo.tor.INICIAR` | Arranca Tor (servicio en primer plano). |
| `com.optimo.tor.DETENER` | Lo para. |
| `com.optimo.tor.IDENTIDAD` | Pide nueva identidad (NEWNYM). |
| `com.optimo.tor.ESTADO` | Pide que se difunda el estado. |

OptimoTor responde con el broadcast `com.optimo.tor.EVENTO` dirigido a `com.optimo.navegador` y protegido con el permiso `com.optimo.tor.permission.CONTROL`, con los extras `estado` (`APAGADO`, `INICIANDO`, `CONECTADO`, `DETENIENDO`, `ERROR`), `progreso` (0–100), `socks` y `http` (puertos reales).

El permiso es de tipo **signature**: ambas apps deben ir firmadas con la misma clave. Copia `apk-build/debug.keystore` del repositorio de Optimo a este antes del primer build (el workflow solo genera uno nuevo si no existe). Optimo debe declarar `<uses-permission android:name="com.optimo.tor.permission.CONTROL" />` y, para poder abrirla en Android 11+, `<package android:name="com.optimo.tor" />` en `<queries>`. Instala OptimoTor antes que Optimo (si no, Android no concede el permiso hasta reinstalar Optimo).

## Compilación
GitHub Actions (`.github/workflows/build.yml`): Java 17, AGP 9.3.0, Gradle 9.5.0, Kotlin 2.2.21, compileSdk 37 (lo exige tor-android), targetSdk 34, minSdk 26. Una sola dependencia: `info.guardianproject:tor-android:0.4.9.18.1` (la última publicada; ya incluye `jtorctl`, no se añade aparte).

La API usada (`TorService.ACTION_STATUS/ACTION_ERROR/EXTRA_STATUS/STATUS_*`, `LocalBinder.getService()`, `getInfo`, `getTorControlConnection().signal("NEWNYM")`, `getSocksPort()`, `getHttpTunnelPort()`) está contrastada con el código fuente de la librería (`TorService.java`, 0.4.9.18.x). Cómo funciona por dentro: al crearse (`bindService` con `BIND_AUTO_CREATE`) arranca Tor en un hilo, difunde `STARTING`, y `ON` cuando hay primer circuito; `SOCKSPort 9050` y `HTTPTunnelPort 8118` si están libres, y si no `auto`; control por socket Unix sin contraseña.

Estado: **sin compilar ni probar**. Si falla:
- *«Unsupported class file major version»* / error de D8: la librería está compilada con JDK 24 y AGP 9; subir AGP (y Gradle en el workflow) a una versión más reciente.
- Android 8 y 9 (API 26–28): la 0.4.9.18.1 tiene un fallo conocido de `FileObserver` que cierra la app; lo corrige la 0.4.9.18.2 cuando se publique (cambiar el número de versión en `app/build.gradle`).

## Pruebas pendientes
- [ ] Compila en Actions y el APK instala.
- [ ] Conectar: sube el progreso 0→100 y pone «Conectado» con los puertos. La notificación muestra lo mismo.
- [ ] Con Optimo en «Tor con Orbot (HTTP)»: «Comprobar mi IP» dice «Sales por Tor: sí» y una web de IP muestra otra IP.
- [ ] Nueva identidad: la IP de salida cambia tras recargar.
- [ ] Desconectar y el botón Detener de la notificación: paran Tor y quitan la notificación; Optimo deja de navegar.
- [ ] Puertos ocupados (Orbot en marcha): OptimoTor usa otros y la pantalla los muestra.
- [ ] Android 13+: pide permiso de notificaciones; sin él funciona igual, solo sin notificación visible.
- [ ] Android 14+: el servicio arranca (tipo `specialUse`) sin cerrarse.
