package ru.otus.java.pro.orm.metadata;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import ru.otus.java.pro.orm.annotation.Column;
import ru.otus.java.pro.orm.annotation.Entity;
import ru.otus.java.pro.orm.annotation.Id;
import ru.otus.java.pro.orm.exception.MappingException;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.stream.Stream;
import static java.util.stream.Collectors.toMap;
import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.params.provider.Arguments.arguments;

class EntityMetadataReaderTest {
    private static final String NAME_WITH_63_CHARACTERS = "aaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaa";
    private static final String NAME_WITH_64_CHARACTERS = NAME_WITH_63_CHARACTERS + "a";
    private final EntityMetadataReader reader = new EntityMetadataReader();

    @Test
    void shouldExtractExplicitNamesAndIdentifierFromPrivateFields() {
        var metadata = reader.read(Product.class);

        assertAll(
            () -> assertEquals(Product.class, metadata.entityClass()),
            () -> assertEquals("products", metadata.tableName()),
            () -> assertEquals("id", metadata.idField().fieldName()),
            () -> assertEquals("product_id", metadata.idField().columnName()),
            () -> assertEquals(Long.class, metadata.idField().javaType()),
            () -> assertEquals(Product.class, metadata.idField().field().getDeclaringClass()),
            () -> assertEquals(List.of("id", "name", "price"), metadata.fields().stream().map(FieldMetadata::fieldName).toList()),
            () -> assertEquals(List.of("product_id", "product_name", "price"), metadata.fields().stream().map(FieldMetadata::columnName).toList()),
            () -> assertEquals(List.of("name", "price"), metadata.fieldsWithoutId().stream().map(FieldMetadata::fieldName).toList()),
            () -> assertSame(metadata.idField(), metadata.fields().getFirst())
        );
    }

    @Test
    void shouldDeriveDefaultNamesIndependentlyOfDefaultLocale() {
        Locale previousLocale = Locale.getDefault();
        try {
            Locale.setDefault(Locale.forLanguageTag("tr-TR"));

            var metadata = reader.read(InvoiceItem.class);

            assertEquals("invoiceitem", metadata.tableName());
            assertEquals(List.of("itemTitle", "rowId"), metadata.fields().stream().map(FieldMetadata::fieldName).toList());
            assertEquals(List.of("itemtitle", "rowid"), metadata.fields().stream().map(FieldMetadata::columnName).toList());
        } finally {
            Locale.setDefault(previousLocale);
        }
    }

    @Test
    void shouldIgnoreUnannotatedStaticAndTransientFields() {
        var metadata = reader.read(EntityWithIgnoredFields.class);

        assertEquals(List.of("id", "name"), metadata.fields().stream().map(FieldMetadata::fieldName).toList());
    }

    @Test
    void shouldRetainSupportedJavaTypes() {
        var metadata = reader.read(SupportedTypes.class);

        assertEquals(Map.of(
            "id", Long.class,
            "text", String.class,
            "boxedLong", Long.class,
            "boxedInteger", Integer.class,
            "boxedBoolean", Boolean.class,
            "decimal", BigDecimal.class,
            "date", LocalDate.class,
            "primitiveLong", long.class,
            "primitiveInteger", int.class,
            "primitiveBoolean", boolean.class),
        metadata.fields().stream().collect(toMap(FieldMetadata::fieldName, FieldMetadata::javaType)));
    }

    @Test
    void shouldProtectMetadataFieldListsFromModification() {
        var metadata = reader.read(Product.class);
        var suppliedFields = new ArrayList<>(metadata.fields());
        var copiedMetadata = new EntityMetadata<>(metadata.entityClass(), metadata.tableName(), metadata.idField(), suppliedFields);

        suppliedFields.clear();

        assertEquals(metadata.fields(), copiedMetadata.fields());
        assertThrows(UnsupportedOperationException.class, () -> metadata.fields().clear());
        assertThrows(UnsupportedOperationException.class, () -> metadata.fieldsWithoutId().clear());
    }

    @Test
    void shouldSupportEntityContainingOnlyIdentifier() {
        var metadata = reader.read(IdentifierOnly.class);

        assertEquals(List.of(metadata.idField()), metadata.fields());
        assertEquals(List.of(), metadata.fieldsWithoutId());
    }

    @Test
    void shouldAcceptTableAndColumnNamesWith63AsciiCharacters() {
        var metadata = reader.read(MaximumLengthNames.class);

        assertEquals(63, NAME_WITH_63_CHARACTERS.length());
        assertEquals(NAME_WITH_63_CHARACTERS, metadata.tableName());
        assertEquals(NAME_WITH_63_CHARACTERS, metadata.idField().columnName());
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("invalidEntityClasses")
    void shouldRejectInvalidEntityMapping(String scenario, Class<?> entityClass) {
        var exception = assertThrows(MappingException.class, () -> reader.read(entityClass));

        assertFalse(exception.getMessage().isBlank());
        assertTrue(exception.getMessage().contains(entityClass.getSimpleName()));
    }

    private static Stream<Arguments> invalidEntityClasses() {
        return Stream.of(
            arguments("missing @Entity", MissingEntityAnnotation.class),
            arguments("missing @Id", MissingIdentifier.class),
            arguments("multiple identifiers", MultipleIdentifiers.class),
            arguments("primitive identifier instead of Long", PrimitiveIdentifier.class),
            arguments("unsupported persistent field type", UnsupportedFieldType.class),
            arguments("duplicate columns after case normalization", DuplicateColumns.class),
            arguments("qualified table name", InvalidTableName.class),
            arguments("blank explicit table name", BlankTableName.class),
            arguments("invalid column name", InvalidColumnName.class),
            arguments("table name exceeds 63 ASCII characters", TooLongTableName.class),
            arguments("column name exceeds 63 ASCII characters", TooLongColumnName.class),
            arguments("abstract entity", AbstractEntity.class),
            arguments("record entity", RecordEntity.class),
            arguments("entity inheritance", InheritedEntity.class),
            arguments("missing no-argument constructor", MissingNoArgConstructor.class),
            arguments("final persistent field", FinalField.class),
            arguments("identifier on static field", StaticIdentifier.class),
            arguments("identifier on transient field", TransientIdentifier.class),
            arguments("column on static field", StaticColumn.class),
            arguments("column on transient field", TransientColumn.class)
        );
    }

    @Entity(name = "PRODUCTS")
    private static class Product {
        private BigDecimal price;
        @Id
        @Column(name = "PRODUCT_ID")
        private Long id;
        @Column(name = "product_name")
        private String name;

        private Product() {
            throw new AssertionError("Metadata extraction must not instantiate the entity");
        }
    }

    @Entity
    private static class InvoiceItem {
        @Id
        private Long rowId;
        @Column
        private String itemTitle;
    }

    @Entity
    private static class EntityWithIgnoredFields {
        @Id
        private Long id;
        private String name;
        private static final List<String> SUPPORTED_NAMES = List.of("example");
        private transient Object temporaryState;
    }

    @Entity
    private static class SupportedTypes {
        @Id
        private Long id;
        private String text;
        private Long boxedLong;
        private Integer boxedInteger;
        private Boolean boxedBoolean;
        private BigDecimal decimal;
        private LocalDate date;
        private long primitiveLong;
        private int primitiveInteger;
        private boolean primitiveBoolean;
    }

    @Entity
    private static class IdentifierOnly {
        @Id
        private Long id;
    }

    private static class MissingEntityAnnotation {
        @Id
        private Long id;
    }

    @Entity
    private static class MissingIdentifier {
        private String name;
    }

    @Entity
    private static class MultipleIdentifiers {
        @Id
        private Long id;
        @Id
        private Long otherId;
    }

    @Entity
    private static class PrimitiveIdentifier {
        @Id
        private long id;
    }

    @Entity
    private static class UnsupportedFieldType {
        @Id
        private Long id;
        private List<String> tags;
    }

    @Entity
    private static class DuplicateColumns {
        @Id
        @Column(name = "ID")
        private Long id;
        @Column(name = "id")
        private String externalIdentifier;
    }

    @Entity(name = "catalog.products")
    private static class InvalidTableName {
        @Id
        private Long id;
    }

    @Entity(name = " ")
    private static class BlankTableName {
        @Id
        private Long id;
    }

    @Entity
    private static class InvalidColumnName {
        @Id
        private Long id;
        @Column(name = "product-name")
        private String name;
    }

    @Entity(name = NAME_WITH_63_CHARACTERS)
    private static class MaximumLengthNames {
        @Id
        @Column(name = NAME_WITH_63_CHARACTERS)
        private Long id;
    }

    @Entity(name = NAME_WITH_64_CHARACTERS)
    private static class TooLongTableName {
        @Id
        private Long id;
    }

    @Entity
    private static class TooLongColumnName {
        @Id
        @Column(name = NAME_WITH_64_CHARACTERS)
        private Long id;
    }

    @Entity
    private abstract static class AbstractEntity {
        @Id
        private Long id;
    }

    @Entity
    private record RecordEntity(@Id Long id) {
    }

    @Entity
    private static class InheritedEntity extends IdentifierOnly {
        private String name;
    }

    @Entity
    private static class MissingNoArgConstructor {
        @Id
        private Long id;

        private MissingNoArgConstructor(Long id) {
            this.id = id;
        }
    }

    @Entity
    private static class FinalField {
        @Id
        private Long id;
        private final String name = "fixed";
    }

    @Entity
    private static class StaticIdentifier {
        @Id
        private static Long id;
    }

    @Entity
    private static class TransientIdentifier {
        @Id
        private transient Long id;
    }

    @Entity
    private static class StaticColumn {
        @Id
        private Long id;
        @Column
        private static String name;
    }

    @Entity
    private static class TransientColumn {
        @Id
        private Long id;
        @Column
        private transient String name;
    }
}