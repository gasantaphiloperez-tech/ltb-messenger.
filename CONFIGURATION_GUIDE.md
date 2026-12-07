# LTB Messenger & LTB AI — Guide de Configuration, Backend & Compilation

## 1. Architecture du projet Android
- **Application ID** : `com.aistudio.ltbmessenger.kxmrpq`
- **UI & Design** : Jetpack Compose + Material Design 3 + Thèmes Clair/Sombre/Système + Typographie locale (`Space Grotesk`, `Plus Jakarta Sans`, `JetBrains Mono`)
- **Langues supportées** : Français (`fr`), Sango (`sg`), Portugais (`pt`), Anglais (`en`), Espagnol (`es`)
- **Navigation** : 4 espaces principaux (`Accueil`, `Discussions`, `LTB AI`, `Profil`) + adaptatif (`NavigationRail` sur tablettes / grands écrans)

## 2. Configuration Firebase
1. **Authentication** : Authentification Google via Jetpack Credential Manager (`GetSignInWithGoogleOption` et `GetGoogleIdOption`), configurée avec les empreintes SHA-1 / SHA-256 dans `app/google-services.json`.
2. **Cloud Firestore** : Base nommée définie dans `app/src/main/res/values/firebase_applet_config.xml` (`firestore_database_id`) avec règles de sécurité Zero-Trust dans `firestore.rules` (isolation PII dans `/users/{userId}`, annuaire public sans PII dans `/public_profiles/{userId}`, conversations et messages sécurisés par `memberUids`, sessions et messages LTB AI isolés par propriétaire).
3. **Firebase AI Logic & App Check** : `configureAppCheck(this, intent)` initialisé dans `MainActivity.onCreate()` avant l'UI.
4. **Services console optionnels (Firebase Storage & FCM)** :
   - Pour des vidéos ou fichiers volumineux (> 700 Ko), activez **Firebase Storage** dans la console Firebase et ajoutez la dépendance `firebase-storage`.
   - Pour les notifications push hors-ligne lorsque l'application est fermée, activez **Firebase Cloud Messaging (FCM)** dans la console Firebase et ajoutez `firebase-messaging` + un `FirebaseMessagingService`.

## 3. Connexion LTB AI & Backend OpenAI sécurisé
- Par défaut, **LTB AI** utilise **Firebase AI Logic** (`Firebase.ai.generativeModel("gemini-3.8-flash")`) authentifié par **Firebase App Check**, sans aucune clé API stockée dans l'application Android.
- Si vous souhaitez router LTB AI vers **l'API OpenAI** via un backend sécurisé :
  1. Créez une **Firebase Cloud Function (HTTPS)** ou un serveur Node.js/Cloud Run.
  2. Stockez `OPENAI_API_KEY` uniquement dans les variables secrètes du serveur (`firebase functions:secrets:set OPENAI_API_KEY`), **jamais** dans le code Android.
  3. Vérifiez le jeton `FirebaseAuth.getInstance().currentUser?.getIdToken(false)` côté serveur via `admin.auth().verifyIdToken(token)` avant d'appeler `https://api.openai.com/v1/chat/completions`.

## 4. Compilation d'un APK installable & Maintenance
- **Tests des règles Firestore** :
  ```bash
  FIRESTORE_EMULATOR_HOST="127.0.0.1:8085" node --test firestore.test.js
  ```
- **Tests unitaires & Robolectric** :
  ```bash
  gradle :app:testDebugUnitTest
  ```
- **Génération de l'APK Debug installable** :
  ```bash
  gradle :app:assembleDebug
  # Résultat : app/build/outputs/apk/debug/app-debug.apk
  ```
- **Génération de l'APK / AAB Release** :
  Définissez `KEYSTORE_PATH`, `STORE_PASSWORD` et `KEY_PASSWORD`, puis exécutez :
  ```bash
  gradle :app:assembleRelease
  gradle :app:bundleRelease
  ```
