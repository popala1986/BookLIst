package pl.booklist.controller;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import pl.booklist.model.AppUser;
import pl.booklist.model.Theme;
import pl.booklist.model.ThemeConverter;
import pl.booklist.repository.UserRepository;
import pl.booklist.service.CoverService;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.httpBasic;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/**
 * "Moje konto" → "Zmień wygląd": three themes, saved per user.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_EACH_TEST_METHOD)
class ThemeTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private UserRepository userRepository;

    @MockBean
    private CoverService coverService;

    private Theme adminTheme() {
        return userRepository.findByUsernameIgnoreCase("admin").map(AppUser::getTheme).orElseThrow();
    }

    @Test
    @DisplayName("new accounts use the default theme, also on the login page")
    void defaultTheme() throws Exception {
        assertThat(adminTheme()).isEqualTo(Theme.MIDNIGHT);
        mockMvc.perform(get("/login"))
                .andExpect(content().string(containsString("data-theme=\"midnight\"")));
        mockMvc.perform(get("/").with(httpBasic("admin", "admin-password")))
                .andExpect(content().string(containsString("data-theme=\"midnight\"")));
    }

    @Test
    @DisplayName("the account page offers all four themes with the current one selected")
    void accountPage() throws Exception {
        mockMvc.perform(get("/account").with(httpBasic("admin", "admin-password")))
                .andExpect(status().isOk())
                .andExpect(view().name("account"))
                .andExpect(content().string(containsString("Róż pudrowy")))
                .andExpect(content().string(containsString("Lawenda")))
                .andExpect(content().string(containsString("Szałwia")))
                .andExpect(content().string(containsString("Nocny granat")))
                .andExpect(content().string(containsString("value=\"MIDNIGHT\" checked")));
    }

    @Test
    @DisplayName("choosing a theme saves it and every page uses it")
    void changeTheme() throws Exception {
        mockMvc.perform(post("/account/theme").with(httpBasic("admin", "admin-password")).with(csrf())
                        .param("theme", "SAGE"))
                .andExpect(redirectedUrl("/account"))
                .andExpect(flash().attribute("message", containsString("Szałwia")));

        assertThat(adminTheme()).isEqualTo(Theme.SAGE);
        mockMvc.perform(get("/add").with(httpBasic("admin", "admin-password")))
                .andExpect(content().string(containsString("data-theme=\"sage\"")));
    }

    @Test
    @DisplayName("a light theme can be chosen instead of the default dark blue one")
    void changeToRose() throws Exception {
        mockMvc.perform(post("/account/theme").with(httpBasic("admin", "admin-password")).with(csrf())
                        .param("theme", "ROSE"))
                .andExpect(redirectedUrl("/account"))
                .andExpect(flash().attribute("message", containsString("Róż pudrowy")));

        assertThat(adminTheme()).isEqualTo(Theme.ROSE);
        mockMvc.perform(get("/").with(httpBasic("admin", "admin-password")))
                .andExpect(content().string(containsString("data-theme=\"rose\"")));
    }

    @Test
    @DisplayName("an unknown theme falls back to the default")
    void unknownTheme() throws Exception {
        mockMvc.perform(post("/account/theme").with(httpBasic("admin", "admin-password")).with(csrf())
                        .param("theme", "<script>"))
                .andExpect(redirectedUrl("/account"));

        assertThat(adminTheme()).isEqualTo(Theme.MIDNIGHT);
        assertThat(Theme.fromName("lavender")).isEqualTo(Theme.LAVENDER);
        assertThat(Theme.fromName(null)).isEqualTo(Theme.DEFAULT);
        // a value from the database that is no longer a theme does not break the login
        assertThat(new ThemeConverter().convertToEntityAttribute("OLD_THEME")).isEqualTo(Theme.DEFAULT);
    }

    @Test
    @DisplayName("fonts are public, so the login page looks right and login does not redirect to a font")
    void fontsArePublic() throws Exception {
        mockMvc.perform(get("/fonts/nunito-latin-wght-normal.woff2")).andExpect(status().isOk());
    }

    @Test
    @DisplayName("the main menu links to the shelves, adding a book and the account")
    void mainMenu() throws Exception {
        mockMvc.perform(get("/").with(httpBasic("admin", "admin-password")))
                .andExpect(content().string(containsString("class=\"main-nav\"")))
                .andExpect(content().string(containsString("href=\"/#wishlist\"")))
                .andExpect(content().string(containsString("href=\"/account\"")))
                .andExpect(content().string(containsString("href=\"/admin\"")));
    }
}
