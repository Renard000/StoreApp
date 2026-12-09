# StoreApp — Marketplace mobile multi-vendeurs

StoreApp est une marketplace : n'importe qui peut acheter, et tout particulier ou commerçant peut ouvrir sa
boutique après validation de son dossier par l'administrateur. Le système compte trois modules :

| Module | Dossier | Technologies |
|---|---|---|
| Application mobile (acheteurs et vendeurs) | `android/` | Kotlin, Jetpack Compose, Retrofit, Stripe, Firebase |
| API REST + temps réel | `backend_api/` | Node.js 20+, Express 5, MongoDB (Mongoose 9), Stripe Connect |
| Panel d'administration web | `admin_panel/` | React 17, Redux Toolkit, Bootstrap 5, Leaflet, Webpack 5 |

---

## 1. Prérequis

| Outil | Version | Utilisé pour |
|---|---|---|
| Node.js | 20 ou plus (testé avec 22) | serveur et panel admin |
| npm | 10 ou plus | installation des paquets |
| MongoDB | Atlas (gratuit) ou MongoDB 7 local | base de données |
| Android Studio | Ladybug (2024.2) ou plus récent, JDK 17 | application mobile |
| Émulateur Android | API 26+, image **avec Google Play** | tests (Google, push) |
| Stripe CLI | dernière version | webhook de paiement en local |
| Comptes | Stripe (mode test), Firebase, Google Cloud, Gmail | paiements, push, connexion Google, courriels |

---

## 2. Installation et configuration

### 2.1 Serveur (`backend_api/`)

```bash
cd backend_api
npm install
cp .env.example .env        # Windows : copy .env.example .env
```

Remplir `.env` (chaque variable est expliquée dans `.env.example`). Le minimum pour démarrer :
`MONGODB_URI`, `JWT_SECRET`, `STRIPE_SECRET_KEY`. Les autres fonctions s'activent quand leur variable est remplie :

| Fonction | Variables |
|---|---|
| Paiement confirmé par webhook | `STRIPE_WEBHOOK_SECRET` |
| Paiement des vendeurs (Stripe Connect) | `STRIPE_CONNECT_COUNTRY`, `PLATFORM_FEE_PERCENT`, `PUBLIC_URL` |
| Codes de vérification par courriel | `SMTP_HOST`, `SMTP_PORT`, `SMTP_USER`, `SMTP_PASS`, `MAIL_FROM` (sinon le code s'affiche dans la console) |
| Connexion Google | `GOOGLE_WEB_CLIENT_ID` |
| Notifications push | `FIREBASE_SERVICE_ACCOUNT` + fichier `firebase-service-account.json` |

Créer le premier administrateur (l'inscription publique ne crée que des acheteurs) :

```bash
node scripts/create-admin.js "Admin StoreApp" admin@storeapp.ca "Admin#2026"
```

Démarrer :

```bash
npm run dev                 # ou : npm start   → http://localhost:3000
```

Dans un **second terminal**, relayer les webhooks Stripe (laisser ouvert) :

```bash
stripe login
stripe listen --forward-to localhost:3000/api/stripe/webhook --events payment_intent.succeeded
```

Copier le `whsec_…` affiché dans `STRIPE_WEBHOOK_SECRET`, puis redémarrer le serveur.

### 2.2 Panel d'administration (`admin_panel/`)

```bash
cd admin_panel
npm install
npm start                   # http://127.0.0.1:9000 (le serveur doit tourner sur le port 3000)
```

En développement, `/api` et `/uploads` sont relayés vers `http://127.0.0.1:3000` : rien d'autre à configurer.

### 2.3 Application Android (`android/`)

Le dossier `android/` est le **projet Android Studio complet** (Gradle wrapper, `settings.gradle.kts`,
`gradle/libs.versions.toml`, module `app/`). Rien n'est à copier à la main.

1. Android Studio → **File → Open** → choisir le dossier `android/` (celui qui contient `settings.gradle.kts`).
   Accepter la synchronisation Gradle ; la première fois, Gradle télécharge les dépendances (quelques minutes).
2. **Firebase** : télécharger `google-services.json` depuis la console Firebase (application Android
   `com.example.store_app`) et le placer dans `android/app/`. Ce fichier n'est pas fourni (secret propre à chaque projet).
3. Ouvrir `android/app/build.gradle.kts` et vérifier les trois valeurs de `defaultConfig` :

   | Champ | Valeur |
   |---|---|
   | `BASE_URL` | `http://10.0.2.2:3000/` sur émulateur ; `http://IP_DU_PC:3000/` sur un vrai téléphone (avec `HOST=0.0.0.0` dans le `.env` du serveur) |
   | `STRIPE_PUBLISHABLE_KEY` | votre clé **publique** Stripe `pk_test_…` (jamais la clé secrète `sk_…`) |
   | `GOOGLE_WEB_CLIENT_ID` | l'ID client OAuth « Application Web », le même que dans le `.env` du serveur |

4. **Connexion Google** : obtenir l'empreinte SHA-1 de la clé de debug avec
   `./gradlew signingReport` (Windows : `gradlew.bat signingReport`) et l'ajouter dans Firebase →
   Paramètres du projet → votre application Android.
5. **Sync Gradle** (icône éléphant), puis **Run ▶** sur un émulateur API 26+ **avec Google Play**
   (nécessaire pour Google et les notifications push).

Compilation en ligne de commande (facultatif) :

```bash
cd android
./gradlew assembleDebug          # APK : app/build/outputs/apk/debug/app-debug.apk
```

---

## 3. Utilisation

### Comptes

| Rôle | Comment l'obtenir | Où se connecter |
|---|---|---|
| Acheteur | Inscription dans l'app (courriel + code de vérification, ou Google) | App Android |
| Vendeur | Acheteur → Compte → **Devenir vendeur** → dossier approuvé par l'admin | App Android |
| Administrateur | `node scripts/create-admin.js …` (voir 2.1) | Panel web |

Mot de passe exigé : 8 caractères minimum, avec majuscule, minuscule, chiffre et symbole.
Exemple de compte de démonstration à créer : `admin@storeapp.ca` / `Admin#2026`.

### Parcours de démonstration

1. **Acheteur** : s'inscrire → saisir le code reçu → parcourir, ajouter au panier → payer avec la carte de test
   `4242 4242 4242 4242` (date future, CVC quelconque) → reçu.
2. **Devenir vendeur** : Compte → Devenir vendeur → 4 étapes → envoyer. Dans le panel : **Dossiers** → approuver.
3. **Vendeur** : Espace vendeur → ajouter un produit (photos) → l'admin l'approuve dans **Modération**.
   Mes gains → **Recevoir mes paiements** (inscription Stripe Connect en mode test).
4. **Livraison** : Espace vendeur → Commandes → *Expédié* puis *Livré* → la part du vendeur est transférée.
5. **Remboursement** : Compte → Mes commandes → **Rembourser** → choisir articles et motif.
6. **Admin** : En direct, Utilisateurs, Carte, Tendances, Remboursements, Suppressions (Loi 25).

---

## 4. Fichiers fournis

```
StoreApp_Livrable3/
├── README.md                         ← ce fichier
├── REQUIREMENTS.txt                  ← liste de tous les paquets à installer (3 modules)
├── StoreApp_Livrable3.docx           ← document : architecture, algorithmes, classes, BD, déploiement
├── diagrammes/                       ← diagramme de classes (draw.io + PNG), base de données
├── backend_api/
│   ├── package.json / package-lock.json   ← dépendances du serveur
│   ├── .env.example                  ← modèle de configuration (copier en .env)
│   ├── index.js                      ← point d'entrée : configuration, routes, connexion MongoDB
│   ├── Models/      (13 fichiers)    ← schémas Mongoose (collections)
│   ├── Routes/      (19 fichiers)    ← points d'accès REST (≈ 100 routes)
│   ├── middleware/auth.js            ← JWT, rôles, comptes bloqués
│   ├── utils/       (13 fichiers)    ← Stripe, versements, remboursements, recommandation, temps réel, push, courriel
│   └── scripts/create-admin.js       ← création du compte administrateur
├── admin_panel/
│   ├── package.json / package-lock.json   ← dépendances du panel
│   ├── .env.example / webpack.config.mjs
│   └── src/  domain/ → dal/ → bll/ → web/  (architecture en couches)
└── android/                           ← projet Android Studio complet (File → Open)
    ├── settings.gradle.kts, build.gradle.kts, gradle.properties
    ├── gradle/libs.versions.toml         ← versions des dépendances
    ├── gradlew, gradlew.bat, gradle/wrapper/   ← Gradle wrapper (aucune installation de Gradle requise)
    └── app/
        ├── build.gradle.kts              ← dépendances du module et BASE_URL / clés publiques
        ├── google-services.json          ← À AJOUTER (non fourni)
        └── src/main/
            ├── AndroidManifest.xml       ← permissions Internet et notifications, service push
            ├── java/com/example/store_app/
            │   ├── MainActivity.kt, StoreApplication.kt
            │   ├── models/       ← Modèle : entités, interfaces et implémentations des repositories, réseau
            │   ├── controllers/  ← Contrôleur : ViewModels (StateFlow), états, actions
            │   ├── views/        ← Vue : écrans, composants, navigation
            │   ├── ui/theme/     ← couleurs, typographie, thème Material 3
            │   └── push/         ← notifications Firebase
            └── res/              ← chaînes (strings_*.xml), icônes, polices
```

Fichiers **non fournis** (secrets, à créer localement) : `backend_api/.env`,
`backend_api/firebase-service-account.json`, `android/app/google-services.json`.
Dossiers générés, à ne pas remettre : `node_modules/`, `dist/`, `android/.gradle/`, `android/build/`, `android/app/build/`.

---

## 5. Résolution de problèmes

| Symptôme | Cause probable | Solution |
|---|---|---|
| `MongooseServerSelectionError` au démarrage | `MONGODB_URI` incorrect, ou IP non autorisée sur Atlas | Atlas → Network Access → ajouter votre IP ; vérifier utilisateur / mot de passe |
| L'app affiche « Impossible de joindre le serveur » | `BASE_URL` incorrect, serveur arrêté | Émulateur : `http://10.0.2.2:3000/`. Téléphone : IP du PC + `HOST=0.0.0.0` dans `.env` + même Wi-Fi |
| `CLEARTEXT communication not permitted` | HTTP bloqué par Android | `android:usesCleartextTraffic="true"` dans le manifeste (développement seulement) |
| La commande reste « En attente » après paiement | Webhook non reçu | `stripe listen …` doit tourner ; `STRIPE_WEBHOOK_SECRET` = le `whsec_` affiché ; redémarrer le serveur |
| `[400] Signature invalide` dans `stripe listen` | Mauvais secret webhook | Recopier le `whsec_` et redémarrer |
| « Connexion Google non configurée sur le serveur » | `GOOGLE_WEB_CLIENT_ID` absent | L'ajouter dans `.env`, redémarrer |
| La fenêtre Google ne s'ouvre pas | Empreinte SHA-1 non enregistrée / émulateur sans Google Play | `./gradlew signingReport` → ajouter le SHA-1 dans Firebase ; utiliser une image Google Play |
| Aucun courriel de code reçu | SMTP non configuré | Le code est affiché dans la console du serveur ; sinon créer un mot de passe d'application Gmail |
| Pas de notification push | `google-services.json` ou clé Firebase manquante, permission refusée | Vérifier les deux fichiers ; Paramètres Android → Notifications → StoreApp |
| Le vendeur n'est pas payé à la livraison | Compte Stripe Connect non terminé | Mes gains → Recevoir mes paiements ; le versement part dès que le compte est actif |
| « Réponse inattendue du serveur » | Données anciennes ou format inattendu | Redémarrer le serveur ; Logcat → filtre `StoreApp/API` donne le champ exact |
| Le panel refuse la connexion | Compte non administrateur | Créer / promouvoir le compte avec `scripts/create-admin.js` |
| La carte admin est vide | Profils sans adresse, ou géocodage en cours | Les profils doivent avoir ville / province ; bouton « Localiser N compte(s) » de la page Carte |
| `Unresolved reference BuildConfig` | `buildConfig = true` manquant | L'ajouter dans `buildFeatures` de `app/build.gradle.kts`, puis Sync Gradle |
| `File google-services.json is missing` | Fichier Firebase absent | Le placer dans `android/app/` puis Sync Gradle |
| Gradle échoue : « Unsupported Java » / JDK | Mauvais JDK | Settings → Build Tools → Gradle → Gradle JDK = 17 (ou le JDK intégré d'Android Studio) |
| Erreurs étranges après une mise à jour | Cache Gradle / IDE | Build → Clean Project, puis File → Invalidate Caches → Restart |
| Erreur `aapt` sur une chaîne | Apostrophe non échappée dans `strings_*.xml` | Écrire `\'` |
