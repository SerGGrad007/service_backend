# Билеты в кинотеатр

Kotlin, Spring Boot, PostgreSQL, Flyway и JdbcClient. У одного места на конкретном сеансе может быть один активный билет. После возврата билет остаётся в истории, а место снова можно купить. Контракт находится в [openapi.yaml](openapi.yaml).

## Запуск

Установите JDK 21, укажите его в JAVA_HOME и запустите Docker Desktop. Из корня свежего клона в PowerShell выполните:

```powershell
docker compose up -d --wait db
.\gradlew.bat bootRun
```

В Linux и macOS используйте ./gradlew bootRun. PostgreSQL слушает локальный порт 5432, приложение — 8080. При занятом порте базы задайте $env:DB_PORT = "5433" перед обеими командами. Flyway при первом старте создаёт таблицы и места A1, A2, A3 на сеансе 1. Данные хранятся в именованном томе Compose.

Во втором окне PowerShell:

```powershell
curl.exe -i "http://localhost:8080/tickets?limit=10"
'{"screeningId":1,"seatNumber":"A1","customerEmail":"student@example.com"}' | curl.exe -i -H "Content-Type: application/json" --data-binary "@-" http://localhost:8080/tickets
```

При свободном A1 второй запрос возвращает 201 и адрес в заголовке Location. Подставьте полученный номер вместо 42:

```powershell
curl.exe -i http://localhost:8080/tickets/42
curl.exe -i -X POST http://localhost:8080/tickets/42/refunds
```

Повторный возврат даёт 409. Повтор покупки занятого места тоже даёт 409 с другим полем type. PostgreSQL обеспечивает это частичным уникальным индексом по сеансу и месту для строк ACTIVE.

## Проверки

```powershell
.\gradlew.bat test bootJar
docker compose up -d --wait db
python scripts/scenarios.py
```

Три JUnit-теста проверяют пагинацию без Spring и базы. Для сценариев нужен Python 3, свободный порт 18080 и база со свободными A1–A3 на сеансе 1. Скрипт сам запускает jar и перезапускает только приложение. Он проверяет покупку и возврат A1, сохранение билета A2 после перезапуска и параллельную покупку A3 двумя клиентами. Для A3 он обходит страницы активных билетов и сверяет номер с ответом 201. При успешном завершении созданные билеты остаются в истории со статусом REFUNDED.

## CI

[Запуски Cinema tickets CI](https://github.com/SerGGrad007/service_backend/actions/workflows/ci.yml) · [Успешные запуски на main](https://github.com/SerGGrad007/service_backend/actions/workflows/ci.yml?query=branch%3Amain+is%3Asuccess)

[Успешный запуск CI](https://github.com/SerGGrad007/service_backend/actions/runs/51421771523)

После push GitHub Actions выполняет ./gradlew test bootJar и три сценария с PostgreSQL. Прямая ссылка на конкретный успешный запуск выводится в его Job summary.
