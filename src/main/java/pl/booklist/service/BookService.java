package pl.booklist.service;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import pl.booklist.dto.BookDTO;
import pl.booklist.exception.BookNotFoundException;
import pl.booklist.mapper.BookMapper;
import pl.booklist.model.AppUser;
import pl.booklist.model.Book;
import pl.booklist.repository.BookRepository;
import pl.booklist.repository.UserRepository;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Service layer for managing {@link Book} entities.
 * Every operation works on the books of one user, identified by username.
 *
 * @author Paweł Opala
 */
@Service
@Transactional(readOnly = true)
public class BookService {

    private final BookRepository bookRepository;
    private final UserRepository userRepository;
    private final BookMapper bookMapper;
    private final CoverService coverService;

    public BookService(BookRepository bookRepository, UserRepository userRepository,
                       BookMapper bookMapper, CoverService coverService) {
        this.bookRepository = bookRepository;
        this.userRepository = userRepository;
        this.bookMapper = bookMapper;
        this.coverService = coverService;
    }

    public List<BookDTO> findAllBooks(String username) {
        return bookMapper.toDtoList(bookRepository.findByOwnerUsernameOrderByTitleAsc(username));
    }

    public List<BookDTO> findOwnedBooks(String username) {
        return bookMapper.toDtoList(bookRepository.findByOwnerUsernameAndOwnedOrderByTitleAsc(username, true));
    }

    /**
     * The wishlist in the order the user set.
     */
    public List<BookDTO> findUnownedBooks(String username) {
        return bookMapper.toDtoList(bookRepository.findWishlist(username));
    }

    /**
     * Saves a new book for the user. When no cover URL is given, the cover is looked up
     * in Google Books and Open Library, falling back to the default cover.
     */
    @Transactional
    public BookDTO addBook(BookDTO bookDTO, String username) {
        AppUser owner = userRepository.findByUsernameIgnoreCase(username)
                .orElseThrow(() -> new IllegalStateException("Unknown user: " + username));

        String coverUrl = bookDTO.getCoverUrl();
        if (coverUrl == null || coverUrl.isBlank()) {
            coverUrl = coverService.fetchCoverUrl(bookDTO.getTitle(), bookDTO.getAuthor());
        }
        bookDTO.setCoverUrl(coverUrl.trim());

        Book book = bookMapper.toEntity(bookDTO);
        book.setId(null);
        book.setOwner(owner);
        return bookMapper.toDto(bookRepository.save(book));
    }

    @Transactional
    public void deleteById(Long id, String username) {
        bookRepository.delete(findOwnBook(id, username));
    }

    @Transactional
    public void markAsOwned(Long id, String username) {
        Book book = findOwnBook(id, username);
        book.setOwned(true);
        book.setWishlistPosition(null);
    }

    /**
     * Moves a wishlist book one place up ({@code -1}) or down ({@code 1}).
     * Nothing happens at the start or end of the list.
     */
    @Transactional
    public void moveInWishlist(Long id, String username, int offset) {
        List<Book> wishlist = new ArrayList<>(bookRepository.findWishlist(username));
        int from = indexOf(wishlist, id);
        int to = Math.max(0, Math.min(wishlist.size() - 1, from + offset));
        wishlist.add(to, wishlist.remove(from));
        renumber(wishlist);
    }

    /**
     * Saves a new wishlist order (e.g. after drag and drop). Ids of books that are not on this
     * user's wishlist are ignored; wishlist books missing from {@code orderedIds} keep their
     * relative order after the listed ones.
     */
    @Transactional
    public void reorderWishlist(List<Long> orderedIds, String username) {
        Map<Long, Book> remaining = bookRepository.findWishlist(username).stream()
                .collect(Collectors.toMap(Book::getId, Function.identity(), (a, b) -> a, LinkedHashMap::new));
        List<Book> ordered = new ArrayList<>();
        for (Long id : orderedIds) {
            Book book = remaining.remove(id);
            if (book != null) {
                ordered.add(book);
            }
        }
        ordered.addAll(remaining.values());
        renumber(ordered);
    }

    private static int indexOf(List<Book> wishlist, Long id) {
        for (int i = 0; i < wishlist.size(); i++) {
            if (wishlist.get(i).getId().equals(id)) {
                return i;
            }
        }
        throw new BookNotFoundException(id);
    }

    private static void renumber(List<Book> wishlist) {
        for (int i = 0; i < wishlist.size(); i++) {
            wishlist.get(i).setWishlistPosition(i);
        }
    }

    /**
     * Looks up the cover again, e.g. for a book that got the default cover when it was added.
     *
     * @return true when a real cover was found
     */
    @Transactional
    public boolean refreshCover(Long id, String username) {
        Book book = findOwnBook(id, username);
        String coverUrl = coverService.fetchCoverUrl(book.getTitle(), book.getAuthor());
        if (CoverService.DEFAULT_COVER_URL.equals(coverUrl)) {
            return false;
        }
        book.setCoverUrl(coverUrl);
        return true;
    }

    private Book findOwnBook(Long id, String username) {
        return bookRepository.findByIdAndOwnerUsername(id, username)
                .orElseThrow(() -> new BookNotFoundException(id));
    }
}
