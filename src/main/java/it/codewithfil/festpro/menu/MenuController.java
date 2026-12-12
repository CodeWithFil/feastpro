package it.codewithfil.festpro.menu;

import it.codewithfil.festpro.auth.AppPrincipal;
import it.codewithfil.festpro.stations.Department;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** Access is limited to ADMIN by the rule for /api/admin/** in SecurityConfig. */
@RestController
public class MenuController {

    record ProductView(long id, long categoryId, String name, int priceCents, Department department,
            boolean available, int sortOrder, List<Allergen> allergens) {
        static ProductView of(Product p) {
            return new ProductView(p.getId(), p.getCategoryId(), p.getName(), p.getPriceCents(), p.getDepartment(),
                    p.isAvailable(), p.getSortOrder(), p.getAllergens().stream().sorted().toList());
        }
    }

    public record CategoryView(long id, long festivalId, String name, int sortOrder, List<ProductView> products) {
        static CategoryView of(Category c, List<Product> products) {
            return new CategoryView(c.getId(), c.getFestivalId(), c.getName(), c.getSortOrder(),
                    products.stream().map(ProductView::of).toList());
        }
    }

    record NameInput(String name) {
    }

    record MoveInput(Direction direction) {
    }

    private final MenuService menu;

    MenuController(MenuService menu) {
        this.menu = menu;
    }

    @GetMapping("/api/admin/festivals/{festivalId}/menu")
    List<CategoryView> menu(@PathVariable long festivalId) {
        return menu.menu(festivalId).stream().map(c -> CategoryView.of(c.category(), c.products())).toList();
    }

    @PostMapping("/api/admin/festivals/{festivalId}/categories")
    @ResponseStatus(HttpStatus.CREATED)
    CategoryView createCategory(@PathVariable long festivalId, @RequestBody NameInput input) {
        return CategoryView.of(menu.createCategory(festivalId, input.name()), List.of());
    }

    @PutMapping("/api/admin/categories/{id}")
    CategoryView renameCategory(@PathVariable long id, @RequestBody NameInput input) {
        return CategoryView.of(menu.renameCategory(id, input.name()), List.of());
    }

    @DeleteMapping("/api/admin/categories/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void deleteCategory(@PathVariable long id) {
        menu.deleteCategory(id);
    }

    @PostMapping("/api/admin/categories/{id}/move")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void moveCategory(@PathVariable long id, @RequestBody MoveInput input) {
        menu.moveCategory(id, input.direction());
    }

    @PostMapping("/api/admin/categories/{id}/products")
    @ResponseStatus(HttpStatus.CREATED)
    ProductView createProduct(@PathVariable long id, @RequestBody ProductInput input) {
        return ProductView.of(menu.createProduct(id, input));
    }

    @PutMapping("/api/admin/products/{id}")
    ProductView updateProduct(@AuthenticationPrincipal AppPrincipal admin, @PathVariable long id,
            @RequestBody ProductInput input) {
        return ProductView.of(menu.updateProduct(admin.id(), id, input));
    }

    @DeleteMapping("/api/admin/products/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void deleteProduct(@PathVariable long id) {
        menu.deleteProduct(id);
    }

    @PostMapping("/api/admin/products/{id}/move")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void moveProduct(@PathVariable long id, @RequestBody MoveInput input) {
        menu.moveProduct(id, input.direction());
    }
}
