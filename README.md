# EURO RALLY BURKINA (Android)

Application Android native (Kotlin + Jetpack Compose) de course 3D arcade inspirée des paysages et de l'identité du Burkina Faso, réécrite depuis le dépôt Web d'origine `arteuro07/BURKINA-WAR`.

## Fonctionnalités portées
- **EURO GARAGE** : Showroom 3D interactif (rotation tactile avec inertie), collection complète de 16 véhicules, achat avec crédits, personnalisation peinture / finition (métallique, mat, vif) / jantes, et 5 catégories d'améliorations (Moteur, Turbo, Pneus, Boîte, Nitro) niveaux 0→5 avec calcul de PR (/1000).
- **Moteur de course 3D temps réel** : 5 circuits procéduraux (`SAHEL RALLY`, `BURKINA GP`, `DRIFT DOCK`, `SAHEL ENDURANCE`, `PISTE DES DUNES`), décors sahéliens (baobabs, acacias, rochers, cases, bâtiments, portique d'arrivée, tribune, podium, panneaux sponsors, drapeaux), 3 caméras (`EXT`, `CAPOT`, `DYN`).
- **Physique & Modes** : Boîte 6 vitesses, courbe RPM/couple, adhérence AWD/RWD et hors-piste, dérive et combo ×5, Nitro avec flammes, collisions obstacles et véhicules IA, modes **Street**, **Drift** (120 s), **Drag** (400 m avec changement de rapport manuel), **Conduite Libre**, **Time Trial** et **Speedtrap**.
- **Carrière & Progression** : 4 chapitres, 12 épreuves avec étoiles, bonus de première victoire et de chapitre, records personnels sauvegardés localement (`SharedPreferences`).
- **Audio synthétisé** : Moteur audio temps réel via `AudioTrack` (régime moteur, nitro, chocs, compte à rebours) avec réglages de volume et mode muet.
- **Commandes** : Boutons multi-touch ou Joystick virtuel avec sensibilité réglable, plus support clavier (flèches / ZQSD / WASD / Espace / Shift / E).

## Stack technique
- Kotlin 2.2 · Jetpack Compose · Material 3
- Gradle 9.3.1 · AGP 9.1.1 · Android SDK 36 (minSdk 24)
- Persistance locale `kotlinx.serialization` + `SharedPreferences`
- Polices locales `Barlow Condensed` & `DM Sans`

## Compilation
```bash
./gradlew assembleDebug
```
