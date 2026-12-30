package com.riyaz.ecom.productcatalog.repositories;

import com.riyaz.ecom.productcatalog.models.Category;
import jakarta.transaction.Transactional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
@ActiveProfiles("local")
class CategoryRepositoryTest {

    @Autowired
    private CategoryRepository categoryRepository;

    @BeforeEach
    void setUp() {
        categoryRepository.deleteAll();

        Category accessories = new Category();
        accessories.setName("Accessories");
        accessories.setDescription("Accessories");
        categoryRepository.save(accessories);

        Category electronics = new Category();
        electronics.setName("Electronics");
        electronics.setDescription("Electronic devices");
        categoryRepository.save(electronics);
    }

    @Test
    @Transactional
    public void testFindById() {
        Optional<Category> accessories = categoryRepository.findByName("Accessories");
        assertTrue(accessories.isPresent());

        Optional<Category> category = categoryRepository.findById(accessories.get().getId());
        assertTrue(category.isPresent());
        assertEquals("Accessories", category.get().getName());
//        askForProducts(category.get());
    }

    @Test
    @Transactional
    public void testFindByName() {
        assertNotNull(categoryRepository);
        Optional<Category> category = categoryRepository.findByName("Electronics");
        assertTrue(category.isPresent());
        assertEquals("Electronics", category.get().getName());
//        askForProducts(category.get());
    }

    @Test
    @Transactional
    public void testFindAll_NPlusOneProblem() {
        List<Category> categories = categoryRepository.findAll();
        assertNotNull(categories);
        assertFalse(categories.isEmpty());
//        for (Category category : categories) {
//            askForProducts(category);
//        }
    }


//    private static void askForProducts(Category category) {
//        for (Product product : category.getProducts()) {
//            assertNotNull(product);
//        }
//    }

}