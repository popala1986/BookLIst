package pl.booklist.model;

import java.util.Arrays;
import java.util.Locale;

/**
 * Look of the app chosen by the user on the "Moje konto" page.
 * The {@link #cssName()} goes into {@code data-theme} on the page, see styles.css.
 */
public enum Theme {
    MIDNIGHT("Nocny granat", "Czerń i niebieski, nowoczesny i zawsze ciemny (domyślny)"),
    ROSE("Róż pudrowy", "Ciepły róż i elegancka szeryfowa czcionka"),
    LAVENDER("Lawenda", "Spokojny fiolet i miękkie, zaokrąglone kształty"),
    SAGE("Szałwia", "Naturalna zieleń i klasyczny, książkowy styl");

    public static final Theme DEFAULT = MIDNIGHT;

    private final String label;
    private final String description;

    Theme(String label, String description) {
        this.label = label;
        this.description = description;
    }

    public String getLabel() {
        return label;
    }

    public String getDescription() {
        return description;
    }

    public String cssName() {
        return name().toLowerCase(Locale.ROOT);
    }

    /** Lets templates read the CSS name as a property ({@code theme.css}). */
    public String getCss() {
        return cssName();
    }

    /**
     * @return the theme with this name (any case), or the default for unknown or empty values
     */
    public static Theme fromName(String name) {
        if (name == null) {
            return DEFAULT;
        }
        return Arrays.stream(values())
                .filter(t -> t.name().equalsIgnoreCase(name.trim()))
                .findFirst()
                .orElse(DEFAULT);
    }
}
