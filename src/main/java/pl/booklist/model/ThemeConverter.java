package pl.booklist.model;

import jakarta.persistence.AttributeConverter;
import jakarta.persistence.Converter;

/**
 * Stores the theme as its name (e.g. "MIDNIGHT").
 * <p>
 * A converter instead of {@code @Enumerated}: for enums Hibernate adds a database check
 * with the allowed names, and {@code ddl-auto=update} never updates it, so a theme added
 * later could not be saved on an existing database.
 */
@Converter
public class ThemeConverter implements AttributeConverter<Theme, String> {

    @Override
    public String convertToDatabaseColumn(Theme theme) {
        return theme == null ? null : theme.name();
    }

    @Override
    public Theme convertToEntityAttribute(String name) {
        return name == null ? null : Theme.fromName(name);
    }
}
