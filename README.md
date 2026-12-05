## Проект «Разработка ORM-библиотеки для Java-приложений»

Цель: разработка библиотеки для сохранения Java-объектов в реляционной базе данных, отображение объектов в таблицах, управление состоянием сущностей и транзакциями

## Структура проекта

- `orm-core` — ORM-библиотека
- `application` — приложение, использующее `orm-core`
- Корневой `pom.xml` объединяет модули и задаёт общие настройки сборки

## Окружение

- JDK 26+ с поддержкой компиляции для Java 26
- Maven 3.9+
- Запущенный Docker с Docker Compose

Версии JDBC-драйвера PostgreSQL, JUnit Jupiter и Testcontainers заданы в корневом `pom.xml`.
В `application` драйвер подключён для выполнения, в `orm-core` — для тестов

## Аннотации и метаданные

Собственные аннотации из пакета `ru.otus.java.pro.orm.annotation`:

- `@Entity(name = "products")` — имя таблицы; по умолчанию используется простое имя класса
- `@Id` — единственное поле-идентификатор типа `Long`
- `@Column(name = "product_name")` — имя столбца; по умолчанию используется имя поля

Пример разметки:

```java
@Entity(name = "products")
public class Product {
    @Id
    private Long id;
    @Column(name = "product_name")
    private String name;
}
```

Чтение через `ru.otus.java.pro.orm.metadata.EntityMetadataReader` не требует БД