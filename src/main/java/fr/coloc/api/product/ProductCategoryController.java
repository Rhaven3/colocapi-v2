package fr.coloc.api.product;

import java.util.List;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/product-categories")
public class ProductCategoryController {

    private final ProductService service;

    public ProductCategoryController(ProductService service) {
        this.service = service;
    }

    @GetMapping
    public List<ProductCategory> findAll() {
        return service.findAllCategories();
    }
}
