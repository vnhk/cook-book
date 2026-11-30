package com.bervan.cookbook.service;

import com.bervan.common.search.SearchRequest;
import com.bervan.cookbook.model.Ingredient;
import com.bervan.cookbook.model.Recipe;
import com.bervan.cookbook.model.RecipeIngredient;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.data.domain.Pageable;

import java.util.*;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class RecipeMatchingEngineTest {
    private RecipeService recipeService;
    private IngredientNormalizationEngine normalizationEngine;
    private Ingredient common;
    private Ingredient second;

    @BeforeEach
    void setUp() {
        recipeService = mock(RecipeService.class);
        normalizationEngine = mock(IngredientNormalizationEngine.class);
        common = ingredient("common");
        second = ingredient("second");
        when(normalizationEngine.normalize("common")).thenReturn(Optional.of(common));
        when(normalizationEngine.normalize("second")).thenReturn(Optional.of(second));
        when(normalizationEngine.findCandidates(any(String.class), any(Integer.class))).thenReturn(List.of());
    }

    @Test
    void ranksByMatchCountThenCoverageThenRatingAndAppliesAllFilters() {
        Recipe manyMatches = recipe("many", 2.0, 45, 35, 700, "Oven", common, second);
        Recipe perfectHigh = recipe("perfect-high", 5.0, 5, 10, 250, "Oven", common);
        Recipe perfectLow = recipe("perfect-low", 3.0, 10, 10, 300, "Blender", common);
        Recipe partial = recipe("partial", 4.0, 20, 10, 450, "Oven", common, ingredient("missing"));
        when(recipeService.load(any(SearchRequest.class), any(Pageable.class)))
                .thenReturn(new HashSet<>(List.of(manyMatches, perfectHigh, perfectLow, partial)));

        RecipeMatchingEngine engine = new RecipeMatchingEngine(recipeService, normalizationEngine);
        List<RecipeMatchingEngine.RecipeMatchResult> ranked = engine.findMatchingRecipes(
                List.of("common", "second"), 0);

        assertEquals(List.of("many", "perfect-high", "perfect-low", "partial"),
                ranked.stream().map(result -> result.getRecipe().getName()).toList());

        List<RecipeMatchingEngine.RecipeMatchResult> filtered = engine.findMatchingRecipes(
                List.of("common", "second"), 0, 30, 20, 500, "oven", 4.0);

        assertEquals(List.of("perfect-high", "partial"),
                filtered.stream().map(result -> result.getRecipe().getName()).toList());
    }

    private static Ingredient ingredient(String name) {
        Ingredient ingredient = new Ingredient();
        ingredient.setId(UUID.randomUUID());
        ingredient.setName(name);
        return ingredient;
    }

    private static Recipe recipe(String name, double rating, int prepTime, int cookTime,
                                 int calories, String equipment, Ingredient... ingredients) {
        Recipe recipe = new Recipe();
        recipe.setId(UUID.randomUUID());
        recipe.setName(name);
        recipe.setAverageRating(rating);
        recipe.setPrepTime(prepTime);
        recipe.setCookTime(cookTime);
        recipe.setTotalCalories(calories);
        recipe.setRequiredEquipment(equipment);
        recipe.setDeleted(false);
        Set<RecipeIngredient> recipeIngredients = new HashSet<>();
        for (Ingredient ingredient : ingredients) {
            RecipeIngredient recipeIngredient = new RecipeIngredient();
            recipeIngredient.setId(UUID.randomUUID());
            recipeIngredient.setRecipe(recipe);
            recipeIngredient.setIngredient(ingredient);
            recipeIngredient.setOptional(false);
            recipeIngredient.setDeleted(false);
            recipeIngredients.add(recipeIngredient);
        }
        recipe.setRecipeIngredients(recipeIngredients);
        return recipe;
    }
}
