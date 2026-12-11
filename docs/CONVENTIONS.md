# Conventions du projet

Conventions suivies par le code de `colocapi-v2`. Elles sont tirées du code existant : un nouveau code doit
les respecter, et toute exception doit être justifiée (en commentaire ou dans la description du commit).

## Langue

| Élément | Langue | Exemple |
|---|---|---|
| Identifiants (classes, méthodes, variables, colonnes, routes) | anglais | `TaskService.resetTasks`, `/api/product-categories` |
| Javadoc, commentaires | français | `/** Lots d'une catégorie, du plus ancien au plus récent. */` |
| Messages d'erreur, logs, descriptions OpenAPI | français | `"Tâche n°5 introuvable"` |
| Messages de commit | français | `Fuseau horaire configurable et rotation bi-hebdo stable` |
| Noms des tests | anglais, phrase en camelCase | `keepsTwoWeeksBetweenResetsAcrossA53WeekYear` |

## Organisation des fichiers

```
src/main/java/fr/coloc/api
├── config/                  configuration Spring (propriétés, horloge, OpenAPI)
├── common/                  code partagé par toutes les features (erreurs, persistance, web)
├── bootstrap/               initialisation de la base au démarrage
└── features/<feature>/      une feature = une ressource métier (roommate, product, receipt, task, reminder,
                             notification)
    ├── <X>Controller        routes HTTP
    ├── <X>Service           logique métier, transactions
    ├── <X>Repository        accès aux données (Spring Data JPA)
    ├── <Cause>Exception     erreurs métier propres à la feature
    ├── <X>…Scheduler        tâches planifiées de la feature
    ├── models/              entités, DTO et enums de la feature
    └── <sous-package>/      code technique sans logique métier, isolé pour que le dossier de la feature
                             ne montre que le métier (ex. `notification/webpush` : chiffrement, VAPID,
                             envoi HTTP)
```

- Une feature n'accède à une autre que par son **service** (ex. `ProductService` appelle
  `RoommateService.getReference`), jamais par son repository.
- Quand l'appel irait à contre-sens des dépendances (la feature référencée doit prévenir celles qui la
  référencent), elle publie un **événement** synchrone, traité dans la même transaction
  (ex. `RoommateLeavingEvent`, écouté par `TaskService` pour réassigner les tâches ; `ReceiptCancelledEvent`,
  écouté par `ProductService` pour supprimer le lot d'un achat annulé).
- Un effet de bord externe, qui ne doit ni faire échouer la requête ni partir si la transaction est annulée
  (notifications), passe par un événement traité **après le commit, en asynchrone** :
  `@TransactionalEventListener(phase = AFTER_COMMIT)`, puis traitement en arrière-plan (ex. `TasksAssignedEvent`,
  écouté par `TaskAssignmentNotifier`). L'écouteur relit l'état validé par les services ; il journalise ses erreurs
  sans les propager.
  - Piège : avec `@Async`, deux événements rapprochés sont traités en parallèle, et le premier peut lire l'état
    avant le commit du second puis écrire après lui. Quand le résultat de l'un remplace celui de l'autre (même
    `topic`), traiter les événements un par un dans l'ordre (fil dédié, comme `TaskAssignmentNotifier`).
  - Piège : un `@TransactionalEventListener` ne se déclenche **pas** si l'événement est publié hors transaction
    (sauf `fallbackExecution = true`) : le publier depuis une méthode `@Transactional`.
  - Piège : en test, le traitement a lieu dans un autre fil ; attendre son résultat avant de vérifier
    (`verify(mock, timeout(…))`, attente d'une ligne en base), puis s'assurer que rien d'autre n'arrive
    (`after(…)`).
- Les tests suivent le même package que la classe testée (`fr.coloc.api.features.task.TaskRotationTest`).

## Nommage

| Élément | Convention | Exemples |
|---|---|---|
| Entité JPA | suffixe `Entity` | `TaskEntity`, `ProductCategoryEntity` |
| DTO de réponse | nom de la ressource, sans suffixe | `Task`, `ProductCategory`, `Consumption` |
| DTO de requête | `Create<X>Request` / `Update<X>Request` | `CreateProductRequest`, `UpdateTaskRequest` |
| Schéma OpenAPI d'une requête | sans le suffixe `Request`, via `@Schema(name = …)` | `CreateProduct`, `UpdateTask` |
| Conversion entité → DTO | méthode statique `from(entity)` sur le DTO | `Task.from(taskEntity)` |
| Méthodes de controller/service | `findAll`, `findById`, `create`, `update`, verbe métier | `consume`, `resetTasks` |
| Méthodes de repository | `find…`, suffixe `ForUpdate` pour une lecture verrouillée | `findByCategoryIdForUpdate` |
| Exception métier | `<Cause>Exception`, hérite de `ApiException` | `InsufficientStockException` |

Le nom simple (`Task`) est réservé à ce qu'expose l'API, car il devient le nom du schéma OpenAPI et du type
TypeScript généré pour le frontend. Ce qui ne sort pas des services porte un suffixe (`Entity`).

## Couches

### Controllers
- `@RequestMapping("/api/<ressource-au-pluriel-en-kebab-case>")`, variable de chemin nommée
  `{<ressource>Id}` (`/api/tasks/{taskId}`).
- `@Tag` avec le nom de la ressource en anglais au pluriel (`Tasks`) et une description en français.
- Chaque route a un `@Operation(summary = …)` ; chaque code de retour autre que 200 a son `@ApiResponse`.
- Pas de logique : le controller délègue au service et ne manipule que des DTO.

### Services
- `@Transactional(readOnly = true)` sur la classe, `@Transactional` sur chaque méthode qui écrit.
- Retournent des **DTO**, jamais des entités, sauf `getReference(id)`, destiné aux autres services pour
  créer une association (lève `UnknownReferenceException` → 422 si l'identifiant n'existe pas).
- Ressource introuvable → `NotFoundException` (404), message `"<Ressource> n°<id> introuvable"`.

### Repositories
- Interfaces Spring Data JPA ; les requêtes non triviales sont écrites en JPQL avec `@Query`.
- Tri explicite (`Sort.by("id")`, `order by …`) : l'ordre des listes de l'API est toujours déterministe.
- Verrou pessimiste (`@Lock(PESSIMISTIC_WRITE)`) quand des écritures simultanées sont possibles.

## Modèles

### Entités (`*Entity`)
- Héritent de `AssignedIdEntity` : l'identifiant est attribué par l'application (UUID généré en Java, ou
  entier repris des données existantes ; un nouvel entier vaut le plus grand existant + 1), jamais par la base.
- Constructeur sans argument `protected` (pour JPA) + constructeur complet `public`.
- Pas de setters génériques : seules des méthodes d'intention modifient l'état (`take`, `assignTo`, `setDone`).
- Associations en `FetchType.LAZY`, `optional = false` quand la colonne est `not null`.
- Ne sortent jamais des services.

### DTO
- **Réponse** : `record` immuable, avec `@Schema` (exemples, `null` possible, bornes) sur les composants.
  Tous les champs sont toujours présents dans le JSON ; un champ facultatif vaut `null`.
- **Requête** : `record` avec les annotations de validation (`@NotNull`, `@Min`…).
  Exception : un `Update<X>Request` en JSON Merge Patch est une classe à setters, pour distinguer un champ
  absent d'un `null` explicite (`@JsonSetter(nulls = Nulls.FAIL)`).

## API HTTP

- Identifiants : UUID pour les produits et tickets, entier pour les colocataires, catégories et tâches.
- Dates : `Instant` ISO-8601 en UTC. Montants : entiers en centimes (`priceCents`).
- Création : `201 Created` + en-tête `Location` + ressource créée dans le corps.
- Modification : `PATCH` en JSON Merge Patch (`application/merge-patch+json`, `application/json` accepté).
- Pagination : `page` / `size` en paramètres, réponse `PageResponse` (`content` + `page`).
- Erreurs : Problem Details (RFC 9457) avec `type = urn:coloc:problem:<code>` (code en kebab-case :
  `validation`, `not-found`, `unknown-reference`, `insufficient-stock`, `task-not-done`, `unauthorized`,
  `invalid-access-code`, `last-roommate-with-tasks`, `category-not-empty`, `notifications-disabled`). Les erreurs
  de validation listent les champs en défaut dans `errors`.
- Codes : 400 corps invalide, 401 cookie d'accès absent ou route d'administration sans identifiants valides, 404
  ressource de l'URL
  introuvable, 422 référence inconnue dans le corps ou règle métier non respectée, 503 fonction non configurée sur
  le serveur (notifications sans clés VAPID).

## Sécurité

- Les colocataires n'ont **pas de compte** : le code d'accès partagé de la coloc (`COLOC_ACCESS_CODE`, contenu
  dans le lien d'invitation) est échangé une fois contre le cookie `coloc_access` (`POST /api/access`). Ce cookie
  ouvre l'usage quotidien (consulter, acheter, consommer, cocher une tâche) ; il contient une empreinte HMAC du code,
  donc changer le code invalide tous les cookies.
- **Toute route `/api` exige ce cookie** (ou les identifiants admin), sauf `POST /api/access` ; sans lui : `401`
  (`urn:coloc:problem:unauthorized`, sans défi `WWW-Authenticate: Basic` pour ne pas ouvrir la fenêtre de connexion
  du navigateur). C'est la seule règle par URL de `SecurityConfig` : elle ferme l'API par défaut, une nouvelle route
  est donc protégée sans rien ajouter. Les routes hors `/api` (`/healthz`, Actuator, Swagger UI) restent publiques.
- Sans code d'accès configuré, toute l'API est fermée (jamais ouverte par défaut).
- Les routes de **gestion** (création, modification, suppression des entités, opérations de maintenance) sont
  annotées `@AdminOnly` (`fr.coloc.api.common.security`), sur la méthode du controller ou sur la classe.
  Elles sont réservées au compte `admin` en HTTP Basic (mot de passe `COLOC_ADMIN_PASSWORD`) ; un colocataire sans
  ces identifiants reçoit `401` en Problem Details (`urn:coloc:problem:unauthorized`, avec défi Basic). La spec
  OpenAPI les marque d'un cadenas et documente le `401` automatiquement.
- Sans mot de passe configuré, les routes `@AdminOnly` sont fermées à tout le monde (jamais ouvertes par défaut).
- Hormis la règle `/api` ci-dessus, pas de règle d'accès par URL dans `SecurityConfig` : `@AdminOnly` sur la route
  est la seule source de vérité pour l'administration.
- En TDD, une nouvelle route `@AdminOnly` commence par deux tests d'intégration : `401` sans identifiants, succès
  avec `httpBasic("admin", …)` (`spring-security-test`).
- Les tests d'intégration importent `ColocAccessTestConfiguration` : toutes leurs requêtes MockMvc portent le cookie
  d'accès. Pour tester une requête sans accès valide, envoyer un autre cookie `coloc_access`.

## Temps

- Jamais `Instant.now()` ni `LocalDate.now()` sans argument : toujours le `Clock` injecté (remplaçable en test).
- Le `Clock` et les `@Scheduled` utilisent le fuseau de la coloc (`coloc.time-zone`), pas celui de la JVM.
- Les instants sont stockés en `timestamptz` et tronqués à la milliseconde.

## Base de données

- Schéma géré **uniquement** par Flyway : `src/main/resources/db/migration/V<n>__<description>.sql`.
  Une migration publiée n'est jamais modifiée ; toute évolution passe par une nouvelle migration.
- Hibernate valide le schéma (`ddl-auto=validate`) sans jamais le modifier.
- SQL en minuscules ; tables au singulier en snake_case (`product_category`) ; clés étrangères
  `<ressource>_id` ; contraintes `check` dans le schéma pour les règles simples (`quantity > 0`).

## Configuration

- Propriétés applicatives sous le préfixe `coloc.*`, regroupées dans le record `ColocProperties`.
- Chaque valeur qui dépend de l'environnement est surchargeable par une variable d'environnement,
  documentée dans le tableau « Configuration » du README.

## Style de code

Le formatage est **automatique** : Spotless applique palantir-java-format (4 espaces, lignes de 120 caractères)
et l'ordre des imports. `./mvnw verify`, et donc la CI, échoue si un fichier n'est pas formaté.

```bash
./mvnw spotless:apply   # formate tout le code
```

- Imports explicites (pas de `*`, les imports inutilisés sont supprimés), en trois groupes séparés par une
  ligne vide : imports statiques, `java.*` / `javax.*`, puis tous les autres par ordre alphabétique.
- Injection par constructeur, champs `private final` ; pas de `@Autowired` dans le code principal, pas de Lombok.
- `@Configuration(proxyBeanMethods = false)` pour les classes de configuration.

## Nullité

- Chaque package contient un `package-info.java` annoté `@NullMarked` (JSpecify) : tout type est **non nul**
  par défaut. Un nouveau package doit avoir le sien.
- Ce qui peut être `null` est annoté `@Nullable` (`org.jspecify.annotations`), à la place du type :
  `private @Nullable UUID receiptId;`, `public @Nullable Integer getPreferredDayOfWeek()`.
- NullAway (via Error Prone) vérifie ces annotations **à la compilation** : passer, retourner ou déréférencer
  une valeur `@Nullable` sans l'avoir testée est une erreur de compilation.
- Une valeur `@Nullable` lue deux fois (getter, champ) se teste via une variable locale :
  `Integer id = request.getAssigneeId(); if (id != null) { … }`.
- Un champ facultatif de l'API est `@Nullable` dans l'entité, le DTO et le record de réponse.

## Développement piloté par les tests (TDD)

Toute évolution du comportement (nouvelle fonctionnalité, correction de bug, nouvelle règle métier) se fait en
TDD : **aucune ligne de code de production sans un test qui échoue et qui la justifie.**

### Le cycle

1. **Rouge** : écrire **un** test qui décrit le comportement attendu, le lancer et le voir **échouer pour la bonne
   raison** (assertion fausse, statut HTTP inattendu), pas pour une erreur de compilation ou de configuration.
   Le code de production minimal pour que le test compile (signature, DTO vide) est autorisé à ce stade.
2. **Vert** : écrire le code **le plus simple** qui fait passer ce test, sans anticiper les cas suivants.
3. **Refactoriser** : nettoyer le code et le test (doublons, nommage, conventions de ce document) en gardant
   tous les tests au vert.

Puis recommencer avec le cas suivant. Un cycle dure quelques minutes ; si un test demande beaucoup de code pour
passer, le découper en cas plus petits.

### En pratique

- **Correction de bug** : commencer par un test qui reproduit le bug (rouge), puis corriger. Le test reste
  comme test de non-régression.
- **Quel type de test écrire en premier** :
  - un comportement visible de l'API (route, code HTTP, corps de réponse, erreur Problem Details) → test
    d'intégration dans `ApiIntegrationTest`, dans le `@Nested` de la ressource ;
  - une règle de calcul pure (rotation, calendrier, montants) → test unitaire sans Spring sur une méthode
    `static` package-private, plus rapide à faire tourner en boucle.
- Le nom du test décrit le comportement, pas la méthode testée : `rejectsConsumptionBeyondStock`, pas
  `testConsume`.
- **Pas de test écrit après coup pour « couvrir » du code** : s'il manque un test pour du code existant qu'on
  modifie, l'écrire d'abord et le voir passer (caractérisation), puis appliquer le cycle au changement.
- Un refactoring pur (aucun changement de comportement) ne demande pas de nouveau test, mais tous les tests
  existants doivent rester verts avant et après.

### Lancer les tests pendant le cycle

```bash
./mvnw test -Dtest=TaskRotationTest                                     # une classe
./mvnw test -Dtest='TaskRotationTest#worksWithNonContiguousIds'         # un test
./mvnw test -Dtest='ApiIntegrationTest$Tasks'                           # un @Nested
./mvnw verify                                                           # tout + formatage, avant de commiter
```

`./mvnw test` compile avec NullAway mais ne vérifie pas le formatage ; lancer `./mvnw spotless:apply` puis
`./mvnw verify` avant chaque commit.

### Commits

- Un commit contient le test **et** le code qui le fait passer : la branche reste toujours au vert, et la CI
  n'échoue jamais à cause d'un test rouge commité volontairement.
- Une revue (PR) vérifie qu'un changement de comportement est accompagné du test qui le décrit.

## Tests

- `./mvnw verify` lance tous les tests ; PostgreSQL est fourni par Testcontainers (Docker requis).
- Tests d'intégration : `@SpringBootTest` + MockMvc, un `@Nested` par ressource ; chaque test repart des
  données de départ (`truncate` + `DataSeeder.seed()`).
- Logique pure (rotation, calendrier) : tests unitaires sans Spring, sur des méthodes `static` package-private.
- Assertions AssertJ (`assertThat`) ; `jsonPath` pour les réponses HTTP.
- Couverture : `./mvnw verify` produit le rapport JaCoCo `target/site/jacoco/index.html` (artefact `coverage`
  en CI). Il sert à repérer le code qu'aucun test ne décrit ; en TDD, une ligne non couverte est une ligne écrite
  sans test qui la justifie.
- Mockito est chargé comme agent Java par surefire (voir `pom.xml`) : ne pas redéfinir `<argLine>` sans garder
  `@{argLine}` (agent JaCoCo) et l'agent Mockito.

## Écarts connus

À corriger quand le code concerné est modifié :

| Écart | Convention | Remarque |
|---|---|---|
| `PageResponse<T>` | nom sans suffixe | devient le schéma `PageResponseReceipt` ; le renommer change le contrat du frontend |
