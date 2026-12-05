package ru.otus.java.pro.orm.metadata;

import ru.otus.java.pro.orm.annotation.Column;
import ru.otus.java.pro.orm.annotation.Entity;
import ru.otus.java.pro.orm.annotation.Id;
import ru.otus.java.pro.orm.exception.MappingException;
import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.HashSet;
import java.util.Locale;
import java.util.Objects;
import java.util.Set;
import java.util.regex.Pattern;

public final class EntityMetadataReader {
    private static final int MAX_IDENTIFIER_LENGTH = 63;
    private static final Pattern IDENTIFIER = Pattern.compile("[A-Za-z_][A-Za-z0-9_]*");
    private static final Set<Class<?>> SUPPORTED_TYPES = Set.of(String.class, Long.class, long.class, Integer.class, int.class, Boolean.class, boolean.class, BigDecimal.class, LocalDate.class);

    public <T> EntityMetadata<T> read(Class<T> entityClass) {
        Objects.requireNonNull(entityClass, "entityClass");
        Entity entity = entityClass.getDeclaredAnnotation(Entity.class);

        if (entity == null) {
            throw invalid(entityClass, "@Entity is required");
        }

        validateClass(entityClass);

        String tableName = normalizeName(entity.name(), entityClass.getSimpleName(), entityClass, "table");
        var fields = new ArrayList<FieldMetadata>();
        var columnNames = new HashSet<String>();
        FieldMetadata idField = null;

        var declaredFields = Arrays.stream(entityClass.getDeclaredFields()).sorted(Comparator.comparing(Field::getName)).toList();

        for (Field field : declaredFields) {
            if (field.isSynthetic()) {
                continue;
            }

            int modifiers = field.getModifiers();
            boolean isId = field.isAnnotationPresent(Id.class);
            Column column = field.getAnnotation(Column.class);

            if (Modifier.isStatic(modifiers) || Modifier.isTransient(modifiers)) {
                if (isId || column != null) {
                    throw invalid(entityClass, "field '" + field.getName() + "' is static or transient and cannot have @Id or @Column");
                }

                continue;
            }

            if (Modifier.isFinal(modifiers)) {
                throw invalid(entityClass, "persistent field '" + field.getName() + "' must not be final");
            }

            if (!SUPPORTED_TYPES.contains(field.getType())) {
                throw invalid(entityClass, "unsupported type " + field.getType().getTypeName() + " for field '" + field.getName() + "'");
            }

            if (isId && field.getType() != Long.class) {
                throw invalid(entityClass, "@Id field '" + field.getName() + "' must have type java.lang.Long");
            }

            String columnName = normalizeName(column == null ? "" : column.name(), field.getName(), entityClass, "column for field '" + field.getName() + "'");

            if (!columnNames.add(columnName)) {
                throw invalid(entityClass, "duplicate column name '" + columnName + "'");
            }

            var metadata = new FieldMetadata(field, columnName);
            fields.add(metadata);

            if (isId) {
                if (idField != null) {
                    throw invalid(entityClass, "exactly one @Id field is required; found '" + idField.fieldName() + "' and '" + field.getName() + "'");
                }

                idField = metadata;
            }
        }

        if (idField == null) {
            throw invalid(entityClass, "exactly one @Id field is required; none found");
        }

        return new EntityMetadata<>(entityClass, tableName, idField, fields);
    }

    private static void validateClass(Class<?> entityClass) {
        if (entityClass.isInterface() || entityClass.isEnum() || entityClass.isRecord() || Modifier.isAbstract(entityClass.getModifiers())) {
            throw invalid(entityClass, "a concrete, non-record class is required");
        }

        if (entityClass.getSuperclass() != Object.class) {
            throw invalid(entityClass, "entity inheritance is not supported");
        }

        try {
            entityClass.getDeclaredConstructor();
        } catch (NoSuchMethodException e) {
            throw new MappingException("Invalid entity " + entityClass.getName() + ": a no-argument constructor is required", e);
        }
    }

    private static String normalizeName(String explicitName, String defaultName, Class<?> entityClass, String description) {
        String name = explicitName.isEmpty() ? defaultName : explicitName;

        if (!IDENTIFIER.matcher(name).matches()) {
            throw invalid(entityClass, "invalid " + description + " name '" + name + "'; expected [A-Za-z_][A-Za-z0-9_]*");
        }

        if (name.length() > MAX_IDENTIFIER_LENGTH) {
            throw invalid(entityClass, description + " name '" + name + "' exceeds " + MAX_IDENTIFIER_LENGTH + " ASCII characters");
        }

        return name.toLowerCase(Locale.ROOT);
    }

    private static MappingException invalid(Class<?> entityClass, String reason) {
        return new MappingException("Invalid entity " + entityClass.getName() + ": " + reason);
    }
}