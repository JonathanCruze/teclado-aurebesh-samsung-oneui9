# APK publicado

`TecladoAurebesh.apk` es la versión instalable de **Teclado Aurebesh 2.9.2** (versionCode 49), firmada con la clave del proyecto,
para Android 8.0 o superior y optimizada para Samsung Galaxy con One UI 9.0. Pesa alrededor de 2 MB; el modelo de inteligencia no va
dentro y solo se descarga si lo pides desde Ajustes.

## Instalar
1. Descarga el archivo en el teléfono:
   https://github.com/JonathanCruze/teclado-aurebesh-samsung-oneui9/raw/main/releases/TecladoAurebesh.apk
2. Ábrelo desde la barra de notificaciones o desde *Mis archivos › Descargas*. Si Android pide permiso para instalar apps
   desconocidas, actívalo para el navegador y vuelve a tocar **Instalar**.
3. Abre **Teclado Aurebesh** y sigue la tarjeta **Ponlo en 3 pasos**: activar el teclado, elegirlo y probarlo.

Las versiones anteriores están en https://github.com/JonathanCruze/teclado-aurebesh-samsung-oneui9/releases.
Instalar un APK nuevo encima del anterior conserva los ajustes.

**De la 2.8 (o anterior) a la 2.9 hay que desinstalar primero**: la clave de firma anterior se perdió y la 2.9 va
firmada con una nueva, y Android no deja instalar encima una app firmada con otra clave. Antes de desinstalar, usa
*Privacidad y datos › Exportar ajustes…* para guardar ajustes, atajos y diccionario personal en un archivo, y con la
2.9 instalada, *Importar ajustes…*. Huella SHA-256 del certificado nuevo:
`7e58f983c6b71bdffa87569589cf191ca6298f21086779630a4f1de1dffdbce0`.

## Verificar la descarga
En un ordenador:
```bash
sha256sum TecladoAurebesh.apk
```
En Windows: `certutil -hashfile TecladoAurebesh.apk SHA256`. El resultado debe coincidir con la línea siguiente.

SHA-256: `c00e38228d64eb751a14a9e40265c9eec4a722b7e01df757c1221fdbd16a4cde`
