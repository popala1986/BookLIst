package pl.booklist.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestTemplate;
import org.springframework.web.util.HtmlUtils;

import java.net.URI;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Reads the title, author and cover of a book from a link to its page on empik.com,
 * so the user can paste a link (e.g. shared from the Empik app) instead of typing.
 * <p>
 * Only https links to empik.com are fetched, so the server cannot be used to open other addresses.
 */
@Service
public class LinkImportService {

    private static final Logger logger = LoggerFactory.getLogger(LinkImportService.class);

    /** First empik.com link in the pasted text; the app's "share" adds words around it. */
    private static final Pattern EMPIK_LINK =
            Pattern.compile("https?://(?:[a-z0-9-]+\\.)*empik\\.com/[^\\s?#\"'<>]+", Pattern.CASE_INSENSITIVE);
    private static final Pattern META_TAG = Pattern.compile("<meta\\b[^>]*>", Pattern.CASE_INSENSITIVE);
    private static final Pattern AUTHOR_ARRAY = Pattern.compile("\"author\"\\s*:\\s*(\\[[^\\]]*\\])");
    private static final Pattern AUTHOR_STRING = Pattern.compile("\"author\"\\s*:\\s*(\"(?:[^\"\\\\]|\\\\.)*\")");

    private static final ObjectMapper MAPPER = new ObjectMapper();

    private final RestTemplate restTemplate;

    public LinkImportService(RestTemplate restTemplate) {
        this.restTemplate = restTemplate;
    }

    public record ImportedBook(String title, String author, String coverUrl) {
    }

    /**
     * @return the empik.com link found in the text, without tracking parameters, or empty
     */
    public static Optional<String> findEmpikLink(String text) {
        if (text == null) {
            return Optional.empty();
        }
        Matcher matcher = EMPIK_LINK.matcher(text);
        return matcher.find() ? Optional.of(matcher.group().replaceFirst("^http://", "https://")) : Optional.empty();
    }

    /**
     * Fetches the Empik page and reads the book from it.
     *
     * @return the book, or empty when there is no Empik link, the page cannot be fetched or has no title
     */
    public Optional<ImportedBook> importFrom(String text) {
        Optional<String> link = findEmpikLink(text);
        if (link.isEmpty()) {
            return Optional.empty();
        }
        try {
            HttpHeaders headers = new HttpHeaders();
            headers.set(HttpHeaders.USER_AGENT, "Mozilla/5.0");
            headers.set(HttpHeaders.ACCEPT_LANGUAGE, "pl");
            String html = restTemplate.exchange(URI.create(link.get()), HttpMethod.GET,
                    new HttpEntity<>(headers), String.class).getBody();
            Optional<ImportedBook> book = parse(html);
            if (book.isEmpty()) {
                logger.info("Strona Empiku bez tytułu: {}", link.get());
            }
            return book;
        } catch (Exception e) {
            logger.warn("Nie udało się pobrać strony Empiku {} ({})", link.get(), e.getClass().getSimpleName());
            return Optional.empty();
        }
    }

    /**
     * Reads the book from the HTML of an Empik product page: title and cover from the Open Graph
     * tags ({@code og:title}, {@code og:image}), author from the product data in the page.
     */
    static Optional<ImportedBook> parse(String html) {
        if (html == null) {
            return Optional.empty();
        }
        String title = metaContent(html, "og:title");
        if (title.isEmpty()) {
            return Optional.empty();
        }
        String cover = metaContent(html, "og:image");
        if (!cover.startsWith("https://")) {
            cover = "";
        }
        return Optional.of(new ImportedBook(title, author(html), cover));
    }

    private static String metaContent(String html, String property) {
        Matcher tags = META_TAG.matcher(html);
        while (tags.find()) {
            String tag = tags.group();
            if (tag.contains("property=\"" + property + "\"")) {
                Matcher content = Pattern.compile("content=\"([^\"]*)\"").matcher(tag);
                if (content.find()) {
                    return HtmlUtils.htmlUnescape(content.group(1)).trim();
                }
            }
        }
        return "";
    }

    private static String author(String html) {
        try {
            Matcher array = AUTHOR_ARRAY.matcher(html);
            if (array.find()) {
                List<String> names = new ArrayList<>();
                for (JsonNode name : MAPPER.readTree(array.group(1))) {
                    String value = name.isTextual() ? name.asText() : name.path("name").asText("");
                    if (!value.isBlank()) {
                        names.add(value.trim());
                    }
                }
                return String.join(", ", names);
            }
            Matcher single = AUTHOR_STRING.matcher(html);
            if (single.find()) {
                return MAPPER.readTree(single.group(1)).asText().trim();
            }
        } catch (Exception e) {
            logger.debug("Nie udało się odczytać autora", e);
        }
        return "";
    }
}
