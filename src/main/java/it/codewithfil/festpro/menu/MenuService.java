package it.codewithfil.festpro.menu;

import it.codewithfil.festpro.audit.AuditAction;
import it.codewithfil.festpro.audit.AuditLog;
import it.codewithfil.festpro.festival.ConfigConflictException;
import it.codewithfil.festpro.festival.ConfigNotFoundException;
import it.codewithfil.festpro.festival.FestivalRepository;
import it.codewithfil.festpro.festival.InvalidConfigException;
import java.math.BigDecimal;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional
public class MenuService {

    static final int MAX_PRICE_CENTS = 100_000;

    public record CategoryWithProducts(Category category, List<Product> products) {
    }

    private final FestivalRepository festivals;
    private final CategoryRepository categories;
    private final ProductRepository products;
    private final AuditLog audit;

    MenuService(FestivalRepository festivals, CategoryRepository categories, ProductRepository products,
            AuditLog audit) {
        this.festivals = festivals;
        this.categories = categories;
        this.products = products;
        this.audit = audit;
    }

    @Transactional(readOnly = true)
    public List<CategoryWithProducts> menu(long festivalId) {
        requireFestival(festivalId);
        return categories.findByFestivalIdOrderBySortOrderAscIdAsc(festivalId).stream()
                .map(c -> new CategoryWithProducts(c, products.findByCategoryIdOrderBySortOrderAscIdAsc(c.getId())))
                .toList();
    }

    // ---- categories

    public Category createCategory(long festivalId, String name) {
        requireFestival(festivalId);
        var clean = cleanName(name, "categoria");
        requireFreeCategoryName(festivalId, clean, null);
        int next = categories.findByFestivalIdOrderBySortOrderAscIdAsc(festivalId).stream()
                .mapToInt(Category::getSortOrder).max().orElse(0) + 1;
        return categories.saveAndFlush(new Category(festivalId, clean, next));
    }

    public Category renameCategory(long id, String name) {
        var category = findCategory(id);
        var clean = cleanName(name, "categoria");
        requireFreeCategoryName(category.getFestivalId(), clean, id);
        category.rename(clean);
        return categories.saveAndFlush(category);
    }

    public void deleteCategory(long id) {
        var category = findCategory(id);
        if (products.existsByCategoryId(id)) {
            throw new ConfigConflictException("La categoria ha dei prodotti: eliminali o spostali prima.");
        }
        categories.delete(category);
        categories.flush();
    }

    public void moveCategory(long id, Direction direction) {
        var category = findCategory(id);
        var siblings = categories.findByFestivalIdOrderBySortOrderAscIdAsc(category.getFestivalId());
        int index = siblings.indexOf(category);
        int other = direction == Direction.UP ? index - 1 : index + 1;
        if (other < 0 || other >= siblings.size()) {
            return;
        }
        var neighbour = siblings.get(other);
        int mine = category.getSortOrder();
        category.setSortOrder(neighbour.getSortOrder());
        neighbour.setSortOrder(mine);
        categories.saveAllAndFlush(List.of(category, neighbour));
    }

    // ---- products

    public Product createProduct(long categoryId, ProductInput input) {
        var category = findCategory(categoryId);
        int price = checkProduct(input);
        requireFreeProductName(categoryId, input.name().trim(), null);
        int next = products.findByCategoryIdOrderBySortOrderAscIdAsc(categoryId).stream()
                .mapToInt(Product::getSortOrder).max().orElse(0) + 1;
        return products.saveAndFlush(new Product(category.getId(), input, price, next));
    }

    public Product updateProduct(long adminId, long id, ProductInput input) {
        var product = findProduct(id);
        int price = checkProduct(input);
        requireFreeProductName(product.getCategoryId(), input.name().trim(), id);
        int oldPrice = product.getPriceCents();
        product.change(input, price);
        var saved = products.saveAndFlush(product);
        if (oldPrice != price) {
            audit.record(AuditAction.PRICE_CHANGED, adminId,
                    saved.getName() + ": " + oldPrice + " -> " + price + " centesimi");
        }
        return saved;
    }

    /** The cashier marks a product as sold out, or available again. */
    public void setAvailable(long id, boolean available) {
        var product = products.findById(id).orElseThrow(() -> new ConfigNotFoundException("Prodotto non trovato."));
        product.setAvailable(available);
    }

    public void deleteProduct(long id) {
        products.delete(findProduct(id));
        products.flush();
    }

    public void moveProduct(long id, Direction direction) {
        var product = findProduct(id);
        var siblings = products.findByCategoryIdOrderBySortOrderAscIdAsc(product.getCategoryId());
        int index = siblings.indexOf(product);
        int other = direction == Direction.UP ? index - 1 : index + 1;
        if (other < 0 || other >= siblings.size()) {
            return;
        }
        var neighbour = siblings.get(other);
        int mine = product.getSortOrder();
        product.setSortOrder(neighbour.getSortOrder());
        neighbour.setSortOrder(mine);
        products.saveAllAndFlush(List.of(product, neighbour));
    }

    /** Copies categories, products and allergens of one festival into another one that has none. */
    public void copyAll(long fromFestivalId, long toFestivalId) {
        for (var category : categories.findByFestivalIdOrderBySortOrderAscIdAsc(fromFestivalId)) {
            var copy = categories.save(new Category(toFestivalId, category.getName(), category.getSortOrder()));
            for (var product : products.findByCategoryIdOrderBySortOrderAscIdAsc(category.getId())) {
                var input = new ProductInput(product.getName(), BigDecimal.valueOf(product.getPriceCents()),
                        product.getDepartment(), true, product.getAllergens());
                products.save(new Product(copy.getId(), input, product.getPriceCents(), product.getSortOrder()));
            }
        }
        products.flush();
    }

    // ---- checks

    private void requireFestival(long festivalId) {
        if (!festivals.existsById(festivalId)) {
            throw new ConfigNotFoundException("Festival non trovato.");
        }
    }

    private Category findCategory(long id) {
        return categories.findById(id).orElseThrow(() -> new ConfigNotFoundException("Categoria non trovata."));
    }

    private Product findProduct(long id) {
        return products.findById(id).orElseThrow(() -> new ConfigNotFoundException("Prodotto non trovato."));
    }

    private void requireFreeCategoryName(long festivalId, String name, Long ownId) {
        if (categories.findByFestivalIdAndNameIgnoreCase(festivalId, name)
                .filter(c -> !c.getId().equals(ownId)).isPresent()) {
            throw new ConfigConflictException("Esiste già una categoria con questo nome.");
        }
    }

    private void requireFreeProductName(long categoryId, String name, Long ownId) {
        if (products.findByCategoryIdAndNameIgnoreCase(categoryId, name)
                .filter(p -> !p.getId().equals(ownId)).isPresent()) {
            throw new ConfigConflictException("Esiste già un prodotto con questo nome nella categoria.");
        }
    }

    private static String cleanName(String name, String what) {
        if (name == null || name.isBlank() || name.trim().length() > 80) {
            throw new InvalidConfigException("Il nome della " + what + " va da 1 a 80 caratteri.");
        }
        return name.trim();
    }

    /** Validates a product and returns its price as whole cents. */
    private static int checkProduct(ProductInput input) {
        if (input.name() == null || input.name().isBlank() || input.name().trim().length() > 80) {
            throw new InvalidConfigException("Il nome del prodotto va da 1 a 80 caratteri.");
        }
        if (input.department() == null) {
            throw new InvalidConfigException("Scegli il reparto: cucina o bar.");
        }
        BigDecimal price = input.priceCents();
        if (price == null || price.stripTrailingZeros().scale() > 0) {
            throw new InvalidConfigException("Il prezzo va indicato in centesimi interi.");
        }
        if (price.signum() < 0 || price.compareTo(BigDecimal.valueOf(MAX_PRICE_CENTS)) > 0) {
            throw new InvalidConfigException("Il prezzo va da 0 a 1000 euro.");
        }
        return price.intValueExact();
    }
}
