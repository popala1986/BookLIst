package pl.booklist.controller;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import pl.booklist.dto.BookDTO;
import pl.booklist.service.CoverService;
import pl.booklist.service.LinkImportService;

import java.util.Optional;

import static org.hamcrest.Matchers.allOf;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasProperty;
import static org.hamcrest.Matchers.is;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.httpBasic;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/**
 * The "Link z Empiku" field on the add-book page.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class AddFromLinkTest {

    private static final String LINK = "https://www.empik.com/requiem-dla-snu-selby-hubert-jr,p1775642422,ksiazka-p";

    @Autowired
    private MockMvc mockMvc;

    @MockBean
    private LinkImportService linkImportService;

    @MockBean
    private CoverService coverService;

    @Test
    @DisplayName("a link fills in title, author and cover")
    void fillsFormFromLink() throws Exception {
        when(linkImportService.importFrom(anyString())).thenReturn(Optional.of(
                new LinkImportService.ImportedBook("Requiem dla snu", "Selby Hubert Jr.", "https://ecsmedia.pl/c.webp")));

        mockMvc.perform(get("/add").param("link", LINK).with(httpBasic("admin", "admin-password")))
                .andExpect(status().isOk())
                .andExpect(model().attribute("newBook", allOf(
                        hasProperty("title", is("Requiem dla snu")),
                        hasProperty("author", is("Selby Hubert Jr.")),
                        hasProperty("coverUrl", is("https://ecsmedia.pl/c.webp")))))
                .andExpect(content().string(containsString("Wczytano z Empiku")));
    }

    @Test
    @DisplayName("an unreadable link shows a message and leaves the form empty")
    void unreadableLink() throws Exception {
        when(linkImportService.importFrom(anyString())).thenReturn(Optional.empty());

        mockMvc.perform(get("/add").param("link", LINK).with(httpBasic("admin", "admin-password")))
                .andExpect(status().isOk())
                .andExpect(model().attribute("newBook", hasProperty("title", is((String) null))))
                .andExpect(content().string(containsString("Nie udało się odczytać książki")));
    }

    @Test
    @DisplayName("a link to another site is rejected without fetching it")
    void otherSite() throws Exception {
        mockMvc.perform(get("/add").param("link", "https://example.com/x").with(httpBasic("admin", "admin-password")))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("To nie jest link do Empiku")));
        verify(linkImportService, never()).importFrom(anyString());
    }

    @Test
    @DisplayName("the add page without a link shows the link field")
    void plainAddPage() throws Exception {
        mockMvc.perform(get("/add").with(httpBasic("admin", "admin-password")))
                .andExpect(status().isOk())
                .andExpect(model().attribute("newBook", new BookDTO()))
                .andExpect(content().string(containsString("name=\"link\"")));
    }
}
