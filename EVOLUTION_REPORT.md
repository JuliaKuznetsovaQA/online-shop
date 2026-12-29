# Отчёт по эволюции проекта `online-shop`: от монолита к Kubernetes

Проект разделён по веткам Git в соответствии с этапами эволюции архитектуры:
* `main` — исходный монолит (зафиксирован для сдачи в институт).
* `stage-1-modular-monolith` — Этап 1: Модульный монолит и миграции БД через Liquibase.
* `stage-2-sync-service` — Этап 2: Вынос `catalog-service` на Gradle и синхронная интеграция по REST.
* `stage-3-kafka-events` — Этап 3: Вынос `notification-service` и событийная интеграция на Apache Kafka.
* `stage-4-k8s` — Этап 4: Оркестрация и масштабирование реплик в Kubernetes (`minikube`).

---

## Этап 1. Модульный монолит (`stage-1-modular-monolith`)

### Что сделано
1. **Доменная нарезка пакетов и изоляция границ:**
    * Плоская техническая структура (`controllers`, `services`, `repositories`, `models`) перестроена в 4 изолированных бизнес-модуля: `auth`, `catalog`, `sales`, `notification` + `shared.events`.
    * Взаимодействие между модулями переведено строго на публичные контракты (`api`: `UserApi`, `CatalogApi` + immutable DTO-рекорды) и доменные события (`OrderCreatedEvent`).
    * Внутренние классы и репозитории скрыты в `internal`-пакетах с `package-private` модификаторами; отсутствие кросс-модульных импортов подтверждено проверкой `git grep "\.internal\." src/main/java`.
2. **Разрыв связей на уровне БД и миграции Liquibase:**
    * Из сущностей `Order` и `OrderItem` удалены объектные JPA-связи (`@ManyToOne`) на `User` и `Product` — заменены на скалярные идентификаторы (`userId`, `productId`) и исторические снимки данных (`userEmail`, `productTitle`).
    * Подключён **Liquibase** (`spring-boot-starter-liquibase`), `ddl-auto` переведён в режим `validate`.
3. **Устранение техдолга:**
    * Исправлено двойное хэширование пароля в `UserController` за счёт выделения `UserEditDto` (с сохранением механизма *Dirty Checking* Hibernate).
    * Устранена утечка ленивых прокси-объектов в `OrderCreatedEvent` при работе в фазе `AFTER_COMMIT` (передаются плоские данные вместо сущности `Order`).
    * `DataInitializer` разделён по модулям (`AuthDataInitializer`, `CatalogDataInitializer`), отключён в тестовом профиле (`@Profile("!test")`), а объём генерации вынесен в `app.seed.products-count`.

---

## Этап 2. Вынос `catalog-service` и синхронный REST (`stage-2-sync-service`)

### Архитектурное обоснование выбора модуля
1. **Почему вынесли именно `catalog-service` первым:**
    * **Нулевые исходящие зависимости:** модуль находится в самом низу графа зависимостей и не вызывает другие модули.
    * **Асимметрия нагрузки (Read-heavy):** поиск и фильтрация по 100 000 товаров создают основную нагрузку на CPU и БД, поэтому каталог первым требует независимого масштабирования.
    * **Чёткое владение данными:** таблицы `products` и `categories` не имеют обратных ссылок от заказов.
2. **Trade-offs (что приобрели и что потеряли):**
    * *Приобрели:* независимый деплой на отдельном стеке (**Gradle Groovy**, Spring Boot 4, Java 25), собственную БД (`catalog_db` — паттерн *Database per Service*), изоляцию сбоев поиска от авторизации и истории заказов.
    * *Потеряли:* единую ACID-транзакцию БД между созданием заказа и списанием остатка, а также получили сетевую задержку (`latency`) и зависимость от доступности сети.
3. **Почему здесь уместен синхронный HTTP-вызов:**
    * При открытии корзины и оформлении заказа пользователю требуется мгновенное подтверждение актуальной цены и наличия остатка на складе в реальном времени (сценарий *Request-Response*).

### Что сделано
* Создан самостоятельный сервис `catalog-service` (порт `8082`, БД `catalog_db` на порту `5434`, REST API `/api/v1/products/**` с возвратом `200 OK`, `404 Not Found`, `409 Conflict`, интеграционные тесты на `MockMvc`).
* В `online-shop` локальные репозитории товаров заменены на `HttpCatalogClient` поверх `RestClient` с явно заданными таймаутами (`connectTimeout = 1000 мс`, `readTimeout = 2000 мс`).
* Устранена проблема двойного URL-кодирования кириллицы при передаче query-параметров через `UriComponentsBuilder`.

### Эксперимент: демонстрация боли синхронного вызова

| Сценарий | Состояние `catalog-service` | Поведение `online-shop` | Время ответа |
| :--- | :--- | :--- | :--- |
| Штатная работа | `Up` (порт `8082`) | Каталог открывается, заказ оформляется, остаток в `catalog_db` уменьшается | ~30–70 мс |
| Падение контейнера | `docker stop catalog_app` | Страница `/products` и оформление заказа падают с `500` (`ConnectException: Connection refused`), при этом `/login` и `/orders/history` продолжают работать | ~10–50 мс |
| Зависание сервиса | `docker pause catalog_app` | TCP-порт открыт, но ответ не приходит; запрос блокирует поток и падает по `readTimeout` | **~2000 мс** (ровно по таймауту) |

---

## Этап 3. Событийная интеграция на Apache Kafka (`stage-3-kafka-events`)

### Что сделано
* Развёрнут брокер **Apache Kafka 3.9.0 в режиме KRaft** (без ZooKeeper, 3 партиции на топик `order-created-events`) и **Kafka UI** (`http://localhost:8090`).
* Модуль `notification` вынесен в отдельный микросервис `notification-service` (порт `8083`, Gradle) со своей БД `notification_db` (порт `5435`) и таблицей идемпотентности `processed_events`.
* В `online-shop` настроен надёжный продюсер (`acks=all`, `enable.idempotence=true`), публикующий `OrderCreatedEvent` (с уникальным `eventId` и ключом `orderId` для сохранения порядка внутри партиции) в фазе `AFTER_COMMIT`.
* Решена проблема маршрутизации `KAFKA_ADVERTISED_LISTENERS` в Docker путём объединения контейнеров в общую сеть (`kafka:9092` для контейнеров, `localhost:29092` для локальной разработки).

### Эксперименты по гарантиям доставки

| Гарантия доставки | Конфигурация и имитация сбоя | Наблюдаемый результат | Вывод |
| :--- | :--- | :--- | :--- |
| **1. At-Most-Once** *(возможна потеря)* | Вызов `ack.acknowledge()` **до** бизнес-логики + `RuntimeException` во время отправки письма | Оффсет ушёл в `__consumer_offsets` (`Lag = 0`), чек не отправился; после рестарта событие **потеряно навсегда** | Коммит до завершения обработки недопустим для критичных событий |
| **2. At-Least-Once** *(возможен дубль)* | `ack-mode=manual`, проверка `existsById` отключена, падение **после** отправки письма, но **до** `ack.acknowledge()` | `DefaultErrorHandler` 9 раз перемотал оффсет назад (`Seeking to offset 1`) — чек по заказу #11 отправился **10 раз** | Ручной коммит защищает от потерь, но при сбоях неизбежно порождает дубликаты |
| **3. Effectively-Once** *(идемпотентность)* | Включена проверка `processedEventRepository.existsById(eventId)` + повторная отправка копии JSON заказа #8 через Kafka UI | В логах зафиксировано `[KAFKA CONSUMER - DUPLICATE SKIPPED]`, повторное письмо не ушло | Надёжная обработка в Kafka = `At-Least-Once` на уровне брокера + **идемпотентный консьюмер** |

---

## Этап 4. Развёртывание и масштабирование в Kubernetes (`stage-4-k8s`)

### Что сделано
* В сервисы подключён **Spring Boot Actuator** (`/actuator/health/readiness` и `/actuator/health/liveness`).
* Собраны локальные образы `:1.0` внутри кластера `minikube` (`minikube image build`).
* В директории `k8s/` описаны декларативные манифесты в изолированном namespace `online-shop` (всего **9 подов**):
    * `00-namespace-config.yaml` — `Namespace`, `ConfigMap` (`APP_SEED_PRODUCTS_COUNT: "100"`), `Secret` (пароли БД).
    * `01-postgres.yaml` — 3 `StatefulSet` (`online-db`, `catalog-db`, `notification-db`) с `PersistentVolumeClaim` и внутренними `Service`.
    * `02-kafka.yaml` — `StatefulSet` `kafka` (KRaft, 3 партиции) и `Service` `kafka:9092`.
    * `03-microservices.yaml` — `Deployment` с **`replicas: 2`** для `catalog-service` и `notification-service`, лимитами ресурсов (`requests`/`limits`) и health-пробами.
    * `04-online-shop.yaml` — `Deployment` (`replicas: 1`) и `Service` типа **`NodePort` (`30081`)**.

### Эксперименты в кластере Kubernetes (`minikube`)
1. **Распределение партиций Kafka между репликами (`notification-service`, `replicas: 2`):**
    * При 3 партициях топика `order-created-events` Kafka автоматически распределила нагрузку внутри `notification-service-group`: под `6vxqk` получил партицию `2` (обработал заказы #2, #3), под `jhrtg` получил партиции `0` и `1` (обработал заказы #1, #4). Дублей и потерь не возникло.
2. **Балансировка HTTP-трафика (`catalog-service`, `replicas: 2`):**
    * Выявлена особенность балансировки L4 (`kube-proxy`): при последовательных запросах из одной вкладки браузера `RestClient` переиспользует открытое TCP-соединение (HTTP Keep-Alive), направляя запросы на один под (`msmwx`); новые TCP-соединения балансируются между обеими репликами.
3. **Самовосстановление (*Self-Healing*) и потребление ресурсов (`kubectl top pods`):**
    * Суммарное потребление кластера составило ~2.4 ГБ RAM (по 285–350 МБ на каждый Java-под при лимите `768Mi`).
    * После принудительного удаления пода `kubectl delete pod catalog-service-7b675b85bc-msmwx` контроллер `ReplicaSet` за **31 секунду** поднял замену (`mnbmq` -> `1/1 Running`) без деградации работы магазина.
