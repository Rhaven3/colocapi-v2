# colocapi-v2

API Spring Boot (Java 25, PostgreSQL) de gestion de colocation. Les conventions du projet sont dans
[docs/CONVENTIONS.md](docs/CONVENTIONS.md) : les lire avant de modifier du code et les respecter.

## Méthodologie : TDD obligatoire

Tout changement de comportement suit le cycle rouge → vert → refactoriser décrit dans la section
« Développement piloté par les tests (TDD) » de `docs/CONVENTIONS.md` :

1. Écrire d'abord **un** test qui décrit le comportement attendu (ou reproduit le bug).
2. Le lancer et **montrer qu'il échoue** pour la bonne raison, avant d'écrire le code de production.
3. Écrire le code minimal qui le fait passer, relancer le test.
4. Refactoriser en gardant les tests au vert ; passer au cas suivant.

Ne jamais écrire le code de production avant le test, ni modifier un test existant pour le faire passer sans
le signaler. Indiquer à chaque étape quel test est rouge ou vert.

## Commandes

```bash
./mvnw test -Dtest=<Classe>[#<méthode>]   # boucle TDD (Docker requis pour les tests d'intégration)
./mvnw spotless:apply                     # formatage
./mvnw verify                             # tout (tests, NullAway, formatage) avant de commiter
```
