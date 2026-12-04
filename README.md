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
| `POST /api/products` | achat : crée un lot et son ticket |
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
├── bootstrap/       initialisation de la base (données de départ, import de l'ancien backend)
└── features/
    └── <feature>/   roommate, product, receipt, task, reminder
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
  - si `COLOC_LEGACY_IMPORT_DIR` contient les fichiers JSON de l'ancien backend Node.js, ils sont importés
    (en une seule transaction : tout ou rien). Les fichiers sont seulement lus, ils restent intacts ;
  - sinon, en développement uniquement (`COLOC_SEED_EMPTY_DATABASE=true`, activé par le profil `dev`), la base
    reçoit les données de départ (`src/main/resources/seed/`) ;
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
| `DATABASE_URL`            | `jdbc:postgresql://localhost:5432/coloc`  | URL JDBC de PostgreSQL                       |
| `DATABASE_USERNAME`       | `coloc`                                   | utilisateur PostgreSQL                       |
| `DATABASE_PASSWORD`       | `coloc`                                   | mot de passe PostgreSQL                      |
| `COLOC_TIME_ZONE`         | `Europe/Paris`                            | fuseau des tâches planifiées et des filtres par date |
| `COLOC_LEGACY_IMPORT_DIR` | `/app/data` dans l'image Docker           | JSON de l'ancien backend à importer          |
| `COLOC_SEED_EMPTY_DATABASE` | `false` (`true` avec le profil `dev`)   | données de départ dans une base vide         |
| `COLOC_ACCESS_CODE`       | aucun (`coloc` avec le profil `dev`)      | code d'accès des colocataires (lien d'invitation) ; sans valeur, l'API est fermée. Le changer (départ d'un colocataire) invalide tous les cookies : chacun rouvre le nouveau lien |
| `COLOC_ADMIN_PASSWORD`    | aucun (`admin` avec le profil `dev`)      | mot de passe du compte `admin` (routes d'administration, HTTP Basic) ; sans valeur, ces routes sont fermées |
| `PORT`                    | `3000`                                    | port HTTP                                    |
| `HOST`                    | `0.0.0.0`                                 | adresse d'écoute                             |
| `API_DOCS_ENABLED`        | `true`                                    | active Swagger UI et `/v3/api-docs`          |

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

GitHub Actions (`.github/workflows/ci.yml`) s'exécute à chaque push, sur toutes les branches :

1. **Build et tests** : `./mvnw verify` ; la spec OpenAPI est publiée en artefact `openapi` (et les rapports
   de tests en artefact `surefire-reports` en cas d'échec) ;
2. **Image Docker** : sur `main`, construit l'image pour amd64 et arm64 et la publie sur GitHub Container
   Registry (voir « Docker / production ») ; sur les autres branches, vérifie seulement qu'elle se construit.

Dependabot (`.github/dependabot.yml`) propose chaque semaine les mises à jour de Maven, des images Docker et des
actions GitHub. Les versions majeures de Java et de PostgreSQL ne sont pas proposées : elles se font à la main.

`spring-boot:run` démarre et configure automatiquement la base de `compose.yaml` (port 5432,
utilisateur/mot de passe `coloc`) et active le profil `dev` (`application-dev.properties`), qui remplit une base
vide avec les données de départ. Depuis un IDE, lancer `ColocapiApplication` avec le profil `dev`. Les tests utilisent un PostgreSQL éphémère lancé par Testcontainers.

Sans JDK installé, on peut builder dans Docker (le socket Docker est nécessaire pour Testcontainers) :

```bash
docker run --rm -v "$PWD:/app" -w /app   -v /var/run/docker.sock:/var/run/docker.sock -e TESTCONTAINERS_HOST_OVERRIDE=host.docker.internal   eclipse-temurin:25-jdk ./mvnw verify
```

## Docker / production

À chaque push sur `main` dont les tests passent, la CI publie l'image sur GitHub Container Registry, pour
`linux/amd64` et `linux/arm64` (instances ARM comme Oracle Ampere) :

| Image | Contenu |
|---|---|
| `ghcr.io/rhaven3/colocapi-v2:latest` | dernier commit de `main` |
| `ghcr.io/rhaven3/colocapi-v2:sha-<commit>` | un commit précis (pour revenir en arrière) |

L'image est publique : le serveur la récupère sans `docker login`.

Mettre à jour la production (sur le serveur, dans le dossier du Compose) :

```bash
docker compose pull api && docker compose up -d api
```

Pour revenir à une version précédente, remplacer `latest` par l'étiquette `sha-<commit>` voulue dans le Compose,
puis relancer la même commande. Construire l'image en local reste possible : `docker build -t coloc-api .`

Exemple de services pour le Compose du frontend (`../coloc/compose.yaml`) :

```yaml
services:
  api:
    image: ghcr.io/rhaven3/colocapi-v2:latest
    environment:
      DATABASE_URL: jdbc:postgresql://db:5432/coloc
      DATABASE_USERNAME: coloc
      DATABASE_PASSWORD: ${DB_PASSWORD}
      COLOC_ACCESS_CODE: ${ACCESS_CODE}         # long et aléatoire (ex. openssl rand -base64 24) : lien d'invitation
      COLOC_ADMIN_PASSWORD: ${ADMIN_PASSWORD}   # long et aléatoire : l'API est exposée sur Internet
    volumes:
      # Ancien volume de l'API Node.js : importé dans PostgreSQL au premier démarrage, puis inutile
      - coloc-api-data:/app/data:ro
    depends_on:
      db:
        condition: service_healthy

  db:
    image: postgres:18-alpine
    environment:
      POSTGRES_DB: coloc
      POSTGRES_USER: coloc
      POSTGRES_PASSWORD: ${DB_PASSWORD}
    volumes:
      - coloc-db:/var/lib/postgresql
    healthcheck:
      test: ["CMD-SHELL", "pg_isready -U coloc -d coloc"]
      interval: 5s
      retries: 10

volumes:
  coloc-api-data:
    external: true   # volume existant de l'ancien backend
  coloc-db:
```

Le conteneur tourne avec l'UID 1000 (comme l'utilisateur `node` de l'ancien backend), l'ancien volume reste donc
lisible. Une fois l'import vérifié, le montage `/app/data` peut être retiré. La sonde de santé Docker utilise
`/actuator/health`, qui vérifie aussi la connexion à PostgreSQL (`/healthz` reste disponible).

### Premier déploiement (migration depuis l'ancien backend)

Sur le serveur, dans le dossier du Compose du frontend :

1. **Sauvegarder l'ancien volume** avant toute chose :
   ```bash
   docker run --rm -v coloc-api-data:/data -v "$PWD":/backup alpine tar czf /backup/coloc-api-data.tar.gz -C /data .
   ```
2. **Adapter le Compose** comme dans l'exemple ci-dessus : `image: ghcr.io/rhaven3/colocapi-v2:latest` à la place
   de `build: ../colocapi-v2`, service `db` PostgreSQL, ancien volume monté sur `/app/data` en lecture seule.
3. **Démarrer** et suivre les logs :
   ```bash
   docker compose pull && docker compose up -d
   docker compose logs -f api
   ```
   L'import doit apparaître (`Import des données de l'ancien backend depuis /app/data`). Si le log indique
   `Base vide : …`, l'ancien volume n'est pas monté : corriger le Compose et redémarrer, la base étant restée vide
   l'import se fera au démarrage suivant.
4. **Vérifier** dans l'appli que les colocataires, tâches, produits et tickets sont bien là.
5. **Nettoyer** une fois l'import vérifié : retirer le montage `/app/data` et le volume `coloc-api-data` du Compose
   (garder l'archive de sauvegarde).
