# colocapi-v2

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
  (`validation`, `not-found`, `unknown-reference`, `insufficient-stock`).

### Routes

| Route | Description |
|---|---|
| `GET /api/roommates`, `GET /api/roommates/{id}` | colocataires |
| `GET /api/product-categories`, `GET /api/product-categories/{id}` | catégories avec `stock` et `lowStock` calculés |
| `POST /api/product-categories/{id}/consumptions` | consommation de stock (`422` si stock insuffisant) |
| `GET /api/products?categoryId=`, `GET /api/products/{id}` | lots en stock |
| `POST /api/products` | achat : crée un lot et son ticket |
| `GET /api/receipts?roommateId=&from=&to=&page=&size=`, `GET /api/receipts/{id}` | tickets (lecture seule, paginés) |
| `GET /api/tasks`, `GET /api/tasks/{id}`, `PATCH /api/tasks/{id}` | tâches (`done`, `assigneeId`) |
| `GET /api/reminders` | rappels |

## Architecture

Découpage par fonctionnalité, chacune en couches `Controller → Service → Repository` :

```
src/main/java/fr/coloc/api
├── config/          propriétés, horloge, configuration OpenAPI
├── common/
│   ├── error/       exceptions métier + gestion centralisée des erreurs
│   ├── storage/     JsonFileStore (verrou + écriture atomique), DataInitializer
│   └── web/         /healthz, pagination
├── migration/       conversion des données de l'ancien backend
├── roommate/  product/  receipt/  task/  reminder/
```

### Données

Les données sont des fichiers JSON dans `DATA_DIR`. Au démarrage :

1. si le répertoire contient des données **sans** fichier `.schema-version`, ce sont des données de l'ancien backend :
   elles sont sauvegardées dans `backup-v1-<date>/` puis converties au nouveau format (en cas d'erreur,
   les fichiers d'origine sont restaurés et l'application ne démarre pas) ;
2. les fichiers manquants sont créés depuis `src/main/resources/seed/` ;
3. `.schema-version` est écrit : la migration ne s'exécute qu'une seule fois.

### Tâches planifiées

| Récurrence  | Exécution                                    |
|-------------|----------------------------------------------|
| `DAILY`     | tous les jours à 6h                          |
| `WEEKLY`    | le lundi à 7h                                |
| `BIWEEKLY`  | le lundi à 7h, semaines ISO paires           |
| `MONTHLY`   | le 1er du mois à 1h                          |
| `QUARTERLY` | le 1er janvier, avril, juillet, octobre à 1h |

Une tâche faite est remise à « non faite » et assignée au colocataire suivant. Le fuseau horaire est celui
de la JVM (variable `TZ` dans le conteneur, UTC par défaut).

## Configuration

| Variable           | Défaut    | Rôle                                   |
|--------------------|-----------|----------------------------------------|
| `PORT`             | `3000`    | port HTTP                              |
| `HOST`             | `0.0.0.0` | adresse d'écoute                       |
| `DATA_DIR`         | `./data`  | répertoire des fichiers JSON           |
| `API_DOCS_ENABLED` | `true`    | active Swagger UI et `/v3/api-docs`    |

## Développement

Prérequis : JDK 25 (Maven est fourni par le wrapper).

```bash
./mvnw spring-boot:run   # API sur http://localhost:3000, doc sur http://localhost:3000/swagger-ui.html
./mvnw verify            # compile + tests + export de target/openapi.json
```

Sans JDK installé, on peut builder dans Docker :

```bash
docker run --rm -v "$PWD:/app" -w /app eclipse-temurin:25-jdk ./mvnw verify
```

## Docker

```bash
docker build -t coloc-api .
docker run -d --name coloc-api -p 3000:3000 -v coloc-api-data:/app/data coloc-api
```

Le conteneur tourne avec l'UID 1000 (comme l'utilisateur `node` de l'ancien backend) : le volume de données
existant peut être réutilisé tel quel, il sera migré au premier démarrage. La sonde de santé est exposée sur
`/healthz` (et `/actuator/health`).

Pour le déploiement complet, utilisez le fichier Compose du dépôt frontend (`../coloc/compose.yaml`)
en faisant pointer le service API vers ce dépôt.
