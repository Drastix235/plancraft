<p align="center">
  <img src="docs/images/banner.jpg" alt="PlanCraft" width="100%">
</p>

<p align="center">
  <a href="https://github.com/Drastix235/plancraft/releases/latest"><img src="https://img.shields.io/github/v/release/Drastix235/plancraft?label=t%C3%A9l%C3%A9charger&color=2f6fb3&style=for-the-badge" alt="Télécharger"></a>
  <img src="https://img.shields.io/badge/Minecraft-26.3-62b47a?style=for-the-badge" alt="Minecraft 26.3">
  <img src="https://img.shields.io/badge/Fabric-0.20.1+-dbd0b4?style=for-the-badge" alt="Fabric">
  <img src="https://img.shields.io/badge/c%C3%B4t%C3%A9-client%20uniquement-8a63d2?style=for-the-badge" alt="Client">
</p>

<p align="center">
  <b>Tu choisis un plan, il apparaît en fantôme devant toi, tu n'as plus qu'à poser les blocs.</b><br>
  Comme Litematica, mais avec <b>sa propre bibliothèque de 41 constructions</b> : rien à télécharger, rien à chercher sur internet.
</p>

---

## ✨ En un coup d'œil

<p align="center">
  <img src="docs/images/chantier.jpg" alt="Un chalet en cours de construction, affiché en fantôme" width="100%">
</p>

- 🏠 **Bibliothèque intégrée** : maisons, tours, fermes, portail du Nether, table d'enchantement niveau 30, balises, pixel art…
- 👻 **Rendu fantôme** des blocs à poser, directement dans le monde.
- 📋 **Liste des blocs sur le côté de l'écran**, mise à jour en temps réel pendant que tu construis.
- 🎒 **Couleurs selon ton inventaire** : <span>🟢 tu en as assez · 🟡 il en manque · 🔴 tu n'en as pas</span>.
- 🟥 **Erreurs repérées** : un bloc faux s'affiche en rouge, une mauvaise orientation en orange. Un bloc bien posé disparaît du fantôme.
- ⌨️ **Une touche pour afficher, une touche pour masquer.**
- 💾 Le plan est **mémorisé pour chaque monde, serveur et dimension**.
- ⚡ **Très optimisé** (voir plus bas).

---

## 📚 La bibliothèque

<p align="center">
  <img src="docs/images/bibliotheque.jpg" alt="Écran de la bibliothèque" width="100%">
</p>

Recherche, filtre par catégorie, **aperçu vu de dessus et de face**, taille, nombre de blocs et **liste complète des matériaux** avant même de commencer.

| Catégorie | Plans |
|---|---|
| 🏡 **Maisons** | Cabane du survivant · Maison de village · Chalet en pierre · Maison en bouleau · Grande longère · Maison moderne · Maison du désert · Igloo |
| 🗼 **Tours** | Tour de guet · Phare · Tour de château · Tour de mage |
| 🌾 **Fermes** | Champ de blé · Canne à sucre · Citrouilles et pastèques · Potager · Enclos à animaux |
| 🛠️ **Utilitaires** | Portail du Nether (simple et décoré) · Table d'enchantement niveau 30 · Balises niveaux 1 à 4 · Atelier complet · Salle de stockage · Poste d'alchimie |
| 🏰 **Structures** | Puits · Fontaine · Pont en pierre · Rempart de château · Pyramide |
| 🌳 **Décoration** | Lampadaire · Jardin fleuri · Chêne géant · Arche d'entrée |
| 🎨 **Pixel art** | Tête de Creeper · Cœur · Épée en diamant · Champignon · Smiley |

> Tu as déjà des fichiers ? Dépose tes **`.litematic`**, **`.schem`** (WorldEdit) ou **`.nbt`** (bloc de structure) dans `.minecraft/config/plancraft/schematics/` puis clique sur **Recharger** : ils apparaissent dans la catégorie *Mes schématiques*.

---

## 🧱 Construis couche par couche

<table>
  <tr>
    <td width="50%"><img src="docs/images/couches.jpg" alt="Affichage couche par couche"></td>
    <td width="50%"><img src="docs/images/tour.jpg" alt="Tour de château à moitié construite"></td>
  </tr>
  <tr>
    <td align="center">Mode « jusqu'à la couche » : on ne voit que ce qu'il faut poser maintenant. Le bloc d'or posé au mauvais endroit est en rouge.</td>
    <td align="center">Une tour de château de 784 blocs à 38 %. La liste te dit exactement ce qu'il reste.</td>
  </tr>
</table>

## 🎛️ Réglages du plan

<p align="center">
  <img src="docs/images/reglages.jpg" alt="Écran des réglages" width="100%">
</p>

Déplace le plan bloc par bloc (<kbd>Maj</kbd> + clic = 10 blocs), pose-le sur le bloc que tu regardes, tourne-le, retourne-le en miroir, choisis la couche à afficher… Le jeu reste visible derrière, tu vois le plan bouger en direct.

---

## ⌨️ Touches

Toutes modifiables dans *Options → Commandes → PlanCraft*.

| Touche | Action |
|:---:|---|
| <kbd>B</kbd> | Ouvrir la bibliothèque |
| <kbd>V</kbd> | **Afficher** le plan |
| <kbd>N</kbd> | **Masquer** le plan |
| <kbd>K</kbd> | Réglages du plan |
| <kbd>G</kbd> | Déplacer le plan sur le bloc visé |
| <kbd>R</kbd> | Tourner de 90° |
| <kbd>↑</kbd> <kbd>↓</kbd> <kbd>←</kbd> <kbd>→</kbd> | Avancer / reculer / gauche / droite (selon ton regard) |
| <kbd>Page ↑</kbd> <kbd>Page ↓</kbd> | Monter / descendre |
| *(libre)* | Miroir |

---

## 📦 Installation

1. Installe **[Fabric Loader](https://fabricmc.net/use/)** 0.20.1 ou plus pour **Minecraft 26.3**.
2. Mets **[Fabric API](https://modrinth.com/mod/fabric-api)** dans ton dossier `mods`.
3. Télécharge **`plancraft-1.0.0.jar`** depuis les [Releases](https://github.com/Drastix235/plancraft/releases/latest) et mets-le aussi dans `mods`.
4. Lance le jeu et appuie sur <kbd>B</kbd>.

Le mod est **100 % client** : il marche en solo comme sur n'importe quel serveur, sans rien installer côté serveur.

---

## ⚡ Pourquoi il ne fait pas ramer

- **Stockage compact** : chaque plan tient dans une palette et un tableau de `short`. Les 41 plans se chargent en ~30 ms.
- **Vérification progressive** : au plus 20 000 blocs comparés au monde par tick, en commençant **autour du joueur** (réaction immédiate quand tu poses un bloc). Les compteurs de matériaux sont mis à jour **au fil de l'eau**, jamais recalculés en entier.
- **Rendu par sections de 16×16×16** : chaque section garde son maillage prêt à l'emploi et **n'est reconstruite que si l'un de ses blocs change**.
- **Faces cachées supprimées** entre blocs pleins, **blocs déjà posés non dessinés**, sections hors du champ de vision ou trop loin ignorées.
- **Budget de 3 ms par image** pour les reconstructions : pas de saccade, même sur une grosse construction.

---

## 🛠️ Compiler soi-même

Java 25 requis.

```bash
./gradlew build                 # → build/libs/plancraft-1.0.0.jar
./gradlew runClientGameTest     # test automatique en jeu (crée un monde, place un plan, prend des captures)
python tools/gen_library.py     # régénère la bibliothèque intégrée
```

Les plans intégrés sont au format **`.plan`** (JSON lisible : palette + couches de caractères), générés par [`tools/gen_library.py`](tools/gen_library.py). Ajouter une construction prend quelques lignes de Python.

## 📄 Licence

[MIT](LICENSE)
