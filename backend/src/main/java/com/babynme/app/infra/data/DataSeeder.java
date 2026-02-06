package com.babynme.app.infra.data;

import com.babynme.app.domain.category.entity.CategoryEntity;
import com.babynme.app.domain.category.repository.CategoryRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.boot.CommandLineRunner;
import org.springframework.stereotype.Component;

import java.util.List;

@Component
@RequiredArgsConstructor
public class DataSeeder implements CommandLineRunner {

    private final CategoryRepository categoryRepository;

    @Override
    public void run(String... args) throws Exception {
        List<String> categories = List.of("물건", "행동", "의상", "장소", "분위기", "미분류");
        for (String categoryName : categories) {
            if (categoryRepository.findByName(categoryName).isEmpty()) {
                CategoryEntity category = new CategoryEntity();
                category.setName(categoryName);
                categoryRepository.save(category);
            }
        }
    }
}
