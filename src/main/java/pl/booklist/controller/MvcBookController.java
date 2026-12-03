package pl.booklist.controller;

import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;
import pl.booklist.dto.BookDTO;
import pl.booklist.exception.BookNotFoundException;
import pl.booklist.service.BookService;
import pl.booklist.service.LinkImportService;

import java.security.Principal;
import java.util.List;

/**
 * Controller for the Thymeleaf pages: the book lists and the add-book form.
 * Every action works on the books of the logged-in user.
 */
@Controller
public class MvcBookController {

    private final BookService bookService;
    private final LinkImportService linkImportService;

    public MvcBookController(BookService bookService, LinkImportService linkImportService) {
        this.bookService = bookService;
        this.linkImportService = linkImportService;
    }

    @GetMapping("/")
    public String home(Model model, Principal principal) {
        model.addAttribute("ownedBooks", bookService.findOwnedBooks(principal.getName()));
        model.addAttribute("wishlistBooks", bookService.findUnownedBooks(principal.getName()));
        return "index";
    }

    /**
     * The add-book form. With {@code ?link=} (a link to a book on empik.com, or text shared from the
     * Empik app that contains one) the title, author and cover are filled in from that page.
     */
    @GetMapping("/add")
    public String showAddForm(@RequestParam(required = false) String link, Model model) {
        BookDTO newBook = new BookDTO();
        if (link != null && !link.isBlank()) {
            model.addAttribute("link", link.trim());
            if (LinkImportService.findEmpikLink(link).isEmpty()) {
                model.addAttribute("linkError", "To nie jest link do Empiku. Wklej adres strony książki z empik.com.");
            } else {
                linkImportService.importFrom(link).ifPresentOrElse(book -> {
                    newBook.setTitle(book.title());
                    newBook.setAuthor(book.author());
                    newBook.setCoverUrl(book.coverUrl());
                    model.addAttribute("linkLoaded", true);
                }, () -> model.addAttribute("linkError",
                        "Nie udało się odczytać książki z tego linku. Wpisz tytuł i autora ręcznie."));
            }
        }
        model.addAttribute("newBook", newBook);
        return "book-add";
    }

    @PostMapping("/add")
    public String addBookToWishlist(@Valid @ModelAttribute("newBook") BookDTO bookDTO,
                                    BindingResult bindingResult,
                                    Principal principal,
                                    RedirectAttributes redirectAttributes) {
        if (bindingResult.hasErrors()) {
            return "book-add";
        }
        bookDTO.setOwned(false);
        BookDTO saved = bookService.addBook(bookDTO, principal.getName());

        redirectAttributes.addFlashAttribute("message", "Książka „" + saved.getTitle() + "” dodana do listy życzeń!");
        return "redirect:/#wishlist";
    }

    @PostMapping("/books/delete/{id}")
    public String deleteBook(@PathVariable Long id, Principal principal, RedirectAttributes redirectAttributes) {
        try {
            bookService.deleteById(id, principal.getName());
            redirectAttributes.addFlashAttribute("message", "Książka została usunięta.");
        } catch (BookNotFoundException e) {
            redirectAttributes.addFlashAttribute("error", "Nie znaleziono tej książki.");
        }
        return "redirect:/";
    }

    @PostMapping("/books/moveToOwned/{id}")
    public String moveToOwned(@PathVariable Long id, Principal principal, RedirectAttributes redirectAttributes) {
        try {
            bookService.markAsOwned(id, principal.getName());
            redirectAttributes.addFlashAttribute("message", "Książka została dodana do kolekcji.");
        } catch (BookNotFoundException e) {
            redirectAttributes.addFlashAttribute("error", "Nie znaleziono tej książki.");
        }
        return "redirect:/#collection";
    }

    /**
     * Arrow buttons on the wishlist: move a book one place up or down.
     * With JavaScript on, the page moves the card itself and saves through {@link #saveWishlistOrder}.
     */
    @PostMapping("/books/wishlist/{id}/{direction:up|down}")
    public String moveInWishlist(@PathVariable Long id, @PathVariable String direction,
                                 Principal principal, RedirectAttributes redirectAttributes) {
        try {
            bookService.moveInWishlist(id, principal.getName(), "up".equals(direction) ? -1 : 1);
        } catch (BookNotFoundException e) {
            redirectAttributes.addFlashAttribute("error", "Nie znaleziono tej książki na liście życzeń.");
        }
        return "redirect:/#wishlist";
    }

    /**
     * Saves the whole wishlist order after drag and drop: a JSON list of book ids, first = most wanted.
     */
    @PostMapping("/books/wishlist/order")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void saveWishlistOrder(@RequestBody List<Long> orderedIds, Principal principal) {
        bookService.reorderWishlist(orderedIds, principal.getName());
    }

    @PostMapping("/books/refreshCover/{id}")
    public String refreshCover(@PathVariable Long id,
                               @RequestParam(defaultValue = "collection") String tab,
                               Principal principal,
                               RedirectAttributes redirectAttributes) {
        try {
            if (bookService.refreshCover(id, principal.getName())) {
                redirectAttributes.addFlashAttribute("message", "Znaleziono okładkę.");
            } else {
                redirectAttributes.addFlashAttribute("error", "Nadal nie udało się znaleźć okładki. Możesz wkleić jej adres przy dodawaniu książki.");
            }
        } catch (BookNotFoundException e) {
            redirectAttributes.addFlashAttribute("error", "Nie znaleziono tej książki.");
        }
        return "wishlist".equals(tab) ? "redirect:/#wishlist" : "redirect:/#collection";
    }
}
