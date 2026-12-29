# Online Shop — Эволюция от монолита к микросервисам и Kubernetes

Учебный e-commerce проект на **Java 25** и **Spring Boot 4**, демонстрирующий поэтапный переход от монолитного приложения к распределённой микросервисной архитектуре с синхронным REST API, событийной интеграцией на Apache Kafka и оркестрацией в Kubernetes (`minikube`).

> **Подробный отчёт с замерами, архитектурными обоснованиями и результатами экспериментов по каждому этапу:** [EVOLUTION_REPORT.md](EVOLUTION_REPORT.md)

---

## Архитектура системы (текущий этап)

Система разделена на **3 независимых сервиса** со своими базами данных (паттерн *Database per Service*):

1. **`online-shop` (Maven, порт `8081`)** — входная точка (Thymeleaf UI), управление пользователями и аутентификацией (`auth`), корзина и оформление заказов (`sales`).
2. **`catalog-service` (Gradle, порт `8082`)** — каталог товаров и категорий, поиск с фильтрацией и пагинацией, резервирование остатков на складе. Общается с `online-shop` по **REST (HTTP)** через `RestClient` с явными таймаутами.
3. **`notification-service` (Gradle, порт `8083`)** — асинхронный консьюмер событий из **Apache Kafka** (топик `order-created-events`), отправка чеков, аудит-лог и защита от дублей (идемпотентность через таблицу `processed_events`).

### Структура веток в репозитории
* `main` — исходный монолит (зафиксирован для проверки в институте).
* `stage-1-modular-monolith` — модульный монолит (`auth`, `catalog`, `sales`, `notification`) и миграции БД через Liquibase.
* `stage-2-sync-service` — вынос `catalog-service` на Gradle и синхронная интеграция по REST.
* `stage-3-kafka-events` — вынос `notification-service` и асинхронная интеграция на Apache Kafka (KRaft).
* `stage-4-k8s` — декларативные манифесты Kubernetes (`k8s/`) и масштабирование реплик в `minikube`.

---

## Технологический стек

* **Backend:** Java 25, Spring Boot 4, Spring MVC, Spring Data JPA (Hibernate 7), Spring Security, Spring Boot Actuator
* **Сборка:** Maven (`online-shop`), Gradle Groovy DSL (`catalog-service`, `notification-service`)
* **Базы данных и миграции:** PostgreSQL 15, Liquibase, H2 (для интеграционных тестов)
* **Брокер сообщений:** Apache Kafka 3.9.0 (режим KRaft без ZooKeeper), Kafka UI
* **Инфраструктура и оркестрация:** Docker, Docker Compose, Kubernetes (`minikube`, `kubectl`)

---

## Запуск в Kubernetes (`minikube`)

Все манифесты находятся в директории [`k8s/`](k8s/) (namespace `online-shop`, 9 подов: 3 БД `StatefulSet`, `Kafka`, 2 реплики `catalog-service`, 2 реплики `notification-service`, `online-shop`):

1. **Запустить кластер и включить метрики:**
   ```bash
   minikube start --cpus=4 --memory=6144
   minikube addons enable metrics-server
   ```

2. **Собрать Docker-образы внутри `minikube` (в каждом из трёх проектов):**
   ```bash
   # В папке online-shop:
   ./mvnw clean package -DskipTests
   minikube image build -t online-shop:1.0 .

   # В папке catalog-service:
   ./gradlew clean bootJar
   minikube image build -t catalog-service:1.0 .

   # В папке notification-service:
   ./gradlew clean bootJar
   minikube image build -t notification-service:1.0 .
   ```

3. **Применить манифесты и дождаться готовности подов:**
   ```bash
   kubectl apply -f k8s/
   kubectl get pods -n online-shop -w
   ```

4. **Открыть веб-интерфейс магазина:**
   ```bash
   minikube service online-shop -n online-shop --url
   ```
   Учётная запись администратора по умолчанию: **`admin@shop.ru` / `admin123`**.

---

## Локальный запуск через Docker Compose

Каждый сервис также содержит собственный `docker-compose.yml` для запуска без Kubernetes:
* `online-shop`: `http://localhost:8081` (PostgreSQL на `5433`, pgAdmin на `8080`)
* `catalog-service`: `http://localhost:8082/api/v1/products` (PostgreSQL на `5434`)
* `notification-service`: `http://localhost:8083` (PostgreSQL на `5435`, Kafka на `29092`, Kafka UI на `8090`)
