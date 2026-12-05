package ru.otus.java.pro.orm.metadata;

import java.util.List;
import java.util.Objects;

public record EntityMetadata<T>(Class<T> entityClass, String tableName, FieldMetadata idField, List<FieldMetadata> fields) {
    public EntityMetadata {
        Objects.requireNonNull(entityClass, "entityClass");
        Objects.requireNonNull(tableName, "tableName");
        Objects.requireNonNull(idField, "idField");
        fields = List.copyOf(fields);
    }

    public List<FieldMetadata> fieldsWithoutId() {
        return fields.stream().filter(field -> !field.equals(idField)).toList();
    }
}