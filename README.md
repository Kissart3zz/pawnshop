
## Запуск приложения
1. Создать файл `.env` рядом с `pom.xml`.

2. Вставить в файл `.env` следующие строки:

   
   DB_PASSWORD=your_db_password
   ADMIN_PASSWORD=your_admin_password
   

3. Выполнить в терминале:

   
   docker compose up --build -d


4. Открыть приложение в браузере:

   http://localhost:8080

## Вход в систему

Логин администратора: admin

Пароль: указанный в ADMIN_PASSWORD.



## Тестирование

Для запуска всех тестов выполнить:

./mvnw clean verify

Для просмотра отчета JaCoCo:

open target/site/jacoco/index.html


## Управление Docker

Запуск и сборка приложения:

docker compose up --build -d

Проверка состояния контейнеров:

docker compose ps

Просмотр логов приложения:

docker compose logs app

Остановка приложения:

docker compose down




## Swagger

После запуска приложения открыть:

http://localhost:8080/swagger-ui/index.html

Для выполнения запросов нажать Authorize и ввести
логин и пароль администратора.

Доступные запросы:
- GET /api/pledges - получение всех залогов.
- GET /api/pledges/{id} - получение залога по ID.



