package pl.booklist.controller;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.http.MediaType;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import pl.booklist.model.Book;
import pl.booklist.repository.BookRepository;
import pl.booklist.service.CoverService;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.httpBasic;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/**
 * Setting the order of the wishlist: arrow buttons, saving after drag and drop, and user isolation.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_EACH_TEST_METHOD)
class WishlistOrderTest {

    private static final String ADMIN = "admin";
    private static final String PASSWORD = "admin-password";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private BookRepository bookRepository;

    @MockBean
    private CoverService coverService;

    private void add(String title) throws Exception {
        when(coverService.fetchCoverUrl(anyString(), anyString())).thenReturn(CoverService.DEFAULT_COVER_URL);
        mockMvc.perform(post("/add").with(httpBasic(ADMIN, PASSWORD)).with(csrf())
                        .param("title", title)
                        .param("author", "Autor"))
                .andExpect(status().is3xxRedirection());
    }

    private List<String> wishlist() {
        return bookRepository.findWishlist(ADMIN).stream().map(Book::getTitle).toList();
    }

    private Long idOf(String title) {
        return bookRepository.findWishlist(ADMIN).stream()
                .filter(b -> b.getTitle().equals(title)).findFirst().orElseThrow().getId();
    }

    @Test
    @DisplayName("new books go to the end of the wishlist")
    void newBooksGoLast() throws Exception {
        add("Pierwsza");
        add("Druga");
        add("Trzecia");

        assertThat(wishlist()).containsExactly("Pierwsza", "Druga", "Trzecia");
    }

    @Test
    @DisplayName("arrow buttons move a book one place up or down")
    void arrowsMoveBook() throws Exception {
        add("A");
        add("B");
        add("C");

        mockMvc.perform(post("/books/wishlist/" + idOf("C") + "/up").with(httpBasic(ADMIN, PASSWORD)).with(csrf()))
                .andExpect(redirectedUrl("/#wishlist"));
        assertThat(wishlist()).containsExactly("A", "C", "B");

        mockMvc.perform(post("/books/wishlist/" + idOf("A") + "/down").with(httpBasic(ADMIN, PASSWORD)).with(csrf()))
                .andExpect(redirectedUrl("/#wishlist"));
        assertThat(wishlist()).containsExactly("C", "A", "B");

        add("D");
        assertThat(wishlist()).as("a book added after reordering goes last").containsExactly("C", "A", "B", "D");
    }

    @Test
    @DisplayName("saving the order after drag and drop needs the CSRF token and changes only own books")
    void saveOrder() throws Exception {
        add("A");
        add("B");
        add("C");
        String order = "[" + idOf("C") + "," + idOf("A") + "," + idOf("B") + "]";

        mockMvc.perform(post("/books/wishlist/order").with(httpBasic(ADMIN, PASSWORD))
                        .contentType(MediaType.APPLICATION_JSON).content(order))
                .andExpect(status().isForbidden());

        mockMvc.perform(post("/books/wishlist/order").with(httpBasic(ADMIN, PASSWORD)).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON).content(order))
                .andExpect(status().isNoContent());
        assertThat(wishlist()).containsExactly("C", "A", "B");
    }

    @Test
    @DisplayName("moving another user's book is refused")
    void cannotMoveOtherUsersBook() throws Exception {
        add("A");
        mockMvc.perform(post("/admin/users").with(httpBasic(ADMIN, PASSWORD)).with(csrf())
                        .param("username", "anna")
                        .param("password", "bardzo-tajne")
                        .param("confirmPassword", "bardzo-tajne"))
                .andExpect(redirectedUrl("/admin"));

        mockMvc.perform(post("/books/wishlist/" + idOf("A") + "/up").with(httpBasic("anna", "bardzo-tajne")).with(csrf()))
                .andExpect(redirectedUrl("/#wishlist"))
                .andExpect(flash().attributeExists("error"));
        mockMvc.perform(post("/books/wishlist/order").with(httpBasic("anna", "bardzo-tajne")).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON).content("[" + idOf("A") + "]"))
                .andExpect(status().isNoContent());
        assertThat(bookRepository.findWishlist(ADMIN).get(0).getWishlistPosition()).isNull();
    }

    @Test
    @DisplayName("the page shows places, arrows and the CSRF token for saving")
    void pageShowsOrderControls() throws Exception {
        add("A");
        add("B");

        mockMvc.perform(get("/").with(httpBasic(ADMIN, PASSWORD)))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("badge-rank")))
                .andExpect(content().string(containsString("/books/wishlist/" + idOf("B") + "/up")))
                .andExpect(content().string(containsString("name=\"csrf-token\"")))
                .andExpect(content().string(containsString("data-order-url=\"/books/wishlist/order\"")));
    }
}
