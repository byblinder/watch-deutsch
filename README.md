# Watch Deutsch

A [Wear OS](https://wearos.google.com) app to learn German from your wrist: 790 German–Spanish cards and quick exams. Works without a phone and offline. The app interface is in Spanish.

## Features

**Palabras (words).** One card per screen: word (with der/die/das), translation and example sentence. Swipe up or down to move between cards.

**Examen (exam).** 15 multiple-choice questions with four options, from one group or from everything. Cards you don't know yet come first; at the end you can retry only the ones you missed.

Cards are grouped by article (der, die, das) and into 24 topics: verbs, basic phrases, food, numbers, travel, paperwork and more.

## Installation

Requirements:

- A Wear OS watch (Android 13 / API 33 or later), 32-bit ARM. Tested on Galaxy Watch FE.
- JDK 17 or later, Android SDK (API 37) and `adb`.

Turn on wireless debugging on the watch, connect and build:

```bash
git clone https://github.com/byblinder/watch-deutsch
cd watch-deutsch
adb pair IP:PORT      # first time only
adb connect IP:PORT
./gradlew installRelease
```

The app shows up as **Deutsch**. The APK is signed with the debug key: fine for your own watch, not for publishing on the Play Store.

## Adding cards

Edit [`app/src/main/assets/cards.json`](app/src/main/assets/cards.json) and install again:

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

`article` is `"der"`, `"die"`, `"das"` or `null`. A new `category` creates a new group.

## Code

Kotlin and Jetpack Compose for Wear OS. Two files: [`MainActivity.kt`](app/src/main/java/app/watchdeutsch/MainActivity.kt) (screens) and [`Store.kt`](app/src/main/java/app/watchdeutsch/Store.kt) (cards and progress).

## License

MIT
