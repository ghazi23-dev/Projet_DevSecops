# SecureTask API : un pipeline DevSecOps de A à Z

[![DevSecOps Pipeline](https://github.com/ghazi23-dev/Projet_DevSecops/actions/workflows/ci.yml/badge.svg)](https://github.com/ghazi23-dev/Projet_DevSecops/actions/workflows/ci.yml)
[![Quality Gate](https://sonarcloud.io/api/project_badges/measure?project=ghazi23-dev_Projet_DevSecops&metric=alert_status)](https://sonarcloud.io/summary/new_code?id=ghazi23-dev_Projet_DevSecops)
[![Security Rating](https://sonarcloud.io/api/project_badges/measure?project=ghazi23-dev_Projet_DevSecops&metric=security_rating)](https://sonarcloud.io/summary/new_code?id=ghazi23-dev_Projet_DevSecops)
[![Docker Hub](https://img.shields.io/docker/v/ghazi24/securetask-api?label=Docker%20Hub&sort=date)](https://hub.docker.com/r/ghazi24/securetask-api)

Projet de fin de module DevSecOps. Il prolonge le TP3 (SonarCloud) et le TP4 (Prometheus / Grafana),
et ajoute la détection de secrets, l'analyse des vulnérabilités, la conteneurisation et la publication automatique.

L'application est volontairement simple (une API REST de gestion de tâches en Spring Boot) :
**le sujet, c'est le pipeline qui la construit, la vérifie, la publie et la surveille.**

---

## Le problème de départ

> « Sur ma machine, ça marche. »

| Problème | Solution dans ce projet | Outil |
|---|---|---|
| L'application ne tourne que sur le PC du développeur | Le code **et** son environnement sont emballés dans une image | Docker (multi-stage) |
| Les dépendances s'installent à la main | Installation automatique, en CI comme dans l'image | Maven + GitHub Actions |
| Un secret (jeton, mot de passe) est commité par erreur | Scan de tout l'historique Git à chaque push | Gitleaks |
| Code fragile ou vulnérable | Analyse statique + Quality Gate **bloquante** | SonarCloud |
| Librairie ou image de base vulnérable | Scan des dépendances et de l'image finale | Trivy |
| Partager l'application sans serveur cloud | Image publiée, lancée partout avec une commande | Docker Hub + Compose |
| Aucune visibilité une fois l'application lancée | Métriques, tableaux de bord, alertes | Prometheus + Grafana |

---

## Le pipeline

```mermaid
flowchart LR
    dev([git push]) --> gl

    subgraph J1["Job 1 : secrets"]
        gl[Gitleaks<br/>historique complet]
    end

    subgraph J2["Job 2 : code"]
        build[Build Maven<br/>+ 9 tests<br/>+ couverture JaCoCo] --> sonar[SonarCloud<br/>Quality Gate]
        sonar --> sca[Trivy<br/>dépendances]
    end

    subgraph J3["Job 3 : image"]
        img[docker build<br/>multi-stage] --> trivy[Trivy<br/>image]
        trivy --> smoke[Smoke test<br/>/actuator/health]
        smoke --> push[Push<br/>Docker Hub]
    end

    gl --> build
    sca --> img
    trivy -. rapport SARIF .-> sec[(Onglet<br/>Security GitHub)]
    push --> run([docker compose up<br/>App + Prometheus + Grafana])
```

**Chaque étape est une porte de sécurité :** si l'une échoue, les suivantes ne s'exécutent pas,
et **aucune image n'est publiée**. On détecte au plus tôt, là où corriger coûte le moins cher (*shift-left*).

| Job | Étape | Bloque si… |
|---|---|---|
| 1 | Gitleaks | un secret est trouvé dans n'importe quel commit |
| 2 | Build + tests | un des 9 tests échoue |
| 2 | SonarCloud | la Quality Gate échoue (`sonar.qualitygate.wait=true`) |
| 2 | Trivy (pom.xml) | une CVE CRITICAL/HIGH corrigeable touche une dépendance |
| 3 | Trivy (image) | une CVE CRITICAL/HIGH corrigeable touche l'image (système + librairies) |
| 3 | Smoke test | le conteneur ne démarre pas ou l'API ne répond pas |
| 3 | Push | uniquement sur `main`, jamais depuis une Pull Request |

---

## Les mesures de sécurité appliquées

**Pipeline**
- Permissions `contents: read` par défaut. Les droits supplémentaires sont accordés **job par job** (moindre privilège).
- Actions tierces **épinglées par SHA de commit** (un tag comme `@v3` peut être déplacé par un attaquant).
- Secrets uniquement dans GitHub Secrets, passés par variables d'environnement, **jamais** `${{ secrets.X }}` dans un `run:`.
- Jeton Docker Hub avec le minimum de droits (Read & Write, pas Delete).
- Dependabot ouvre chaque semaine une PR pour les nouvelles versions (Maven, images Docker, actions).

**Application**
- Validation de toutes les entrées (`@NotBlank`, `@Size`) : une donnée invalide est rejetée en 400.
- Actuator limité à `health`, `info` et `prometheus`. `/actuator/env` et `/actuator/heapdump` ne sont **pas** exposés,
  et un test le vérifie.
- Pas de stack trace renvoyée au client.

**Image Docker**
- Multi-stage : l'image finale ne contient ni Maven, ni JDK, ni code source.
- Correctifs de sécurité Alpine appliqués (`apk upgrade`).
- Exécution avec un utilisateur **non-root**, et `HEALTHCHECK` intégré.

**Supervision**
- Identifiants Grafana dans un `.env` non commité (pas de `admin/admin`), inscription désactivée.
- Source de données et dashboards **provisionnés par fichiers** : reproductibles, non modifiables depuis l'interface.
- 3 règles d'alerte : API injoignable, taux d'erreurs 5xx > 5 %, mémoire JVM > 90 %.

---

## Ce que le pipeline a réellement bloqué

L'historique des exécutions montre les portes en action :

| Run | Ce qui s'est passé | Correction |
|---|---|---|
| #4 | Un faux jeton GitHub, commité sur une branche, est détecté par **Gitleaks** en 7 s. Le build ne démarre pas. | PR fermée sans fusion |
| #6 | **SonarCloud** : sécurité notée C, car une action tierce était référencée par un tag déplaçable | Action épinglée par SHA → note A |
| #9 | **SonarCloud** : une nouvelle règle signale des secrets développés dans un `run:` | Passage par `env:` |
| #10 | **Trivy** : CVE-2026-124709 (OpenSSL) dans l'image de base officielle. L'image n'est pas publiée. | `apk upgrade` dans le Dockerfile |
| #11 | Push refusé : le jeton Docker Hub était en lecture seule | Nouveau jeton Read & Write |
| #12 | ✅ Tout est vert, image publiée | — |

---

## Lancer le projet

### L'API seule (aucune installation sauf Docker)
```bash
docker run -d -p 8080:8080 ghazi24/securetask-api:latest
curl http://localhost:8080/actuator/health        # {"status":"UP"}
curl http://localhost:8080/api/tasks              # []
```

### L'API + la supervision
```bash
cd monitoring
cp .env.example .env          # puis choisir un mot de passe Grafana dans .env
docker compose pull
docker compose up -d
```

| Service | URL |
|---|---|
| API | http://localhost:8080/api/tasks |
| Prometheus | http://localhost:9090 (cibles : `/targets`, alertes : `/alerts`) |
| Grafana | http://localhost:3001 (identifiants du `.env`) → dossier **SecureTask** |

Deux dashboards sont chargés automatiquement :
- **SecureTask - Vue DevSecOps** : santé, trafic, **signaux de sécurité** (validations refusées, tentatives d'accès à des routes inexistantes) et alertes actives ;
- **SecureTask API - Spring Boot (11378)** : le dashboard du TP4 (JVM, mémoire, CPU, HTTP).

### Développer en local
```bash
mvn clean verify                      # compile, lance les tests, rapport dans target/site/jacoco/
mvn spring-boot:run                   # API sur http://localhost:8080
docker build -t securetask-api:local .
```

### Endpoints de l'API

| Méthode | Route | Description |
|---|---|---|
| GET | `/api/tasks` | Lister les tâches |
| GET | `/api/tasks/{id}` | Lire une tâche (404 si absente) |
| POST | `/api/tasks` | Créer une tâche (`{"title": "...", "description": "...", "done": false}`) |
| PUT | `/api/tasks/{id}` | Modifier une tâche |
| DELETE | `/api/tasks/{id}` | Supprimer une tâche |

---

## Structure du dépôt

```
.github/
  workflows/ci.yml          pipeline DevSecOps (3 jobs)
  dependabot.yml            mises à jour automatiques des dépendances
src/                        API Spring Boot + tests
Dockerfile                  image multi-stage, non-root, healthcheck
.dockerignore               ce qui n'entre jamais dans l'image (.git, .env…)
monitoring/
  docker-compose.yml        app + Prometheus + Grafana
  prometheus/               configuration de collecte + règles d'alerte
  grafana/                  provisioning (source de données) + dashboards JSON
  .env.example              modèle des identifiants (le vrai .env n'est pas commité)
```

## Stack

Java 17 · Spring Boot 4.1 · Maven · JUnit 5 · JaCoCo · GitHub Actions · Gitleaks · SonarCloud · Trivy ·
Docker · Docker Hub · Prometheus 3.16 · Grafana 13.3 · Dependabot
