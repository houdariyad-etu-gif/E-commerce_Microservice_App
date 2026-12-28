# E-commerce Microservice App

Activité Pratique N°2 : Implémentation d'une architecture microservices avec **Spring Boot 4.1.1**, **Spring Cloud 2025.1.3** et **Java 21**.

Application e-commerce découpée en microservices : gestion des clients (customer), des produits (inventory), des factures (billing), avec découverte de services (Eureka), passerelle (Gateway), configuration centralisée (Config Service) et tolérance aux pannes (Resilience4j Circuit Breaker).

---

## Architecture

```mermaid
flowchart LR
    Client([Client HTTP]) --> GW[Gateway Service<br/>:8888]
    GW -->|/customers/**| CS[Customer Service<br/>:8081]
    GW -->|/products/**| IS[Inventory Service<br/>:8082]
    GW -->|/api/bills/**| BS[Billing Service<br/>:8083]
    GW -.->|/CUSTOMER-SERVICE/**| CS
    GW -.->|/INVENTORY-SERVICE/**| IS

    BS -->|Open Feign + Circuit Breaker| CS
    BS -->|Open Feign + Circuit Breaker| IS

    DS[Discovery Service<br/>Eureka :8761] --- GW
    DS --- CS
    DS --- IS
    DS --- BS
    DS --- CFG[Config Service<br/>:9999]

    CS -->|spring.config.import| CFG
    IS -->|spring.config.import| CFG
    BS -->|spring.config.import| CFG
    CFG --> REPO[(config-repo)]

    CS --- DB1[(H2 customers-db)]
    IS --- DB2[(H2 products-db)]
    BS --- DB3[(H2 bills-db)]
```

### Microservices

| Microservice | Port | Rôle | Points clés |
|---|---|---|---|
| `discovery-service` | 8761 | Serveur d'annuaire (Eureka) | Les services s'enregistrent et se découvrent par leur nom |
| `config-service` | 9999 | Serveur de configuration centralisée | Lit `config-repo` et sert la configuration par service et par profil |
| `customer-service` | 8081 | Gestion des clients | Spring Data JPA + Spring Data REST (`/customers`) |
| `inventory-service` | 8082 | Gestion des produits | Spring Data JPA + Spring Data REST (`/products`) |
| `billing-service` | 8083 | Gestion des factures | Open Feign vers customer et inventory, Circuit Breaker Resilience4j |
| `gateway-service` | 8888 | Passerelle d'entrée | Routage statique (`application.yml`) et dynamique (Eureka), load balancing `lb://` |

### Communication entre microservices

- Les données locales (factures, lignes de facture) sont lues avec **Spring Data JPA**.
- Les données distantes (client, produit) sont lues avec **Open Feign** :
  - `CustomerRestClient` → `customer-service`
  - `InventoryServiceRestClient` → `inventory-service`
- Chaque appel Feign est protégé par un **Circuit Breaker Resilience4j** avec une méthode de repli (fallback) :
  - client par défaut : `Default Customer` / `default@gmail.com`
  - produit par défaut : `name = null`, `price = 0`, `quantity = 0`

La facture complète renvoyée par `GET /api/bills/{id}` est donc assemblée à partir de trois bases de données différentes.

---

## Configuration centralisée (`config-repo`)

Le dossier `config-repo` contient la configuration externalisée :

| Fichier | Contenu |
|---|---|
| `application.properties` | Propriétés communes : `global.params.p1/p2`, console H2, découverte Eureka, endpoints actuator, `eureka.client.refresh.enable=false` |
| `customer-service.properties` | `customer.params.x/y`, URL de la base `customers-db` |
| `customer-service-dev.properties` / `-prod.properties` | Surcharge de `customer.params.x/y` selon le profil |
| `inventory-service*.properties` | URL de la base `products-db` |
| `billing-service*.properties` | URL de la base `bills-db` |

Chaque microservice ne garde dans son fichier local que son nom, son port et l'import du serveur de configuration :

```properties
spring.application.name=customer-service
server.port=8081
spring.config.import=optional:configserver:http://localhost:9999
```

Le `Config Service` lit `config-repo` avec le profil `native` (fichiers locaux versionnés dans Git). Pour utiliser un dépôt Git distant, remplacer dans `config-service/src/main/resources/application.properties` :

```properties
spring.cloud.config.server.git.uri=https://github.com/utilisateur/config-repo.git
```

---

## Démarrage du projet

Prérequis : Java 21 et Maven.

Respecter l'ordre de démarrage (le Billing Service appelle Customer et Inventory au démarrage pour créer les factures) :

```bash
cd discovery-service && mvn spring-boot:run   # 1. Eureka :8761
cd config-service    && mvn spring-boot:run   # 2. Config :9999
cd customer-service  && mvn spring-boot:run   # 3. Customers :8081
cd inventory-service && mvn spring-boot:run   # 4. Products :8082
cd billing-service   && mvn spring-boot:run   # 5. Bills :8083
cd gateway-service   && mvn spring-boot:run   # 6. Gateway :8888
```

---

## Endpoints de test

| URL | Description |
|---|---|
| `http://localhost:8761/` | Tableau de bord Eureka (services enregistrés) |
| `http://localhost:9999/customer-service/default` | Configuration de customer-service (profil par défaut) |
| `http://localhost:9999/customer-service/dev` | Configuration avec le profil `dev` (`x=88`, `y=99`) |
| `http://localhost:9999/customer-service/prod` | Configuration avec le profil `prod` (`x=33`, `y=44`) |
| `http://localhost:8081/customers` | Liste des clients (Spring Data REST) |
| `http://localhost:8081/testConfig1` | Test `@Value` : `global.params.p1` et `p2` |
| `http://localhost:8081/testConfig2` | Test `@ConfigurationProperties` : `customer.params.x` et `y` |
| `http://localhost:8082/products` | Liste des produits (Spring Data REST) |
| `http://localhost:8083/bills` | Liste des factures (Spring Data REST) |
| `http://localhost:8083/api/bills/1` | Facture complète (client + produits enrichis via Open Feign) |
| `http://localhost:8888/api/bills/1` | Facture via la Gateway (route statique) |
| `http://localhost:8888/CUSTOMER-SERVICE/customers` | Route dynamique via Eureka |
| `POST http://localhost:8081/actuator/refresh` | Recharge la configuration à chaud sans redémarrer |

---

## Captures d'écran

### 1. Tableau de bord Eureka : les 5 microservices sont enregistrés

![Tableau de bord Eureka](docs/screenshots/01-eureka-dashboard.png)

### 2. Config Service : configuration de customer-service (profil par défaut)

![Config Service](docs/screenshots/02-config-service.png)

Le serveur renvoie les propriétés de `application.properties` (communes) et de `customer-service.properties`.

### 3. Customer Service : liste des clients

![Customer Service](docs/screenshots/03-customer-service.png)

Spring Data REST expose les clients avec leur `id` (configuré via `RepositoryRestConfigurer`).

### 4. Test de configuration avec `@Value`

![Test config 1](docs/screenshots/04-customer-config-test1.png)

### 5. Test de configuration avec `@ConfigurationProperties` (record)

![Test config 2](docs/screenshots/05-customer-config-test2.png)

### 6. Billing Service : facture complète via Open Feign

![Billing Service](docs/screenshots/06-billing-service-openfeign.png)

Les données de la facture viennent de `bills-db`, le client de `customer-service` et les produits de `inventory-service`.

### 7. Tolérance aux pannes : fallback du Circuit Breaker

![Circuit Breaker fallback](docs/screenshots/07-circuit-breaker-fallback.png)

Customer Service et Inventory Service sont arrêtés : la facture est toujours renvoyée avec le client par défaut et des produits vides, sans erreur 500.

### 8. Gateway : routage de la facture

![Gateway routing](docs/screenshots/08-gateway-routing.png)

La requête passe par la Gateway (`:8888`), qui résout `BILLING-SERVICE` via Eureka.

---

## Tests réalisés

- Les 6 modules compilent (`mvn -DskipTests compile`).
- Démarrage complet de l'architecture : 5 services `UP` dans Eureka.
- `GET /api/bills/1` : facture enrichie (client `Riyad` + 3 produits).
- `GET /customers` et `GET /products` via la Gateway : `200`.
- `GET /api/bills/1` via la Gateway : `200`.
- `POST /actuator/refresh` après modification de `global.params.p1` : la valeur change à chaud (`456` → `777`) sans redémarrage.
- Arrêt de `customer-service` : fallback `Default Customer` (HTTP 200).
- Arrêt de `inventory-service` : produits par défaut `name=null, price=0, quantity=0` (HTTP 200).

---

## Auteur

**Houda Riyad** — ENSET Mohammedia, S3 — Systèmes Parallèles et Distribués.
