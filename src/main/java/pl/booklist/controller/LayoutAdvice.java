package pl.booklist.controller;

import jakarta.servlet.http.HttpServletRequest;
import org.springframework.boot.autoconfigure.web.servlet.error.BasicErrorController;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ModelAttribute;
import pl.booklist.model.Theme;
import pl.booklist.service.UserService;

/**
 * Data every page layout needs: the user's theme and the current path (to mark the active tab).
 */
@ControllerAdvice(assignableTypes = {MvcBookController.class, AccountController.class, AdminController.class,
        AuthController.class, BasicErrorController.class})
public class LayoutAdvice {

    private final UserService userService;

    public LayoutAdvice(UserService userService) {
        this.userService = userService;
    }

    @ModelAttribute("theme")
    public String theme() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth == null || !auth.isAuthenticated() || auth instanceof AnonymousAuthenticationToken) {
            return Theme.DEFAULT.cssName();
        }
        return userService.themeOf(auth.getName()).cssName();
    }

    @ModelAttribute("currentPath")
    public String currentPath(HttpServletRequest request) {
        return request.getRequestURI().substring(request.getContextPath().length());
    }
}
