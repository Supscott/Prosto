<div align="center">

[English](README.md) · [Русский](README.ru.md) · [Español](README.es.md) · [Deutsch](README.de.md) · **Français** · [Português (Brasil)](README.pt-BR.md) · [Türkçe](README.tr.md)

<picture><source media="(prefers-color-scheme: dark)" srcset="assets/readme/dark/hero.png"><img src="assets/readme/light/hero.png" alt="Prosto, un navigateur pour Android : vos onglets toujours sous les yeux. D’une main, rapide, privé." width="100%"></picture>

# Prosto

**Un navigateur Android gratuit et open source qui garde vos onglets sous les yeux, avec une interface Material 3.**

<p align="center">
  <a href="https://github.com/Supscott/Prosto/releases/latest/download/prosto.apk"><picture><source media="(prefers-color-scheme: dark)" srcset="assets/readme/dark/download-apk.svg"><img src="assets/readme/light/download-apk.svg" alt="Télécharger prosto.apk" width="31%"></picture></a>
  <a href="https://apps.obtainium.imranr.dev/redirect?r=obtainium://add/https://github.com/Supscott/Prosto"><picture><source media="(prefers-color-scheme: dark)" srcset="assets/readme/dark/obtainium.svg"><img src="assets/readme/light/obtainium.svg" alt="Disponible sur Obtainium" width="31%"></picture></a>
  <a href="https://prostobrowser.com/fr/testers"><picture><source media="(prefers-color-scheme: dark)" srcset="assets/readme/dark/google-play.svg"><img src="assets/readme/light/google-play.svg" alt="Rejoindre le test fermé sur Google Play" width="31%"></picture></a>
  <br>
  <a href="https://prostobrowser.com/fr"><picture><source media="(prefers-color-scheme: dark)" srcset="assets/readme/dark/website.svg"><img src="assets/readme/light/website.svg" alt="Site web : prostobrowser.com" width="31%"></picture></a>
  <a href="https://ko-fi.com/jestk"><picture><source media="(prefers-color-scheme: dark)" srcset="assets/readme/dark/ko-fi.svg"><img src="assets/readme/light/ko-fi.svg" alt="Soutenir sur Ko-fi" width="31%"></picture></a>
  <a href="https://github.com/Supscott/Prosto/issues"><picture><source media="(prefers-color-scheme: dark)" srcset="assets/readme/dark/report-issue.svg"><img src="assets/readme/light/report-issue.svg" alt="Signaler un problème" width="31%"></picture></a>
</p>

[![Release](https://img.shields.io/github/v/release/Supscott/Prosto?style=flat-square&color=0B57D0&label=Release)](https://github.com/Supscott/Prosto/releases)
[![License: GPL v3](https://img.shields.io/badge/License-GPL_v3-3B82F6.svg?style=flat-square)](https://www.gnu.org/licenses/gpl-3.0)
[![Android Min SDK](<https://img.shields.io/badge/Android-8.0%2B%20(API%2026)-34D399.svg?style=flat-square>)](https://developer.android.com/about/versions/oreo)
[![Material 3](https://img.shields.io/badge/Material-3-0B57D0.svg?style=flat-square&logo=materialdesign&logoColor=white)](https://m3.material.io)
[![Jetpack Compose](https://img.shields.io/badge/Jetpack%20Compose-BOM%202025.12-4285F4.svg?style=flat-square&logo=jetpackcompose&logoColor=white)](https://developer.android.com/jetpack/compose)
[![PRs Welcome](https://img.shields.io/badge/PRs-welcome-brightgreen.svg?style=flat-square)](CONTRIBUTING.md)

[Captures d’écran](#captures-décran) · [Fonctionnalités](#fonctionnalités) · [Installation](#installation) · [Confidentialité](#confidentialité) · [Limites connues](#limites-connues) · [Compiler](#compiler-depuis-les-sources) · [Contribuer](#contribuer)

<sub>Si Prosto vous est utile, une ⭐ aide d’autres personnes à le trouver.</sub>

</div>

**Prosto s’adresse à celles et ceux qui gardent beaucoup d’onglets ouverts.** Le dock en bas de l’écran les montre tous : vous changez d’onglet d’un toucher ou d’un balayage, d’une seule main. Publicités et traqueurs sont bloqués par un vrai moteur avec des listes de filtres reconnues, et l’application n’envoie aucune télémétrie. Elle n’a aucune fonction d’IA.

❄️ **Le thème du Nouvel An est actif jusqu’au 10 janvier.** Il neige sur la page d’accueil et derrière le dock, une guirlande pend sous l’onglet actif et les autres onglets deviennent des boules de Noël. Touchez le flocon sur la page d’accueil pour le désactiver ou le réactiver.

---

## En bref

|                                       |                                                                               |
| :------------------------------------ | :---------------------------------------------------------------------------- |
| **Plateforme**                        | Android 8.0+ (API 26), téléphones                                             |
| **Moteur**                            | Android System WebView                                                        |
| **Interface**                         | Jetpack Compose, Material 3, thèmes clair et sombre, couleur par espace de travail ou tirée du fond d’écran |
| **Blocage des publicités et traqueurs** | [adblock-rust](https://github.com/brave/adblock-rust) avec les listes EasyList, EasyPrivacy, uBlock Origin et AdGuard, plus des filtres pour 30 langues |
| **Télémétrie**                        | Aucune                                                                        |
| **IA**                                | Aucune                                                                        |
| **Langues**                           | Anglais, russe, espagnol, allemand, français, portugais (Brésil), turc        |
| **Prix et licence**                   | Gratuit, GPL-3.0                                                              |

---

## Captures d’écran

<table>
  <tr>
    <td align="center" width="33%">
      <img src="assets/home-light.png" alt="Page d’accueil en thème clair : statistiques de protection, favoris et dock des onglets" width="240" /><br/><sub>Thème clair</sub>
    </td>
    <td align="center" width="33%">
      <img src="assets/home-dark.png" alt="Page d’accueil en thème sombre : statistiques de protection, favoris et dock des onglets" width="240" /><br/><sub>Thème sombre</sub>
    </td>
    <td align="center" width="33%">
      <img src="assets/settings-dark.png" alt="Paramètres : tuiles de réglages rapides et liste des catégories" width="240" /><br/><sub>Paramètres</sub>
    </td>
  </tr>
</table>

---

## Fonctionnalités

<table>
  <tr>
    <td valign="top" width="33%">
      <h4>Vos onglets restent sur le dock</h4>
      Touchez un onglet pour l’ouvrir, balayez le dock vers le haut pour le menu. Réorganisez par glisser-déposer avec une physique de ressort, ou tirez un onglet hors du dock pour le fermer, avec annulation. Le dock se cache quand vous faites défiler vers le bas et revient d’un petit geste vers le haut.
    </td>
    <td valign="top" width="33%">
      <h4>Les espaces de travail séparent vos contextes</h4>
      Chaque espace a ses onglets, ses favoris et son historique, avec des cookies et des connexions isolés. Choisissez une couleur par espace, ou celles de votre fond d’écran (Material You, Android 12+), et toute l’interface s’accorde. Tirez le dock vers le haut et relâchez pour en choisir un dans un carrousel, comme les applications récentes d’Android.
    </td>
    <td valign="top" width="33%">
      <h4>Les dossiers s’ouvrent sur place</h4>
      Regroupez les onglets en dossiers dans le dock et dans la grille. Dans la grille, un dossier s’ouvre à cet endroit, sans boîte de dialogue. Dès que trois onglets ou plus viennent du même site, Prosto propose de les regrouper.
    </td>
  </tr>
  <tr>
    <td align="center">
      <a href="assets/dock.gif"><img src="assets/dock.gif" alt="Changer, réorganiser et fermer des onglets dans le dock" width="240" /></a>
    </td>
    <td align="center">
      <a href="assets/workspaces.gif"><img src="assets/workspaces.gif" alt="Tirer le dock vers le haut et relâcher pour choisir un espace dans le carrousel" width="240" /></a>
    </td>
    <td align="center">
      <a href="assets/folders.gif"><img src="assets/folders.gif" alt="Ouvrir et fermer un dossier dans la grille des onglets" width="240" /></a>
    </td>
  </tr>
</table>

### En plus

<p align="center">
  <picture><source media="(prefers-color-scheme: dark)" srcset="assets/readme/dark/dock-layouts.png"><img src="assets/readme/light/dock-layouts.png" alt="Votre dock là où se trouve le pouce : les quatre dispositions, avec l’adresse dans l’onglet, en haut, avec le dock en haut et avec l’adresse en bas" width="100%"></picture>
  <br><br>
  <picture><source media="(prefers-color-scheme: dark)" srcset="assets/readme/dark/mini-player.png"><img src="assets/readme/light/mini-player.png" alt="Mini-lecteur dans le menu de l’onglet : un appui long sur un onglet sonore donne lecture, pause et changement de piste" width="100%"></picture>
  <br><br>
  <picture><source media="(prefers-color-scheme: dark)" srcset="assets/readme/dark/user-scripts.png"><img src="assets/readme/light/user-scripts.png" alt="Vos propres scripts : ajoutez un script utilisateur dans les Paramètres, saisi ou depuis un fichier, et choisissez où il s’exécute" width="100%"></picture>
</p>

### Et aussi

- **Page d’accueil :** un champ de recherche sous vos favoris et jusqu’à huit sites souvent visités. Donnez à chaque espace jusqu’à 10 fonds d’écran, que les nouveaux onglets utilisent à tour de rôle. Un téléchargement terminé et une mise à jour de l’application y apparaissent sous forme de cartes. Au plus une fois par jour, une carte peut signaler une fonction que vous n’avez pas encore essayée ; ces astuces se désactivent sur la carte ou dans les réglages.
- **Menu de l’onglet :** un appui long sur un onglet permet de le fermer ou de le recharger depuis la rangée du haut, de copier ou partager son lien, de chercher dans la page, de l’ajouter aux favoris ou à l’écran d’accueil du téléphone, de le geler en arrière-plan, de modifier les réglages du site, de le ranger dans un dossier, de le déplacer vers un autre espace ou de couper le son. Quand un onglet émet du son, un bouton apparaît à côté de « + » sur le dock : il ouvre un mini-lecteur avec lecture, pause, changement de piste et barre de progression.
- **Caméra, micro et position :** Prosto demande avant qu’un site puisse les utiliser. Autorisez une fois, toujours, ou bloquez, et retirez l’accès dans les Paramètres.
- **Historique :** ouvrez-le depuis le menu du dock, par jour ou par site. Chaque espace a le sien.
- **Erreurs de certificat :** une page au certificat non valide ne s’ouvre pas. Prosto explique pourquoi il a été refusé et qui l’a émis, propose de revenir en arrière, et peut recharger sur un autre réseau ou vous mener au réglage DNS privé d’Android.
- **Plantages :** si le processus d’une page plante, le navigateur reste debout. S’il plante encore et encore, un écran remplace le rechargement sans fin.
- **Clés d’accès :** connectez-vous avec des passkeys via le gestionnaire de votre téléphone. Certains demandent d’abord de faire confiance au navigateur (Bitwarden, par exemple). Le gestionnaire de mots de passe de Google n’accepte pas encore Prosto.
- **Onglets de navigation privée :** appui long sur « + », puis choisissez un onglet privé. Il tourne dans un profil à part, garde ses cookies et ses données séparés, n’enregistre aucun historique, bloque les captures d’écran et est effacé à la fermeture. Un dock violet et un masque indiquent que vous y êtes.
- **Nouveau départ :** au retour après 30 minutes d’absence, un nouvel onglet vous attend, avec une pastille qui vous ramène au dernier.
- **Chargement instantané :** un moteur préchauffé et la préconnexion démarrent les pages tout de suite. L’historique de l’onglet est restauré, un cache avant/arrière rend le retour immédiat, et l’image précédente reste à l’écran jusqu’à ce que la nouvelle page soit dessinée, sans flash blanc.
- **Recherche :** balayez entre les moteurs dans la barre d’adresse, ou changez en tapant un préfixe (`g <requête>`, `d <requête>`, `k <requête>`). La saisie semi-automatique vient de votre historique, avec un raccourci vers l’onglet où la page est déjà ouverte. Si vous les activez, votre moteur ajoute ses suggestions. Ajoutez vos propres moteurs avec des modèles d’URL.
- **Blocage des publicités et traqueurs :** les requêtes sont filtrées par [adblock-rust](https://github.com/brave/adblock-rust), le moteur de Brave, compilé dans l’application. Il utilise EasyList, EasyPrivacy, les filtres d’uBlock Origin et les listes mobile et antipistage d’AdGuard, mises à jour en arrière-plan. Les filtres pour les sites dans 30 autres langues, comme RU AdList et EasyList Germany, sont téléchargés selon la langue du téléphone ou choisis dans les Paramètres. Vous pouvez ajouter votre propre liste de filtres par son adresse.
- **Filtrage cosmétique et scriptlets :** les emplacements publicitaires sont masqués sans saut de mise en page, et les scriptlets d’uBlock Origin s’exécutent sur les sites qui en ont besoin.
- **Fenêtres intempestives, bandeaux cookies, exceptions :** popups et popunders sont bloqués, avec « Autoriser pour ce site » à portée de doigt. Les bandeaux cookies sont fermés en refusant les cookies de pistage (désactivable). Chaque espace a sa liste de sites autorisés, et la page d’accueil affiche en direct ce qui a été bloqué.
- **Les sites continuent de fonctionner :** ni le blocage ni les scripts injectés ne touchent aux connexions ou aux vérifications de sécurité de Cloudflare.
- **Vidéo :** ouvrez les vidéos YouTube dans le lecteur épuré, sans distraction ni publicité. Le son et la vidéo continuent écran éteint ; la lecture en arrière-plan peut être désactivée dans les Paramètres. La vidéo plein écran passe en image dans l’image quand vous quittez l’application et bascule seule en paysage.
- **Ouvrir dans l’application :** les liens qui ont une application (Telegram, Instagram et autres) proposent de l’ouvrir. La proposition se désactive site par site.
- **Raccourcis et liens d’applications :** un raccourci de l’écran d’accueil, ou un lien d’une application qui demande un onglet intégré, s’ouvre sans le dock.
- **Téléchargements :** un téléchargement lancé par une page attend votre accord. Pause, reprise, annulation. Les transferts interrompus reprennent grâce à HTTP `Range`. Cherchez et triez la liste, choisissez le dossier de destination. Prosto demande avant de retélécharger un fichier déjà présent, et un échec est signalé dans l’application.
- **Dispositions du dock :** placez le dock en bas ou en haut de l’écran, avec la barre d’adresse dedans ou une simple rangée de cercles. Des interrupteurs dans les Paramètres affichent ou masquent le bouton de recherche, la croix de fermeture et l’adresse. Vous pouvez aussi ajouter un bouton pour la vue d’ensemble des onglets et activer les aperçus : des cartes des pages au-dessus des onglets tant que le menu du dock est ouvert.
- **Réglages par onglet et par espace :** activez ou coupez JavaScript et le User-Agent de bureau pour un onglet ou pour tout un espace.
- **Design Material 3 :** thème clair, sombre ou système, et l’interface prend la couleur de l’espace courant. À partir d’Android 12, ce peut être celle de votre fond d’écran (Material You) ; une nouvelle installation commence ainsi.
- **Scripts utilisateur :** ajoutez vos scripts dans Paramètres → Avancé, saisis ou depuis un fichier `.js` ou `.txt`. Ils demandent un Android System WebView récent. Ils ne s’exécutent pas sur les sites de connexion ni sur les pages qui affichent un champ de mot de passe ou de carte.
- **Données des sites et taille du texte :** effacez cookies, données et cache d’un espace dans les Paramètres, et réglez la taille du texte des pages avec un curseur.
- **Export et import :** enregistrez espaces, dossiers, onglets, favoris, historique, réglages et scripts dans un seul fichier depuis Paramètres → Avancé, et retrouvez-les après une réinstallation ou sur un autre téléphone. Sans compte ni serveur. Le fichier n’est pas chiffré et ne contient ni les onglets privés ni les connexions.
- **Paramètres et visite guidée :** les réglages sont rangés par catégories avec leurs propres écrans, plus des tuiles pour ceux que vous utilisez le plus. La catégorie Astuces a un interrupteur par astuce et un général. Une courte visite au format stories montre les gestes ; lancez-la depuis la carte de l’accueil ou dans Paramètres → À propos de Prosto.

---

## Installation

| Source          | Lien                                                                                  | Remarques                                                                                                                                       |
| --------------- | ------------------------------------------------------------------------------------- | ----------------------------------------------------------------------------------------------------------------------------------------------- |
| Version GitHub  | [prosto.apk](https://github.com/Supscott/Prosto/releases/latest/download/prosto.apk)  | Android 8.0+ (API 26+). Toutes les versions et sommes de contrôle sont sur la [page des versions](https://github.com/Supscott/Prosto/releases). |
| Obtainium       | [Ajouter à Obtainium](https://apps.obtainium.imranr.dev/redirect?r=obtainium://add/https://github.com/Supscott/Prosto) | Installe Prosto et ses mises à jour depuis les versions GitHub.                                                                                 |
| Google Play     | Test fermé, [rejoignez-le ci-dessous](#rejoindre-le-test-fermé)                       | Pas encore publique.                                                                                                                            |
| Code source     | [Compiler depuis les sources](#compiler-depuis-les-sources)                           | Rust n’est pas nécessaire.                                                                                                                      |

### Rejoindre le test fermé

Prosto est en test fermé sur Google Play, et Google exige 12 testeurs pendant 14 jours avant qu’il puisse devenir public. Toute personne sous Android 8.0+ peut rejoindre seule :

1. Rejoignez le [groupe prostotesters](https://groups.google.com/g/prostotesters).
2. Touchez **Devenir testeur** sur la [page d’inscription](https://play.google.com/apps/testing/com.jestk.browser).
3. Installez Prosto depuis Google Play et restez inscrit pendant 14 jours.

Utilisez le même compte Google aux trois étapes : celui qui est connecté à Play sur votre téléphone.

Les mêmes étapes sur une page à partager : [prostobrowser.com/fr/testers](https://prostobrowser.com/fr/testers).

---

## Confidentialité

Prosto n’a ni statistiques d’usage, ni télémétrie, ni fonction d’IA : les pages que vous lisez ne sont envoyées à aucun service d’IA. Onglets, historique, favoris et réglages restent sur votre téléphone. Voici les requêtes réseau que fait Prosto en plus du chargement des pages que vous ouvrez :

| Quoi              | Vers                                                                                                                                                      | Quand                                                                                                                                                                                                                                             |
| ----------------- | --------------------------------------------------------------------------------------------------------------------------------------------------------- | ------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------- |
| Listes de filtres | Leurs éditeurs : `easylist.to`, `ublockorigin.github.io`, `filters.adtidy.org` (AdGuard), `secure.fanboy.co.nz`, `easylist-downloads.adblockplus.org` ; pour certaines langues aussi `raw.githubusercontent.com`, `cdn.jsdelivr.net`, `ubo-et.lepik.io`, `www.void.gr` ; et l’adresse de toute liste que vous ajoutez | Environ une fois par jour sur un réseau non limité, sur n’importe quel réseau pour les listes non vérifiées depuis 4 jours, ou quand vous lancez la mise à jour. Les listes sont aussi dans l’APK. |
| Icônes des sites  | Le site lui-même (`/apple-touch-icon.png`, puis `/favicon.ico`)                                                                                           | Quand une page ne fournit pas son icône, par exemple pour un favori non ouvert récemment. La requête ne contient aucun cookie. Google n’est pas contacté : les icônes des moteurs par défaut sont dans l’application, et un site sans icône reçoit une lettre. Les adresses locales (`localhost`, `192.168.x.x` et similaires) sont ignorées. |
| Suggestions de recherche | Le moteur choisi (`suggestqueries.google.com`, `duckduckgo.com`, `search.brave.com`, `kagisuggest.com`, `ac.ecosia.org`, `www.startpage.com`) | Seulement si vous les activez : ce que vous saisissez sur la page de recherche est envoyé au fil de la frappe. Jamais depuis les onglets privés ni pour les adresses, sans cookies. Les moteurs que vous avez ajoutés ne reçoivent rien. |

Bon à savoir aussi :

- Prosto demande la liste des applications installées uniquement pour en trouver une capable d’ouvrir un lien (« Ouvrir dans l’application »).
- Les pages HTTP non chiffrées sont autorisées. Prosto vous avertit quand une connexion n’est pas chiffrée.
- Les onglets privés n’enregistrent aucun historique et sont effacés à la fermeture. Les sites visités voient tout de même votre connexion, comme avec n’importe quel navigateur.

---

## Limites connues

- **Le moteur est Android WebView, pas un Chromium maison.** La compatibilité et la vitesse des pages suivent la version de WebView de votre téléphone. Gardez Android System WebView à jour.
- **Pas d’extensions.** Le blocage des publicités est intégré, avec les listes reconnues, et vous pouvez ajouter vos scripts. Les modules sont [prévus](#à-venir).
- **Pas de synchronisation.** Onglets, favoris et réglages vivent sur un seul téléphone. La synchronisation entre appareils est [prévue](#à-venir).
- **Android 8.0 (API 26) et plus récent uniquement.** Pas de version iOS ni ordinateur.
- **Sur Google Play, c’est pour l’instant un test fermé.** [Rejoignez-le](#rejoindre-le-test-fermé) ou installez l’APK depuis GitHub. L’application ne cherche pas elle-même les mises à jour : utilisez Obtainium ou téléchargez le nouvel APK depuis les versions GitHub.
- **L’APK prend en charge trois ABI :** `arm64-v8a`, `armeabi-v7a` et `x86_64`. Les appareils et émulateurs `x86` 32 bits ne sont pas pris en charge.
- **Le blocage n’est pas parfait.** Un filtre peut casser un site ou laisser passer une publicité. Utilisez « Autoriser pour ce site » quand une page ne fonctionne pas.
- **Prosto en est à la version 0.x.** Des choses changent encore d’une version à l’autre.

---

## Compiler depuis les sources

Il vous faut :

- **JDK :** JDK 23, la version fixée pour le démon Gradle (le code cible Java 17)
- **Android SDK :** Compile SDK 36, Min SDK 26
- **Gradle :** le wrapper est inclus
- **Rust :** inutile. La bibliothèque native de blocage est fournie compilée pour `arm64-v8a`, `armeabi-v7a` et `x86_64` ; voir [`native/adblock-jni/README.md`](native/adblock-jni/README.md) pour la recompiler.

```bash
# Compiler l’APK de débogage
./gradlew assembleDebug

# Compiler l’APK de publication optimisé (minification R8)
./gradlew assembleRelease

# Lancer les tests unitaires et Robolectric
./gradlew :app:testDebugUnitTest

# Vérifier les invariants d’architecture (domaine pur, discrétion des scripts, taille des fichiers)
python3 tools/check_invariants.py
```

### Technologies

Prosto suit les principes de la Clean Architecture avec Jetpack Compose.

| Couche              | Choix                                                                                                                                        |
| ------------------- | -------------------------------------------------------------------------------------------------------------------------------------------- |
| Interface           | Jetpack Compose avec Material 3 (BOM `2025.12.00`)                                                                                           |
| Moteur              | Android WebView (AndroidX WebKit) avec une réserve de WebView préchauffés, des profils séparés par espace et pour la navigation privée, et le défilement imbriqué |
| Blocage de contenu  | [adblock-rust](https://crates.io/crates/adblock) `0.13.9` via un pont JNI (`native/adblock-jni`)                                             |
| Base de données     | AndroidX Room 2.6                                                                                                                            |
| Réseau              | OkHttp 4.12 et Coil 2.7                                                                                                                      |
| Concurrence         | Kotlin Coroutines et `StateFlow`                                                                                                             |
| Domaine             | La couche `domain/` est en Kotlin pur, sans dépendance au framework Android                                                                  |

---

## À venir

- [ ] **Regroupement intelligent des onglets** _(en partie fait)_ : Prosto propose déjà un dossier pour les onglets d’un même site ; vient ensuite le regroupement automatique par sujet.
- [ ] **Synchronisation entre appareils :** synchronisation sécurisée dans le cloud des onglets, favoris et réglages.
- [ ] **Extensions et mods :** des modules de la communauté par-dessus les scripts utilisateur.

---

## Contribuer

Rapports de bugs, idées et pull requests sont les bienvenus. Pas de compte GitHub ? [Envoyez un message depuis le site](https://prostobrowser.com/fr/feedback). Consultez les [issues](https://github.com/Supscott/Prosto/issues) existantes ou ouvrez-en une. [CONTRIBUTING.md](CONTRIBUTING.md) décrit l’environnement de développement, les tests, le style des commits et la façon de signaler un bug. Pour un problème de sécurité, suivez [SECURITY.md](SECURITY.md) au lieu d’ouvrir une issue publique.

---

## Licence

Prosto Browser est distribué sous la [GNU General Public License v3.0 (GPL-3.0)](LICENSE).

La bibliothèque native de blocage (`native/adblock-jni`) intègre statiquement [adblock-rust](https://crates.io/crates/adblock/0.13.9) (Brave Software), sous [Mozilla Public License 2.0](LICENSES/MPL-2.0.txt). Son code source exact est la version `adblock 0.13.9` de crates.io. Les listes de filtres fournies et leurs licences figurent dans [`LICENSES/filter-lists.md`](LICENSES/filter-lists.md).
