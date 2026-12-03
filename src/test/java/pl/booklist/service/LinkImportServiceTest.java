package pl.booklist.service;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestTemplate;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.client.ExpectedCount.never;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.header;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withStatus;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;
import static org.hamcrest.Matchers.anything;

class LinkImportServiceTest {

    private static final String LINK = "https://www.empik.com/requiem-dla-snu-selby-hubert-jr,p1775642422,ksiazka-p";

    /** Fragments of a real Empik product page (December 2026). */
    private static final String EMPIK_PAGE = """
            <html><head>
            <meta data-rh="true" property="og:type" content="product"/>
            <meta data-rh="true" property="og:title" content="Requiem dla snu"/>
            <meta data-rh="true" property="og:image" content="https://ecsmedia.pl/cir/b/requiem-dla-snu.webp"/>
            </head><body><script>window.__STATE__={"category":{"name":"Książki"},
            "product":{"name":"Requiem dla snu","author":["Selby Hubert Jr."],"badge":{"name":"Nowość"}}}</script>
            </body></html>
            """;

    private final RestTemplate restTemplate = new RestTemplate();
    private final MockRestServiceServer server = MockRestServiceServer.bindTo(restTemplate).build();
    private final LinkImportService service = new LinkImportService(restTemplate);

    @Test
    @DisplayName("finds the Empik link in shared text and drops tracking parameters")
    void findsLink() {
        assertThat(LinkImportService.findEmpikLink(" " + LINK + "?utm_source=desktop&utm_medium=share\n"))
                .contains(LINK);
        assertThat(LinkImportService.findEmpikLink("Zobacz tę książkę w Empiku: " + LINK + " polecam!"))
                .contains(LINK);
        assertThat(LinkImportService.findEmpikLink("http://empik.com/ksiazka,p1,ksiazka-p"))
                .contains("https://empik.com/ksiazka,p1,ksiazka-p");
    }

    @Test
    @DisplayName("ignores links to other sites, including look-alike domains")
    void ignoresOtherSites() {
        assertThat(LinkImportService.findEmpikLink("https://example.com/ksiazka")).isEmpty();
        assertThat(LinkImportService.findEmpikLink("https://empik.com.evil.example/x")).isEmpty();
        assertThat(LinkImportService.findEmpikLink("https://notempik.com/x")).isEmpty();
        assertThat(LinkImportService.findEmpikLink("")).isEmpty();
        assertThat(LinkImportService.findEmpikLink(null)).isEmpty();
    }

    @Test
    @DisplayName("reads title, author and cover from the Empik page")
    void importsBook() {
        server.expect(requestTo(LINK))
                .andExpect(header("User-Agent", "Mozilla/5.0"))
                .andRespond(withSuccess(EMPIK_PAGE, MediaType.TEXT_HTML));

        var book = service.importFrom(LINK + "?utm_source=desktop");

        assertThat(book).contains(new LinkImportService.ImportedBook(
                "Requiem dla snu", "Selby Hubert Jr.", "https://ecsmedia.pl/cir/b/requiem-dla-snu.webp"));
        server.verify();
    }

    @Test
    @DisplayName("joins several authors and decodes HTML entities")
    void parsesVariants() {
        String page = """
                <meta content="Dobry omen &amp; inne" property="og:title">
                <script>{"author":["Terry Pratchett","Neil Gaiman"]}</script>
                """;

        assertThat(LinkImportService.parse(page)).contains(
                new LinkImportService.ImportedBook("Dobry omen & inne", "Terry Pratchett, Neil Gaiman", ""));
    }

    @Test
    @DisplayName("returns nothing when the page has no title or cannot be fetched")
    void handlesFailures() {
        assertThat(LinkImportService.parse("<html><title>Empik</title></html>")).isEmpty();

        server.expect(requestTo(LINK)).andRespond(withStatus(HttpStatus.FORBIDDEN));
        assertThat(service.importFrom(LINK)).isEmpty();
        server.verify();
    }

    @Test
    @DisplayName("does not open addresses outside empik.com")
    void doesNotFetchOtherSites() {
        server.expect(never(), requestTo(anything()));

        assertThat(service.importFrom("http://localhost:8080/admin")).isEmpty();
        server.verify();
    }
}
