<div align="center">

[English](README.md) · [Русский](README.ru.md) · [Español](README.es.md) · **Deutsch** · [Français](README.fr.md) · [Português (Brasil)](README.pt-BR.md) · [Türkçe](README.tr.md)

<picture><source media="(prefers-color-scheme: dark)" srcset="assets/readme/dark/hero.png"><img src="assets/readme/light/hero.png" alt="Prosto, ein Browser für Android: deine Tabs immer im Blick. Einhändig, schnell, privat." width="100%"></picture>

# Prosto

**Ein kostenloser Open-Source-Browser für Android, der deine Tabs im Blick behält, mit Material-3-Oberfläche.**

<p align="center">
  <a href="https://github.com/Supscott/Prosto/releases/latest/download/prosto.apk"><picture><source media="(prefers-color-scheme: dark)" srcset="assets/readme/dark/download-apk.svg"><img src="assets/readme/light/download-apk.svg" alt="prosto.apk herunterladen" width="31%"></picture></a>
  <a href="https://apps.obtainium.imranr.dev/redirect?r=obtainium://add/https://github.com/Supscott/Prosto"><picture><source media="(prefers-color-scheme: dark)" srcset="assets/readme/dark/obtainium.svg"><img src="assets/readme/light/obtainium.svg" alt="Über Obtainium holen" width="31%"></picture></a>
  <a href="https://prostobrowser.com/de/testers"><picture><source media="(prefers-color-scheme: dark)" srcset="assets/readme/dark/google-play.svg"><img src="assets/readme/light/google-play.svg" alt="Am geschlossenen Test bei Google Play teilnehmen" width="31%"></picture></a>
  <br>
  <a href="https://prostobrowser.com/de"><picture><source media="(prefers-color-scheme: dark)" srcset="assets/readme/dark/website.svg"><img src="assets/readme/light/website.svg" alt="Website: prostobrowser.com" width="31%"></picture></a>
  <a href="https://ko-fi.com/jestk"><picture><source media="(prefers-color-scheme: dark)" srcset="assets/readme/dark/ko-fi.svg"><img src="assets/readme/light/ko-fi.svg" alt="Auf Ko-fi unterstützen" width="31%"></picture></a>
  <a href="https://github.com/Supscott/Prosto/issues"><picture><source media="(prefers-color-scheme: dark)" srcset="assets/readme/dark/report-issue.svg"><img src="assets/readme/light/report-issue.svg" alt="Problem melden" width="31%"></picture></a>
</p>

[![Release](https://img.shields.io/github/v/release/Supscott/Prosto?style=flat-square&color=0B57D0&label=Release)](https://github.com/Supscott/Prosto/releases)
[![License: GPL v3](https://img.shields.io/badge/License-GPL_v3-3B82F6.svg?style=flat-square)](https://www.gnu.org/licenses/gpl-3.0)
[![Android Min SDK](<https://img.shields.io/badge/Android-8.0%2B%20(API%2026)-34D399.svg?style=flat-square>)](https://developer.android.com/about/versions/oreo)
[![Material 3](https://img.shields.io/badge/Material-3-0B57D0.svg?style=flat-square&logo=materialdesign&logoColor=white)](https://m3.material.io)
[![Jetpack Compose](https://img.shields.io/badge/Jetpack%20Compose-BOM%202025.12-4285F4.svg?style=flat-square&logo=jetpackcompose&logoColor=white)](https://developer.android.com/jetpack/compose)
[![PRs Welcome](https://img.shields.io/badge/PRs-welcome-brightgreen.svg?style=flat-square)](CONTRIBUTING.md)

[Screenshots](#screenshots) · [Funktionen](#funktionen) · [Installation](#installation) · [Datenschutz](#datenschutz) · [Bekannte Einschränkungen](#bekannte-einschränkungen) · [Bauen](#aus-dem-quellcode-bauen) · [Mitmachen](#mitmachen)

<sub>Wenn dir Prosto nützt, hilft ein ⭐ anderen, es zu finden.</sub>

</div>

**Prosto ist für Menschen, die viele Tabs offen haben.** Das Dock am unteren Bildschirmrand zeigt sie alle, du wechselst mit einem Tipp oder Wisch, mit einer Hand. Werbung und Tracker blockiert eine richtige Engine mit den üblichen Filterlisten, und die App sendet keine Telemetrie. KI-Funktionen gibt es nicht.

❄️ **Das Neujahrs-Design ist bis zum 10. Januar aktiv.** Auf der Startseite und hinter dem Dock fällt Schnee, unter dem aktiven Tab hängt eine Girlande, und die anderen Tabs werden zu Christbaumschmuck. Tippe auf die Schneeflocke auf der Startseite, um es aus- oder wieder einzuschalten.

---

## Kurz und knapp

|                                |                                                                               |
| :----------------------------- | :---------------------------------------------------------------------------- |
| **Plattform**                  | Android 8.0+ (API 26), Smartphones                                            |
| **Engine**                     | Android System WebView                                                        |
| **Oberfläche**                 | Jetpack Compose, Material 3, helles und dunkles Design, Farbe je Arbeitsbereich oder aus dem Hintergrundbild |
| **Werbe- und Tracker-Blocker** | [adblock-rust](https://github.com/brave/adblock-rust) mit den Listen EasyList, EasyPrivacy, uBlock Origin und AdGuard, dazu Filter für 30 Sprachen |
| **Telemetrie**                 | Keine                                                                         |
| **KI**                         | Keine                                                                         |
| **Sprachen**                   | Englisch, Russisch, Spanisch, Deutsch, Französisch, Portugiesisch (Brasilien), Türkisch |
| **Preis und Lizenz**           | Kostenlos, GPL-3.0                                                            |

---

## Screenshots

<table>
  <tr>
    <td align="center" width="33%">
      <img src="assets/home-light.png" alt="Startseite im hellen Design: Schutzstatistik, Favoriten und das Tab-Dock" width="240" /><br/><sub>Helles Design</sub>
    </td>
    <td align="center" width="33%">
      <img src="assets/home-dark.png" alt="Startseite im dunklen Design: Schutzstatistik, Favoriten und das Tab-Dock" width="240" /><br/><sub>Dunkles Design</sub>
    </td>
    <td align="center" width="33%">
      <img src="assets/settings-dark.png" alt="Einstellungen: Schnellschalter-Kacheln und die Liste der Kategorien" width="240" /><br/><sub>Einstellungen</sub>
    </td>
  </tr>
</table>

---

## Funktionen

<table>
  <tr>
    <td valign="top" width="33%">
      <h4>Deine Tabs sind immer im Dock</h4>
      Tippe auf einen Tab zum Wechseln, wische das Dock nach oben für das Menü. Sortiere durch Ziehen mit Federphysik, oder ziehe einen Tab aus dem Dock nach oben, um ihn zu schließen, mit Rückgängig. Das Dock verschwindet beim Scrollen nach unten und kommt mit einem kurzen Wisch nach oben zurück.
    </td>
    <td valign="top" width="33%">
      <h4>Arbeitsbereiche trennen deine Kontexte</h4>
      Jeder Arbeitsbereich hat eigene Tabs, Favoriten und Verlauf, mit getrennten Cookies und Anmeldungen. Wähle je Bereich eine Farbe oder nimm die Farben deines Hintergrundbilds (Material You, Android 12+), und die ganze Oberfläche passt sich an. Ziehe das Dock hoch und lass los, um in einem Karussell zu wählen, wie bei den letzten Apps in Android.
    </td>
    <td valign="top" width="33%">
      <h4>Ordner öffnen sich an Ort und Stelle</h4>
      Fasse Tabs im Dock und in der Tab-Übersicht zu Ordnern zusammen. In der Übersicht öffnet sich ein Ordner direkt dort, nicht in einem Dialog. Sind drei oder mehr Tabs derselben Website offen, schlägt Prosto vor, sie zu gruppieren.
    </td>
  </tr>
  <tr>
    <td align="center">
      <a href="assets/dock.gif"><img src="assets/dock.gif" alt="Tabs im Dock wechseln, sortieren und schließen" width="240" /></a>
    </td>
    <td align="center">
      <a href="assets/workspaces.gif"><img src="assets/workspaces.gif" alt="Das Dock hochziehen und loslassen, um im Karussell einen Arbeitsbereich zu wählen" width="240" /></a>
    </td>
    <td align="center">
      <a href="assets/folders.gif"><img src="assets/folders.gif" alt="Einen Ordner in der Tab-Übersicht öffnen und schließen" width="240" /></a>
    </td>
  </tr>
</table>

### Mehr

<p align="center">
  <picture><source media="(prefers-color-scheme: dark)" srcset="assets/readme/dark/dock-layouts.png"><img src="assets/readme/light/dock-layouts.png" alt="Dein Dock dort, wo der Daumen ist: die vier Dock-Layouts, mit Adresse im Tab, oben, mit Dock oben und mit Adresse unten" width="100%"></picture>
  <br><br>
  <picture><source media="(prefers-color-scheme: dark)" srcset="assets/readme/dark/mini-player.png"><img src="assets/readme/light/mini-player.png" alt="Mini-Player im Tab-Menü: lange auf einen Tab mit Ton drücken für Wiedergabe, Pause und Titelwechsel" width="100%"></picture>
  <br><br>
  <picture><source media="(prefers-color-scheme: dark)" srcset="assets/readme/dark/user-scripts.png"><img src="assets/readme/light/user-scripts.png" alt="Eigene Skripte: in den Einstellungen ein Benutzerskript eintippen oder aus einer Datei laden und festlegen, wo es läuft" width="100%"></picture>
</p>

### Außerdem

- **Startseite:** ein Suchfeld unter deinen Favoriten und bis zu acht häufig besuchte Websites. Jeder Arbeitsbereich kann bis zu 10 Hintergrundbilder bekommen, die neue Tabs der Reihe nach verwenden. Ein fertiger Download und ein App-Update erscheinen dort als Karten. Höchstens einmal am Tag kann eine Karte auf eine Funktion hinweisen, die du noch nicht ausprobiert hast; die Tipps lassen sich auf der Karte oder in den Einstellungen abschalten.
- **Tab-Menü:** drücke lange auf einen Tab, um ihn in der oberen Zeile zu schließen oder neu zu laden, den Link zu kopieren oder zu teilen, Text auf der Seite zu suchen, ihn zu den Favoriten oder zum Startbildschirm hinzuzufügen, im Hintergrund einzufrieren, die Website-Einstellungen zu ändern, ihn in einen Ordner zu legen, in einen anderen Arbeitsbereich zu verschieben oder stummzuschalten. Spielt ein Tab Ton ab, erscheint im Dock neben „+“ eine Taste: sie öffnet einen Mini-Player mit Wiedergabe, Pause, Titeltasten und Suchleiste.
- **Kamera, Mikrofon und Standort:** Prosto fragt, bevor eine Website sie nutzen darf. Einmal oder immer erlauben oder blockieren, und den Zugriff in den Einstellungen wieder entziehen.
- **Verlauf:** über das Dock-Menü, nach Tag oder nach Website. Jeder Arbeitsbereich führt seinen eigenen.
- **Zertifikatsfehler:** eine Seite mit ungültigem Zertifikat wird nicht geöffnet. Prosto sagt, warum es abgelehnt wurde und wer es ausgestellt hat, bietet den Weg zurück und kann in einem anderen Netz neu laden oder dich zur Einstellung „Privates DNS“ von Android führen.
- **Abstürze:** stürzt der Prozess einer Seite ab, läuft der Browser weiter. Passiert es immer wieder, ersetzt ein Hinweisbildschirm das endlose Neuladen.
- **Passkeys:** melde dich mit Passkeys über den Passwortmanager deines Handys an. Manche Manager wollen dem Browser erst vertrauen (Bitwarden zum Beispiel). Der Google Passwortmanager akzeptiert Prosto noch nicht.
- **Inkognito-Tabs:** drücke lange auf „+“ und wähle einen Inkognito-Tab. Er läuft in einem eigenen Profil, hält Cookies und Speicher getrennt, speichert keinen Verlauf, verhindert Screenshots und wird beim Schließen gelöscht. Ein violettes Dock und eine Maske zeigen, dass du darin bist.
- **Frischer Start:** kommst du nach 30 Minuten zurück, wartet ein neuer Tab, mit einem Hinweis, der dich zum letzten zurückbringt.
- **Sofortiges Laden:** eine vorgewärmte Engine und Vorverbindungen starten Seiten sofort. Der Tab-Verlauf wird wiederhergestellt, ein Vor-/Zurück-Cache macht Zurück verzögerungsfrei, und das vorige Bild bleibt stehen, bis die neue Seite gezeichnet ist, ohne weißes Aufblitzen.
- **Suche:** wische in der Adressleiste zwischen Suchmaschinen oder wechsle beim Tippen mit einem Präfix (`g <Suche>`, `d <Suche>`, `k <Suche>`). Die Vervollständigung kommt aus deinem Verlauf, mit Sprung zum Tab, der die Seite schon offen hat. Wenn du es einschaltest, liefert auch deine Suchmaschine Vorschläge. Eigene Anbieter lassen sich mit URL-Vorlagen hinzufügen.
- **Werbe- und Tracker-Blocker:** Anfragen filtert [adblock-rust](https://github.com/brave/adblock-rust), die Engine hinter Brave, fest in die App eingebaut. Genutzt werden EasyList, EasyPrivacy, die Filter von uBlock Origin sowie die Mobil- und Tracking-Listen von AdGuard, im Hintergrund aktualisiert. Filter für Websites in 30 weiteren Sprachen, etwa RU AdList und EasyList Germany, werden passend zur Sprache deines Handys geladen oder in den Einstellungen gewählt. Du kannst eine eigene Filterliste über ihre Adresse hinzufügen.
- **Kosmetische Filter und Scriptlets:** Werbeflächen werden ohne Layoutsprünge ausgeblendet, und Scriptlets von uBlock Origin laufen auf den Websites, die sie brauchen.
- **Pop-ups, Cookie-Banner, Ausnahmen:** Pop-ups und Popunder werden blockiert, „Für diese Website erlauben“ ist einen Tipp entfernt. Cookie-Banner werden geschlossen, indem Tracking-Cookies abgelehnt werden (abschaltbar). Jeder Arbeitsbereich hat eine eigene Ausnahmeliste, und die Startseite zeigt live, was blockiert wurde.
- **Websites funktionieren weiter:** Anmeldungen und Sicherheitsprüfungen von Cloudflare werden weder vom Blocker noch von eingefügten Skripten angerührt.
- **Video:** öffne YouTube-Videos im Clean YouTube Player, ohne Ablenkung und Werbung. Ton und Video laufen bei ausgeschaltetem Bildschirm weiter; die Hintergrundwiedergabe lässt sich in den Einstellungen abschalten. Vollbildvideos laufen beim Verlassen der App als Bild-im-Bild weiter und drehen sich selbst ins Querformat.
- **In App öffnen:** Links, für die es eine App gibt (Telegram, Instagram und andere), bieten an, sie zu öffnen. Das Angebot lässt sich je Website abschalten.
- **Verknüpfungen und Links aus Apps:** eine Verknüpfung auf dem Startbildschirm oder ein Link aus einer App, die einen eingebetteten Tab anfordert, öffnet sich ohne Dock.
- **Downloads:** ein von einer Seite gestarteter Download wartet auf deine Bestätigung. Pausieren, fortsetzen, abbrechen. Unterbrochene Übertragungen werden per HTTP `Range` fortgesetzt. Die Liste lässt sich durchsuchen und sortieren, der Zielordner wählen. Prosto fragt, bevor eine vorhandene Datei erneut geladen wird, und meldet Fehlschläge in der App.
- **Dock-Layouts:** wähle, ob das Dock unten oder oben sitzt, mit Adressleiste darin oder nur als Reihe von Kreisen. Schalter in den Einstellungen blenden Suchtaste, Schließen-Kreuz und Adresse ein oder aus. Du kannst auch eine Taste für die Tab-Übersicht hinzufügen und die Tab-Vorschauen einschalten: Seitenkarten über den Tabs, solange das Dock-Menü offen ist.
- **Schalter je Tab und Arbeitsbereich:** JavaScript und den Desktop-User-Agent für einen Tab oder einen ganzen Arbeitsbereich ein- und ausschalten.
- **Material-3-Design:** helles, dunkles oder System-Design, die Oberfläche übernimmt die Farbe des aktuellen Arbeitsbereichs. Ab Android 12 kann das die Farbe deines Hintergrundbilds sein (Material You); eine neue Installation beginnt damit.
- **Benutzerskripte:** füge unter Einstellungen → Erweitert eigene Skripte hinzu, eingetippt oder aus einer `.js`- oder `.txt`-Datei. Dafür braucht es ein aktuelles Android System WebView. Auf Anmeldeseiten und auf Seiten mit einem sichtbaren Passwort- oder Kartenfeld laufen sie nicht.
- **Websitedaten und Textgröße:** lösche in den Einstellungen Cookies, Websitedaten und Cache eines Arbeitsbereichs, und stelle die Textgröße der Seiten per Regler ein.
- **Export und Import:** speichere Arbeitsbereiche, Ordner, Tabs, Favoriten, Verlauf, Einstellungen und Skripte unter Einstellungen → Erweitert in einer Datei und spiele sie nach einer Neuinstallation oder auf einem anderen Handy wieder ein. Ohne Konto, ohne Server. Die Datei ist nicht verschlüsselt und enthält weder Inkognito-Tabs noch Anmeldungen.
- **Einstellungen und Tour:** die Einstellungen sind in Kategorien mit eigenen Bildschirmen gegliedert, dazu Schnellschalter für das Meistgenutzte. In der Kategorie Hinweise gibt es einen Schalter je Hinweis und einen für alle. Eine kurze Tour im Story-Format zeigt die Gesten; starte sie über die Karte auf der Startseite oder unter Einstellungen → Über Prosto.

---

## Installation

| Quelle         | Link                                                                                  | Hinweise                                                                                                                                   |
| -------------- | ------------------------------------------------------------------------------------- | ------------------------------------------------------------------------------------------------------------------------------------------ |
| GitHub-Release | [prosto.apk](https://github.com/Supscott/Prosto/releases/latest/download/prosto.apk)  | Android 8.0+ (API 26+). Alle Versionen und Prüfsummen stehen auf der [Release-Seite](https://github.com/Supscott/Prosto/releases).         |
| Obtainium      | [Zu Obtainium hinzufügen](https://apps.obtainium.imranr.dev/redirect?r=obtainium://add/https://github.com/Supscott/Prosto) | Installiert Prosto und seine Updates aus den GitHub-Releases.                                                                              |
| Google Play    | Geschlossener Test, [unten beitreten](#am-geschlossenen-test-teilnehmen)              | Noch nicht öffentlich.                                                                                                                     |
| Quellcode      | [Aus dem Quellcode bauen](#aus-dem-quellcode-bauen)                                   | Rust wird nicht benötigt.                                                                                                                  |

### Am geschlossenen Test teilnehmen

Prosto ist bei Google Play in einem geschlossenen Test, und Google verlangt 12 Tester über 14 Tage, bevor die App öffentlich werden kann. Jeder mit Android 8.0+ kann selbst beitreten:

1. Tritt der [Gruppe prostotesters](https://groups.google.com/g/prostotesters) bei.
2. Tippe auf **Tester werden** auf der [Teilnahmeseite](https://play.google.com/apps/testing/com.jestk.browser).
3. Installiere Prosto aus Google Play und bleib 14 Tage im Test.

Nutze in allen drei Schritten dasselbe Google-Konto: das, mit dem du auf deinem Handy in Play angemeldet bist.

Dieselben Schritte auf einer Seite zum Teilen: [prostobrowser.com/de/testers](https://prostobrowser.com/de/testers).

---

## Datenschutz

Prosto hat keine Analyse, keine Telemetrie und keine KI-Funktionen: die Seiten, die du liest, gehen an keinen KI-Dienst. Tabs, Verlauf, Favoriten und Einstellungen bleiben auf deinem Handy. Diese Netzwerkanfragen stellt Prosto zusätzlich zum Laden der Seiten, die du öffnest:

| Was            | Wohin                                                                                                                                                     | Wann                                                                                                                                                                                                                                              |
| -------------- | --------------------------------------------------------------------------------------------------------------------------------------------------------- | ------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------- |
| Filterlisten   | An die Herausgeber: `easylist.to`, `ublockorigin.github.io`, `filters.adtidy.org` (AdGuard), `secure.fanboy.co.nz`, `easylist-downloads.adblockplus.org`; für manche Sprachen auch `raw.githubusercontent.com`, `cdn.jsdelivr.net`, `ubo-et.lepik.io`, `www.void.gr`; und an die Adresse jeder Liste, die du hinzufügst | Etwa einmal am Tag in Netzen ohne Volumenbegrenzung, in jedem Netz für Listen, die 4 Tage nicht geprüft wurden, oder wenn du die Aktualisierung anstößt. Die Listen stecken auch im APK. |
| Website-Symbole | An die Website selbst (`/apple-touch-icon.png`, dann `/favicon.ico`)                                                                                     | Wenn eine Seite kein eigenes Symbol liefert, etwa bei einem länger nicht geöffneten Favoriten. Die Anfrage enthält keine Cookies. Google wird nicht kontaktiert: die Symbole der Standardsuchmaschinen liegen in der App, und eine Website ohne Symbol bekommt einen Buchstaben. Lokale Adressen (`localhost`, `192.168.x.x` und ähnliche) werden übersprungen. |
| Suchvorschläge | Die gewählte Suchmaschine (`suggestqueries.google.com`, `duckduckgo.com`, `search.brave.com`, `kagisuggest.com`, `ac.ecosia.org`, `www.startpage.com`) | Nur wenn du sie einschaltest: Deine Eingabe auf der Suchseite wird während des Tippens gesendet. Nie aus Inkognito-Tabs, nie bei Adressen, ohne Cookies. Selbst hinzugefügte Suchmaschinen erhalten nichts. |

Außerdem gut zu wissen:

- Prosto fragt die Liste der installierten Apps nur ab, um eine zu finden, die einen Link öffnen kann („In App öffnen“).
- Unverschlüsselte HTTP-Seiten sind erlaubt. Prosto warnt, wenn eine Verbindung nicht verschlüsselt ist.
- Inkognito-Tabs speichern keinen Verlauf und werden beim Schließen gelöscht. Die besuchten Websites sehen deine Verbindung trotzdem, wie in jedem Browser.

---

## Bekannte Einschränkungen

- **Die Engine ist Android WebView, kein eigenes Chromium.** Kompatibilität und Tempo folgen der WebView-Version deines Handys. Halte Android System WebView aktuell.
- **Keine Erweiterungen.** Der Werbeblocker ist eingebaut, mit den üblichen Listen, und du kannst eigene Benutzerskripte hinzufügen. Add-ons sind [geplant](#geplant).
- **Keine Synchronisierung.** Tabs, Favoriten und Einstellungen leben auf einem Handy. Eine Synchronisierung zwischen Geräten ist [geplant](#geplant).
- **Nur Android 8.0 (API 26) und neuer.** Keine Version für iOS oder den Desktop.
- **Bei Google Play vorerst ein geschlossener Test.** [Mach mit](#am-geschlossenen-test-teilnehmen) oder installiere das APK von GitHub. Die App sucht nicht selbst nach Updates: nutze Obtainium oder lade das neue APK aus den GitHub-Releases.
- **Das APK unterstützt drei ABIs:** `arm64-v8a`, `armeabi-v7a` und `x86_64`. 32-Bit-`x86`-Geräte und -Emulatoren werden nicht unterstützt.
- **Das Blockieren ist nicht perfekt.** Ein Filter kann eine Website stören oder Werbung durchlassen. Nutze „Für diese Website erlauben“, wenn eine Seite nicht funktioniert.
- **Prosto steht bei Version 0.x.** Zwischen Releases ändert sich noch einiges.

---

## Aus dem Quellcode bauen

Du brauchst:

- **JDK:** JDK 23, auf diese Version ist der Gradle-Daemon festgelegt (der Code zielt auf Java 17)
- **Android SDK:** Compile SDK 36, Min SDK 26
- **Gradle:** der Wrapper liegt bei
- **Rust:** nicht nötig. Die native Blocker-Bibliothek liegt fertig gebaut für `arm64-v8a`, `armeabi-v7a` und `x86_64` bei; zum Neubauen siehe [`native/adblock-jni/README.md`](native/adblock-jni/README.md).

```bash
# Debug-APK bauen
./gradlew assembleDebug

# Optimiertes Release-APK bauen (mit R8-Minifizierung)
./gradlew assembleRelease

# Unit- und Robolectric-Tests ausführen
./gradlew :app:testDebugUnitTest

# Architektur-Invarianten prüfen (reine Domäne, unauffällige Skripte, Dateigröße)
python3 tools/check_invariants.py
```

### Technik

Prosto folgt den Prinzipien der Clean Architecture mit Jetpack Compose.

| Schicht          | Wahl                                                                                                                                         |
| ---------------- | -------------------------------------------------------------------------------------------------------------------------------------------- |
| UI               | Jetpack Compose mit Material 3 (BOM `2025.12.00`)                                                                                            |
| Engine           | Android WebView (AndroidX WebKit) mit vorgewärmtem WebView-Pool, getrennten Profilen je Arbeitsbereich und für Inkognito und Nested Scrolling |
| Inhaltsblocker   | [adblock-rust](https://crates.io/crates/adblock) `0.13.9` über eine JNI-Brücke (`native/adblock-jni`)                                        |
| Datenbank        | AndroidX Room 2.6                                                                                                                            |
| Netzwerk         | OkHttp 4.12 und Coil 2.7                                                                                                                     |
| Nebenläufigkeit  | Kotlin Coroutines und `StateFlow`                                                                                                            |
| Domäne           | Die Schicht `domain/` ist reines Kotlin ohne Abhängigkeiten vom Android-Framework                                                            |

---

## Geplant

- [ ] **Intelligentes Gruppieren von Tabs** _(teilweise fertig)_: Prosto schlägt schon einen Ordner für Tabs einer Website vor; als Nächstes kommt das automatische Gruppieren nach Thema.
- [ ] **Synchronisierung zwischen Geräten:** sichere Cloud-Synchronisierung für offene Tabs, Favoriten und Einstellungen.
- [ ] **Plugins und Mods:** Add-ons der Community auf Basis der Benutzerskripte.

---

## Mitmachen

Fehlermeldungen, Ideen und Pull Requests sind willkommen. Kein GitHub-Konto? [Schreib über die Website](https://prostobrowser.com/de/feedback). Sieh dir die vorhandenen [Issues](https://github.com/Supscott/Prosto/issues) an oder eröffne ein neues. [CONTRIBUTING.md](CONTRIBUTING.md) beschreibt die Entwicklungsumgebung, Tests, den Commit-Stil und das Melden von Fehlern. Sicherheitsprobleme meldest du nach [SECURITY.md](SECURITY.md) statt in einem öffentlichen Issue.

---

## Lizenz

Prosto Browser steht unter der [GNU General Public License v3.0 (GPL-3.0)](LICENSE).

Die native Blocker-Bibliothek (`native/adblock-jni`) bindet [adblock-rust](https://crates.io/crates/adblock/0.13.9) (Brave Software) statisch ein, lizenziert unter der [Mozilla Public License 2.0](LICENSES/MPL-2.0.txt). Der genaue Quellcode ist das Release `adblock 0.13.9` auf crates.io. Die mitgelieferten Filterlisten und ihre Lizenzen stehen in [`LICENSES/filter-lists.md`](LICENSES/filter-lists.md).
