# colocapi-v2

[![CI](https://github.com/Rhaven3/colocapi-v2/actions/workflows/ci.yml/badge.svg)](https://github.com/Rhaven3/colocapi-v2/actions/workflows/ci.yml)

API de l'appli Coloc sous **Java 25 (LTS)** et **Spring Boot 4.2**. Elle remplace l'ancien backend Node.js (`colocapi`).

## Documentation de l'API

La documentation est générée depuis le code par [springdoc](https://springdoc.org/) :

| URL                  | Contenu                         |
|----------------------|---------------------------------|
| `/swagger-ui.html`   | Swagger UI (consulter, tester)  |
| `/v3/api-docs`       | spec OpenAPI 3.1 (JSON)         |

`./mvnw verify` exporte aussi la spec dans `target/openapi.json`, pour générer les types TypeScript du frontend :

```bash
npx openapi-typescript ../colocapi-v2/target/openapi.json -o src/api/schema.d.ts
```

### Conventions

- identifiants : UUID pour les produits et tickets, entier pour les colocataires, catégories et tâches ;
- dates : instant ISO-8601 en UTC ; montants : entiers en centimes ;
- les champs des réponses sont toujours présents (`null` si facultatif) ;
- création : `201 Created` + en-tête `Location` + ressource créée ;
- modification : `PATCH` en JSON Merge Patch (seuls les champs envoyés sont modifiés) ;
- erreurs : Problem Details (RFC 9457), `type` = `urn:coloc:problem:<code>`
  (`validation`, `not-found`, `unknown-reference`, `insufficient-stock`, `task-not-done`, `unauthorized`,
  `invalid-access-code`, `last-roommate-with-tasks`, `category-not-empty`) ;
- accès des colocataires : sans compte. Le lien d'invitation contient le code d'accès de la coloc
  (`COLOC_ACCESS_CODE`), échangé une fois contre le cookie `coloc_access` (`POST /api/access`, valable 400 jours,
  `HttpOnly`, `Secure`, `SameSite=Strict`). Sans ce cookie, toutes les routes `/api` répondent `401` ;
- routes d'administration (🔒) : compte `admin` en HTTP Basic, mot de passe `COLOC_ADMIN_PASSWORD`.

### Routes

| Route | Description |
|---|---|
| `POST /api/access` | échange le code d'accès (`{"code": "…"}`) contre le cookie d'accès (`204`, `401` si code incorrect) ; seule route `/api` sans cookie |
| `GET /api/roommates`, `GET /api/roommates/{id}` | colocataires |
| 🔒 `POST /api/roommates`, `PATCH /api/roommates/{id}` | arrivée d'un colocataire (identifiant = plus grand + 1, fin de rotation), modification |
| 🔒 `DELETE /api/roommates/{id}` | départ définitif : tâches passées au suivant de la rotation, lots et tickets gardés sans acheteur (`422` pour le dernier colocataire s'il reste des tâches) |
| `GET /api/product-categories`, `GET /api/product-categories/{id}` | catégories avec `stock`, `lowStock` et `stockValueCents` (prix d'achat des lots en stock) calculés |
| 🔒 `POST /api/product-categories`, `PATCH /api/product-categories/{id}` | création (sans stock, identifiant = plus grand + 1), modification (`lowStock` recalculé) |
| 🔒 `DELETE /api/product-categories/{id}` | suppression d'une catégorie sans stock (`422` sinon) |
| `POST /api/product-categories/{id}/consumptions` | consommation de stock (`422` si stock insuffisant) |
| `GET /api/products?categoryId=`, `GET /api/products/{id}` | lots en stock |
| `POST /api/products` | achat : crée un lot et son ticket ; `buyerId` facultatif (achat assigné à personne) |
| 🔒 `PATCH /api/products/{id}`, `DELETE /api/products/{id}` | correction du stock d'un lot (`categoryId`, `quantity`), retrait du lot (le ticket est gardé) |
| `GET /api/receipts?roommateId=&from=&to=&page=&size=`, `GET /api/receipts/{id}` | tickets (paginés) |
| 🔒 `PATCH /api/receipts/{id}`, `DELETE /api/receipts/{id}` | correction de l'achat (`priceCents`, `roommateId`, acheteur repris sur le lot en stock), annulation de l'achat (ticket + lot en stock) |
| `GET /api/tasks`, `GET /api/tasks/{id}`, `PATCH /api/tasks/{id}` | tâches (`done`, `assigneeId`) |
| 🔒 `POST /api/tasks`, `PUT /api/tasks/{id}`, `DELETE /api/tasks/{id}` | création (non faite, identifiant = plus grand + 1), remplacement de la définition (`done` conservé), suppression |
| `POST /api/tasks/{id}/rotation` | passe une tâche faite au colocataire suivant (`422` si non faite) |
| `GET /api/reminders`, `GET /api/reminders/{id}` | rappels |
| 🔒 `POST /api/reminders`, `PATCH /api/reminders/{id}`, `DELETE /api/reminders/{id}` | création (identifiant = plus grand + 1), modification du texte, suppression |

## Architecture

Découpage par fonctionnalité, chacune en couches `Controller → Service → Repository (Spring Data JPA)` ;
les entités JPA (`*Entity`) ne sortent pas des services, l'API expose des records dédiés.
Les conventions de nommage, de code et d'API sont décrites dans [docs/CONVENTIONS.md](docs/CONVENTIONS.md).

```
src/main/java/fr/coloc/api
├── config/          propriétés, horloge, configuration OpenAPI
├── common/
│   ├── error/       exceptions métier + gestion centralisée des erreurs
│   ├── persistence/ base commune des entités
│   └── web/         /healthz, pagination
├── bootstrap/       initialisation de la base (données de départ)
└── features/
    └── <feature>/   roommate, product, receipt, task, reminder, notification
        ├── *Controller, *Service, *Repository, exceptions et tâches planifiées de la feature
        └── models/  entités JPA (*Entity), DTO de réponse, DTO de requête (*Request), enums
src/main/resources
├── db/migration/    migrations Flyway (schéma SQL versionné)
└── seed/            données de départ d'une installation neuve
```

### Base de données

- **PostgreSQL 18**. Le schéma est créé et mis à jour par **Flyway** au démarrage
  (`src/main/resources/db/migration/V<n>__<description>.sql`). Hibernate vérifie seulement que le schéma
  correspond aux entités (`ddl-auto=validate`) : toute évolution du schéma passe par une nouvelle migration.
- Au démarrage, si la base est **vide** :
  - si `COLOC_SEED_EMPTY_DATABASE=true` (activé par le profil `dev`, ou en production pour le tout premier
    démarrage), la base reçoit les données de départ (`src/main/resources/seed/`) ;
  - sinon (production), la base reste vide et un avertissement est journalisé : une base vide en production
    signale un problème (volume perdu, mauvaise `DATABASE_URL`…) qu'il ne faut pas masquer.
- Une base déjà remplie n'est jamais modifiée au démarrage.

### Tâches planifiées

| Récurrence  | Exécution                                    |
|-------------|----------------------------------------------|
| `DAILY`     | tous les jours à 6h                          |
| `WEEKLY`    | le lundi à 7h                                |
| `BIWEEKLY`  | un lundi sur deux à 7h (à partir du 5 janvier 2026) |
| `MONTHLY`   | le 1er du mois à 1h                          |
| `QUARTERLY` | le 1er janvier, avril, juillet, octobre à 1h |

Une tâche faite est remise à « non faite » et assignée au colocataire suivant (1 → 2 → 3 → 1).
Les heures sont celles du fuseau de la coloc (`COLOC_TIME_ZONE`, `Europe/Paris` par défaut), quel que soit
le fuseau de la JVM ou du conteneur. Ce fuseau définit aussi les jours des filtres `from`/`to` des tickets.

## Configuration

| Variable                  | Défaut                                    | Rôle                                         |
|---------------------------|-------------------------------------------|----------------------------------------------|
| `DATABASE_URL`            | `jdbc:postgresql://localhost:5433/coloc`  | URL JDBC de PostgreSQL                       |
| `DATABASE_USERNAME`       | `coloc`                                   | utilisateur PostgreSQL                       |
| `DATABASE_PASSWORD`       | `coloc`                                   | mot de passe PostgreSQL                      |
| `COLOC_TIME_ZONE`         | `Europe/Paris`                            | fuseau des tâches planifiées et des filtres par date |
| `COLOC_SEED_EMPTY_DATABASE` | `false` (`true` avec le profil `dev`)   | données de départ dans une base vide         |
| `COLOC_ACCESS_CODE`       | aucun (`coloc` avec le profil `dev`)      | code d'accès des colocataires (lien d'invitation) ; sans valeur, l'API est fermée. Le changer (départ d'un colocataire) invalide tous les cookies : chacun rouvre le nouveau lien |
| `COLOC_ADMIN_PASSWORD`    | aucun (`admin` avec le profil `dev`)      | mot de passe du compte `admin` (routes d'administration, HTTP Basic) ; sans valeur, ces routes sont fermées |
| `COLOC_VAPID_PUBLIC_KEY`  | aucune                                    | clé publique VAPID des notifications Web Push ; sans les trois variables VAPID, les notifications sont désactivées (voir [Notifications](#notifications)) |
| `COLOC_VAPID_PRIVATE_KEY` | aucune                                    | clé privée VAPID, **secrète**                |
| `COLOC_VAPID_SUBJECT`     | aucun                                     | contact du serveur pour les services de push : `mailto:…` ou `https://…` |
| `COLOC_NOTIFICATIONS_QUIET_START` | `20:00`                           | début de la plage calme (fuseau de la coloc) : les notifications sont retenues |
| `COLOC_NOTIFICATIONS_SEND_TIME`   | `10:00`                           | fin de la plage calme : les notifications retenues sont envoyées |
| `PORT`                    | `3000`                                    | port HTTP                                    |
| `HOST`                    | `0.0.0.0`                                 | adresse d'écoute                             |
| `API_DOCS_ENABLED`        | `true`                                    | active Swagger UI et `/v3/api-docs`          |

## Notifications

Les notifications Web Push arrivent sur les appareils abonnés, même application fermée.

- **Clés VAPID** : elles identifient le serveur auprès des services de push (Google, Apple, Mozilla, Microsoft).
  Les générer une seule fois, puis les garder : en changer désabonne tous les appareils.

  ```bash
  npx web-push generate-vapid-keys
  ```

  Sans clés, l'API démarre normalement, les notifications sont désactivées (`GET /api/notifications/vapid-public-key`
  répond `503`). Des clés incomplètes ou invalides empêchent le démarrage.
- **Modèle de confiance** : comme le reste de l'API, l'abonnement repose sur le cookie partagé de la coloc. Le
  colocataire est celui choisi sur l'appareil (« je suis … »), **sans vérification** : tout détenteur du lien
  d'invitation peut s'abonner au nom de n'importe quel colocataire, et donc recevoir ses notifications.
- **Services de push** : seuls les endpoints `https` des services de push des navigateurs sont acceptés, pour que le
  serveur n'envoie jamais de requête vers une autre adresse.
- **Plage calme** : de 20 h à 10 h (fuseau de la coloc), les notifications sont retenues, puis envoyées à 10 h. Une
  notification de même sujet (`topic`) remplace celle qui attendait.
- **Envoi** : en arrière-plan ; une panne du service de push ne fait jamais échouer une requête. Un abonnement que le
  service de push ne connaît plus (`404`, `410`) est supprimé.

Notifications envoyées :

| Notification | Quand | Destinataire | Contenu |
|---|---|---|---|
| Tâches à faire (`tasks-assigned`) | une tâche change d'assigné : rotation planifiée ou manuelle, création, réassignation, départ d'un colocataire | le nouvel assigné | **toutes** ses tâches non faites, regroupées (« En retard », « Cette semaine », « À partir de lundi »…) : la nouvelle remplace la précédente sans rien perdre ; gardée jusqu'à la prochaine réinitialisation de sa récurrence la plus courte |
| Tâches du jour (`tasks-today`) | une fois par jour à 10 h, ou au redémarrage de l'API jusqu'à 20 h (journal `notification_log` : jamais deux fois le même jour) | l'assigné | ses tâches non quotidiennes à faire aujourd'hui (jour suggéré, sinon dernier jour de la période) puis en retard avec le nombre de jours (« Aujourd'hui : Aspirateur · En retard : Poubelles (2 j) ») ; rien s'il n'en a aucune ; gardée jusqu'à minuit |
| Stock bas (`stock-low-{id}`) | une catégorie passe sous son seuil (consommation, correction ou suppression d'un lot, annulation d'un achat, hausse du seuil) ; rien de plus tant qu'elle reste basse | toute la coloc | la catégorie et son stock (« Papier toilette (2 rouleaux) ») ; retenue pendant la plage calme et retirée si le stock repasse au-dessus du seuil avant 10 h ; gardée 24 h |

## Développement

Prérequis : JDK 25 (Maven est fourni par le wrapper) et Docker.

```bash
./mvnw spring-boot:run   # démarre PostgreSQL (compose.yaml) puis l'API sur http://localhost:3000
./mvnw verify            # compile + tests (PostgreSQL via Testcontainers) + export de target/openapi.json
                         # + couverture de code dans target/site/jacoco/index.html
./mvnw spotless:apply    # formate le code (vérifié par verify et la CI)
```

La compilation vérifie aussi la nullité avec NullAway (packages `@NullMarked`, `@Nullable` sur ce qui peut être
`null`) : voir [docs/CONVENTIONS.md](docs/CONVENTIONS.md). Elle utilise les options JVM de `.mvn/jvm.config`,
prises en compte automatiquement par `./mvnw`.

### Intégration continue

GitHub Actions (`.github/workflows/ci.yml`) s'exécute à chaque push, sur toutes les branches et les tags :

1. **Build et tests** : `./mvnw verify` ; la spec OpenAPI est publiée en artefact `openapi` (et les rapports
   de tests en artefact `surefire-reports` en cas d'échec) ;
2. **Image Docker** : sur `main` et sur un tag `vX.Y.Z`, construit l'image pour amd64 et arm64 et la publie sur
   GitHub Container Registry (voir « Docker / production ») ; sur les autres branches, vérifie seulement qu'elle
   se construit.

Dependabot (`.github/dependabot.yml`) propose chaque semaine les mises à jour de Maven, des images Docker et des
actions GitHub. Les versions majeures de Java et de PostgreSQL ne sont pas proposées : elles se font à la main.

`spring-boot:run` démarre et configure automatiquement la base de `compose.yaml` (port 5433,
utilisateur/mot de passe `coloc`) et active le profil `dev` (`application-dev.properties`), qui remplit une base
vide avec les données de départ. Depuis un IDE, lancer `ColocapiApplication` avec le profil `dev`. Les tests utilisent un PostgreSQL éphémère lancé par Testcontainers.

Sans JDK installé, on peut builder dans Docker (le socket Docker est nécessaire pour Testcontainers) :

```bash
docker run --rm -v "$PWD:/app" -w /app   -v /var/run/docker.sock:/var/run/docker.sock -e TESTCONTAINERS_HOST_OVERRIDE=host.docker.internal   eclipse-temurin:25-jdk ./mvnw verify
```

## Docker / production

À chaque push sur `main` dont les tests passent, et à chaque tag de version, la CI publie l'image sur GitHub
Container Registry, pour `linux/amd64` et `linux/arm64` :

| Image | Contenu |
|---|---|
| `ghcr.io/rhaven3/colocapi-v2:2.1.0` | une version publiée (tag `v2.1.0`) : **c'est ce que la prod utilise** |
| `ghcr.io/rhaven3/colocapi-v2:2.1`, `:2` | dernière version publiée de la branche 2.1, de la 2 |
| `ghcr.io/rhaven3/colocapi-v2:latest` | dernier commit de `main` (tests) |
| `ghcr.io/rhaven3/colocapi-v2:sha-<commit>` | un commit précis |

L'image est publique : le serveur la récupère sans `docker login`. Construire l'image en local reste possible :
`docker build -t coloc-api .`

### Versions

Les versions suivent le [versionnage sémantique](https://semver.org/lang/fr/) `MAJEUR.MINEUR.CORRECTIF` :

- **majeur** : changement incompatible du contrat de l'API (route ou champ retiré ou renommé, format changé…) :
  le frontend doit être mis à jour en même temps ;
- **mineur** : nouvelle fonctionnalité compatible (nouvelle route, nouveau champ) ;
- **correctif** : correction de bug sans changement du contrat.

La version vient **uniquement du tag Git** `vX.Y.Z` : le `pom.xml` contient `${revision}` (`dev` par défaut), et
la CI construit l'image d'un tag avec `-Drevision=X.Y.Z`. La version apparaît dans la spec OpenAPI (`info.version`).

Publier une version, depuis `main` à jour et une fois sa CI verte :

```bash
gh release create v2.1.0 --target main --generate-notes
```

La release GitHub liste les PR mergées depuis la version précédente ; le tag déclenche la CI qui publie l'image
`2.1.0`. Le déploiement se fait ensuite dans [coloc-deploy](https://github.com/Rhaven3/coloc-deploy) (Dependabot y
propose la nouvelle version).

La production tourne depuis le repo privé [coloc-deploy](https://github.com/Rhaven3/coloc-deploy) : Compose avec
Caddy (HTTPS), le frontend, cette image et PostgreSQL. Le HTTPS est obligatoire : le cookie d'accès est `Secure`.

Le conteneur tourne avec un utilisateur non root (UID 1000). La sonde de santé Docker utilise `/actuator/health`,
qui vérifie aussi la connexion à PostgreSQL (`/healthz` reste disponible).
