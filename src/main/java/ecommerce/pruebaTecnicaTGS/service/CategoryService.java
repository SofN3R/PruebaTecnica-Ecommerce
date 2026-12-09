package ecommerce.pruebaTecnicaTGS.service;

import ecommerce.pruebaTecnicaTGS.dto.category.CategoryResponse;
import ecommerce.pruebaTecnicaTGS.dto.category.CreateCategoryRequest;
import ecommerce.pruebaTecnicaTGS.dto.category.UpdateCategoryRequest;
import ecommerce.pruebaTecnicaTGS.model.Category;
import ecommerce.pruebaTecnicaTGS.repository.CategoryRepository;
import ecommerce.pruebaTecnicaTGS.repository.ProductRepository;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;

@Service
@Transactional
public class CategoryService {

    private final CategoryRepository categoryRepository;
    private final ProductRepository productRepository;

    public CategoryService(CategoryRepository categoryRepository, ProductRepository productRepository) {
        this.categoryRepository = categoryRepository;
        this.productRepository = productRepository;
    }

    @Transactional(readOnly = true)
    public List<CategoryResponse> findAll() {
        return categoryRepository.findAll(Sort.by(Sort.Direction.ASC, "id")).stream()
                .map(this::toResponse)
                .toList();
    }

    @Transactional(readOnly = true)
    public CategoryResponse findById(Long id) {
        return toResponse(getCategory(id));
    }

    public CategoryResponse create(CreateCategoryRequest request) {
        String code = normalizeRequired(request.code());
        if (categoryRepository.existsByCode(code)) {
            throw duplicateCode(code);
        }

        Category category = new Category(
                code,
                normalizeRequired(request.name()),
                normalize(request.description())
        );
        return toResponse(categoryRepository.saveAndFlush(category));
    }

    public CategoryResponse update(Long id, UpdateCategoryRequest request) {
        Category category = getCategory(id);
        String code = normalizeRequired(request.code());
        if (categoryRepository.existsByCodeAndIdNot(code, id)) {
            throw duplicateCode(code);
        }

        category.update(
                code,
                normalizeRequired(request.name()),
                normalize(request.description())
        );
        return toResponse(categoryRepository.saveAndFlush(category));
    }

    public void delete(Long id) {
        Category category = getCategory(id);
        if (productRepository.existsByCategory_Id(id)) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "No se puede eliminar la categoría porque tiene productos asociados."
            );
        }
        categoryRepository.delete(category);
    }

    private Category getCategory(Long id) {
        return categoryRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "No se encontró la categoría con id " + id
                ));
    }

    private CategoryResponse toResponse(Category category) {
        return new CategoryResponse(
                category.getId(), category.getCode(), category.getName(), category.getDescription()
        );
    }

    private ResponseStatusException duplicateCode(String code) {
        return new ResponseStatusException(
                HttpStatus.CONFLICT, "Ya existe una categoría con el código " + code
        );
    }

    private String normalizeRequired(String value) {
        return value.trim();
    }

    private String normalize(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }
}
