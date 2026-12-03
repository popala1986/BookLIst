package pl.booklist.controller;

import jakarta.validation.Valid;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;
import pl.booklist.dto.ChangePasswordForm;
import pl.booklist.model.Theme;
import pl.booklist.service.UserService;

/**
 * The logged-in user's own account ("Moje konto"): the look of the app and the password.
 */
@Controller
@RequestMapping("/account")
public class AccountController {

    private final UserService userService;

    public AccountController(UserService userService) {
        this.userService = userService;
    }

    @GetMapping
    public String account(Model model) {
        model.addAttribute("themes", Theme.values());
        return "account";
    }

    @PostMapping("/theme")
    public String changeTheme(@RequestParam String theme, Authentication authentication,
                              RedirectAttributes redirectAttributes) {
        Theme chosen = Theme.fromName(theme);
        userService.changeTheme(authentication.getName(), chosen);
        redirectAttributes.addFlashAttribute("message", "Wygląd zmieniony na „" + chosen.getLabel() + "”.");
        return "redirect:/account";
    }

    @GetMapping("/password")
    public String passwordForm(Model model) {
        model.addAttribute("form", new ChangePasswordForm());
        return "account-password";
    }

    @PostMapping("/password")
    public String changePassword(@Valid @ModelAttribute("form") ChangePasswordForm form,
                                 BindingResult bindingResult,
                                 Authentication authentication,
                                 RedirectAttributes redirectAttributes) {
        if (form.getNewPassword() != null && !form.getNewPassword().equals(form.getConfirmPassword())) {
            bindingResult.rejectValue("confirmPassword", "mismatch", "Hasła nie są takie same");
        }
        if (bindingResult.hasErrors()) {
            return "account-password";
        }
        if (!userService.changePassword(authentication.getName(), form.getCurrentPassword(), form.getNewPassword())) {
            bindingResult.rejectValue("currentPassword", "wrong", "Obecne hasło jest nieprawidłowe");
            return "account-password";
        }
        redirectAttributes.addFlashAttribute("message",
                "Hasło zostało zmienione. Na innych urządzeniach zaloguj się nowym hasłem.");
        return "redirect:/";
    }
}
