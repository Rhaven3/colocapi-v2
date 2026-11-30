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
└── features/<feature>/      une feature = une ressource métier (roommate, product, receipt, task, reminder)
    ├── <X>Controller        routes HTTP
    ├── <X>Service           logique métier, transactions
    ├── <X>Repository        accès aux données (Spring Data JPA)
    ├── <Cause>Exception     erreurs métier propres à la feature
    ├── <X>…Scheduler        tâches planifiées de la feature
    └── models/              entités, DTO et enums de la feature
```

- Une feature n'accède à une autre que par son **service** (ex. `ProductService` appelle
  `RoommateService.getReference`), jamais par son repository.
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
  entier repris des données existantes), jamais par la base.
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
  `validation`, `not-found`, `unknown-reference`, `insufficient-stock`, `task-not-done`). Les erreurs de validation listent
  les champs en défaut dans `errors`.
- Codes : 400 corps invalide, 404 ressource de l'URL introuvable, 422 référence inconnue dans le corps ou
  règle métier non respectée.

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

## Tests

- `./mvnw verify` lance tous les tests ; PostgreSQL est fourni par Testcontainers (Docker requis).
- Tests d'intégration : `@SpringBootTest` + MockMvc, un `@Nested` par ressource ; chaque test repart des
  données de départ (`truncate` + `DataSeeder.seed()`).
- Logique pure (rotation, calendrier) : tests unitaires sans Spring, sur des méthodes `static` package-private.
- Assertions AssertJ (`assertThat`) ; `jsonPath` pour les réponses HTTP.

## Écarts connus

À corriger quand le code concerné est modifié :

| Écart | Convention | Remarque |
|---|---|---|
| `ProductCategory.of(entity, stock)` | `from(…)` | prend un second argument (le stock calculé) |
| `PageResponse<T>` | nom sans suffixe | devient le schéma `PageResponseReceipt` ; le renommer change le contrat du frontend |
