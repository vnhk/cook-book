# Cook-Book App - Project Notes

> **IMPORTANT**: Keep this file updated when making significant changes to the codebase. This file serves as persistent memory between Claude Code sessions.

## Overview
Digital recipe management system. Store/organize recipes, manage ingredients with aliases, search recipes by available fridge ingredients, manage shopping carts, rate recipes, and import via web scraping. Polish localization throughout.

## Key Architecture

### Entities

#### Recipe
- `id: UUID`, `name: String` (2-300), `description/instruction: MEDIUMTEXT`
- `prepTime`, `cookTime`, `totalTime: Integer` (calculated), `servings`, `totalCalories: Integer`
- `averageRating: Double`, `ratingCount: Integer`, `tags: List<String>` (element collection)
- `favorite: Boolean`, `requiredEquipment: String`, `mainImageUrl: String` (max 1000)
- `sourceUrl: String` (max 300), `deleted`, `modificationDate`
- `recipeIngredients: OneToMany`, `history: OneToMany<HistoryRecipe>`

#### Ingredient
- `id: UUID`, `name: String` (1-200), `originalName: String`, `icon: String`, `category: String`
- Categories: Nabiał, Mięso, Ryby, Warzywa, Owoce, Przyprawy, Zboża, Tłuszcze, Napoje, Słodycze, Inne
- `aliases: OneToMany<IngredientAlias>`

#### RecipeIngredient (Junction)
- `recipe: ManyToOne`, `ingredient: ManyToOne`
- `quantity: Double`, `unit: CulinaryUnit`, `optional: Boolean`, `originalText: String` (max 300)

#### CulinaryUnit (Enum)
- Weight: GRAM, KILOGRAM, DEKAGRAM
- Volume: MILLILITER, LITER, TEASPOON, TABLESPOON, GLASS
- Count: PIECE, PINCH, BUNCH, CLOVE, SLICE, HANDFUL, PACK
- Each has: Polish display name, base type, conversion rate

#### ShoppingCart / ShoppingCartItem
- Cart: `id`, `name`, `archived`, `deleted`, `items: OneToMany`
- Item: `ingredient: ManyToOne`, `quantity`, `unit: CulinaryUnit`, `purchased: Boolean`, `sourceRecipe: ManyToOne`

#### RecipeRating
- `recipe: ManyToOne`, `rating: Integer` (1-5), `comment: String` (max 500)

### Services

#### RecipeService
- `save(Recipe)` — calculates `totalTime = prepTime + cookTime`
- `addRating(UUID, int, String)` — adds rating, recalculates average
- `toggleFavorite(UUID)`, `loadAllTags()`

#### IngredientService
- `findOrCreateByName(String)` — idempotent ingredient creation
- `addAlias(UUID, String)`, `searchByText(String, offset, limit)` — searches names + aliases

#### ShoppingCartService
- `addFromRecipe(UUID cartId, Recipe, double servingMultiplier)` — smart aggregation + unit conversion
- `togglePurchased(cart, itemId)`, `exportToText(cartId)` — plain text checklist

#### RecipeImportService
- Dispatches source content to a pluggable strategy and persists the normalized recipe; `importFromScraped(data)` is an internal helper
- HTML sanitization (allows images + basic formatting)

#### UnitConversionEngine
- `parseUnit(String)` — maps Polish/English text to CulinaryUnit (handles "łyżeczka", "g", "gram", etc.)
- `convert(quantity, from, to)`, `areCompatible(a, b)`, `formatQuantity(quantity, unit)`

#### IngredientNormalizationEngine
- Fuzzy ingredient matching with Jaccard similarity (score >= 0.4)
- `normalize(String)` — exact name → exact alias → fuzzy match
- `tokenize(String)` — strips Polish diacritics, filters noise words (duży, świeży, etc.)
- Polish noise words filtered: articles, prepositions, adjectives

#### RecipeMatchingEngine
- `findMatchingRecipes(List<String> fridge, double minCoverage)` — sorts by matchCount → coverage → rating
- Optional ingredients excluded from matching; returns matched/missing ingredient lists

### Views (Route prefix: `/cook-book/`)

| Route | View | Purpose |
|-------|------|---------|
| `recipes` | AbstractRecipeListView | Recipe grid with image, ratings, tags |
| `recipe-details/{id}` | AbstractRecipeDetailView | Full detail + inline edit + rating + cart |
| `ingredients` | AbstractIngredientListView | Ingredient management with categories |
| `shopping-cart` | AbstractShoppingCartView | Cart management + text export |
| `search` | AbstractRecipeSearchView | Fridge-based recipe discovery |

#### AbstractRecipeDetailView
- Add rating dialog, manage ingredients, add to cart with serving multiplier

#### AbstractRecipeSearchView
- Ingredient chips (Enter to add, click to remove), coverage threshold slider
- Results show: match count, coverage %, matched/missing ingredients

### UI Helpers
- `CookBookUIHelper` — star ratings, category badges, time badges, favorite icons, ingredient chips
- `RecipeComponentHelper` — recipe-specific UI components

## Configuration
- `src/main/resources/autoconfig/Ingredient.yml` — name + category (with predefined values)

## Diet Dashboard

Route: `/cook-book/diet-dashboard`
- `AbstractDietDashboardView` + `DietDashboardView` (concrete in my-tools-app)
- `DietDashboardService` — aggregates DietDay data by DAY/WEEK/MONTH grouping
- Charts (Chart.js via `@JsModule("./diet-chart-component.js")`):
  - **Activity Calories Burned** — `DietActivityChart` (bar)
  - **Net Deficit** — `DietDeficitChart` (bar, green=deficit/red=surplus)
  - **Calorie Intake vs Target vs Effective TDEE** — `DietCalorieChart` (line × 3)
  - **Weight** — `DietWeightChart` (line, only shown when weight data exists)
- Formula: `Net Deficit = Effective TDEE − Consumed`; `Effective TDEE = estimatedDailyKcal + (selected daily activity × activityKcalPercent / 100)`
- JS: `cook-book/src/main/resources/META-INF/resources/frontend/diet-chart-component.js`
- Nav button "Dashboard" added to `CookBookPageLayout`

## Important Notes
1. Polish localization: units in Polish, diacritical stripping (ą→a, ł→l, etc.)
2. Smart shopping cart: aggregates duplicate ingredients and converts units
3. Fuzzy ingredient matching handles Polish spelling variations
4. Web scraping: pluggable strategy pattern (AG scraper included)
5. Recipe instructions sanitized to allow safe HTML + images
6. Soft deletes on all entities; audit trail on Recipe via HistoryRecipe
7. Multi-tenancy via `BervanOwnedBaseEntity`

## Body & Health persistence

Exercise, TrainingPlan, WorkoutSession, HealthGoal and HealthCheckIn use BaseOwnedController, BaseService, BaseRepository and typed DTOs. Their routes under /api/cook-book are /exercises, /training-plans, /workouts, /health-goals and /health-check-ins. Use paged GET, GET by UUID, POST, PUT by UUID and soft DELETE by UUID. POST /exercises/starters initializes the signed-in user's library once.

Each root has a UUID and an operationId for offline retries. PUT and DELETE require X-Previous-Operation. Replaying a successful POST or PUT with the same operationId returns the saved record. A stale write returns 409. GET /workouts/versions lists the signed-in user's workout IDs and operation IDs for incremental refresh.

For plans, workouts and check-ins, services reconcile ordered child DTOs by UUID in the parent transaction. Removed children are soft deleted. Plans reference exercises. Workout movements also preserve historical exercise details. A draft has no finishedAt. Finishing updates the same row. Diet reads completed workout calories by account and date range. Weight and manual activity settings remain in DietDay. FitnessPersistenceTest covers these paths with H2.

### Daily activity review

A manual daily total includes all activity, including zero. Workouts are automatic when the manual value is blank or the user selects Workouts. Only Separate adds both sources. The percentage is applied once.

Completing, moving, deleting or changing calories on a workout sets a new DietDay.activityReviewId on affected manual days in the workout transaction. GET /api/cook-book/diet/activity-reviews returns outstanding days for the signed-in user. PATCH /api/cook-book/diet/day/activity checks the review ID and previous source and amount before applying a choice. A stale decision returns 409. Switching to Workouts keeps the previous manual amount available for editing.

### Fitness controller operations
The five versioned fitness endpoints share a transactional `FitnessController` on top of `BaseOwnedController`. It checks retries and previous operations through `FitnessAccess`. Training plans, workouts and check-ins reconcile their own children in the service and roll back invalid writes. Exercises and goals use the standard base mapping.

Exercise set defaults use owner-scoped OneValue preferences keyed by exercise UUID. An explicit plan or workout target takes precedence. Saving an exercise without a preference keeps its previous value.

Workout edits preserve session notes, exercise instructions, recorded sets and skipped status. The workout API ignores legacy per-movement notes and superset groups from older drafts. Existing database values remain untouched. Plan metadata stays on the plan.

### Performance goals
PerformanceGoal uses the same owned, versioned FitnessController at /api/cook-book/performance-goals. Multiple goals can coexist. HealthGoal remains the exclusive weight target for Diet. Performance targets use centimeters, kilograms, kilometers, integer seconds or counts according to metric. Exercise references are scoped to the current account. Measurement names come from check-ins. Progress is derived from source records, so editing or removing an entry also corrects the result.

WORKOUT_TIME tracks elapsed seconds of finished sessions including breaks, grouped by the session start date and cadence. It has no exercise reference. SPEED (minimum km/h) and PACE (maximum whole seconds per km) apply to individual Cardio efforts. They use the existing targetValue field. See README.md for existing MariaDB ENUM installations.

TRAINING_DAYS counts distinct start dates of finished workouts with a working set, while WORKOUTS counts each such workout. Both require a cadence and omit the exercise ID. Weekly periods start on Monday.
