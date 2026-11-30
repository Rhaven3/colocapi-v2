# colocapi-v2

API pour l'appli Coloc sous **Java 25 (LTS)** et **Spring Boot 4.2**.

Migration de `colocapi` (Node.js / Express / TypeScript) : mêmes routes, mêmes formats JSON,
mêmes fichiers de données et mêmes variables d'environnement, le frontend n'a rien à changer.

## Architecture

Découpage par fonctionnalité, chacune en couches `Controller → Service → Repository` :

```
src/main/java/fr/coloc/api
├── ColocapiApplication.java      point d'entrée (@EnableScheduling)
├── config/                        ColocProperties (coloc.data-dir), Clock
├── common/
│   ├── storage/JsonFileStore      lecture/écriture des fichiers JSON (verrou + écriture atomique)
│   └── web/                       /healthz, gestion d'erreurs (RFC 9457 Problem Details)
├── roommate/                      GET  /api/roommates
├── product/                       GET/POST /api/products, PATCH /api/products/{categoryId}
│                                  GET  /api/product-categories
├── receipt/                       GET/POST /api/receipts
├── reminder/                      GET  /api/reminders
└── task/                          GET  /api/tasks, PATCH /api/tasks/{id}/toggle
                                   TaskResetScheduler (réinitialisation planifiée des tâches)
```

Les données initiales sont dans `src/main/resources/seed/` : au démarrage, tout fichier absent
du répertoire de données y est copié.

### Tâches planifiées

| Récurrence    | Exécution                                   |
|---------------|---------------------------------------------|
| `quotidien`   | tous les jours à 6h                         |
| `hebdo`       | le lundi à 7h                               |
| `bi-hebdo`    | le lundi à 7h, semaines ISO paires          |
| `mensuel`     | le 1er du mois à 1h                         |
| `tri-mensuel` | le 1er janvier, avril, juillet, octobre à 1h |

Le fuseau horaire est celui de la JVM (variable `TZ` dans le conteneur, UTC par défaut).

## Configuration

| Variable   | Défaut     | Rôle                              |
|------------|------------|-----------------------------------|
| `PORT`     | `3000`     | port HTTP                         |
| `HOST`     | `0.0.0.0`  | adresse d'écoute                  |
| `DATA_DIR` | `./data`   | répertoire des fichiers JSON      |

## Développement

Prérequis : JDK 25 (Maven est fourni par le wrapper).

```bash
./mvnw spring-boot:run   # lance l'API sur http://localhost:3000
./mvnw verify            # compile + tests
```

Sans JDK installé, on peut builder dans Docker :

```bash
docker run --rm -v "$PWD:/app" -w /app eclipse-temurin:25-jdk ./mvnw verify
```

## Docker

```bash
docker build -t coloc-api .
docker run --rm -p 3000:3000 coloc-api
```

Les données sont dans `/app/data`. Pour les conserver entre les mises à jour, utilisez un volume nommé :

```bash
docker volume create coloc-api-data
docker run -d --name coloc-api -p 3000:3000 -v coloc-api-data:/app/data coloc-api
```

Le conteneur tourne avec l'UID 1000 (comme l'utilisateur `node` de la v1) : un volume existant de la v1
peut être réutilisé tel quel. La sonde de santé est exposée sur `/healthz` (et `/actuator/health`).

Pour le déploiement complet, utilisez le fichier Compose du dépôt frontend (`../coloc/compose.yaml`)
en faisant pointer le service API vers ce dépôt.
