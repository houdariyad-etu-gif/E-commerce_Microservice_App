# Rapport des concepts clés — Architecture Microservices avec Spring Cloud

Document de révision reprenant tous les concepts expliqués dans les vidéos :
- **Part 3 — Billing Service, Open Feign et Fault Tolerance** (Professeur Mohamed Youssafi)
- **Part 3 — Microservice Architecture with Spring Cloud — Spring Cloud Config**

---

## 1. Rappel : architecture de l'application

L'application e-commerce est découpée en microservices indépendants :

| Microservice | Port | Responsabilité |
|---|---|---|
| `customer-service` | 8081 | Gère la base des clients |
| `inventory-service` | 8082 | Gère la base des produits |
| `billing-service` | 8083 | Gère les factures et lignes de facture |
| `gateway-service` | 8888 | Point d'entrée unique, routage et load balancing |
| `discovery-service` | 8761 | Annuaire Eureka (découverte des services) |
| `config-service` | 9999 | Configuration centralisée des microservices |

Chaque microservice possède **sa propre base de données** (H2 en mémoire ici). Il n'y a pas de base partagée : la cohérence relationnelle est maintenue par des **clés étrangères logiques** (par exemple `customerId` dans `Bill`).

**Ordre de démarrage :** Discovery → Config → Customer → Inventory → Billing → Gateway.

---

## 2. Spring Data JPA : un framework déclaratif

- **Framework déclaratif** : on déclare seulement des interfaces (ou des annotations), le framework fournit l'implémentation. Exemples : Spring Data JPA, Open Feign.
- **Framework programmatique** : on écrit soi-même le code (exemples : `RestTemplate`, `RestClient`, `WebClient`).
- Spring est basé sur **l'inversion de contrôle (IoC)** : le développeur se concentre sur le fonctionnel, le framework gère la technique (mapping objet-relationnel, injection de dépendances, transactions).

Avec Spring Data JPA :

```java
public interface CustomerRepository extends JpaRepository<Customer, Long> {}
```

- `JpaRepository` hérite de `ListCrudRepository` → `CrudRepository` (méthodes `save`, `findById`, `findAll`, `delete`...).
- `JpaRepository` est lié à JPA (relationnel) ; `CrudRepository` est générique (relationnel ou non relationnel).
- Les méthodes dérivées (`findByBillId`) sont générées à partir du nom de la méthode.

### Spring Data REST

```java
@RepositoryRestResource
public interface CustomerRepository extends JpaRepository<Customer, Long> {}
```

Génère automatiquement des endpoints REST : `GET /customers`, `GET /customers/1`, `POST`, `PUT`, `DELETE`.
Réponse au format **HAL** (`_embedded`, `_links`, `page`).
Par défaut les `id` ne sont pas exposés ; on peut les exposer avec un `RepositoryRestConfigurer` :

```java
config.exposeIdsFor(Customer.class);
```

---

## 3. Modèle de données du Billing Service

### Entités

- **Bill (facture)** : `id`, `billingDate`, `customerId`, `List<ProductItem> productItems`, `customer` (transient).
- **ProductItem (ligne de facture)** : `id`, `productId`, `bill`, `quantity`, `unitPrice`, `product` (transient).

### Classe d'association ProductItem

Le modèle métier est :

- Une facture contient plusieurs produits avec une quantité, un prix unitaire, une remise éventuelle.
- `ProductItem` est la **classe d'association** entre `Bill` et `Product` (relation Many-to-Many porteuse de données).
- Elle équivaut à : `Bill` 1→N `ProductItem` N→1 `Product`.

`ProductItem` n'est pas `Product` :
- `Product` est le produit du catalogue (géré par `inventory-service`).
- `ProductItem` est une ligne de la facture avec la quantité commandée et le prix au moment de la facture (qui peut différer du prix catalogue).

### Relations JPA

- `@OneToMany(mappedBy = "bill")` sur `Bill.productItems`.
- `@ManyToOne` sur `ProductItem.bill`.
- `mappedBy` obligatoire dans une relation bidirectionnelle : indique le côté qui possède la relation.
- `@GeneratedValue(strategy = GenerationType.IDENTITY)` pour les identifiants auto-incrémentés.

### `@Transient` et classes non-entités

- `customerId` et `productId` sont **persistés** (colonnes dans les tables `bill` et `product_item`).
- `customer` et `product` sont annotés `@Transient` : JPA les ignore, ils ne sont **pas** dans la base.
- Les classes `Customer` et `Product` du package `model` ne sont **pas** des entités (pas de `@Entity`) : ce ne sont que des DTO contenant les informations utiles.
- Le diagramme de classes du billing contient 4 classes mais seulement 2 tables en base.
- C'est à la couche applicative de charger ces objets depuis les autres microservices.

### Boucle infinie JSON et `@JsonProperty`

Avec une relation bidirectionnelle `Bill` ↔ `ProductItem`, la sérialisation JSON boucle :
`Bill → productItems → ProductItem → bill → productItems → ...`

Solutions :
- `@JsonProperty(access = JsonProperty.Access.WRITE_ONLY)` sur `ProductItem.bill` : le champ est ignoré en lecture (sérialisation) mais accepté en écriture (désérialisation).
- ou `@JsonIgnore` sur le getter.

### Relations dans une base distribuée

- Une clé étrangère entre microservices n'est qu'un identifiant stocké localement.
- Pour obtenir les détails du client ou du produit, il faut une communication REST avec le microservice propriétaire de la donnée.
- Attention à la latence : un appel par produit de la facture. Acceptable pour 20–50 lignes. Pour de très gros volumes ou supprimer les interactions synchrones, on utilise d'autres solutions : **Event Sourcing**, **CQRS**, **Kafka**.

---

## 4. Communication entre microservices : Open Feign

### Les clients REST dans Spring

| Solution | Type | Description |
|---|---|---|
| `RestTemplate` | programmatique | Ancienne solution, on écrit le code HTTP |
| `RestClient` | programmatique | Alternative moderne |
| `WebClient` | programmatique / réactif | Client non bloquant |
| **Open Feign** | **déclaratif** | On déclare une interface annotée, Feign génère l'implémentation |

### Utilisation d'Open Feign

1. Ajouter la dépendance `spring-cloud-starter-openfeign`.
2. Activer Feign sur l'application : `@EnableFeignClients`.
3. Déclarer une interface :

```java
@FeignClient(name = "customer-service")
public interface CustomerRestClient {
    @GetMapping("/customers/{id}")
    Customer getCustomerById(@PathVariable("id") Long id);

    @GetMapping("/customers")
    CustomerCollection getAllCustomers();
}
```

Fonctionnement quand `getCustomerById(id)` est appelé :
1. Open Feign demande à **Eureka** l'adresse de `customer-service`.
2. Il envoie une requête HTTP `GET http://.../customers/{id}`.
3. Il convertit la réponse JSON en objet `Customer`.
Tout cela sans écrire l'implémentation. Le nom de la méthode n'a aucune importance, seules les annotations comptent.

### Consommation de la liste HAL

Spring Data REST renvoie `{"_embedded":{"customers":[...]},"page":{...}}`. Le modèle `CustomerCollection` (avec `@JsonProperty("_embedded")` et `@JsonIgnoreProperties(ignoreUnknown = true)`) désérialise cette réponse ; sa méthode `getContent()` renvoie la liste des clients.

### Un microservice est à la fois fournisseur et client

- `billing-service` **expose** des API REST (`/api/bills/{id}`, `/bills`).
- `billing-service` **consomme** les API de `customer-service` et `inventory-service` via Open Feign.
- REST fonctionne avec n'importe quel langage : le service distant peut être en Python, Node.js, Java, etc.

---

## 5. Tolérance aux pannes : Resilience4j et Circuit Breaker

### Problème

Les appels REST synchrones propagent les pannes : si `customer-service` tombe, `GET /api/bills/1` échoue (HTTP 500), donc une panne d'un service rend l'application inutilisable. Les pannes réseau sont fréquentes en production.

### Solution : le Circuit Breaker

- Ajouter la dépendance `spring-cloud-starter-circuitbreaker-resilience4j`.
- Annoter la méthode d'appel :

```java
@CircuitBreaker(name = "customer-service", fallbackMethod = "getDefaultCustomer")
Customer getCustomerById(@PathVariable("id") Long id);
```

- Définir une méthode de repli avec la même signature + une exception :

```java
default Customer getDefaultCustomer(Long id, Exception exception) {
    exception.printStackTrace();
    return Customer.builder().id(id).name("Default Customer").email("default@gmail.com").build();
}
```

### Comportement des états du Circuit Breaker

| État | Signification |
|---|---|
| **Fermé (Closed)** | Appels normaux vers le service ; les échecs sont comptés |
| **Ouvert (Open)** | Après plusieurs échecs (par défaut 5–6) : on n'appelle plus le service, on renvoie directement la méthode de repli |
| **Semi-ouvert (Half-Open)** | Après un délai d'attente (timer, ~30–50 s par défaut), on retente l'appel ; s'il réussit → retour à l'état fermé |

Points importants :
- Le fallback doit renvoyer une réponse **utile** : valeurs par défaut, cache, message « non disponible ».
- En pratique on utilise un **cache** pour renvoyer une donnée proche de la réalité (exemple : Facebook affiche un contenu en cache quand un service est en panne).
- Toujours journaliser l'exception (`printStackTrace` ou log) : l'utilisateur voit une réponse normale mais l'administrateur doit savoir qu'il y a un problème.
- Le circuit breaker est un **design pattern** implémenté ici par Resilience4j.
- Pour les listes d'initialisation, le fallback a aussi été appliqué aux appels `getCustomerById` / `getProductById`.

---

## 6. Spring Cloud Config : configuration centralisée

### Problèmes de la configuration locale

- Propriétés dupliquées entre les microservices (copier-coller).
- Une modification doit être reportée dans tous les fichiers.
- Il faut redémarrer les services : **pas de configuration à chaud**.

### Principe

- Un microservice `config-service` (port 9999) centralise la configuration.
- Les fichiers sont placés dans un **dépôt Git** (`config-repo`) : versioning, historique, traçabilité des modifications.
- Au démarrage, chaque microservice envoie une requête HTTP au Config Service pour récupérer **sa** configuration.

### Organisation des fichiers

| Fichier | Rôle |
|---|---|
| `application.properties` | Propriétés **communes** à tous les microservices |
| `<service>.properties` | Propriétés propres au service (ex. `customer-service.properties`) |
| `<service>-<profil>.properties` | Surcharge par environnement (`dev`, `prod`, `test`...) |

**Ordre de priorité (du plus fort au plus faible) :**
`<service>-<profil>.properties` > `<service>.properties` > `application.properties`.

Exemple :
- Requête `GET /customer-service/default` → `application.properties` + `customer-service.properties`.
- Requête `GET /customer-service/dev` → ajoute `customer-service-dev.properties` qui écrase les valeurs de même clé.
- Requête `GET /application/default` → seulement les propriétés communes.

### Créer le Config Service

- Dépendances : `spring-cloud-config-server`, `actuator`, `eureka-client`.
- Annotation `@EnableConfigServer`.
- `application.properties` : nom, port 9999, et la source de configuration :
  - dépôt Git distant : `spring.cloud.config.server.git.uri=https://github.com/utilisateur/config-repo.git`
  - ou dossier local versionné : `spring.cloud.config.server.git.uri=file:../config-repo`
  - ou profil `native` : `spring.profiles.active=native` +
    `spring.cloud.config.server.native.search-locations=file:../config-repo` (utilisé ici : lit les fichiers locaux sans dépôt Git imbriqué).

### Côté client

- Dépendance `spring-cloud-starter-config`.
- Le fichier local du microservice garde uniquement ce qui est nécessaire **avant** de joindre le Config Service : `spring.application.name`, `server.port`, et l'import :

```properties
spring.config.import=optional:configserver:http://localhost:9999
```

- `spring.cloud.config.enabled` est `true` par défaut ; il faut le laisser activé (sinon l'import est ignoré).
- Tout le reste (datasource, paramètres métier, endpoints actuator, etc.) est déplacé dans `config-repo`.

### Lire la configuration dans le code

1. Avec `@Value` :

```java
@Value("${global.params.p1}")
private String p1;
```

2. Avec un **record** et `@ConfigurationProperties` (plus élégant, injection groupée par préfixe) :

```java
@ConfigurationProperties(prefix = "customer.params")
public record CustomerConfigParams(int x, int y) {}
```

Activé par `@EnableConfigurationProperties(CustomerConfigParams.class)`.
Rappel : un `record` est immuable (attributs privés finaux, pas de setters).

### Configuration à chaud

1. Modifier une valeur dans `config-repo`, puis `git add` et `git commit` (nouvelle version de la configuration).
2. Prévenir le microservice : `POST http://localhost:8081/actuator/refresh`.
3. Le bean annoté `@RefreshScope` est recréé et réinjecte les nouvelles valeurs.
4. Il faut exposer l'endpoint : `management.endpoints.web.exposure.include=health,refresh` (par défaut seul `health` est exposé ; `*` expose tout mais est déconseillé).
5. Dans ce projet : `eureka.client.refresh.enable=false` évite une erreur du client Eureka pendant le refresh.
6. En production, ce refresh est automatisé par un pipeline CI/CD (Jenkins, etc.) ou un script qui appelle tous les services après un commit de configuration.

### Bonnes pratiques

- Ne **jamais** mettre les secrets (mots de passe, clés) dans le dépôt de configuration : il est lisible par tous les collaborateurs. On utilise un coffre-fort comme **HashiCorp Vault** (le microservice interroge le Config Server pour la config non sensible et Vault pour les secrets).
- En production, utiliser un dépôt Git distant (GitHub/GitLab) et généralement privé.
- En Docker, on remplace `localhost` par le nom du conteneur ou une variable d'environnement.

---

## 7. Gateway : routage statique et dynamique

- Dépendance : `spring-cloud-starter-gateway-server-webflux` + `eureka-client`.
- **Routage statique dans `application.yml`** :

```yaml
- id: r1
  uri: lb://CUSTOMER-SERVICE
  predicates:
    - Path=/customers/**
```

  - `Path=/...` : prédicat (condition de routage).
  - `lb://NOM-SERVICE` : la Gateway demande l'adresse à Eureka et fait le **load balancing**.

- **Routage statique en Java** : bean `RouteLocator` construit avec `RouteLocatorBuilder` (alternative au YAML).
- **Routage dynamique** : sans déclarer chaque route, bean `DiscoveryClientRouteDefinitionLocator` construit une route par service enregistré : `/<NOM-SERVICE>/**`.
- Les noms de services sont en majuscules dans Eureka (`CUSTOMER-SERVICE`).
- **Load balancing** : par défaut **Round Robin** (à tour de rôle). Toutes les instances sont considérées équivalentes ; on peut configurer un autre algorithme.
- La Gateway joue deux rôles : **routage** et **équilibrage de charge**.

---

## 8. Design patterns et bonnes pratiques

Patterns déjà utilisés :
- **Service Discovery** (Eureka)
- **API Gateway** (Spring Cloud Gateway)
- **API Composition / Aggregator** (Billing compose une facture à partir de plusieurs services)
- **Repository** (Spring Data JPA)
- **Declarative REST Client** (Open Feign)
- **Circuit Breaker** (Resilience4j)
- **Externalized Configuration** (Spring Cloud Config)

Pour respecter les bonnes pratiques, le contrôleur web ne devrait pas appeler directement les repositories : il faut une **couche métier (service)** entre la couche web et la couche DAO. Les patterns métier sont alors codés manuellement, alors que les patterns techniques (web, DAO, sécurité, découverte) sont fournis par les frameworks.

---

## 9. Résumé des tests validés

1. Les 5 services sont visibles `UP` dans Eureka.
2. Le Config Service renvoie la configuration par service et par profil (`default`, `dev`, `prod`).
3. `testConfig1` et `testConfig2` prouvent que la configuration est chargée depuis le Config Service.
4. `GET /api/bills/1` montre l'agrégation : facture (H2 locale) + client (Feign) + produits (Feign).
5. Via la Gateway (`:8888`), `/api/bills/1` renvoie la même facture complète.
6. `POST /actuator/refresh` met à jour une valeur de configuration à chaud.
7. En arrêtant `customer-service` et `inventory-service`, la facture reste disponible avec les valeurs de repli du Circuit Breaker.
