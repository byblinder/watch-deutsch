# Watch Deutsch

App de [Wear OS](https://wearos.google.com) para aprender alemán desde la muñeca: 790 tarjetas alemán–español y exámenes rápidos. Funciona sin móvil y sin conexión.

## Qué hace

**Palabras.** Una tarjeta por pantalla: palabra (con der/die/das), traducción y frase de ejemplo. Desliza arriba o abajo para cambiar.

**Examen.** 15 preguntas con cuatro opciones, de un grupo o de todo. Salen primero las que aún no sabes; al acabar puedes reintentar solo los fallos.

Grupos por artículo (der, die, das) y 24 temas: verbos, frases básicas, comida, números, viajes, trámites…

## Instalación

Requisitos:

- Reloj con Wear OS (Android 13 / API 33 o superior), ARM de 32 bits. Probado en Galaxy Watch FE.
- JDK 17 o superior, Android SDK (API 37) y `adb`.

Activa la depuración inalámbrica en el reloj, conéctalo y compila:

```bash
git clone https://github.com/byblinder/watch-deutsch
cd watch-deutsch
adb pair IP:PUERTO      # solo la primera vez
adb connect IP:PUERTO
./gradlew installRelease
```

La app aparece como **Deutsch**. El APK se firma con la clave de depuración: sirve para instalarlo en tu reloj, no para publicarlo en Play Store.

## Añadir tarjetas

Edita [`app/src/main/assets/cards.json`](app/src/main/assets/cards.json) y vuelve a instalar:

```json
{
  "word": "Hallo",
  "article": null,
  "translation": "hola",
  "example_sentence": "Hallo, wie geht's?",
  "example_translation": "Hola, ¿qué tal?",
  "category": "Frases básicas"
}
```

`article` es `"der"`, `"die"`, `"das"` o `null`. Una `category` nueva crea un grupo nuevo.

## Código

Kotlin y Jetpack Compose para Wear OS. Dos archivos: [`MainActivity.kt`](app/src/main/java/app/watchdeutsch/MainActivity.kt) (pantallas) y [`Store.kt`](app/src/main/java/app/watchdeutsch/Store.kt) (tarjetas y progreso).

## Licencia

MIT
