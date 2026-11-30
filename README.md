# Finance Manager (сервер + клиент)

Консольное приложение для управления личными финансами. **Сервер** хранит данные в памяти, ведёт логи и сохраняет данные в файлы. **Клиент** это консольный интерфейс. Запускаются отдельно, клиентов может быть несколько.

## Возможности
- Регистрация и вход по логину и паролю (пароль хранится как соленый хеш PBKDF2), несколько пользователей.
- Кошелёк привязан к пользователю: баланс и все операции.
- Доходы, расходы, бюджеты по категориям (установка, изменение, удаление), переименование категорий.
- Статистика: общие суммы, суммы по категориям, остаток бюджета; выборка по нескольким категориям и по периоду; вывод в терминал или в файл.
- Оповещения: бюджет превышен, использовано 80% бюджета, расходы больше доходов, нулевой баланс.
- Сохранение кошелька в `data/wallets/<login>.json` при выходе, загрузка при входе.
- Экспорт кошелька в JSON и импорт из JSON.

## Требования и сборка
JDK 11+ и Maven 3.8+. Единственная внешняя библиотека: Gson (Maven скачивает её сам, она входит в jar).
```
mvn clean package
```
Результат (два артефакта из одного проекта):
- `target/app-1.0-server.jar`
- `target/app-1.0-client.jar`

Сборка без тестов: `mvn clean package -DskipTests`.

## Запуск
Аргументы не нужны. Сервер (терминал 1):
```
java -jar target/app-1.0-server.jar
```
Клиент (терминалы 2, 3, ...):
```
java -jar target/app-1.0-client.jar
```
Остановка сервера: Ctrl+C (кошельки вошедших пользователей сохраняются). Если кириллица в консоли Windows отображается неверно, выполните `chcp 65001`.

## Конфигурация (`config.properties`)
Один файл для сервера и клиента. Если в рабочей папке лежит `config.properties`, он заменяет встроенный.

| Параметр | Кто использует | Назначение |
|---|---|---|
| server.host, server.port | сервер | адрес и порт |
| data.dir | сервер | папка с данными (`users.json`, `wallets/`) |
| password.min.length | сервер | минимальная длина пароля |
| budget.warning.percent | сервер | порог предупреждения о бюджете, % |
| server.url | клиент | адрес сервера |

## Команды клиента
Значения с пробелами берутся в кавычки: `"Коммунальные услуги"`.
```
register <login> <password>     регистрация
login <login> <password>        вход (загружает кошелёк)
logout                          сохранить кошелёк и выйти из аккаунта
income <category> <amount>      добавить доход
expense <category> <amount>     добавить расход
budget <category> <amount>      установить или изменить бюджет
budget-remove <category>        удалить бюджет
rename-category <old> <new>     переименовать категорию
balance                         баланс
history                         все операции
report [--cat a,b] [--from yyyy-MM-dd] [--to yyyy-MM-dd] [--file path]
export <file.json>              экспорт кошелька в локальный файл
import <file.json>              заменить кошелёк снимком JSON
help / exit
```
Файлы (`--file`, `export`, `import`) создаются и читаются на компьютере клиента.

Пример:
```
> register alice secret1
> login alice secret1
> income Salary 60000
> budget "Public utilities" 2500
> expense "Public utilities" 3000
Expense added: Public utilities 3000
[ALERT] Budget exceeded for 'Public utilities': spent 3,000.00 of 2,500.00 (over by 500.00)
> report --cat "Public utilities,Taxi"
Category not found: Taxi
Total income: 0.00
Total expenses: 3,000.00
Expenses by category:
  Public utilities: 3,000.00
Budgets by category:
  Public utilities: budget 2,500.00, remaining -500.00
> report --from 2025-03-01 --file reports/march.txt
> exit
```
Сообщения программы на английском.

## Архитектура
Один Maven-проект, четыре пакета:

| Пакет | Роль |
|---|---|
| `common` | `Tokenizer` (разбор команд с кавычками), `Settings` (чтение конфига) |
| `core` | домен и логика: `Wallet`, `Transaction`, `AuthService`, `WalletService`; интерфейсы хранилищ. Ни от чего не зависит |
| `server` | `storage` (JSON-файлы), `command` (`CommandProcessor`), `session` (`SessionManager`), `http` (`HttpApi`), `ServerMain` |
| `client` | `TerminalClient` (цикл команд, локальные файлы), `ApiClient` (HTTP), `ClientMain` |

Два jar собирает shade-плагин: в серверный не входит пакет `client`, в клиентский не входит `server`.

Протокол (HTTP, JSON, только POST): `POST /session` возвращает токен, `POST /exec` принимает `{token, line, payload}` и возвращает `{output, ok, finished}`.

Решения:
- Кто вошёл, хранится на сервере в сессии клиента.
- Команды всех клиентов выполняются под одной блокировкой, данные в памяти не портятся.
- Деньги хранятся в `BigDecimal`, не более 2 знаков после запятой.
- Пароли идут по HTTP без шифрования, поэтому сервер по умолчанию слушает только `127.0.0.1`.
- Без `exit`, `logout` или Ctrl+C на сервере несохранённые изменения теряются.

## Тестирование
```
mvn test              # 36 тестов
mvn spotless:check    # форматирование
mvn spotless:apply    # автоисправление
```
Unit-тесты (`common`, `core`), хранилище и команды с реальными файлами (`server`), сквозные сценарии с настоящим сервером и клиентами, включая перезапуск сервера (`client`).

## CI
GitHub Actions: Spotless, сборка и тесты на Java 11. Стиль задаёт `.editorconfig`.
