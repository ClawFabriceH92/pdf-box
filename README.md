# PDF Box by Fabrice Heuvrard

Boîte à outils PDF **100 % locale** pour Android : lire, annoter, recouper,
fusionner, masquer, extraire du texte, lire des factures électroniques et leurs
XML — sans compte, sans cloud.

> L'application fonctionne en mode avion. Sa seule connexion réseau est la
> **mise à jour intégrée** : lire `version.json` sur la release GitHub `latest`
> et télécharger l'APK. Aucun document, aucun texte extrait ne quitte le
> téléphone.

## Installation

L'APK signé est publié par la CI à chaque build de la branche par défaut :

**→ [Dernier APK](https://github.com/ClawFabriceH92/pdf-box/releases/latest)**

Android 8.0 (API 26) minimum. L'installation hors Play Store demande d'autoriser
« Installer des applications inconnues » pour le navigateur ou le gestionnaire de
fichiers qui ouvre l'APK.

### Mises à jour

Même système que *Notes de frais* : au lancement (puis au plus une fois par
heure), l'application lit `version.json` publié par la CI à côté de l'APK dans
la release `latest`, et se rabat sur l'API GitHub si ce fichier manque. Si une
version plus récente existe, elle propose de la télécharger — automatiquement
en Wi-Fi — puis de l'installer. Le menu ⋮ de la barre du haut ▸ « Vérifier les
mises à jour » lance la vérification à la demande ; « À propos » affiche la
version installée. Le dépôt doit rester public.

La version des builds de la branche par défaut est la valeur par défaut de
`appVersionName` dans `app/build.gradle.kts` : l'augmenter à chaque livraison,
sinon la mise à jour ne voit rien de nouveau.

## Ce que l'application fait

| Écran | Contenu |
|---|---|
| 📚 Bibliothèque | Liste triable, recherche plein texte sur le contenu indexé, étiquettes, doublons, statistiques, import par sélecteur ou par partage. |
| 📖 Lecteur | Défilement continu, zoom à deux doigts, miniatures, recherche dans le document, surlignage, notes, masquage, signature, plein écran. |
| ✏️ Annotations | Tout ce qui a été posé sur le document courant, page par page ; export d'une copie annotée. |
| 🧰 Outils | Fusionner, extraire, supprimer, déplacer, pivoter, numéroter, filigraner, masquer, compresser, protéger, convertir, OCR, tableau → CSV, formulaires, lecture de facture, traitement en lot. |
| 🧾 Facture | PDF et XML attachés côte à côte, champs clés (émetteur, SIRET, TVA, HT/TVA/TTC), visionneuse XML colorée. |

**Toute opération produit un nouveau document.** Aucune n'écrase l'original :
c'est ce qui permet d'essayer un filigrane ou une compression sans crainte, sur
un appareil où il n'y a pas d'annulation.

## Deux régimes de stockage, et pourquoi la distinction compte

- **Document référencé** — choisi via le sélecteur système. Le fichier **reste
  où vous l'avez rangé** ; l'application en mémorise l'accès
  (`takePersistableUriPermission`). Le supprimer de la bibliothèque n'efface que
  la fiche.
- **Document géré** — reçu par partage, ou produit par un outil. Il est **copié**
  dans l'espace privé de l'application, sinon il deviendrait illisible dès la fin
  du partage. Le supprimer efface le fichier.

La bibliothèque affiche l'étiquette « référencé » sur les premiers, et la boîte
de confirmation de suppression dit à chaque fois ce qui va réellement disparaître.

## Permissions

| Permission | Usage |
|---|---|
| `POST_NOTIFICATIONS` (Android 13+) | Signaler la fin d'un OCR ou d'un export long. Refusée, tout fonctionne à l'identique. |
| `INTERNET`, `ACCESS_NETWORK_STATE` | Mise à jour intégrée uniquement (vérification sur GitHub, téléchargement en Wi-Fi). |
| `REQUEST_INSTALL_PACKAGES` | Lancer l'installation de la mise à jour téléchargée. |

C'est tout. Pas de permission de stockage : l'accès aux fichiers passe
exclusivement par le *Storage Access Framework*, c'est-à-dire par une sélection
explicite de votre part. Pas de permission `CAMERA` : la photo passe par un
intent système, donc par l'appareil photo du système.

## Sauvegarde

Aucune donnée ne part vers un serveur : la sauvegarde cloud d'Android
(`cloud-backup`) exclut tous les fichiers, la base et les préférences.

Le **transfert d'appareil à appareil** (Android 12 et suivants), lui, emporte la
bibliothèque et la base, pour ne pas perdre les documents en changeant de
téléphone. Ce canal est local et chiffré par Android. Sur Android 8 à 11,
`backup_rules.xml` exclut tout, faute de pouvoir distinguer les deux canaux :
un changement de téléphone n'y transfère pas la bibliothèque.

## Ce que l'application ne fait pas, et pourquoi

- **Signature électronique qualifiée (eIDAS).** L'application pose une signature
  *manuscrite* dans la page. Elle n'a aucune valeur probante particulière : une
  signature qualifiée exige un certificat et un dispositif de création, hors de
  portée d'une application locale sans compte.
- **Masquage « visuel » présenté comme sûr.** Le rectangle noir posé par-dessus
  laisse le texte dans le fichier, récupérable en le sélectionnant. L'outil
  propose donc deux modes, en disant ce que chacun garantit ; le mode sûr aplatit
  la page et le texte masqué disparaît réellement.
- **Détection de tableaux sans alignement.** Les colonnes sont retrouvées par la
  géométrie du texte : les blancs verticaux que traversent toutes les lignes. Un
  tableau dont les cellules ne s'alignent pas ne sera pas vu, et un scan sans
  couche texte non plus — il faut l'OCR d'abord.
- **Conversion PDF → Word, synchronisation, corbeille.** Hors périmètre v1.
- **Autres langues d'OCR que le français et l'anglais.** Le modèle latin embarqué
  couvre les deux ; les autres écritures demanderaient d'autres modèles.

## Choix techniques qui s'écartent du cahier des charges

Le cadrage prévoyait trois briques que l'implémentation a remplacées. Chaque
écart est un retrait de dépendance, pas un ajout.

**1. Rendu : `android.graphics.pdf.PdfRenderer` au lieu d'un wrapper PDFium.**
Le moteur de rendu PDF d'Android *est* PDFium, présent dans le système depuis
l'API 21. L'embarquer une seconde fois aurait ajouté plusieurs mégaoctets de
bibliothèque native par architecture — et le cahier des charges classait
justement le packaging de cette bibliothèque comme premier risque du projet. Ce
que le moteur système ne sait pas faire (extraire du texte, modifier la
structure) n'était de toute façon pas son rôle : c'est PDFBox qui s'en charge.

**2. Base : SQLite direct au lieu de Room.** Le schéma tient en cinq tables, et
la seule requête non triviale — la recherche plein texte avec `snippet()` — doit
s'écrire à la main de toute façon, Room ne la générant pas. Room aurait ajouté un
processeur d'annotations et une contrainte de version Kotlin sans rien simplifier.
FTS4 plutôt que FTS5 : FTS5 n'est pas garanti dans le SQLite embarqué d'Android 8,
cible minimale du projet, et le tokenizer `unicode61` de FTS4 indexe le français
correctement (accents repliés, casse ignorée).

**3. Traitements longs : scope applicatif au lieu de `WorkManager`.** L'apport
réel de WorkManager est de survivre à la mort du processus. Ces tâches durent des
dizaines de secondes, et relancer un OCR coûte moins cher que la mécanique de
reprise. Ce qui compte pour l'utilisateur — qu'une tâche continue quand il change
d'onglet ou quitte l'application, et qu'elle l'avertisse en finissant — est assuré.

L'interface est en français uniquement ; le cahier des charges n'en demandait pas
d'autre.

## Bibliothèques

| Brique | Rôle |
|---|---|
| [PDFBox-Android](https://github.com/TomRoush/PdfBox-Android) 2.0 (Apache-2.0) | Structure du PDF : pages, texte, formulaires, chiffrement, écriture. |
| ML Kit *text recognition* (bundled) | OCR sur l'appareil. Le modèle est **dans l'APK** : aucun téléchargement, aucun réseau. |
| `android.graphics.pdf.PdfRenderer` | Rendu des pages (PDFium système). |
| Jetpack Compose + Material 3 | Interface. |

## Construire

```bash
./gradlew testDebugUnitTest   # tests unitaires (logique pure : plages de pages,
                              # validations SIRET/TVA/IBAN, détection de tableaux)
./gradlew lintRelease         # les erreurs lint bloquent la CI
./gradlew assembleRelease     # APK signé dans app/build/outputs/apk/release/
```

JDK 17, SDK Android 35. Rien d'autre à installer.

### Signature

La clé de signature n'est **pas** dans le dépôt. Elle est fournie à la CI par
les secrets GitHub `PDFBOX_KEYSTORE_B64` (ou `PDFBOX_KEYSTORE`, un chemin vers
le fichier), `PDFBOX_KEYSTORE_PASSWORD`, `PDFBOX_KEY_ALIAS` et
`PDFBOX_KEY_PASSWORD`. Sans eux, `assembleRelease` produit un APK **non signé**
et le workflow refuse de publier une release.

L'ancienne clé `app/keystore/pdfbox-public.jks`, dont le mot de passe était
écrit en clair dans le build, a été retirée : son certificat reste dans
l'historique git, donc toute personne l'ayant récupérée peut signer un APK
`com.fabrice.pdfbox` accepté comme mise à jour. Elle doit être considérée comme
compromise et remplacée (changement d'`applicationId` ou migration assumée,
Android refusant une mise à jour signée par un autre certificat que celui déjà
installé).

## Licence

MIT — voir [LICENSE](LICENSE).
Le cahier des charges d'origine est conservé dans
[CAHIER_DES_CHARGES.md](CAHIER_DES_CHARGES.md).
