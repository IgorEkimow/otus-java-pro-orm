package ru.otus.java.pro.orm.metadata;

import java.lang.reflect.Field;
import java.util.Objects;

public record FieldMetadata(Field field, String columnName) {
    public FieldMetadata {
        Objects.requireNonNull(field, "field");
        Objects.requireNonNull(columnName, "columnName");
    }

    public String fieldName() {
        return field.getName();
    }

    public Class<?> javaType() {
        return field.getType();
    }
}