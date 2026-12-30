# Euro Rally Pro

Jeu de course arcade 3D natif Android (Kotlin + Jetpack Compose) inspiré de **Race Max Pro**, ancré dans l'univers du **Sahel / Burkina Faso**.

## Fonctionnalités clés

- **3 modes de course distincts** :
  - **Street Racing** : circuits fermés contre 3 adversaires IA, gestion de la vitesse et Nitro.
  - **Drift Arcade** : physique de glissade arcade avec contre-braquage assisté, fumée de pneus, étincelles, traces au sol persistantes et multiplicateur de combo (×5).
  - **Drag Racing 400 m** : piste droite dédiée (`OUAGA 400M STRIP`), sapin de départ lumineux, zone verte de lancement (`PERFECT LAUNCH`), jauge RPM incurvée et bouton **SHIFT** pour enchaîner les passages parfaits.
- **Garage 3D & Classes E–A** :
  - 16 véhicules répartis en 5 classes (**E, D, C, B, A**) avec filtrage par classe et note PR dynamique.
  - **6 catégories de Tuning** (niveaux 0→5) : Moteur, Turbo, Boîte de vitesses, Pneus, **Châssis** et Nitro.
  - **Personnalisation visuelle** en direct sur plateau tournant : peinture, jantes, **ailerons** (`AUCUN`, `SPORT`, `GT PRO`, `RALLYE`) et **wraps/livrées** (`UNI`, `BANDES`, `SAHEL`, `FLAMMES`, `GP #07`).
  - Double économie **Cash (`CR`)** + **Or (`OR`)** sauvegardée localement (`SharedPreferences` + JSON).
- **Carrière, Boss & Mini-défis** :
  - 4 chapitres avec classes recommandées et duels de **Boss** (*Kobra de Ouaga*, *Amina Drift*, *Vipère Turbo*, *Légende du Sahel*).
  - **Contre-la-montre** (*Time Trial*), **Radar de vitesse** (*Speed Trap* avec flash radar) et **Sauts** (*Air Time* sur rampes 3D avec physique parabolique).
- **Contrôles mobiles & HUD** :
  - Commandes tactiles (Boutons ou Joystick virtuel), barre de progression du circuit/400 m, lignes de vitesse radiales pendant le Nitro et caméra dynamique.
