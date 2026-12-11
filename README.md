# TP 3 - Microservices, Kafka et securite OAuth2 / JWT

Master DevOps et Cloud Computing - Faculte Polydisciplinaire de Larache (Universite Abdelmalek Essaadi)
Module : Architecture orientee services et APIs - Annee universitaire 2026/2027
Encadrant : Pr. Mohammed ACHKARI BEGDOURI

Mini-projet **Gestion de Faculte** (Etudiant et Filiere) : deux microservices CRUD synchronises
par Apache Kafka, proteges par un service d'authentification JWT signe en RSA (RS256).

## Architecture

```
                 +-----------------------+
                 |  auth-service : 9000  |   POST /api/auth/login, /api/auth/refresh
                 |  JWT RS256 + JWKS     |   GET  /.well-known/jwks.json
                 +-----------+-----------+
        jeton signe (RS256)  |  cle publique (JWKS)
              +--------------+--------------+
              v                             v
   +--------------------+  topic Kafka  +--------------------+
   | filiere-service    | ------------> | etudiant-service   |
   | 8081 / filiere_db  |  faculte.     | 8082 / etudiant_db |
   | (producteur)       |  filieres.v1  | (consommateur)     |
   +--------------------+               +--------------------+
```

Pas d'appel REST entre Filiere et Etudiant : le service Etudiant tient une **projection locale**
(`filieres_snapshot`) alimentee par les evenements `CREATED / UPDATED / DELETED`.

| Service | Port | Role | Base |
|---|---|---|---|
| auth-service | 9000 | Login, refresh, JWT RS256, JWKS | utilisateurs en memoire |
| filiere-service | 8081 | CRUD Filiere, producteur Kafka | `filiere_db` |
| etudiant-service | 8082 | CRUD Etudiant, consommateur Kafka | `etudiant_db` |
| Kafka (KRaft) | 9092 | Topic `faculte.filieres.v1` | disque |

## Prerequis

- JDK 21, Maven 3.9+ (ou le Maven integre a IntelliJ)
- XAMPP (MySQL/MariaDB sur le port 3306, utilisateur `root` sans mot de passe)
- Apache Kafka 3.9.1 (archive binaire `kafka_2.13-3.9.1`), mode KRaft
- Postman
- Spring Boot **3.5.16** (version des trois `pom.xml`)

## Installation et lancement

### 1. Cles RSA (non versionnees)

Les cles ne sont pas dans le depot. Il faut les generer une fois :

1. Ouvrir `auth-service` dans IntelliJ.
2. Executer la methode `main` de `ma.fpl.authservice.util.RSAKeyPairToFile`
   (Run > Edit Configurations > Working directory = dossier `auth-service`).
3. Verifier que `auth-service/src/main/resources/certs/` contient `privateKey.pem` et `publicKey.pem`.

### 2. Kafka

```
cd /d C:\kafka
bin\windows\kafka-storage.bat random-uuid
bin\windows\kafka-storage.bat format -t <UUID> -c config\kraft\server.properties
bin\windows\kafka-server-start.bat config\kraft\server.properties
```

Dans un deuxieme terminal :

```
bin\windows\kafka-topics.bat --bootstrap-server localhost:9092 --create --if-not-exists --topic faculte.filieres.v1 --partitions 1 --replication-factor 1
```

(Le `format` ne se fait qu'**une seule fois**.)

### 3. Base de donnees

Demarrer MySQL dans XAMPP. Les bases `filiere_db` et `etudiant_db` sont creees automatiquement
(`createDatabaseIfNotExist=true`), les tables par Hibernate (`ddl-auto=update`).

### 4. Ordre de demarrage des applications

1. MySQL (XAMPP) puis Kafka
2. `auth-service` (9000)
3. `filiere-service` (8081)
4. `etudiant-service` (8082)

## Comptes de demonstration (TP uniquement)

| Utilisateur | Mot de passe | Roles |
|---|---|---|
| admin | admin123 | ADMIN, USER |
| user | user123 | USER |

## Politique d'autorisation

| Action | Anonyme | USER | ADMIN |
|---|---|---|---|
| POST /api/auth/login, /api/auth/refresh | oui | oui | oui |
| GET /.well-known/jwks.json | oui | oui | oui |
| GET /api/filieres/{id}, GET /api/etudiants/{id} | 401 | oui | oui |
| GET /api/filieres, GET /api/etudiants (listes) | 401 | 403 | oui |
| POST / PUT / DELETE | 401 | 403 | oui |

## Tests

- Collection Postman : `docs/postman/TP3.postman_collection.json` (16 tests T01 a T16 plus extras).
  Importer la collection, puis **Run collection** avec un delai de 2000 ms entre les requetes
  (le temps que Kafka propage les evenements).
- Swagger UI : http://localhost:8081/swagger-ui/index.html et http://localhost:8082/swagger-ui/index.html
  (bouton *Authorize* : coller uniquement l'`access_token`).

## Limites connues

- Kafka en `PLAINTEXT`, un seul broker, une partition : pas de tolerance aux pannes.
- Refresh tokens sans revocation ni persistance (une rotation simple est faite a chaque refresh).
- Un evenement peut etre perdu si l'application s'arrete entre le commit SQL et l'envoi Kafka
  (pistes : *Transactional Outbox*, *dead-letter topic*).
- Utilisateurs en memoire : reserve au TP.

## Securite du depot

Les fichiers `*.pem` sont exclus par `.gitignore`. Ne jamais publier `privateKey.pem`.
