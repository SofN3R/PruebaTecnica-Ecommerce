package ecommerce.pruebaTecnicaTGS.service;

import ecommerce.pruebaTecnicaTGS.dto.category.CategoryResponse;
import ecommerce.pruebaTecnicaTGS.dto.category.CreateCategoryRequest;
import ecommerce.pruebaTecnicaTGS.dto.category.UpdateCategoryRequest;
import ecommerce.pruebaTecnicaTGS.model.Category;
import ecommerce.pruebaTecnicaTGS.repository.CategoryRepository;
import ecommerce.pruebaTecnicaTGS.repository.ProductRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class CategoryServiceTest {

    @Mock
    private CategoryRepository categoryRepository;

    @Mock
    private ProductRepository productRepository;

    private CategoryService categoryService;

    @BeforeEach
    void setUp() {
        categoryService = new CategoryService(categoryRepository, productRepository);
    }

    @Test
    void findAllReturnsCategoriesInRepositoryOrder() {
        Category stationery = category(1L, "PAPELERIA", "Papelería", "Artículos escolares");
        Category office = category(2L, "OFICINA", "Oficina", "Artículos de oficina");
        when(categoryRepository.findAll(any(Sort.class))).thenReturn(List.of(stationery, office));

        List<CategoryResponse> result = categoryService.findAll();

        assertEquals(2, result.size());
        assertEquals("PAPELERIA", result.getFirst().code());
        assertEquals("OFICINA", result.get(1).code());
        verify(categoryRepository).findAll(Sort.by(Sort.Direction.ASC, "id"));
    }

    @Test
    void findByIdReturnsCategory() {
        Category category = category(4L, "JUEGOS", "Juegos", "Juegos de mesa");
        when(categoryRepository.findById(4L)).thenReturn(Optional.of(category));

        CategoryResponse result = categoryService.findById(4L);

        assertEquals(4L, result.id());
        assertEquals("JUEGOS", result.code());
        assertEquals("Juegos", result.name());
    }

    @Test
    void createTrimsFieldsAndPersistsCategory() {
        when(categoryRepository.existsByCode("PAPELERIA")).thenReturn(false);
        doAnswer(invocation -> {
            Category saved = invocation.getArgument(0);
            ReflectionTestUtils.setField(saved, "id", 5L);
            return saved;
        }).when(categoryRepository).saveAndFlush(any(Category.class));

        CategoryResponse result = categoryService.create(
                new CreateCategoryRequest(" PAPELERIA ", " Papelería ", " Escolar ")
        );

        assertEquals(5L, result.id());
        assertEquals("PAPELERIA", result.code());
        assertEquals("Papelería", result.name());
        assertEquals("Escolar", result.description());
    }

    @Test
    void createRejectsDuplicateCode() {
        when(categoryRepository.existsByCode("PAPELERIA")).thenReturn(true);

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> categoryService.create(new CreateCategoryRequest("PAPELERIA", "Papelería", null))
        );

        assertEquals(HttpStatus.CONFLICT.value(), exception.getStatusCode().value());
        verify(categoryRepository, never()).saveAndFlush(any(Category.class));
    }

    @Test
    void updateChangesCategoryFields() {
        Category category = category(6L, "LIBROS", "Libros", "Lectura");
        when(categoryRepository.findById(6L)).thenReturn(Optional.of(category));
        when(categoryRepository.existsByCodeAndIdNot("LECTURA", 6L)).thenReturn(false);
        when(categoryRepository.saveAndFlush(category)).thenReturn(category);

        CategoryResponse result = categoryService.update(6L,
                new UpdateCategoryRequest(" LECTURA ", "Lectura y libros", " Narrativa "));

        assertEquals("LECTURA", result.code());
        assertEquals("Lectura y libros", result.name());
        assertEquals("Narrativa", result.description());
        verify(categoryRepository).saveAndFlush(category);
    }

    @Test
    void updateRejectsCodeUsedByAnotherCategory() {
        Category category = category(7L, "LIBROS", "Libros", null);
        when(categoryRepository.findById(7L)).thenReturn(Optional.of(category));
        when(categoryRepository.existsByCodeAndIdNot("PAPELERIA", 7L)).thenReturn(true);

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> categoryService.update(7L,
                        new UpdateCategoryRequest("PAPELERIA", "Libros", null))
        );

        assertEquals(HttpStatus.CONFLICT.value(), exception.getStatusCode().value());
        verify(categoryRepository, never()).saveAndFlush(any(Category.class));
    }

    @Test
    void deleteRejectsCategoryWithProducts() {
        Category category = category(8L, "OFICINA", "Oficina", null);
        when(categoryRepository.findById(8L)).thenReturn(Optional.of(category));
        when(productRepository.existsByCategory_Id(8L)).thenReturn(true);

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class, () -> categoryService.delete(8L)
        );

        assertEquals(HttpStatus.CONFLICT.value(), exception.getStatusCode().value());
        verify(categoryRepository, never()).delete(category);
    }

    @Test
    void deleteRemovesCategoryWithoutProducts() {
        Category category = category(9L, "REGALOS", "Regalos", null);
        when(categoryRepository.findById(9L)).thenReturn(Optional.of(category));
        when(productRepository.existsByCategory_Id(9L)).thenReturn(false);

        categoryService.delete(9L);

        verify(categoryRepository).delete(category);
    }

    private Category category(Long id, String code, String name, String description) {
        Category category = new Category(code, name, description);
        ReflectionTestUtils.setField(category, "id", id);
        return category;
    }
}
